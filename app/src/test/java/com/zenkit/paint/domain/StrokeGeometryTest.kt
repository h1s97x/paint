package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StrokeGeometryTest {

    @Test
    fun `empty stroke has no geometry`() {
        val stroke = Stroke(PaintTool.PEN, 0xFF112233.toInt(), 8f, emptyList())
        assertNull(StrokeGeometry.of(stroke))
    }

    @Test
    fun `single point becomes dot with half width radius`() {
        val stroke = Stroke(PaintTool.PEN, 0xFF112233.toInt(), 12f, listOf(StrokePoint(10f, 20f)))
        val geometry = StrokeGeometry.of(stroke)
        val dot = assertIs<StrokeGeometry.Dot>(geometry)
        assertEquals(StrokePoint(10f, 20f), dot.center)
        assertEquals(6f, dot.radius)
    }

    @Test
    fun `single point dot uses variable width when present`() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 12f,
            points = listOf(StrokePoint(1f, 2f)),
            widths = listOf(30f),
        )
        val dot = assertIs<StrokeGeometry.Dot>(StrokeGeometry.of(stroke))
        assertEquals(15f, dot.radius)
    }

    @Test
    fun `variable width stroke yields one segment per pair with averaged widths`() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 8f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(10f, 0f), StrokePoint(10f, 10f)),
            widths = listOf(4f, 12f, 20f),
        )
        val geometry = StrokeGeometry.of(stroke)
        val segments = assertIs<StrokeGeometry.VariableSegments>(geometry).segments
        assertEquals(2, segments.size)
        assertEquals(StrokeGeometry.Segment(StrokePoint(0f, 0f), StrokePoint(10f, 0f), 8f), segments[0])
        assertEquals(StrokeGeometry.Segment(StrokePoint(10f, 0f), StrokePoint(10f, 10f), 16f), segments[1])
    }

    @Test
    fun `variable width stroke falls back to uniform when widths size mismatches`() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 9f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(5f, 5f)),
            widths = listOf(3f),
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(9f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(0f, 0f),
                StrokeGeometry.Command.LineTo(5f, 5f),
            ),
            uniform.commands,
        )
    }

    @Test
    fun `variable width segment width ignores non-positive or non-finite sample`() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 10f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(1f, 0f), StrokePoint(2f, 0f)),
            widths = listOf(10f, 0f, 20f),
        )
        val segments = assertIs<StrokeGeometry.VariableSegments>(StrokeGeometry.of(stroke)).segments
        // 中间点的非法宽度 0 退回整笔宽度 10，因此两段宽度分别为 (10+10)/2 与 (10+20)/2
        assertEquals(listOf(10f, 15f), segments.map { it.width })
    }

    @Test
    fun `two point uniform stroke is a single straight line with full width`() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 6f,
            points = listOf(StrokePoint(3f, 4f), StrokePoint(13f, 14f)),
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(6f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(3f, 4f),
                StrokeGeometry.Command.LineTo(13f, 14f),
            ),
            uniform.commands,
        )
    }

    @Test
    fun `multi point uniform stroke uses midpoint quadratic beziers and closes with line`() {
        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 5f,
            points = listOf(
                StrokePoint(0f, 0f),
                StrokePoint(10f, 0f),
                StrokePoint(20f, 10f),
                StrokePoint(30f, 20f),
            ),
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(5f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(0f, 0f),
                StrokeGeometry.Command.QuadTo(10f, 0f, 15f, 5f),
                StrokeGeometry.Command.QuadTo(20f, 10f, 25f, 15f),
                StrokeGeometry.Command.LineTo(30f, 20f),
            ),
            uniform.commands,
        )
        assertEquals(StrokeGeometry.Command.MoveTo(0f, 0f), uniform.commands.first())
        assertTrue(uniform.commands.last() is StrokeGeometry.Command.LineTo)
    }

    @Test
    fun `eraser stroke shares the same geometry as pen`() {
        val eraser = Stroke(
            tool = PaintTool.ERASER,
            colorArgb = 0xFF112233.toInt(),
            width = 14f,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(8f, 8f)),
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(eraser))
        assertEquals(14f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(0f, 0f),
                StrokeGeometry.Command.LineTo(8f, 8f),
            ),
            uniform.commands,
        )
    }
}
