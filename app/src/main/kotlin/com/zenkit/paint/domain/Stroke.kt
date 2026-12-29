package com.zenkit.paint.domain

/** 画笔工具：普通笔刷与橡皮擦。 */
enum class PaintTool {
    PEN,
    ERASER,
    ;

    companion object {
        fun fromName(name: String?): PaintTool = entries.firstOrNull { it.name == name } ?: PEN
    }
}

/** 逻辑画布坐标系中的一个采样点（原点在画布左上角）。 */
data class StrokePoint(
    val x: Float,
    val y: Float,
)

/**
 * 一笔完整的绘制记录。橡皮擦也以笔画形式记录，渲染时用清除混合模式擦掉下方像素（露出纸面或底图）。
 * [width] 为逻辑画布像素宽度，[colorArgb] 始终为不透明 ARGB（橡皮擦忽略颜色）。
 */
data class Stroke(
    val tool: PaintTool,
    val colorArgb: Int,
    val width: Float,
    val points: List<StrokePoint>,
)
