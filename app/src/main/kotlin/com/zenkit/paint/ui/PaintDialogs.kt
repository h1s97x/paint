package com.zenkit.paint.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.paint.domain.CanvasRatio
import com.zenkit.paint.domain.ColorMath
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.ExportFormat
import com.zenkit.paint.domain.ExportOptions
import com.zenkit.paint.domain.HsvColor
import com.zenkit.paint.domain.JpegQuality
import com.zenkit.paint.domain.PaintA11y
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.domain.ThemeMode
import com.zenkit.paint.ui.components.ColorSwatch
import com.zenkit.paint.ui.components.PaintDialogAction
import com.zenkit.paint.ui.components.PaintDialogActionStyle
import com.zenkit.paint.ui.components.PaintHaptic
import com.zenkit.paint.ui.components.PaintIcons
import com.zenkit.paint.ui.components.pressable
import com.zenkit.paint.ui.theme.LocalPaintPalette
import com.zenkit.paint.ui.theme.PaintMotion
import com.zenkit.paint.ui.theme.PaintShapes
import kotlin.math.roundToInt

/** 弹窗标题图标徽章：浅色圆底 + 同色系图标。 */
@Composable
private fun DialogIconBadge(
    icon: ImageVector,
    tint: Color,
    background: Color,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 自定义颜色：HSV 三通道滑杆 + 实时色块与十六进制值，支持保存 / 删除自定义颜色。 */
@Composable
fun ColorPickerDialog(
    initialArgb: Int,
    savedColors: List<Int> = emptyList(),
    onSaveColor: (Int) -> Unit = {},
    onDeleteColor: (Int) -> Unit = {},
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    var hsv by rememberSaveable(
        stateSaver = listSaver(
            save = { listOf(it.hue, it.saturation, it.value) },
            restore = { HsvColor(it[0], it[1], it[2]) },
        ),
    ) { mutableStateOf(ColorMath.argbToHsv(ColorPalette.opaque(initialArgb))) }
    val currentArgb = ColorMath.hsvToArgb(hsv.hue, hsv.saturation, hsv.value)
    // 拖动色相 / 饱和度 / 明度时，预览色块用短缓动跟随，避免生硬跳变
    val previewColor by animateColorAsState(
        targetValue = Color(currentArgb),
        animationSpec = tween(PaintMotion.FAST, easing = PaintMotion.Standard),
        label = "colorPickerPreview",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = PaintShapes.Panel,
        icon = {
            DialogIconBadge(
                icon = PaintIcons.Brush,
                tint = palette.onAccentSoft,
                background = palette.accentSoft,
            )
        },
        title = {
            Text(text = "自定义颜色", style = MaterialTheme.typography.titleMedium, color = palette.text)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PaintShapes.Control)
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, palette.hairline, CircleShape),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(text = "当前颜色", style = MaterialTheme.typography.labelMedium, color = palette.muted)
                        Text(
                            text = ColorPalette.hex(currentArgb),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                ChannelSlider(
                    label = "色相",
                    value = hsv.hue,
                    range = 0f..360f,
                    valueLabel = "${hsv.hue.roundToInt()}°",
                    onChange = { hsv = hsv.copy(hue = it) },
                )
                ChannelSlider(
                    label = "饱和度",
                    value = hsv.saturation,
                    range = 0f..1f,
                    valueLabel = "${(hsv.saturation * 100f).roundToInt()}%",
                    onChange = { hsv = hsv.copy(saturation = it) },
                )
                ChannelSlider(
                    label = "明度",
                    value = hsv.value,
                    range = 0f..1f,
                    valueLabel = "${(hsv.value * 100f).roundToInt()}%",
                    onChange = { hsv = hsv.copy(value = it) },
                )
                Spacer(Modifier.height(6.dp))
                val alreadySaved = currentArgb in savedColors
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(
                            scaleDown = 0.97f,
                            haptic = PaintHaptic.TICK,
                            role = Role.Button,
                            shape = PaintShapes.Control,
                            onClick = { if (!alreadySaved) onSaveColor(currentArgb) },
                        )
                        .background(if (alreadySaved) palette.surfaceAlt else palette.accentSoft)
                        .border(1.dp, palette.hairline, PaintShapes.Control)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (alreadySaved) PaintIcons.Check else PaintIcons.Add,
                        contentDescription = null,
                        tint = if (alreadySaved) palette.muted else palette.onAccentSoft,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (alreadySaved) "已保存到自定义调色板" else "保存当前颜色到自定义调色板",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (alreadySaved) palette.muted else palette.onAccentSoft,
                    )
                }
                if (savedColors.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "已保存颜色（点色块载入，点垃圾桶删除）",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        savedColors.forEach { argb ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ColorSwatch(
                                    argb = argb,
                                    selected = argb == currentArgb,
                                    onClick = { hsv = ColorMath.argbToHsv(argb) },
                                    description = "已保存颜色 ${PaintA11y.colorName(argb)}",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .semantics {
                                            contentDescription = "删除已保存颜色 ${PaintA11y.colorName(argb)}"
                                        }
                                        .pressable(
                                            scaleDown = 0.86f,
                                            haptic = PaintHaptic.TICK,
                                            role = Role.Button,
                                            shape = CircleShape,
                                            onClick = { onDeleteColor(argb) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = PaintIcons.Trash,
                                        contentDescription = null,
                                        tint = palette.danger,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            PaintDialogAction(
                text = "确定",
                onClick = { onConfirm(currentArgb) },
                style = PaintDialogActionStyle.Primary,
            )
        },
        dismissButton = {
            PaintDialogAction(
                text = "取消",
                onClick = onDismiss,
                style = PaintDialogActionStyle.Secondary,
            )
        },
    )
}

@Composable
private fun ChannelSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    val palette = LocalPaintPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted,
            modifier = Modifier.width(44.dp),
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = label
                    stateDescription = valueLabel
                },
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.muted.copy(alpha = 0.24f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = palette.text,
            textAlign = TextAlign.End,
            modifier = Modifier.width(42.dp),
        )
    }
}

