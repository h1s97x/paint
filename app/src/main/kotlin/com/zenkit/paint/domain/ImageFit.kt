package com.zenkit.paint.domain

/** 底图在画布中的等比居中摆放区域（逻辑画布坐标，单位像素）。 */
data class FitRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/** 等比缩放并居中（fit-center，完整显示不裁剪）的计算规则，屏幕预览与导出渲染共用。 */
object ImageFit {

    fun fitCenter(srcWidth: Int, srcHeight: Int, dstWidth: Float, dstHeight: Float): FitRect {
        val safeDstWidth = if (dstWidth.isFinite() && dstWidth > 0f) dstWidth else 0f
        val safeDstHeight = if (dstHeight.isFinite() && dstHeight > 0f) dstHeight else 0f
        if (srcWidth <= 0 || srcHeight <= 0 || safeDstWidth <= 0f || safeDstHeight <= 0f) {
            return FitRect(0f, 0f, safeDstWidth, safeDstHeight)
        }
        val scale = minOf(safeDstWidth / srcWidth, safeDstHeight / srcHeight)
        val width = srcWidth * scale
        val height = srcHeight * scale
        return FitRect(
            left = (safeDstWidth - width) / 2f,
            top = (safeDstHeight - height) / 2f,
            width = width,
            height = height,
        )
    }
}
