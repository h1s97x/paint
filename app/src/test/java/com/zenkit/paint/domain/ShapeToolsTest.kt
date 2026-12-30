package com.zenkit.paint.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShapeToolsTest {

    private fun shapeStroke(
        tool: PaintTool,
        points: List<StrokePoint>,
        width: Float = 8f,
        widths: List<Float> = emptyList(),
    ) = Stroke(
        tool = tool,
        colorArgb = 0xFF112233.toInt(),
        width = width,
        points = points,
        widths = widths,
    )

    @Test
    fun `shape tools expose flags order and a11y names`() {
        assertEquals(listOf(PaintTool.LINE, PaintTool.RECTANGLE, PaintTool.ELLIPSE), PaintTool.SHAPES)
        assertTrue(PaintTool.SHAPES.all { it.isShape })
        assertFalse(PaintTool.PEN.isShape)
        assertFalse(PaintTool.ERASER.isShape)
        assertEquals("直线", PaintA11y.toolName(PaintTool.LINE))
        assertEquals("矩形", PaintA11y.toolName(PaintTool.RECTANGLE))
        assertEquals("椭圆", PaintA11y.toolName(PaintTool.ELLIPSE))
        assertEquals(PaintTool.LINE, PaintTool.fromName("LINE"))
        assertEquals(PaintTool.PEN, PaintTool.fromName("UNKNOWN"))
        assertEquals(PaintTool.PEN, PaintTool.fromName(null))
    }

    @Test
    fun `line shape maps endpoints to move and line with uniform width`() {
        val stroke = shapeStroke(PaintTool.LINE, listOf(StrokePoint(1f, 2f), StrokePoint(30f, 40f)), width = 9f)
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(9f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(1f, 2f),
                StrokeGeometry.Command.LineTo(30f, 40f),
            ),
            uniform.commands,
        )
    }

    @Test
    fun `shape with identical endpoints becomes a dot with half width radius`() {
        val point = StrokePoint(5f, 6f)
        PaintTool.SHAPES.forEach { tool ->
            val dot = assertIs<StrokeGeometry.Dot>(
                StrokeGeometry.of(shapeStroke(tool, listOf(point, point), width = 14f)),
            )
            assertEquals(point, dot.center)
            assertEquals(7f, dot.radius)
        }
    }

    @Test
    fun `single point shape stroke becomes a dot`() {
        val dot = assertIs<StrokeGeometry.Dot>(
            StrokeGeometry.of(shapeStroke(PaintTool.RECTANGLE, listOf(StrokePoint(4f, 8f)), width = 10f)),
        )
        assertEquals(StrokePoint(4f, 8f), dot.center)
        assertEquals(5f, dot.radius)
    }

    @Test
    fun `rectangle shape normalizes reverse drag and closes the path`() {
        val stroke = shapeStroke(
            PaintTool.RECTANGLE,
            listOf(StrokePoint(30f, 40f), StrokePoint(10f, 20f)),
            width = 6f,
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(6f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(10f, 20f),
                StrokeGeometry.Command.LineTo(30f, 20f),
                StrokeGeometry.Command.LineTo(30f, 40f),
                StrokeGeometry.Command.LineTo(10f, 40f),
                StrokeGeometry.Command.Close,
            ),
            uniform.commands,
        )
    }

    @Test
    fun `ellipse shape uses four cubic segments around the bounding box`() {
        val stroke = shapeStroke(
            PaintTool.ELLIPSE,
            listOf(StrokePoint(10f, 20f), StrokePoint(50f, 60f)),
            width = 4f,
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(4f, uniform.width)
        assertEquals(6, uniform.commands.size)
        assertEquals(StrokeGeometry.Command.MoveTo(50f, 40f), uniform.commands[0])
        assertTrue(uniform.commands.drop(1).take(4).all { it is StrokeGeometry.Command.CubicTo })
        assertEquals(StrokeGeometry.Command.Close, uniform.commands[5])

        val kx = 20f * 0.5522848f
        val ky = 20f * 0.5522848f
        val first = assertIs<StrokeGeometry.Command.CubicTo>(uniform.commands[1])
        assertPoint(50f, 40f + ky, first.control1X, first.control1Y)
        assertPoint(30f + kx, 60f, first.control2X, first.control2Y)
        assertPoint(30f, 60f, first.endX, first.endY)
        val last = assertIs<StrokeGeometry.Command.CubicTo>(uniform.commands[4])
        assertPoint(30f + kx, 20f, last.control1X, last.control1Y)
        assertPoint(50f, 40f - ky, last.control2X, last.control2Y)
        assertPoint(50f, 40f, last.endX, last.endY)
    }

    @Test
    fun `ellipse collapses to a line for horizontal or vertical drag`() {
        val vertical = assertIs<StrokeGeometry.Uniform>(
            StrokeGeometry.of(shapeStroke(PaintTool.ELLIPSE, listOf(StrokePoint(12f, 5f), StrokePoint(12f, 25f)))),
        )
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(12f, 5f),
                StrokeGeometry.Command.LineTo(12f, 25f),
            ),
            vertical.commands,
        )
        val horizontal = assertIs<StrokeGeometry.Uniform>(
            StrokeGeometry.of(shapeStroke(PaintTool.ELLIPSE, listOf(StrokePoint(30f, 10f), StrokePoint(10f, 10f)))),
        )
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(10f, 10f),
                StrokeGeometry.Command.LineTo(30f, 10f),
            ),
            horizontal.commands,
        )
    }

    @Test
    fun `shape geometry ignores per point widths`() {
        val stroke = shapeStroke(
            PaintTool.LINE,
            listOf(StrokePoint(0f, 0f), StrokePoint(10f, 10f)),
            width = 7f,
            widths = listOf(2f, 20f),
        )
        val uniform = assertIs<StrokeGeometry.Uniform>(StrokeGeometry.of(stroke))
        assertEquals(7f, uniform.width)
        assertEquals(
            listOf(
                StrokeGeometry.Command.MoveTo(0f, 0f),
                StrokeGeometry.Command.LineTo(10f, 10f),
            ),
            uniform.commands,
        )
    }

    @Test
    fun `session shape drag keeps only endpoints and ignores speed and debounce`() {
        val session = PaintSession()
        session.selectTool(PaintTool.LINE)
        session.selectBrushWidth(12f)
        session.startStroke(StrokePoint(10f, 20f), timeMillis = 100L)
        session.extendStroke(StrokePoint(11f, 21f), timeMillis = 102L)
        session.extendStroke(StrokePoint(300f, 400f), timeMillis = 104L)
        session.extendStroke(StrokePoint(500f, 400f), timeMillis = 106L)
        val active = assertNotNull(session.activeStroke)
        assertEquals(PaintTool.LINE, active.tool)
        assertEquals(12f, active.width)
        assertEquals(listOf(StrokePoint(10f, 20f), StrokePoint(500f, 400f)), active.points)
        assertTrue(active.widths.isEmpty())
        assertFalse(active.hasVariableWidth)

        session.finishStroke()
        assertNull(session.activeStroke)
        assertEquals(1, session.document.strokes.size)
        assertTrue(session.canUndo)
        assertTrue(session.undo())
        assertTrue(session.document.isEmpty)
        assertTrue(session.redo())
        assertEquals(PaintTool.LINE, session.document.strokes.single().tool)
    }

    @Test
    fun `session shape extend at start point and out of bounds keeps expected points`() {
        val session = PaintSession()
        session.selectTool(PaintTool.ELLIPSE)
        session.startStroke(StrokePoint(50f, 60f))
        session.extendStroke(StrokePoint(50f, 60f))
        assertEquals(listOf(StrokePoint(50f, 60f)), session.activeStroke?.points)
        session.extendStroke(StrokePoint(-100f, 99999f))
        assertEquals(
            listOf(StrokePoint(50f, 60f), StrokePoint(0f, CanvasSpec.heightFor(CanvasRatio.DEFAULT).toFloat())),
            session.activeStroke?.points,
        )
        session.finishStroke()
        assertEquals(PaintTool.ELLIPSE, session.document.strokes.single().tool)
    }

    @Test
    fun `shape snapshot round trips across all shape tools with v5 header`() {
        val line = shapeStroke(PaintTool.LINE, listOf(StrokePoint(1f, 2f), StrokePoint(30f, 40f)), width = 6f)
        val rect = shapeStroke(PaintTool.RECTANGLE, listOf(StrokePoint(5f, 5f)), width = 8f)
        val ellipse = shapeStroke(
            PaintTool.ELLIPSE,
            listOf(StrokePoint(10f, 20f), StrokePoint(60f, 80f)),
            width = 10f,
        )
        val snapshot = PaintSnapshot(
            current = DrawingDocument(strokes = listOf(line, rect, ellipse)),
            undo = listOf(DrawingDocument(strokes = listOf(line))),
        )
        val encoded = DraftCodec.encodeSnapshot(snapshot)
        assertTrue(encoded.startsWith(DraftCodec.HEADER_V5))
        assertTrue(encoded.contains("\nL "))
        assertTrue(encoded.contains("\nR "))
        assertTrue(encoded.contains("\nO "))
        assertFalse(encoded.contains("#"))
        assertEquals(snapshot, DraftCodec.decodeSnapshot(encoded))
    }

    @Test
    fun `legacy v4 rejects shape tokens`() {
        val prefix = "${DraftCodec.HEADER_V4}\n1\n"
        val tail = "\n0 0\n1 - 3 4 0\n"
        assertNull(DraftCodec.decodeSnapshot(prefix + "L 1 10 0 0 10 10\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "R 1 10 0 0 10 10\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "O 1 10 0 0 10 10\n" + tail))
        assertNull(DraftCodec.decode("${DraftCodec.HEADER}\n1\nL 1 10 0 0 10 10\n"))
    }

    @Test
    fun `v5 rejects shape width blocks and invalid point counts`() {
        val prefix = "${DraftCodec.HEADER_V5}\n1\n"
        val tail = "\n0 0\n1 - 3 4 0\n"
        // 形状不可带逐点宽度
        assertNull(DraftCodec.decodeSnapshot(prefix + "L 1 10 0 0 10 10 # 5 5\n" + tail))
        // 形状只能有 1–2 个点
        assertNull(DraftCodec.decodeSnapshot(prefix + "R 1 10\n" + tail))
        assertNull(DraftCodec.decodeSnapshot(prefix + "O 1 10 0 0 10 10 20 20\n" + tail))
        // 合法单点与两点形状可解析
        assertNotNull(DraftCodec.decodeSnapshot(prefix + "R 1 10 5 6\n" + tail))
        assertNotNull(DraftCodec.decodeSnapshot(prefix + "O 1 10 5 6 7 8\n" + tail))
    }

    @Test
    fun `v1 encode rejects shape strokes`() {
        val stroke = shapeStroke(PaintTool.LINE, listOf(StrokePoint(0f, 0f), StrokePoint(10f, 10f)))
        assertFailsWith<IllegalArgumentException> {
            DraftCodec.encode(DrawingDocument(strokes = listOf(stroke)))
        }
    }

    private fun assertPoint(expectedX: Float, expectedY: Float, actualX: Float, actualY: Float) {
        assertTrue(abs(expectedX - actualX) < 1e-3f, "x expected $expectedX but was $actualX")
        assertTrue(abs(expectedY - actualY) < 1e-3f, "y expected $expectedY but was $actualY")
    }
}
