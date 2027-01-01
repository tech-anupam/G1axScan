package dev.anupam.g1axscan.feature.pdf

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.TargetCompressResult
import dev.anupam.g1axscan.core.engine.TargetSizeCompressor
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun TargetKbCompressorCard(
    container: G1Container,
    onBusyChange: (String?) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    var sourceFile by remember { mutableStateOf<File?>(null) }
    var sourceName by remember { mutableStateOf("") }
    var isPdf by remember { mutableStateOf(false) }
    var targetKb by remember { mutableFloatStateOf(100f) }
    var result by remember { mutableStateOf<TargetCompressResult?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            onBusyChange("LOADING FILE")
            val name = container.fileStore.getDisplayName(uri) ?: "Document"
            val copied = container.fileStore.copyUriToImport(uri, "jpg")
            if (copied != null) {
                sourceFile = copied
                sourceName = name
                isPdf = copied.extension.equals("pdf", ignoreCase = true)
                result = null
                zoomScale = 1f
                offsetX = 0f
                offsetY = 0f
                previewBmp = if (isPdf) {
                    container.pdfEngine.renderPage(copied, 0, 1080)
                } else {
                    ImageEnhancer.decodeNormalized(copied.absolutePath, 1080)
                }
            }
            onBusyChange(null)
        }
    }

    val presets = listOf(
        20 to "20 KB (Sign)",
        50 to "50 KB (PAN)",
        100 to "100 KB (DL)",
        200 to "200 KB (Aadhaar)",
        500 to "500 KB",
        1024 to "1 MB"
    )

    Column(verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)) {
        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
            Text("Reduce file size", style = G1Type.displayCard, color = colors.onCardPrimary)
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            Text(
                "Shrink photos or PDFs under a chosen limit for Aadhaar, PAN, DL, passport photos, signatures, and forms. Size never increases.",
                style = G1Type.caption,
                color = colors.onCardPrimaryMuted
            )
            Spacer(modifier = Modifier.height(G1Spacing.md))
            G1PillButton(
                text = if (sourceFile == null) "Pick image or PDF" else sourceName,
                icon = if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                inverted = sourceFile == null,
                onClick = { picker.launch(arrayOf("image/*", "application/pdf")) },
                modifier = Modifier.fillMaxWidth()
            )
            sourceFile?.let { f ->
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = "Original: ${FileStore.formatBytes(f.length())}  |  ${if (isPdf) "PDF" else "Image"}",
                    style = G1Type.monoLabel,
                    color = colors.onCardPrimaryMuted
                )
            }
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Text("Max file size: ${targetKb.toInt()} KB", style = G1Type.monoLabel, color = colors.onCardPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { (kb, label) ->
                    G1FilterChip(
                        label = label,
                        selected = targetKb.toInt() == kb,
                        onClick = { targetKb = kb.toFloat() }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Slider(
                value = targetKb,
                onValueChange = { targetKb = it },
                valueRange = 10f..1500f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.onCardPrimary,
                    activeTrackColor = colors.onCardPrimary,
                    inactiveTrackColor = colors.barInactive
                )
            )
            val alreadyFits = sourceFile?.let { it.length() <= targetKb.toLong() * 1024L } == true
            val estRatio = sourceFile?.let { f ->
                val curKb = (f.length() / 1024f).coerceAtLeast(1f)
                (targetKb / curKb).coerceIn(0f, 1f)
            } ?: 0.8f
            val estColor = when {
                alreadyFits -> Color(0xFF22C55E)
                estRatio >= 0.45f -> Color(0xFF22C55E)
                estRatio >= 0.18f -> Color(0xFFF59E0B)
                else -> AccentRed
            }
            val estLabel = when {
                alreadyFits -> "Already smaller than ${targetKb.toInt()} KB"
                estRatio >= 0.45f -> "Estimated: Sharp quality"
                estRatio >= 0.18f -> "Estimated: Balanced"
                else -> "Estimated: Strong shrink (check zoom)"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(estLabel, style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text(if (alreadyFits) "OK" else "${(estRatio * 100).toInt()}%", style = G1Type.monoLabel, color = estColor)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(G1Radius.pill))
                    .background(colors.barInactive)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(estRatio.coerceIn(0.06f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(G1Radius.pill))
                        .background(estColor)
                )
            }
            if (sourceFile != null) {
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1PillButton(
                    text = "Compress to <= ${targetKb.toInt()} KB",
                    icon = Icons.Rounded.Compress,
                    onClick = {
                        val src = sourceFile ?: return@G1PillButton
                        onBusyChange("OPTIMIZING QUALITY")
                        scope.launch {
                            val ext = if (isPdf) "pdf" else "jpg"
                            val base = sourceName.substringBeforeLast('.').ifBlank { "compressed" }
                            val out = container.fileStore.newExportFile("${base}_${targetKb.toInt()}kb", ext)
                            runCatching {
                                if (isPdf) {
                                    val keepText = container.prefsStore.load().keepPdfText
                                    TargetSizeCompressor.compressPdfToTarget(src, out, targetKb.toInt(), keepText, container.pdfEngine)
                                } else {
                                    TargetSizeCompressor.compressImageToTarget(src, out, targetKb.toInt())
                                }
                            }.onSuccess { res ->
                                result = res
                                previewBmp = if (isPdf) {
                                    container.pdfEngine.renderPage(res.outputFile, 0, 1080)
                                } else {
                                    ImageEnhancer.decodeNormalized(res.outputFile.absolutePath, 1080)
                                }
                                if (isPdf) {
                                    val pages = container.pdfEngine.getPageCount(res.outputFile)
                                    container.repository.registerPdf("${base}_${targetKb.toInt()}kb", res.outputFile, pages)
                                }
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Compress failed", Toast.LENGTH_SHORT).show()
                            }
                            onBusyChange(null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        result?.let { res ->
            val barColor = when {
                res.qualityScore >= 72 -> Color(0xFF22C55E)
                res.qualityScore >= 52 -> Color(0xFFF59E0B)
                else -> AccentRed
            }
            G1BentoCard(inverted = true, contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Result (${res.qualityLabel})", style = G1Type.displayCard, color = colors.onCardInverted)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("BEFORE", style = G1Type.monoLabel, color = colors.onCardInvertedMuted)
                        Text(FileStore.formatBytes(res.beforeBytes), style = G1Type.displayCard, color = colors.onCardInverted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("AFTER", style = G1Type.monoLabel, color = colors.onCardInvertedMuted)
                        Text(FileStore.formatBytes(res.afterBytes), style = G1Type.displayCard, color = barColor)
                    }
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = if (res.keptOriginal) {
                        if (res.hitTarget) "Original already fits — kept unchanged" else "Already smallest — original kept unchanged"
                    } else {
                        "${res.width}x${res.height}  |  Quality ${res.jpegQuality}%  |  ${if (res.hitTarget) "Within limit" else "Smallest safe output"}"
                    },
                    style = G1Type.monoLabel,
                    color = colors.onCardInvertedMuted
                )
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(G1Radius.pill))
                        .background(colors.onCardInverted.copy(alpha = 0.2f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((res.qualityScore / 100f).coerceIn(0.08f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(G1Radius.pill))
                            .background(barColor)
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Share", icon = Icons.Rounded.IosShare, onClick = {
                        val mime = if (isPdf) "application/pdf" else "image/jpeg"
                        container.fileStore.shareFile(res.outputFile, mime)
                    }, modifier = Modifier.weight(1f))
                    G1PillButton("Save", icon = Icons.Rounded.SaveAlt, inverted = false, onClick = {
                        val ok = if (isPdf) {
                            container.fileStore.saveToDownloads(res.outputFile, res.outputFile.name, "application/pdf")
                        } else {
                            container.fileStore.saveImageToGallery(res.outputFile, res.outputFile.name)
                        }
                        Toast.makeText(
                            context,
                            if (ok) {
                                if (isPdf) "Saved to Downloads/G1axScan" else "Saved to Pictures/G1axScan"
                            } else "Save failed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }, modifier = Modifier.weight(1f))
                }
            }
        }

        previewBmp?.let { bmp ->
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPadding)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Inspect sharpness (pinch zoom)", style = G1Type.label, color = colors.onCardPrimaryMuted)
                    Surface(
                        shape = RoundedCornerShape(G1Radius.pill),
                        color = colors.cardSubtle
                    ) {
                        Text(
                            text = "${String.format("%.1f", zoomScale)}x",
                            style = G1Type.monoLabel,
                            color = colors.onCardPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(G1Radius.md))
                        .background(Color.White)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val next = (zoomScale * zoom).coerceIn(1f, 5f)
                                zoomScale = next
                                if (next > 1.01f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Compressed preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                }
            }
        }
    }
}
