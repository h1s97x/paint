package com.zenkit.paint.domain

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 逻辑画布规格：笔画坐标与笔宽都以逻辑画布（宽固定 1080，高度随画布比例换算）为单位，
 * 默认比例为 3:4（1080×1440）。屏幕预览按比例缩放显示，导出 PNG 也按同一比例渲染，
 * 保证屏幕所见与导出结果一致。
 */
object CanvasSpec {
    const val WIDTH = 1080
    const val HEIGHT = 1440
    const val ASPECT_RATIO = WIDTH.toFloat() / HEIGHT

    /** 指定比例对应的逻辑高度（宽度固定为 [WIDTH]），至少为 1。 */
    fun heightFor(ratio: CanvasRatio): Int =
        (WIDTH.toDouble() * ratio.height / ratio.width).roundToInt().coerceAtLeast(1)

    /** 从 [from] 比例切换到 [to] 比例时，等比居中适配的坐标变换参数。 */
    fun fitMapping(from: CanvasRatio, to: CanvasRatio): CanvasMapping {
        val fromWidth = WIDTH.toFloat()
        val fromHeight = heightFor(from).toFloat()
        val toWidth = WIDTH.toFloat()
        val toHeight = heightFor(to).toFloat()
        val scale = min(toWidth / fromWidth, toHeight / fromHeight)
        return CanvasMapping(
            scale = scale,
            offsetX = (toWidth - fromWidth * scale) / 2f,
            offsetY = (toHeight - fromHeight * scale) / 2f,
        )
    }

    /** 把文档内容按等比居中适配到新比例；旧比例不变时只更新比例字段，不重建笔画。 */
    fun remap(document: DrawingDocument, to: CanvasRatio): DrawingDocument {
        val mapping = fitMapping(document.canvasRatio, to)
        if (mapping.scale == 1f && mapping.offsetX == 0f && mapping.offsetY == 0f) {
            return document.copy(canvasRatio = to)
        }
        val targetWidth = WIDTH.toFloat()
        val targetHeight = heightFor(to).toFloat()
        return document.copy(
            strokes = ChunkedStrokes.of(
                document.strokes.map { stroke ->
                    stroke.copy(
                        width = (stroke.width * mapping.scale).coerceAtLeast(1f),
                        widths = stroke.widths.map { width -> (width * mapping.scale).coerceAtLeast(1f) },
                        points = stroke.points.map { point -> mapping.map(point, targetWidth, targetHeight) },
                    )
                },
            ),
            canvasRatio = to,
        )
    }

    /**
     * 顺时针旋转画布 90°：宽高比交换（1:1 时保持不变），笔画坐标按归一化位置旋转，
     * 笔宽按两轴缩放比例的平均值调整（1:1 时为 1，3:4 ↔ 4:3 时为 0.75 / 1.333…）。
     * 底图引用由调用方传入旋转后的新 id；未传入时沿用文档原有的底图引用。
     */
    fun rotateClockwise(
        document: DrawingDocument,
        backgroundId: Long? = document.backgroundId,
    ): DrawingDocument {
        val from = document.canvasRatio
        val to = from.rotated()
        val fromWidth = WIDTH.toFloat()
        val fromHeight = heightFor(from).toFloat()
        val toHeight = heightFor(to).toFloat()
        val widthScale = ((fromWidth / fromHeight) + (toHeight / fromWidth)) / 2f
        return document.copy(
            strokes = ChunkedStrokes.of(
                document.strokes.map { stroke ->
                    stroke.copy(
                        width = (stroke.width * widthScale).coerceAtLeast(1f),
                        widths = stroke.widths.map { width -> (width * widthScale).coerceAtLeast(1f) },
                        points = stroke.points.map { point ->
                            StrokePoint(
                                x = ((fromHeight - point.y) / fromHeight * fromWidth).coerceIn(0f, fromWidth),
                                y = (point.x / fromWidth * toHeight).coerceIn(0f, toHeight),
                            )
                        },
                    )
                },
            ),
            backgroundId = backgroundId,
            canvasRatio = to,
        )
    }
}

/** 画布比例切换时的等比缩放与居中偏移。 */
data class CanvasMapping(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
) {
    fun map(point: StrokePoint, width: Float, height: Float): StrokePoint = StrokePoint(
        x = (point.x * scale + offsetX).coerceIn(0f, width),
        y = (point.y * scale + offsetY).coerceIn(0f, height),
    )
}
