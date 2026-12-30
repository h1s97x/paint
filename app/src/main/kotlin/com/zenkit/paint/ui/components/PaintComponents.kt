package com.zenkit.paint.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.PaintA11y
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.domain.PaperStyle
import com.zenkit.paint.ui.theme.LocalPaintPalette
import com.zenkit.paint.ui.theme.PaintMotion
import com.zenkit.paint.ui.theme.PaintShapes
import kotlinx.coroutines.delay

/** 触感反馈档位：轻点切换、常规点击、确认类操作。 */
enum class PaintHaptic { TICK, CLICK, CONFIRM }

/** 对 View.performHapticFeedback 的轻封装；个别设备不支持某个常量时静默降级，不打断点击。 */
class PaintHapticFeedback internal constructor(private val view: View) {
    fun perform(haptic: PaintHaptic) {
        val constant = when (haptic) {
            PaintHaptic.TICK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CLOCK_TICK
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
            PaintHaptic.CLICK -> HapticFeedbackConstants.CONTEXT_CLICK
            PaintHaptic.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
        }
        runCatching { view.performHapticFeedback(constant) }
    }
}

@Composable
fun rememberPaintHaptics(): PaintHapticFeedback {
    val view = LocalView.current
    return remember(view) { PaintHapticFeedback(view) }
}

/**
 * 通用按压交互：按下按 [scaleDown] 收紧、松手弹簧回弹，同时播放涟漪与触感。
 * 传入 [shape] 时内部先裁切再挂点击，保证涟漪被圆角裁切；缩放作用于整个节点（含底色）。
 * 传入 [onLongClick] 时改用 combinedClickable 同时支持长按（长按触发确认档触感，可选读屏提示 [longClickLabel]）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    haptic: PaintHaptic? = PaintHaptic.CLICK,
    role: Role? = Role.Button,
    shape: Shape? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = PaintMotion.PressSpring,
        label = "pressScale",
    )
    val haptics = rememberPaintHaptics()
    var modifier = this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (shape != null) modifier = modifier.clip(shape)
    if (onLongClick != null) {
        return modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = role,
            onLongClickLabel = longClickLabel,
            onLongClick = {
                haptics.perform(PaintHaptic.CONFIRM)
                onLongClick()
            },
            onClick = {
                if (haptic != null) haptics.perform(haptic)
                onClick()
            },
        )
    }
    return modifier.clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        enabled = enabled,
        role = role,
        onClick = {
            if (haptic != null) haptics.perform(haptic)
            onClick()
        },
    )
}

/**
 * 错峰入场容器：首次进入（或 [key] 变化）时从透明 + 下移 [offsetY] 淡入上浮，
 * 延迟按 [index] 递增 [PaintMotion.STAGGER_STEP]，最多累计到 [PaintMotion.STAGGER_MAX_INDEX]。
 */
@Composable
fun RevealOnEnter(
    key: Any? = Unit,
    modifier: Modifier = Modifier,
    index: Int = 0,
    offsetY: Dp = 22.dp,
    content: @Composable () -> Unit,
) {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        delay(index.coerceIn(0, PaintMotion.STAGGER_MAX_INDEX) * PaintMotion.STAGGER_STEP)
        progress.animateTo(1f, tween(PaintMotion.SLOW, easing = PaintMotion.EnterEasing))
    }
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * offsetY.toPx()
        },
    ) {
        content()
    }
}

