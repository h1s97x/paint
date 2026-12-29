package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class BrushSizesTest {

    @Test
    fun clampKeepsWidthWithinRange() {
        assertEquals(BrushSizes.MIN, BrushSizes.clamp(-10f))
        assertEquals(BrushSizes.MAX, BrushSizes.clamp(500f))
        assertEquals(20f, BrushSizes.clamp(20f))
        assertEquals(BrushSizes.DEFAULT, BrushSizes.clamp(Float.NaN))
    }

    @Test
    fun penUsesBrushWidthDirectly() {
        assertEquals(20f, BrushSizes.effectiveWidth(PaintTool.PEN, 20f))
        assertEquals(BrushSizes.MIN, BrushSizes.effectiveWidth(PaintTool.PEN, 0f))
        assertEquals(BrushSizes.MAX, BrushSizes.effectiveWidth(PaintTool.PEN, 100f))
    }

    @Test
    fun eraserScalesUpAndCaps() {
        assertEquals(25f, BrushSizes.effectiveWidth(PaintTool.ERASER, 10f))
        assertEquals(BrushSizes.ERASER_MAX, BrushSizes.effectiveWidth(PaintTool.ERASER, BrushSizes.MAX))
    }

    @Test
    fun fractionRoundTrip() {
        val middle = BrushSizes.fromFraction(0.5f)
        assertEquals(0.5f, BrushSizes.fraction(middle), 0.001f)
        assertEquals(0f, BrushSizes.fraction(BrushSizes.MIN), 0.001f)
        assertEquals(1f, BrushSizes.fraction(BrushSizes.MAX), 0.001f)
        assertEquals(BrushSizes.MIN, BrushSizes.fromFraction(-1f))
        assertEquals(BrushSizes.MAX, BrushSizes.fromFraction(3f))
    }

    @Test
    fun nanFractionFallsBackToDefaultWidth() {
        assertEquals(BrushSizes.DEFAULT, BrushSizes.fromFraction(Float.NaN))
        assertEquals(BrushSizes.fraction(BrushSizes.DEFAULT), BrushSizes.fraction(Float.NaN), 0.001f)
        assertEquals(BrushSizes.MAX, BrushSizes.clamp(Float.POSITIVE_INFINITY))
        assertEquals(BrushSizes.MIN, BrushSizes.clamp(Float.NEGATIVE_INFINITY))
    }
}
