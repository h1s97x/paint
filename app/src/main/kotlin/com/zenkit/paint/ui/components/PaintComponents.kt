package com.zenkit.paint.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zenkit.paint.domain.ColorPalette
import com.zenkit.paint.domain.PaintTool
import com.zenkit.paint.ui.theme.LocalPaintPalette
import com.zenkit.paint.ui.theme.PaintShapes

/** 顶栏 / 工具行用的圆形图标按钮。 */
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
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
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

/** 画笔 / 橡皮分段按钮。 */
@Composable
fun ToolSegmentButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    Row(
        modifier = Modifier
            .clip(PaintShapes.Pill)
            .background(if (selected) palette.accent else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.onAccent else palette.text,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.onAccent else palette.text,
        )
    }
}

/** 预设色块：选中时外圈显示强调色圆环。 */
@Composable
fun ColorSwatch(
    argb: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(38.dp).border(2.dp, palette.accent, CircleShape))
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(argb))
                .then(if (ColorPalette.isLight(argb)) Modifier.border(1.dp, palette.hairline, CircleShape) else Modifier),
        )
    }
}

/** 自定义颜色入口：彩虹环 + 加号。 */
@Composable
fun CustomColorButton(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPaintPalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(38.dp).border(2.dp, palette.accent, CircleShape))
        }
        Box(
            modifier = Modifier
                .size(28.dp)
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
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(palette.surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PaintIcons.Add,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

/** 笔宽实时预览圆点：随滑杆放大，橡皮擦状态显示为空心圈。 */
@Composable
fun BrushPreview(
    tool: PaintTool,
    color: Color,
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPaintPalette.current
    Canvas(modifier = modifier.size(36.dp)) {
        val normalized = fraction.coerceIn(0f, 1f)
        val radius = (6f + normalized * 22f).dp.toPx() / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        if (tool == PaintTool.ERASER) {
            drawCircle(color = palette.surfaceAlt, radius = radius, center = center)
            drawCircle(color = palette.muted, radius = radius, center = center, style = Stroke(width = 1.5.dp.toPx()))
        } else {
            drawCircle(color = color, radius = radius, center = center)
        }
    }
}
