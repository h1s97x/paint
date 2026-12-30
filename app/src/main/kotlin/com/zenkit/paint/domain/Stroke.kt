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
 *
 * [widths] 是可选的逐点宽度（速度变宽笔迹）：与 [points] 一一对应时按逐段线宽渲染，
 * 为空表示整笔等宽（兼容旧笔迹、旧草稿与既有测试）。
 */
data class Stroke(
    val tool: PaintTool,
    val colorArgb: Int,
    val width: Float,
    val points: List<StrokePoint>,
    val widths: List<Float> = emptyList(),
) {
    /** 是否带逐点宽度：只有与点数一一对应时才生效，否则整笔退回等宽。 */
    val hasVariableWidth: Boolean get() = widths.isNotEmpty() && widths.size == points.size

    /** 第 [index] 个采样点的线宽；逐点宽度缺失或非法时退回整笔宽度。 */
    fun widthAt(index: Int): Float {
        if (!hasVariableWidth || index !in widths.indices) return width
        val value = widths[index]
        return if (value.isFinite() && value > 0f) value else width
    }

    /** 第 [index] 段（点 [index] → 点 [index] + 1）的线宽：取两端平均，保证相邻段平滑衔接。 */
    fun segmentWidth(index: Int): Float = (widthAt(index) + widthAt(index + 1)) / 2f
}
