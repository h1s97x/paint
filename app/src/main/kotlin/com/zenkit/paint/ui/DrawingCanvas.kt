package com.zenkit.paint.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.zenkit.paint.domain.CanvasSpec
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ImageFit
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.Stroke
import com.zenkit.paint.domain.StrokePoint
import com.zenkit.paint.ui.theme.PaintShapes
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle

/**
 * 画布：逻辑坐标系宽度固定为 [CanvasSpec.WIDTH]、高度按文档画布比例换算，触摸坐标按视图尺寸等比映射，
 * 因此预览与导出结果一致、与屏幕尺寸无关。
 *
 * 分两层绘制：
 * 1. 纸面层：[paperStyle] 指定的纸面颜色 + 等比居中裁剪的底图（普通混合）。
 * 2. 笔画层：独立离屏图层，橡皮擦用 [BlendMode.Clear] 擦掉本层像素，
 *    露出下面的纸面 / 底图，而不是涂成白色。
 */
@Composable
fun DrawingCanvas(
    background: Bitmap?,
    document: DrawingDocument,
    activeStroke: Stroke?,
    onStrokeStart: (StrokePoint) -> Unit,
    onStrokeMove: (StrokePoint) -> Unit,
    onStrokeEnd: () -> Unit,
    modifier: Modifier = Modifier,
    paperStyle: PaperStyle = PaperStyle.WHITE,
    stateDescription: String = "",
) {
    val backgroundImage = remember(background) { background?.asImageBitmap() }
    val currentStart by rememberUpdatedState(onStrokeStart)
    val currentMove by rememberUpdatedState(onStrokeMove)
    val currentEnd by rememberUpdatedState(onStrokeEnd)

    Box(
        modifier = modifier
            .semantics {
                contentDescription = "画图画布"
                if (stateDescription.isNotEmpty()) this.stateDescription = stateDescription
            }
            .clip(PaintShapes.Canvas)
            .background(Color(paperStyle.argb))
            .pointerInput(document.canvasRatio) {
                val logicalHeight = CanvasSpec.heightFor(document.canvasRatio).toFloat()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val viewWidth = size.width.toFloat().coerceAtLeast(1f)
                    val viewHeight = size.height.toFloat().coerceAtLeast(1f)
                    fun map(position: Offset): StrokePoint = StrokePoint(
                        x = (position.x / viewWidth * CanvasSpec.WIDTH).coerceIn(0f, CanvasSpec.WIDTH.toFloat()),
                        y = (position.y / viewHeight * logicalHeight).coerceIn(0f, logicalHeight),
                    )
                    currentStart(map(down.position))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            currentEnd()
                            break
                        }
                        if (!change.pressed) {
                            change.consume()
                            currentEnd()
                            break
                        }
                        if (change.position != change.previousPosition) {
                            currentMove(map(change.position))
                            change.consume()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(paperStyle.argb))
            if (backgroundImage != null) {
                val fit = ImageFit.fitCenter(
                    srcWidth = backgroundImage.width,
                    srcHeight = backgroundImage.height,
                    dstWidth = size.width,
                    dstHeight = size.height,
                )
                drawImage(
                    image = backgroundImage,
                    dstOffset = IntOffset(fit.left.roundToInt(), fit.top.roundToInt()),
                    dstSize = IntSize(
                        width = fit.width.roundToInt().coerceAtLeast(1),
                        height = fit.height.roundToInt().coerceAtLeast(1),
                    ),
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            val scale = size.width / CanvasSpec.WIDTH
            document.strokes.forEach { drawStroke(it, scale) }
            activeStroke?.let { drawStroke(it, scale) }
        }
    }
}

/** 单条笔画的路径平滑算法与 [com.zenkit.paint.data.DrawingRenderer] 保持一致：相邻点用中点二次贝塞尔衔接。 */
private fun DrawScope.drawStroke(stroke: Stroke, scale: Float) {
    if (stroke.points.isEmpty()) return
    val points = stroke.points.map { Offset(it.x * scale, it.y * scale) }
    val width = (stroke.width * scale).coerceAtLeast(1f)
    val color = Color(stroke.colorArgb)
    val blendMode = if (stroke.tool == PaintTool.ERASER) BlendMode.Clear else BlendMode.SrcOver

    when (points.size) {
        1 -> drawCircle(
            color = color,
            radius = width / 2f,
            center = points[0],
            blendMode = blendMode,
        )

        2 -> drawLine(
            color = color,
            start = points[0],
            end = points[1],
            strokeWidth = width,
            cap = StrokeCap.Round,
            blendMode = blendMode,
        )

        else -> {
            val path = Path()
            path.moveTo(points[0].x, points[0].y)
            for (index in 1 until points.size - 1) {
                val control = points[index]
                val next = points[index + 1]
                val mid = Offset((control.x + next.x) / 2f, (control.y + next.y) / 2f)
                path.quadraticTo(control.x, control.y, mid.x, mid.y)
            }
            path.lineTo(points.last().x, points.last().y)
            drawPath(
                path = path,
                color = color,
                style = StrokeStyle(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                blendMode = blendMode,
            )
        }
    }
}
