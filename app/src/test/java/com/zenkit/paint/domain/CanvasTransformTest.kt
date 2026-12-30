package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CanvasTransformTest {

    private val viewWidth = 300f
    private val viewHeight = 400f

    @Test
    fun identityIsUnchangedAndNotZoomed() {
        val transform = CanvasTransform.IDENTITY
        assertTrue(transform.isIdentity)
        assertEquals(transform, transform.coerced(viewWidth, viewHeight))
        assertEquals(transform, transform.panBy(0f, 0f, viewWidth, viewHeight))
    }

    @Test
    fun zoomAroundFocusKeepsFocusPointStable() {
        val zoomed = CanvasTransform.IDENTITY.zoomBy(2f, 100f, 200f, viewWidth, viewHeight)
        assertEquals(2f, zoomed.scale)
        assertEquals(-100f, zoomed.offsetX)
        assertEquals(-200f, zoomed.offsetY)
        // 焦点下的画布位置不变
        val before = CanvasTransform.IDENTITY.toLogical(100f, 200f, viewWidth, viewHeight, 1080f, 1440f)
        val after = zoomed.toLogical(100f, 200f, viewWidth, viewHeight, 1080f, 1440f)
        assertEquals(before.x, after.x, 0.01f)
        assertEquals(before.y, after.y, 0.01f)
        assertFalse(zoomed.isIdentity)
    }

    @Test
    fun scaleIsClampedToRange() {
        val maxed = CanvasTransform.IDENTITY.zoomBy(100f, 0f, 0f, viewWidth, viewHeight)
        assertEquals(CanvasTransform.MAX_SCALE, maxed.scale)
        val minned = maxed.zoomBy(0.0001f, 0f, 0f, viewWidth, viewHeight)
        assertEquals(CanvasTransform.MIN_SCALE, minned.scale)
        assertTrue(minned.isIdentity)
    }

    @Test
    fun panIsBoundedSoCanvasAlwaysCoversView() {
        val zoomed = CanvasTransform.IDENTITY.zoomBy(2f, 0f, 0f, viewWidth, viewHeight)
        // 向右 / 向下拖动最多把画布左 / 上边缘推到视图边缘
        val right = zoomed.panBy(10_000f, 10_000f, viewWidth, viewHeight)
        assertEquals(0f, right.offsetX)
        assertEquals(0f, right.offsetY)
        // 向左 / 向上拖动最多把画布右 / 下边缘推到视图边缘
        val left = zoomed.panBy(-10_000f, -10_000f, viewWidth, viewHeight)
        assertEquals(-viewWidth, left.offsetX)
        assertEquals(-viewHeight, left.offsetY)
    }

    @Test
    fun panAtIdentityCannotMoveCanvas() {
        val panned = CanvasTransform.IDENTITY.panBy(120f, -80f, viewWidth, viewHeight)
        assertTrue(panned.isIdentity)
    }

    @Test
    fun nonFiniteInputFallsBackSafely() {
        val base = CanvasTransform.IDENTITY.zoomBy(2f, 150f, 200f, viewWidth, viewHeight)
        assertEquals(base, base.zoomBy(Float.NaN, 10f, 10f, viewWidth, viewHeight))
        assertEquals(base, base.zoomBy(0f, 10f, 10f, viewWidth, viewHeight))
        assertEquals(base, base.zoomBy(-2f, 10f, 10f, viewWidth, viewHeight))
        assertEquals(base, base.zoomBy(2f, Float.NaN, 10f, viewWidth, viewHeight))
        assertEquals(base, base.panBy(Float.POSITIVE_INFINITY, 0f, viewWidth, viewHeight))
        assertEquals(CanvasTransform.IDENTITY, base.coerced(0f, 0f))
        assertEquals(CanvasTransform.IDENTITY, base.coerced(Float.NaN, viewHeight))

        val broken = CanvasTransform(scale = Float.NaN, offsetX = Float.NaN, offsetY = Float.POSITIVE_INFINITY)
        assertEquals(CanvasTransform.IDENTITY, broken.coerced(viewWidth, viewHeight))
    }

    @Test
    fun toLogicalMatchesPlainMappingWhenNotZoomed() {
        val logical = CanvasTransform.IDENTITY.toLogical(150f, 200f, viewWidth, viewHeight, 1080f, 1440f)
        assertEquals(540f, logical.x)
        assertEquals(720f, logical.y)
    }

    @Test
    fun toLogicalAccountsForZoomAndPan() {
        val transform = CanvasTransform(scale = 2f, offsetX = -100f, offsetY = -200f)
        val logical = transform.toLogical(100f, 200f, viewWidth, viewHeight, 1080f, 1440f)
        assertEquals(360f, logical.x)
        assertEquals(720f, logical.y)
    }

    @Test
    fun zoomThenPanComposesAndStaysValid() {
        var transform = CanvasTransform.IDENTITY
        transform = transform.zoomBy(1.5f, 150f, 200f, viewWidth, viewHeight)
        transform = transform.panBy(40f, -30f, viewWidth, viewHeight)
        val coerced = transform.coerced(viewWidth, viewHeight)
        assertEquals(transform, coerced)
        assertTrue(transform.scale in CanvasTransform.MIN_SCALE..CanvasTransform.MAX_SCALE)
        assertTrue(transform.offsetX in -viewWidth * (transform.scale - 1f)..0f)
        assertTrue(transform.offsetY in -viewHeight * (transform.scale - 1f)..0f)
    }
}
