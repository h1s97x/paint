package com.zenkit.paint.domain

/**
 * 画布纸面风格：白纸 / 米黄纸 / 深色纸。
 * 纸面颜色同时作用于屏幕预览与导出画面，不随界面明暗主题变化，保证作品颜色所见即所得。
 */
enum class PaperStyle(val argb: Int) {
    WHITE(0xFFFFFFFF.toInt()),
    CREAM(0xFFF7F1E4.toInt()),
    DARK(0xFF1E2026.toInt()),
    ;

    val isDark: Boolean get() = ColorMath.luminance(argb) < 0.5f

    companion object {
        fun fromName(name: String?): PaperStyle = entries.firstOrNull { it.name == name } ?: WHITE
    }
}
