package com.zenkit.paint.domain

/** 外观主题模式：跟随系统 / 浅色 / 深色。 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** 画图本地设置：外观模式、纸面风格、画笔工具 / 颜色 / 粗细、首次帮助标记、画布比例、调色板历史与上次导出选项。 */
data class PaintSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val paperStyle: PaperStyle = PaperStyle.WHITE,
    val tool: PaintTool = PaintTool.PEN,
    val brushColorArgb: Int = ColorPalette.DEFAULT,
    val brushWidth: Float = BrushSizes.DEFAULT,
    val helpSeen: Boolean = false,
    val canvasRatio: CanvasRatio = CanvasRatio.DEFAULT,
    val recentColors: List<Int> = emptyList(),
    val customColors: List<Int> = emptyList(),
    val exportFormat: ExportFormat = ExportFormat.PNG,
    val exportWidth: Int = ExportOptions.DEFAULT_WIDTH,
    val exportJpegQuality: JpegQuality = JpegQuality.STANDARD,
)

/**
 * 设置编解码：以单行 key=value 字符串持久化，便于在 SharedPreferences 中稳定读写与单测。
 * 兼容早期仅保存主题名称（如 "DARK"）的旧格式；缺省 / 非法字段各自回退默认值，不整体丢弃。
 */
object SettingsCodec {
    fun encode(settings: PaintSettings): String = listOf(
        "theme=${settings.themeMode.name}",
        "paper=${settings.paperStyle.name}",
        "tool=${settings.tool.name}",
        "color=${ColorPalette.hex(settings.brushColorArgb)}",
        "width=${BrushSizes.clamp(settings.brushWidth)}",
        "help=${settings.helpSeen}",
        "ratio=${settings.canvasRatio.label}",
        "recent=${encodeColors(ColorPalette.sanitizeRecent(settings.recentColors))}",
        "custom=${encodeColors(ColorPalette.sanitizeCustom(settings.customColors))}",
        "exportFormat=${settings.exportFormat.name}",
        "exportWidth=${ExportOptions.clampWidth(settings.exportWidth)}",
        "exportJpeg=${settings.exportJpegQuality.name}",
    ).joinToString(";")

    private fun encodeColors(colors: List<Int>): String = colors.joinToString(",") { ColorPalette.hex(it) }

    private fun decodeColors(raw: String?, limit: Int): List<Int> =
        raw.orEmpty()
            .split(',')
            .mapNotNull { ColorPalette.parseHex(it) }
            .map(ColorPalette::opaque)
            .distinct()
            .take(limit)

    fun decode(raw: String?): PaintSettings {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return PaintSettings()
        // 旧格式：整串就是主题名
        if (!text.contains('=')) return PaintSettings(themeMode = ThemeMode.fromName(text))
        val fields = buildMap {
            text.split(';').forEach { part ->
                val index = part.indexOf('=')
                if (index > 0) {
                    put(part.substring(0, index).trim(), part.substring(index + 1).trim())
                }
            }
        }
        return PaintSettings(
            themeMode = ThemeMode.fromName(fields["theme"]),
            paperStyle = PaperStyle.fromName(fields["paper"]),
            tool = PaintTool.fromName(fields["tool"]),
            brushColorArgb = fields["color"]?.let(ColorPalette::parseHex) ?: ColorPalette.DEFAULT,
            brushWidth = fields["width"]?.toFloatOrNull()?.let(BrushSizes::clamp) ?: BrushSizes.DEFAULT,
            helpSeen = fields["help"]?.toBooleanStrictOrNull() ?: false,
            canvasRatio = CanvasRatio.parse(fields["ratio"]) ?: CanvasRatio.DEFAULT,
            recentColors = decodeColors(fields["recent"], ColorPalette.MAX_RECENT),
            customColors = decodeColors(fields["custom"], ColorPalette.MAX_CUSTOM),
            exportFormat = ExportFormat.fromName(fields["exportFormat"]),
            exportWidth = fields["exportWidth"]?.toIntOrNull()?.let(ExportOptions::clampWidth)
                ?: ExportOptions.DEFAULT_WIDTH,
            exportJpegQuality = JpegQuality.fromName(fields["exportJpeg"]),
        )
    }
}
