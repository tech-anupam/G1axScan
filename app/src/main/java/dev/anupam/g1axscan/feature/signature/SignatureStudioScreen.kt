package dev.anupam.g1axscan.feature.signature

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Typeface
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.R
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Switch
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.OfficeExporter
import dev.anupam.g1axscan.core.engine.TargetSizeCompressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SigFontOption(
    val label: String,
    val resId: Int,
    val fontFamily: FontFamily
)

@Composable
fun SignatureStudioScreen(
    container: G1Container,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    val fonts = remember {
        listOf(
            SigFontOption("Caveat", R.font.sig_caveat, FontFamily(Font(R.font.sig_caveat))),
            SigFontOption("Dancing", R.font.sig_dancing_script, FontFamily(Font(R.font.sig_dancing_script))),
            SigFontOption("Great Vibes", R.font.sig_great_vibes, FontFamily(Font(R.font.sig_great_vibes))),
            SigFontOption("Allura", R.font.sig_allura, FontFamily(Font(R.font.sig_allura))),
            SigFontOption("Kalam", R.font.sig_kalam, FontFamily(Font(R.font.sig_kalam))),
            SigFontOption("Pacifico", R.font.sig_pacifico, FontFamily(Font(R.font.sig_pacifico))),
            SigFontOption("Sacramento", R.font.sig_sacramento, FontFamily(Font(R.font.sig_sacramento)))
        )
    }

    val inkColors = remember {
        listOf(
            "Black" to AndroidColor.rgb(16, 16, 22),
            "Navy" to AndroidColor.rgb(16, 40, 118),
            "Blue" to AndroidColor.rgb(24, 72, 186),
            "Red" to AndroidColor.rgb(176, 24, 32)
        )
    }

    var mode by remember { mutableStateOf("TYPE") }
    var typedName by remember { mutableStateOf("Anupam") }
    var selectedFontIdx by remember { mutableIntStateOf(0) }
    var customFontFamilyName by remember { mutableStateOf<String?>(null) }
    var customTypeface by remember { mutableStateOf<Typeface?>(null) }
    var showGoogleFonts by remember { mutableStateOf(false) }
    var selectedInkIdx by remember { mutableIntStateOf(0) }
    var fontSizeSp by remember { mutableFloatStateOf(46f) }
    var strokeWidth by remember { mutableFloatStateOf(8f) }
    var includeDate by remember { mutableStateOf(false) }
    var transparentPng by remember { mutableStateOf(true) }
    var targetKb by remember { mutableIntStateOf(0) }

    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padSize by remember { mutableStateOf(IntSize(900, 320)) }

    val inkColor = inkColors[selectedInkIdx].second
    val activeFont = fonts[selectedFontIdx]
    val activeDisplayFontFamily = remember(selectedFontIdx, customTypeface) {
        customTypeface?.let { FontFamily(it) } ?: activeFont.fontFamily
    }
    val activeFontLabel = customFontFamilyName ?: activeFont.label

    if (showGoogleFonts) {
        GoogleFontsPickerSheet(
            sampleText = typedName,
            activeFontFamilyName = customFontFamilyName,
            onDismiss = { showGoogleFonts = false },
            onSelectFont = { family, typeface ->
                customFontFamilyName = family
                customTypeface = typeface
            }
        )
    }

    fun renderSignatureBitmap(whiteBg: Boolean): Bitmap {
        val w = 1200
        val h = 440
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (whiteBg) c.drawColor(AndroidColor.WHITE)
        if (mode == "DRAW") {
            val sx = w.toFloat() / padSize.width.coerceAtLeast(300)
            val sy = h.toFloat() / padSize.height.coerceAtLeast(160)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkColor
                style = Paint.Style.STROKE
                strokeWidth = strokeWidth * ((sx + sy) / 2f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            strokes.forEach { pts ->
                if (pts.size > 1) {
                    val p = AndroidPath().apply {
                        moveTo(pts.first().x * sx, pts.first().y * sy)
                        for (i in 1 until pts.size) lineTo(pts[i].x * sx, pts[i].y * sy)
                    }
                    c.drawPath(p, paint)
                }
            }
        } else {
            val tf = customTypeface ?: ResourcesCompat.getFont(context, activeFont.resId) ?: Typeface.SERIF
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkColor
                typeface = tf
                textSize = (fontSizeSp * 3.1f).coerceIn(72f, 220f)
                textAlign = Paint.Align.CENTER
            }
            val fm = paint.fontMetrics
            val baseline = h / 2f - (fm.ascent + fm.descent) / 2f - if (includeDate) 18f else 0f
            c.drawText(typedName.trim().ifEmpty { "Signature" }, w / 2f, baseline, paint)
        }
        if (includeDate) {
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(60, 60, 68)
                textSize = 36f
                textAlign = Paint.Align.CENTER
            }
            c.drawText(dateStr, w / 2f, h - 42f, dp)
        }
        return bmp
    }

    fun exportAsImage(share: Boolean) {
        if (mode == "DRAW" && strokes.isEmpty()) {
            Toast.makeText(context, "Draw your signature first", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val useWhite = !transparentPng || targetKb > 0
            val bmp = withContext(Dispatchers.Default) { renderSignatureBitmap(whiteBg = useWhite) }
            val ext = if (useWhite && targetKb > 0) "jpg" else "png"
            val rawOut = container.fileStore.newExportFile("Signature", ext)
            withContext(Dispatchers.IO) {
                rawOut.outputStream().use { out ->
                    bmp.compress(if (ext == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, out)
                }
            }
            bmp.recycle()
            val finalFile = if (targetKb > 0) {
                val kbOut = container.fileStore.newExportFile("Signature_${targetKb}kb", "jpg")
                TargetSizeCompressor.compressImageToTarget(rawOut, kbOut, targetKb, keepWhiteBg = true).outputFile
            } else rawOut
            if (share) {
                val mime = if (finalFile.extension == "png") "image/png" else "image/jpeg"
                container.fileStore.shareFile(finalFile, mime)
            } else {
                val ok = container.fileStore.saveImageToGallery(finalFile, finalFile.name)
                Toast.makeText(context, if (ok) "Saved to Pictures/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun exportAsPdf(share: Boolean) {
        if (mode == "DRAW" && strokes.isEmpty()) {
            Toast.makeText(context, "Draw your signature first", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { renderSignatureBitmap(whiteBg = true) }
            val tmpImg = container.fileStore.newScanFile("sig_pdf", "jpg")
            withContext(Dispatchers.IO) {
                tmpImg.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            }
            bmp.recycle()
            val out = container.fileStore.newExportFile("Signature", "pdf")
            container.pdfEngine.imagesToPdf(listOf(tmpImg.absolutePath), emptyList(), out)
            tmpImg.delete()
            if (share) {
                container.fileStore.shareFile(out, "application/pdf")
            } else {
                val ok = container.fileStore.saveToDownloads(out, out.name, "application/pdf")
                Toast.makeText(context, if (ok) "Saved to Downloads/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun exportAsDocx(share: Boolean) {
        if (mode == "DRAW" && strokes.isEmpty()) {
            Toast.makeText(context, "Draw your signature first", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val bmp = withContext(Dispatchers.Default) { renderSignatureBitmap(whiteBg = true) }
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            bmp.recycle()
            val out = container.fileStore.newExportFile("Signature", "docx")
            withContext(Dispatchers.IO) {
                OfficeExporter.exportSignatureDocx(
                    name = typedName.trim().ifEmpty { "Signature" },
                    pngBytes = baos.toByteArray(),
                    outFile = out
                )
            }
            val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            if (share) {
                container.fileStore.shareFile(out, mime)
            } else {
                val ok = container.fileStore.saveToDownloads(out, out.name, mime)
                Toast.makeText(context, if (ok) "Saved to Downloads/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBottom)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = G1Spacing.screenMargin,
            end = G1Spacing.screenMargin,
            top = G1Spacing.md,
            bottom = G1Spacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text("SIGNATURE", style = G1Type.displayPage, color = colors.textPrimary)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                G1FilterChip("Type (Fonts)", selected = mode == "TYPE", onClick = { mode = "TYPE" })
                G1FilterChip("Draw", selected = mode == "DRAW", onClick = { mode = "DRAW" })
            }
        }

        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                if (mode == "TYPE") {
                    OutlinedTextField(
                        value = typedName,
                        onValueChange = { typedName = it.take(36) },
                        label = { Text("Your name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(G1Spacing.sm))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .clip(RoundedCornerShape(G1Radius.md))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = typedName.ifBlank { "Signature" },
                                fontFamily = activeDisplayFontFamily,
                                fontSize = fontSizeSp.sp,
                                color = Color(inkColor)
                            )
                            if (includeDate) {
                                Text(
                                    text = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date()),
                                    style = G1Type.monoLabel,
                                    color = Color(0xFF4A4A52)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fonts ($activeFontLabel)", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(G1Radius.pill))
                                .clickable { showGoogleFonts = true },
                            shape = RoundedCornerShape(G1Radius.pill),
                            color = colors.cardSubtle,
                            contentColor = colors.onCardPrimary,
                            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.FontDownload, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("More fonts", style = G1Type.label)
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fonts.forEachIndexed { idx, f ->
                            val sel = customTypeface == null && idx == selectedFontIdx
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(G1Radius.md))
                                    .clickable {
                                        customTypeface = null
                                        customFontFamilyName = null
                                        selectedFontIdx = idx
                                    },
                                shape = RoundedCornerShape(G1Radius.md),
                                color = if (sel) colors.cardInverted else colors.cardSubtle,
                                contentColor = if (sel) colors.onCardInverted else colors.onCardPrimary,
                                border = BorderStroke(1.dp, if (sel) colors.hairlineOnInverted else colors.hairlineOnPrimary)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = typedName.take(12).ifBlank { "Sign" },
                                        fontFamily = f.fontFamily,
                                        fontSize = 22.sp
                                    )
                                    Text(f.label, style = G1Type.monoLabel)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.sm))
                    Text("Size: ${fontSizeSp.toInt()}sp", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                    Slider(
                        value = fontSizeSp,
                        onValueChange = { fontSizeSp = it },
                        valueRange = 26f..68f,
                        colors = SliderDefaults.colors(thumbColor = colors.onCardPrimary, activeTrackColor = colors.onCardPrimary)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(G1Radius.md))
                            .background(Color.White)
                            .onSizeChanged { padSize = it }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { currentStroke = listOf(it) },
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
                            val all = if (currentStroke.isNotEmpty()) strokes + listOf(currentStroke) else strokes
                            all.forEach { pts ->
                                if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(inkColor),
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }
                        if (strokes.isEmpty() && currentStroke.isEmpty()) {
                            Text("Draw your signature", style = G1Type.body, color = Color(0xFF999999), modifier = Modifier.align(Alignment.Center))
                        }
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                        G1PillButton("Undo", inverted = false, enabled = strokes.isNotEmpty(), onClick = { strokes.removeAt(strokes.lastIndex) }, modifier = Modifier.weight(1f))
                        G1PillButton("Clear", inverted = false, onClick = { strokes.clear(); currentStroke = emptyList() }, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Text("Thickness: ${strokeWidth.toInt()}px", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                    Slider(
                        value = strokeWidth,
                        onValueChange = { strokeWidth = it },
                        valueRange = 3f..16f,
                        colors = SliderDefaults.colors(thumbColor = colors.onCardPrimary, activeTrackColor = colors.onCardPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    inkColors.forEachIndexed { idx, (label, cInt) ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(G1Radius.pill))
                                .clickable { selectedInkIdx = idx },
                            shape = RoundedCornerShape(G1Radius.pill),
                            color = if (idx == selectedInkIdx) colors.cardInverted else colors.cardSubtle,
                            contentColor = if (idx == selectedInkIdx) colors.onCardInverted else colors.onCardPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(cInt)))
                                Text(label, style = G1Type.monoLabel)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include date stamp", style = G1Type.body, color = colors.onCardPrimary)
                    G1Switch(checked = includeDate, onCheckedChange = { includeDate = it })
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Transparent PNG", style = G1Type.body, color = colors.onCardPrimary)
                    G1Switch(checked = transparentPng, onCheckedChange = { transparentPng = it })
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text("Max file size (optional)", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Full HD", 20 to "20 KB", 50 to "50 KB", 100 to "100 KB").forEach { (kb, label) ->
                        G1FilterChip(label, selected = targetKb == kb, onClick = { targetKb = kb })
                    }
                }
            }
        }

        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Export & share", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                ExportSigRow("Image (PNG / JPG)", Icons.Rounded.Image, onSave = { exportAsImage(false) }, onShare = { exportAsImage(true) })
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                ExportSigRow("Document (PDF)", Icons.Rounded.PictureAsPdf, onSave = { exportAsPdf(false) }, onShare = { exportAsPdf(true) })
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                ExportSigRow("Word (.docx)", Icons.Rounded.Description, onSave = { exportAsDocx(false) }, onShare = { exportAsDocx(true) })
            }
        }
    }
}

@Composable
private fun ExportSigRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    val colors = G1Theme.colors
    Surface(
        shape = RoundedCornerShape(G1Radius.sm),
        color = colors.cardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp))
            Text(label, style = G1Type.bodyMedium, color = colors.onCardPrimary, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.SaveAlt, contentDescription = "Save", tint = colors.onCardPrimary, modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onSave).padding(6.dp))
            Icon(Icons.Rounded.IosShare, contentDescription = "Share", tint = colors.onCardPrimary, modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onShare).padding(6.dp))
        }
    }
}
