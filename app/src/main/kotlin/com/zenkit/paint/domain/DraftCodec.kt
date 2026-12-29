package com.zenkit.paint.domain

/**
 * 画稿草稿编解码：把当前文档序列化为紧凑的纯文本（版本头 + 笔画数与底图标识 + 每笔一行），
 * 便于写入应用私有目录、在下次启动时恢复。底图位图体量大，由数据层单独以 PNG 存储，不进入本格式；
 * 这里只记录底图 id，恢复时由数据层按它决定是否挂回已保存的底图。
 *
 * v2 在 v1 的基础上增加完整撤销 / 重做历史：所有快照共用的笔画进入一张去重笔画表，
 * 每个快照只记录底图 id 与笔画索引列表，避免重复存储整张画稿；v1 草稿仍可解码为仅含当前文档的快照。
 */
object DraftCodec {
    const val HEADER = "paint-draft-v1"
    const val HEADER_V2 = "paint-draft-v2"
    private const val NO_BACKGROUND = "-"
    private const val MAX_STROKES = 10_000
    private const val MAX_STROKE_TABLE = 50_000
    private const val MAX_HISTORY_DOCS = PaintSession.DEFAULT_MAX_HISTORY
    private const val MAX_POINTS_PER_STROKE = 200_000
    private val WHITESPACE = Regex("\\s+")

    fun encode(document: DrawingDocument): String = buildString {
        append(HEADER)
        append('\n')
        append(document.strokes.size)
        append(' ')
        append(document.backgroundId?.toString() ?: NO_BACKGROUND)
        append('\n')
        document.strokes.forEach { stroke -> appendStroke(stroke) }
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
            strokes.add(parseStroke(line) ?: return null)
        }
        return DrawingDocument(strokes = strokes, backgroundId = backgroundId)
    }

    /** 编码完整会话快照（当前文档 + 撤销 / 重做历史）为 v2 格式。 */
    fun encodeSnapshot(snapshot: PaintSnapshot): String {
        val table = LinkedHashMap<Stroke, Int>()
        fun indexOf(stroke: Stroke): Int = table.getOrPut(stroke) { table.size }

        val undoEntries = snapshot.undo.map { doc -> doc to doc.strokes.map(::indexOf) }
        val currentEntry = snapshot.current to snapshot.current.strokes.map(::indexOf)
        val redoEntries = snapshot.redo.map { doc -> doc to doc.strokes.map(::indexOf) }

        return buildString {
            append(HEADER_V2)
            append('\n')
            append(table.size)
            append('\n')
            table.keys.forEach { stroke -> appendStroke(stroke) }
            append(snapshot.undo.size)
            append(' ')
            append(snapshot.redo.size)
            append('\n')
            fun appendDocument(document: DrawingDocument, indices: List<Int>) {
                append(indices.size)
                append(' ')
                append(document.backgroundId?.toString() ?: NO_BACKGROUND)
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
     * 解析草稿快照：同时兼容 v2（含历史）与 v1（仅当前文档）；格式不符或任意快照损坏时返回 null。
     */
    fun decodeSnapshot(raw: String?): PaintSnapshot? {
        if (raw.isNullOrBlank()) return null
        val firstLine = raw.lineSequence().firstOrNull()?.trim()
        if (firstLine == HEADER_V2) return decodeV2(raw)
        return decode(raw)?.let { PaintSnapshot(current = it) }
    }

    private fun decodeV2(raw: String): PaintSnapshot? {
        if (raw.lineSequence().firstOrNull()?.trim() != HEADER_V2) return null
        val content = raw.lines().drop(1).filter { it.isNotBlank() }
        var cursor = 0
        fun nextLine(): String? = content.getOrNull(cursor++)

        val tableCount = nextLine()?.trim()?.toIntOrNull() ?: return null
        if (tableCount < 0 || tableCount > MAX_STROKE_TABLE) return null
        val table = ArrayList<Stroke>(tableCount)
        repeat(tableCount) {
            val stroke = parseStroke(nextLine() ?: return null) ?: return null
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
            if (tokens.size < 2) return null
            val strokeCount = tokens[0].toIntOrNull() ?: return null
            if (strokeCount < 0 || strokeCount > MAX_STROKES) return null
            val backgroundId = parseBackgroundId(tokens[1])
            if (backgroundId == INVALID_BACKGROUND) return null
            if (tokens.size != strokeCount + 2) return null
            val strokes = ArrayList<Stroke>(strokeCount)
            for (index in 0 until strokeCount) {
                val strokeIndex = tokens[index + 2].toIntOrNull() ?: return null
                strokes.add(table.getOrNull(strokeIndex) ?: return null)
            }
            return DrawingDocument(strokes = strokes, backgroundId = backgroundId)
        }

        val undo = ArrayList<DrawingDocument>(undoCount)
        repeat(undoCount) { undo.add(parseDocument() ?: return null) }
        val current = parseDocument() ?: return null
        val redo = ArrayList<DrawingDocument>(redoCount)
        repeat(redoCount) { redo.add(parseDocument() ?: return null) }
        return PaintSnapshot(current = current, undo = undo, redo = redo)
    }

    private fun StringBuilder.appendStroke(stroke: Stroke) {
        append(if (stroke.tool == PaintTool.ERASER) "E" else "P")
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
        append('\n')
    }

    private fun parseStroke(line: String): Stroke? {
        val tokens = line.trim().split(WHITESPACE)
        if (tokens.size < 4) return null
        val tool = when (tokens[0]) {
            "P" -> PaintTool.PEN
            "E" -> PaintTool.ERASER
            else -> return null
        }
        val color = tokens[1].toIntOrNull() ?: return null
        val width = tokens[2].toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: return null
        val coordTokens = tokens.subList(3, tokens.size)
        if (coordTokens.size % 2 != 0) return null
        val pointCount = coordTokens.size / 2
        if (pointCount > MAX_POINTS_PER_STROKE) return null
        val points = ArrayList<StrokePoint>(pointCount)
        for (index in 0 until pointCount) {
            val x = coordTokens[index * 2].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            val y = coordTokens[index * 2 + 1].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            points.add(StrokePoint(x, y))
        }
        return Stroke(tool = tool, colorArgb = color, width = width, points = points)
    }

    /** 解析底图标识列：null / "-" 表示无底图，其余必须是正整数；非法返回 [INVALID_BACKGROUND]。 */
    private fun parseBackgroundId(token: String?): Long? {
        if (token == null || token == NO_BACKGROUND) return null
        return token.toLongOrNull()?.takeIf { it > 0L } ?: INVALID_BACKGROUND
    }

    private const val INVALID_BACKGROUND = Long.MIN_VALUE
}
