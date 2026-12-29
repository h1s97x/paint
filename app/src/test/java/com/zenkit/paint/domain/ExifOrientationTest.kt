package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExifOrientationTest {

    private val width = 400f
    private val height = 300f

    @Test
    fun mapsExifTagsAndUnknownValues() {
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.fromExifTag(1))
        assertEquals(ExifOrientation.FLIP_HORIZONTAL, ExifOrientation.fromExifTag(2))
        assertEquals(ExifOrientation.ROTATE_180, ExifOrientation.fromExifTag(3))
        assertEquals(ExifOrientation.FLIP_VERTICAL, ExifOrientation.fromExifTag(4))
        assertEquals(ExifOrientation.TRANSPOSE, ExifOrientation.fromExifTag(5))
        assertEquals(ExifOrientation.ROTATE_90, ExifOrientation.fromExifTag(6))
        assertEquals(ExifOrientation.TRANSVERSE, ExifOrientation.fromExifTag(7))
        assertEquals(ExifOrientation.ROTATE_270, ExifOrientation.fromExifTag(8))
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.fromExifTag(0))
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.fromExifTag(9))
        assertEquals(ExifOrientation.NORMAL, ExifOrientation.fromExifTag(-1))
    }

    @Test
    fun onlyQuarterTurnsAndTransposesSwapDimensions() {
        assertFalse(ExifOrientation.NORMAL.swapsDimensions)
        assertFalse(ExifOrientation.FLIP_HORIZONTAL.swapsDimensions)
        assertFalse(ExifOrientation.ROTATE_180.swapsDimensions)
        assertFalse(ExifOrientation.FLIP_VERTICAL.swapsDimensions)
        assertTrue(ExifOrientation.TRANSPOSE.swapsDimensions)
        assertTrue(ExifOrientation.ROTATE_90.swapsDimensions)
        assertTrue(ExifOrientation.TRANSVERSE.swapsDimensions)
        assertTrue(ExifOrientation.ROTATE_270.swapsDimensions)
    }

    @Test
    fun identityMirrorAndHalfTurnCornerMapping() {
        assertEquals(ImagePoint(0f, 0f), ExifOrientation.NORMAL.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(width, height), ExifOrientation.NORMAL.transform(width, height, width, height))

        assertEquals(ImagePoint(width, 0f), ExifOrientation.FLIP_HORIZONTAL.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(0f, height), ExifOrientation.FLIP_HORIZONTAL.transform(width, height, width, height))

        assertEquals(ImagePoint(width, height), ExifOrientation.ROTATE_180.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(0f, 0f), ExifOrientation.ROTATE_180.transform(width, height, width, height))

        assertEquals(ImagePoint(0f, height), ExifOrientation.FLIP_VERTICAL.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(width, 0f), ExifOrientation.FLIP_VERTICAL.transform(width, height, width, height))
    }

    @Test
    fun quarterTurnsAndTransposesMapIntoSwappedBounds() {
        // 顺时针 90°：源图左上角 -> 输出右上角，源图左下角 -> 输出左上角
        assertEquals(ImagePoint(height, 0f), ExifOrientation.ROTATE_90.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(height, width), ExifOrientation.ROTATE_90.transform(width, 0f, width, height))
        assertEquals(ImagePoint(0f, 0f), ExifOrientation.ROTATE_90.transform(0f, height, width, height))
        assertEquals(ImagePoint(0f, width), ExifOrientation.ROTATE_90.transform(width, height, width, height))

        // 逆时针 90°：源图左上角 -> 输出左下角
        assertEquals(ImagePoint(0f, width), ExifOrientation.ROTATE_270.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(0f, 0f), ExifOrientation.ROTATE_270.transform(width, 0f, width, height))
        assertEquals(ImagePoint(height, width), ExifOrientation.ROTATE_270.transform(0f, height, width, height))

        // 主对角线转置：宽高互换且 x / y 对调
        assertEquals(ImagePoint(0f, 0f), ExifOrientation.TRANSPOSE.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(0f, width), ExifOrientation.TRANSPOSE.transform(width, 0f, width, height))
        assertEquals(ImagePoint(height, 0f), ExifOrientation.TRANSPOSE.transform(0f, height, width, height))
        assertEquals(ImagePoint(height, width), ExifOrientation.TRANSPOSE.transform(width, height, width, height))

        // 副对角线转置（横向翻转）
        assertEquals(ImagePoint(height, width), ExifOrientation.TRANSVERSE.transform(0f, 0f, width, height))
        assertEquals(ImagePoint(height, 0f), ExifOrientation.TRANSVERSE.transform(width, 0f, width, height))
        assertEquals(ImagePoint(0f, width), ExifOrientation.TRANSVERSE.transform(0f, height, width, height))
    }
}
