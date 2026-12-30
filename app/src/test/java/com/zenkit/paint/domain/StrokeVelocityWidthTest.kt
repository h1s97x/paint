package com.zenkit.paint.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 速度变宽笔迹：会话层按事件时间戳生成逐点宽度，并保持不带时间戳时的旧行为。 */
class StrokeVelocityWidthTest {

    private fun PaintSession.drawTimed(points: List<Pair<StrokePoint, Long>>) {
        points.forEachIndexed { index, (point, time) ->
            if (index == 0) startStroke(point, time) else extendStroke(point, time)
        }
        finishStroke()
    }

    @Test
    fun strokeWithoutTimestampsStaysEqualWidth() {
        val session = PaintSession()
        session.startStroke(StrokePoint(10f, 10f))
        session.extendStroke(StrokePoint(100f, 10f))
        session.extendStroke(StrokePoint(200f, 10f))
        session.finishStroke()

        val stroke = session.document.strokes.single()
        assertTrue(stroke.widths.isEmpty())
        assertFalse(stroke.hasVariableWidth)
        assertEquals(stroke.width, stroke.widthAt(0))
        assertEquals(stroke.width, stroke.segmentWidth(0))
    }

    @Test
    fun timedStrokeRecordsOneWidthPerPoint() {
        val session = PaintSession()
        session.startStroke(StrokePoint(10f, 10f), 0L)
        session.extendStroke(StrokePoint(110f, 10f), 100L)
        session.extendStroke(StrokePoint(210f, 10f), 200L)

        val active = session.activeStroke!!
        assertTrue(active.hasVariableWidth)
        assertEquals(active.points.size, active.widths.size)
        assertEquals(BrushSizes.DEFAULT, active.widths.first())

        session.finishStroke()
        assertEquals(3, session.document.strokes.single().widths.size)
    }

    @Test
    fun fastStrokeEndsThinnerThanSlowStroke() {
        val fast = PaintSession()
        fast.drawTimed((1..10).map { index -> StrokePoint(index * 60f, 0f) to index * 8L })
        val slow = PaintSession()
        slow.drawTimed((1..10).map { index -> StrokePoint(index * 3f, 0f) to index * 40L })

        val fastStroke = fast.document.strokes.single()
        val slowStroke = slow.document.strokes.single()
        assertTrue(fastStroke.widths.last() < fastStroke.width, "快笔应当变细")
        assertTrue(slowStroke.widths.last() > slowStroke.width, "慢笔应当变粗")
        assertTrue(fastStroke.widths.last() < slowStroke.widths.last())
    }

    @Test
    fun widthChangesSmoothlyWithoutJumps() {
        val session = PaintSession()
        session.drawTimed((1..40).map { index -> StrokePoint(index * 20f, 0f) to index * 16L })

        val widths = session.document.strokes.single().widths
        widths.zipWithNext().forEach { (previous, next) ->
            val step = if (previous > next) previous - next else next - previous
            assertTrue(step < 1f, "相邻采样点宽度变化 $step 过大")
        }
    }

    @Test
    fun missingOrBackwardsTimeKeepsPreviousWidth() {
        val session = PaintSession()
        session.startStroke(StrokePoint(0f, 0f), 1_000L)
        session.extendStroke(StrokePoint(50f, 0f), 1_000L)
        session.extendStroke(StrokePoint(100f, 0f), 900L)
        session.extendStroke(StrokePoint(150f, 0f), null)

        val stroke = session.activeStroke!!
        assertEquals(4, stroke.widths.size)
        assertTrue(stroke.widths.all { it == stroke.widths.first() })
    }

    @Test
    fun eraserAlsoGetsVelocityWidth() {
        val session = PaintSession()
        session.selectTool(PaintTool.ERASER)
        session.drawTimed((1..10).map { index -> StrokePoint(index * 60f, 0f) to index * 8L })

        val stroke = session.document.strokes.single()
        assertEquals(PaintTool.ERASER, stroke.tool)
        assertTrue(stroke.hasVariableWidth)
        assertTrue(stroke.widths.last() < stroke.width)
    }

    @Test
    fun cancelledStrokeDoesNotLeakTrackerIntoNextStroke() {
        val session = PaintSession()
        session.startStroke(StrokePoint(0f, 0f), 0L)
        session.extendStroke(StrokePoint(60f, 0f), 8L)
        session.cancelStroke()

        // 下一笔不带时间戳：不应沿用上一笔的速度追踪器
        session.startStroke(StrokePoint(0f, 0f))
        session.extendStroke(StrokePoint(60f, 0f))
        assertTrue(session.activeStroke!!.widths.isEmpty())

        session.finishStroke()
        session.startStroke(StrokePoint(0f, 0f), 5_000L)
        session.extendStroke(StrokePoint(60f, 0f), 5_008L)
        val stroke = session.activeStroke!!
        assertEquals(2, stroke.widths.size)
        assertTrue(stroke.widths.last() < stroke.width)
    }

    @Test
    fun undoAndRedoKeepVariableWidthStrokes() {
        val session = PaintSession()
        session.drawTimed((1..10).map { index -> StrokePoint(index * 60f, 0f) to index * 8L })
        val committed = session.document.strokes.single()

        assertTrue(session.undo())
        assertTrue(session.document.strokes.isEmpty())
        assertTrue(session.redo())
        assertEquals(committed, session.document.strokes.single())
    }

    @Test
    fun canvasRatioChangeScalesPointWidths() {
        val session = PaintSession()
        session.drawTimed((1..10).map { index -> StrokePoint(index * 60f, 0f) to index * 8L })
        val before = session.document.strokes.single()

        val square = CanvasRatio.create(1, 1)!!
        assertTrue(session.setCanvasRatio(square))

        val mapping = CanvasSpec.fitMapping(CanvasRatio.DEFAULT, square)
        val after = session.document.strokes.single()
        assertEquals(before.widths.size, after.widths.size)
        assertEquals(before.width * mapping.scale, after.width, 0.01f)
        after.widths.forEachIndexed { index, width ->
            assertEquals(before.widths[index] * mapping.scale, width, 0.01f)
        }
    }
}
