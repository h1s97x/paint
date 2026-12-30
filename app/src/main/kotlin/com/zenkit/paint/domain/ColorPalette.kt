package com.zenkit.paint.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** HSV 颜色（色相 0..360，饱和度 / 明度 0..1），用于自定义取色器。 */
data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
)

/** 纯 Kotlin 颜色换算，供自定义取色器与单测使用（不依赖 android.graphics.Color）。 */
object ColorMath {

    fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((((if (hue.isNaN()) 0f else hue) % 360f) + 360f) % 360f) / 60f
        val s = if (saturation.isNaN()) 0f else saturation.coerceIn(0f, 1f)
        val v = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs(h % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when (h.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun channel(n: Float): Int = ((n + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r1) shl 16) or (channel(g1) shl 8) or channel(b1)
    }

    fun argbToHsv(argb: Int): HsvColor {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxValue = max(r, max(g, b))
        val minValue = min(r, min(g, b))
        val delta = maxValue - minValue
        val hue = when {
            delta == 0f -> 0f
            maxValue == r -> 60f * (((g - b) / delta) % 6f)
            maxValue == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }.let { if (it < 0f) it + 360f else it }
        val saturation = if (maxValue == 0f) 0f else delta / maxValue
        return HsvColor(hue = hue, saturation = saturation, value = maxValue)
    }

    /** 相对亮度（0..1），用于判断浅色是否需要在色块上加深色描边。 */
    fun luminance(argb: Int): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }
}

/** 预设调色板与颜色文本工具。所有颜色均为不透明 ARGB。 */
object ColorPalette {

    const val DEFAULT = 0xFF1D1D1D.toInt()

    /** 最近使用颜色最多记录数量。 */
    const val MAX_RECENT = 8

    /** 用户保存的自定义颜色最多保留数量。 */
    const val MAX_CUSTOM = 12

    val presets: List<Int> = listOf(
        0xFF1D1D1D.toInt(), // 墨黑
        0xFF6B6B70.toInt(), // 深灰
        0xFFFFFFFF.toInt(), // 纯白
        0xFFE53935.toInt(), // 朱红
        0xFFFF8A1E.toInt(), // 暖橙
        0xFFF6C31C.toInt(), // 明黄
        0xFF34B45A.toInt(), // 草绿
        0xFF12AD93.toInt(), // 青绿
        0xFF279CF0.toInt(), // 湖蓝
        0xFF5B5FE6.toInt(), // 靛蓝
        0xFF9A4FE0.toInt(), // 紫罗兰
        0xFFE85A9E.toInt(), // 桃粉
        0xFF8D5B3F.toInt(), // 棕褐
    )

    fun opaque(argb: Int): Int = argb or (0xFF shl 24)

    fun isLight(argb: Int): Boolean = ColorMath.luminance(argb) >= 0.72f

    fun hex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    /** 记录一次颜色使用：移到最前、去重、统一为不透明色并截断到上限。 */
    fun recordRecent(current: List<Int>, argb: Int, limit: Int = MAX_RECENT): List<Int> {
        val color = opaque(argb)
        val cap = limit.coerceAtLeast(1)
        return (listOf(color) + sanitizeColors(current, cap).filter { it != color }).take(cap)
    }

    /** 添加自定义保存颜色：已存在时不重复添加；超出上限丢弃最早保存的颜色。 */
    fun addCustom(current: List<Int>, argb: Int, limit: Int = MAX_CUSTOM): List<Int> {
        val color = opaque(argb)
        val sanitized = sanitizeColors(current, limit)
        if (color in sanitized) return sanitized
        return (listOf(color) + sanitized).take(limit.coerceAtLeast(1))
    }

    /** 删除自定义保存颜色。 */
    fun removeCustom(current: List<Int>, argb: Int, limit: Int = MAX_CUSTOM): List<Int> {
        val color = opaque(argb)
        return sanitizeColors(current, limit).filter { it != color }
    }

    fun sanitizeRecent(colors: List<Int>): List<Int> = sanitizeColors(colors, MAX_RECENT)

    fun sanitizeCustom(colors: List<Int>): List<Int> = sanitizeColors(colors, MAX_CUSTOM)

    private fun sanitizeColors(colors: List<Int>, limit: Int): List<Int> =
        colors.map(::opaque).distinct().take(limit.coerceAtLeast(0))

    /** 解析 #RGB / #RRGGBB / RRGGBB 形式的十六进制颜色，非法输入返回 null。 */
    fun parseHex(input: String): Int? {
        val raw = input.trim().removePrefix("#")
        val expanded = when (raw.length) {
            3 -> raw.map { "$it$it" }.joinToString("")
            6 -> raw
            else -> return null
        }
        if (!expanded.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val rgb = expanded.toLongOrNull(16) ?: return null
        return opaque(0xFF000000.toInt() or rgb.toInt())
    }
}
