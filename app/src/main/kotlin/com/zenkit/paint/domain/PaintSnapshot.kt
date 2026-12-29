package com.zenkit.paint.domain

/** 一次完整的编辑会话快照：当前文档 + 撤销栈 + 重做栈，供草稿持久化与恢复使用。 */
data class PaintSnapshot(
    val current: DrawingDocument = DrawingDocument(),
    val undo: List<DrawingDocument> = emptyList(),
    val redo: List<DrawingDocument> = emptyList(),
)
