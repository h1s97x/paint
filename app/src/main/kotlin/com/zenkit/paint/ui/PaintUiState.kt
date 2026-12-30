package com.zenkit.paint.ui

import android.graphics.Bitmap
import com.zenkit.paint.domain.BrushSizes
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.Stroke

/** 分享事件（一次性）：界面层拿到 FileProvider Uri 后发起系统分享。 */
data class ShareRequest(
    val uri: String,
    val mimeType: String,
)

/** 画图主界面完整状态。 */
data class PaintUiState(
    val document: DrawingDocument = DrawingDocument(),
    val activeStroke: Stroke? = null,
    val tool: PaintTool = PaintTool.PEN,
    val colorArgb: Int = ColorPalette.DEFAULT,
    val brushWidth: Float = BrushSizes.DEFAULT,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val canClear: Boolean = false,
    val canvasEmpty: Boolean = true,
    val hasBackground: Boolean = false,
    val backgroundBitmap: Bitmap? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val shareRequest: ShareRequest? = null,
    /** 画布内容整体旋转时递增，用于在比例不变（如 1:1）时也强制复位视图变换。 */
    val viewRevision: Int = 0,
    val recentColors: List<Int> = emptyList(),
    val customColors: List<Int> = emptyList(),
    val lastExportFormat: ExportFormat = ExportFormat.PNG,
    val lastExportWidth: Int = ExportOptions.DEFAULT_WIDTH,
    val lastExportJpegQuality: JpegQuality = JpegQuality.STANDARD,
)
