package com.zenkit.paint.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zenkit.paint.domain.BrushSizes
import com.zenkit.paint.domain.CanvasTransform
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.DrawingDocument
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.LayoutPolicy
import com.zenkit.paint.domain.PaintA11y
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.PermissionPolicy
import com.zenkit.paint.domain.Stroke
import com.zenkit.paint.domain.StrokePoint
import com.zenkit.paint.domain.ThemeMode
import com.zenkit.paint.ui.components.BrushPreview
import com.zenkit.paint.ui.components.ColorSwatch
import com.zenkit.paint.ui.components.CustomColorButton
import com.zenkit.paint.ui.components.PaintEmptyState
import com.zenkit.paint.ui.components.PaintIconButton
import com.zenkit.paint.ui.components.PaintIcons
import com.zenkit.paint.ui.components.PaintLoadingOverlay
import com.zenkit.paint.ui.components.RevealOnEnter
import com.zenkit.paint.ui.components.ToolSegmentButton
import com.zenkit.paint.ui.theme.LocalPaintPalette
import com.zenkit.paint.ui.theme.PaintMotion
import com.zenkit.paint.ui.theme.PaintShapes

/**
 * 画图主界面：顶栏操作 + 画布 + 工具面板（工具 / 历史 / 清空 / 调色板 / 粗细）。
 * 窄屏纵向堆叠，宽屏（横屏 / 平板，>= 600dp）改为左侧画布 + 右侧工具面板；对话框与流程逻辑一致。
 */
