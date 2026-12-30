package com.zenkit.paint.domain

/**
 * 画布视图变换：双指缩放与平移的纯数据模型（只描述视图，不改动文档内容）。
 *
 * [scale] 是相对「画布适应视图」基准的放大倍数，[offsetX] / [offsetY] 是视图像素偏移。
 * 约束：倍数限制在 [MIN_SCALE]..[MAX_SCALE]；画布始终盖住视图（放大后最多把画布边缘推到视图边缘），
 * 因此不会出现画布外的空白区域。非有限输入一律回退到安全值，不污染状态。
 */
data class CanvasTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    /** 是否为未缩放、未平移的初始视图。 */
    val isIdentity: Boolean get() = scale == 1f && offsetX == 0f && offsetY == 0f

    /** 把倍数与偏移夹到合法范围；视图尺寸非法时回到初始视图。 */
    fun coerced(viewWidth: Float, viewHeight: Float): CanvasTransform {
        if (!viewWidth.isFinite() || !viewHeight.isFinite() || viewWidth <= 0f || viewHeight <= 0f) return IDENTITY
        val safeScale = if (scale.isFinite()) scale.coerceIn(MIN_SCALE, MAX_SCALE) else 1f
        val minX = viewWidth * (1f - safeScale)
        val minY = viewHeight * (1f - safeScale)
        val safeX = if (offsetX.isFinite()) offsetX.coerceIn(minX, 0f) else 0f
        val safeY = if (offsetY.isFinite()) offsetY.coerceIn(minY, 0f) else 0f
        return copy(scale = safeScale, offsetX = safeX, offsetY = safeY)
    }

    /** 以视图内某点为焦点缩放：焦点下的画布内容保持不动；[factor] 为本次相对倍数。 */
    fun zoomBy(
        factor: Float,
        focusX: Float,
        focusY: Float,
        viewWidth: Float,
        viewHeight: Float,
    ): CanvasTransform {
        val base = coerced(viewWidth, viewHeight)
        if (!factor.isFinite() || factor <= 0f || !focusX.isFinite() || !focusY.isFinite()) return base
        val next = (base.scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val ratio = next / base.scale
        val nextX = focusX - (focusX - base.offsetX) * ratio
        val nextY = focusY - (focusY - base.offsetY) * ratio
        return base.copy(scale = next, offsetX = nextX, offsetY = nextY).coerced(viewWidth, viewHeight)
    }

    /** 按视图像素平移，并夹到「画布盖住视图」的边界。 */
    fun panBy(dx: Float, dy: Float, viewWidth: Float, viewHeight: Float): CanvasTransform {
        val base = coerced(viewWidth, viewHeight)
        if (!dx.isFinite() || !dy.isFinite()) return base
        return base.copy(offsetX = base.offsetX + dx, offsetY = base.offsetY + dy)
            .coerced(viewWidth, viewHeight)
    }

    /**
     * 视图坐标 → 逻辑画布坐标（不夹取，边界夹取由会话层负责）。
     * 未缩放时与「按视图尺寸等比映射」完全一致，因此单指绘制行为不变。
     */
    fun toLogical(
        viewX: Float,
        viewY: Float,
        viewWidth: Float,
        viewHeight: Float,
        logicalWidth: Float,
        logicalHeight: Float,
    ): StrokePoint {
        val safeScale = if (scale.isFinite() && scale > 0f) scale else 1f
        val safeWidth = if (viewWidth.isFinite() && viewWidth > 0f) viewWidth else 1f
        val safeHeight = if (viewHeight.isFinite() && viewHeight > 0f) viewHeight else 1f
        return StrokePoint(
            x = ((viewX - offsetX) / safeScale / safeWidth) * logicalWidth,
            y = ((viewY - offsetY) / safeScale / safeHeight) * logicalHeight,
        )
    }

    companion object {
        /** 最小倍数：1 倍即画布刚好铺满视图，不支持缩小露出画布外区域。 */
        const val MIN_SCALE = 1f

        /** 最大倍数：8 倍足以看清细节，又不会让单笔画布占用过多内存。 */
        const val MAX_SCALE = 8f

        val IDENTITY = CanvasTransform()
    }
}
