package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DraftSnapshotTest {

    private fun stroke(x: Float, color: Int = 0xFF1D1D1D.toInt()) = Stroke(
        tool = PaintTool.PEN,
        colorArgb = color,
        width = 10f,
        points = listOf(StrokePoint(x, x), StrokePoint(x + 20f, x + 30f)),
    )

    private fun PaintSession.drawStroke(x: Float) {
        startStroke(StrokePoint(x, x))
        extendStroke(StrokePoint(x + 20f, x + 30f))
        finishStroke()
    }

    @Test
    fun snapshotRoundTripsWithUndoRedoAndBackgrounds() {
        val first = stroke(10f)
        val second = stroke(40f)
        val third = stroke(80f)
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(first, second), backgroundId = 2L),
            undo = listOf(
                DrawingDocument(),
                DrawingDocument(strokes = listOf(first), backgroundId = 1L),
            ),
            redo = listOf(
                DrawingDocument(strokes = listOf(first, second, third), backgroundId = 2L),
            ),
        )
        val encoded = DraftCodec.encodeSnapshot(snapshot)
        assertTrue(encoded.startsWith(DraftCodec.HEADER_V5))
        val decoded = DraftCodec.decodeSnapshot(encoded)
        assertEquals(snapshot, decoded)
    }

    @Test
    fun encodeSnapshotDeduplicatesSharedStrokes() {
        val first = stroke(1f)
        val second = stroke(2f)
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(first, second)),
            undo = listOf(DrawingDocument(strokes = listOf(first))),
            redo = listOf(DrawingDocument(strokes = listOf(first, second), backgroundId = 9L)),
        )
        val lines = DraftCodec.encodeSnapshot(snapshot).trimEnd().lines()
        // 头 + 去重笔画数 + 2 条笔画 + 历史计数 + 1 undo + 1 current + 1 redo
        assertEquals(8, lines.size)
        assertEquals(DraftCodec.HEADER_V5, lines[0])
        assertEquals("2", lines[1])
        assertEquals("1 1", lines[4])
        assertEquals("1 - 3 4 0", lines[5])
        assertEquals("2 - 3 4 0 1", lines[6])
        assertEquals("2 9 3 4 0 1", lines[7])
    }

    @Test
    fun emptySnapshotRoundTrips() {
        val snapshot = PaintSnapshot()
        val decoded = DraftCodec.decodeSnapshot(DraftCodec.encodeSnapshot(snapshot))
        assertEquals(snapshot, decoded)
    }

    @Test
    fun decodeSnapshotReadsLegacyV1AsCurrentOnly() {
        val document = DrawingDocument(
            strokes = listOf(stroke(5f)),
            backgroundId = 3L,
        )
        val legacy = DraftCodec.encode(document)
        assertTrue(legacy.startsWith(DraftCodec.HEADER))
        val decoded = DraftCodec.decodeSnapshot(legacy)
        assertEquals(PaintSnapshot(current = document), decoded)
    }

    @Test
    fun decodeSnapshotAcceptsCrlfV2() {
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(stroke(3f)), backgroundId = 1L),
            undo = listOf(DrawingDocument()),
        )
        val crlf = DraftCodec.encodeSnapshot(snapshot).replace("\n", "\r\n")
        assertEquals(snapshot, DraftCodec.decodeSnapshot(crlf))
    }

    @Test
    fun decodeSnapshotRejectsNullOrBlank() {
        assertNull(DraftCodec.decodeSnapshot(null))
        assertNull(DraftCodec.decodeSnapshot(""))
        assertNull(DraftCodec.decodeSnapshot("   "))
    }

    @Test
    fun decodeSnapshotRejectsBadTableCountAndStrokes() {
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\n-1\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\nabc\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\n50001\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\n1\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\n1\nX 1 10 0 0\n0 0\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V2}\n1\nP abc 10 0 0\n0 0\n0 -\n"))
    }

    @Test
    fun decodeSnapshotRejectsBadHistoryCounts() {
        val prefix = "${DraftCodec.HEADER_V2}\n0\n"
        assertNull(DraftCodec.decodeSnapshot(prefix + "0\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "a b\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "-1 0\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "201 0\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 201\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 0\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 1\n0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 0\n0 -\n0 -\n"))
    }

    @Test
    fun decodeSnapshotRejectsMalformedDocumentLines() {
        val prefix = "${DraftCodec.HEADER_V2}\n1\nP 1 10 0 0\n0 0\n"
        assertNull(DraftCodec.decodeSnapshot(prefix + "0\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 - 1 x\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 - 2\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "2 - 0\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 - -1\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 0 0\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 -1 0\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "1 abc 0\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "10001 -" + " 0".repeat(10001) + "\n"))
    }

    @Test
    fun snapshotPreservesUndoRedoOrderAndClearsActiveStroke() {
        val session = PaintSession()
        session.drawStroke(1f)
        session.drawStroke(30f)
        session.drawStroke(60f)
        session.undo()
        session.undo()
        val snapshot = session.snapshot()
        assertEquals(1, snapshot.undo.size)
        assertEquals(2, snapshot.redo.size)
        assertEquals(1, snapshot.current.strokes.size)

        val restored = PaintSession()
        restored.startStroke(StrokePoint(5f, 5f))
        restored.restoreSnapshot(snapshot)
        assertNull(restored.activeStroke)
        assertEquals(session.document, restored.document)
        assertTrue(restored.canUndo)
        assertTrue(restored.canRedo)

        assertTrue(restored.undo())
        assertTrue(restored.document.isEmpty)
        assertFalse(restored.canUndo)
        assertTrue(restored.redo())
        assertEquals(1, restored.document.strokes.size)
        assertTrue(restored.redo())
        assertEquals(2, restored.document.strokes.size)
        assertTrue(restored.redo())
        assertEquals(3, restored.document.strokes.size)
        assertFalse(restored.redo())
    }

    @Test
    fun restoreSnapshotTruncatesBothStacksToMaxHistory() {
        val docs = (1..5).map { index ->
            DrawingDocument(strokes = listOf(stroke(index * 10f, color = 0xFF000000.toInt() + index)))
        }
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(stroke(99f))),
            undo = docs,
            redo = docs.reversed(),
        )
        val session = PaintSession(maxHistory = 3)
        session.restoreSnapshot(snapshot)
        assertEquals(snapshot.current, session.document)

        var undoCount = 0
        while (session.undo()) undoCount++
        assertEquals(3, undoCount)
        var redoCount = 0
        while (session.redo()) redoCount++
        assertEquals(3, redoCount)
    }

    @Test
    fun restoreSnapshotOfEmptyCurrentKeepsHistoryReachable() {
        val session = PaintSession()
        session.restoreSnapshot(
            PaintSnapshot(
                current = DrawingDocument(),
                redo = listOf(DrawingDocument(strokes = listOf(stroke(7f)), backgroundId = 4L)),
            ),
        )
        assertFalse(session.canUndo)
        assertTrue(session.canRedo)
        assertTrue(session.isCanvasEmpty)
        assertEquals(setOf(4L), session.referencedBackgroundIds())
        assertTrue(session.redo())
        assertEquals(4L, session.document.backgroundId)
        assertEquals(setOf(4L), session.referencedBackgroundIds())
    }

    @Test
    fun referencedBackgroundIdsIncludesRedoStack() {
        val session = PaintSession()
        session.setBackground(1L)
        session.setBackground(2L)
        session.undo()
        assertEquals(1L, session.document.backgroundId)
        assertTrue(session.canRedo)
        assertEquals(setOf(1L, 2L), session.referencedBackgroundIds())
    }

    @Test
    fun restoreSnapshotWithOversizedUndoKeepsNewestEntries() {
        val oldest = DrawingDocument(strokes = listOf(stroke(1f)))
        val middle = DrawingDocument(strokes = listOf(stroke(2f)))
        val newest = DrawingDocument(strokes = listOf(stroke(3f)))
        val session = PaintSession(maxHistory = 2)
        session.restoreSnapshot(
            PaintSnapshot(
                current = DrawingDocument(strokes = listOf(stroke(4f))),
                undo = listOf(oldest, middle, newest),
            ),
        )
        assertTrue(session.undo())
        assertEquals(newest, session.document)
        assertTrue(session.undo())
        assertEquals(middle, session.document)
        assertFalse(session.undo())
    }

    @Test
    fun restoredSessionCanContinueEditingAndRedoIsCleared() {
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(stroke(1f))),
            undo = listOf(DrawingDocument()),
            redo = listOf(DrawingDocument(strokes = listOf(stroke(1f), stroke(2f)))),
        )
        val session = PaintSession()
        session.restoreSnapshot(snapshot)
        session.drawStroke(50f)
        assertFalse(session.canRedo)
        assertEquals(2, session.document.strokes.size)
        assertNotNull(DraftCodec.decodeSnapshot(DraftCodec.encodeSnapshot(session.snapshot())))
    }

    @Test
    fun snapshotRoundTripsMixedCanvasRatiosAcrossHistory() {
        val square = CanvasRatio.create(1, 1)!!
        val wide = CanvasRatio.create(4, 3)!!
        val snapshot = PaintSnapshot(
            current = DrawingDocument(
                strokes = listOf(stroke(20f)),
                backgroundId = 1L,
                canvasRatio = square,
            ),
            undo = listOf(
                DrawingDocument(strokes = listOf(stroke(20f)), canvasRatio = CanvasRatio.DEFAULT),
                DrawingDocument(canvasRatio = wide),
            ),
            redo = listOf(DrawingDocument(canvasRatio = CanvasRatio.DEFAULT)),
        )
        val encoded = DraftCodec.encodeSnapshot(snapshot)
        assertTrue(encoded.startsWith(DraftCodec.HEADER_V5))
        assertEquals(snapshot, DraftCodec.decodeSnapshot(encoded))
    }

    @Test
    fun decodeV2FallsBackToDefaultRatio() {
        val legacy = "${DraftCodec.HEADER_V2}\n0\n0 0\n0 -\n"
        val decoded = DraftCodec.decodeSnapshot(legacy)
        assertEquals(PaintSnapshot(current = DrawingDocument()), decoded)
    }

    @Test
    fun decodeV3RejectsMalformedOrOutOfRangeRatios() {
        val prefix = "${DraftCodec.HEADER_V3}\n0\n0 0\n"
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 -\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - 3\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - a 4\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - 3 b\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - 0 4\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - 1 3\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - 3 1\n"))
        assertNull(DraftCodec.decodeSnapshot(prefix + "0 - 100 100\n"))
        assertNull(DraftCodec.decodeSnapshot("${DraftCodec.HEADER_V3}\n0\n0 0\n0 - 1 1 extra\n"))
    }

    @Test
    fun snapshotAtHistoryLimitRoundTrips() {
        val session = PaintSession()
        repeat(PaintSession.DEFAULT_MAX_HISTORY + 3) { index ->
            session.startStroke(StrokePoint(index.toFloat(), 1f))
            session.finishStroke()
        }
        val snapshot = session.snapshot()
        assertEquals(PaintSession.DEFAULT_MAX_HISTORY, snapshot.undo.size)
        assertEquals(snapshot, DraftCodec.decodeSnapshot(DraftCodec.encodeSnapshot(snapshot)))
    }

    private fun variableStroke() = Stroke(
        tool = PaintTool.PEN,
        colorArgb = 0xFF1D1D1D.toInt(),
        width = 10f,
        points = listOf(StrokePoint(1f, 2f), StrokePoint(30f, 40f), StrokePoint(60f, 80f)),
        widths = listOf(10f, 8.25f, 6.5f),
    )

    @Test
    fun variableWidthStrokesRoundTrip() {
        val stroke = variableStroke()
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(stroke)),
            undo = listOf(DrawingDocument(strokes = listOf(stroke, stroke(9f)))),
        )
        val encoded = DraftCodec.encodeSnapshot(snapshot)
        assertTrue(encoded.contains(" # "))
        val decoded = DraftCodec.decodeSnapshot(encoded)
        assertEquals(snapshot, decoded)
        assertTrue(decoded!!.current.strokes.single().hasVariableWidth)
    }

    @Test
    fun equalWidthStrokesKeepLegacyCompatibleLines() {
        val encoded = DraftCodec.encodeSnapshot(
            PaintSnapshot(current = DrawingDocument(strokes = listOf(stroke(5f)))),
        )
        assertFalse(encoded.contains("#"))
    }

    @Test
    fun decodeSnapshotStillReadsLegacyV3WithoutWidths() {
        val color = 0xFF1D1D1D.toInt()
        val legacy = buildString {
            append(DraftCodec.HEADER_V3).append('\n')
            append("1\n")
            append("P ").append(color).append(" 10.0 1.0 2.0 30.0 40.0\n")
            append("0 0\n")
            append("1 - 3 4 0\n")
        }
        val decoded = DraftCodec.decodeSnapshot(legacy)
        assertNotNull(decoded)
        val stroke = decoded.current.strokes.single()
        assertTrue(stroke.widths.isEmpty())
        assertFalse(stroke.hasVariableWidth)
        assertEquals(2, stroke.points.size)
    }

    @Test
    fun decodeSnapshotRejectsMalformedWidthBlocks() {
        val prefix = "${DraftCodec.HEADER_V4}\n1\n"
        val tail = "\n0 0\n1 - 3 4 0\n"
        assertNull(DraftCodec.decodeSnapshot(prefix + "P 1 10 0 0 10 10 # 4\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "P 1 10 0 0 10 10 # 0 5\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "P 1 10 0 0 10 10 # NaN 5\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "P 1 10 0 0 10 10 #\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "P 1 10 0 0 10 10 # 5 6 7\n" + tail))
    }

    @Test
    fun legacyFormatsRejectWidthBlocks() {
        val prefix = "${DraftCodec.HEADER_V3}\n1\n"
        val tail = "\n0 0\n1 - 3 4 0\n"
        assertNull(DraftCodec.decodeSnapshot(prefix + "P 1 10 0 0 # 5\n" + tail))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n1\nP 1 10 0 0 # 5\n"))
    }
}
