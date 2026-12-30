package com.zenkit.paint.domain

import kotlin.math.roundToInt

/** 压缩质量档位：仅导出 JPEG 与 WebP 时生效，PNG 始终无损编码。 */
enum class JpegQuality(
    val percent: Int,
    val label: String,
    val hint: String,
) {
    LOW(70, "低", "体积更小，适合快速分享"),
    STANDARD(85, "标准", "画质与体积均衡"),
    HIGH(95, "高", "画质优先，文件更大"),
    ;

    companion object {
        fun fromName(name: String?): JpegQuality = entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

/**
 * 导出图片格式：白底 / 纸面底色 PNG、透明底 PNG、JPEG 与 WebP（JPEG / WebP 始终合成不透明纸面）。
 * [usesQuality] 为 true 的格式会按所选质量档位有损压缩，其余格式始终无损。
 */
enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val supportsTransparency: Boolean,
    val usesQuality: Boolean,
) {
    PNG(ExportNaming.EXTENSION, ExportNaming.MIME, false, false),
    PNG_TRANSPARENT("png", ExportNaming.MIME, true, false),
    JPG("jpg", "image/jpeg", false, true),
    WEBP("webp", "image/webp", false, true),
    ;

    companion object {
        fun fromName(name: String?): ExportFormat = entries.firstOrNull { it.name == name } ?: PNG
    }
}

/**
 * 导出规格：格式 + 输出宽度 + 画布比例（高度按所选比例推算，默认 3:4）。
 * 宽度限制在 360–2160 之间，避免过大位图导致低内存设备导出失败。
 */
data class ExportOptions(
    val format: ExportFormat = ExportFormat.PNG,
    val width: Int = DEFAULT_WIDTH,
    val canvasRatio: CanvasRatio = CanvasRatio.DEFAULT,
    val jpegQuality: JpegQuality = JpegQuality.STANDARD,
) {
    val clampedWidth: Int get() = clampWidth(width)

    /** 实际传给 JPEG / WebP 编码器的质量百分比（0–100），PNG 导出忽略该值。 */
    val jpegQualityPercent: Int get() = jpegQuality.percent

    val height: Int
        get() = (clampedWidth.toDouble() * canvasRatio.height / canvasRatio.width).roundToInt().coerceAtLeast(1)

    /** 透明底导出不绘制纸面，其余格式使用当前纸面风格颜色。 */
    fun paperColorFor(paperStyle: PaperStyle): Int? =
        if (format.supportsTransparency) null else paperStyle.argb

    companion object {
        const val MIN_WIDTH = 360
        const val MAX_WIDTH = 2160
        const val DEFAULT_WIDTH = CanvasSpec.WIDTH
        val PRESET_WIDTHS: List<Int> = listOf(720, 1080, 1440, 2160)

        fun clampWidth(width: Int): Int = width.coerceIn(MIN_WIDTH, MAX_WIDTH)
    }
}
