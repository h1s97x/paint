package com.zenkit.paint.domain

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class ExportNamingTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val timestamp = ZonedDateTime.of(2026, 12, 28, 12, 34, 56, 0, zone).toInstant().toEpochMilli()

    @Test
    fun fileNameUsesChinesePrefixAndTimestamp() {
        assertEquals("画图_20261228_123456.png", ExportNaming.fileName(timestamp, zone))
    }

    @Test
    fun fileNameUsesFormatExtension() {
        assertEquals("画图_20261228_123456.png", ExportNaming.fileName(timestamp, zone, ExportFormat.PNG_TRANSPARENT))
        assertEquals("画图_20261228_123456.jpg", ExportNaming.fileName(timestamp, zone, ExportFormat.JPG))
        assertEquals("画图_20261228_123456.webp", ExportNaming.fileName(timestamp, zone, ExportFormat.WEBP))
    }

    @Test
    fun constantsMatchGalleryContract() {
        assertEquals("Pictures/画图", ExportNaming.RELATIVE_DIR)
        assertEquals("画图", ExportNaming.LEGACY_DIR_NAME)
        assertEquals("image/png", ExportNaming.MIME)
        assertEquals("png", ExportNaming.EXTENSION)
    }

    @Test
    fun uniqueNameReturnsBaseWhenFree() {
        assertEquals("画图_1.png", ExportNaming.uniqueName("画图_1.png") { false })
    }

    @Test
    fun uniqueNameAppendsCounterOnCollision() {
        val taken = setOf("画图.png", "画图_1.png", "画图_2.png")
        assertEquals("画图_3.png", ExportNaming.uniqueName("画图.png") { it in taken })
    }

    @Test
    fun uniqueNameHandlesNamesWithoutExtension() {
        assertEquals("画图_2", ExportNaming.uniqueName("画图") { it == "画图" || it == "画图_1" })
    }

    @Test
    fun uniqueNameKeepsStemWithMultipleDots() {
        val taken = setOf("a.b.png", "a.b_1.png")
        assertEquals("a.b_2.png", ExportNaming.uniqueName("a.b.png") { it in taken })
    }
}