/** 顶栏 / 工具行用的圆形图标按钮：按下缩小回弹 + 触感，不可用时降透明度。 */
@Composable
fun PaintIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val palette = LocalPaintPalette.current
    Box(
        modifier = modifier
            .size(42.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .pressable(
                enabled = enabled,
                scaleDown = 0.86f,
                haptic = PaintHaptic.CLICK,
                role = Role.Button,
                shape = CircleShape,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: palette.text,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 画笔 / 橡皮分段按钮：选中底色、图标与文字颜色平滑过渡，按下回弹并带轻点触感。 */
@Composable
fun ToolSegmentButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    val background by animateColorAsState(
        targetValue = if (selected) palette.accent else Color.Transparent,
        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
        label = "segmentBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) palette.onAccent else palette.text,
        animationSpec = tween(PaintMotion.MEDIUM, easing = PaintMotion.Standard),
        label = "segmentContent",
    )
    Row(
        modifier = Modifier
            .pressable(
                scaleDown = 0.94f,
                haptic = PaintHaptic.TICK,
                role = Role.Tab,
                shape = PaintShapes.Pill,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .background(background)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
        )
    }
}

/** 预设色块：按下缩小回弹；选中时外圈强调色圆环弹出渐显，色块轻微放大并显示对勾。可选支持长按（如托盘内删除已保存颜色）。 */
@Composable
fun ColorSwatch(
    argb: Int,
    selected: Boolean,
    onClick: () -> Unit,
    description: String = "预设颜色 ${PaintA11y.colorName(argb)}",
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
) {
    val palette = LocalPaintPalette.current
    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = PaintMotion.PopSpring,
        label = "swatchSelection",
    )
    Box(
        modifier = Modifier
            .size(42.dp)
            .semantics {
                contentDescription = description
                this.selected = selected
            }
            .pressable(
                scaleDown = 0.86f,
                haptic = PaintHaptic.TICK,
                role = Role.Button,
                shape = CircleShape,
                onLongClick = onLongClick,
                longClickLabel = longClickLabel,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selection > 0.01f) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        scaleX = 0.7f + 0.3f * selection
                        scaleY = 0.7f + 0.3f * selection
                        alpha = selection
                    }
                    .border(2.dp, palette.accent, CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .graphicsLayer {
                    val scale = 1f + 0.08f * selection
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(Color(argb))
                .then(if (ColorPalette.isLight(argb)) Modifier.border(1.dp, palette.hairline, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = PaintIcons.Check,
                contentDescription = null,
                tint = if (ColorPalette.isLight(argb)) Color(0xFF1A1B1E) else Color.White,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { alpha = selection },
            )
        }
    }
}

/** 自定义颜色入口：彩虹环 + 加号；选中（当前颜色不在预设中）时外圈圆环弹出渐显。 */
@Composable
fun CustomColorButton(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = PaintMotion.PopSpring,
        label = "customColorSelection",
    )
    Box(
        modifier = Modifier
            .size(42.dp)
            .semantics {
                contentDescription = "自定义颜色"
                this.selected = selected
            }
            .pressable(
                scaleDown = 0.86f,
                haptic = PaintHaptic.TICK,
                role = Role.Button,
                shape = CircleShape,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selection > 0.01f) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        scaleX = 0.7f + 0.3f * selection
                        scaleY = 0.7f + 0.3f * selection
                        alpha = selection
                    }
                    .border(2.dp, palette.accent, CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFE53935),
                            Color(0xFFF6C31C),
                            Color(0xFF34B45A),
                            Color(0xFF12AD93),
                            Color(0xFF279CF0),
                            Color(0xFF9A4FE0),
                            Color(0xFFE53935),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(palette.surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PaintIcons.Add,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

/** 笔宽实时预览圆点：随滑杆放大，橡皮擦状态显示为空心圈；宽度变化用短缓动跟随。 */
@Composable
fun BrushPreview(
    tool: PaintTool,
    color: Color,
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPaintPalette.current
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(PaintMotion.FAST, easing = PaintMotion.Standard),
        label = "brushPreviewFraction",
    )
    val previewColor by animateColorAsState(
        targetValue = if (tool == PaintTool.ERASER) palette.surface else color,
        animationSpec = tween(PaintMotion.FAST, easing = PaintMotion.Standard),
        label = "brushPreviewColor",
    )
    Canvas(modifier = modifier.size(36.dp)) {
        val radius = (6f + animatedFraction * 22f).dp.toPx() / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        if (tool == PaintTool.ERASER) {
            drawCircle(color = previewColor, radius = radius, center = center)
            drawCircle(color = palette.muted, radius = radius, center = center, style = Stroke(width = 1.5.dp.toPx()))
        } else {
            drawCircle(color = previewColor, radius = radius, center = center)
            if (previewColor.luminance() > 0.82f) {
                drawCircle(color = palette.hairline, radius = radius, center = center, style = Stroke(width = 1.dp.toPx()))
            }
        }
    }
}

/** 提示条：深色 / 浅色反相圆角卡片，带阴影，最大宽度 420dp 避免平板拉太长。 */
@Composable
fun PaintSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPaintPalette.current
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Surface(
            shape = PaintShapes.Control,
            color = palette.snackbar,
            contentColor = palette.onSnackbar,
            shadowElevation = 8.dp,
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
            )
        }
    }
}

