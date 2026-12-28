package com.zenkit.paint.domain

/**
 * 固定逻辑画布规格：笔画坐标与笔宽都以这张 1080×1440（3:4）画布为单位，
 * 屏幕预览按比例缩放显示，导出 PNG 也按该尺寸渲染，保证屏幕所见与导出结果一致。
 */
object CanvasSpec {
    const val WIDTH = 1080
    const val HEIGHT = 1440
    const val ASPECT_RATIO = WIDTH.toFloat() / HEIGHT
}
