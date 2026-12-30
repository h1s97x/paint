package com.zenkit.paint.ui

import android.graphics.Bitmap
import android.net.Uri
import com.zenkit.paint.data.BackgroundLoader
import com.zenkit.paint.data.DraftStore
import com.zenkit.paint.data.PaintSettingsStore
import com.zenkit.paint.data.PaintingExporter
import com.zenkit.paint.data.SavedDraft
import com.zenkit.paint.domain.BrushSizes
import com.zenkit.paint.domain.CanvasRatio
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.PaintSettings
import com.zenkit.paint.domain.PaintSnapshot
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.Stroke
import com.zenkit.paint.domain.StrokePoint
import com.zenkit.paint.domain.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.never
import org.mockito.Mockito.timeout
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.fail

@OptIn(ExperimentalCoroutinesApi::class)
class PaintViewModelTest {

    private lateinit var backgroundLoader: BackgroundLoader
    private lateinit var exporter: PaintingExporter
    private lateinit var settingsStore: PaintSettingsStore
    private lateinit var draftStore: DraftStore
    private lateinit var settingsFlow: MutableStateFlow<PaintSettings>

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        backgroundLoader = mock(BackgroundLoader::class.java)
        exporter = mock(PaintingExporter::class.java)
        settingsStore = mock(PaintSettingsStore::class.java)
        draftStore = mock(DraftStore::class.java)
        settingsFlow = MutableStateFlow(PaintSettings())
        `when`(settingsStore.settings).thenReturn(settingsFlow)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): PaintViewModel = PaintViewModel(
        backgroundLoader = backgroundLoader,
        exporter = exporter,
        settingsStore = settingsStore,
        draftStore = draftStore,
    )

    /** 启动时的草稿恢复在 IO 线程执行，通过尝试落笔轮询确认已进入可绘制状态。 */
    private fun awaitDraftLoaded(viewModel: PaintViewModel) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            viewModel.startStroke(StrokePoint(1f, 1f))
            if (viewModel.state.value.activeStroke != null) {
                viewModel.cancelStroke()
                return
            }
            Thread.sleep(5)
        }
        fail("draft 未在超时时间内恢复完成")
    }

    private fun awaitUntil(message: String, timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(5)
        }
        fail(message)
    }

    /** 记录 mock 上已发生的方法名，用来断言某类持久化写入从未发生。 */
    private fun draftStoreMethodNames(): List<String> =
        mockingDetails(draftStore).invocations.map { it.method.name }

    @Test
    fun `init restores saved brush settings and clears stale draft on empty load`() {
        settingsFlow.value = PaintSettings(
            tool = PaintTool.ERASER,
            brushColorArgb = 0xFF00AA55.toInt(),
            brushWidth = 24f,
        )
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        val state = viewModel.state.value
        assertEquals(PaintTool.ERASER, state.tool)
        assertEquals(0xFF00AA55.toInt(), state.colorArgb)
        assertEquals(24f, state.brushWidth)
        assertTrue(state.canvasEmpty)
        assertFalse(state.canUndo)
        assertFalse(state.hasBackground)
        verify(draftStore, timeout(3_000)).clear()
    }

    @Test
    fun `selectors update session state and forward to settings store`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.selectTool(PaintTool.ERASER)
        assertEquals(PaintTool.ERASER, viewModel.state.value.tool)
        verify(settingsStore).setBrushTool(PaintTool.ERASER)

        viewModel.selectColor(0x00123456)
        assertEquals(0xFF123456.toInt(), viewModel.state.value.colorArgb)
        verify(settingsStore).setBrushColor(0x00123456)

        viewModel.selectBrushWidth(999f)
        assertEquals(BrushSizes.MAX, viewModel.state.value.brushWidth)
        verify(settingsStore).setBrushWidth(999f)

        viewModel.setThemeMode(ThemeMode.DARK)
        viewModel.setPaperStyle(PaperStyle.CREAM)
        viewModel.setHelpSeen(true)
        verify(settingsStore).setThemeMode(ThemeMode.DARK)
        verify(settingsStore).setPaperStyle(PaperStyle.CREAM)
        verify(settingsStore).setHelpSeen(true)
    }

    @Test
    fun `stroke lifecycle commits document and persists snapshot`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.selectTool(PaintTool.PEN)
        viewModel.selectBrushWidth(BrushSizes.DEFAULT)
        viewModel.startStroke(StrokePoint(10f, 10f))
        viewModel.extendStroke(StrokePoint(30f, 30f))
        assertFalse(viewModel.state.value.canvasEmpty)
        viewModel.finishStroke()

        val state = viewModel.state.value
        val stroke = state.document.strokes.single()
        assertEquals(PaintTool.PEN, stroke.tool)
        assertEquals(BrushSizes.DEFAULT, stroke.width)
        assertEquals(listOf(StrokePoint(10f, 10f), StrokePoint(30f, 30f)), stroke.points)
        assertNull(state.activeStroke)
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)
        assertTrue(state.canClear)
        assertFalse(state.canvasEmpty)

        val expected = PaintSnapshot(current = state.document, undo = listOf(DrawingDocument()))
        verify(draftStore, timeout(3_000)).saveSnapshot(expected)
        verify(draftStore, timeout(3_000)).pruneBackgrounds(emptySet())
        assertFalse("saveBackground" in draftStoreMethodNames())
    }

    @Test
    fun `eraser stroke uses scaled width`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.selectTool(PaintTool.ERASER)
        viewModel.selectBrushWidth(BrushSizes.MAX)
        viewModel.startStroke(StrokePoint(10f, 10f))
        viewModel.finishStroke()

        val stroke = viewModel.state.value.document.strokes.single()
        assertEquals(PaintTool.ERASER, stroke.tool)
        assertEquals(BrushSizes.MAX * BrushSizes.ERASER_SCALE, stroke.width)
        val expected = PaintSnapshot(current = viewModel.state.value.document, undo = listOf(DrawingDocument()))
        verify(draftStore, timeout(3_000)).saveSnapshot(expected)
    }

    @Test
    fun `undo redo and clear update history and persist each change`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        viewModel.startStroke(StrokePoint(10f, 10f))
        viewModel.finishStroke()
        val strokeSnapshot = PaintSnapshot(current = viewModel.state.value.document, undo = listOf(DrawingDocument()))
        verify(draftStore, timeout(3_000)).saveSnapshot(strokeSnapshot)

        viewModel.undo()
        assertTrue(viewModel.state.value.document.isEmpty)
        assertTrue(viewModel.state.value.canRedo)
        assertFalse(viewModel.state.value.canUndo)
        verify(draftStore, timeout(3_000).times(2)).clear()

        viewModel.redo()
        assertEquals(1, viewModel.state.value.document.strokes.size)
        assertFalse(viewModel.state.value.canRedo)
        assertTrue(viewModel.state.value.canUndo)
        verify(draftStore, timeout(3_000).times(2)).saveSnapshot(strokeSnapshot)

        viewModel.clear()
        assertTrue(viewModel.state.value.document.isEmpty)
        assertTrue(viewModel.state.value.canUndo)
        assertFalse(viewModel.state.value.canRedo)
        verify(draftStore, timeout(3_000).times(3)).clear()
    }

    @Test
    fun `history operations on empty canvas do nothing`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        verify(draftStore, timeout(3_000)).clear()

        viewModel.undo()
        viewModel.redo()
        viewModel.clear()
        viewModel.removeBackground()

        assertTrue(viewModel.state.value.canvasEmpty)
        assertFalse(viewModel.state.value.canUndo)
        assertFalse(viewModel.state.value.canRedo)
        assertFalse("saveSnapshot" in draftStoreMethodNames())
        assertFalse("saveBackground" in draftStoreMethodNames())
    }

    @Test
    fun `pickBackground registers bitmap persists it and removeBackground drops it`() {
        val uri = mock(Uri::class.java)
        val bitmap = mock(Bitmap::class.java)
        runBlocking { `when`(backgroundLoader.load(uri)).thenReturn(bitmap) }
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.pickBackground(uri)
        awaitUntil("底图未成功登记") { viewModel.state.value.hasBackground && !viewModel.state.value.busy }
        val state = viewModel.state.value
        assertEquals(1L, state.document.backgroundId)
        assertSame(bitmap, state.backgroundBitmap)
        assertFalse(state.canvasEmpty)
        verify(draftStore, timeout(3_000)).saveBackground(1L, bitmap)
        verify(draftStore, timeout(3_000)).pruneBackgrounds(setOf(1L))

        viewModel.removeBackground()
        assertFalse(viewModel.state.value.hasBackground)
        assertTrue(viewModel.state.value.canvasEmpty)
        assertNull(viewModel.state.value.backgroundBitmap)
        assertNull(viewModel.state.value.document.backgroundId)
        verify(draftStore, timeout(3_000).times(2)).clear()
    }

    @Test
    fun `pickBackground reports failure and clears busy when loader returns null`() {
        val uri = mock(Uri::class.java)
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.pickBackground(uri)
        awaitUntil("未收到读取失败提示") { viewModel.state.value.message == "无法读取所选图片" }
        val state = viewModel.state.value
        assertFalse(state.busy)
        assertFalse(state.hasBackground)
        assertFalse("saveBackground" in draftStoreMethodNames())

        viewModel.consumeMessage()
        assertNull(viewModel.state.value.message)
        viewModel.consumeShareRequest()
        assertNull(viewModel.state.value.shareRequest)
    }

    @Test
    fun `save and share report failure when rendering cannot produce bitmap`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.saveToGallery()
        assertTrue(viewModel.state.value.busy)
        awaitUntil("保存失败提示未出现") { !viewModel.state.value.busy && viewModel.state.value.message == "导出图片失败" }
        verifyNoInteractions(exporter)

        viewModel.consumeMessage()
        viewModel.share()
        awaitUntil("分享失败提示未出现") { !viewModel.state.value.busy && viewModel.state.value.message == "导出图片失败" }
        verifyNoInteractions(exporter)
    }

    @Test
    fun `restoreDraft keeps snapshot history and drops references to missing backgrounds`() {
        val stroke = Stroke(PaintTool.PEN, 0xFF112233.toInt(), 8f, listOf(StrokePoint(10f, 10f)))
        val keptBitmap = mock(Bitmap::class.java)
        val current = DrawingDocument(strokes = listOf(stroke), backgroundId = 7L)
        val undoDoc = DrawingDocument(strokes = listOf(stroke), backgroundId = 9L)
        val redoDoc = DrawingDocument(backgroundId = 7L)
        val saved = SavedDraft(
            snapshot = PaintSnapshot(current = current, undo = listOf(undoDoc), redo = listOf(redoDoc)),
            backgrounds = mapOf(7L to keptBitmap),
        )
        `when`(draftStore.load()).thenReturn(saved)
        val viewModel = createViewModel()
        awaitUntil("草稿未恢复") { viewModel.state.value.message == "已恢复上次画作" }

        val state = viewModel.state.value
        assertEquals(current, state.document)
        assertTrue(state.hasBackground)
        assertSame(keptBitmap, state.backgroundBitmap)
        assertTrue(state.canUndo)
        assertTrue(state.canRedo)
        verify(draftStore, never()).clear()

        // 撤销到引用缺失底图 9 的历史文档：去掉底图引用但保留笔画
        viewModel.undo()
        assertNull(viewModel.state.value.document.backgroundId)
        assertEquals(1, viewModel.state.value.document.strokes.size)
        assertNull(viewModel.state.value.backgroundBitmap)
        assertFalse(viewModel.state.value.hasBackground)

        // 重做回引用底图 7 的文档：底图位图仍可复用
        viewModel.redo()
        assertEquals(7L, viewModel.state.value.document.backgroundId)
        assertSame(keptBitmap, viewModel.state.value.backgroundBitmap)
    }

    @Test
    fun `restored backgrounds advance ids so new picks do not collide`() {
        val existing = mock(Bitmap::class.java)
        val picked = mock(Bitmap::class.java)
        val uri = mock(Uri::class.java)
        val saved = SavedDraft(
            snapshot = PaintSnapshot(current = DrawingDocument(backgroundId = 5L)),
            backgrounds = mapOf(5L to existing),
        )
        `when`(draftStore.load()).thenReturn(saved)
        runBlocking { `when`(backgroundLoader.load(uri)).thenReturn(picked) }
        val viewModel = createViewModel()
        awaitUntil("草稿未恢复") { viewModel.state.value.message == "已恢复上次画作" }

        viewModel.pickBackground(uri)
        awaitUntil("新底图未登记") { viewModel.state.value.document.backgroundId == 6L && !viewModel.state.value.busy }
        assertSame(picked, viewModel.state.value.backgroundBitmap)
        verify(draftStore, timeout(3_000)).saveBackground(6L, picked)
        verify(draftStore, timeout(3_000)).pruneBackgrounds(setOf(5L, 6L))
    }

    @Test
    fun `drawing and export are ignored until draft restoration finishes`() {
        val gate = CountDownLatch(1)
        `when`(draftStore.load()).thenAnswer {
            gate.await(5, TimeUnit.SECONDS)
            null
        }
        val uri = mock(Uri::class.java)
        val viewModel = createViewModel()

        viewModel.startStroke(StrokePoint(10f, 10f))
        viewModel.extendStroke(StrokePoint(20f, 20f))
        viewModel.finishStroke()
        viewModel.undo()
        viewModel.redo()
        viewModel.clear()
        viewModel.removeBackground()
        viewModel.rotateCanvas()
        viewModel.pickBackground(uri)
        viewModel.saveToGallery()
        viewModel.share()

        val state = viewModel.state.value
        assertNull(state.activeStroke)
        assertTrue(state.canvasEmpty)
        assertFalse(state.busy)
        assertNull(state.message)
        verifyNoInteractions(backgroundLoader, exporter)
        assertFalse("saveSnapshot" in draftStoreMethodNames())

        gate.countDown()
        awaitDraftLoaded(viewModel)
        verify(draftStore, timeout(3_000)).clear()
    }

    @Test
    fun `setCanvasRatio persists ratio remaps existing content and is undoable`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        val square = CanvasRatio.create(1, 1)!!
        val wide = CanvasRatio.create(4, 3)!!

        viewModel.setCanvasRatio(square)
        assertEquals(square, viewModel.state.value.document.canvasRatio)
        assertFalse(viewModel.state.value.canUndo)
        verify(settingsStore).setCanvasRatio(square)

        viewModel.startStroke(StrokePoint(0f, 0f))
        viewModel.extendStroke(StrokePoint(1080f, 1080f))
        viewModel.finishStroke()
        val squareDocument = viewModel.state.value.document
        verify(draftStore, timeout(3_000)).saveSnapshot(PaintSnapshot(current = squareDocument, undo = listOf(DrawingDocument(canvasRatio = square))))

        viewModel.setCanvasRatio(wide)
        val remapped = viewModel.state.value.document
        assertEquals(wide, remapped.canvasRatio)
        assertTrue(viewModel.state.value.canUndo)
        verify(settingsStore).setCanvasRatio(wide)
        val expectedSnapshot = PaintSnapshot(
            current = remapped,
            undo = listOf(DrawingDocument(canvasRatio = square), squareDocument),
        )
        verify(draftStore, timeout(3_000)).saveSnapshot(expectedSnapshot)

        viewModel.undo()
        assertEquals(square, viewModel.state.value.document.canvasRatio)
        assertEquals(squareDocument, viewModel.state.value.document)
        assertEquals(square, viewModel.state.value.document.canvasRatio)
    }

    @Test
    fun `rotateCanvas rotates strokes persists ratio and is undoable`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        viewModel.startStroke(StrokePoint(0f, 0f))
        viewModel.extendStroke(StrokePoint(1080f, 1440f))
        viewModel.finishStroke()
        val initialDocument = viewModel.state.value.document
        val initialRevision = viewModel.state.value.viewRevision

        viewModel.rotateCanvas()

        val state = viewModel.state.value
        val rotated = state.document
        assertEquals(CanvasRatio(4, 3), rotated.canvasRatio)
        assertEquals(initialRevision + 1, state.viewRevision)
        assertTrue(state.canUndo)
        verify(settingsStore).setCanvasRatio(CanvasRatio(4, 3))
        val stroke = rotated.strokes.single()
        assertEquals(2, stroke.points.size)
        assertEquals(1080f, stroke.points[0].x, 0.01f)
        assertEquals(0f, stroke.points[0].y, 0.01f)
        assertEquals(0f, stroke.points[1].x, 0.01f)
        assertEquals(810f, stroke.points[1].y, 0.01f)
        val expectedSnapshot = PaintSnapshot(
            current = rotated,
            undo = listOf(DrawingDocument(), initialDocument),
        )
        verify(draftStore, timeout(3_000)).saveSnapshot(expectedSnapshot)

        viewModel.undo()
        assertEquals(CanvasRatio.DEFAULT, viewModel.state.value.document.canvasRatio)
        assertEquals(initialDocument, viewModel.state.value.document)
    }

    @Test
    fun `rotateCanvas on blank canvas updates ratio without history`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        verify(draftStore, timeout(3_000)).clear()

        viewModel.rotateCanvas()

        val state = viewModel.state.value
        assertEquals(CanvasRatio(4, 3), state.document.canvasRatio)
        assertTrue(state.document.isEmpty)
        assertFalse(state.canUndo)
        assertFalse(state.canRedo)
        assertEquals(1, state.viewRevision)
        verify(settingsStore).setCanvasRatio(CanvasRatio(4, 3))
        verify(draftStore, timeout(3_000).times(2)).clear()
        assertFalse("saveSnapshot" in draftStoreMethodNames())
    }

    @Test
    fun `rotateCanvas on blank square canvas does nothing`() {
        val square = CanvasRatio.create(1, 1)!!
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        viewModel.setCanvasRatio(square)
        val revision = viewModel.state.value.viewRevision

        viewModel.rotateCanvas()

        val state = viewModel.state.value
        assertEquals(square, state.document.canvasRatio)
        assertEquals(revision, state.viewRevision)
        assertFalse(state.canUndo)
        verify(settingsStore, times(1)).setCanvasRatio(square)
        assertFalse("saveSnapshot" in draftStoreMethodNames())
    }

    @Test
    fun `init restores saved canvas ratio before draft loads`() {
        val tall = CanvasRatio.create(9, 16)!!
        settingsFlow.value = PaintSettings(canvasRatio = tall)
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        assertEquals(tall, viewModel.state.value.document.canvasRatio)
    }

    @Test
    fun `init restores palette history`() {
        val red = 0xFFE53935.toInt()
        val blue = 0xFF279CF0.toInt()
        val green = 0xFF34B45A.toInt()
        settingsFlow.value = PaintSettings(
            recentColors = listOf(red, red, blue),
            customColors = listOf(green),
        )
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        val state = viewModel.state.value
        assertEquals(listOf(red, blue), state.recentColors)
        assertEquals(listOf(green), state.customColors)
    }

    @Test
    fun `init restores remembered export options`() {
        settingsFlow.value = PaintSettings(
            exportFormat = ExportFormat.JPG,
            exportWidth = 1440,
            exportJpegQuality = JpegQuality.HIGH,
        )
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        val state = viewModel.state.value
        assertEquals(ExportFormat.JPG, state.lastExportFormat)
        assertEquals(1440, state.lastExportWidth)
        assertEquals(JpegQuality.HIGH, state.lastExportJpegQuality)
    }

    @Test
    fun `selecting colors records deduplicated recent history and persists`() {
        val red = 0xFFE53935.toInt()
        val blue = 0xFF279CF0.toInt()
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.selectColor(0x00E53935)
        assertEquals(listOf(red), viewModel.state.value.recentColors)
        verify(settingsStore).setRecentColors(listOf(red))

        viewModel.selectColor(blue)
        assertEquals(listOf(blue, red), viewModel.state.value.recentColors)
        verify(settingsStore).setRecentColors(listOf(blue, red))

        viewModel.selectColor(red)
        assertEquals(listOf(red, blue), viewModel.state.value.recentColors)
        verify(settingsStore).setRecentColors(listOf(red, blue))
    }

    @Test
    fun `saving and removing custom colors updates state and persists`() {
        val custom = 0xFF123456.toInt()
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)

        viewModel.saveCustomColor(0x00123456)
        assertEquals(listOf(custom), viewModel.state.value.customColors)
        verify(settingsStore).setCustomColors(listOf(custom))

        // 重复保存不重复写入
        viewModel.saveCustomColor(custom)
        assertEquals(listOf(custom), viewModel.state.value.customColors)
        verify(settingsStore, times(1)).setCustomColors(listOf(custom))

        viewModel.removeCustomColor(custom)
        assertTrue(viewModel.state.value.customColors.isEmpty())
        verify(settingsStore).setCustomColors(emptyList<Int>())
    }

    @Test
    fun `saving to gallery remembers export selection and persists once`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        val chosen = ExportOptions(
            format = ExportFormat.JPG,
            width = 1440,
            jpegQuality = JpegQuality.HIGH,
        )

        viewModel.saveToGallery(chosen)
        awaitUntil("导出失败提示未出现") { !viewModel.state.value.busy && viewModel.state.value.message == "导出图片失败" }
        val state = viewModel.state.value
        assertEquals(ExportFormat.JPG, state.lastExportFormat)
        assertEquals(1440, state.lastExportWidth)
        assertEquals(JpegQuality.HIGH, state.lastExportJpegQuality)
        verify(settingsStore).setLastExport(ExportFormat.JPG, 1440, JpegQuality.HIGH)

        // 相同规格再次保存不重复写设置；分享保持 PNG 且不覆盖上次保存选择
        viewModel.consumeMessage()
        viewModel.saveToGallery(chosen)
        awaitUntil("第二次导出失败提示未出现") { !viewModel.state.value.busy && viewModel.state.value.message == "导出图片失败" }
        viewModel.consumeMessage()
        viewModel.share()
        awaitUntil("分享失败提示未出现") { !viewModel.state.value.busy && viewModel.state.value.message == "导出图片失败" }
        assertEquals(ExportFormat.JPG, viewModel.state.value.lastExportFormat)
        verify(settingsStore, times(1)).setLastExport(ExportFormat.JPG, 1440, JpegQuality.HIGH)
        verify(settingsStore, never()).setLastExport(ExportFormat.PNG, ExportOptions.DEFAULT_WIDTH, JpegQuality.STANDARD)
    }

    @Test
    fun `saving webp to gallery remembers format width and quality`() {
        val viewModel = createViewModel()
        awaitDraftLoaded(viewModel)
        val chosen = ExportOptions(
            format = ExportFormat.WEBP,
            width = 720,
            jpegQuality = JpegQuality.LOW,
        )

        viewModel.saveToGallery(chosen)
        awaitUntil("WebP 导出失败提示未出现") { !viewModel.state.value.busy && viewModel.state.value.message == "导出图片失败" }
        val state = viewModel.state.value
        assertEquals(ExportFormat.WEBP, state.lastExportFormat)
        assertEquals(720, state.lastExportWidth)
        assertEquals(JpegQuality.LOW, state.lastExportJpegQuality)
        verify(settingsStore).setLastExport(ExportFormat.WEBP, 720, JpegQuality.LOW)
    }

    @Test
    fun `restoreDraft keeps saved canvas ratio in current and history`() {
        val wide = CanvasRatio.create(16, 9)!!
        val square = CanvasRatio.create(1, 1)!!
        val current = DrawingDocument(canvasRatio = wide)
        val undo = DrawingDocument(canvasRatio = square)
        `when`(draftStore.load()).thenReturn(
            SavedDraft(
                snapshot = PaintSnapshot(current = current, undo = listOf(undo)),
                backgrounds = emptyMap(),
            ),
        )
        val viewModel = createViewModel()
        awaitUntil("草稿未恢复") { viewModel.state.value.message == "已恢复上次画作" }
        assertEquals(wide, viewModel.state.value.document.canvasRatio)
        viewModel.undo()
        assertEquals(square, viewModel.state.value.document.canvasRatio)
    }
}
