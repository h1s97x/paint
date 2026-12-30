package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LayoutPolicyTest {

    @Test
    fun wideBreakpointAt600Dp() {
        assertFalse(LayoutPolicy.isWide(0f))
        assertFalse(LayoutPolicy.isWide(599.9f))
        assertTrue(LayoutPolicy.isWide(600f))
        assertTrue(LayoutPolicy.isWide(900f))
    }

    @Test
    fun sidePanelWidthCapsAt340Or42Percent() {
        assertEquals(340f, LayoutPolicy.sidePanelWidth(900f))
        assertEquals(340f, LayoutPolicy.sidePanelWidth(1000f))
        assertEquals(600f * 0.42f, LayoutPolicy.sidePanelWidth(600f), 0.001f)
        assertEquals(0f, LayoutPolicy.sidePanelWidth(0f))
        assertEquals(0f, LayoutPolicy.sidePanelWidth(-10f))
    }

    @Test
    fun canvasWidthFitsConstraintByWidthOrHeight() {
        assertEquals(400f, LayoutPolicy.canvasWidth(400f, 1000f))
        assertEquals(675f, LayoutPolicy.canvasWidth(900f, 900f))
        assertEquals(300f, LayoutPolicy.canvasWidth(900f, 400f))
        assertEquals(0f, LayoutPolicy.canvasWidth(0f, 400f))
        assertEquals(0f, LayoutPolicy.canvasWidth(400f, -1f))
    }

    @Test
    fun nonFiniteConstraintsReturnSafeValues() {
        assertFalse(LayoutPolicy.isWide(Float.NaN))
        assertEquals(0f, LayoutPolicy.sidePanelWidth(Float.NaN))
        assertEquals(0f, LayoutPolicy.sidePanelWidth(Float.POSITIVE_INFINITY))
        assertEquals(0f, LayoutPolicy.canvasWidth(Float.NaN, 400f))
        assertEquals(0f, LayoutPolicy.canvasWidth(400f, Float.NaN))
        assertEquals(0f, LayoutPolicy.canvasWidth(Float.POSITIVE_INFINITY, 400f))
    }

    @Test
    fun canvasWidthSupportsCustomAspectRatio() {
        assertEquals(900f, LayoutPolicy.canvasWidth(900f, 900f, 1f))
        assertEquals(400f, LayoutPolicy.canvasWidth(400f, 1000f, 2f))
        assertEquals(800f, LayoutPolicy.canvasWidth(900f, 400f, 2f))
        assertEquals(400f, LayoutPolicy.canvasWidth(900f, 400f, 1f))
        assertEquals(225f, LayoutPolicy.canvasWidth(900f, 400f, 9f / 16f))
        assertEquals(675f, LayoutPolicy.canvasWidth(900f, 900f, 0f))
        assertEquals(675f, LayoutPolicy.canvasWidth(900f, 900f, Float.NaN))
        assertEquals(675f, LayoutPolicy.canvasWidth(900f, 900f, -1f))
    }
}
