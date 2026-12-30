package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrokeDynamicsTest {

    @Test
    fun slowOrInvalidSpeedUsesThickestFactor() {
        assertEquals(StrokeDynamics.MAX_FACTOR, StrokeDynamics.factorFor(0f))
        assertEquals(StrokeDynamics.MAX_FACTOR, StrokeDynamics.factorFor(StrokeDynamics.SLOW_SPEED))
        assertEquals(StrokeDynamics.MAX_FACTOR, StrokeDynamics.factorFor(Float.NaN))
        assertEquals(StrokeDynamics.MAX_FACTOR, StrokeDynamics.factorFor(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun fastSpeedUsesThinnestFactor() {
        assertEquals(StrokeDynamics.MIN_FACTOR, StrokeDynamics.factorFor(StrokeDynamics.FAST_SPEED))
        assertEquals(StrokeDynamics.MIN_FACTOR, StrokeDynamics.factorFor(StrokeDynamics.FAST_SPEED * 10f))
        assertEquals(StrokeDynamics.MIN_FACTOR, StrokeDynamics.factorFor(Float.POSITIVE_INFINITY))
    }

    @Test
    fun factorDecreasesMonotonicallyAndStaysInRange() {
        var previous = StrokeDynamics.factorFor(StrokeDynamics.SLOW_SPEED)
        var speed = StrokeDynamics.SLOW_SPEED
        while (speed < StrokeDynamics.FAST_SPEED) {
            speed += 100f
            val next = StrokeDynamics.factorFor(speed)
            assertTrue(next <= previous, "速度 $speed 的系数不应大于上一档")
            assertTrue(next in StrokeDynamics.MIN_FACTOR..StrokeDynamics.MAX_FACTOR)
            previous = next
        }
    }

    @Test
    fun smoothingMovesTowardsTargetWithoutOvershoot() {
        val smoothed = StrokeDynamics.smooth(1f, StrokeDynamics.MIN_FACTOR)
        assertTrue(smoothed < 1f)
        assertTrue(smoothed > StrokeDynamics.MIN_FACTOR)
        assertEquals(1f, StrokeDynamics.smooth(1f, 1f))
        assertEquals(StrokeDynamics.MIN_FACTOR, StrokeDynamics.smooth(Float.NaN, StrokeDynamics.MIN_FACTOR))
        assertEquals(1f, StrokeDynamics.smooth(1f, Float.NaN))
    }

    @Test
    fun widthIsClampedToMinimum() {
        assertEquals(10f, StrokeDynamics.widthFor(10f, 1f))
        assertEquals(20f, StrokeDynamics.widthFor(10f, 2f))
        assertEquals(StrokeDynamics.MIN_WIDTH, StrokeDynamics.widthFor(1f, 0.1f))
        assertEquals(StrokeDynamics.MIN_WIDTH, StrokeDynamics.widthFor(Float.NaN, 2f))
    }

    @Test
    fun trackerKeepsFactorWithoutTimeOrProgress() {
        val tracker = StrokeSpeedTracker(1_000L)
        assertEquals(StrokeDynamics.INITIAL_FACTOR, tracker.factor)
        assertEquals(StrokeDynamics.INITIAL_FACTOR, tracker.advance(100f, null))
        assertEquals(StrokeDynamics.INITIAL_FACTOR, tracker.advance(100f, 1_000L))
        assertEquals(StrokeDynamics.INITIAL_FACTOR, tracker.advance(100f, 500L))
        assertEquals(StrokeDynamics.INITIAL_FACTOR, tracker.advance(Float.NaN, 2_000L))
        assertEquals(StrokeDynamics.INITIAL_FACTOR, tracker.factor)
    }

    @Test
    fun trackerThinsFastStrokesAndThickensSlowOnes() {
        val fast = StrokeSpeedTracker(0L)
        repeat(20) { index -> fast.advance(50f, (index + 1) * 16L) }
        val slow = StrokeSpeedTracker(0L)
        repeat(20) { index -> slow.advance(2f, (index + 1) * 16L) }

        assertTrue(fast.factor < StrokeDynamics.INITIAL_FACTOR)
        assertTrue(slow.factor > StrokeDynamics.INITIAL_FACTOR)
        assertTrue(fast.factor >= StrokeDynamics.MIN_FACTOR)
        assertTrue(slow.factor <= StrokeDynamics.MAX_FACTOR)
    }

    @Test
    fun trackerConvergesTowardsTargetFactor() {
        val tracker = StrokeSpeedTracker(0L)
        repeat(200) { index -> tracker.advance(50f, (index + 1) * 16L) }
        assertEquals(StrokeDynamics.MIN_FACTOR, tracker.factor, 0.01f)
    }
}
