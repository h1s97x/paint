package com.zenkit.paint.domain

import kotlin.math.max
import kotlin.math.min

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

        data class CubicTo(
            val control1X: Float,
            val control1Y: Float,
            val control2X: Float,
            val control2Y: Float,
            val endX: Float,
            val endY: Float,
        ) : Command

        /** 闭合当前子路径（矩形四角与椭圆曲线回到起点）。 */
        data object Close : Command
    }

    companion object {
        /** 三次贝塞尔近似四分之一圆的控制点系数。 */
        private val KAPPA = 0.5522848f

        /**
         * 由 [stroke] 推导几何：
         * - 无采样点返回 null；
         * - 单点 → [Dot]，半径取该点宽度的一半；
         * - 形状工具（[PaintTool.isShape]）→ 按首尾两点生成直线 / 矩形 / 椭圆描边，整笔等宽且不使用逐点宽度；
         * - 带逐点宽度（[Stroke.hasVariableWidth]）→ [VariableSegments]，段宽取 [Stroke.segmentWidth]；
         * - 其余 → [Uniform]：两点为直线，三点及以上用相邻点中点二次贝塞尔平滑，与原本两份实现一致。
         */
        fun of(stroke: Stroke): StrokeGeometry? {
            val points = stroke.points
            if (points.isEmpty()) return null
            if (points.size == 1) return Dot(points[0], radius = stroke.widthAt(0) / 2f)
            if (stroke.tool.isShape) return shapeGeometry(stroke, points.first(), points.last())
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

        private fun shapeGeometry(stroke: Stroke, start: StrokePoint, end: StrokePoint): StrokeGeometry {
            val width = stroke.width
            return when (stroke.tool) {
                PaintTool.LINE -> lineGeometry(start, end, width)
                PaintTool.RECTANGLE -> rectangleGeometry(start, end, width)
                PaintTool.ELLIPSE -> ellipseGeometry(start, end, width)
                PaintTool.PEN, PaintTool.ERASER ->
                    Uniform(width, listOf(Command.MoveTo(start.x, start.y), Command.LineTo(end.x, end.y)))
            }
        }

        private fun lineGeometry(start: StrokePoint, end: StrokePoint, width: Float): StrokeGeometry {
            if (start == end) return Dot(start, width / 2f)
            return Uniform(
                width = width,
                commands = listOf(
                    Command.MoveTo(start.x, start.y),
                    Command.LineTo(end.x, end.y),
                ),
            )
        }

        private fun rectangleGeometry(start: StrokePoint, end: StrokePoint, width: Float): StrokeGeometry {
            if (start == end) return Dot(start, width / 2f)
            val left = min(start.x, end.x)
            val top = min(start.y, end.y)
            val right = max(start.x, end.x)
            val bottom = max(start.y, end.y)
            return Uniform(
                width = width,
                commands = listOf(
                    Command.MoveTo(left, top),
                    Command.LineTo(right, top),
                    Command.LineTo(right, bottom),
                    Command.LineTo(left, bottom),
                    Command.Close,
                ),
            )
        }

        private fun ellipseGeometry(start: StrokePoint, end: StrokePoint, width: Float): StrokeGeometry {
            if (start == end) return Dot(start, width / 2f)
            val left = min(start.x, end.x)
            val top = min(start.y, end.y)
            val right = max(start.x, end.x)
            val bottom = max(start.y, end.y)
            val centerX = (left + right) / 2f
            val centerY = (top + bottom) / 2f
            val radiusX = (right - left) / 2f
            val radiusY = (bottom - top) / 2f
            // 退化椭圆（水平或垂直拖拽）退化为对应方向的直线段
            if (radiusX <= 0f) {
                return Uniform(width, listOf(Command.MoveTo(centerX, top), Command.LineTo(centerX, bottom)))
            }
            if (radiusY <= 0f) {
                return Uniform(width, listOf(Command.MoveTo(left, centerY), Command.LineTo(right, centerY)))
            }
            val kx = radiusX * KAPPA
            val ky = radiusY * KAPPA
            return Uniform(
                width = width,
                commands = listOf(
                    Command.MoveTo(centerX + radiusX, centerY),
                    Command.CubicTo(
                        centerX + radiusX, centerY + ky,
                        centerX + kx, centerY + radiusY,
                        centerX, centerY + radiusY,
                    ),
                    Command.CubicTo(
                        centerX - kx, centerY + radiusY,
                        centerX - radiusX, centerY + ky,
                        centerX - radiusX, centerY,
                    ),
                    Command.CubicTo(
                        centerX - radiusX, centerY - ky,
                        centerX - kx, centerY - radiusY,
                        centerX, centerY - radiusY,
                    ),
                    Command.CubicTo(
                        centerX + kx, centerY - radiusY,
                        centerX + radiusX, centerY - ky,
                        centerX + radiusX, centerY,
                    ),
                    Command.Close,
                ),
            )
        }
    }
}
