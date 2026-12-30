package com.zenkit.paint.domain

/**
 * 分块持久化笔画列表：把笔画按 [CHUNK_SIZE] 一块存放，追加新笔画时所有已满的块直接共享、
 * 只复制最后一个未满的块（外加块目录），因此撤销 / 重做历史里的多个快照不会各自复制整张笔画表。
 *
 * 对外就是一个只读 [List]（与普通列表的相等性、哈希一致），渲染、草稿编解码与测试都不需要关心实现；
 * 历史步数上限与撤销 / 重做行为由 [PaintSession] 保持不变，这里只降低每个快照的笔画表开销。
 */
class ChunkedStrokes private constructor(
    internal val chunks: List<List<Stroke>>,
    override val size: Int,
) : AbstractList<Stroke>() {

    override fun get(index: Int): Stroke {
        if (index < 0 || index >= size) throw IndexOutOfBoundsException("index=$index, size=$size")
        return chunks[index / CHUNK_SIZE][index % CHUNK_SIZE]
    }

    /** 追加一笔并返回新列表：当前实例保持不变，可安全作为历史快照继续共享已满的块。 */
    fun append(stroke: Stroke): ChunkedStrokes {
        val tail = chunks.lastOrNull()
        return when {
            tail == null -> ChunkedStrokes(listOf(listOf(stroke)), 1)
            tail.size == CHUNK_SIZE -> ChunkedStrokes(chunks + listOf(listOf(stroke)), size + 1)
            else -> ChunkedStrokes(chunks.dropLast(1) + listOf(tail + stroke), size + 1)
        }
    }

    companion object {
        /** 每块笔画数：越大共享越多、单次复制越贵，32 兼顾两者。 */
        const val CHUNK_SIZE = 32

        val EMPTY = ChunkedStrokes(emptyList(), 0)

        /** 把任意列表转成分块列表；已是分块列表时直接复用，不重复分块。 */
        fun of(strokes: List<Stroke>): ChunkedStrokes = when {
            strokes is ChunkedStrokes -> strokes
            strokes.isEmpty() -> EMPTY
            else -> fromList(strokes)
        }

        private fun fromList(strokes: List<Stroke>): ChunkedStrokes {
            val chunks = ArrayList<List<Stroke>>((strokes.size + CHUNK_SIZE - 1) / CHUNK_SIZE)
            var start = 0
            while (start < strokes.size) {
                val end = minOf(start + CHUNK_SIZE, strokes.size)
                chunks.add(strokes.subList(start, end).toList())
                start = end
            }
            return ChunkedStrokes(chunks, strokes.size)
        }
    }
}
