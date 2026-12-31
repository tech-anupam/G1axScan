package dev.anupam.g1axscan.feature.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Switch
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

data class SignaturePlacement(
    val bitmap: Bitmap,
    val dateLabel: String?,
    val centerXFrac: Float,
    val centerYFrac: Float,
    val widthFrac: Float,
    val rotationDeg: Float
)

data class WatermarkOptions(
    val text: String,
    val imagePath: String?,
    val alphaPercent: Int,
    val scalePercent: Int,
    val layoutMode: String
)

@Composable
fun SignatureDialog(
    pagePreviewPath: String?,
    fileStore: FileStore,
    onDismiss: () -> Unit,
    onApply: (SignaturePlacement) -> Unit
) {
    val colors = G1Theme.colors
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var includeDate by remember { mutableStateOf(true) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 360)) }
    var stage by remember { mutableStateOf(0) }
    var sigBmp by remember { mutableStateOf<Bitmap?>(null) }
    var pageBmp by remember { mutableStateOf<Bitmap?>(null) }
    var placeSize by remember { mutableStateOf(IntSize.Zero) }
    var centerX by remember { mutableFloatStateOf(0.72f) }
    var centerY by remember { mutableFloatStateOf(0.84f) }
    var widthFrac by remember { mutableFloatStateOf(0.36f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }

    val pickSigImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imp = fileStore.copyUriToImport(uri, "png") ?: return@rememberLauncherForActivityResult
        val decoded = ImageEnhancer.decodeNormalized(imp.absolutePath, 800) ?: return@rememberLauncherForActivityResult
        sigBmp = decoded
        stage = 1
    }

    LaunchedEffect(pagePreviewPath) {
        if (!pagePreviewPath.isNullOrBlank()) {
            pageBmp = withContext(Dispatchers.Default) {
                ImageEnhancer.decodeNormalized(pagePreviewPath, 1080)
            }
        }
    }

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
                modifier = Modifier
                    .padding(G1Spacing.cardPaddingLarge)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                Text(
                    text = if (stage == 0) "Signature" else "Position & adjust",
                    style = G1Type.displayCard,
                    color = colors.onCardPrimary
                )
                if (stage == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(G1Radius.md))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset -> currentStroke = listOf(offset) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStroke = currentStroke + change.position
                                    },
                                    onDragEnd = {
                                        if (currentStroke.size > 1) strokes.add(currentStroke)
                                        currentStroke = emptyList()
                                    },
                                    onDragCancel = { currentStroke = emptyList() }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val allStrokes = if (currentStroke.isNotEmpty()) strokes + listOf(currentStroke) else strokes
                            allStrokes.forEach { pts ->
                                if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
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
                        Text("Include date stamp", style = G1Type.body, color = colors.onCardPrimary)
                        G1Switch(checked = includeDate, onCheckedChange = { includeDate = it })
                    }
                    G1PillButton(
                        text = "Import signature image",
                        icon = Icons.Rounded.AddPhotoAlternate,
                        inverted = false,
                        onClick = { pickSigImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                        G1PillButton("Clear", inverted = false, onClick = {
                            strokes.clear()
                            currentStroke = emptyList()
                        }, modifier = Modifier.weight(1f))
                        G1PillButton("Cancel", inverted = false, onClick = onDismiss, modifier = Modifier.weight(1f))
                    }
                    G1PillButton(
                        text = "Next: Place on page",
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
                                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                    }
                                    c.drawPath(p, paint)
                                }
                            }
                            sigBmp = bmp
                            stage = 1
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val bmp = sigBmp
                    val bg = pageBmp
                    Text("Drag signature to move, then adjust size and angle.", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                            .clip(RoundedCornerShape(G1Radius.md))
                            .background(androidx.compose.ui.graphics.Color(0xFF141416))
                            .onSizeChanged { placeSize = it },
                        contentAlignment = Alignment.Center
                    ) {
                        if (bg != null) {
                            Image(
                                bitmap = bg.asImageBitmap(),
                                contentDescription = "Page preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (bmp != null && placeSize.width > 0 && placeSize.height > 0) {
                            val cw = placeSize.width.toFloat()
                            val ch = placeSize.height.toFloat()
                            val scale = if (bg != null) min(cw / bg.width, ch / bg.height) else 1f
                            val imgW = if (bg != null) bg.width * scale else cw
                            val imgH = if (bg != null) bg.height * scale else ch
                            val offX = (cw - imgW) / 2f
                            val offY = (ch - imgH) / 2f
                            val sigWpx = (imgW * widthFrac).coerceAtLeast(36f)
                            val ratio = bmp.height.toFloat() / bmp.width.coerceAtLeast(1)
                            val sigHpx = (sigWpx * ratio).coerceAtLeast(18f)
                            val density = LocalDensity.current

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset {
                                        val px = (offX + centerX * imgW - sigWpx / 2f).roundToInt()
                                        val py = (offY + centerY * imgH - sigHpx / 2f).roundToInt()
                                        IntOffset(px, py)
                                    }
                                    .size(
                                        width = with(density) { sigWpx.toDp() },
                                        height = with(density) { sigHpx.toDp() }
                                    )
                                    .graphicsLayer(rotationZ = rotationDeg)
                                    .border(1.5.dp, AccentRed, RoundedCornerShape(4.dp))
                                    .pointerInput(imgW, imgH) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            centerX = (centerX + drag.x / imgW).coerceIn(0.08f, 0.92f)
                                            centerY = (centerY + drag.y / imgH).coerceIn(0.08f, 0.92f)
                                        }
                                    }
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Draggable signature",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Column {
                        Text("Size: ${(widthFrac * 100).toInt()}%", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                        Slider(
                            value = widthFrac,
                            onValueChange = { widthFrac = it },
                            valueRange = 0.14f..0.80f,
                            colors = SliderDefaults.colors(thumbColor = colors.onCardPrimary, activeTrackColor = colors.onCardPrimary)
                        )
                    }
                    Column {
                        Text("Angle: ${rotationDeg.toInt()} deg", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                        Slider(
                            value = rotationDeg,
                            onValueChange = { rotationDeg = it },
                            valueRange = -45f..45f,
                            colors = SliderDefaults.colors(thumbColor = colors.onCardPrimary, activeTrackColor = colors.onCardPrimary)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                        G1PillButton("Back", inverted = false, onClick = { stage = 0 }, modifier = Modifier.weight(1f))
                        G1PillButton(
                            text = "Stamp signature",
                            inverted = true,
                            enabled = bmp != null,
                            onClick = {
                                val outBmp = bmp ?: return@G1PillButton
                                val dateText = if (includeDate) {
                                    SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
                                } else null
                                onApply(
                                    SignaturePlacement(
                                        bitmap = outBmp,
                                        dateLabel = dateText,
                                        centerXFrac = centerX,
                                        centerYFrac = centerY,
                                        widthFrac = widthFrac,
                                        rotationDeg = rotationDeg
                                    )
                                )
                            },
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WatermarkDialog(
    fileStore: FileStore,
    onDismiss: () -> Unit,
    onApply: (WatermarkOptions) -> Unit
) {
    val colors = G1Theme.colors
    var useImage by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("CONFIDENTIAL") }
    var imagePath by remember { mutableStateOf<String?>(null) }
    var imageThumb by remember { mutableStateOf<Bitmap?>(null) }
    var opacity by remember { mutableFloatStateOf(26f) }
    var scale by remember { mutableFloatStateOf(38f) }
    var layout by remember { mutableStateOf("TILE") }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imp = fileStore.copyUriToImport(uri, "png") ?: return@rememberLauncherForActivityResult
        imagePath = imp.absolutePath
        imageThumb = ImageEnhancer.decodeNormalized(imp.absolutePath, 240)
        useImage = true
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(G1Radius.card),
            color = colors.cardPrimary,
            contentColor = colors.onCardPrimary,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
        ) {
            Column(
                modifier = Modifier
                    .padding(G1Spacing.cardPaddingLarge)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                Text("Custom watermark", style = G1Type.displayCard, color = colors.onCardPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1FilterChip("Text", selected = !useImage, onClick = { useImage = false })
                    G1FilterChip("Image / Logo", selected = useImage, onClick = { useImage = true })
                }
                if (!useImage) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(36) },
                        label = { Text("Watermark text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                    ) {
                        imageThumb?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = "Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(G1Radius.sm))
                                    .background(androidx.compose.ui.graphics.Color.White)
                            )
                        }
                        G1PillButton(
                            text = if (imagePath == null) "Pick image / logo" else "Change image",
                            icon = Icons.Rounded.AddPhotoAlternate,
                            inverted = imagePath == null,
                            onClick = { pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("TILE" to "Tile", "CENTER" to "Center", "CORNER" to "Corner").forEach { (k, label) ->
                        G1FilterChip(label, selected = layout == k, onClick = { layout = k })
                    }
                }
                Column {
                    Text("Opacity: ${opacity.toInt()}%", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 10f..85f,
                        colors = SliderDefaults.colors(thumbColor = colors.onCardPrimary, activeTrackColor = colors.onCardPrimary)
                    )
                }
                Column {
                    Text("Size: ${scale.toInt()}%", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                    Slider(
                        value = scale,
                        onValueChange = { scale = it },
                        valueRange = 15f..80f,
                        colors = SliderDefaults.colors(thumbColor = colors.onCardPrimary, activeTrackColor = colors.onCardPrimary)
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", inverted = false, onClick = onDismiss, modifier = Modifier.weight(1f))
                    G1PillButton(
                        text = "Apply",
                        inverted = true,
                        enabled = if (useImage) imagePath != null else text.isNotBlank(),
                        onClick = {
                            onApply(
                                WatermarkOptions(
                                    text = text.trim(),
                                    imagePath = if (useImage) imagePath else null,
                                    alphaPercent = opacity.toInt(),
                                    scalePercent = scale.toInt(),
                                    layoutMode = layout
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
