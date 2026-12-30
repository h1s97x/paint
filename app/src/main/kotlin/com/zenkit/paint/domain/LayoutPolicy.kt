package com.zenkit.paint.domain

/** 响应式布局规则：窄屏纵向（画布 + 底部工具面板），宽屏（>= 600dp，横屏 / 平板）改为左侧画布 + 右侧工具面板。 */
object LayoutPolicy {

    const val WIDE_BREAKPOINT_DP = 600f
    const val SIDE_PANEL_WIDTH_DP = 340f

    fun isWide(widthDp: Float): Boolean = widthDp >= WIDE_BREAKPOINT_DP

    /** 宽屏侧栏宽度：固定 340dp，但不超过总宽的 42%，避免小尺寸横屏把画布挤没。 */
    fun sidePanelWidth(totalWidthDp: Float): Float {
        if (!totalWidthDp.isFinite() || totalWidthDp <= 0f) return 0f
        return SIDE_PANEL_WIDTH_DP.coerceAtMost(totalWidthDp * 0.42f)
    }

    /** 在可用区域内按画布宽高比约束最大可绘制宽度，宽高任一受限都不越界；默认 3:4。 */
    fun canvasWidth(
        contentWidthDp: Float,
        contentHeightDp: Float,
        aspectRatio: Float = CanvasSpec.ASPECT_RATIO,
    ): Float {
        if (!contentWidthDp.isFinite() || !contentHeightDp.isFinite()) return 0f
        if (contentWidthDp <= 0f || contentHeightDp <= 0f) return 0f
        val ratio = if (aspectRatio.isFinite() && aspectRatio > 0f) aspectRatio else CanvasSpec.ASPECT_RATIO
        return minOf(contentWidthDp, contentHeightDp * ratio)
    }
}
