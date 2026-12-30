package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaintSessionTest {

    private fun session(maxHistory: Int = PaintSession.DEFAULT_MAX_HISTORY) = PaintSession(maxHistory = maxHistory)

    private fun PaintSession.drawStroke(vararg points: Pair<Float, Float>) {
        val first = points.first()
        startStroke(StrokePoint(first.first, first.second))
        points.drop(1).forEach { (x, y) -> extendStroke(StrokePoint(x, y)) }
        finishStroke()
    }

    @Test
    fun initialStateIsEmptyWithDefaults() {
        val session = session()
        assertTrue(session.document.isEmpty)
        assertTrue(session.isCanvasEmpty)
        assertFalse(session.canClear)
        assertFalse(session.canUndo)
        assertFalse(session.canRedo)
        assertEquals(PaintTool.PEN, session.tool)
        assertEquals(ColorPalette.DEFAULT, session.brushColorArgb)
        assertEquals(BrushSizes.DEFAULT, session.brushWidth)
        assertNull(session.activeStroke)
    }

    @Test
    fun finishedStrokeIsCommittedToDocument() {
        val session = session()
        session.selectColor(0xFFE53935.toInt())
        session.selectBrushWidth(16f)
        session.startStroke(StrokePoint(100f, 200f))
        session.extendStroke(StrokePoint(140f, 260f))
        session.finishStroke()

        assertEquals(1, session.document.strokes.size)
        val stroke = session.document.strokes.single()
        assertEquals(PaintTool.PEN, stroke.tool)
        assertEquals(0xFFE53935.toInt(), stroke.colorArgb)
        assertEquals(16f, stroke.width)
        assertEquals(listOf(StrokePoint(100f, 200f), StrokePoint(140f, 260f)), stroke.points)
        assertNull(session.activeStroke)
        assertTrue(session.canUndo)
        assertFalse(session.canRedo)
        assertTrue(session.canClear)
    }

    @Test
    fun singlePointStrokeBecomesDot() {
        val session = session()
        session.startStroke(StrokePoint(10f, 10f))
        session.finishStroke()
        assertEquals(1, session.document.strokes.single().points.size)
    }

    @Test
    fun pointsCloseToLastAreDroppedAndOutOfBoundsAreClamped() {
        val session = session()
        session.startStroke(StrokePoint(-50f, 5000f))
        session.extendStroke(StrokePoint(-50.4f, 5000.4f))
        session.extendStroke(StrokePoint(2000f, 100f))
        session.finishStroke()

        val points = session.document.strokes.single().points
        assertEquals(2, points.size)
        assertEquals(StrokePoint(0f, CanvasSpec.HEIGHT.toFloat()), points[0])
        assertEquals(StrokePoint(CanvasSpec.WIDTH.toFloat(), 100f), points[1])
    }

    @Test
    fun eraserStrokeUsesScaledWidth() {
        val session = session()
        session.selectTool(PaintTool.ERASER)
        session.selectBrushWidth(20f)
        session.startStroke(StrokePoint(5f, 5f))
        session.finishStroke()

        val stroke = session.document.strokes.single()
        assertEquals(PaintTool.ERASER, stroke.tool)
        assertEquals(50f, stroke.width)
    }

    @Test
    fun eraserWidthIsCapped() {
        val session = session()
        session.selectTool(PaintTool.ERASER)
        session.selectBrushWidth(BrushSizes.MAX)
        session.startStroke(StrokePoint(5f, 5f))
        session.finishStroke()
        assertEquals(BrushSizes.ERASER_MAX, session.document.strokes.single().width)
    }

    @Test
    fun startingNewStrokeCommitsPreviousActiveStroke() {
        val session = session()
        session.startStroke(StrokePoint(1f, 1f))
        session.startStroke(StrokePoint(2f, 2f))
        assertEquals(1, session.document.strokes.size)
        assertNotNull(session.activeStroke)
        session.finishStroke()
        assertEquals(2, session.document.strokes.size)
    }

    @Test
    fun cancelStrokeDiscardsActiveStroke() {
        val session = session()
        session.startStroke(StrokePoint(1f, 1f))
        session.cancelStroke()
        assertNull(session.activeStroke)
        assertTrue(session.document.strokes.isEmpty())
        assertFalse(session.canUndo)
    }

    @Test
    fun finishStrokeWithoutActiveIsNoOp() {
        val session = session()
        session.finishStroke()
        assertFalse(session.canUndo)
        assertTrue(session.document.strokes.isEmpty())
    }

    @Test
    fun colorIsForcedOpaqueAndWidthIsClamped() {
        val session = session()
        session.selectColor(0x00123456)
        assertEquals(0xFF123456.toInt(), session.brushColorArgb)
        session.selectBrushWidth(1f)
        assertEquals(BrushSizes.MIN, session.brushWidth)
        session.selectBrushWidth(999f)
        assertEquals(BrushSizes.MAX, session.brushWidth)
    }

    @Test
    fun undoAndRedoRestoreDocuments() {
        val session = session()
        session.drawStroke(1f to 1f, 50f to 50f)
        session.drawStroke(100f to 100f, 150f to 150f)
        assertEquals(2, session.document.strokes.size)

        assertTrue(session.undo())
        assertEquals(1, session.document.strokes.size)
        assertTrue(session.canRedo)

        assertTrue(session.undo())
        assertTrue(session.document.strokes.isEmpty())
        assertFalse(session.canUndo)
        assertFalse(session.undo())

        assertTrue(session.redo())
        assertEquals(1, session.document.strokes.size)
        assertTrue(session.redo())
        assertEquals(2, session.document.strokes.size)
        assertFalse(session.redo())
    }

    @Test
    fun newEditClearsRedoStack() {
        val session = session()
        session.drawStroke(1f to 1f, 10f to 10f)
        session.drawStroke(20f to 20f, 30f to 30f)
        session.undo()
        assertTrue(session.canRedo)

        session.drawStroke(40f to 40f, 50f to 50f)
        assertFalse(session.canRedo)
        assertEquals(2, session.document.strokes.size)
        assertFalse(session.redo())
    }

    @Test
    fun undoDuringActiveStrokeCancelsIt() {
        val session = session()
        session.drawStroke(1f to 1f, 10f to 10f)
        session.startStroke(StrokePoint(20f, 20f))
        session.undo()
        assertNull(session.activeStroke)
        assertTrue(session.document.strokes.isEmpty())
    }

    @Test
    fun clearRemovesStrokesAndBackgroundAndIsUndoable() {
        val session = session()
        session.drawStroke(1f to 1f, 10f to 10f)
        session.setBackground(7L)
        assertTrue(session.canClear)

        assertTrue(session.clear())
        assertTrue(session.document.isEmpty)
        assertFalse(session.canClear)
        assertEquals(setOf(7L), session.referencedBackgroundIds())

        assertTrue(session.undo())
        assertEquals(1, session.document.strokes.size)
        assertEquals(7L, session.document.backgroundId)

        assertTrue(session.redo())
        assertTrue(session.document.isEmpty)
    }

    @Test
    fun clearOnEmptyCanvasReturnsFalse() {
        assertFalse(session().clear())
    }

    @Test
    fun backgroundSetAndRemoveAreUndoable() {
        val session = session()
        assertTrue(session.setBackground(3L))
        assertEquals(3L, session.document.backgroundId)
        assertFalse(session.setBackground(3L))

        assertTrue(session.removeBackground())
        assertNull(session.document.backgroundId)
        assertFalse(session.removeBackground())

        assertTrue(session.undo())
        assertEquals(3L, session.document.backgroundId)
        assertTrue(session.undo())
        assertNull(session.document.backgroundId)
    }

    @Test
    fun referencedBackgroundIdsTracksHistoryAndDropsClearedRedo() {
        val session = session()
        session.setBackground(1L)
        session.setBackground(2L)
        assertEquals(setOf(1L, 2L), session.referencedBackgroundIds())

        session.undo()
        assertEquals(setOf(1L, 2L), session.referencedBackgroundIds())

        session.drawStroke(1f to 1f, 10f to 10f)
        assertEquals(setOf(1L), session.referencedBackgroundIds())
    }

    @Test
    fun restoreDraftReplacesDocumentAndClearsHistory() {
        val session = session()
        session.drawStroke(1f to 1f, 10f to 10f)
        session.drawStroke(20f to 20f, 30f to 30f)
        session.undo()
        assertTrue(session.canUndo)
        assertTrue(session.canRedo)

        val restored = DrawingDocument(
            strokes = listOf(Stroke(PaintTool.PEN, 0xFF279CF0.toInt(), 12f, listOf(StrokePoint(7f, 8f)))),
            backgroundId = 9L,
        )
        session.restoreDraft(restored)

        assertEquals(restored, session.document)
        assertFalse(session.canUndo)
        assertFalse(session.canRedo)
        assertTrue(session.canClear)
        assertFalse(session.isCanvasEmpty)
        assertNull(session.activeStroke)
        assertEquals(setOf(9L), session.referencedBackgroundIds())
    }

    @Test
    fun restoreDraftCancelsActiveStrokeAndAllowsFreshUndo() {
        val session = session()
        session.drawStroke(1f to 1f, 10f to 10f)
        session.startStroke(StrokePoint(20f, 20f))
        session.restoreDraft(DrawingDocument(backgroundId = 3L))

        assertNull(session.activeStroke)
        assertFalse(session.canUndo)
        assertEquals(3L, session.document.backgroundId)

        // 恢复后可以继续编辑，新的操作正常进入撤销栈
        session.drawStroke(5f to 5f, 15f to 15f)
        assertTrue(session.canUndo)
        session.undo()
        assertEquals(DrawingDocument(backgroundId = 3L), session.document)
    }

    @Test
    fun historyIsTrimmedToMaxSize() {
        val session = session(maxHistory = 3)
        repeat(5) { index ->
            session.drawStroke(index.toFloat() to 1f, index.toFloat() + 10f to 10f)
        }
        var undone = 0
        while (session.undo()) undone++
        assertEquals(3, undone)
        assertEquals(2, session.document.strokes.size)
    }

    @Test
    fun nonFinitePointsAreIgnored() {
        val session = session()
        session.startStroke(StrokePoint(Float.NaN, 10f))
        assertNull(session.activeStroke)
        session.startStroke(StrokePoint(10f, Float.NaN))
        assertNull(session.activeStroke)

        session.startStroke(StrokePoint(10f, 10f))
        session.extendStroke(StrokePoint(Float.NaN, 20f))
        session.extendStroke(StrokePoint(20f, Float.POSITIVE_INFINITY))
        session.extendStroke(StrokePoint(30f, 30f))
        session.finishStroke()

        val points = session.document.strokes.single().points
        assertEquals(listOf(StrokePoint(10f, 10f), StrokePoint(30f, 30f)), points)
        assertTrue(points.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun clearCancelsActiveStrokeAndUndoRestoresPreviousDocument() {
        val session = session()
        session.drawStroke(1f to 1f, 10f to 10f)
        session.startStroke(StrokePoint(20f, 20f))
        assertNotNull(session.activeStroke)
        assertTrue(session.clear())
        assertNull(session.activeStroke)
        assertTrue(session.document.isEmpty)
        assertTrue(session.undo())
        assertEquals(1, session.document.strokes.size)
        session.redo()
        assertTrue(session.document.isEmpty)
    }

    @Test
    fun defaultHistoryLimitIsTwoHundredSteps() {
        val session = session()
        repeat(PaintSession.DEFAULT_MAX_HISTORY + 5) { index ->
            session.drawStroke(index.toFloat() to 1f, index.toFloat() + 10f to 10f)
        }
        var undone = 0
        while (session.undo()) undone++
        assertEquals(PaintSession.DEFAULT_MAX_HISTORY, undone)
        assertEquals(5, session.document.strokes.size)
        var redone = 0
        while (session.redo()) redone++
        assertEquals(PaintSession.DEFAULT_MAX_HISTORY, redone)
    }

    @Test
    fun setCanvasRatioOnEmptyCanvasDoesNotAddHistory() {
        val session = session()
        val square = CanvasRatio.create(1, 1)!!
        assertTrue(session.setCanvasRatio(square))
        assertEquals(square, session.document.canvasRatio)
        assertFalse(session.canUndo)
        assertFalse(session.canRedo)
        assertFalse(session.setCanvasRatio(square))

        // 新比例的绘制范围按对应逻辑高度夹取（1:2 时高度为 2160）
        val tall = CanvasRatio.create(1, 2)!!
        assertTrue(session.setCanvasRatio(tall))
        session.drawStroke(10f to 5000f, 20f to -10f)
        val points = session.document.strokes.single().points
        assertEquals(StrokePoint(10f, 2160f), points[0])
        assertEquals(StrokePoint(20f, 0f), points[1])
        assertEquals(tall, session.document.canvasRatio)
    }

    @Test
    fun setCanvasRatioRemapsContentAndIsUndoable() {
        val session = session()
        session.selectBrushWidth(40f)
        session.drawStroke(0f to 0f, 1080f to 1440f)
        val original = session.document

        val square = CanvasRatio.create(1, 1)!!
        assertTrue(session.setCanvasRatio(square))
        assertEquals(square, session.document.canvasRatio)
        val remapped = session.document.strokes.single()
        assertEquals(StrokePoint(135f, 0f), remapped.points[0])
        assertEquals(StrokePoint(945f, 1080f), remapped.points[1])
        assertEquals(30f, remapped.width)
        assertTrue(session.canUndo)

        assertTrue(session.undo())
        assertEquals(original, session.document)
        assertEquals(CanvasRatio.DEFAULT, session.document.canvasRatio)
        assertTrue(session.redo())
        assertEquals(square, session.document.canvasRatio)
        assertEquals(remapped, session.document.strokes.single())
    }

    @Test
    fun setCanvasRatioCancelsActiveStrokeAndKeepsHistoryConsistent() {
        val session = session()
        session.drawStroke(10f to 10f, 20f to 20f)
        session.startStroke(StrokePoint(30f, 30f))
        val wide = CanvasRatio.create(16, 9)!!
        assertTrue(session.setCanvasRatio(wide))
        assertNull(session.activeStroke)
        assertTrue(session.undo())
        assertEquals(CanvasRatio.DEFAULT, session.document.canvasRatio)
        assertEquals(1, session.document.strokes.size)
    }

    @Test
    fun clearPreservesCanvasRatioAndUndoRestoresContent() {
        val session = session()
        val wide = CanvasRatio.create(4, 3)!!
        session.setCanvasRatio(wide)
        session.drawStroke(10f to 10f, 20f to 20f)
        assertTrue(session.clear())
        assertTrue(session.document.isEmpty)
        assertEquals(wide, session.document.canvasRatio)

        assertTrue(session.undo())
        assertEquals(wide, session.document.canvasRatio)
        assertEquals(1, session.document.strokes.size)
        assertTrue(session.redo())
        assertTrue(session.document.isEmpty)
        assertEquals(wide, session.document.canvasRatio)
    }
}
