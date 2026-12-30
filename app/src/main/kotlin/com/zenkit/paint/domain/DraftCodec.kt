package com.zenkit.paint.domain

/**
 * 画稿草稿编解码：把当前文档序列化为紧凑的纯文本（版本头 + 笔画数与底图标识 + 每笔一行），
 * 便于写入应用私有目录、在下次启动时恢复。底图位图体量大，由数据层单独以 PNG 存储，不进入本格式；
 * 这里只记录底图 id，恢复时由数据层按它决定是否挂回已保存的底图。
 *
 * v2 在 v1 的基础上增加完整撤销 / 重做历史：所有快照共用的笔画进入一张去重笔画表，
 * 每个快照只记录底图 id 与笔画索引列表，避免重复存储整张画稿。
 * v3 在每个快照文档行中增加画布宽高比（约分后的宽、高），使历史里不同比例的文档也能准确恢复；
 * v1 / v2 草稿仍可解码，缺失的比例按默认 3:4 处理。
 * v4 在 v3 的基础上支持速度变宽笔迹：带逐点宽度的笔画在坐标之后追加「#」分隔的宽度块，
 * 等宽笔画与 v3 完全一致。
 * v5 在 v4 的基础上支持形状工具笔画：工具标识新增直线「L」、矩形「R」、椭圆「O」，
 * 形状笔画只保存 1–2 个点（单点为圆点，两点为起止点）且不带逐点宽度块。
 * v1 / v2 / v3 / v4 草稿仍可解码（旧版本不接受形状笔画标识）。
 */
object DraftCodec {
    const val HEADER = "paint-draft-v1"
    const val HEADER_V2 = "paint-draft-v2"
    const val HEADER_V3 = "paint-draft-v3"
    const val HEADER_V4 = "paint-draft-v4"
    const val HEADER_V5 = "paint-draft-v5"
    private const val NO_BACKGROUND = "-"
    private const val WIDTH_MARKER = "#"
    private const val MAX_STROKES = 10_000
    private const val MAX_STROKE_TABLE = 50_000
    private const val MAX_HISTORY_DOCS = PaintSession.DEFAULT_MAX_HISTORY
    private const val MAX_POINTS_PER_STROKE = 200_000
    private const val MAX_SHAPE_POINTS = 2
    private val WHITESPACE = Regex("\\s+")

    /**
     * 编码单个文档为 v1 格式。v1 不含逐点宽度与形状工具，速度变宽笔迹会被存成等宽；
     * 需要保留笔迹粗细变化或形状笔画请用 [encodeSnapshot]。
     */
    fun encode(document: DrawingDocument): String = buildString {
        require(document.strokes.none { it.tool.isShape }) { "paint-draft-v1 不支持形状笔画，请使用 encodeSnapshot" }
        append(HEADER)
        append('\n')
        append(document.strokes.size)
        append(' ')
        append(document.backgroundId?.toString() ?: NO_BACKGROUND)
        append('\n')
        document.strokes.forEach { stroke -> appendStroke(stroke, allowWidths = false) }
    }

    /** 解析 v1 草稿；格式不符、数量异常或含非有限数值时返回 null（整体丢弃，不恢复半截画稿）。 */
    fun decode(raw: String?): DrawingDocument? {
        if (raw.isNullOrBlank()) return null
        val lines = raw.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        val meta = lines.getOrNull(1)?.trim()?.split(WHITESPACE) ?: return null
        if (meta.isEmpty() || meta.size > 2) return null
        val count = meta[0].toIntOrNull() ?: return null
        if (count < 0 || count > MAX_STROKES) return null
        val backgroundId = parseBackgroundId(meta.getOrNull(1))
        if (backgroundId == INVALID_BACKGROUND) return null
        val strokeLines = lines.drop(2).filter { it.isNotBlank() }
        if (strokeLines.size != count) return null
        val strokes = ArrayList<Stroke>(count)
        for (line in strokeLines) {
            strokes.add(parseStroke(line, allowWidths = false) ?: return null)
        }
        return DrawingDocument(strokes = strokes, backgroundId = backgroundId)
    }

