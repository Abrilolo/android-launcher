package com.adrian.minimallauncher.feature.food

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp

internal val Water = Color(0xFF72B5EA)

/** Shared 48 x 60 glass. The walls meet the rim at its ends; water is clipped to the body. */
@Composable
internal fun Glass(level: Float, color: Color, width: Dp, dashed: Boolean = false, strokeWidth: Float = 2.6f) {
    val walls = remember {
        Path().apply {
            moveTo(10f, 12f)
            lineTo(14f, 50.5f)
            quadraticTo(14.25f, 53f, 16.75f, 53f)
            lineTo(31.25f, 53f)
            quadraticTo(33.75f, 53f, 34f, 50.5f)
            lineTo(38f, 12f)
        }
    }
    val body = remember { Path().apply { addPath(walls); close() } }
    Canvas(Modifier.size(width, width * 1.25f)) {
        // Fit both dimensions: compact rows can constrain the requested height.
        val k = minOf(size.width / 48f, size.height / 60f)
        translate((size.width - 48f * k) / 2f, (size.height - 60f * k) / 2f) {
            scale(k, k, pivot = Offset.Zero) {
                val fill = level.coerceIn(0f, 1f)
                if (fill > 0f) {
                    val y = 54f - fill * 34f
                    val water = Path().apply {
                        moveTo(8f, y)
                        cubicTo(20f, y - 3f, 28f, y + 3f, 40f, y)
                        lineTo(40f, 55f)
                        lineTo(8f, 55f)
                        close()
                    }
                    clipPath(body) { drawPath(water, Water.copy(alpha = 0.85f)) }
                }
                val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(3f, 3f)) else null
                val stroke = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)
                drawPath(walls, color, style = stroke)
                drawOval(color, Offset(10f, 8.4f), Size(28f, 7.2f), style = stroke)
            }
        }
    }
}
