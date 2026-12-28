package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsCodecTest {

    @Test
    fun defaultSettingsAreSystemTheme() {
        assertEquals(PaintSettings(ThemeMode.SYSTEM), SettingsCodec.decode(null))
        assertEquals(PaintSettings(ThemeMode.SYSTEM), SettingsCodec.decode(""))
        assertEquals(PaintSettings(ThemeMode.SYSTEM), SettingsCodec.decode("UNKNOWN"))
    }

    @Test
    fun allThemeModesRoundTrip() {
        ThemeMode.entries.forEach { mode ->
            val settings = PaintSettings(themeMode = mode)
            val encoded = SettingsCodec.encode(settings)
            assertEquals(mode.name, encoded)
            assertEquals(settings, SettingsCodec.decode(encoded))
        }
    }

    @Test
    fun decodeTrimsWhitespace() {
        assertEquals(PaintSettings(ThemeMode.DARK), SettingsCodec.decode("  DARK \n"))
    }

    @Test
    fun fromNameIsCaseSensitiveAndFallsBack() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(null))
    }
}
