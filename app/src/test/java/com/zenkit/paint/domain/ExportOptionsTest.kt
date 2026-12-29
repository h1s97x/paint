package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExportOptionsTest {

    @Test
    fun defaultsToWhitePaperPngAtCanvasSize() {
        val options = ExportOptions()
        assertEquals(ExportFormat.PNG, options.format)
        assertEquals(1080, options.clampedWidth)
        assertEquals(1440, options.height)
        assertEquals(PaperStyle.WHITE.argb, options.paperColorFor(PaperStyle.WHITE))
    }

    @Test
    fun heightFollowsThreeToFourAspectRatio() {
        assertEquals(960, ExportOptions(width = 720).height)
        assertEquals(1440, ExportOptions(width = 1080).height)
        assertEquals(1920, ExportOptions(width = 1440).height)
        assertEquals(2880, ExportOptions(width = 2160).height)
    }

    @Test
    fun widthIsClampedToSafeRange() {
        assertEquals(ExportOptions.MIN_WIDTH, ExportOptions(width = 10).clampedWidth)
        assertEquals(ExportOptions.MIN_WIDTH, ExportOptions(width = -100).clampedWidth)
        assertEquals(ExportOptions.MAX_WIDTH, ExportOptions(width = 99999).clampedWidth)
        assertEquals(360, ExportOptions(width = 10).height)
    }

    @Test
    fun transparentFormatIgnoresPaperStyle() {
        val transparent = ExportOptions(format = ExportFormat.PNG_TRANSPARENT)
        assertNull(transparent.paperColorFor(PaperStyle.WHITE))
        assertNull(transparent.paperColorFor(PaperStyle.DARK))
        assertEquals(PaperStyle.DARK.argb, ExportOptions(format = ExportFormat.JPG).paperColorFor(PaperStyle.DARK))
        assertEquals("jpg", ExportFormat.JPG.extension)
        assertEquals("image/jpeg", ExportFormat.JPG.mimeType)
        assertEquals("png", ExportFormat.PNG_TRANSPARENT.extension)
        assertEquals("image/png", ExportFormat.PNG_TRANSPARENT.mimeType)
        assertTrue(ExportFormat.PNG_TRANSPARENT.supportsTransparency)
    }

    @Test
    fun formatFromNameIsCaseSensitiveAndFallsBack() {
        assertEquals(ExportFormat.JPG, ExportFormat.fromName("JPG"))
        assertEquals(ExportFormat.PNG, ExportFormat.fromName("jpg"))
        assertEquals(ExportFormat.PNG, ExportFormat.fromName(null))
    }

    @Test
    fun presetWidthsAreValidAndWithinBounds() {
        assertTrue(ExportOptions.PRESET_WIDTHS.isNotEmpty())
        ExportOptions.PRESET_WIDTHS.forEach { width ->
            assertEquals(width, ExportOptions.clampWidth(width))
        }
    }
}
