package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsCodecTest {

    @Test
    fun defaultSettingsAreSystemTheme() {
        val defaults = PaintSettings()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertEquals(PaintTool.PEN, defaults.tool)
        assertEquals(PaperStyle.WHITE, defaults.paperStyle)
        assertEquals(false, defaults.helpSeen)
        assertEquals(ColorPalette.DEFAULT, defaults.brushColorArgb)
        assertEquals(BrushSizes.DEFAULT, defaults.brushWidth)
        assertEquals(CanvasRatio.DEFAULT, defaults.canvasRatio)
        assertEquals(defaults, SettingsCodec.decode(null))
        assertEquals(defaults, SettingsCodec.decode(""))
        assertEquals(defaults, SettingsCodec.decode("UNKNOWN"))
    }

    @Test
    fun allThemeModesRoundTrip() {
        ThemeMode.entries.forEach { mode ->
            val settings = PaintSettings(themeMode = mode)
            val encoded = SettingsCodec.encode(settings)
            assertEquals("theme=${mode.name}", encoded.substringBefore(";"))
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
        assertEquals(PaintTool.ERASER, PaintTool.fromName("ERASER"))
        assertEquals(PaintTool.PEN, PaintTool.fromName("eraser"))
        assertEquals(PaintTool.PEN, PaintTool.fromName(null))
    }

    @Test
    fun brushSettingsRoundTrip() {
        val settings = PaintSettings(
            themeMode = ThemeMode.LIGHT,
            paperStyle = PaperStyle.CREAM,
            tool = PaintTool.ERASER,
            brushColorArgb = 0xFFE53935.toInt(),
            brushWidth = 27.5f,
        )
        assertEquals(settings, SettingsCodec.decode(SettingsCodec.encode(settings)))
    }

    @Test
    fun decodeIgnoresUnknownKeysAndInvalidValues() {
        val decoded = SettingsCodec.decode("theme=DARK;paper=GLASS;tool=SPRAY;color=not-a-color;width=abc;extra=1")
        assertEquals(PaintSettings(themeMode = ThemeMode.DARK), decoded)
    }

    @Test
    fun allPaperStylesRoundTrip() {
        PaperStyle.entries.forEach { style ->
            val settings = PaintSettings(paperStyle = style)
            assertEquals(settings, SettingsCodec.decode(SettingsCodec.encode(settings)))
        }
    }

    @Test
    fun decodeClampsWidthAndMakesColorOpaque() {
        val decoded = SettingsCodec.decode("theme=SYSTEM;tool=ERASER;color=#E53935;width=999")
        assertEquals(PaintTool.ERASER, decoded.tool)
        assertEquals(0xFFE53935.toInt(), decoded.brushColorArgb)
        assertEquals(BrushSizes.MAX, decoded.brushWidth)
        assertEquals(BrushSizes.MIN, SettingsCodec.decode("width=-3").brushWidth)
    }

    @Test
    fun decodeToleratesMissingFieldsAndWhitespace() {
        val decoded = SettingsCodec.decode(" theme = LIGHT ; tool = PEN ; color = #fff ; width = 18.5 ")
        assertEquals(ThemeMode.LIGHT, decoded.themeMode)
        assertEquals(PaintTool.PEN, decoded.tool)
        assertEquals(0xFFFFFFFF.toInt(), decoded.brushColorArgb)
        assertEquals(18.5f, decoded.brushWidth)
    }

    @Test
    fun helpSeenFlagRoundTripsAndFallsBackToFalse() {
        assertEquals(PaintSettings(helpSeen = true), SettingsCodec.decode(SettingsCodec.encode(PaintSettings(helpSeen = true))))
        assertEquals(false, SettingsCodec.decode("theme=DARK;help=yes").helpSeen)
        assertEquals(false, SettingsCodec.decode("theme=DARK").helpSeen)
    }

    @Test
    fun nonFiniteWidthsFallBackSafely() {
        assertEquals(BrushSizes.DEFAULT, SettingsCodec.decode("width=NaN").brushWidth)
        assertEquals(BrushSizes.MAX, SettingsCodec.decode("width=Infinity").brushWidth)
        assertEquals(BrushSizes.MIN, SettingsCodec.decode("width=-Infinity").brushWidth)
    }

    @Test
    fun duplicateAndMalformedSegmentsAreTolerated() {
        val decoded = SettingsCodec.decode(";theme=DARK;theme=LIGHT;=ignored;paper=CREAM;help=true;;")
        assertEquals(ThemeMode.LIGHT, decoded.themeMode)
        assertEquals(PaperStyle.CREAM, decoded.paperStyle)
        assertEquals(true, decoded.helpSeen)
        assertEquals(PaintTool.PEN, decoded.tool)
        assertEquals(ColorPalette.DEFAULT, decoded.brushColorArgb)
    }

    @Test
    fun canvasRatioRoundTripsAndFallsBackToDefault() {
        val ratio = CanvasRatio.create(16, 9)!!
        val settings = PaintSettings(canvasRatio = ratio)
        val encoded = SettingsCodec.encode(settings)
        assertEquals(settings, SettingsCodec.decode(encoded))
        assertEquals(ratio, SettingsCodec.decode("theme=DARK;ratio=16:9").canvasRatio)
        assertEquals(CanvasRatio.create(3, 4), SettingsCodec.decode("ratio=6:8").canvasRatio)
        assertEquals(CanvasRatio.DEFAULT, SettingsCodec.decode("ratio=1:3").canvasRatio)
        assertEquals(CanvasRatio.DEFAULT, SettingsCodec.decode("ratio=abc").canvasRatio)
        assertEquals(CanvasRatio.DEFAULT, SettingsCodec.decode("ratio=0:0").canvasRatio)
        assertEquals(CanvasRatio.DEFAULT, SettingsCodec.decode("ratio=100:100").canvasRatio)
        assertEquals(CanvasRatio.DEFAULT, SettingsCodec.decode("ratio=").canvasRatio)
    }

    @Test
    fun paletteHistoryRoundTrips() {
        val settings = PaintSettings(
            recentColors = listOf(0xFFE53935.toInt(), 0xFF279CF0.toInt()),
            customColors = listOf(0xFF34B45A.toInt(), 0xFF9A4FE0.toInt()),
        )
        assertEquals(settings, SettingsCodec.decode(SettingsCodec.encode(settings)))
    }

    @Test
    fun exportOptionsRoundTrip() {
        val settings = PaintSettings(
            exportFormat = ExportFormat.JPG,
            exportWidth = 1440,
            exportJpegQuality = JpegQuality.HIGH,
        )
        assertEquals(settings, SettingsCodec.decode(SettingsCodec.encode(settings)))
        val webp = PaintSettings(
            exportFormat = ExportFormat.WEBP,
            exportWidth = 720,
            exportJpegQuality = JpegQuality.LOW,
        )
        assertEquals(webp, SettingsCodec.decode(SettingsCodec.encode(webp)))
    }

    @Test
    fun malformedPaletteListsSkipInvalidAndDeduplicateColors() {
        val decoded = SettingsCodec.decode("recent=#111,xyz,#111111,#222222;custom=not-a-color,#ABCDEF,#abcdef")
        assertEquals(listOf(0xFF111111.toInt(), 0xFF222222.toInt()), decoded.recentColors)
        assertEquals(listOf(0xFFABCDEF.toInt()), decoded.customColors)
        assertEquals(emptyList(), SettingsCodec.decode("recent=;custom=#12").recentColors)
        assertEquals(emptyList(), SettingsCodec.decode("recent=;custom=#12").customColors)
        assertEquals(emptyList(), SettingsCodec.decode("theme=DARK").recentColors)
    }

    @Test
    fun paletteListsAreTruncatedToLimits() {
        val manyRecent = (1..ColorPalette.MAX_RECENT + 4).map { 0xFF000000.toInt() or it }
        val manyCustom = (1..ColorPalette.MAX_CUSTOM + 4).map { 0xFF100000.toInt() or it }
        val encoded = "recent=${manyRecent.joinToString(",") { ColorPalette.hex(it) }};" +
            "custom=${manyCustom.joinToString(",") { ColorPalette.hex(it) }}"
        val decoded = SettingsCodec.decode(encoded)
        assertEquals(manyRecent.take(ColorPalette.MAX_RECENT), decoded.recentColors)
        assertEquals(manyCustom.take(ColorPalette.MAX_CUSTOM), decoded.customColors)
    }

    @Test
    fun invalidExportOptionsFallBackSafely() {
        val decoded = SettingsCodec.decode("exportFormat=GIF;exportWidth=abc;exportJpeg=ULTRA")
        assertEquals(ExportFormat.PNG, decoded.exportFormat)
        assertEquals(ExportOptions.DEFAULT_WIDTH, decoded.exportWidth)
        assertEquals(JpegQuality.STANDARD, decoded.exportJpegQuality)
        assertEquals(ExportOptions.MAX_WIDTH, SettingsCodec.decode("exportWidth=99999").exportWidth)
        assertEquals(ExportOptions.MIN_WIDTH, SettingsCodec.decode("exportWidth=1").exportWidth)
        assertEquals(JpegQuality.LOW, SettingsCodec.decode("exportJpeg=LOW").exportJpegQuality)
        assertEquals(ExportFormat.PNG_TRANSPARENT, SettingsCodec.decode("exportFormat=PNG_TRANSPARENT").exportFormat)
        assertEquals(ExportFormat.WEBP, SettingsCodec.decode("exportFormat=WEBP").exportFormat)
    }
}
