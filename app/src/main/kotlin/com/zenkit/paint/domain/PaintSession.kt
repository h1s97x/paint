package com.zenkit.paint.domain

import kotlin.math.sqrt

/**
 * 画图会话：纯 Kotlin 维护当前文档、正在绘制的一笔、画笔参数与撤销 / 重做历史。
 * 所有界面操作都经由这里改变状态，方便 JVM 单测覆盖完整交互规则。
 *
 * 绘制接口的 [startStroke] / [extendStroke] 可选接收事件时间戳：带时间戳时按运笔速度逐点调整线宽
 * （见 [StrokeDynamics]），不带时间戳时保持整笔等宽，行为与旧版本完全一致。
 */
class PaintSession(
    initial: DrawingDocument = DrawingDocument(),
    private val maxHistory: Int = DEFAULT_MAX_HISTORY,
) {
    var document: DrawingDocument = initial
        private set

    var brushColorArgb: Int = ColorPalette.DEFAULT
        private set

    var brushWidth: Float = BrushSizes.DEFAULT
        private set

    var tool: PaintTool = PaintTool.PEN
        private set

    /** 正在绘制、尚未提交到历史的一笔。 */
    var activeStroke: Stroke? = null
        private set

    private val undoStack = ArrayDeque<DrawingDocument>()
    private val redoStack = ArrayDeque<DrawingDocument>()

    /** 正在绘制的一笔的速度追踪器；只有落笔时带了时间戳才会创建（否则整笔等宽）。 */
    private var speedTracker: StrokeSpeedTracker? = null

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val canClear: Boolean get() = !document.isEmpty

    /** 画布上没有任何笔画与底图（用于显示空画布提示）。 */
    val isCanvasEmpty: Boolean get() = document.isEmpty && activeStroke == null

    fun selectTool(value: PaintTool) {
        tool = value
    }

    fun selectColor(argb: Int) {
        brushColorArgb = ColorPalette.opaque(argb)
    }

    fun selectBrushWidth(width: Float) {
        brushWidth = BrushSizes.clamp(width)
    }

    fun startStroke(point: StrokePoint, timeMillis: Long? = null) {
        if (!point.x.isFinite() || !point.y.isFinite()) return
        if (activeStroke != null) finishStroke()
        val width = BrushSizes.effectiveWidth(tool, brushWidth)
        val isShape = tool.isShape
        activeStroke = Stroke(
            tool = tool,
            colorArgb = brushColorArgb,
            width = width,
            points = listOf(point.clampToCanvas(document.canvasRatio)),
            widths = if (timeMillis == null || isShape) {
                emptyList()
            } else {
                listOf(StrokeDynamics.widthFor(width, StrokeDynamics.INITIAL_FACTOR))
            },
        )
        speedTracker = if (isShape) null else timeMillis?.let { StrokeSpeedTracker(it) }
    }

    fun extendStroke(point: StrokePoint, timeMillis: Long? = null) {
        val current = activeStroke ?: return
        if (!point.x.isFinite() || !point.y.isFinite()) return
        val clamped = point.clampToCanvas(document.canvasRatio)
        if (current.tool.isShape) {
            // 形状只保留起点与当前终点：不做距离去抖、不随速度变宽，拖动时实时更新预览
            if (current.points.size == 1 && current.points[0] == clamped) return
            activeStroke = current.copy(points = listOf(current.points.first(), clamped))
            return
        }
        val last = current.points.last()
        val dx = clamped.x - last.x
        val dy = clamped.y - last.y
        val squared = dx * dx + dy * dy
        if (squared < MIN_POINT_DISTANCE * MIN_POINT_DISTANCE) return
        val tracker = speedTracker
        val widths = if (tracker == null) {
            current.widths
        } else {
            val factor = tracker.advance(sqrt(squared), timeMillis)
            current.widths + StrokeDynamics.widthFor(current.width, factor)
        }
        activeStroke = current.copy(points = current.points + clamped, widths = widths)
    }

    /** 提交当前这一笔：写入文档并压入撤销栈、清空重做栈。 */
    fun finishStroke() {
        val stroke = activeStroke ?: return
        clearActiveStroke()
        if (stroke.points.isEmpty()) return
        // 追加一笔只在分块列表尾部复制一个块，历史快照共享其余已满的块
        commit(document.copy(strokes = ChunkedStrokes.of(document.strokes).append(stroke)))
    }

    fun cancelStroke() {
        clearActiveStroke()
    }

    fun undo(): Boolean {
        clearActiveStroke()
        val previous = undoStack.removeLastOrNull() ?: return false
        redoStack.addLast(document)
        while (redoStack.size > maxHistory.coerceAtLeast(1)) redoStack.removeFirst()
        document = previous
        return true
    }

    fun redo(): Boolean {
        clearActiveStroke()
        val next = redoStack.removeLastOrNull() ?: return false
        undoStack.addLast(document)
        while (undoStack.size > maxHistory.coerceAtLeast(1)) undoStack.removeFirst()
        document = next
        return true
    }

    /** 清空整张画布（笔画与底图），保留当前画布比例，可通过撤销恢复；画布本来就空时返回 false。 */
    fun clear(): Boolean {
        clearActiveStroke()
        if (document.isEmpty) return false
        commit(DrawingDocument(canvasRatio = document.canvasRatio))
        return true
    }

    /**
     * 切换画布比例：已有内容按等比居中适配到新比例并可撤销；空白且无历史时只更新比例，不产生撤销步骤。
     * 返回是否发生了变更。
     */
    fun setCanvasRatio(ratio: CanvasRatio): Boolean {
        if (ratio == document.canvasRatio) return false
        clearActiveStroke()
        val next = CanvasSpec.remap(document, ratio)
        if (document.isEmpty && undoStack.isEmpty() && redoStack.isEmpty()) {
            document = next
        } else {
            commit(next)
        }
        return true
    }

    /**
     * 顺时针旋转画布 90°：比例交换、笔画与底图整体旋转并可撤销；
     * 空白且无历史时只更新画布状态，不产生撤销步骤（1:1 空白画布无变化时返回 false）。
     * 底图本身需由调用方先旋转好并传入新的底图 id。返回是否发生了变更。
     */
    fun rotateClockwise(backgroundId: Long? = document.backgroundId): Boolean {
        clearActiveStroke()
        val next = CanvasSpec.rotateClockwise(document, backgroundId)
        if (next == document) return false
        if (next.isEmpty && undoStack.isEmpty() && redoStack.isEmpty()) {
            document = next
        } else {
            commit(next)
        }
        return true
    }

    fun setBackground(id: Long): Boolean {
        if (document.backgroundId == id) return false
        commit(document.copy(backgroundId = id))
        return true
    }

    fun removeBackground(): Boolean {
        if (document.backgroundId == null) return false
        commit(document.copy(backgroundId = null))
        return true
    }

    /** 恢复草稿：直接替换当前文档并清空撤销 / 重做历史（恢复动作本身不再可撤销）。 */
    fun restoreDraft(saved: DrawingDocument) {
        restoreSnapshot(PaintSnapshot(current = saved))
    }

    /** 导出当前完整会话快照（当前文档 + 撤销 / 重做栈），用于草稿持久化。 */
    fun snapshot(): PaintSnapshot = PaintSnapshot(
        current = document,
        undo = undoStack.toList(),
        redo = redoStack.toList(),
    )

    /** 从快照恢复会话：保留撤销 / 重做历史，并取消未提交的一笔；历史深度按 [maxHistory] 截断。 */
    fun restoreSnapshot(snapshot: PaintSnapshot) {
        clearActiveStroke()
        document = snapshot.current
        val limit = maxHistory.coerceAtLeast(1)
        undoStack.clear()
        undoStack.addAll(snapshot.undo.takeLast(limit))
        redoStack.clear()
        redoStack.addAll(snapshot.redo.takeLast(limit))
    }

    /** 当前文档与撤销 / 重做栈中仍会被引用的底图 id，供界面层淘汰不再需要的位图。 */
    fun referencedBackgroundIds(): Set<Long> = buildSet {
        document.backgroundId?.let(::add)
        undoStack.forEach { doc -> doc.backgroundId?.let(::add) }
        redoStack.forEach { doc -> doc.backgroundId?.let(::add) }
    }

    private fun commit(next: DrawingDocument) {
        undoStack.addLast(document)
        while (undoStack.size > maxHistory.coerceAtLeast(1)) undoStack.removeFirst()
        document = next
        redoStack.clear()
    }

    /** 丢弃未提交的一笔：笔画与速度追踪器必须一起清掉，避免下一笔沿用上一笔的时间基准。 */
    private fun clearActiveStroke() {
        activeStroke = null
        speedTracker = null
    }

    private fun StrokePoint.clampToCanvas(ratio: CanvasRatio): StrokePoint = StrokePoint(
        x = x.coerceIn(0f, CanvasSpec.WIDTH.toFloat()),
        y = y.coerceIn(0f, CanvasSpec.heightFor(ratio).toFloat()),
    )

    companion object {
        /** 撤销 / 重做历史步数上限：快照共享不可变笔画，200 步只增加引用列表开销，内存可控。 */
        const val DEFAULT_MAX_HISTORY = 200
        const val MIN_POINT_DISTANCE = 1.5f
    }
}
