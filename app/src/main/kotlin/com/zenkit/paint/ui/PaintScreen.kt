package com.zenkit.paint.ui

import android.content.pm.PackageManager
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.zenkit.paint.domain.CanvasSpec
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.PaintA11y
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.PermissionPolicy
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
 * 画图主界面：顶栏操作 + 画布 + 底部工具面板（工具 / 历史 / 清空 / 调色板 / 粗细）。
 * 背景为浅深微渐变，顶栏、画布、底部面板错峰入场；底部面板用分层圆角卡片承载工具与调色板。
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

    var showClearConfirm by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showBackgroundMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingLegacyOptions by remember { mutableStateOf<ExportOptions?>(null) }
    var showHelp by remember(helpSeen) { mutableStateOf(!helpSeen) }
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
        val pending = pendingLegacyOptions
        pendingLegacyOptions = null
        if (granted && pending != null) viewModel.saveToGallery(pending)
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
            pendingLegacyOptions = options
            legacyPermissionLauncher.launch(PermissionPolicy.WRITE_EXTERNAL_STORAGE)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
                .statusBarsPadding(),
        ) {
            // 顶栏：左侧标题 + 右侧操作胶囊（不随底部面板滚动）
            RevealOnEnter(index = 0, modifier = Modifier.fillMaxWidth()) {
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
                                onClick = {
                                    if (state.hasBackground) showBackgroundMenu = true else launchPhotoPicker()
                                },
                            )
                            PaintIconButton(
                                icon = PaintIcons.Save,
                                contentDescription = "保存到相册",
                                enabled = !state.busy,
                                onClick = { showExportDialog = true },
                            )
                            PaintIconButton(
                                icon = PaintIcons.Share,
                                contentDescription = "分享",
                                enabled = !state.busy,
                                onClick = viewModel::share,
                            )
                            PaintIconButton(
                                icon = PaintIcons.Help,
                                contentDescription = "使用帮助",
                                onClick = { showHelp = true },
                            )
                            PaintIconButton(
                                icon = PaintIcons.Theme,
                                contentDescription = "外观设置",
                                onClick = { showThemeDialog = true },
                            )
                        }
                    }
                }
            }

            // 画布区：保持固定 3:4 比例并居中，纸面颜色跟随纸面风格设置
            RevealOnEnter(index = 1, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(CanvasSpec.ASPECT_RATIO)
                            .shadow(10.dp, PaintShapes.Canvas)
                            .clip(PaintShapes.Canvas)
                            .background(Color(paperStyle.argb))
                            .border(1.dp, palette.hairline, PaintShapes.Canvas),
                    ) {
                        DrawingCanvas(
                            background = state.backgroundBitmap,
                            document = state.document,
                            activeStroke = state.activeStroke,
                            onStrokeStart = viewModel::startStroke,
                            onStrokeMove = viewModel::extendStroke,
                            onStrokeEnd = viewModel::finishStroke,
                            modifier = Modifier.fillMaxSize(),
                            paperStyle = paperStyle,
                            stateDescription = PaintA11y.canvasSummary(
                                strokeCount = state.document.strokes.size,
                                hasBackground = state.hasBackground,
                                paperStyle = paperStyle,
                                tool = state.tool,
                                colorArgb = state.colorArgb,
                                brushWidth = state.brushWidth,
                            ),
                        )
                        // 首笔落下即淡出，清空 / 撤销回空画布时再轻弹淡入
                        CanvasEmptyHint(
                            visible = state.canvasEmpty,
                            paperStyle = paperStyle,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            }

            // 底部工具面板：上沿 28dp 大圆角，内部按「工具 / 调色板 / 粗细」分层
            RevealOnEnter(index = 2, modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = palette.surface,
                    shape = PaintShapes.Sheet,
                    shadowElevation = 18.dp,
                    border = BorderStroke(1.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp, bottom = 12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(width = 36.dp, height = 4.dp)
                                .clip(PaintShapes.Pill)
                                .background(palette.muted.copy(alpha = 0.35f)),
                        )
                        Spacer(Modifier.height(10.dp))

                        // 第一行：画笔 / 橡皮 + 撤销 / 重做 / 清空
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .clip(PaintShapes.Pill)
                                    .background(palette.surfaceAlt)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                ToolSegmentButton(
                                    icon = PaintIcons.Brush,
                                    label = "画笔",
                                    selected = state.tool == PaintTool.PEN,
                                    onClick = { viewModel.selectTool(PaintTool.PEN) },
                                )
                                ToolSegmentButton(
                                    icon = PaintIcons.Eraser,
                                    label = "橡皮",
                                    selected = state.tool == PaintTool.ERASER,
                                    onClick = { viewModel.selectTool(PaintTool.ERASER) },
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            PaintIconButton(
                                icon = PaintIcons.Undo,
                                contentDescription = "撤销",
                                enabled = state.canUndo,
                                onClick = viewModel::undo,
                            )
                            PaintIconButton(
                                icon = PaintIcons.Redo,
                                contentDescription = "重做",
                                enabled = state.canRedo,
                                onClick = viewModel::redo,
                            )
                            PaintIconButton(
                                icon = PaintIcons.Trash,
                                contentDescription = "清空",
                                enabled = state.canClear,
                                tint = if (state.canClear) palette.danger else null,
                                onClick = { showClearConfirm = true },
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // 第二行：预设色板 + 自定义颜色，托盘底色与面板区分层次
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
                            ColorPalette.presets.forEachIndexed { index, argb ->
                                RevealOnEnter(index = index) {
                                    ColorSwatch(
                                        argb = argb,
                                        selected = state.tool == PaintTool.PEN && state.colorArgb == argb,
                                        onClick = {
                                            viewModel.selectColor(argb)
                                            if (state.tool != PaintTool.PEN) viewModel.selectTool(PaintTool.PEN)
                                        },
                                    )
                                }
                            }
                            RevealOnEnter(index = ColorPalette.presets.size) {
                                CustomColorButton(
                                    selected = state.colorArgb !in ColorPalette.presets,
                                    onClick = { showColorPicker = true },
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
                                onValueChange = { viewModel.selectBrushWidth(BrushSizes.fromFraction(it)) },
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
            onConfirm = { argb ->
                showColorPicker = false
                viewModel.selectColor(argb)
                if (state.tool != PaintTool.PEN) viewModel.selectTool(PaintTool.PEN)
            },
            onDismiss = { showColorPicker = false },
        )
    }

    if (showThemeDialog) {
        ThemeDialog(
            currentMode = themeMode,
            currentPaperStyle = paperStyle,
            onSelect = { mode ->
                showThemeDialog = false
                viewModel.setThemeMode(mode)
            },
            onSelectPaper = { style ->
                showThemeDialog = false
                viewModel.setPaperStyle(style)
            },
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
            initialOptions = ExportOptions(),
            paperStyle = paperStyle,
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
        enter = fadeIn(tween(PaintMotion.Medium, easing = PaintMotion.EnterEasing)) +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(PaintMotion.Slow, easing = PaintMotion.EnterEasing),
            ),
        exit = fadeOut(tween(PaintMotion.Fast, easing = PaintMotion.ExitEasing)),
    ) {
        PaintEmptyState(paperStyle = paperStyle)
    }
}
