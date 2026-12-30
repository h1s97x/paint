package com.zenkit.paint.domain

/**
 * 单条笔画的几何描述（逻辑画布坐标，未乘视图 / 导出缩放）：
 * Compose 画布预览与 [com.zenkit.paint.data.DrawingRenderer] 离屏导出共用同一份几何，
 * 避免两处各写一套路径算法导致预览与导出形状不一致。
 */
sealed interface StrokeGeometry {
    /** 单点落笔：以 [center] 为圆心、[radius] 为半径的实心圆。 */
    data class Dot(val center: StrokePoint, val radius: Float) : StrokeGeometry

    /** 速度变宽笔迹：逐段直线，每段带自己的线宽（取两端采样点宽度平均）。 */
    data class VariableSegments(val segments: List<Segment>) : StrokeGeometry

    /** 等宽笔迹：整笔统一宽度，路径由 [commands] 依次给出。 */
    data class Uniform(val width: Float, val commands: List<Command>) : StrokeGeometry

    /** 变宽笔迹的一段直线：起点、终点与线宽。 */
    data class Segment(val start: StrokePoint, val end: StrokePoint, val width: Float)

    /** 与平台无关的路径指令，渲染端按各自 API 翻译（Compose Path / Android Canvas Path）。 */
    sealed interface Command {
        data class MoveTo(val x: Float, val y: Float) : Command

        data class LineTo(val x: Float, val y: Float) : Command

        data class QuadTo(val controlX: Float, val controlY: Float, val endX: Float, val endY: Float) : Command
    }

    companion object {
        /**
         * 由 [stroke] 推导几何：
         * - 无采样点返回 null；
         * - 单点 → [Dot]，半径取该点宽度的一半；
         * - 带逐点宽度（[Stroke.hasVariableWidth]）→ [VariableSegments]，段宽取 [Stroke.segmentWidth]；
         * - 其余 → [Uniform]：两点为直线，三点及以上用相邻点中点二次贝塞尔平滑，与原本两份实现一致。
         */
        fun of(stroke: Stroke): StrokeGeometry? {
            val points = stroke.points
            if (points.isEmpty()) return null
            if (points.size == 1) return Dot(points[0], radius = stroke.widthAt(0) / 2f)
            if (stroke.hasVariableWidth) {
                val segments = (0 until points.size - 1).map { index ->
                    Segment(start = points[index], end = points[index + 1], width = stroke.segmentWidth(index))
                }
                return VariableSegments(segments)
            }
            val commands = ArrayList<Command>(points.size)
            commands += Command.MoveTo(points[0].x, points[0].y)
            if (points.size == 2) {
                commands += Command.LineTo(points[1].x, points[1].y)
            } else {
                for (index in 1 until points.size - 1) {
                    val control = points[index]
                    val next = points[index + 1]
                    commands += Command.QuadTo(
                        controlX = control.x,
                        controlY = control.y,
                        endX = (control.x + next.x) / 2f,
                        endY = (control.y + next.y) / 2f,
                    )
                }
                val last = points.last()
                commands += Command.LineTo(last.x, last.y)
            }
            return Uniform(width = stroke.width, commands = commands)
        }
    }
}
