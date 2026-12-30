package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** 撤销 / 重做历史改用分块笔画列表：步数上限与撤销 / 重做行为不变，快照之间共享已满的块。 */
class SessionHistoryStorageTest {

    private fun PaintSession.draw(index: Int) {
        startStroke(StrokePoint(index.toFloat(), 1f))
        finishStroke()
    }

    @Test
    fun committedDocumentsUseChunkedStrokeLists() {
        val session = PaintSession()
        repeat(70) { index -> session.draw(index) }

        assertTrue(session.document.strokes is ChunkedStrokes)
        assertEquals(70, session.document.strokes.size)
        // 初始空白文档没有笔画、仍是普通空列表，这里只检查真正提交过笔画的快照
        session.snapshot().undo
            .filter { document -> document.strokes.isNotEmpty() }
            .forEach { document -> assertTrue(document.strokes is ChunkedStrokes) }
    }

    @Test
    fun consecutiveSnapshotsShareFullChunks() {
        val session = PaintSession()
        repeat(ChunkedStrokes.CHUNK_SIZE + 1) { index -> session.draw(index) }

        val previous = session.snapshot().undo.last().strokes as ChunkedStrokes
        val current = session.document.strokes as ChunkedStrokes
        assertEquals(ChunkedStrokes.CHUNK_SIZE, previous.size)
        assertSame(previous.chunks[0], current.chunks[0])
    }

    @Test
    fun historyLimitAndUndoRedoBehaviourStayTheSame() {
        val session = PaintSession(maxHistory = 3)
        repeat(5) { index -> session.draw(index) }
        assertEquals(3, session.snapshot().undo.size)
        assertEquals(5, session.document.strokes.size)

        var undone = 0
        while (session.undo()) undone++
        assertEquals(3, undone)
        assertEquals(2, session.document.strokes.size)

        var redone = 0
        while (session.redo()) redone++
        assertEquals(3, redone)
        assertEquals(5, session.document.strokes.size)
    }

    @Test
    fun snapshotAndDraftRoundTripStillMatch() {
        val session = PaintSession()
        repeat(40) { index -> session.draw(index) }

        val snapshot = session.snapshot()
        assertEquals(snapshot, DraftCodec.decodeSnapshot(DraftCodec.encodeSnapshot(snapshot)))
    }

    @Test
    fun restoredPlainListDocumentsKeepWorking() {
        val plain = DrawingDocument(
            strokes = (0 until 5).map { index ->
                Stroke(PaintTool.PEN, ColorPalette.DEFAULT, 10f, listOf(StrokePoint(index.toFloat(), 2f)))
            },
        )
        val session = PaintSession()
        session.restoreDraft(plain)
        assertEquals(5, session.document.strokes.size)

        session.draw(9)
        assertEquals(6, session.document.strokes.size)
        assertEquals(plain.strokes.last(), session.document.strokes[4])
        assertTrue(session.document.strokes is ChunkedStrokes)
    }
}
