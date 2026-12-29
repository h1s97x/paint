package com.zenkit.paint.domain

/** 源图坐标系中的一个点。 */
data class ImagePoint(
    val x: Float,
    val y: Float,
)

/**
 * 图片 EXIF 方向（1–8）及其纯几何换算：
 * [transform] 把源图坐标映射到正向显示后的坐标，[swapsDimensions] 标明输出宽高是否互换。
 * 供 Android 8.x 底图解码时构造旋转矩阵，也便于 JVM 单测覆盖各方向。
 */
enum class ExifOrientation {
    NORMAL,
    FLIP_HORIZONTAL,
    ROTATE_180,
    FLIP_VERTICAL,
    TRANSPOSE,
    ROTATE_90,
    TRANSVERSE,
    ROTATE_270,
    ;

    /** 旋转 90 / 270 度或主对角线转置时，输出宽高需要互换。 */
    val swapsDimensions: Boolean
        get() = this == TRANSPOSE || this == ROTATE_90 || this == TRANSVERSE || this == ROTATE_270

    /**
     * 把源图内 (x, y)（源图宽 [width]、高 [height]）映射到正向显示后的坐标。
     * 输出画布尺寸在 [swapsDimensions] 为 true 时为 height × width，否则为 width × height。
     */
    fun transform(x: Float, y: Float, width: Float, height: Float): ImagePoint = when (this) {
        NORMAL -> ImagePoint(x, y)
        FLIP_HORIZONTAL -> ImagePoint(width - x, y)
        ROTATE_180 -> ImagePoint(width - x, height - y)
        FLIP_VERTICAL -> ImagePoint(x, height - y)
        TRANSPOSE -> ImagePoint(y, x)
        ROTATE_90 -> ImagePoint(height - y, x)
        TRANSVERSE -> ImagePoint(height - y, width - x)
        ROTATE_270 -> ImagePoint(y, width - x)
    }

    companion object {
        const val TAG_NORMAL = 1
        const val TAG_FLIP_HORIZONTAL = 2
        const val TAG_ROTATE_180 = 3
        const val TAG_FLIP_VERTICAL = 4
        const val TAG_TRANSPOSE = 5
        const val TAG_ROTATE_90 = 6
        const val TAG_TRANSVERSE = 7
        const val TAG_ROTATE_270 = 8

        /** 未知或缺失的 EXIF 方向值一律按正向处理。 */
        fun fromExifTag(tag: Int): ExifOrientation = when (tag) {
            TAG_FLIP_HORIZONTAL -> FLIP_HORIZONTAL
            TAG_ROTATE_180 -> ROTATE_180
            TAG_FLIP_VERTICAL -> FLIP_VERTICAL
            TAG_TRANSPOSE -> TRANSPOSE
            TAG_ROTATE_90 -> ROTATE_90
            TAG_TRANSVERSE -> TRANSVERSE
            TAG_ROTATE_270 -> ROTATE_270
            else -> NORMAL
        }
    }
}