/**
 * 空画布提示：双层暖色圆环 + 画笔图标 + 标题与提示语。
 * 配色跟随当前纸面风格（白纸 / 米黄 / 深色），与画布纸面保持协调。
 */
@Composable
fun PaintEmptyState(
    paperStyle: PaperStyle = PaperStyle.WHITE,
    modifier: Modifier = Modifier,
) {
    val colors = when (paperStyle) {
        PaperStyle.WHITE -> EmptyStateColors(
            outer = Color(0xFFFFF1E3),
            middle = Color(0xFFFFDFC2),
            inner = Color(0xFFFFF8F1),
            icon = Color(0xFFB45200),
            title = Color(0xFF5F6268),
            subtitle = Color(0xFF8A8D94),
        )
        PaperStyle.CREAM -> EmptyStateColors(
            outer = Color(0xFFEDE0C8),
            middle = Color(0xFFE0CEAA),
            inner = Color(0xFFFBF6EA),
            icon = Color(0xFF8A5A1F),
            title = Color(0xFF5E5544),
            subtitle = Color(0xFF8B8069),
        )
        PaperStyle.DARK -> EmptyStateColors(
            outer = Color(0xFF2A2E38),
            middle = Color(0xFF363B48),
            inner = Color(0xFF23262F),
            icon = Color(0xFFF3B36B),
            title = Color(0xFFD9DDE6),
            subtitle = Color(0xFF989EAC),
        )
    }
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(colors.outer),
            )
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(colors.middle),
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.inner),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PaintIcons.Brush,
                    contentDescription = null,
                    tint = colors.icon,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "在画布上拖动即可开始画图",
            style = MaterialTheme.typography.titleSmall,
            color = colors.title,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "选个颜色，随手画点什么吧",
            style = MaterialTheme.typography.bodySmall,
            color = colors.subtitle,
        )
    }
}

private data class EmptyStateColors(
    val outer: Color,
    val middle: Color,
    val inner: Color,
    val icon: Color,
    val title: Color,
    val subtitle: Color,
)

/** 处理中遮罩：暗化背景 + 居中圆角卡片（转圈、主文案 [label]、副文案 [hint]），显示期间拦截触摸。 */
@Composable
fun PaintLoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    label: String = "处理中…",
    hint: String = "正在处理画作，请稍候",
) {
    val palette = LocalPaintPalette.current
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(PaintMotion.MEDIUM, easing = PaintMotion.EnterEasing)) +
                scaleIn(tween(PaintMotion.MEDIUM, easing = PaintMotion.EnterEasing), initialScale = 0.96f),
            exit = fadeOut(tween(PaintMotion.FAST, easing = PaintMotion.ExitEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrim)
                    .pointerInput(Unit) {},
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = palette.surface,
                    shape = PaintShapes.Card,
                    shadowElevation = 12.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 30.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                }
            }
        }
    }
}

/** 弹窗按钮配色档位。 */
enum class PaintDialogActionStyle { Primary, Secondary, Danger, AccentSoft }

/** 弹窗里的胶囊按钮：按压回弹 + 涟漪；主操作走强调色，危险操作走浅红底红字。 */
@Composable
fun PaintDialogAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PaintDialogActionStyle = PaintDialogActionStyle.Primary,
) {
    val palette = LocalPaintPalette.current
    val background = when (style) {
        PaintDialogActionStyle.Primary -> palette.accent
        PaintDialogActionStyle.Secondary -> palette.surfaceAlt
        PaintDialogActionStyle.Danger -> palette.dangerSoft
        PaintDialogActionStyle.AccentSoft -> palette.accentSoft
    }
    val contentColor = when (style) {
        PaintDialogActionStyle.Primary -> palette.onAccent
        PaintDialogActionStyle.Secondary -> palette.muted
        PaintDialogActionStyle.Danger -> palette.danger
        PaintDialogActionStyle.AccentSoft -> palette.onAccentSoft
    }
    Box(
        modifier = modifier
            .pressable(
                scaleDown = 0.95f,
                haptic = PaintHaptic.CLICK,
                role = Role.Button,
                shape = PaintShapes.Pill,
                onClick = onClick,
            )
            .background(background)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
        )
    }
}
