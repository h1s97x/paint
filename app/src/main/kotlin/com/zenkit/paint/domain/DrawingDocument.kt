package com.zenkit.paint.domain

/**
 * 一张画布的完整内容快照：按顺序叠加的笔画 + 可选的底图 id。
 * [backgroundId] 仅是不透明标识，真实位图由界面层缓存，便于历史记录保持纯数据、可单测。
 */
data class DrawingDocument(
    val strokes: List<Stroke> = emptyList(),
    val backgroundId: Long? = null,
) {
    val isEmpty: Boolean get() = strokes.isEmpty() && backgroundId == null
}