/** 清空前确认：说明清空内容，并提示可撤销。 */
@Composable
fun ClearConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = PaintShapes.Panel,
        icon = {
            DialogIconBadge(
                icon = PaintIcons.Trash,
                tint = palette.danger,
                background = palette.dangerSoft,
            )
        },
        title = {
            Text(text = "清空画布？", style = MaterialTheme.typography.titleMedium, color = palette.text)
        },
        text = {
            Text(
                text = "将清除画布上的所有笔画和底图。清空后可以通过「撤销」恢复。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        },
        confirmButton = {
            PaintDialogAction(
                text = "清空",
                onClick = onConfirm,
                style = PaintDialogActionStyle.Danger,
            )
        },
        dismissButton = {
            PaintDialogAction(
                text = "取消",
                onClick = onDismiss,
                style = PaintDialogActionStyle.Secondary,
            )
        },
    )
}

/** 底图已在画布上时，点顶栏底图按钮弹出：更换 / 移除 / 取消。 */
@Composable
fun BackgroundDialog(
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = PaintShapes.Panel,
        icon = {
            DialogIconBadge(
                icon = PaintIcons.Image,
                tint = palette.onAccentSoft,
                background = palette.accentSoft,
            )
        },
        title = {
            Text(text = "底图", style = MaterialTheme.typography.titleMedium, color = palette.text)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "当前画布已设置底图。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(14.dp))
                PaintDialogAction(
                    text = "更换底图",
                    onClick = onReplace,
                    style = PaintDialogActionStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                PaintDialogAction(
                    text = "移除底图",
                    onClick = onRemove,
                    style = PaintDialogActionStyle.Danger,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            PaintDialogAction(
                text = "取消",
                onClick = onDismiss,
                style = PaintDialogActionStyle.Secondary,
            )
        },
    )
}

/** 外观、纸面与画布比例：主题 / 纸面选中后关闭弹窗；比例支持预设与自定义，调整后保持弹窗便于连续修改。 */
@Composable
fun ThemeDialog(
    currentMode: ThemeMode,
    currentPaperStyle: PaperStyle,
    currentRatio: CanvasRatio,
    onSelect: (ThemeMode) -> Unit,
    onSelectPaper: (PaperStyle) -> Unit,
    onSelectRatio: (CanvasRatio) -> Unit,
    onRotateCanvas: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    var customRatioWidth by rememberSaveable { mutableStateOf(currentRatio.width.toString()) }
    var customRatioHeight by rememberSaveable { mutableStateOf(currentRatio.height.toString()) }
    var ratioError by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = PaintShapes.Panel,
        icon = {
            DialogIconBadge(
                icon = PaintIcons.Theme,
                tint = palette.onAccentSoft,
                background = palette.accentSoft,
            )
        },
        title = {
            Text(text = "外观", style = MaterialTheme.typography.titleMedium, color = palette.text)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                ThemeMode.entries.forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.SYSTEM -> "跟随系统"
                        ThemeMode.LIGHT -> "浅色"
                        ThemeMode.DARK -> "深色"
                    }
                    val selected = mode == currentMode
                    val rowBackground by animateColorAsState(
                        targetValue = if (selected) palette.accentSoft else palette.surfaceAlt,
                        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                        label = "themeRowBackground",
                    )
                    val rowBorder by animateColorAsState(
                        targetValue = if (selected) palette.accent.copy(alpha = 0.65f) else Color.Transparent,
                        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                        label = "themeRowBorder",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .pressable(
                                scaleDown = 0.97f,
                                haptic = PaintHaptic.TICK,
                                role = Role.RadioButton,
                                shape = PaintShapes.Control,
                                onClick = { onSelect(mode) },
                            )
                            .semantics { this.selected = selected }
                            .background(rowBackground)
                            .border(1.5.dp, rowBorder, PaintShapes.Control)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = palette.accent,
                                unselectedColor = palette.muted,
                            ),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = palette.text)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "纸面",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(4.dp))
                PaperStyle.entries.forEach { style ->
                    val label = when (style) {
                        PaperStyle.WHITE -> "白纸"
                        PaperStyle.CREAM -> "米黄纸"
                        PaperStyle.DARK -> "深色纸"
                    }
                    val selected = style == currentPaperStyle
                    val rowBackground by animateColorAsState(
                        targetValue = if (selected) palette.accentSoft else palette.surfaceAlt,
                        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                        label = "paperRowBackground",
                    )
                    val rowBorder by animateColorAsState(
                        targetValue = if (selected) palette.accent.copy(alpha = 0.65f) else Color.Transparent,
                        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                        label = "paperRowBorder",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .pressable(
                                scaleDown = 0.97f,
                                haptic = PaintHaptic.TICK,
                                role = Role.RadioButton,
                                shape = PaintShapes.Control,
                                onClick = { onSelectPaper(style) },
                            )
                            .semantics { this.selected = selected }
                            .background(rowBackground)
                            .border(1.5.dp, rowBorder, PaintShapes.Control)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(style.argb))
                                .border(1.dp, palette.hairline, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = palette.text)
                        Spacer(Modifier.weight(1f))
                        if (selected) {
                            Icon(
                                imageVector = PaintIcons.Check,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "纸面颜色会随作品一起预览与导出",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "画布比例（当前 ${currentRatio.label}）",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CanvasRatio.PRESETS.forEach { ratio ->
                        val selected = ratio == currentRatio
                        val chipBackground by animateColorAsState(
                            targetValue = if (selected) palette.accentSoft else palette.surfaceAlt,
                            animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                            label = "ratioChipBackground",
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (selected) palette.accent.copy(alpha = 0.65f) else Color.Transparent,
                            animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                            label = "ratioChipBorder",
                        )
                        Box(
                            modifier = Modifier
                                .pressable(
                                    scaleDown = 0.95f,
                                    haptic = PaintHaptic.TICK,
                                    role = Role.RadioButton,
                                    shape = PaintShapes.Control,
                                    onClick = {
                                        ratioError = ""
                                        customRatioWidth = ratio.width.toString()
                                        customRatioHeight = ratio.height.toString()
                                        onSelectRatio(ratio)
                                    },
                                )
                                .semantics { this.selected = selected }
                                .background(chipBackground)
                                .border(1.5.dp, chipBorder, PaintShapes.Control)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = ratio.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                                color = if (selected) palette.onAccentSoft else palette.text,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "自定义宽高比（1:2 至 2:1，边长 1–99）",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RatioInputField(
                        value = customRatioWidth,
                        label = "画布比例宽",
                        onValueChange = { value ->
                            customRatioWidth = value.filter(Char::isDigit).take(2)
                            ratioError = ""
                        },
                    )
                    Text(text = ":", style = MaterialTheme.typography.titleMedium, color = palette.muted)
                    RatioInputField(
                        value = customRatioHeight,
                        label = "画布比例高",
                        onValueChange = { value ->
                            customRatioHeight = value.filter(Char::isDigit).take(2)
                            ratioError = ""
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    PaintDialogAction(
                        text = "应用",
                        style = PaintDialogActionStyle.AccentSoft,
                        onClick = {
                            val parsed = CanvasRatio.parseCustom(customRatioWidth, customRatioHeight)
                            if (parsed == null) {
                                ratioError = "请输入 1–99 的整数，宽高比需在 1:2 到 2:1 之间"
                            } else {
                                ratioError = ""
                                customRatioWidth = parsed.width.toString()
                                customRatioHeight = parsed.height.toString()
                                onSelectRatio(parsed)
                            }
                        },
                    )
                }
                if (ratioError.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ratioError,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                    )
                } else {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "已有画作会等比居中适配，切换比例可撤销",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "画布旋转",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
                PaintDialogAction(
                    text = "顺时针旋转 90°",
                    style = PaintDialogActionStyle.AccentSoft,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        ratioError = ""
                        customRatioWidth = currentRatio.height.toString()
                        customRatioHeight = currentRatio.width.toString()
                        onRotateCanvas()
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "已有画作与底图会整体顺时针旋转 90°，旋转可撤销",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        },
        confirmButton = {
            PaintDialogAction(
                text = "关闭",
                onClick = onDismiss,
                style = PaintDialogActionStyle.Primary,
            )
        },
    )
}

/** 画布比例自定义输入框：紧凑数字输入，带无障碍说明。 */
@Composable
private fun RatioInputField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
) {
    val palette = LocalPaintPalette.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .width(64.dp)
            .semantics { contentDescription = label },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
        cursorBrush = SolidColor(palette.accent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .clip(PaintShapes.Control)
                    .background(palette.surfaceAlt)
                    .border(1.dp, palette.hairline, PaintShapes.Control)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                innerTextField()
            }
        },
    )
}

/** 导出设置：选择格式（PNG / 透明 PNG / JPEG / WebP）、压缩质量档位与当前画布比例对应的输出尺寸，并说明纸面合成规则。 */
@Composable
fun ExportDialog(
    initialOptions: ExportOptions,
    paperStyle: PaperStyle,
    canvasRatio: CanvasRatio,
    onConfirm: (ExportOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    var formatName by rememberSaveable { mutableStateOf(initialOptions.format.name) }
    val format = ExportFormat.fromName(formatName)
    var width by rememberSaveable { mutableStateOf(initialOptions.clampedWidth) }
    var qualityName by rememberSaveable { mutableStateOf(initialOptions.jpegQuality.name) }
    val jpegQuality = JpegQuality.fromName(qualityName)
    val paperLabel = when (paperStyle) {
        PaperStyle.WHITE -> "白纸"
        PaperStyle.CREAM -> "米黄纸"
        PaperStyle.DARK -> "深色纸"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = PaintShapes.Panel,
        icon = {
            DialogIconBadge(
                icon = PaintIcons.Save,
                tint = palette.onAccentSoft,
                background = palette.accentSoft,
            )
        },
        title = {
            Text(text = "导出画作", style = MaterialTheme.typography.titleMedium, color = palette.text)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "格式",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(4.dp))
                ExportFormat.entries.forEach { option ->
                    val title = when (option) {
                        ExportFormat.PNG -> "PNG · 纸面底色"
                        ExportFormat.PNG_TRANSPARENT -> "PNG · 透明底"
                        ExportFormat.JPG -> "JPEG · 纸面底色"
                        ExportFormat.WEBP -> "WebP · 纸面底色"
                    }
                    val subtitle = when (option) {
                        ExportFormat.PNG -> "无损格式，保留当前纸面颜色"
                        ExportFormat.PNG_TRANSPARENT -> "不绘制纸面，适合叠加到其他背景"
                        ExportFormat.JPG -> "体积更小，适合照片类作品"
                        ExportFormat.WEBP -> "体积更小，画质接近 JPEG"
                    }
                    val selected = option == format
                    val rowBackground by animateColorAsState(
                        targetValue = if (selected) palette.accentSoft else palette.surfaceAlt,
                        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                        label = "exportFormatRowBackground",
                    )
                    val rowBorder by animateColorAsState(
                        targetValue = if (selected) palette.accent.copy(alpha = 0.65f) else Color.Transparent,
                        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                        label = "exportFormatRowBorder",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .pressable(
                                scaleDown = 0.97f,
                                haptic = PaintHaptic.TICK,
                                role = Role.RadioButton,
                                shape = PaintShapes.Control,
                                onClick = { formatName = option.name },
                            )
                            .semantics { this.selected = selected }
                            .background(rowBackground)
                            .border(1.5.dp, rowBorder, PaintShapes.Control)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = palette.accent,
                                unselectedColor = palette.muted,
                            ),
                        )
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = palette.text,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "尺寸（比例 ${canvasRatio.label}）",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExportOptions.PRESET_WIDTHS.forEach { preset ->
                        val selected = preset == width
                        val chipBackground by animateColorAsState(
                            targetValue = if (selected) palette.accentSoft else palette.surfaceAlt,
                            animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                            label = "exportSizeChipBackground",
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (selected) palette.accent.copy(alpha = 0.65f) else Color.Transparent,
                            animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                            label = "exportSizeChipBorder",
                        )
                        Column(
                            modifier = Modifier
                                .pressable(
                                    scaleDown = 0.95f,
                                    haptic = PaintHaptic.TICK,
                                    role = Role.RadioButton,
                                    shape = PaintShapes.Control,
                                    onClick = { width = preset },
                                )
                                .semantics { this.selected = selected }
                                .background(chipBackground)
                                .border(1.5.dp, chipBorder, PaintShapes.Control)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "$preset × ${ExportOptions(width = preset, canvasRatio = canvasRatio).height}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                                color = if (selected) palette.onAccentSoft else palette.text,
                            )
                            if (preset == ExportOptions.DEFAULT_WIDTH) {
                                Text(
                                    text = "默认",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                )
                            }
                        }
                    }
                }
                if (format.usesQuality) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (format == ExportFormat.WEBP) "WebP 质量" else "JPEG 质量",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        JpegQuality.entries.forEach { option ->
                            val selected = option == jpegQuality
                            val chipBackground by animateColorAsState(
                                targetValue = if (selected) palette.accentSoft else palette.surfaceAlt,
                                animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                                label = "exportQualityChipBackground",
                            )
                            val chipBorder by animateColorAsState(
                                targetValue = if (selected) palette.accent.copy(alpha = 0.65f) else Color.Transparent,
                                animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
                                label = "exportQualityChipBorder",
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .pressable(
                                        scaleDown = 0.95f,
                                        haptic = PaintHaptic.TICK,
                                        role = Role.RadioButton,
                                        shape = PaintShapes.Control,
                                        onClick = { qualityName = option.name },
                                    )
                                    .semantics { this.selected = selected }
                                    .background(chipBackground)
                                    .border(1.5.dp, chipBorder, PaintShapes.Control)
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                                    color = if (selected) palette.onAccentSoft else palette.text,
                                )
                                Text(
                                    text = "${option.percent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${jpegQuality.label}：${jpegQuality.hint}。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Spacer(Modifier.height(10.dp))
                val note = when (format) {
                    ExportFormat.PNG_TRANSPARENT -> "透明底不绘制纸面与自定义纸色，导出 PNG 体积可能较大。"
                    ExportFormat.JPG -> "JPEG 不支持透明，将按当前${paperLabel}纸面合成不透明图片，并按所选质量档位压缩。"
                    ExportFormat.WEBP -> "WebP 不支持透明，将按当前${paperLabel}纸面合成不透明图片，并按所选质量档位有损压缩。"
                    ExportFormat.PNG -> "PNG 无损导出，将按当前${paperLabel}纸面合成。"
                }
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        },
        confirmButton = {
            PaintDialogAction(
                text = "导出",
                onClick = {
                    onConfirm(
                        ExportOptions(
                            format = format,
                            width = width,
                            canvasRatio = canvasRatio,
                            jpegQuality = jpegQuality,
                        ),
                    )
                },
                style = PaintDialogActionStyle.Primary,
            )
        },
        dismissButton = {
            PaintDialogAction(
                text = "取消",
                onClick = onDismiss,
                style = PaintDialogActionStyle.Secondary,
            )
        },
    )
}

/** 帮助弹窗内的手势演示：循环播放一笔 S 形曲线，指尖跟随笔迹前进。 */
@Composable
private fun HelpGestureDemo() {
    val palette = LocalPaintPalette.current
    val progress by rememberInfiniteTransition(label = "helpGestureDemo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, delayMillis = 260, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "helpGestureProgress",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(PaintShapes.Control)
            .background(palette.surfaceAlt)
            .border(1.dp, palette.hairline, PaintShapes.Control)
            .semantics { contentDescription = "手势演示：按住画布拖动即可落笔" },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val guide = Path().apply {
                moveTo(size.width * 0.12f, size.height * 0.64f)
                cubicTo(
                    size.width * 0.34f,
                    size.height * 0.14f,
                    size.width * 0.60f,
                    size.height * 0.88f,
                    size.width * 0.88f,
                    size.height * 0.34f,
                )
            }
            drawPath(
                path = guide,
                color = palette.hairline,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
            val measure = PathMeasure()
            measure.setPath(guide, false)
            val length = measure.length
            if (length > 0f && progress > 0f) {
                val drawn = Path()
                measure.getSegment(0f, length * progress.coerceIn(0f, 1f), drawn, true)
                drawPath(
                    path = drawn,
                    color = Color(ColorPalette.DEFAULT),
                    style = Stroke(
                        width = 9.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
            val tip = Offset(
                x = size.width * 0.12f,
                y = size.height * 0.64f,
            )
            if (length > 0f && progress > 0f) {
                val position = measure.getPosition(length * progress.coerceIn(0f, 1f))
                drawCircle(color = palette.accent.copy(alpha = 0.22f), radius = 11.dp.toPx(), center = position)
                drawCircle(color = palette.accent, radius = 5.dp.toPx(), center = position)
            } else {
                drawCircle(color = palette.accent, radius = 5.dp.toPx(), center = tip)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(
        text = "手势演示：按住画布拖动落笔，松手即完成一笔。",
        style = MaterialTheme.typography.bodySmall,
        color = palette.muted,
    )
}

/** 应用内帮助与手势引导：首次打开自动展示一次，之后可从顶栏问号按钮再次查看。 */
@Composable
fun HelpDialog(
    onDismiss: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    val sections = listOf(
        "开始画图" to "在画布上按住拖动即可落笔，单点点击会留下圆点。",
        "工具与颜色" to "底部面板切换画笔 / 橡皮，点色块或「自定义」取色，「粗细」滑杆调节笔宽；最近使用的颜色会自动排在色板最前，取色弹窗可把当前颜色保存到自定义调色板；删除已保存颜色可长按底部托盘中的色块，也可在取色弹窗里点垃圾桶。工具条右侧「形状」菜单可选直线、矩形或椭圆：拖动起止点定义图形，整笔等宽描边、只画轮廓不填充，单点落笔留下圆点。",
        "底图与草稿" to "顶栏相册按钮可选取、更换或移除底图；笔画与底图会自动保存为草稿，下次打开自动恢复，清空画布会一并清除草稿。",
        "画布比例" to "顶栏外观与画布设置中可选 3:4 等预设或自定义宽高比（1:2 到 2:1）；已有画作会等比居中适配并保留缩放后的内容，切换比例可撤销。同一设置中可把画布与底图整体顺时针旋转 90°，比例自动宽高互换，旋转同样可撤销。",
        "撤销与保存" to "撤销 / 重做最多保留 200 步；保存时可选择 PNG 纸面底色、透明 PNG、JPEG 或 WebP（低 / 标准 / 高三档质量）以及输出尺寸，尺寸会跟随当前画布比例，并记住上次的格式、尺寸与质量；分享以 PNG 发送当前画作。",
        "外观与纸面" to "顶栏外观与画布设置可切换跟随系统 / 浅色 / 深色，并选择白纸、米黄纸或深色纸；纸面颜色会随作品预览与导出。",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = PaintShapes.Panel,
        icon = {
            DialogIconBadge(
                icon = PaintIcons.Help,
                tint = palette.onAccentSoft,
                background = palette.accentSoft,
            )
        },
        title = {
            Text(text = "画图帮助", style = MaterialTheme.typography.titleMedium, color = palette.text)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                HelpGestureDemo()
                Spacer(Modifier.height(12.dp))
                sections.forEachIndexed { index, (title, body) ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onAccentSoft,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
        },
        confirmButton = {
            PaintDialogAction(
                text = "知道了",
                onClick = onDismiss,
                style = PaintDialogActionStyle.Primary,
            )
        },
    )
}
