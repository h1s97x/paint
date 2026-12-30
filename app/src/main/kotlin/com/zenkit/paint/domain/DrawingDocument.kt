package com.zenkit.paint.domain

/**
 * 一张画布的完整内容快照：按顺序叠加的笔画 + 可选的底图 id + 画布宽高比。
 * [backgroundId] 仅是不透明标识，真实位图由界面层缓存，便于历史记录保持纯数据、可单测。
 * 画布比例属于文档内容的一部分，因此切换比例也可以撤销 / 重做并随草稿恢复。
 */
data class DrawingDocument(
    val strokes: List<Stroke> = emptyList(),
    val backgroundId: Long? = null,
    val canvasRatio: CanvasRatio = CanvasRatio.DEFAULT,
) {
    val isEmpty: Boolean get() = strokes.isEmpty() && backgroundId == null
}
