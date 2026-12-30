package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PaletteColorsTest {

    @Test
    fun recordRecentPrependsDeduplicatesAndMakesOpaque() {
        val red = 0xFFE53935.toInt()
        val blue = 0xFF279CF0.toInt()
        var recent = emptyList<Int>()
        recent = ColorPalette.recordRecent(recent, 0x00E53935)
        assertEquals(listOf(red), recent)
        recent = ColorPalette.recordRecent(recent, blue)
        assertEquals(listOf(blue, red), recent)
        recent = ColorPalette.recordRecent(recent, red)
        assertEquals(listOf(red, blue), recent)
    }

    @Test
    fun recordRecentKeepsMostRecentUpToLimit() {
        val colors = (1..ColorPalette.MAX_RECENT + 3).map { 0xFF000000.toInt() or it }
        var recent = emptyList<Int>()
        colors.forEach { recent = ColorPalette.recordRecent(recent, it) }
        assertEquals(ColorPalette.MAX_RECENT, recent.size)
        assertEquals(colors.takeLast(ColorPalette.MAX_RECENT).reversed(), recent)
        assertEquals(recent.distinct(), recent)
    }

    @Test
    fun addCustomPrependsNewColorsAndIgnoresDuplicates() {
        val green = 0xFF34B45A.toInt()
        val purple = 0xFF9A4FE0.toInt()
        var custom = ColorPalette.addCustom(emptyList(), 0x0034B45A)
        assertEquals(listOf(green), custom)
        custom = ColorPalette.addCustom(custom, purple)
        assertEquals(listOf(purple, green), custom)
        assertEquals(custom, ColorPalette.addCustom(custom, green))
        assertEquals(custom, ColorPalette.addCustom(custom, 0xFF34B45A.toInt()))
    }

    @Test
    fun addCustomDropsOldestWhenOverLimit() {
        val colors = (1..ColorPalette.MAX_CUSTOM + 2).map { 0xFF000000.toInt() or it }
        var custom = emptyList<Int>()
        colors.forEach { custom = ColorPalette.addCustom(custom, it) }
        assertEquals(ColorPalette.MAX_CUSTOM, custom.size)
        assertEquals(colors.last(), custom.first())
        assertFalse(colors.first() in custom)
        assertFalse(colors[1] in custom)
    }

    @Test
    fun removeCustomDeletesOnlyMatchingColor() {
        val a = 0xFF112233.toInt()
        val b = 0xFF445566.toInt()
        val custom = listOf(a, b, a)
        assertEquals(listOf(b), ColorPalette.removeCustom(custom, 0x00112233))
        assertEquals(listOf(a, b), ColorPalette.removeCustom(listOf(a, b), 0xFF000000.toInt()))
        assertTrue(ColorPalette.removeCustom(emptyList(), a).isEmpty())
    }

    @Test
    fun sanitizeTruncatesDeduplicatesAndMakesOpaque() {
        val repeated = listOf(0x00112233, 0xFF112233.toInt(), 0xFF445566.toInt())
        assertEquals(listOf(0xFF112233.toInt(), 0xFF445566.toInt()), ColorPalette.sanitizeCustom(repeated))
        val many = (1..ColorPalette.MAX_RECENT + 2).map { 0xFF000000.toInt() or it }
        assertEquals(many.take(ColorPalette.MAX_RECENT), ColorPalette.sanitizeRecent(many))
        assertEquals(emptyList(), ColorPalette.sanitizeRecent(emptyList()))
        assertEquals(emptyList(), ColorPalette.sanitizeCustom(emptyList()))
    }
}
