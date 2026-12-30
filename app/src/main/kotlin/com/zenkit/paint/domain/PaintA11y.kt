package com.zenkit.paint.domain

import kotlin.math.roundToInt

/** 无障碍朗读文案：把画布状态、工具、颜色与笔宽翻译成简短中文，供 TalkBack 等读屏使用。 */
object PaintA11y {

    private val presetNames: Map<Int, String> = mapOf(
        0xFF1D1D1D.toInt() to "墨黑",
        0xFF6B6B70.toInt() to "深灰",
        0xFFFFFFFF.toInt() to "纯白",
        0xFFE53935.toInt() to "朱红",
        0xFFFF8A1E.toInt() to "暖橙",
        0xFFF6C31C.toInt() to "明黄",
        0xFF34B45A.toInt() to "草绿",
        0xFF12AD93.toInt() to "青绿",
        0xFF279CF0.toInt() to "湖蓝",
        0xFF5B5FE6.toInt() to "靛蓝",
        0xFF9A4FE0.toInt() to "紫罗兰",
        0xFFE85A9E.toInt() to "桃粉",
        0xFF8D5B3F.toInt() to "棕褐",
    )

    fun paperName(style: PaperStyle): String = when (style) {
        PaperStyle.WHITE -> "白纸"
        PaperStyle.CREAM -> "米黄纸"
        PaperStyle.DARK -> "深色纸"
    }

    fun toolName(tool: PaintTool): String = when (tool) {
        PaintTool.PEN -> "画笔"
        PaintTool.ERASER -> "橡皮"
        PaintTool.LINE -> "直线"
        PaintTool.RECTANGLE -> "矩形"
        PaintTool.ELLIPSE -> "椭圆"
    }

    /** 预设色返回中文名 + 十六进制；自定义色只读十六进制；忽略透明度差异。 */
    fun colorName(argb: Int): String {
        val opaque = ColorPalette.opaque(argb)
        val hex = ColorPalette.hex(opaque)
        return presetNames[opaque]?.let { "$it（$hex）" } ?: hex
    }

    fun brushWidthLabel(width: Float): String = "笔宽 ${BrushSizes.clamp(width).roundToInt()} 像素"

    fun ratioLabel(ratio: CanvasRatio): String = "画布比例 ${ratio.label}"

    fun canvasSummary(
        strokeCount: Int,
        hasBackground: Boolean,
        paperStyle: PaperStyle,
        tool: PaintTool,
        colorArgb: Int,
        brushWidth: Float,
        canvasRatio: CanvasRatio = CanvasRatio.DEFAULT,
    ): String {
        val safeCount = strokeCount.coerceAtLeast(0)
        val content = if (safeCount == 0) "空白" else "已有 $safeCount 笔"
        val background = if (hasBackground) "，有底图" else ""
        return buildString {
            append("画图画布，")
            append(paperName(paperStyle))
            append('，')
            append(ratioLabel(canvasRatio))
            append('，')
            append(content)
            append(background)
            append("，当前")
            append(toolName(tool))
            append("，颜色")
            append(colorName(colorArgb))
            append('，')
            append(brushWidthLabel(brushWidth))
        }
    }
}
