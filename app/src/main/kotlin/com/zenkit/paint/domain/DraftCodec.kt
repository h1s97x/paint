package com.zenkit.paint.domain

/**
 * 画稿草稿编解码：把当前文档序列化为紧凑的纯文本（版本头 + 笔画数与底图标识 + 每笔一行），
 * 便于写入应用私有目录、在下次启动时恢复。底图位图体量大，由数据层单独以 PNG 存储，不进入本格式；
 * 这里只记录底图 id，恢复时由数据层按它决定是否挂回已保存的底图。
 */
object DraftCodec {
    const val HEADER = "paint-draft-v1"
    private const val NO_BACKGROUND = "-"
    private const val MAX_STROKES = 10_000
    private const val MAX_POINTS_PER_STROKE = 200_000
    private val WHITESPACE = Regex("\\s+")

    fun encode(document: DrawingDocument): String = buildString {
        append(HEADER)
        append('\n')
        append(document.strokes.size)
        append(' ')
        append(document.backgroundId?.toString() ?: NO_BACKGROUND)
        append('\n')
        document.strokes.forEach { stroke ->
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
    }

    /** 解析草稿；格式不符、数量异常或含非有限数值时返回 null（整体丢弃，不恢复半截画稿）。 */
    fun decode(raw: String?): DrawingDocument? {
        if (raw.isNullOrBlank()) return null
        val lines = raw.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        val meta = lines.getOrNull(1)?.trim()?.split(WHITESPACE) ?: return null
        if (meta.isEmpty() || meta.size > 2) return null
        val count = meta[0].toIntOrNull() ?: return null
        if (count < 0 || count > MAX_STROKES) return null
        val backgroundId = when (val rawId = meta.getOrNull(1)) {
            null, NO_BACKGROUND -> null
            else -> rawId.toLongOrNull()?.takeIf { it > 0L } ?: return null
        }
        val strokeLines = lines.drop(2).filter { it.isNotBlank() }
        if (strokeLines.size != count) return null
        val strokes = ArrayList<Stroke>(count)
        for (line in strokeLines) {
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
            strokes.add(Stroke(tool = tool, colorArgb = color, width = width, points = points))
        }
        return DrawingDocument(strokes = strokes, backgroundId = backgroundId)
    }
}
