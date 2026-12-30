package com.zenkit.paint.data

import android.content.Context
import android.content.SharedPreferences
import com.zenkit.paint.domain.BrushSizes
import com.zenkit.paint.domain.CanvasRatio
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.PaintSettings
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.SettingsCodec
import com.zenkit.paint.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 画图本地设置（外观模式、画笔参数与画布比例）的 SharedPreferences 持久化。 */
class PaintSettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(SettingsCodec.decode(prefs.getString(KEY_SETTINGS, null)))
    val settings: StateFlow<PaintSettings> = _settings.asStateFlow()

    private fun update(transform: (PaintSettings) -> PaintSettings) {
        val current = _settings.value
        val next = transform(current)
        if (next == current) return
        prefs.edit().putString(KEY_SETTINGS, SettingsCodec.encode(next)).apply()
        _settings.value = next
    }

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    fun setPaperStyle(style: PaperStyle) = update { it.copy(paperStyle = style) }

    fun setBrushTool(tool: PaintTool) = update { it.copy(tool = tool) }

    fun setBrushColor(argb: Int) = update { it.copy(brushColorArgb = ColorPalette.opaque(argb)) }

    fun setBrushWidth(width: Float) = update { it.copy(brushWidth = BrushSizes.clamp(width)) }

    fun setHelpSeen(seen: Boolean) = update { it.copy(helpSeen = seen) }

    fun setCanvasRatio(ratio: CanvasRatio) = update { it.copy(canvasRatio = ratio) }

    fun setRecentColors(colors: List<Int>) = update {
        it.copy(recentColors = ColorPalette.sanitizeRecent(colors.map(ColorPalette::opaque)))
    }

    fun setCustomColors(colors: List<Int>) = update {
        it.copy(customColors = ColorPalette.sanitizeCustom(colors.map(ColorPalette::opaque)))
    }

    fun setLastExport(format: ExportFormat, width: Int, jpegQuality: JpegQuality) = update {
        it.copy(
            exportFormat = format,
            exportWidth = ExportOptions.clampWidth(width),
            exportJpegQuality = jpegQuality,
        )
    }

    companion object {
        const val PREFS_NAME = "paint_settings"
        const val KEY_SETTINGS = "settings"
    }
}
