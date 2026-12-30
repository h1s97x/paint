package com.zenkit.paint.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CanvasRotationTest {

    @Test
    fun `rotated swaps width and height and keeps presets valid`() {
        assertEquals(CanvasRatio(4, 3), CanvasRatio.DEFAULT.rotated())
        assertEquals(CanvasRatio(3, 4), CanvasRatio(4, 3).rotated())
        assertEquals(CanvasRatio(1, 1), CanvasRatio(1, 1).rotated())
        assertEquals(CanvasRatio(16, 9), CanvasRatio(9, 16).rotated())
        assertEquals(CanvasRatio(9, 16), CanvasRatio(16, 9).rotated())
        CanvasRatio.PRESETS.forEach { ratio ->
            assertEquals(ratio, ratio.rotated().rotated())
            assertTrue(ratio.rotated().aspectRatio in CanvasRatio.MIN_ASPECT_RATIO..CanvasRatio.MAX_ASPECT_RATIO)
        }
    }

    @Test
    fun `rotateClockwise maps corners and center of three to four canvas to four to three`() {
        val document = DrawingDocument()
        val rotated = CanvasSpec.rotateClockwise(document)
        assertEquals(CanvasRatio(4, 3), rotated.canvasRatio)
        assertEquals(810, CanvasSpec.heightFor(rotated.canvasRatio))

        val stroke = Stroke(
            tool = PaintTool.PEN,
            colorArgb = 0xFF112233.toInt(),
            width = 20f,
            points = listOf(
                StrokePoint(0f, 0f),
                StrokePoint(540f, 720f),
                StrokePoint(1080f, 1440f),
            ),
        )
        val mapped = CanvasSpec.rotateClockwise(DrawingDocument(strokes = listOf(stroke))).strokes.single()
        // 左上 → 右上，中心不变，右下 → 左下（顺时针 90°）
        assertPoint(1080f, 0f, mapped.points[0])
        assertPoint(540f, 405f, mapped.points[1])
        assertPoint(0f, 810f, mapped.points[2])
        assertEquals(15f, mapped.width, 0.001f)
    }

    @Test
    fun `rotateClockwise scales variable widths and preserves stroke metadata`() {
        val stroke = Stroke(
            tool = PaintTool.ERASER,
            colorArgb = 0xFF445566.toInt(),
            width = 40f,
            points = listOf(StrokePoint(100f, 200f), StrokePoint(900f, 1200f)),
            widths = listOf(10f, 40f),
        )
        val document = DrawingDocument(strokes = listOf(stroke), backgroundId = 3L)
        val rotated = CanvasSpec.rotateClockwise(document, backgroundId = 9L)
        val mapped = rotated.strokes.single()
        assertEquals(PaintTool.ERASER, mapped.tool)
        assertEquals(0xFF445566.toInt(), mapped.colorArgb)
        assertEquals(30f, mapped.width, 0.001f)
        assertEquals(listOf(7.5f, 30f), mapped.widths)
        assertEquals(9L, rotated.backgroundId)
        // 未显式传入新底图 id 时沿用原引用
        assertEquals(3L, CanvasSpec.rotateClockwise(document).backgroundId)
    }

    @Test
    fun `rotateClockwise keeps square ratio while still rotating points`() {
        val square = CanvasRatio(1, 1)
        val stroke = Stroke(PaintTool.PEN, 0xFF000000.toInt(), 10f, listOf(StrokePoint(0f, 0f)))
        val document = DrawingDocument(strokes = listOf(stroke), canvasRatio = square)
        val rotated = CanvasSpec.rotateClockwise(document)
        assertEquals(square, rotated.canvasRatio)
        assertPoint(1080f, 0f, rotated.strokes.single().points.single())
        assertEquals(10f, rotated.strokes.single().width, 0.001f)
    }

    @Test
    fun `rotateClockwise handles tall ratios and four rotations restore position`() {
        val tall = CanvasRatio(9, 16)
        val document = DrawingDocument(
            strokes = listOf(Stroke(PaintTool.PEN, 0xFF000000.toInt(), 16f, listOf(StrokePoint(270f, 480f)))),
            canvasRatio = tall,
        )
        val once = CanvasSpec.rotateClockwise(document)
        assertEquals(CanvasRatio(16, 9), once.canvasRatio)
        assertEquals(608, CanvasSpec.heightFor(once.canvasRatio))
        val point = once.strokes.single().points.single()
        assertPoint(1080f * (1920f - 480f) / 1920f, 270f / 1080f * 608f, point)
        assertEquals(16f * ((1080f / 1920f) + (608f / 1080f)) / 2f, once.strokes.single().width, 0.001f)

        var current = document
        repeat(4) { current = CanvasSpec.rotateClockwise(current) }
        assertEquals(tall, current.canvasRatio)
        val restored = current.strokes.single().points.single()
        assertEquals(270f, restored.x, 1.5f)
        assertEquals(480f, restored.y, 1.5f)
    }

    @Test
    fun `session rotate on blank canvas updates ratio without history`() {
        val session = PaintSession()
        assertTrue(session.rotateClockwise())
        assertEquals(CanvasRatio(4, 3), session.document.canvasRatio)
        assertFalse(session.canUndo)
        assertFalse(session.canRedo)
        assertTrue(session.rotateClockwise())
        assertEquals(CanvasRatio.DEFAULT, session.document.canvasRatio)
        assertFalse(session.canUndo)
    }

    @Test
    fun `session rotate on blank square canvas is a no-op`() {
        val session = PaintSession()
        assertTrue(session.setCanvasRatio(CanvasRatio(1, 1)))
        assertFalse(session.rotateClockwise())
        assertEquals(CanvasRatio(1, 1), session.document.canvasRatio)
        assertFalse(session.canUndo)
    }

    @Test
    fun `session rotate with strokes is undoable and redoable`() {
        val session = PaintSession()
        val stroke = Stroke(PaintTool.PEN, 0xFF112233.toInt(), 20f, listOf(StrokePoint(0f, 0f)))
        session.restoreDraft(DrawingDocument(strokes = listOf(stroke)))
        assertTrue(session.rotateClockwise())
        assertEquals(CanvasRatio(4, 3), session.document.canvasRatio)
        assertPoint(1080f, 0f, session.document.strokes.single().points.single())
        assertTrue(session.canUndo)

        assertTrue(session.undo())
        assertEquals(CanvasRatio.DEFAULT, session.document.canvasRatio)
        assertPoint(0f, 0f, session.document.strokes.single().points.single())
        assertTrue(session.redo())
        assertEquals(CanvasRatio(4, 3), session.document.canvasRatio)
        assertPoint(1080f, 0f, session.document.strokes.single().points.single())
    }

    @Test
    fun `session rotate discards active stroke and commits when history exists on empty canvas`() {
        val session = PaintSession()
        session.startStroke(StrokePoint(10f, 10f))
        assertTrue(session.rotateClockwise())
        assertNull(session.activeStroke)
        assertTrue(session.document.isEmpty)
        assertEquals(CanvasRatio(4, 3), session.document.canvasRatio)
        assertFalse(session.canUndo)

        // 清空后文档为空但仍有历史：旋转需要进入历史以便撤销
        session.startStroke(StrokePoint(100f, 100f))
        session.finishStroke()
        assertTrue(session.clear())
        assertTrue(session.rotateClockwise())
        assertEquals(CanvasRatio.DEFAULT, session.document.canvasRatio)
        assertTrue(session.canUndo)
        assertTrue(session.undo())
        assertEquals(CanvasRatio(4, 3), session.document.canvasRatio)
    }

    @Test
    fun `session rotate passes new background id into rotated document`() {
        val session = PaintSession()
        val stroke = Stroke(PaintTool.PEN, 0xFF000000.toInt(), 10f, listOf(StrokePoint(100f, 100f)))
        session.setBackground(5L)
        session.startStroke(StrokePoint(100f, 100f))
        session.finishStroke()
        assertTrue(session.rotateClockwise(backgroundId = 6L))
        assertEquals(6L, session.document.backgroundId)
        assertEquals(1, session.document.strokes.size)
        assertTrue(stroke != session.document.strokes.single())
        assertPoint(1080f * (1440f - 100f) / 1440f, 100f / 1080f * 810f, session.document.strokes.single().points.single())
    }

    private fun assertPoint(expectedX: Float, expectedY: Float, actual: StrokePoint) {
        assertTrue(abs(expectedX - actual.x) < 0.01f, "x expected $expectedX but was ${actual.x}")
        assertTrue(abs(expectedY - actual.y) < 0.01f, "y expected $expectedY but was ${actual.y}")
    }
}
