package com.zenkit.paint.domain

/** 笔粗细规则：滑杆值以逻辑像素折算，橡皮擦按笔宽放大以便擦除。 */
object BrushSizes {
    const val MIN = 4f
    const val MAX = 48f
    const val DEFAULT = 10f
    const val ERASER_SCALE = 2.5f
    const val ERASER_MAX = 120f

    fun clamp(width: Float): Float = if (width.isNaN()) DEFAULT else width.coerceIn(MIN, MAX)

    /** 实际落笔宽度：画笔为当前笔宽，橡皮擦按 [ERASER_SCALE] 放大并封顶。 */
    fun effectiveWidth(tool: PaintTool, brushWidth: Float): Float {
        val clamped = clamp(brushWidth)
        return if (tool == PaintTool.ERASER) (clamped * ERASER_SCALE).coerceAtMost(ERASER_MAX) else clamped
    }

    /** 笔宽换算为 0..1 的滑杆位置。 */
    fun fraction(width: Float): Float = (clamp(width) - MIN) / (MAX - MIN)

    /** 滑杆位置换算回笔宽；NaN 回退默认笔宽，避免污染文档与草稿。 */
    fun fromFraction(fraction: Float): Float {
        if (fraction.isNaN()) return DEFAULT
        return MIN + fraction.coerceIn(0f, 1f) * (MAX - MIN)
    }
}
