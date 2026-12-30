package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DraftCodecTest {

    @Test
    fun emptyDocumentRoundTrips() {
        val encoded = DraftCodec.encode(DrawingDocument())
        val decoded = DraftCodec.decode(encoded)
        assertNotNull(decoded)
        assertTrue(decoded.strokes.isEmpty())
        assertTrue(decoded.isEmpty)
    }

    @Test
    fun penAndEraserStrokesRoundTrip() {
        val original = DrawingDocument(
            strokes = listOf(
                Stroke(
                    tool = PaintTool.PEN,
                    colorArgb = 0xFF1D1D1D.toInt(),
                    width = 10f,
                    points = listOf(StrokePoint(12.5f, 34.25f), StrokePoint(1080f, 1440f)),
                ),
                Stroke(
                    tool = PaintTool.ERASER,
                    colorArgb = 0xFFFF8A1E.toInt(),
                    width = 25f,
                    points = listOf(StrokePoint(540f, 720f)),
                ),
            ),
        )
        val decoded = DraftCodec.decode(DraftCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun negativeColorIntSurvivesRoundTrip() {
        val color = 0xFFE53935.toInt()
        assertTrue(color < 0)
        val original = DrawingDocument(
            strokes = listOf(
                Stroke(PaintTool.PEN, color, 16f, listOf(StrokePoint(0f, 0f))),
            ),
        )
        val decoded = DraftCodec.decode(DraftCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun decodeRejectsNullOrBlankOrWrongHeader() {
        assertNull(DraftCodec.decode(null))
        assertNull(DraftCodec.decode(""))
        assertNull(DraftCodec.decode("   "))
        assertNull(DraftCodec.decode("paint-draft-v2\n0\n"))
        assertNull(DraftCodec.decode("0\n"))
    }

    @Test
    fun decodeRejectsBadCount() {
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n-1\n"))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\nabc\n"))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n2\nP 1 10 0 0\n"))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n0 3 extra\n"))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n0 abc\n"))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n0 0\n"))
    }

    @Test
    fun backgroundOnlyDocumentRoundTrips() {
        val original = DrawingDocument(strokes = emptyList(), backgroundId = 4L)
        val decoded = DraftCodec.decode(DraftCodec.encode(original))
        assertEquals(original, decoded)
        assertTrue(decoded!!.isEmpty.not())
    }

    @Test
    fun backgroundIdSurvivesAlongsideStrokes() {
        val original = DrawingDocument(
            strokes = listOf(
                Stroke(PaintTool.PEN, 0xFF1D1D1D.toInt(), 10f, listOf(StrokePoint(5f, 6f))),
            ),
            backgroundId = 2L,
        )
        assertEquals(original, DraftCodec.decode(DraftCodec.encode(original)))
    }

    @Test
    fun decodeRejectsMalformedStrokeLines() {
        val header = "${DraftCodec.HEADER}\n1\n"
        assertNull(DraftCodec.decode(header + "X 1 10 0 0\n"))
        assertNull(DraftCodec.decode(header + "P abc 10 0 0\n"))
        assertNull(DraftCodec.decode(header + "P 1 0 0 0\n"))
        assertNull(DraftCodec.decode(header + "P 1 NaN 0 0\n"))
        assertNull(DraftCodec.decode(header + "P 1 10 0\n"))
        assertNull(DraftCodec.decode(header + "P 1 10 0 0 5\n"))
        assertNull(DraftCodec.decode(header + "P 1 10 0 Infinity\n"))
    }

    @Test
    fun decodeAcceptsCrlfLineEndings() {
        val encoded = DraftCodec.encode(
            DrawingDocument(
                strokes = listOf(
                    Stroke(PaintTool.PEN, 0xFF279CF0.toInt(), 8f, listOf(StrokePoint(1f, 2f), StrokePoint(3f, 4f))),
                ),
            ),
        ).replace("\n", "\r\n")
        val decoded = DraftCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded.strokes.size)
        assertEquals(StrokePoint(3f, 4f), decoded.strokes.single().points.last())
    }

    @Test
    fun decodeKeepsSubPixelPrecision() {
        val points = listOf(StrokePoint(123.456f, 789.012f), StrokePoint(0.1f, 1439.9f))
        val decoded = DraftCodec.decode(
            DraftCodec.encode(DrawingDocument(strokes = listOf(Stroke(PaintTool.PEN, -1, 4f, points)))),
        )
        assertEquals(points, decoded?.strokes?.single()?.points)
    }

    @Test
    fun singleDocumentV1DropsVariableWidths() {
        val original = DrawingDocument(
            strokes = listOf(
                Stroke(
                    tool = PaintTool.PEN,
                    colorArgb = 0xFF1D1D1D.toInt(),
                    width = 10f,
                    points = listOf(StrokePoint(1f, 2f), StrokePoint(30f, 40f)),
                    widths = listOf(10f, 6f),
                ),
            ),
        )
        val decoded = DraftCodec.decode(DraftCodec.encode(original))
        assertNotNull(decoded)
        val stroke = decoded.strokes.single()
        assertTrue(stroke.widths.isEmpty())
        assertEquals(original.strokes.single().points, stroke.points)
    }
}
