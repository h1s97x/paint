package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PaperStyleTest {

    @Test
    fun paperColorsAreOpaqueAndStable() {
        assertEquals(0xFFFFFFFF.toInt(), PaperStyle.WHITE.argb)
        assertEquals(0xFFF7F1E4.toInt(), PaperStyle.CREAM.argb)
        assertEquals(0xFF1E2026.toInt(), PaperStyle.DARK.argb)
    }

    @Test
    fun onlyDarkPaperIsDark() {
        assertFalse(PaperStyle.WHITE.isDark)
        assertFalse(PaperStyle.CREAM.isDark)
        assertTrue(PaperStyle.DARK.isDark)
    }

    @Test
    fun fromNameIsCaseSensitiveAndFallsBackToWhite() {
        assertEquals(PaperStyle.CREAM, PaperStyle.fromName("CREAM"))
        assertEquals(PaperStyle.WHITE, PaperStyle.fromName("cream"))
        assertEquals(PaperStyle.WHITE, PaperStyle.fromName(null))
        assertEquals(PaperStyle.WHITE, PaperStyle.fromName("UNKNOWN"))
    }
}
