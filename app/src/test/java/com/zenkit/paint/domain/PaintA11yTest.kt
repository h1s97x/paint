package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaintA11yTest {

    @Test
    fun paperAndToolNames() {
        assertEquals("白纸", PaintA11y.paperName(PaperStyle.WHITE))
        assertEquals("米黄纸", PaintA11y.paperName(PaperStyle.CREAM))
        assertEquals("深色纸", PaintA11y.paperName(PaperStyle.DARK))
        assertEquals("画笔", PaintA11y.toolName(PaintTool.PEN))
        assertEquals("橡皮", PaintA11y.toolName(PaintTool.ERASER))
    }

    @Test
    fun colorNameUsesPresetNameAndFallsBackToHex() {
        assertEquals("朱红（#E53935）", PaintA11y.colorName(0xFFE53935.toInt()))
        assertEquals("墨黑（#1D1D1D）", PaintA11y.colorName(0x001D1D1D))
        assertEquals("#123456", PaintA11y.colorName(0xFF123456.toInt()))
        assertEquals("#ABCDEF", PaintA11y.colorName(0x80ABCDEF.toInt()))
    }

    @Test
    fun brushWidthLabelClampsAndRounds() {
        assertEquals("笔宽 10 像素", PaintA11y.brushWidthLabel(BrushSizes.DEFAULT))
        assertEquals("笔宽 4 像素", PaintA11y.brushWidthLabel(-10f))
        assertEquals("笔宽 48 像素", PaintA11y.brushWidthLabel(999f))
        assertEquals("笔宽 18 像素", PaintA11y.brushWidthLabel(18.4f))
        assertEquals("笔宽 10 像素", PaintA11y.brushWidthLabel(Float.NaN))
    }

    @Test
    fun canvasSummaryDescribesEmptyCanvas() {
        val summary = PaintA11y.canvasSummary(
            strokeCount = 0,
            hasBackground = false,
            paperStyle = PaperStyle.WHITE,
            tool = PaintTool.PEN,
            colorArgb = ColorPalette.DEFAULT,
            brushWidth = BrushSizes.DEFAULT,
        )
        assertEquals("画图画布，白纸，画布比例 3:4，空白，当前画笔，颜色墨黑（#1D1D1D），笔宽 10 像素", summary)
    }

    @Test
    fun canvasSummaryDescribesStrokesBackgroundAndEraser() {
        val summary = PaintA11y.canvasSummary(
            strokeCount = 3,
            hasBackground = true,
            paperStyle = PaperStyle.DARK,
            tool = PaintTool.ERASER,
            colorArgb = 0xFFE53935.toInt(),
            brushWidth = 24f,
        )
        assertEquals(
            "画图画布，深色纸，画布比例 3:4，已有 3 笔，有底图，当前橡皮，颜色朱红（#E53935），笔宽 24 像素",
            summary,
        )
        assertTrue(summary.contains("有底图"))
        val negative = PaintA11y.canvasSummary(
            strokeCount = -2,
            hasBackground = false,
            paperStyle = PaperStyle.WHITE,
            tool = PaintTool.PEN,
            colorArgb = ColorPalette.DEFAULT,
            brushWidth = 10f,
        )
        assertTrue(negative.contains("空白"))
        assertTrue(!negative.contains("底图"))
    }

    @Test
    fun canvasSummaryReadsCurrentCanvasRatio() {
        assertEquals("画布比例 16:9", PaintA11y.ratioLabel(CanvasRatio.create(16, 9)!!))
        assertEquals("画布比例 1:1", PaintA11y.ratioLabel(CanvasRatio.create(8, 8)!!))

        val summary = PaintA11y.canvasSummary(
            strokeCount = 1,
            hasBackground = false,
            paperStyle = PaperStyle.CREAM,
            tool = PaintTool.PEN,
            colorArgb = ColorPalette.DEFAULT,
            brushWidth = BrushSizes.DEFAULT,
            canvasRatio = CanvasRatio.create(9, 16)!!,
        )
        assertTrue(summary.contains("画布比例 9:16"))
        assertTrue(summary.contains("米黄纸"))
    }
}
