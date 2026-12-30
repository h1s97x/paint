package com.zenkit.paint.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 手写矢量图标（24dp 视口，1.9 描边、圆头圆角）。
 * 不依赖 material-icons 扩展包，保持依赖精简；着色统一走 Icon(tint = ...)。
 */
object PaintIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        val k = r * 0.5523f
        moveTo(cx - r, cy)
        curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
        curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
        curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
        curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
        close()
    }

    /** 画笔：斜向笔杆 + 笔尖。 */
    val Brush: ImageVector by lazy {
        strokeIcon("Brush") {
            moveTo(17.5f, 3.8f)
            lineTo(20.2f, 6.5f)
            lineTo(9.2f, 17.5f)
            lineTo(4.5f, 19.5f)
            lineTo(6.5f, 14.8f)
            close()
            moveTo(15.2f, 6.1f)
            lineTo(17.9f, 8.8f)
        }
    }

    /** 橡皮擦：斜置方块 + 分段线。 */
    val Eraser: ImageVector by lazy {
        strokeIcon("Eraser") {
            moveTo(14.8f, 3.5f)
            lineTo(20.5f, 9.2f)
            lineTo(9.2f, 20.5f)
            lineTo(3.5f, 14.8f)
            close()
            moveTo(6.9f, 11.4f)
            lineTo(12.6f, 17.1f)
        }
    }

    /** 直线工具：两端圆点连线。 */
    val Line: ImageVector by lazy {
        strokeIcon("Line") {
            moveTo(6f, 18f)
            lineTo(18f, 6f)
            circle(6f, 18f, 1.6f)
            circle(18f, 6f, 1.6f)
        }
    }

    /** 矩形工具：空心矩形描边。 */
    val Rectangle: ImageVector by lazy {
        strokeIcon("Rectangle") {
            moveTo(4.5f, 6.5f)
            lineTo(19.5f, 6.5f)
            lineTo(19.5f, 17.5f)
            lineTo(4.5f, 17.5f)
            close()
        }
    }

    /** 椭圆工具：空心椭圆描边。 */
    val Ellipse: ImageVector by lazy {
        strokeIcon("Ellipse") {
            moveTo(3.5f, 12f)
            curveTo(3.5f, 8.4f, 7.3f, 6f, 12f, 6f)
            curveTo(16.7f, 6f, 20.5f, 8.4f, 20.5f, 12f)
            curveTo(20.5f, 15.6f, 16.7f, 18f, 12f, 18f)
            curveTo(7.3f, 18f, 3.5f, 15.6f, 3.5f, 12f)
            close()
        }
    }

    /** 形状菜单入口：小矩形叠圆。 */
    val Shapes: ImageVector by lazy {
        strokeIcon("Shapes") {
            moveTo(3.5f, 4.5f)
            lineTo(12.5f, 4.5f)
            lineTo(12.5f, 12.5f)
            lineTo(3.5f, 12.5f)
            close()
            circle(15.5f, 15.5f, 4.5f)
        }
    }

    val Undo: ImageVector by lazy {
        strokeIcon("Undo") {
            moveTo(9f, 14f)
            lineTo(4f, 9f)
            lineTo(9f, 4f)
            moveTo(4f, 9f)
            lineTo(14f, 9f)
            curveTo(17.6f, 9f, 20f, 11.4f, 20f, 15f)
            lineTo(20f, 19f)
        }
    }

    val Redo: ImageVector by lazy {
        strokeIcon("Redo") {
            moveTo(15f, 14f)
            lineTo(20f, 9f)
            lineTo(15f, 4f)
            moveTo(20f, 9f)
            lineTo(10f, 9f)
            curveTo(6.4f, 9f, 4f, 11.4f, 4f, 15f)
            lineTo(4f, 19f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            moveTo(4f, 6.5f)
            lineTo(20f, 6.5f)
            moveTo(9f, 6.5f)
            lineTo(9f, 4.5f)
            lineTo(15f, 4.5f)
            lineTo(15f, 6.5f)
            moveTo(6f, 6.5f)
            lineTo(7f, 19.5f)
            lineTo(17f, 19.5f)
            lineTo(18f, 6.5f)
            moveTo(10f, 10.3f)
            lineTo(10f, 16f)
            moveTo(14f, 10.3f)
            lineTo(14f, 16f)
        }
    }

    /** 从相册选底图：相片框 + 山形 + 太阳。 */
    val Image: ImageVector by lazy {
        strokeIcon("Image") {
            moveTo(4f, 5f)
            lineTo(20f, 5f)
            lineTo(20f, 19f)
            lineTo(4f, 19f)
            close()
            moveTo(4f, 15.5f)
            lineTo(9.2f, 10.3f)
            lineTo(13.5f, 14.6f)
            lineTo(16f, 12.1f)
            lineTo(20f, 15.8f)
            circle(15.6f, 8.6f, 1.6f)
        }
    }

    /** 保存到相册：向下箭头 + 托盘。 */
    val Save: ImageVector by lazy {
        strokeIcon("Save") {
            moveTo(12f, 3.5f)
            lineTo(12f, 14.5f)
            moveTo(7.5f, 10.2f)
            lineTo(12f, 14.7f)
            lineTo(16.5f, 10.2f)
            moveTo(4.5f, 16.5f)
            lineTo(4.5f, 19.5f)
            lineTo(19.5f, 19.5f)
            lineTo(19.5f, 16.5f)
        }
    }

    /** 分享：三节点连线。 */
    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            circle(17.5f, 5.5f, 2.7f)
            circle(6.5f, 12f, 2.7f)
            circle(17.5f, 18.5f, 2.7f)
            moveTo(15.2f, 6.9f)
            lineTo(8.8f, 10.6f)
            moveTo(8.8f, 13.4f)
            lineTo(15.2f, 17.1f)
        }
    }

    /** 外观设置：明暗对比圆。 */
    val Theme: ImageVector by lazy {
        strokeIcon("Theme") {
            circle(12f, 12f, 8.5f)
            moveTo(12f, 3.5f)
            lineTo(12f, 20.5f)
        }
    }

    /** 使用帮助：圆圈问号。 */
    val Help: ImageVector by lazy {
        strokeIcon("Help") {
            circle(12f, 12f, 8.5f)
            moveTo(9.4f, 9.2f)
            curveTo(9.7f, 7.6f, 11f, 6.8f, 12.4f, 7.1f)
            curveTo(13.9f, 7.4f, 14.6f, 8.8f, 14f, 10.2f)
            curveTo(13.5f, 11.3f, 12f, 11.6f, 12f, 13.2f)
            moveTo(12f, 16.5f)
            lineTo(12.01f, 16.5f)
        }
    }

    val Add: ImageVector by lazy {
        strokeIcon("Add") {
            moveTo(12f, 5f)
            lineTo(12f, 19f)
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    /** 选中对勾：色块、单选列表用。 */
    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.6f)
            lineTo(10f, 17.4f)
            lineTo(19f, 7.2f)
        }
    }
}
