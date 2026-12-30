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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.zenkit.paint.domain.CanvasSpec
import com.zenkit.paint.domain.CanvasTransform
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ImageFit
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.Stroke
import com.zenkit.paint.domain.StrokeGeometry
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
 *
 * 手势：单指绘制（行为不变）；第二根手指按下即取消正在绘制的一笔并进入双指缩放 / 平移，
 * 手势期间不再落笔，全部手指抬起后才恢复单指绘制。视图变换由 [transform] 传入、增量通过 [onTransform] 回报。
 *
 * 落笔与移动回调会带上触摸事件时间戳，界面层据此计算运笔速度、生成逐点宽度（速度变宽笔迹）。
 */
@Composable
fun DrawingCanvas(
    background: Bitmap?,
    document: DrawingDocument,
    activeStroke: Stroke?,
    onStrokeStart: (StrokePoint, Long) -> Unit,
    onStrokeMove: (StrokePoint, Long) -> Unit,
    onStrokeEnd: () -> Unit,
    modifier: Modifier = Modifier,
    paperStyle: PaperStyle = PaperStyle.WHITE,
    stateDescription: String = "",
    transform: CanvasTransform = CanvasTransform.IDENTITY,
    onStrokeCancel: () -> Unit = {},
    onTransform: (zoom: Float, focus: Offset, pan: Offset, viewWidth: Float, viewHeight: Float) -> Unit =
        { _, _, _, _, _ -> },
) {
    val backgroundImage = remember(background) { background?.asImageBitmap() }
    val currentStart by rememberUpdatedState(onStrokeStart)
    val currentMove by rememberUpdatedState(onStrokeMove)
    val currentEnd by rememberUpdatedState(onStrokeEnd)
    val currentCancel by rememberUpdatedState(onStrokeCancel)
    val currentTransform by rememberUpdatedState(transform)
    val currentOnTransform by rememberUpdatedState(onTransform)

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
                val logicalWidth = CanvasSpec.WIDTH.toFloat()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val viewWidth = size.width.toFloat().coerceAtLeast(1f)
                    val viewHeight = size.height.toFloat().coerceAtLeast(1f)

                    fun map(position: Offset): StrokePoint {
                        val logical = currentTransform.toLogical(
                            viewX = position.x,
                            viewY = position.y,
                            viewWidth = viewWidth,
                            viewHeight = viewHeight,
                            logicalWidth = logicalWidth,
                            logicalHeight = logicalHeight,
                        )
                        return StrokePoint(
                            x = logical.x.coerceIn(0f, logicalWidth),
                            y = logical.y.coerceIn(0f, logicalHeight),
                        )
                    }

                    currentStart(map(down.position), down.uptimeMillis)
                    down.consume()
                    var transforming = false
                    var previousCentroid: Offset? = null
                    var previousSpread: Float? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (!transforming) currentEnd()
                            break
                        }
                        if (pressed.size >= 2) {
                            // 第二根手指按下：丢弃正在绘制的一笔，转入双指缩放 / 平移
                            if (!transforming) {
                                transforming = true
                                currentCancel()
                            }
                            val centroid = pressed.fold(Offset.Zero) { acc, change -> acc + change.position } /
                                pressed.size.toFloat()
                            val spread = pressed.map { (it.position - centroid).getDistance() }.average().toFloat()
                            val lastCentroid = previousCentroid
                            val lastSpread = previousSpread
                            if (lastCentroid != null && lastSpread != null) {
                                val zoom = if (lastSpread > 0f && spread > 0f) spread / lastSpread else 1f
                                currentOnTransform(zoom, centroid, centroid - lastCentroid, viewWidth, viewHeight)
                            }
                            previousCentroid = centroid
                            previousSpread = spread
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        previousCentroid = null
                        previousSpread = null
                        if (transforming) {
                            // 缩放手势收尾阶段（只剩一根手指）不再落笔，等全部抬起
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            change?.consume()
                            currentEnd()
                            break
                        }
                        if (change.position != change.previousPosition) {
                            currentMove(map(change.position), change.uptimeMillis)
                            change.consume()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            withTransform({
                translate(transform.offsetX, transform.offsetY)
                scale(transform.scale, transform.scale, Offset.Zero)
            }) {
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
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            withTransform({
                translate(transform.offsetX, transform.offsetY)
                scale(transform.scale, transform.scale, Offset.Zero)
            }) {
                val scale = size.width / CanvasSpec.WIDTH
                document.strokes.forEach { drawStroke(it, scale) }
                activeStroke?.let { drawStroke(it, scale) }
            }
        }
    }
}

/** 单条笔画按 [StrokeGeometry] 绘制，与 [com.zenkit.paint.data.DrawingRenderer] 共用同一套几何拆解，保证预览与导出一致。 */
private fun DrawScope.drawStroke(stroke: Stroke, scale: Float) {
    val geometry = StrokeGeometry.of(stroke) ?: return
    val color = Color(stroke.colorArgb)
    val blendMode = if (stroke.tool == PaintTool.ERASER) BlendMode.Clear else BlendMode.SrcOver

    when (geometry) {
        is StrokeGeometry.Dot -> drawCircle(
            color = color,
            radius = (geometry.radius * 2f * scale).coerceAtLeast(1f) / 2f,
            center = Offset(geometry.center.x * scale, geometry.center.y * scale),
            blendMode = blendMode,
        )

        is StrokeGeometry.VariableSegments -> geometry.segments.forEach { segment ->
            drawLine(
                color = color,
                start = Offset(segment.start.x * scale, segment.start.y * scale),
                end = Offset(segment.end.x * scale, segment.end.y * scale),
                strokeWidth = (segment.width * scale).coerceAtLeast(1f),
                cap = StrokeCap.Round,
                blendMode = blendMode,
            )
        }

        is StrokeGeometry.Uniform -> {
            val path = Path()
            geometry.commands.forEach { command ->
                when (command) {
                    is StrokeGeometry.Command.MoveTo -> path.moveTo(command.x * scale, command.y * scale)
                    is StrokeGeometry.Command.LineTo -> path.lineTo(command.x * scale, command.y * scale)
                    is StrokeGeometry.Command.QuadTo -> path.quadraticTo(
                        command.controlX * scale,
                        command.controlY * scale,
                        command.endX * scale,
                        command.endY * scale,
                    )

                    is StrokeGeometry.Command.CubicTo -> path.cubicTo(
                        command.control1X * scale,
                        command.control1Y * scale,
                        command.control2X * scale,
                        command.control2Y * scale,
                        command.endX * scale,
                        command.endY * scale,
                    )

                    is StrokeGeometry.Command.Close -> path.close()
                }
            }
            drawPath(
                path = path,
                color = color,
                style = StrokeStyle(
                    width = (geometry.width * scale).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
                blendMode = blendMode,
            )
        }
    }
}
