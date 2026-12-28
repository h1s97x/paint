package com.zenkit.paint.domain

/** 外观主题模式：跟随系统 / 浅色 / 深色。 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** 画图本地设置（当前仅外观模式）。 */
data class PaintSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

/** 设置编解码：以单行字符串持久化，便于在 SharedPreferences 中稳定读写与单测。 */
object SettingsCodec {
    fun encode(settings: PaintSettings): String = settings.themeMode.name

    fun decode(raw: String?): PaintSettings =
        PaintSettings(themeMode = ThemeMode.fromName(raw?.trim()))
}