@Composable
fun PaintScreen(
    viewModel: PaintViewModel,
    state: PaintUiState,
    themeMode: ThemeMode,
    paperStyle: PaperStyle = PaperStyle.WHITE,
    helpSeen: Boolean = true,
) {
    val palette = LocalPaintPalette.current
    val context = LocalContext.current

    // 旋转屏幕 / 分屏等配置重建后保留弹窗开关与等待权限的导出规格
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showBackgroundMenu by rememberSaveable { mutableStateOf(false) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingLegacyFormatName by rememberSaveable { mutableStateOf("") }
    var pendingLegacyWidth by rememberSaveable { mutableStateOf(0) }
    var pendingLegacyQualityName by rememberSaveable { mutableStateOf("") }
    var showHelp by rememberSaveable(helpSeen) { mutableStateOf(!helpSeen) }
    val dismissHelp = {
        showHelp = false
        viewModel.setHelpSeen(true)
    }

    // 系统相册选择器（Photo Picker）：无需读取媒体权限，只拿到用户选中的那张图
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickBackground(uri)
    }
    val launchPhotoPicker = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // Android 8 / 8.1 写公共相册目录需要旧版存储权限；授权后按用户刚选的导出规格继续保存
    val legacyPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pendingFormat = pendingLegacyFormatName
        val pendingWidth = pendingLegacyWidth
        val pendingQuality = pendingLegacyQualityName
        pendingLegacyFormatName = ""
        pendingLegacyWidth = 0
        pendingLegacyQualityName = ""
        if (granted && pendingFormat.isNotEmpty() && pendingWidth > 0) {
            viewModel.saveToGallery(
                ExportOptions(
                    format = ExportFormat.fromName(pendingFormat),
                    width = pendingWidth,
                    jpegQuality = JpegQuality.fromName(pendingQuality),
                ),
            )
        }
    }

    val startSave = { options: ExportOptions ->
        val sdkInt = Build.VERSION.SDK_INT
        val granted = ContextCompat.checkSelfPermission(
            context,
            PermissionPolicy.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
        val grants = if (granted) setOf(PermissionPolicy.WRITE_EXTERNAL_STORAGE) else emptySet()
        if (PermissionPolicy.canSaveToGallery(sdkInt, grants)) {
            viewModel.saveToGallery(options)
        } else {
            pendingLegacyFormatName = options.format.name
            pendingLegacyWidth = options.clampedWidth
            pendingLegacyQualityName = options.jpegQuality.name
            legacyPermissionLauncher.launch(PermissionPolicy.WRITE_EXTERNAL_STORAGE)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
                .statusBarsPadding(),
        ) {
            val wide = LayoutPolicy.isWide(maxWidth.value)
            val panelWidth = LayoutPolicy.sidePanelWidth(maxWidth.value).dp
            val topBar: @Composable () -> Unit = {
                RevealOnEnter(index = 0, modifier = Modifier.fillMaxWidth()) {
                    PaintTopBar(
                        state = state,
                        onBackgroundClick = {
                            if (state.hasBackground) showBackgroundMenu = true else launchPhotoPicker()
                        },
                        onSaveClick = { showExportDialog = true },
                        onShareClick = viewModel::share,
                        onHelpClick = { showHelp = true },
                        onThemeClick = { showThemeDialog = true },
                    )
                }
            }
            val canvasArea: @Composable () -> Unit = {
                PaintCanvasArea(
                    background = state.backgroundBitmap,
                    document = state.document,
                    activeStroke = state.activeStroke,
                    canvasEmpty = state.canvasEmpty,
                    hasBackground = state.hasBackground,
                    tool = state.tool,
                    colorArgb = state.colorArgb,
                    brushWidth = state.brushWidth,
                    paperStyle = paperStyle,
                    viewRevision = state.viewRevision,
                    onStrokeStart = { point, time -> viewModel.startStroke(point, time) },
                    onStrokeMove = { point, time -> viewModel.extendStroke(point, time) },
                    onStrokeEnd = viewModel::finishStroke,
                    onStrokeCancel = viewModel::cancelStroke,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            val toolPanel: @Composable (Boolean) -> Unit = { isWide ->
                PaintToolPanel(
                    state = state,
                    wide = isWide,
                    onSelectTool = viewModel::selectTool,
                    onSelectColor = viewModel::selectColor,
                    onRemoveCustomColor = viewModel::removeCustomColor,
                    onOpenColorPicker = { showColorPicker = true },
                    onSelectBrushWidth = viewModel::selectBrushWidth,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onClear = { showClearConfirm = true },
                )
            }

            if (wide) {
                Column(modifier = Modifier.fillMaxSize()) {
                    topBar()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        RevealOnEnter(
                            index = 1,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            canvasArea()
                        }
                        RevealOnEnter(
                            index = 2,
                            modifier = Modifier
                                .width(panelWidth)
                                .fillMaxHeight()
                                .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                        ) {
                            toolPanel(true)
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    topBar()
                    RevealOnEnter(
                        index = 1,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        canvasArea()
                    }
                    RevealOnEnter(index = 2, modifier = Modifier.fillMaxWidth()) {
                        toolPanel(false)
                    }
                }
            }
        }

        // 导出 / 读图处理中遮罩：淡入淡出并拦截触摸
        PaintLoadingOverlay(
            visible = state.busy,
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (showClearConfirm) {
        ClearConfirmDialog(
            onConfirm = {
                showClearConfirm = false
                viewModel.clear()
            },
            onDismiss = { showClearConfirm = false },
        )
    }

    if (showColorPicker) {
        ColorPickerDialog(
            initialArgb = state.colorArgb,
            savedColors = state.customColors,
            onSaveColor = viewModel::saveCustomColor,
            onDeleteColor = viewModel::removeCustomColor,
            onConfirm = { argb ->
                showColorPicker = false
                viewModel.selectColor(argb)
                if (state.tool == PaintTool.ERASER) viewModel.selectTool(PaintTool.PEN)
            },
            onDismiss = { showColorPicker = false },
        )
    }

    if (showThemeDialog) {
        ThemeDialog(
            currentMode = themeMode,
            currentPaperStyle = paperStyle,
            currentRatio = state.document.canvasRatio,
            onSelect = { mode ->
                showThemeDialog = false
                viewModel.setThemeMode(mode)
            },
            onSelectPaper = { style ->
                showThemeDialog = false
                viewModel.setPaperStyle(style)
            },
            onSelectRatio = viewModel::setCanvasRatio,
            onRotateCanvas = viewModel::rotateCanvas,
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showBackgroundMenu) {
        BackgroundDialog(
            onReplace = {
                showBackgroundMenu = false
                launchPhotoPicker()
            },
            onRemove = {
                showBackgroundMenu = false
                viewModel.removeBackground()
            },
            onDismiss = { showBackgroundMenu = false },
        )
    }

    if (showExportDialog) {
        ExportDialog(
            initialOptions = ExportOptions(
                format = state.lastExportFormat,
                width = state.lastExportWidth,
                canvasRatio = state.document.canvasRatio,
                jpegQuality = state.lastExportJpegQuality,
            ),
            paperStyle = paperStyle,
            canvasRatio = state.document.canvasRatio,
            onConfirm = { options ->
                showExportDialog = false
                startSave(options)
            },
            onDismiss = { showExportDialog = false },
        )
    }

    if (showHelp) {
        HelpDialog(onDismiss = dismissHelp)
    }
}

/** 顶栏：左侧标题 + 右侧操作胶囊（不随工具面板滚动）。 */
@Composable
private fun PaintTopBar(
    state: PaintUiState,
    onBackgroundClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onHelpClick: () -> Unit,
    onThemeClick: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "画图",
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
        )
        Spacer(Modifier.weight(1f))
        Surface(
            color = palette.surface,
            shape = PaintShapes.Card,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PaintIconButton(
                    icon = PaintIcons.Image,
                    contentDescription = if (state.hasBackground) "更换或移除底图" else "从相册选底图",
                    enabled = !state.busy,
                    onClick = onBackgroundClick,
                )
                PaintIconButton(
                    icon = PaintIcons.Save,
                    contentDescription = "保存到相册",
                    enabled = !state.busy,
                    onClick = onSaveClick,
                )
                PaintIconButton(
                    icon = PaintIcons.Share,
                    contentDescription = "分享",
                    enabled = !state.busy,
                    onClick = onShareClick,
                )
                PaintIconButton(
                    icon = PaintIcons.Help,
                    contentDescription = "使用帮助",
                    onClick = onHelpClick,
                )
                PaintIconButton(
                    icon = PaintIcons.Theme,
                    contentDescription = "外观与画布设置",
                    onClick = onThemeClick,
                )
            }
        }
    }
}

/** 画布区：在可用空间内按文档当前比例等比居中，纸面颜色跟随纸面风格设置。 */
@Composable
private fun PaintCanvasArea(
    background: Bitmap?,
    document: DrawingDocument,
    activeStroke: Stroke?,
    canvasEmpty: Boolean,
    hasBackground: Boolean,
    tool: PaintTool,
    colorArgb: Int,
    brushWidth: Float,
    paperStyle: PaperStyle,
    viewRevision: Int = 0,
    onStrokeStart: (StrokePoint, Long) -> Unit,
    onStrokeMove: (StrokePoint, Long) -> Unit,
    onStrokeEnd: () -> Unit,
    onStrokeCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPaintPalette.current
    // 视图缩放 / 平移只影响显示与触摸映射，不进入文档与草稿；切换画布比例或整体旋转时回到初始视图
    var transform by remember(document.canvasRatio, viewRevision) { mutableStateOf(CanvasTransform.IDENTITY) }
    BoxWithConstraints(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ratio = document.canvasRatio
        val canvasWidth = LayoutPolicy.canvasWidth(maxWidth.value, maxHeight.value, ratio.aspectRatio).dp
        Box(
            modifier = Modifier
                .width(canvasWidth)
                .aspectRatio(ratio.aspectRatio)
                .shadow(10.dp, PaintShapes.Canvas)
                .clip(PaintShapes.Canvas)
                .background(Color(paperStyle.argb))
                .border(1.dp, palette.hairline, PaintShapes.Canvas),
        ) {
            DrawingCanvas(
                background = background,
                document = document,
                activeStroke = activeStroke,
                onStrokeStart = onStrokeStart,
                onStrokeMove = onStrokeMove,
                onStrokeEnd = onStrokeEnd,
                onStrokeCancel = onStrokeCancel,
                modifier = Modifier.fillMaxSize(),
                paperStyle = paperStyle,
                stateDescription = PaintA11y.canvasSummary(
                    strokeCount = document.strokes.size,
                    hasBackground = hasBackground,
                    paperStyle = paperStyle,
                    tool = tool,
                    colorArgb = colorArgb,
                    brushWidth = brushWidth,
                    canvasRatio = document.canvasRatio,
                ),
                transform = transform,
                onTransform = { zoom, focus, pan, viewWidth, viewHeight ->
                    transform = transform
                        .zoomBy(zoom, focus.x, focus.y, viewWidth, viewHeight)
                        .panBy(pan.x, pan.y, viewWidth, viewHeight)
                },
            )
            // 首笔落下即淡出，清空 / 撤销回空画布时再轻弹淡入
            CanvasEmptyHint(
                visible = canvasEmpty,
                paperStyle = paperStyle,
                modifier = Modifier.align(Alignment.Center),
            )
            if (!transform.isIdentity) {
                CanvasViewResetButton(
                    onClick = { transform = CanvasTransform.IDENTITY },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                )
            }
        }
    }
}

/** 画布视图复位按钮：仅在缩放 / 平移后出现，点击回到铺满视图。 */
@Composable
private fun CanvasViewResetButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPaintPalette.current
    Surface(
        modifier = modifier
            .semantics { contentDescription = "复位画布视图" }
            .clickable(onClick = onClick),
        color = palette.surface,
        shape = PaintShapes.Pill,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Text(
            text = "复位视图",
            style = MaterialTheme.typography.labelMedium,
            color = palette.text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** 工具面板：窄屏为底部大圆角面板，宽屏为右侧圆角卡片；内部同样按「工具 / 调色板 / 粗细」分层。 */
@Composable
private fun PaintToolPanel(
    state: PaintUiState,
    wide: Boolean,
    onSelectTool: (PaintTool) -> Unit,
    onSelectColor: (Int) -> Unit,
    onRemoveCustomColor: (Int) -> Unit,
    onOpenColorPicker: () -> Unit,
    onSelectBrushWidth: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    Surface(
        modifier = if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = if (wide) PaintShapes.Panel else PaintShapes.Sheet,
        shadowElevation = if (wide) 12.dp else 18.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (wide) Modifier else Modifier.navigationBarsPadding())
                .padding(horizontal = 16.dp)
                .padding(top = if (wide) 16.dp else 8.dp, bottom = 12.dp),
        ) {
            if (!wide) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(PaintShapes.Pill)
                        .background(palette.muted.copy(alpha = 0.35f)),
                )
                Spacer(Modifier.height(10.dp))
            }

            // 第一行：画笔 / 橡皮 / 形状（可横向滑动）+ 撤销 / 重做 / 清空
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(PaintShapes.Pill)
                        .background(palette.surfaceAlt)
                        .horizontalScroll(rememberScrollState())
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolSegmentButton(
                        icon = PaintIcons.Brush,
                        label = "画笔",
                        selected = state.tool == PaintTool.PEN,
                        onClick = { onSelectTool(PaintTool.PEN) },
                    )
                    ToolSegmentButton(
                        icon = PaintIcons.Eraser,
                        label = "橡皮",
                        selected = state.tool == PaintTool.ERASER,
                        onClick = { onSelectTool(PaintTool.ERASER) },
                    )
                    ShapeToolMenuButton(
                        currentTool = state.tool,
                        onSelectTool = onSelectTool,
                    )
                }
                PaintIconButton(
                    icon = PaintIcons.Undo,
                    contentDescription = "撤销",
                    enabled = state.canUndo,
                    onClick = onUndo,
                )
                PaintIconButton(
                    icon = PaintIcons.Redo,
                    contentDescription = "重做",
                    enabled = state.canRedo,
                    onClick = onRedo,
                )
                PaintIconButton(
                    icon = PaintIcons.Trash,
                    contentDescription = "清空",
                    enabled = state.canClear,
                    tint = if (state.canClear) palette.danger else null,
                    onClick = onClear,
                )
            }

            Spacer(Modifier.height(10.dp))

            // 第二行：最近使用 + 预设色板 + 已保存自定义色 + 自定义取色入口，托盘底色与面板区分层次
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PaintShapes.Tray)
                    .background(palette.surfaceAlt)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (state.recentColors.isNotEmpty()) {
                    PaletteTrayLabel(text = "最近")
                    state.recentColors.forEach { argb ->
                        ColorSwatch(
                            argb = argb,
                            selected = state.tool != PaintTool.ERASER && state.colorArgb == argb,
                            onClick = {
                                onSelectColor(argb)
                                if (state.tool == PaintTool.ERASER) onSelectTool(PaintTool.PEN)
                            },
                            description = "最近使用颜色 ${PaintA11y.colorName(argb)}",
                        )
                    }
                    PaletteTrayDivider()
                }
                ColorPalette.presets.forEachIndexed { index, argb ->
                    RevealOnEnter(index = index) {
                        ColorSwatch(
                            argb = argb,
                            selected = state.tool != PaintTool.ERASER && state.colorArgb == argb,
                            onClick = {
                                onSelectColor(argb)
                                if (state.tool == PaintTool.ERASER) onSelectTool(PaintTool.PEN)
                            },
                        )
                    }
                }
                if (state.customColors.isNotEmpty()) {
                    PaletteTrayDivider()
                    PaletteTrayLabel(text = "已保存")
                    state.customColors.forEach { argb ->
                        ColorSwatch(
                            argb = argb,
                            selected = state.tool != PaintTool.ERASER && state.colorArgb == argb,
                            onClick = {
                                onSelectColor(argb)
                                if (state.tool == PaintTool.ERASER) onSelectTool(PaintTool.PEN)
                            },
                            description = "已保存自定义颜色 ${PaintA11y.colorName(argb)}，长按删除",
                            onLongClick = { onRemoveCustomColor(argb) },
                            longClickLabel = "从已保存颜色中删除",
                        )
                    }
                }
                RevealOnEnter(index = ColorPalette.presets.size) {
                    CustomColorButton(
                        selected = state.colorArgb !in ColorPalette.presets,
                        onClick = onOpenColorPicker,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // 第三行：笔宽预览 + 滑杆
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PaintShapes.Menu)
                    .background(palette.surfaceAlt)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "粗细",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.width(6.dp))
                BrushPreview(
                    tool = state.tool,
                    color = Color(state.colorArgb),
                    fraction = BrushSizes.fraction(state.brushWidth),
                )
                Slider(
                    value = BrushSizes.fraction(state.brushWidth),
                    onValueChange = { onSelectBrushWidth(BrushSizes.fromFraction(it)) },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .semantics {
                            contentDescription = "笔宽"
                            stateDescription = PaintA11y.brushWidthLabel(state.brushWidth)
                        },
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.muted.copy(alpha = 0.28f),
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

/** 形状工具入口：点击展开直线 / 矩形 / 椭圆菜单，当前选中形状时直接显示其图标与名称。 */
@Composable
private fun ShapeToolMenuButton(
    currentTool: PaintTool,
    onSelectTool: (PaintTool) -> Unit,
) {
    val palette = LocalPaintPalette.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val activeShape = currentTool.takeIf { it.isShape }
    val label = activeShape?.let(PaintA11y::toolName) ?: "形状"
    val icon = when (activeShape) {
        PaintTool.LINE -> PaintIcons.Line
        PaintTool.RECTANGLE -> PaintIcons.Rectangle
        PaintTool.ELLIPSE -> PaintIcons.Ellipse
        else -> PaintIcons.Shapes
    }
    Box {
        ToolSegmentButton(
            icon = icon,
            label = label,
            selected = activeShape != null,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = palette.surface,
        ) {
            PaintTool.SHAPES.forEach { tool ->
                val selected = tool == activeShape
                val toolIcon = when (tool) {
                    PaintTool.LINE -> PaintIcons.Line
                    PaintTool.RECTANGLE -> PaintIcons.Rectangle
                    else -> PaintIcons.Ellipse
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            text = PaintA11y.toolName(tool),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) palette.accent else palette.text,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = toolIcon,
                            contentDescription = null,
                            tint = if (selected) palette.accent else palette.text,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = PaintIcons.Check,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelectTool(tool)
                    },
                )
            }
        }
    }
}

/** 调色板托盘内的小节文字（最近 / 已保存）。 */
@Composable
private fun PaletteTrayLabel(text: String) {
    val palette = LocalPaintPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = palette.muted,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** 调色板托盘内的竖向分隔线。 */
@Composable
private fun PaletteTrayDivider() {
    val palette = LocalPaintPalette.current
    Box(
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .size(width = 1.dp, height = 24.dp)
            .background(palette.muted.copy(alpha = 0.25f)),
    )
}

/** 空白画布提示：独立于 Column / Box 作用域，避免与 ColumnScope.AnimatedVisibility 重载冲突。 */
@Composable
private fun CanvasEmptyHint(
    visible: Boolean,
    paperStyle: PaperStyle,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(PaintMotion.MEDIUM, easing = PaintMotion.EnterEasing)) +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(PaintMotion.SLOW, easing = PaintMotion.EnterEasing),
            ),
        exit = fadeOut(tween(PaintMotion.FAST, easing = PaintMotion.ExitEasing)),
    ) {
        PaintEmptyState(paperStyle = paperStyle)
    }
}
