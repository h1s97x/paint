package com.zenkit.paint.data

import android.content.Context
import android.content.SharedPreferences
import com.zenkit.paint.domain.PaintSettings
import com.zenkit.paint.domain.SettingsCodec
import com.zenkit.paint.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 画图本地设置（外观模式）的 SharedPreferences 持久化。 */
class PaintSettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(SettingsCodec.decode(prefs.getString(KEY_SETTINGS, null)))
    val settings: StateFlow<PaintSettings> = _settings.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        val current = _settings.value
        if (current.themeMode == mode) return
        val next = current.copy(themeMode = mode)
        prefs.edit().putString(KEY_SETTINGS, SettingsCodec.encode(next)).apply()
        _settings.value = next
    }

    companion object {
        const val PREFS_NAME = "paint_settings"
        const val KEY_SETTINGS = "settings"
    }
}
