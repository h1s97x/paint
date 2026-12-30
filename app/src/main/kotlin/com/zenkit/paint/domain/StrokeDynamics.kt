package com.zenkit.paint.domain

/**
 * 速度变宽规则：运笔越快笔迹越细、越慢越粗，并做指数平滑，避免相邻采样点之间宽度突变。
 *
 * 速度以逻辑画布像素 / 秒计：[SLOW_SPEED] 及以下取最粗系数 [MAX_FACTOR]，[FAST_SPEED] 及以上取最细系数 [MIN_FACTOR]，
 * 中间线性过渡；[SMOOTHING] 是每一步向目标系数靠拢的比例（0..1，越小越平滑）。
 */
object StrokeDynamics {
    const val MIN_FACTOR = 0.5f
    const val MAX_FACTOR = 1.3f
    const val SLOW_SPEED = 120f
    const val FAST_SPEED = 2400f
    const val SMOOTHING = 0.35f

    /** 落笔第一个点的系数：等于基础笔宽，之后按速度逐步靠拢。 */
    const val INITIAL_FACTOR = 1f

    /** 线宽下限（逻辑像素），避免快笔细到看不见。 */
    const val MIN_WIDTH = 1f

    const val MILLIS_PER_SECOND = 1000f

    /** 由运笔速度换算目标宽度系数：速度非法或不超过 [SLOW_SPEED] 时按最粗处理。 */
    fun factorFor(speed: Float): Float {
        if (speed.isNaN() || speed <= SLOW_SPEED) return MAX_FACTOR
        if (speed >= FAST_SPEED) return MIN_FACTOR
        val progress = (speed - SLOW_SPEED) / (FAST_SPEED - SLOW_SPEED)
        return MAX_FACTOR + (MIN_FACTOR - MAX_FACTOR) * progress
    }

    /** 指数平滑：向 [target] 靠拢 [SMOOTHING] 的比例；任一输入非有限时保持可用的一侧。 */
    fun smooth(previous: Float, target: Float): Float {
        if (!previous.isFinite()) return target
        if (!target.isFinite()) return previous
        return previous + (target - previous) * SMOOTHING
    }

    /** 基础笔宽 × 系数 → 实际线宽，至少 [MIN_WIDTH] 逻辑像素；基础笔宽非法时退回 [MIN_WIDTH]。 */
    fun widthFor(baseWidth: Float, factor: Float): Float {
        if (!baseWidth.isFinite() || baseWidth <= 0f) return MIN_WIDTH
        val scaled = baseWidth * factor
        return if (scaled.isFinite()) scaled.coerceAtLeast(MIN_WIDTH) else baseWidth.coerceAtLeast(MIN_WIDTH)
    }
}

/**
 * 单笔的速度追踪器：记录上一个采样时刻与当前平滑系数，每收到一个点就按「距离 / 时间差」推进一步。
 * 时间戳缺失、未前进或距离非法时系数保持不变，因此不会因为事件时间抖动产生宽度跳变。
 */
class StrokeSpeedTracker(startTimeMillis: Long) {

    var factor: Float = StrokeDynamics.INITIAL_FACTOR
        private set

    private var lastTimeMillis: Long = startTimeMillis

    /** 前进 [distance] 逻辑像素并返回新的宽度系数；[timeMillis] 为空或未前进时保持当前系数。 */
    fun advance(distance: Float, timeMillis: Long?): Float {
        if (timeMillis == null || !distance.isFinite()) return factor
        val elapsed = timeMillis - lastTimeMillis
        if (elapsed <= 0L) return factor
        lastTimeMillis = timeMillis
        val speed = distance * StrokeDynamics.MILLIS_PER_SECOND / elapsed.toFloat()
        factor = StrokeDynamics.smooth(factor, StrokeDynamics.factorFor(speed))
        return factor
    }
}
