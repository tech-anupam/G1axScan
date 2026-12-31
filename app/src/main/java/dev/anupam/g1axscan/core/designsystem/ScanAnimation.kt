package dev.anupam.g1axscan.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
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
            animation = tween(durationMillis = 1750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanSweep"
    )
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = (minOf(w, h) * 0.16f).coerceIn(22.dp.toPx(), 42.dp.toPx())
            val stroke = 3.5.dp.toPx()

            if (showGrid) {
                val gridColor = bracketColor.copy(alpha = 0.24f)
                for (i in 1..2) {
                    val x = w * (i / 3f)
                    val y = h * (i / 3f)
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), 1.dp.toPx())
                }
            }

            if (scanning) {
                val beamY = h * sweep
                val trail = h * 0.18f
                val topY = (beamY - trail).coerceAtLeast(0f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, beamColor.copy(alpha = 0.28f)),
                        startY = topY,
                        endY = beamY
                    ),
                    topLeft = Offset(6.dp.toPx(), topY),
                    size = Size((w - 12.dp.toPx()).coerceAtLeast(0f), (beamY - topY).coerceAtLeast(0f))
                )
                drawLine(
                    color = beamColor,
                    start = Offset(6.dp.toPx(), beamY),
                    end = Offset(w - 6.dp.toPx(), beamY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawLine(bracketColor, Offset(0f, corner), Offset(0f, 0f), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(w, h), Offset(w, h - corner), stroke, StrokeCap.Round)
        }
    }
}

@Composable
fun G1CutoutScannerOverlay(
    modifier: Modifier = Modifier,
    boxWidthFraction: Float = 0.72f,
    boxAspect: Float = 1f,
    cornerRadius: Dp = 22.dp,
    showBeam: Boolean = true,
    showSpineLine: Boolean = false,
    showGrid: Boolean = false,
    detected: Boolean = false,
    beamColor: Color = AccentRed
) {
    val transition = rememberInfiniteTransition(label = "cutoutSweep")
    val sweep by transition.animateFloat(
        initialValue = 0.04f,
        targetValue = 0.96f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cutoutBeam"
    )
    val lockProgress by animateFloatAsState(
        targetValue = if (detected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
        label = "qrLock"
    )
    val ringExpand by animateFloatAsState(
        targetValue = if (detected) 1f else 0f,
        animationSpec = tween(durationMillis = 620),
        label = "qrRing"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val inset = 10.dp.toPx() * lockProgress
        val boxW = (w * boxWidthFraction - inset * 2f).coerceAtLeast(180.dp.toPx())
        val boxH = (boxW / boxAspect).coerceAtMost(h * 0.72f)
        val left = (w - boxW) / 2f
        val top = (h - boxH) / 2f
        val right = left + boxW
        val bottom = top + boxH
        val cr = cornerRadius.toPx()

        val dimPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, w, h))
            addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(cr, cr)))
        }
        drawPath(dimPath, color = Color(0x9E000000))

        val innerClip = Path().apply {
            addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(cr, cr)))
        }
        clipPath(innerClip) {
            if (showGrid) {
                val g = Color(0x44FFFFFF)
                for (i in 1..2) {
                    val gx = left + boxW * (i / 3f)
                    val gy = top + boxH * (i / 3f)
                    drawLine(g, Offset(gx, top), Offset(gx, bottom), 1.dp.toPx())
                    drawLine(g, Offset(left, gy), Offset(right, gy), 1.dp.toPx())
                }
            }
            if (showSpineLine) {
                val cx = (left + right) / 2f
                drawLine(Color(0xBBFFFFFF), Offset(cx, top), Offset(cx, bottom), 1.5.dp.toPx())
            }
            if (showBeam && !detected) {
                val beamY = top + boxH * sweep
                val trailH = boxH * 0.22f
                val startY = (beamY - trailH).coerceAtLeast(top)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, beamColor.copy(alpha = 0.34f)),
                        startY = startY,
                        endY = beamY
                    ),
                    topLeft = Offset(left, startY),
                    size = Size(boxW, (beamY - startY).coerceAtLeast(0f))
                )
                drawLine(
                    color = beamColor,
                    start = Offset(left + 10.dp.toPx(), beamY),
                    end = Offset(right - 10.dp.toPx(), beamY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (detected) {
                val center = Offset((left + right) / 2f, (top + bottom) / 2f)
                val maxR = minOf(boxW, boxH) * 0.46f
                drawCircle(
                    color = AccentRed.copy(alpha = (1f - ringExpand) * 0.65f),
                    radius = maxR * (0.25f + 0.75f * ringExpand),
                    center = center,
                    style = Stroke(width = 6.dp.toPx())
                )
                val badgeR = 30.dp.toPx() * lockProgress
                drawCircle(color = Color(0xE8101012), radius = badgeR, center = center)
                drawCircle(
                    color = Color(0xFF34D399),
                    radius = badgeR,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
                val s = badgeR * 0.46f
                val ck = Path().apply {
                    moveTo(center.x - s * 0.9f, center.y + s * 0.05f)
                    lineTo(center.x - s * 0.2f, center.y + s * 0.72f)
                    lineTo(center.x + s * 0.95f, center.y - s * 0.55f)
                }
                drawPath(
                    path = ck,
                    color = Color(0xFF34D399),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        val c = if (detected) Color(0xFF34D399) else Color(0xFFF5F5F2)
        val sw = 4.dp.toPx()
        val arcR = cr.coerceAtMost(minOf(boxW, boxH) * 0.22f)
        val arm = (minOf(boxW, boxH) * 0.16f).coerceAtLeast(arcR + 14.dp.toPx())
        drawLine(c, Offset(left, top + arm), Offset(left, top + arcR), sw, StrokeCap.Round)
        drawLine(c, Offset(left + arcR, top), Offset(left + arm, top), sw, StrokeCap.Round)
        drawArc(c, 180f, 90f, false, Offset(left, top), Size(arcR * 2, arcR * 2), style = Stroke(sw, cap = StrokeCap.Round))

        drawLine(c, Offset(right - arm, top), Offset(right - arcR, top), sw, StrokeCap.Round)
        drawLine(c, Offset(right, top + arcR), Offset(right, top + arm), sw, StrokeCap.Round)
        drawArc(c, 270f, 90f, false, Offset(right - arcR * 2, top), Size(arcR * 2, arcR * 2), style = Stroke(sw, cap = StrokeCap.Round))

        drawLine(c, Offset(left, bottom - arm), Offset(left, bottom - arcR), sw, StrokeCap.Round)
        drawLine(c, Offset(left + arcR, bottom), Offset(left + arm, bottom), sw, StrokeCap.Round)
        drawArc(c, 90f, 90f, false, Offset(left, bottom - arcR * 2), Size(arcR * 2, arcR * 2), style = Stroke(sw, cap = StrokeCap.Round))

        drawLine(c, Offset(right - arm, bottom), Offset(right - arcR, bottom), sw, StrokeCap.Round)
        drawLine(c, Offset(right, bottom - arcR), Offset(right, bottom - arm), sw, StrokeCap.Round)
        drawArc(c, 0f, 90f, false, Offset(right - arcR * 2, bottom - arcR * 2), Size(arcR * 2, arcR * 2), style = Stroke(sw, cap = StrokeCap.Round))
    }
}
