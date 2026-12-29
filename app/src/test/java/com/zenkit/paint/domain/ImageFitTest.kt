package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class ImageFitTest {

    @Test
    fun squareImageIsCenteredVerticallyInPortraitCanvas() {
        val fit = ImageFit.fitCenter(1000, 1000, 1080f, 1440f)
        assertEquals(0f, fit.left)
        assertEquals(180f, fit.top)
        assertEquals(1080f, fit.width)
        assertEquals(1080f, fit.height)
    }

    @Test
    fun landscapeImageIsFittedToWidth() {
        val fit = ImageFit.fitCenter(2000, 1000, 1080f, 1440f)
        assertEquals(0f, fit.left)
        assertEquals(450f, fit.top)
        assertEquals(1080f, fit.width)
        assertEquals(540f, fit.height)
    }

    @Test
    fun portraitImageIsFittedToHeight() {
        val fit = ImageFit.fitCenter(1000, 2000, 1080f, 1440f)
        assertEquals(180f, fit.left)
        assertEquals(0f, fit.top)
        assertEquals(720f, fit.width)
        assertEquals(1440f, fit.height)
    }

    @Test
    fun sameAspectRatioFillsDestination() {
        val fit = ImageFit.fitCenter(300, 400, 1080f, 1440f)
        assertEquals(0f, fit.left)
        assertEquals(0f, fit.top)
        assertEquals(1080f, fit.width)
        assertEquals(1440f, fit.height)
    }

    @Test
    fun invalidSourceReturnsEmptyDestinationRect() {
        val fit = ImageFit.fitCenter(0, 100, 1080f, 1440f)
        assertEquals(0f, fit.left)
        assertEquals(0f, fit.top)
        assertEquals(1080f, fit.width)
        assertEquals(1440f, fit.height)
    }

    @Test
    fun nonFiniteDestinationCollapsesToZeroArea() {
        val nanWidth = ImageFit.fitCenter(100, 100, Float.NaN, 1440f)
        assertEquals(0f, nanWidth.width)
        assertEquals(1440f, nanWidth.height)
        val nanHeight = ImageFit.fitCenter(100, 100, 1080f, Float.NaN)
        assertEquals(1080f, nanHeight.width)
        assertEquals(0f, nanHeight.height)
        val infinite = ImageFit.fitCenter(100, 100, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        assertEquals(FitRect(0f, 0f, 0f, 0f), infinite)
    }
}
