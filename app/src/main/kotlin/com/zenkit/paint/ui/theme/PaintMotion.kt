package com.zenkit.paint.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

/** 统一动效令牌：时长、缓动、弹簧与错峰步长，避免各控件各写一套参数。 */
object PaintMotion {
    /** 按下回弹、弹窗按压、内容淡出等即时反馈，单位毫秒。 */
    const val FAST = 150

    /** 工具切换、颜色过渡、遮罩淡入淡出，单位毫秒。 */
    const val MEDIUM = 260

    /** 错峰入场（淡入 + 上浮）、提示文字显隐，单位毫秒。 */
    const val SLOW = 420

    /** 强调出场（弹窗内容、空态图标缩放），单位毫秒。 */
    const val EMPHASIZED = 520

    /** 标准缓动：起步快、收尾柔。 */
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 入场缓动：减速收尾。 */
    val EnterEasing: Easing = FastOutSlowInEasing

    /** 退场缓动：加速离开。 */
    val ExitEasing: Easing = FastOutLinearInEasing

    /** 按压弹簧：按下迅速收紧、松手轻微过冲再收回。 */
    val PressSpring = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 900f,
    )

    /** 选中标记弹出：更轻快的过冲。 */
    val PopSpring = spring<Float>(
        dampingRatio = 0.55f,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** 错峰入场：每个条目相隔毫秒数。 */
    const val STAGGER_STEP = 36L

    /** 错峰入场：最多累计延迟的条目序号（之后的同时入场，避免长列表拖沓）。 */
    const val STAGGER_MAX_INDEX = 10
}
