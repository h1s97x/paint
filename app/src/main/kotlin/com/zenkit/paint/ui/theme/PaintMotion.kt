package com.zenkit.paint.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

/** 统一动效令牌：时长、缓动与弹簧，避免各控件各写一套参数。 */
object PaintMotion {
    /** 按下回弹、色环收放等即时反馈，单位毫秒。 */
    const val Fast = 140

    /** 工具切换、提示显隐、遮罩淡入淡出，单位毫秒。 */
    const val Medium = 240

    /** 强调出场（如提示文字淡入上浮），单位毫秒。 */
    const val Slow = 360

    /** 标准缓动：起步快、收尾柔。 */
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 按压回弹：松手后轻微过冲再收回。 */
    val PressSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    /** 选中标记弹出：更轻快的过冲。 */
    val PopSpring = spring<Float>(
        dampingRatio = 0.55f,
        stiffness = Spring.StiffnessMediumLow,
    )
}
