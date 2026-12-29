package com.zenkit.paint.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitColors
import com.zenkit.common.designsystem.ZenKitTheme

/**
 * 画图调色板：在 ZenKit 共享明暗配色上补齐画布应用需要的表面层次、描边、危险色与提示条槽位。
 * 背景用上下轻微渐变的 [backgroundTop] / [backgroundBottom]，面板与托盘用 [surface] / [surfaceAlt] 分层。
 */
data class PaintPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val hairline: Color,
    val scrim: Color,
    val snackbar: Color,
    val onSnackbar: Color,
)

fun lightPaintPalette(): PaintPalette = PaintPalette(
    isDark = false,
    background = Color(0xFFF2F3F6),
    backgroundTop = Color(0xFFF7F8FA),
    backgroundBottom = Color(0xFFEDEFF3),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF1F2F5),
    text = Color(0xFF1A1B1E),
    muted = Color(0xFF6E727A),
    accent = ZenKitColors.Accent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFFFFF0E1),
    onAccentSoft = Color(0xFFB45200),
    danger = Color(0xFFE0453C),
    dangerSoft = Color(0xFFFDECEA),
    hairline = Color(0x14000000),
    scrim = Color(0x66000000),
    snackbar = Color(0xFF2C2C30),
    onSnackbar = Color(0xFFFFFFFF),
)

fun darkPaintPalette(): PaintPalette = PaintPalette(
    isDark = true,
    background = Color(0xFF0F1014),
    backgroundTop = Color(0xFF12141A),
    backgroundBottom = Color(0xFF090A0D),
    surface = Color(0xFF1A1C22),
    surfaceAlt = Color(0xFF24272F),
    text = Color(0xFFF2F3F5),
    muted = Color(0xFF9AA0AC),
    accent = ZenKitColors.DarkAccent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFF3D2A1B),
    onAccentSoft = Color(0xFFFFB877),
    danger = Color(0xFFFF6B61),
    dangerSoft = Color(0xFF3F1E1B),
    hairline = Color(0x1FFFFFFF),
    scrim = Color(0x99000000),
    snackbar = Color(0xFFEDEDF0),
    onSnackbar = Color(0xFF1A1C20),
)

val LocalPaintPalette = staticCompositionLocalOf { lightPaintPalette() }

/** 圆角梯度：提示片全圆、面板 26、卡片 24、托盘 22、控件 16、画布 20、底部抽屉上沿 28。 */
object PaintShapes {
    val Pill = RoundedCornerShape(50)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Panel = RoundedCornerShape(26.dp)
    val Card = RoundedCornerShape(24.dp)
    val Tray = RoundedCornerShape(22.dp)
    val Menu = RoundedCornerShape(18.dp)
    val Control = RoundedCornerShape(16.dp)
    val Canvas = RoundedCornerShape(20.dp)
    val Circle = CircleShape

    val MaterialShapes = Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(18.dp),
        large = Card,
        extraLarge = Panel,
    )
}

private val PaintTypography = Typography(
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

/** 把画图调色板映射到完整的 Material3 配色，让 Slider、RadioButton、AlertDialog 等组件跟随同一套层次。 */
private fun paintColorScheme(palette: PaintPalette): ColorScheme {
    val base = if (palette.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.onAccentSoft,
        secondary = palette.accent,
        onSecondary = palette.onAccent,
        secondaryContainer = palette.accentSoft,
        onSecondaryContainer = palette.onAccentSoft,
        tertiary = palette.accent,
        onTertiary = palette.onAccent,
        background = palette.background,
        onBackground = palette.text,
        surface = palette.surface,
        onSurface = palette.text,
        surfaceVariant = palette.surfaceAlt,
        onSurfaceVariant = palette.muted,
        surfaceTint = Color.Transparent,
        outline = palette.muted.copy(alpha = 0.55f),
        outlineVariant = palette.hairline,
        error = palette.danger,
        onError = Color.White,
        errorContainer = palette.dangerSoft,
        onErrorContainer = palette.danger,
        scrim = palette.scrim,
        inverseSurface = palette.snackbar,
        inverseOnSurface = palette.onSnackbar,
        surfaceBright = palette.surface,
        surfaceDim = palette.background,
        surfaceContainerLowest = palette.surface,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surfaceAlt,
        surfaceContainerHighest = palette.surfaceAlt,
    )
}

@Composable
fun PaintTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    ZenKitTheme(darkTheme = darkTheme) {
        val palette = if (darkTheme) darkPaintPalette() else lightPaintPalette()
        MaterialTheme(
            colorScheme = paintColorScheme(palette),
            typography = PaintTypography,
            shapes = PaintShapes.MaterialShapes,
        ) {
            CompositionLocalProvider(
                LocalPaintPalette provides palette,
                content = content,
            )
        }
    }
}