    /** 编码完整会话快照（当前文档 + 撤销 / 重做历史）为 v5 格式。 */
    fun encodeSnapshot(snapshot: PaintSnapshot): String {
        val table = LinkedHashMap<Stroke, Int>()
        fun indexOf(stroke: Stroke): Int = table.getOrPut(stroke) { table.size }

        val undoEntries = snapshot.undo.map { doc -> doc to doc.strokes.map(::indexOf) }
        val currentEntry = snapshot.current to snapshot.current.strokes.map(::indexOf)
        val redoEntries = snapshot.redo.map { doc -> doc to doc.strokes.map(::indexOf) }

        return buildString {
            append(HEADER_V5)
            append('\n')
            append(table.size)
            append('\n')
            table.keys.forEach { stroke -> appendStroke(stroke, allowWidths = true) }
            append(snapshot.undo.size)
            append(' ')
            append(snapshot.redo.size)
            append('\n')
            fun appendDocument(document: DrawingDocument, indices: List<Int>) {
                append(indices.size)
                append(' ')
                append(document.backgroundId?.toString() ?: NO_BACKGROUND)
                append(' ')
                append(document.canvasRatio.width)
                append(' ')
                append(document.canvasRatio.height)
                indices.forEach { index ->
                    append(' ')
                    append(index)
                }
                append('\n')
            }
            undoEntries.forEach { (doc, indices) -> appendDocument(doc, indices) }
            appendDocument(currentEntry.first, currentEntry.second)
            redoEntries.forEach { (doc, indices) -> appendDocument(doc, indices) }
        }
    }

    /**
     * 解析草稿快照：兼容 v5（含形状工具、比例、历史与逐点宽度）、v4（含比例、历史与逐点宽度）、
     * v3（含比例与历史）、v2（含历史，默认 3:4）与 v1（仅当前文档，默认 3:4）；
     * 格式不符或任意快照损坏时返回 null。
     */
    fun decodeSnapshot(raw: String?): PaintSnapshot? {
        if (raw.isNullOrBlank()) return null
        val firstLine = raw.lineSequence().firstOrNull()?.trim()
        return when (firstLine) {
            HEADER_V5 -> decodeSnapshotBody(raw, HEADER_V5, includeRatio = true, allowWidths = true, allowShapes = true)
            HEADER_V4 -> decodeSnapshotBody(raw, HEADER_V4, includeRatio = true, allowWidths = true, allowShapes = false)
            HEADER_V3 -> decodeSnapshotBody(raw, HEADER_V3, includeRatio = true, allowWidths = false, allowShapes = false)
            HEADER_V2 -> decodeSnapshotBody(raw, HEADER_V2, includeRatio = false, allowWidths = false, allowShapes = false)
            else -> decode(raw)?.let { PaintSnapshot(current = it) }
        }
    }

    private fun decodeSnapshotBody(
        raw: String,
        header: String,
        includeRatio: Boolean,
        allowWidths: Boolean,
        allowShapes: Boolean,
    ): PaintSnapshot? {
        if (raw.lineSequence().firstOrNull()?.trim() != header) return null
        val content = raw.lines().drop(1).filter { it.isNotBlank() }
        var cursor = 0
        fun nextLine(): String? = content.getOrNull(cursor++)

        val tableCount = nextLine()?.trim()?.toIntOrNull() ?: return null
        if (tableCount < 0 || tableCount > MAX_STROKE_TABLE) return null
        val table = ArrayList<Stroke>(tableCount)
        repeat(tableCount) {
            val stroke = parseStroke(nextLine() ?: return null, allowWidths, allowShapes) ?: return null
            table.add(stroke)
        }

        val counts = nextLine()?.trim()?.split(WHITESPACE) ?: return null
        if (counts.size != 2) return null
        val undoCount = counts[0].toIntOrNull() ?: return null
        val redoCount = counts[1].toIntOrNull() ?: return null
        if (undoCount !in 0..MAX_HISTORY_DOCS || redoCount !in 0..MAX_HISTORY_DOCS) return null
        if (content.size - cursor != undoCount + 1 + redoCount) return null

        fun parseDocument(): DrawingDocument? {
            val tokens = nextLine()?.trim()?.split(WHITESPACE) ?: return null
            val headerTokens = if (includeRatio) 4 else 2
            if (tokens.size < headerTokens) return null
            val strokeCount = tokens[0].toIntOrNull() ?: return null
            if (strokeCount < 0 || strokeCount > MAX_STROKES) return null
            val backgroundId = parseBackgroundId(tokens[1])
            if (backgroundId == INVALID_BACKGROUND) return null
            val ratio = if (includeRatio) {
                val width = tokens[2].toIntOrNull() ?: return null
                val height = tokens[3].toIntOrNull() ?: return null
                CanvasRatio.create(width, height) ?: return null
            } else {
                CanvasRatio.DEFAULT
            }
            if (tokens.size != strokeCount + headerTokens) return null
            val strokes = ArrayList<Stroke>(strokeCount)
            for (index in 0 until strokeCount) {
                val strokeIndex = tokens[index + headerTokens].toIntOrNull() ?: return null
                strokes.add(table.getOrNull(strokeIndex) ?: return null)
            }
            return DrawingDocument(strokes = strokes, backgroundId = backgroundId, canvasRatio = ratio)
        }

        val undo = ArrayList<DrawingDocument>(undoCount)
        repeat(undoCount) { undo.add(parseDocument() ?: return null) }
        val current = parseDocument() ?: return null
        val redo = ArrayList<DrawingDocument>(redoCount)
        repeat(redoCount) { redo.add(parseDocument() ?: return null) }
        return PaintSnapshot(current = current, undo = undo, redo = redo)
    }

