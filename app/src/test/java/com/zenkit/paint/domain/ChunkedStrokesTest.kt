package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChunkedStrokesTest {

    private fun stroke(index: Int) = Stroke(
        tool = PaintTool.PEN,
        colorArgb = ColorPalette.DEFAULT,
        width = 10f,
        points = listOf(StrokePoint(index.toFloat(), index.toFloat())),
    )

    @Test
    fun contentsMatchPlainList() {
        val plain = (0 until 100).map(::stroke)
        val chunked = ChunkedStrokes.of(plain)
        assertEquals(plain.size, chunked.size)
        assertEquals(plain, chunked)
        assertEquals(chunked, plain)
        assertEquals(plain.hashCode(), chunked.hashCode())
        plain.indices.forEach { index -> assertSame(plain[index], chunked[index]) }
        assertEquals(plain.last(), chunked.last())
    }

    @Test
    fun emptyListIsShared() {
        assertSame(ChunkedStrokes.EMPTY, ChunkedStrokes.of(emptyList()))
        assertTrue(ChunkedStrokes.EMPTY.isEmpty())
        assertEquals(emptyList<Stroke>(), ChunkedStrokes.EMPTY)
    }

    @Test
    fun ofReusesChunkedInstance() {
        val chunked = ChunkedStrokes.of((0 until 40).map(::stroke))
        assertSame(chunked, ChunkedStrokes.of(chunked))
    }

    @Test
    fun appendKeepsOrderAndLeavesPreviousVersionIntact() {
        val base = ChunkedStrokes.of((0 until 40).map(::stroke))
        val next = base.append(stroke(40))
        assertEquals(40, base.size)
        assertEquals(41, next.size)
        assertEquals((0..40).map(::stroke), next)
        assertEquals(39f, base.last().points.first().x)
    }

    @Test
    fun appendSharesFullChunksAndCopiesOnlyTail() {
        // 100 笔 = 32 + 32 + 32 + 4
        val base = ChunkedStrokes.of((0 until 100).map(::stroke))
        val next = base.append(stroke(100))
        assertEquals(base.chunks.size, next.chunks.size)
        assertSame(base.chunks[0], next.chunks[0])
        assertSame(base.chunks[1], next.chunks[1])
        assertSame(base.chunks[2], next.chunks[2])
        assertNotSame(base.chunks[3], next.chunks[3])
        assertEquals(5, next.chunks[3].size)
    }

    @Test
    fun appendStartsNewChunkWhenTailIsFull() {
        val base = ChunkedStrokes.of((0 until ChunkedStrokes.CHUNK_SIZE).map(::stroke))
        val next = base.append(stroke(ChunkedStrokes.CHUNK_SIZE))
        assertEquals(2, next.chunks.size)
        assertSame(base.chunks[0], next.chunks[0])
        assertEquals(1, next.chunks[1].size)
    }

    @Test
    fun appendOnEmptyListCreatesSingleChunk() {
        val next = ChunkedStrokes.EMPTY.append(stroke(0))
        assertEquals(1, next.size)
        assertEquals(1, next.chunks.size)
        assertEquals(stroke(0), next[0])
    }

    @Test
    fun indexOutOfRangeThrows() {
        val chunked = ChunkedStrokes.of((0 until 3).map(::stroke))
        assertFailsWith<IndexOutOfBoundsException> { chunked[3] }
        assertFailsWith<IndexOutOfBoundsException> { chunked[-1] }
    }
}
