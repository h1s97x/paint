package com.zenkit.paint.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.paint.data.BackgroundLoader
import com.zenkit.paint.data.DraftStore
import com.zenkit.paint.data.DrawingRenderer
import com.zenkit.paint.data.PaintSettingsStore
import com.zenkit.paint.data.PaintingExporter
import com.zenkit.paint.domain.CanvasRatio
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ExportNaming
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.PaintSession
import com.zenkit.paint.domain.PaintSettings
import com.zenkit.paint.domain.PaintSnapshot
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.StrokePoint
import com.zenkit.paint.domain.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 画图界面状态持有者：把触摸绘制、工具切换、底图加载、导出 / 分享、外观设置与草稿自动保存
 * 接到 [PaintSession]、数据层与 [PaintUiState]。绘制规则本身全部在 domain 层的 [PaintSession] 中，这里只做编排。
 */
class PaintViewModel(
    private val backgroundLoader: BackgroundLoader,
    private val exporter: PaintingExporter,
    private val settingsStore: PaintSettingsStore,
    private val draftStore: DraftStore,
    private val session: PaintSession = PaintSession(),
) : ViewModel() {

    private val backgroundBitmaps = mutableMapOf<Long, Bitmap>()
    private var nextBackgroundId = 1L

    /** 启动时先恢复草稿，恢复完成前忽略绘制与操作，避免新旧画稿互相覆盖。 */
    private var draftLoaded = false

    @Volatile
    private var persistVersion = 0
    private val persistedBackgroundIds = mutableSetOf<Long>()
    private val persistMutex = Mutex()

    private val _state = MutableStateFlow(PaintUiState())
    val state: StateFlow<PaintUiState> = _state.asStateFlow()

    val settings: StateFlow<PaintSettings> = settingsStore.settings

    private var recentColors: List<Int> = emptyList()
    private var customColors: List<Int> = emptyList()
    private var lastExportFormat: ExportFormat = ExportFormat.PNG
    private var lastExportWidth: Int = ExportOptions.DEFAULT_WIDTH
    private var lastExportJpegQuality: JpegQuality = JpegQuality.STANDARD

    init {
        // 恢复上次使用的画笔工具、颜色与粗细（草稿只保存笔画，画笔参数属于个人偏好）
        val saved = settingsStore.settings.value
        recentColors = ColorPalette.sanitizeRecent(saved.recentColors)
        customColors = ColorPalette.sanitizeCustom(saved.customColors)
        lastExportFormat = saved.exportFormat
        lastExportWidth = ExportOptions.clampWidth(saved.exportWidth)
        lastExportJpegQuality = saved.exportJpegQuality
        session.setCanvasRatio(saved.canvasRatio)
        session.selectTool(saved.tool)
        session.selectColor(saved.brushColorArgb)
        session.selectBrushWidth(saved.brushWidth)
        publish()
        restoreDraft()
    }

    fun selectTool(tool: PaintTool) {
        session.selectTool(tool)
        settingsStore.setBrushTool(tool)
        publish()
    }

    fun selectColor(argb: Int) {
        session.selectColor(argb)
        settingsStore.setBrushColor(argb)
        val updatedRecent = ColorPalette.recordRecent(recentColors, argb)
        if (updatedRecent != recentColors) {
            recentColors = updatedRecent
            settingsStore.setRecentColors(updatedRecent)
        }
        publish()
    }

    /** 把颜色保存到自定义调色板（已存在时不重复，超出上限丢弃最早保存的颜色）。 */
    fun saveCustomColor(argb: Int) {
        val updated = ColorPalette.addCustom(customColors, argb)
        if (updated != customColors) {
            customColors = updated
            settingsStore.setCustomColors(updated)
            publish()
        }
    }

    fun removeCustomColor(argb: Int) {
        val updated = ColorPalette.removeCustom(customColors, argb)
        if (updated != customColors) {
            customColors = updated
            settingsStore.setCustomColors(updated)
            publish()
        }
    }

    fun selectBrushWidth(width: Float) {
        session.selectBrushWidth(width)
        settingsStore.setBrushWidth(width)
        publish()
    }

    fun startStroke(point: StrokePoint, timeMillis: Long? = null) {
        if (!draftLoaded) return
        session.startStroke(point, timeMillis)
        publish()
    }

    fun extendStroke(point: StrokePoint, timeMillis: Long? = null) {
        if (!draftLoaded) return
        session.extendStroke(point, timeMillis)
        publish()
    }

    fun finishStroke() {
        if (!draftLoaded) return
        session.finishStroke()
        publish()
        persistDraft()
    }

    fun cancelStroke() {
        session.cancelStroke()
        publish()
    }

    fun undo() {
        if (!draftLoaded) return
        if (session.undo()) {
            pruneBackgrounds()
            publish()
            persistDraft()
        }
    }

    fun redo() {
        if (!draftLoaded) return
        if (session.redo()) {
            pruneBackgrounds()
            publish()
            persistDraft()
        }
    }

    fun clear() {
        if (!draftLoaded) return
        if (session.clear()) {
            pruneBackgrounds()
            publish()
            persistDraft()
        }
    }

    fun removeBackground() {
        if (!draftLoaded) return
        if (session.removeBackground()) {
            pruneBackgrounds()
            publish()
            persistDraft()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsStore.setThemeMode(mode)
    }

    fun setPaperStyle(style: PaperStyle) {
        settingsStore.setPaperStyle(style)
    }

    fun setHelpSeen(seen: Boolean) {
        settingsStore.setHelpSeen(seen)
    }

    /** 切换画布比例：已有内容按等比居中适配并记入历史，同时持久化比例偏好与草稿。 */
    fun setCanvasRatio(ratio: CanvasRatio) {
        if (!draftLoaded) return
        if (session.setCanvasRatio(ratio)) {
            settingsStore.setCanvasRatio(ratio)
            publish()
            persistDraft()
        }
    }

    /**
     * 顺时针旋转画布 90°：笔画随比例交换重排，已有底图位图一并旋转并登记为新底图，整步可撤销。
     * 旋转后持久化新的画布比例与草稿，并递增视图版本让画布回到初始视图。
     */
    fun rotateCanvas() {
        if (!draftLoaded) return
        val oldId = session.document.backgroundId
        if (oldId == null) {
            applyRotation(newBackgroundId = null)
            return
        }
        val source = backgroundBitmaps[oldId] ?: return
        val rotated = runCatching {
            Bitmap.createBitmap(
                source,
                0,
                0,
                source.width,
                source.height,
                Matrix().apply { postRotate(90f) },
                true,
            )
        }.getOrNull()
        if (rotated == null) {
            _state.update { it.copy(message = "旋转画布失败") }
            return
        }
        val newId = nextBackgroundId++
        backgroundBitmaps[newId] = rotated
        if (!applyRotation(newBackgroundId = newId)) {
            backgroundBitmaps.remove(newId)
            if (rotated !== source) runCatching { rotated.recycle() }
        }
    }

    private fun applyRotation(newBackgroundId: Long?): Boolean {
        if (!session.rotateClockwise(newBackgroundId)) return false
        pruneBackgrounds()
        settingsStore.setCanvasRatio(session.document.canvasRatio)
        _state.update { it.copy(viewRevision = it.viewRevision + 1) }
        publish()
        persistDraft()
        return true
    }

    /** 从相册选中的图片作为底图：解码后登记为新底图并入历史，可撤销。 */
    fun pickBackground(uri: Uri) {
        if (!draftLoaded || _state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val bitmap = backgroundLoader.load(uri)
            if (bitmap == null) {
                _state.update { it.copy(busy = false, message = "无法读取所选图片") }
                return@launch
            }
            val id = nextBackgroundId++
            backgroundBitmaps[id] = bitmap
            session.setBackground(id)
            pruneBackgrounds()
            publish()
            persistDraft()
            _state.update { it.copy(busy = false) }
        }
    }

    fun saveToGallery(options: ExportOptions = ExportOptions()) {
        if (!draftLoaded || _state.value.busy) return
        rememberExportOptions(options)
        export(share = false, options = options)
    }

    fun share() = export(share = true, options = ExportOptions())

    private fun rememberExportOptions(options: ExportOptions) {
        val format = options.format
        val width = options.clampedWidth
        val quality = options.jpegQuality
        if (format == lastExportFormat && width == lastExportWidth && quality == lastExportJpegQuality) return
        lastExportFormat = format
        lastExportWidth = width
        lastExportJpegQuality = quality
        settingsStore.setLastExport(format, width, quality)
        publish()
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun consumeShareRequest() {
        _state.update { it.copy(shareRequest = null) }
    }

    private fun export(share: Boolean, options: ExportOptions = ExportOptions()) {
        if (!draftLoaded || _state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            // 在后台线程取快照并渲染，避免导出期间新笔画改变本次导出的文档
            val document = session.document
            val background = document.backgroundId?.let { backgroundBitmaps[it] }
            val paperColor = options.paperColorFor(settingsStore.settings.value.paperStyle)
            // 导出比例始终以当前文档的画布比例为准，保证显示、保存与分享一致
            val resolved = options.copy(canvasRatio = document.canvasRatio)
            val width = resolved.clampedWidth
            val height = resolved.height
            val encoded = runCatching {
                withContext(Dispatchers.Default) {
                    val bitmap = DrawingRenderer.render(
                        document = document,
                        background = background,
                        paperColorArgb = paperColor,
                        outputWidth = width,
                        outputHeight = height,
                    )
                    try {
                        DrawingRenderer.encode(bitmap, resolved.format, resolved.jpegQualityPercent)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            encoded.fold(
                onSuccess = { bytes ->
                    val now = System.currentTimeMillis()
                    val fileName = ExportNaming.fileName(now, format = options.format)
                    if (share) {
                        val shared = runCatching {
                            withContext(Dispatchers.IO) { exporter.writeShareFile(bytes, fileName) }
                        }
                        shared.fold(
                            onSuccess = { uri ->
                                _state.update {
                                    it.copy(
                                        busy = false,
                                        shareRequest = ShareRequest(uri.toString(), options.format.mimeType),
                                    )
                                }
                            },
                            onFailure = {
                                _state.update { it.copy(busy = false, message = "分享图片生成失败") }
                            },
                        )
                    } else {
                        val saved = runCatching {
                            withContext(Dispatchers.IO) {
                                exporter.saveToGallery(bytes, fileName, now, options.format.mimeType)
                            }
                        }
                        saved.fold(
                            onSuccess = { result ->
                                _state.update { it.copy(busy = false, message = "已保存到相册：${result.displayName}") }
                            },
                            onFailure = { error ->
                                _state.update { it.copy(busy = false, message = error.message ?: "保存到相册失败") }
                            },
                        )
                    }
                },
                onFailure = {
                    _state.update { it.copy(busy = false, message = "导出图片失败") }
                },
            )
        }
    }

    /** 启动时读取上次草稿（含撤销 / 重做历史与底图）；没有草稿或文件损坏时清掉残留文件并进入空白画布。 */
    private fun restoreDraft() {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { draftStore.load() }.getOrNull()
            }
            if (saved == null) {
                withContext(Dispatchers.IO) { runCatching { draftStore.clear() } }
                draftLoaded = true
                publish()
                return@launch
            }
            val available = saved.backgrounds
            fun sanitize(document: DrawingDocument): DrawingDocument {
                val id = document.backgroundId ?: return document
                // 底图位图缺失或损坏：放弃底图引用但保留笔画
                return if (id in available) document else document.copy(backgroundId = null)
            }
            val restored = saved.snapshot.let { snapshot ->
                PaintSnapshot(
                    current = sanitize(snapshot.current),
                    undo = snapshot.undo.map(::sanitize),
                    redo = snapshot.redo.map(::sanitize),
                )
            }
            // 沿用草稿里的底图 id（磁盘文件同名），仅把自增计数器推到最大 id 之后避免冲突
            available.forEach { (id, bitmap) -> backgroundBitmaps[id] = bitmap }
            nextBackgroundId = maxOf(nextBackgroundId, (available.keys.maxOrNull() ?: 0L) + 1L)
            persistedBackgroundIds.clear()
            persistedBackgroundIds.addAll(available.keys)
            session.restoreSnapshot(restored)
            draftLoaded = true
            publish()
            _state.update { it.copy(message = "已恢复上次画作") }
        }
    }

    /**
     * 把当前会话快照（当前文档 + 撤销 / 重做历史）写回本地草稿：每次变更都写，底图仅在新增引用时写。
     * 多次连续变更只让最后一次真正落盘（版本号校验 + 互斥锁，写入都在 IO 线程）。
     */
    private fun persistDraft() {
        if (!draftLoaded) return
        val snapshot = session.snapshot()
        val referenced = session.referencedBackgroundIds()
        val backgrounds = buildMap {
            referenced.forEach { id -> backgroundBitmaps[id]?.let { put(id, it) } }
        }
        val version = ++persistVersion
        viewModelScope.launch(Dispatchers.IO) {
            persistMutex.withLock {
                if (version != persistVersion) return@withLock
                runCatching {
                    if (snapshot.current.isEmpty) {
                        draftStore.clear()
                        persistedBackgroundIds.clear()
                    } else {
                        draftStore.saveSnapshot(snapshot)
                        val pending = referenced - persistedBackgroundIds
                        pending.forEach { id ->
                            val bitmap = backgrounds[id] ?: return@forEach
                            draftStore.saveBackground(id, bitmap)
                            persistedBackgroundIds.add(id)
                        }
                        persistedBackgroundIds.retainAll(referenced)
                        draftStore.pruneBackgrounds(persistedBackgroundIds.toSet())
                    }
                }
            }
        }
    }

    private fun pruneBackgrounds() {
        val alive = session.referencedBackgroundIds()
        val iterator = backgroundBitmaps.keys.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() !in alive) iterator.remove()
        }
    }

    private fun publish() {
        _state.update { current ->
            current.copy(
                document = session.document,
                activeStroke = session.activeStroke,
                tool = session.tool,
                colorArgb = session.brushColorArgb,
                brushWidth = session.brushWidth,
                canUndo = session.canUndo,
                canRedo = session.canRedo,
                canClear = session.canClear,
                canvasEmpty = session.isCanvasEmpty,
                hasBackground = session.document.backgroundId != null,
                backgroundBitmap = session.document.backgroundId?.let { backgroundBitmaps[it] },
                recentColors = recentColors,
                customColors = customColors,
                lastExportFormat = lastExportFormat,
                lastExportWidth = lastExportWidth,
                lastExportJpegQuality = lastExportJpegQuality,
            )
        }
    }

    companion object {
        fun factory(
            backgroundLoader: BackgroundLoader,
            exporter: PaintingExporter,
            settingsStore: PaintSettingsStore,
            draftStore: DraftStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PaintViewModel(
                    backgroundLoader = backgroundLoader,
                    exporter = exporter,
                    settingsStore = settingsStore,
                    draftStore = draftStore,
                )
            }
        }
    }
}