    private fun StringBuilder.appendStroke(stroke: Stroke, allowWidths: Boolean) {
        append(strokeToken(stroke.tool))
        append(' ')
        append(stroke.colorArgb)
        append(' ')
        append(stroke.width)
        stroke.points.forEach { point ->
            append(' ')
            append(point.x)
            append(' ')
            append(point.y)
        }
        if (allowWidths && !stroke.tool.isShape && stroke.hasVariableWidth) {
            append(' ')
            append(WIDTH_MARKER)
            stroke.widths.forEach { width ->
                append(' ')
                append(width)
            }
        }
        append('\n')
    }

    private fun strokeToken(tool: PaintTool): String = when (tool) {
        PaintTool.PEN -> "P"
        PaintTool.ERASER -> "E"
        PaintTool.LINE -> "L"
        PaintTool.RECTANGLE -> "R"
        PaintTool.ELLIPSE -> "O"
    }

    private fun parseStroke(
        line: String,
        allowWidths: Boolean = false,
        allowShapes: Boolean = false,
    ): Stroke? {
        val tokens = line.trim().split(WHITESPACE)
        if (tokens.size < 4) return null
        val tool = when (tokens[0]) {
            "P" -> PaintTool.PEN
            "E" -> PaintTool.ERASER
            "L" -> if (allowShapes) PaintTool.LINE else return null
            "R" -> if (allowShapes) PaintTool.RECTANGLE else return null
            "O" -> if (allowShapes) PaintTool.ELLIPSE else return null
            else -> return null
        }
        val color = tokens[1].toIntOrNull() ?: return null
        val width = tokens[2].toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: return null
        val body = tokens.subList(3, tokens.size)
        val markerIndex = body.indexOf(WIDTH_MARKER)
        if (markerIndex >= 0 && !allowWidths) return null
        val coordTokens = if (markerIndex < 0) body else body.subList(0, markerIndex)
        val widthTokens = if (markerIndex < 0) emptyList() else body.subList(markerIndex + 1, body.size)
        if (coordTokens.size % 2 != 0) return null
        val pointCount = coordTokens.size / 2
        if (pointCount > MAX_POINTS_PER_STROKE) return null
        if (tool.isShape && (markerIndex >= 0 || pointCount !in 1..MAX_SHAPE_POINTS)) return null
        val points = ArrayList<StrokePoint>(pointCount)
        for (index in 0 until pointCount) {
            val x = coordTokens[index * 2].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            val y = coordTokens[index * 2 + 1].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            points.add(StrokePoint(x, y))
        }
        val widths = if (markerIndex < 0) {
            emptyList()
        } else {
            // 带宽度块的笔画：宽度个数必须与点数一一对应，否则视为损坏
            if (pointCount == 0 || widthTokens.size != pointCount) return null
            val parsed = ArrayList<Float>(pointCount)
            for (token in widthTokens) {
                parsed.add(token.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: return null)
            }
            parsed
        }
        return Stroke(tool = tool, colorArgb = color, width = width, points = points, widths = widths)
    }

    /** 解析底图标识列：null / "-" 表示无底图，其余必须是正整数；非法返回 [INVALID_BACKGROUND]。 */
    private fun parseBackgroundId(token: String?): Long? {
        if (token == null || token == NO_BACKGROUND) return null
        return token.toLongOrNull()?.takeIf { it > 0L } ?: INVALID_BACKGROUND
    }

    private const val INVALID_BACKGROUND = Long.MIN_VALUE
}
