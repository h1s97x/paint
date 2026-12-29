package com.zenkit.paint.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ColorMathTest {

    @Test
    fun hsvToArgbProducesPrimaryColors() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.hsvToArgb(0f, 1f, 1f))
        assertEquals(0xFF00FF00.toInt(), ColorMath.hsvToArgb(120f, 1f, 1f))
        assertEquals(0xFF0000FF.toInt(), ColorMath.hsvToArgb(240f, 1f, 1f))
        assertEquals(0xFFFFFFFF.toInt(), ColorMath.hsvToArgb(45f, 0f, 1f))
        assertEquals(0xFF000000.toInt(), ColorMath.hsvToArgb(45f, 1f, 0f))
    }

    @Test
    fun hsvToArgbWrapsHueAndProducesOpaqueAlpha() {
        assertEquals(0xFFFF00FF.toInt(), ColorMath.hsvToArgb(-60f, 1f, 1f))
        assertEquals(0xFFFF00FF.toInt(), ColorMath.hsvToArgb(300f, 1f, 1f))
        val gray = ColorMath.hsvToArgb(0f, 0f, 0.5f)
        assertEquals(0xFF, (gray ushr 24) and 0xFF)
        assertEquals(0x80, (gray shr 16) and 0xFF)
    }

    @Test
    fun hsvConversionClampsOutOfRangeInputs() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.hsvToArgb(0f, 5f, 5f))
        assertEquals(0xFF000000.toInt(), ColorMath.hsvToArgb(0f, -1f, -1f))
    }

    @Test
    fun argbToHsvReportsHueSaturationValue() {
        val red = ColorMath.argbToHsv(0xFFFF0000.toInt())
        assertEquals(0f, red.hue, 0.01f)
        assertEquals(1f, red.saturation, 0.01f)
        assertEquals(1f, red.value, 0.01f)

        val green = ColorMath.argbToHsv(0xFF00FF00.toInt())
        assertEquals(120f, green.hue, 0.01f)

        val blue = ColorMath.argbToHsv(0xFF0000FF.toInt())
        assertEquals(240f, blue.hue, 0.01f)

        val white = ColorMath.argbToHsv(0xFFFFFFFF.toInt())
        assertEquals(0f, white.saturation, 0.01f)
        assertEquals(1f, white.value, 0.01f)

        val black = ColorMath.argbToHsv(0xFF000000.toInt())
        assertEquals(0f, black.saturation, 0.01f)
        assertEquals(0f, black.value, 0.01f)
    }

    @Test
    fun hsvRoundTripWithinOneChannelStep() {
        val samples = listOf(
            0xFFE53935.toInt(),
            0xFFFF8A1E.toInt(),
            0xFF34B45A.toInt(),
            0xFF279CF0.toInt(),
            0xFF9A4FE0.toInt(),
            0xFF8D5B3F.toInt(),
        )
        samples.forEach { original ->
            val hsv = ColorMath.argbToHsv(original)
            val roundTrip = ColorMath.hsvToArgb(hsv.hue, hsv.saturation, hsv.value)
            assertTrue(abs(red(original) - red(roundTrip)) <= 1, "R round trip failed for ${ColorPalette.hex(original)}")
            assertTrue(abs(green(original) - green(roundTrip)) <= 1, "G round trip failed for ${ColorPalette.hex(original)}")
            assertTrue(abs(blue(original) - blue(roundTrip)) <= 1, "B round trip failed for ${ColorPalette.hex(original)}")
        }
    }

    @Test
    fun palettePresetsAreOpaqueAndDistinct() {
        assertTrue(ColorPalette.presets.size >= 10)
        assertEquals(ColorPalette.presets.size, ColorPalette.presets.distinct().size)
        ColorPalette.presets.forEach { argb ->
            assertEquals(0xFF, (argb ushr 24) and 0xFF)
        }
        assertTrue(ColorPalette.DEFAULT in ColorPalette.presets)
    }

    @Test
    fun luminanceDetectsLightColors() {
        assertTrue(ColorPalette.isLight(0xFFFFFFFF.toInt()))
        assertFalse(ColorPalette.isLight(0xFF000000.toInt()))
        assertFalse(ColorPalette.isLight(0xFF1D1D1D.toInt()))
        assertTrue(ColorPalette.isLight(0xFFF6C31C.toInt()))
    }

    @Test
    fun hexFormatsAndParsesColors() {
        assertEquals("#1D1D1D", ColorPalette.hex(0xFF1D1D1D.toInt()))
        assertEquals("#FF8A1E", ColorPalette.hex(0x00FF8A1E))
        assertEquals(0xFFFFFFFF.toInt(), ColorPalette.parseHex("#fff"))
        assertEquals(0xFFFF8A1E.toInt(), ColorPalette.parseHex("FF8A1E"))
        assertEquals(0xFF12AB34.toInt(), ColorPalette.parseHex(" #12ab34 "))
        assertNull(ColorPalette.parseHex("#12"))
        assertNull(ColorPalette.parseHex("#GGGGGG"))
        assertNull(ColorPalette.parseHex(""))
        assertNotNull(ColorPalette.parseHex("#123456"))
    }

    @Test
    fun opaqueForcesFullAlpha() {
        assertEquals(0xFF123456.toInt(), ColorPalette.opaque(0x00123456))
        assertEquals(0xFF123456.toInt(), ColorPalette.opaque(0xFF123456.toInt()))
    }

    @Test
    fun hsvToArgbHandlesNaNChannelsWithoutThrowing() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.hsvToArgb(Float.NaN, 1f, 1f))
        assertEquals(0xFFFFFFFF.toInt(), ColorMath.hsvToArgb(0f, Float.NaN, 1f))
        assertEquals(0xFF000000.toInt(), ColorMath.hsvToArgb(0f, 1f, Float.NaN))
        assertEquals(0xFF000000.toInt(), ColorMath.hsvToArgb(Float.NaN, Float.NaN, Float.NaN))
    }

    @Test
    fun hsvToArgbHandlesInfiniteChannels() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.hsvToArgb(0f, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY))
        assertEquals(0xFF000000.toInt(), ColorMath.hsvToArgb(0f, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY))
    }

    private fun red(argb: Int) = (argb shr 16) and 0xFF
    private fun green(argb: Int) = (argb shr 8) and 0xFF
    private fun blue(argb: Int) = argb and 0xFF
}
