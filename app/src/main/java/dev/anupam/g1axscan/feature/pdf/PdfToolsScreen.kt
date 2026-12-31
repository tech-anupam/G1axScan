package dev.anupam.g1axscan.feature.pdf

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.CompressionMode
import dev.anupam.g1axscan.core.engine.PdfCompressionResult
import kotlinx.coroutines.launch
import java.io.File

enum class PdfToolMode(val label: String) {
    TARGET_KB("Target KB"),
    COMPRESS("Compress"),
    IMG_TO_PDF("Images to PDF"),
    MERGE("Merge"),
    SPLIT("Split / Extract"),
    REORDER("Reorder")
}

private data class PdfPageRow(
    val originalIndex: Int,
    val selected: Boolean = true,
    val thumb: Bitmap? = null
)

@Composable
fun PdfToolsScreen(
    container: G1Container,
    onBack: () -> Unit,
    initialPdfFile: File? = null,
    initialMode: PdfToolMode = if (initialPdfFile != null) PdfToolMode.COMPRESS else PdfToolMode.TARGET_KB
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(initialMode) }
    var busyLabel by remember { mutableStateOf<String?>(null) }

    var pickedPdf by remember { mutableStateOf(initialPdfFile) }
    var compressionMode by remember { mutableStateOf(CompressionMode.BALANCED) }
    var compressionResult by remember { mutableStateOf<PdfCompressionResult?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val mergeFiles = remember { mutableStateListOf<File>() }
    val pageRows = remember { mutableStateListOf<PdfPageRow>() }
    var lastOutputFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(initialPdfFile) {
        val f = initialPdfFile ?: return@LaunchedEffect
        if (f.exists()) {
            busyLabel = "LOADING PDF"
            val count = container.pdfEngine.getPageCount(f)
            previewBmp = container.pdfEngine.renderPage(f, 0, 1080)
            pageRows.clear()
            for (i in 0 until minOf(count, 40)) {
                val t = container.pdfEngine.renderPage(f, i, 280)
                pageRows.add(PdfPageRow(originalIndex = i, selected = true, thumb = t))
            }
            busyLabel = null
        }
    }

    val pickSinglePdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyLabel = "LOADING PDF"
            val copied = container.fileStore.copyUriToImport(uri, "pdf")
            pickedPdf = copied
            compressionResult = null
            lastOutputFile = null
            zoomScale = 1f
            offsetX = 0f
            offsetY = 0f
            if (copied != null) {
                val count = container.pdfEngine.getPageCount(copied)
                previewBmp = container.pdfEngine.renderPage(copied, 0, 1080)
                pageRows.clear()
                for (i in 0 until minOf(count, 40)) {
                    val t = container.pdfEngine.renderPage(copied, i, 280)
                    pageRows.add(PdfPageRow(originalIndex = i, selected = true, thumb = t))
                }
            }
            busyLabel = null
        }
    }

    val pickMergePdfs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            uris.forEach { uri ->
                container.fileStore.copyUriToImport(uri, "pdf")?.let { mergeFiles.add(it) }
            }
        }
    }

    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busyLabel = "CREATING PDF"
        scope.launch {
            val paths = uris.mapNotNull { container.fileStore.copyUriToImport(it, "jpg")?.absolutePath }
            if (paths.isNotEmpty()) {
                val out = container.fileStore.newExportFile("ImagesPDF", "pdf")
                runCatching {
                    container.pdfEngine.imagesToPdf(paths, emptyList(), out)
                }.onSuccess { pdf ->
                    val count = container.pdfEngine.getPageCount(pdf)
                    container.repository.registerPdf("Images PDF", pdf, count)
                    lastOutputFile = pdf
                    previewBmp = container.pdfEngine.renderPage(pdf, 0, 1080)
                    Toast.makeText(context, "Created ${pdf.name}", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
            busyLabel = null
        }
    }

    LaunchedEffect(compressionResult?.outputFile) {
        val out = compressionResult?.outputFile ?: return@LaunchedEffect
        previewBmp = container.pdfEngine.renderPage(out, 0, 1080)
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    Text("PDF TOOLS", style = G1Type.displayPage, color = colors.textPrimary)
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    PdfToolMode.entries.forEach { m ->
                        G1FilterChip(
                            label = m.label,
                            selected = mode == m,
                            onClick = {
                                mode = m
                                lastOutputFile = null
                            }
                        )
                    }
                }
            }

            when (mode) {
                PdfToolMode.TARGET_KB -> {
                    item {
                        TargetKbCompressorCard(
                            container = container,
                            onBusyChange = { busyLabel = it }
                        )
                    }
                }
                PdfToolMode.COMPRESS -> {
                    item {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                            Text("Compress PDF", style = G1Type.displayCard, color = colors.onCardPrimary)
                            Spacer(modifier = Modifier.height(G1Spacing.xs))
                            Text(
                                "Text stays selectable text. Only embedded images are optimized. Original is never overwritten.",
                                style = G1Type.caption,
                                color = colors.onCardPrimaryMuted
                            )
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            G1PillButton(
                                text = pickedPdf?.name ?: "Pick PDF file",
                                icon = Icons.Rounded.PictureAsPdf,
                                inverted = pickedPdf == null,
                                onClick = { pickSinglePdf.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                            ) {
                                CompressionMode.entries.forEach { cm ->
                                    G1FilterChip(
                                        label = cm.label,
                                        selected = compressionMode == cm,
                                        onClick = { compressionMode = cm }
                                    )
                                }
                            }
                            if (pickedPdf != null) {
                                Spacer(modifier = Modifier.height(G1Spacing.md))
                                G1PillButton(
                                    text = "Run ${compressionMode.label} compress",
                                    icon = Icons.Rounded.Compress,
                                    onClick = {
                                        val src = pickedPdf ?: return@G1PillButton
                                        busyLabel = "COMPRESSING (${compressionMode.label.uppercase()})"
                                        scope.launch {
                                            val out = container.fileStore.newExportFile(
                                                "${src.nameWithoutExtension}_${compressionMode.label.lowercase()}",
                                                "pdf"
                                            )
                                            val keepText = container.prefsStore.load().keepPdfText
                                            runCatching {
                                                container.pdfEngine.compressPdf(src, out, compressionMode, keepText)
                                            }.onSuccess { res ->
                                                compressionResult = res
                                                lastOutputFile = res.outputFile
                                                container.repository.registerPdf(res.outputFile.nameWithoutExtension, res.outputFile, res.pageCount)
                                            }.onFailure {
                                                Toast.makeText(context, "Compress failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                            }
                                            busyLabel = null
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    compressionResult?.let { res ->
                        item {
                            val saved = if (res.beforeBytes > 0) {
                                ((res.beforeBytes - res.afterBytes) * 100f / res.beforeBytes).toInt()
                            } else 0
                            G1BentoCard(inverted = true, contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                                Text("Before / After", style = G1Type.displayCard, color = colors.onCardInverted)
                                Spacer(modifier = Modifier.height(G1Spacing.sm))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("ORIGINAL", style = G1Type.monoLabel, color = colors.onCardInvertedMuted)
                                        Text(FileStore.formatBytes(res.beforeBytes), style = G1Type.displayCard, color = colors.onCardInverted)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("COMPRESSED", style = G1Type.monoLabel, color = colors.onCardInvertedMuted)
                                        Text(FileStore.formatBytes(res.afterBytes), style = G1Type.displayCard, color = colors.onCardInverted)
                                    }
                                }
                                Spacer(modifier = Modifier.height(G1Spacing.xs))
                                Text(
                                    text = "Saved $saved%  |  ${res.pageCount} pages  |  ${res.imagesReencoded} images re-encoded",
                                    style = G1Type.monoLabel,
                                    color = colors.onCardInvertedMuted
                                )
                            }
                        }
                    }

                    previewBmp?.let { bmp ->
                        item {
                            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPadding)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Zoom preview (pinch)", style = G1Type.label, color = colors.onCardPrimaryMuted)
                                    Text(
                                        text = "${String.format("%.1f", zoomScale)}x",
                                        style = G1Type.monoLabel,
                                        color = colors.onCardPrimary,
                                        modifier = Modifier.clickable {
                                            zoomScale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(G1Spacing.sm))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(340.dp)
                                        .clip(RoundedCornerShape(G1Radius.md))
                                        .background(Color.White)
                                        .pointerInput(Unit) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val next = (zoomScale * zoom).coerceIn(1f, 4f)
                                                zoomScale = next
                                                if (next > 1f) {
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
                                        contentDescription = "PDF preview",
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

                PdfToolMode.IMG_TO_PDF -> {
                    item {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                            Text("Images to PDF", style = G1Type.displayCard, color = colors.onCardPrimary)
                            Spacer(modifier = Modifier.height(G1Spacing.xs))
                            Text("Select up to 30 photos to build a clean watermark-free A4 PDF.", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            G1PillButton(
                                text = "Select images",
                                icon = Icons.Rounded.PictureAsPdf,
                                onClick = {
                                    pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                PdfToolMode.MERGE -> {
                    item {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                            Text("Merge PDFs", style = G1Type.displayCard, color = colors.onCardPrimary)
                            Spacer(modifier = Modifier.height(G1Spacing.xs))
                            Text("Add 2 or more PDFs. Order below becomes the merged page order.", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            G1PillButton(
                                text = "Add PDFs",
                                icon = Icons.AutoMirrored.Rounded.MergeType,
                                inverted = false,
                                onClick = { pickMergePdfs.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (mergeFiles.size >= 2) {
                                Spacer(modifier = Modifier.height(G1Spacing.sm))
                                G1PillButton(
                                    text = "Merge ${mergeFiles.size} files",
                                    onClick = {
                                        busyLabel = "MERGING PDFS"
                                        scope.launch {
                                            val out = container.fileStore.newExportFile("Merged", "pdf")
                                            runCatching {
                                                container.pdfEngine.mergePdfs(mergeFiles.toList(), out)
                                            }.onSuccess { pdf ->
                                                val count = container.pdfEngine.getPageCount(pdf)
                                                container.repository.registerPdf("Merged PDF", pdf, count)
                                                lastOutputFile = pdf
                                                Toast.makeText(context, "Merged ($count pages)", Toast.LENGTH_SHORT).show()
                                            }.onFailure {
                                                Toast.makeText(context, "Merge failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                            }
                                            busyLabel = null
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    itemsIndexed(mergeFiles) { idx, file ->
                        G1BentoCard(contentPadding = PaddingValues(horizontal = G1Spacing.md, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("${idx + 1}.", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                                Spacer(modifier = Modifier.width(G1Spacing.sm))
                                Text(file.name, style = G1Type.body, color = colors.onCardPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(32.dp).clickable(enabled = idx > 0) {
                                    val t = mergeFiles[idx - 1]; mergeFiles[idx - 1] = mergeFiles[idx]; mergeFiles[idx] = t
                                }.padding(6.dp))
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(32.dp).clickable(enabled = idx < mergeFiles.lastIndex) {
                                    val t = mergeFiles[idx + 1]; mergeFiles[idx + 1] = mergeFiles[idx]; mergeFiles[idx] = t
                                }.padding(6.dp))
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = AccentRed, modifier = Modifier.size(32.dp).clickable { mergeFiles.removeAt(idx) }.padding(6.dp))
                            }
                        }
                    }
                }

                PdfToolMode.SPLIT, PdfToolMode.REORDER -> {
                    item {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                            Text(
                                text = if (mode == PdfToolMode.SPLIT) "Split / Extract pages" else "Reorder pages",
                                style = G1Type.displayCard,
                                color = colors.onCardPrimary
                            )
                            Spacer(modifier = Modifier.height(G1Spacing.xs))
                            Text(
                                text = "Original file stays untouched. Outputs a new PDF copy.",
                                style = G1Type.caption,
                                color = colors.onCardPrimaryMuted
                            )
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            G1PillButton(
                                text = pickedPdf?.name ?: "Pick PDF file",
                                icon = if (mode == PdfToolMode.SPLIT) Icons.AutoMirrored.Rounded.CallSplit else Icons.Rounded.SwapVert,
                                inverted = pickedPdf == null,
                                onClick = { pickSinglePdf.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            val chosen = pageRows.filter { it.selected }
                            if (pickedPdf != null && chosen.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(G1Spacing.sm))
                                G1PillButton(
                                    text = "Save new PDF (${chosen.size} pages)",
                                    onClick = {
                                        val src = pickedPdf ?: return@G1PillButton
                                        busyLabel = "EXPORTING PAGES"
                                        scope.launch {
                                            val tag = if (mode == PdfToolMode.SPLIT) "extract" else "reordered"
                                            val out = container.fileStore.newExportFile("${src.nameWithoutExtension}_$tag", "pdf")
                                            runCatching {
                                                container.pdfEngine.extractAndReorderPdf(src, chosen.map { it.originalIndex }, emptyMap(), out)
                                            }.onSuccess { pdf ->
                                                val count = container.pdfEngine.getPageCount(pdf)
                                                container.repository.registerPdf(pdf.nameWithoutExtension, pdf, count)
                                                lastOutputFile = pdf
                                                Toast.makeText(context, "Saved ${pdf.name}", Toast.LENGTH_SHORT).show()
                                            }.onFailure {
                                                Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                            }
                                            busyLabel = null
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    itemsIndexed(pageRows) { idx, row ->
                        G1BentoCard(contentPadding = PaddingValues(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(checked = row.selected, onCheckedChange = { c -> pageRows[idx] = row.copy(selected = c) })
                                row.thumb?.let {
                                    Image(
                                        bitmap = it.asImageBitmap(),
                                        contentDescription = "Page ${row.originalIndex + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(width = 44.dp, height = 58.dp).clip(RoundedCornerShape(6.dp))
                                    )
                                    Spacer(modifier = Modifier.width(G1Spacing.sm))
                                }
                                Text("Page ${row.originalIndex + 1}", style = G1Type.bodyMedium, color = colors.onCardPrimary, modifier = Modifier.weight(1f))
                                if (mode == PdfToolMode.REORDER) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up", modifier = Modifier.size(32.dp).clickable(enabled = idx > 0) {
                                        val t = pageRows[idx - 1]; pageRows[idx - 1] = pageRows[idx]; pageRows[idx] = t
                                    }.padding(6.dp))
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down", modifier = Modifier.size(32.dp).clickable(enabled = idx < pageRows.lastIndex) {
                                        val t = pageRows[idx + 1]; pageRows[idx + 1] = pageRows[idx]; pageRows[idx] = t
                                    }.padding(6.dp))
                                }
                            }
                        }
                    }
                }
            }

            lastOutputFile?.let { out ->
                item {
                    G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                        Text("Output ready", style = G1Type.displayCard, color = colors.onCardPrimary)
                        Spacer(modifier = Modifier.height(G1Spacing.xs))
                        Text("${out.name}  |  ${FileStore.formatBytes(out.length())}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                        Spacer(modifier = Modifier.height(G1Spacing.md))
                        G1DottedDivider()
                        Spacer(modifier = Modifier.height(G1Spacing.md))
                        Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                            G1PillButton("Share", icon = Icons.Rounded.IosShare, onClick = {
                                container.fileStore.shareFile(out, "application/pdf")
                            }, modifier = Modifier.weight(1f))
                            G1PillButton("Downloads", icon = Icons.Rounded.SaveAlt, inverted = false, onClick = {
                                val ok = container.fileStore.saveToDownloads(out, out.name, "application/pdf")
                                Toast.makeText(context, if (ok) "Saved to Downloads/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
                            }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        val busy = busyLabel
        if (busy != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .padding(G1Spacing.xl),
                contentAlignment = Alignment.Center
            ) {
                G1LoadingState(label = busy)
            }
        }
    }
}
