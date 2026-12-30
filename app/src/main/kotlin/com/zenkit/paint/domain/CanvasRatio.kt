package com.zenkit.paint.domain

import kotlin.math.abs

/**
 * 画布宽高比（width:height），默认 3:4。
 * 逻辑宽度固定为 [CanvasSpec.WIDTH]，逻辑高度按比例换算；宽高比限制在 1:2 到 2:1 之间，
 * 输入边长限制在 1–99，避免极端尺寸导致超大导出位图或坐标溢出。
 */
data class CanvasRatio(
    val width: Int,
    val height: Int,
) {
    val aspectRatio: Float get() = width.toFloat() / height.toFloat()

    val label: String get() = "$width:$height"

    val logicalHeight: Int get() = CanvasSpec.heightFor(this)

    /** 宽高互换后的比例（用于画布顺时针旋转 90°）；结果超出合法范围时保留原比例。 */
    fun rotated(): CanvasRatio = create(height, width) ?: this

    companion object {
        const val MIN_SIDE = 1
        const val MAX_SIDE = 99
        const val MIN_ASPECT_RATIO = 0.5f
        const val MAX_ASPECT_RATIO = 2f

        val DEFAULT = CanvasRatio(3, 4)
        val PRESETS: List<CanvasRatio> = listOf(
            DEFAULT,
            CanvasRatio(4, 3),
            CanvasRatio(1, 1),
            CanvasRatio(9, 16),
            CanvasRatio(16, 9),
        )

        /** 校验并约分宽高比；非正、超出边长上限或宽高比超出 1:2–2:1 时返回 null。 */
        fun create(width: Int, height: Int): CanvasRatio? {
            if (width !in MIN_SIDE..MAX_SIDE || height !in MIN_SIDE..MAX_SIDE) return null
            val divisor = gcd(width, height)
            val reducedWidth = width / divisor
            val reducedHeight = height / divisor
            val aspect = reducedWidth.toFloat() / reducedHeight.toFloat()
            if (aspect < MIN_ASPECT_RATIO || aspect > MAX_ASPECT_RATIO) return null
            return CanvasRatio(reducedWidth, reducedHeight)
        }

        /** 解析用户输入的自定义宽高（两个独立数字）；非法时返回 null。 */
        fun parseCustom(widthText: String, heightText: String): CanvasRatio? {
            val width = widthText.trim().toIntOrNull() ?: return null
            val height = heightText.trim().toIntOrNull() ?: return null
            return create(width, height)
        }

        /** 解析持久化字段（如 "3:4"）；非法或缺失返回 null，由调用方回退默认值。 */
        fun parse(raw: String?): CanvasRatio? {
            val parts = raw?.trim()?.split(':') ?: return null
            if (parts.size != 2) return null
            val width = parts[0].trim().toIntOrNull() ?: return null
            val height = parts[1].trim().toIntOrNull() ?: return null
            return create(width, height)
        }

        private fun gcd(a: Int, b: Int): Int {
            var x = abs(a)
            var y = abs(b)
            while (y != 0) {
                val remainder = x % y
                x = y
                y = remainder
            }
            return x.coerceAtLeast(1)
        }
    }
}
