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
        assertEquals(480, ExportOptions(width = 10).height)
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

    @Test
    fun heightFollowsCustomCanvasRatio() {
        val square = CanvasRatio.create(1, 1)!!
        val wide = CanvasRatio.create(16, 9)!!
        val landscape = CanvasRatio.create(4, 3)!!
        val tall = CanvasRatio.create(9, 16)!!
        assertEquals(1080, ExportOptions(width = 1080, canvasRatio = square).height)
        assertEquals(608, ExportOptions(width = 1080, canvasRatio = wide).height)
        assertEquals(810, ExportOptions(width = 1080, canvasRatio = landscape).height)
        assertEquals(1920, ExportOptions(width = 1080, canvasRatio = tall).height)
        assertEquals(720, ExportOptions(width = 720, canvasRatio = square).height)
        assertEquals(1440, ExportOptions(width = 1440, canvasRatio = square).height)
    }

    @Test
    fun jpegQualityTiersIncreaseAndFallBackToStandard() {
        assertEquals(JpegQuality.STANDARD, ExportOptions().jpegQuality)
        assertEquals(JpegQuality.STANDARD, JpegQuality.fromName(null))
        assertEquals(JpegQuality.STANDARD, JpegQuality.fromName("high"))
        assertEquals(JpegQuality.LOW, JpegQuality.fromName("LOW"))
        assertEquals(JpegQuality.HIGH, JpegQuality.fromName("HIGH"))
        assertTrue(JpegQuality.LOW.percent < JpegQuality.STANDARD.percent)
        assertTrue(JpegQuality.STANDARD.percent < JpegQuality.HIGH.percent)
        JpegQuality.entries.forEach { quality ->
            assertTrue(quality.percent in 1..100)
            assertTrue(quality.label.isNotBlank())
            assertTrue(quality.hint.isNotBlank())
        }
    }

    @Test
    fun exportOptionsCarryJpegQualityAndWidth() {
        val options = ExportOptions(
            format = ExportFormat.JPG,
            width = 1440,
            canvasRatio = CanvasRatio.create(1, 1)!!,
            jpegQuality = JpegQuality.HIGH,
        )
        assertEquals(ExportFormat.JPG, options.format)
        assertEquals(1440, options.clampedWidth)
        assertEquals(1440, options.height)
        assertEquals(JpegQuality.HIGH.percent, options.jpegQualityPercent)
        assertEquals(JpegQuality.LOW.percent, ExportOptions(jpegQuality = JpegQuality.LOW).jpegQualityPercent)
    }

    @Test
    fun customRatioHeightUsesClampedWidth() {
        val square = CanvasRatio.create(1, 1)!!
        val options = ExportOptions(width = 10, canvasRatio = square)
        assertEquals(ExportOptions.MIN_WIDTH, options.clampedWidth)
        assertEquals(ExportOptions.MIN_WIDTH, options.height)
        assertEquals(ExportOptions.MAX_WIDTH, ExportOptions(width = 99999, canvasRatio = square).height)
    }

    @Test
    fun webpFormatHasCorrectMetadataAndUsesQuality() {
        assertEquals("webp", ExportFormat.WEBP.extension)
        assertEquals("image/webp", ExportFormat.WEBP.mimeType)
        assertTrue(!ExportFormat.WEBP.supportsTransparency)
        assertEquals(ExportFormat.WEBP, ExportFormat.fromName("WEBP"))
        assertEquals(PaperStyle.CREAM.argb, ExportOptions(format = ExportFormat.WEBP).paperColorFor(PaperStyle.CREAM))
        val options = ExportOptions(format = ExportFormat.WEBP, jpegQuality = JpegQuality.LOW)
        assertEquals(JpegQuality.LOW.percent, options.jpegQualityPercent)

        assertTrue(ExportFormat.JPG.usesQuality)
        assertTrue(ExportFormat.WEBP.usesQuality)
        assertTrue(!ExportFormat.PNG.usesQuality)
        assertTrue(!ExportFormat.PNG_TRANSPARENT.usesQuality)
        assertEquals(listOf(ExportFormat.JPG, ExportFormat.WEBP), ExportFormat.entries.filter { it.usesQuality })
        assertEquals(
            listOf(ExportFormat.PNG, ExportFormat.PNG_TRANSPARENT),
            ExportFormat.entries.filterNot { it.usesQuality },
        )
    }
}
