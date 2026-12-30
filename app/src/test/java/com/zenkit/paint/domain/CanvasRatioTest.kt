package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CanvasRatioTest {

    @Test
    fun defaultAndPresetsMatchExpectedRatios() {
        assertEquals(CanvasRatio(3, 4), CanvasRatio.DEFAULT)
        assertEquals(3, CanvasRatio.DEFAULT.width)
        assertEquals(4, CanvasRatio.DEFAULT.height)
        assertEquals("3:4", CanvasRatio.DEFAULT.label)
        assertEquals(0.75f, CanvasRatio.DEFAULT.aspectRatio, 0.0001f)
        assertEquals(1440, CanvasRatio.DEFAULT.logicalHeight)
        assertEquals(
            listOf("3:4", "4:3", "1:1", "9:16", "16:9"),
            CanvasRatio.PRESETS.map { it.label },
        )
        assertTrue(CanvasRatio.DEFAULT in CanvasRatio.PRESETS)
    }

    @Test
    fun createReducesFractionAndAcceptsAspectBounds() {
        assertEquals(CanvasRatio(3, 4), CanvasRatio.create(6, 8))
        assertEquals(CanvasRatio(16, 9), CanvasRatio.create(32, 18))
        assertEquals(CanvasRatio(1, 2), CanvasRatio.create(1, 2))
        assertEquals(CanvasRatio(2, 1), CanvasRatio.create(2, 1))
        assertEquals(CanvasRatio(1, 2), CanvasRatio.create(40, 80))
        assertEquals(CanvasRatio(99, 50), CanvasRatio.create(99, 50))
    }

    @Test
    fun createRejectsInvalidOrExtremeInputs() {
        assertNull(CanvasRatio.create(0, 4))
        assertNull(CanvasRatio.create(3, 0))
        assertNull(CanvasRatio.create(-3, 4))
        assertNull(CanvasRatio.create(3, -4))
        assertNull(CanvasRatio.create(100, 100))
        assertNull(CanvasRatio.create(1, 100))
        assertNull(CanvasRatio.create(1, 3))
        assertNull(CanvasRatio.create(3, 1))
        assertNull(CanvasRatio.create(1, 99))
        assertNull(CanvasRatio.create(99, 1))
    }

    @Test
    fun parseReadsPersistedRatioAndNormalizes() {
        assertEquals(CanvasRatio(3, 4), CanvasRatio.parse("3:4"))
        assertEquals(CanvasRatio(3, 4), CanvasRatio.parse(" 6:8 "))
        assertEquals(CanvasRatio(16, 9), CanvasRatio.parse("16:9"))
        assertNull(CanvasRatio.parse(null))
        assertNull(CanvasRatio.parse(""))
        assertNull(CanvasRatio.parse("3"))
        assertNull(CanvasRatio.parse("3:4:5"))
        assertNull(CanvasRatio.parse("a:4"))
        assertNull(CanvasRatio.parse("3:b"))
        assertNull(CanvasRatio.parse("1:3"))
        assertNull(CanvasRatio.parse("0:4"))
    }

    @Test
    fun parseCustomReadsTwoInputs() {
        assertEquals(CanvasRatio(5, 7), CanvasRatio.parseCustom("5", "7"))
        assertEquals(CanvasRatio(3, 4), CanvasRatio.parseCustom(" 6 ", " 8 "))
        assertNull(CanvasRatio.parseCustom("", "4"))
        assertNull(CanvasRatio.parseCustom("3", ""))
        assertNull(CanvasRatio.parseCustom("abc", "4"))
        assertNull(CanvasRatio.parseCustom("3.5", "4"))
        assertNull(CanvasRatio.parseCustom("3", "9"))
    }

    @Test
    fun logicalHeightFollowsWidth1080AndRatio() {
        assertEquals(1440, CanvasRatio(3, 4).logicalHeight)
        assertEquals(1080, CanvasRatio(1, 1).logicalHeight)
        assertEquals(810, CanvasRatio(4, 3).logicalHeight)
        assertEquals(1920, CanvasRatio(9, 16).logicalHeight)
        assertEquals(608, CanvasRatio(16, 9).logicalHeight)
        assertEquals(2160, CanvasRatio(1, 2).logicalHeight)
        assertEquals(540, CanvasRatio(2, 1).logicalHeight)
        assertEquals(CanvasSpec.WIDTH, CanvasRatio(9, 16).logicalHeight * 9 / 16)
    }

    @Test
    fun fitMappingScalesAndCentersIntoNewRatio() {
        val square = CanvasRatio.create(1, 1)!!
        val mapping = CanvasSpec.fitMapping(CanvasRatio.DEFAULT, square)
        assertEquals(0.75f, mapping.scale, 0.0001f)
        assertEquals(135f, mapping.offsetX, 0.0001f)
        assertEquals(0f, mapping.offsetY, 0.0001f)

        val tall = CanvasRatio.create(9, 16)!!
        val tallMapping = CanvasSpec.fitMapping(CanvasRatio.DEFAULT, tall)
        assertEquals(1f, tallMapping.scale, 0.0001f)
        assertEquals(0f, tallMapping.offsetX, 0.0001f)
        assertEquals(240f, tallMapping.offsetY, 0.0001f)
    }

    @Test
    fun remapAdjustsStrokesAndPreservesUnchangedRatio() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = ColorPalette.DEFAULT,
            width = 10f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(1080f, 1440f)),
        )
        val document = DrawingDocument(strokes = listOf(stroke), backgroundId = 2L)
        val square = CanvasRatio.create(1, 1)!!

        val remapped = CanvasSpec.remap(document, square)
        assertEquals(square, remapped.canvasRatio)
        assertEquals(2L, remapped.backgroundId)
        val newStroke = remapped.strokes.single()
        assertEquals(7.5f, newStroke.width, 0.0001f)
        assertEquals(StrokePoint(135f, 0f), newStroke.points[0])
        assertEquals(StrokePoint(945f, 1080f), newStroke.points[1])

        val same = CanvasSpec.remap(remapped, square)
        assertEquals(remapped, same)
        assertTrue(same.strokes.single() === remapped.strokes.single())

        // 极小笔宽缩放后至少保留 1px，避免消失
        val thin = DrawingDocument(
            strokes = listOf(Stroke(PaintTool.PEN, ColorPalette.DEFAULT, 1f, listOf(StrokePoint(10f, 10f)))),
        )
        assertEquals(1f, CanvasSpec.remap(thin, square).strokes.single().width)
    }

    @Test
    fun remapIntoWiderCanvasPadsVerticallyWithoutChangingWidth() {
        val square = CanvasRatio.create(1, 1)!!
        val stroke = Stroke(PaintTool.PEN, ColorPalette.DEFAULT, 8f, listOf(StrokePoint(0f, 0f), StrokePoint(1080f, 1080f)))
        val remapped = CanvasSpec.remap(DrawingDocument(strokes = listOf(stroke), canvasRatio = square), CanvasRatio.DEFAULT)
        val newStroke = remapped.strokes.single()
        assertEquals(8f, newStroke.width, 0.0001f)
        assertEquals(StrokePoint(0f, 180f), newStroke.points[0])
        assertEquals(StrokePoint(1080f, 1260f), newStroke.points[1])
        assertNotEquals(square, remapped.canvasRatio)
    }

    @Test
    fun ratioEqualityAndHashFollowReducedValues() {
        assertEquals(CanvasRatio.create(6, 8), CanvasRatio.create(3, 4))
        assertEquals(CanvasRatio.create(6, 8).hashCode(), CanvasRatio.create(3, 4).hashCode())
    }
}
