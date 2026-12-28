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
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0f || dstHeight <= 0f) {
            return FitRect(0f, 0f, dstWidth.coerceAtLeast(0f), dstHeight.coerceAtLeast(0f))
        }
        val scale = minOf(dstWidth / srcWidth, dstHeight / srcHeight)
        val width = srcWidth * scale
        val height = srcHeight * scale
        return FitRect(
            left = (dstWidth - width) / 2f,
            top = (dstHeight - height) / 2f,
            width = width,
            height = height,
        )
    }
}
