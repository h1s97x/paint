package com.zenkit.paint.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Build
import com.zenkit.paint.domain.CanvasSpec
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ImageFit
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.Stroke
import com.zenkit.paint.domain.StrokeGeometry
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * 把文档离屏渲染为 Bitmap：纸面（[paperColorArgb]，传 null 表示透明底）→ 底图（等比居中）→ 笔画图层。
 * 笔画单独画在一张透明图层上，橡皮擦用 CLEAR 混合擦除该层像素，露出下方底图 / 纸面，
 * 因此屏幕预览（独立离屏图层）与导出结果表现一致。
 * 等宽笔画按中点二次贝塞尔平滑；速度变宽笔画（带逐点宽度）逐段画线，段宽取相邻采样点平均。
 * 笔画的形状拆解统一来自 [StrokeGeometry]，与屏幕画布预览共用同一套几何。
 */
object DrawingRenderer {

    fun render(
        document: DrawingDocument,
        background: Bitmap?,
        paperColorArgb: Int? = PaperStyle.WHITE.argb,
        outputWidth: Int = CanvasSpec.WIDTH,
        outputHeight: Int = CanvasSpec.HEIGHT,
    ): Bitmap {
        val width = outputWidth.coerceAtLeast(1)
        val height = outputHeight.coerceAtLeast(1)
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        if (paperColorArgb != null) {
            canvas.drawColor(paperColorArgb)
        }

        if (background != null && !background.isRecycled) {
            val fit = ImageFit.fitCenter(background.width, background.height, width.toFloat(), height.toFloat())
            val dst = RectF(fit.left, fit.top, fit.left + fit.width, fit.top + fit.height)
            canvas.drawBitmap(background, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }

        if (document.strokes.isNotEmpty()) {
            val layer = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val layerCanvas = Canvas(layer)
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                }
                val clearXfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                // 笔画坐标与宽度都以逻辑画布（1080 × 当前比例高度）为单位，按输出尺寸整体缩放
                val scaleX = width.toFloat() / CanvasSpec.WIDTH
                val scaleY = height.toFloat() / CanvasSpec.heightFor(document.canvasRatio)
                layerCanvas.save()
                try {
                    layerCanvas.scale(scaleX, scaleY)
                    document.strokes.forEach { stroke ->
                        drawStroke(layerCanvas, stroke, strokePaint, dotPaint, clearXfermode)
                    }
                } finally {
                    layerCanvas.restore()
                }
                canvas.drawBitmap(layer, 0f, 0f, null)
            } finally {
                layer.recycle()
            }
        }
        return result
    }

    fun encodePng(bitmap: Bitmap): ByteArray = encodeBitmap(bitmap, Bitmap.CompressFormat.PNG, 100, "PNG 编码失败")

    fun encodeJpg(bitmap: Bitmap, quality: Int = JpegQuality.STANDARD.percent): ByteArray =
        encodeBitmap(bitmap, Bitmap.CompressFormat.JPEG, quality.coerceIn(0, 100), "JPG 编码失败")

    /** WebP 有损编码：Android 11（API 30）起使用 WEBP_LOSSY，旧系统退回已废弃但仍可用的 WEBP。 */
    fun encodeWebp(bitmap: Bitmap, quality: Int = JpegQuality.STANDARD.percent): ByteArray {
        val compressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        return encodeBitmap(bitmap, compressFormat, quality.coerceIn(0, 100), "WebP 编码失败")
    }

    fun encode(
        bitmap: Bitmap,
        format: ExportFormat,
        jpegQualityPercent: Int = JpegQuality.STANDARD.percent,
    ): ByteArray = when (format) {
        ExportFormat.JPG -> encodeJpg(bitmap, jpegQualityPercent)
        ExportFormat.WEBP -> encodeWebp(bitmap, jpegQualityPercent)
        ExportFormat.PNG, ExportFormat.PNG_TRANSPARENT -> encodePng(bitmap)
    }

    private fun encodeBitmap(
        bitmap: Bitmap,
        compressFormat: Bitmap.CompressFormat,
        quality: Int,
        errorMessage: String,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(compressFormat, quality, out)) {
            throw IOException(errorMessage)
        }
        return out.toByteArray()
    }

    private fun drawStroke(
        canvas: Canvas,
        stroke: Stroke,
        strokePaint: Paint,
        dotPaint: Paint,
        clearXfermode: PorterDuffXfermode,
    ) {
        val geometry = StrokeGeometry.of(stroke) ?: return
        val erase = stroke.tool == PaintTool.ERASER
        val xfermode = if (erase) clearXfermode else null
        val color = if (erase) android.graphics.Color.BLACK else stroke.colorArgb

        when (geometry) {
            is StrokeGeometry.Dot -> {
                dotPaint.xfermode = xfermode
                dotPaint.color = color
                canvas.drawCircle(geometry.center.x, geometry.center.y, geometry.radius, dotPaint)
            }

            is StrokeGeometry.VariableSegments -> {
                strokePaint.xfermode = xfermode
                strokePaint.color = color
                // 速度变宽笔迹：逐段画线，圆头衔接
                geometry.segments.forEach { segment ->
                    strokePaint.strokeWidth = segment.width
                    canvas.drawLine(segment.start.x, segment.start.y, segment.end.x, segment.end.y, strokePaint)
                }
            }

            is StrokeGeometry.Uniform -> {
                strokePaint.xfermode = xfermode
                strokePaint.color = color
                strokePaint.strokeWidth = geometry.width
                val path = Path()
                geometry.commands.forEach { command ->
                    when (command) {
                        is StrokeGeometry.Command.MoveTo -> path.moveTo(command.x, command.y)
                        is StrokeGeometry.Command.LineTo -> path.lineTo(command.x, command.y)
                        is StrokeGeometry.Command.QuadTo -> path.quadTo(
                            command.controlX,
                            command.controlY,
                            command.endX,
                            command.endY,
                        )

                        is StrokeGeometry.Command.CubicTo -> path.cubicTo(
                            command.control1X,
                            command.control1Y,
                            command.control2X,
                            command.control2Y,
                            command.endX,
                            command.endY,
                        )

                        is StrokeGeometry.Command.Close -> path.close()
                    }
                }
                canvas.drawPath(path, strokePaint)
            }
        }
    }
}
