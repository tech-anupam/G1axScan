package dev.anupam.g1axscan.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

@Composable
fun G1ScannerReticle(
    modifier: Modifier = Modifier,
    showGrid: Boolean = false,
    scanning: Boolean = true,
    bracketColor: Color = Color(0xFFF2F2EF),
    beamColor: Color = AccentRed
) {
    val transition = rememberInfiniteTransition(label = "scanReticle")
    val sweep by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanSweep"
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanPulse"
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val inset = (if (scanning) pulse else 0f).dp.toPx()
            val left = inset
            val top = inset
            val right = w - inset
            val bottom = h - inset
            val corner = (minOf(w, h) * 0.16f).coerceIn(22.dp.toPx(), 44.dp.toPx())
            val stroke = 3.5.dp.toPx()

            if (showGrid) {
                val gridColor = bracketColor.copy(alpha = 0.22f)
                val gridStroke = 1.dp.toPx()
                for (i in 1..2) {
                    val x = left + (right - left) * (i / 3f)
                    val y = top + (bottom - top) * (i / 3f)
                    drawLine(gridColor, Offset(x, top), Offset(x, bottom), gridStroke)
                    drawLine(gridColor, Offset(left, y), Offset(right, y), gridStroke)
                }
            }

            if (scanning) {
                val beamY = top + (bottom - top) * sweep
                val trailHeight = (bottom - top) * 0.18f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            beamColor.copy(alpha = 0.22f),
                            beamColor.copy(alpha = 0.04f)
                        ),
                        startY = beamY - trailHeight,
                        endY = beamY + 4.dp.toPx()
                    ),
                    topLeft = Offset(left + 4.dp.toPx(), (beamY - trailHeight).coerceAtLeast(top)),
                    size = Size(
                        (right - left - 8.dp.toPx()).coerceAtLeast(0f),
                        (beamY - (beamY - trailHeight).coerceAtLeast(top)).coerceAtLeast(0f)
                    )
                )
                drawLine(
                    color = beamColor,
                    start = Offset(left + 8.dp.toPx(), beamY),
                    end = Offset(right - 8.dp.toPx(), beamY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawLine(bracketColor, Offset(left, top + corner), Offset(left, top), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)

            drawLine(bracketColor, Offset(right - corner, top), Offset(right, top), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(right, top), Offset(right, top + corner), stroke, StrokeCap.Round)

            drawLine(bracketColor, Offset(left, bottom - corner), Offset(left, bottom), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(left, bottom), Offset(left + corner, bottom), stroke, StrokeCap.Round)

            drawLine(bracketColor, Offset(right - corner, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(right, bottom), Offset(right, bottom - corner), stroke, StrokeCap.Round)
        }
    }
}
