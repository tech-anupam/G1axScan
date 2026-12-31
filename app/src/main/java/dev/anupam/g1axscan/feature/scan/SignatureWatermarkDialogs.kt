package dev.anupam.g1axscan.feature.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Switch
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SignatureDialog(
    onDismiss: () -> Unit,
    onApply: (Bitmap, String?) -> Unit
) {
    val colors = G1Theme.colors
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var includeDate by remember { mutableStateOf(true) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 360)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin),
            shape = RoundedCornerShape(G1Radius.card),
            color = colors.cardPrimary,
            contentColor = colors.onCardPrimary,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
        ) {
            Column(
                modifier = Modifier.padding(G1Spacing.cardPaddingLarge),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.md)
            ) {
                Text(
                    text = "Signature",
                    style = G1Type.displayCard,
                    color = colors.onCardPrimary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(G1Radius.md))
                        .background(androidx.compose.ui.graphics.Color.White)
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size > 1) strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                },
                                onDragCancel = {
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = if (currentStroke.isNotEmpty()) strokes + listOf(currentStroke) else strokes
                        allStrokes.forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x, pts[i].y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = androidx.compose.ui.graphics.Color(0xFF101018),
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                    if (strokes.isEmpty() && currentStroke.isEmpty()) {
                        Text(
                            text = "Sign here",
                            style = G1Type.body,
                            color = androidx.compose.ui.graphics.Color(0xFF999999),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Include date stamp",
                        style = G1Type.body,
                        color = colors.onCardPrimary
                    )
                    G1Switch(checked = includeDate, onCheckedChange = { includeDate = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    G1PillButton(
                        text = "Clear",
                        inverted = false,
                        onClick = {
                            strokes.clear()
                            currentStroke = emptyList()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    G1PillButton(
                        text = "Cancel",
                        inverted = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
                G1PillButton(
                    text = "Apply signature",
                    inverted = true,
                    enabled = strokes.isNotEmpty(),
                    onClick = {
                        val w = canvasSize.width.coerceAtLeast(320)
                        val h = canvasSize.height.coerceAtLeast(160)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val c = Canvas(bmp)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(16, 16, 24)
                            style = Paint.Style.STROKE
                            strokeWidth = 9f
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }
                        strokes.forEach { pts ->
                            if (pts.size > 1) {
                                val p = AndroidPath().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x, pts[i].y)
                                    }
                                }
                                c.drawPath(p, paint)
                            }
                        }
                        val dateText = if (includeDate) {
                            SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
                        } else null
                        onApply(bmp, dateText)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WatermarkDialog(
    onDismiss: () -> Unit,
    onApply: (String, Int) -> Unit
) {
    val colors = G1Theme.colors
    var text by remember { mutableStateOf("CONFIDENTIAL") }
    var opacity by remember { mutableFloatStateOf(24f) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(G1Radius.card),
            color = colors.cardPrimary,
            contentColor = colors.onCardPrimary,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
        ) {
            Column(
                modifier = Modifier.padding(G1Spacing.cardPaddingLarge),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.md)
            ) {
                Text(
                    text = "Custom watermark",
                    style = G1Type.displayCard,
                    color = colors.onCardPrimary
                )
                Text(
                    text = "Optional stamp for your own copies. Exports never add app branding.",
                    style = G1Type.caption,
                    color = colors.onCardPrimaryMuted
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(32) },
                    label = { Text("Watermark text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column {
                    Text(
                        text = "Opacity: ${opacity.toInt()}%",
                        style = G1Type.monoLabel,
                        color = colors.onCardPrimaryMuted
                    )
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 10f..70f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.onCardPrimary,
                            activeTrackColor = colors.onCardPrimary,
                            inactiveTrackColor = colors.barInactive
                        )
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    G1PillButton(
                        text = "Cancel",
                        inverted = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    G1PillButton(
                        text = "Apply",
                        inverted = true,
                        enabled = text.isNotBlank(),
                        onClick = { onApply(text.trim(), opacity.toInt()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
