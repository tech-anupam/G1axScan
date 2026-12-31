package dev.anupam.g1axscan.feature.pdf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

private data class PdfEditEntry(
    val id: String = UUID.randomUUID().toString(),
    val originalIndex: Int,
    val rotationDeg: Int = 0
)

@Composable
fun PdfViewerScreen(
    itemId: String,
    container: G1Container,
    onBack: () -> Unit,
    onOpenTools: (File) -> Unit,
    onSendTextToNote: (String, String) -> Unit,
    onSendTextToDoc: (String, String) -> Unit,
    onSendToAi: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var item by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var savingEdit by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var zoomMode by remember { mutableStateOf(false) }
    var activePage by remember { mutableIntStateOf(0) }
    var showJumpBar by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    var ocrText by remember { mutableStateOf<String?>(null) }
    var ocrBusy by remember { mutableStateOf(false) }

    val pageCache = remember { mutableStateMapOf<Int, Bitmap>() }
    val thumbCache = remember { mutableStateMapOf<Int, Bitmap>() }
    val editEntries = remember { mutableStateListOf<PdfEditEntry>() }
    var editDirty by remember { mutableStateOf(false) }

    val addImageToPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        val src = pdfFile ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        savingEdit = true
        scope.launch {
            val imgPaths = uris.mapNotNull { container.fileStore.copyUriToImport(it, "jpg")?.absolutePath }
            if (imgPaths.isNotEmpty()) {
                val imgPdf = container.fileStore.newExportFile("add_imgs", "pdf")
                val merged = container.fileStore.newExportFile("${item?.title ?: "PDF"}_plus", "pdf")
                runCatching {
                    container.pdfEngine.imagesToPdf(imgPaths, emptyList(), imgPdf)
                    container.pdfEngine.mergePdfs(listOf(src, imgPdf), merged)
                    imgPdf.delete()
                    val newCount = container.pdfEngine.getPageCount(merged)
                    pdfFile = merged
                    pageCount = newCount
                    pageCache.clear()
                    thumbCache.clear()
                    editEntries.clear()
                    for (i in 0 until newCount) editEntries.add(PdfEditEntry(originalIndex = i))
                    item?.let { cur ->
                        val updated = cur.copy(filePath = merged.absolutePath, pageCount = newCount, sizeBytes = merged.length())
                        container.repository.saveItem(updated)
                        item = updated
                    }
                    editDirty = false
                    Toast.makeText(context, "Added ${imgPaths.size} page(s)", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Add failed", Toast.LENGTH_SHORT).show()
                }
            }
            savingEdit = false
        }
    }

    LaunchedEffect(itemId) {
        loading = true
        val loaded = container.repository.getItem(itemId)
        item = loaded
        val file = loaded?.filePath?.let { File(it) }?.takeIf { it.exists() }
        pdfFile = file
        pageCache.clear()
        thumbCache.clear()
        val count = if (file != null) container.pdfEngine.getPageCount(file) else 0
        pageCount = count
        editEntries.clear()
        for (i in 0 until count) editEntries.add(PdfEditEntry(originalIndex = i))
        if (file != null && count > 0 && loaded.pageCount != count) {
            container.repository.saveItem(loaded.copy(pageCount = count, sizeBytes = file.length()))
        }
        loading = false
    }

    val visiblePage by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)) }
    }

    LaunchedEffect(visiblePage, zoomMode) {
        if (!zoomMode) activePage = visiblePage
    }

    LaunchedEffect(activePage, pdfFile, zoomMode) {
        val file = pdfFile ?: return@LaunchedEffect
        if (pageCount <= 0 || editMode) return@LaunchedEffect
        val targetWidth = if (zoomMode) 1680 else 1240
        if (!pageCache.containsKey(activePage)) {
            container.pdfEngine.renderPage(file, activePage, targetWidth)?.let { bmp ->
                if (pageCache.size > 10) {
                    val farthest = pageCache.keys.maxByOrNull { kotlin.math.abs(it - activePage) }
                    if (farthest != null && farthest != activePage) pageCache.remove(farthest)
                }
                pageCache[activePage] = bmp
            }
        }
    }

    fun commitPdfEdits(asNewCopy: Boolean) {
        val src = pdfFile ?: return
        if (editEntries.isEmpty()) {
            Toast.makeText(context, "Keep at least 1 page", Toast.LENGTH_SHORT).show()
            return
        }
        savingEdit = true
        showSaveDialog = false
        scope.launch {
            val baseName = item?.title ?: src.nameWithoutExtension
            val out = container.fileStore.newExportFile("${baseName}_edited", "pdf")
            val rotations = mutableMapOf<Int, Int>()
            editEntries.forEachIndexed { _, entry ->
                if (entry.rotationDeg != 0) rotations[entry.originalIndex] = entry.rotationDeg
            }
            runCatching {
                container.pdfEngine.extractAndReorderPdf(
                    inputFile = src,
                    pageIndicesZeroBased = editEntries.map { it.originalIndex },
                    rotationsDeg = rotations,
                    outFile = out
                )
            }.onSuccess { savedFile ->
                val newCount = container.pdfEngine.getPageCount(savedFile)
                if (asNewCopy) {
                    container.repository.registerPdf("$baseName (edited)", savedFile, newCount)
                    Toast.makeText(context, "Saved new copy ($newCount pages)", Toast.LENGTH_SHORT).show()
                } else {
                    pdfFile = savedFile
                    pageCount = newCount
                    pageCache.clear()
                    thumbCache.clear()
                    editEntries.clear()
                    for (i in 0 until newCount) editEntries.add(PdfEditEntry(originalIndex = i))
                    item?.let { cur ->
                        val updated = cur.copy(filePath = savedFile.absolutePath, pageCount = newCount, sizeBytes = savedFile.length())
                        container.repository.saveItem(updated)
                        item = updated
                    }
                    activePage = 0
                    Toast.makeText(context, "Updated PDF ($newCount pages)", Toast.LENGTH_SHORT).show()
                }
                editDirty = false
                editMode = false
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
            }
            savingEdit = false
        }
    }

    if (showSaveDialog) {
        Dialog(onDismissRequest = { showSaveDialog = false }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Save PDF changes", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text("${editEntries.size} page(s) in new order.", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1PillButton("Update this PDF", onClick = { commitPdfEdits(asNewCopy = false) }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                G1PillButton("Save as new copy", inverted = false, onClick = { commitPdfEdits(asNewCopy = true) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    ocrText?.let { initial ->
        var editable by remember(initial) { mutableStateOf(initial) }
        Dialog(onDismissRequest = { ocrText = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Page ${activePage + 1} text", style = G1Type.displayCard, color = colors.onCardPrimary)
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.onCardPrimaryMuted,
                        modifier = Modifier.size(22.dp).clickable { ocrText = null }
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                OutlinedTextField(
                    value = editable,
                    onValueChange = { editable = it },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)) {
                    G1PillButton("Copy", icon = Icons.Rounded.ContentCopy, onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("PDF Text", editable))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.weight(1f))
                    G1PillButton("Note", inverted = false, onClick = {
                        val title = "${item?.title ?: "PDF"} p${activePage + 1}"
                        ocrText = null
                        onSendTextToNote(title, editable)
                    }, modifier = Modifier.weight(0.75f))
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)) {
                    G1PillButton("Doc", inverted = false, onClick = {
                        val title = "${item?.title ?: "PDF"} p${activePage + 1}"
                        ocrText = null
                        onSendTextToDoc(title, editable)
                    }, modifier = Modifier.weight(1f))
                    G1PillButton("AI", icon = Icons.Rounded.AutoAwesome, inverted = false, onClick = {
                        ocrText = null
                        onSendToAi(editable)
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBottom)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.sm, vertical = G1Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item?.title ?: "PDF",
                        style = G1Type.title,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (editMode) "EDIT  |  ${editEntries.size} pages" else "$pageCount pages  |  ${FileStore.formatBytes(pdfFile?.length() ?: 0L)}",
                        style = G1Type.monoLabel,
                        color = if (editDirty) AccentRed else colors.textMuted,
                        maxLines = 1
                    )
                }
                pdfFile?.let { f ->
                    HeaderIconCircle(
                        icon = if (editMode) Icons.Rounded.Close else Icons.Rounded.Edit,
                        description = if (editMode) "Exit edit" else "Edit pages",
                        active = editMode
                    ) {
                        editMode = !editMode
                        if (editMode) {
                            zoomMode = false
                            showJumpBar = false
                        }
                    }
                    if (!editMode) {
                        HeaderIconCircle(Icons.Rounded.Tune, "PDF tools") { onOpenTools(f) }
                        HeaderIconCircle(Icons.Rounded.SaveAlt, "Save to Downloads") {
                            val base = (item?.title ?: f.nameWithoutExtension).replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().ifEmpty { "document" }
                            val ok = container.fileStore.saveToDownloads(f, "$base.pdf", "application/pdf")
                            Toast.makeText(context, if (ok) "Saved to Downloads/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
                        }
                        HeaderIconCircle(Icons.Rounded.IosShare, "Share PDF") {
                            container.fileStore.shareFile(f, "application/pdf")
                        }
                    } else if (editDirty) {
                        HeaderIconCircle(Icons.Rounded.Save, "Save changes", active = true) { showSaveDialog = true }
                    }
                }
            }

            when {
                loading || savingEdit -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        G1LoadingState(label = if (savingEdit) "SAVING PDF" else "OPENING PDF")
                    }
                }
                pdfFile == null || pageCount == 0 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(G1Spacing.screenMargin),
                        contentAlignment = Alignment.Center
                    ) {
                        G1EmptyState(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = "Cannot render PDF",
                            message = "The file may be missing, encrypted, or corrupted. Try importing it again.",
                            actionLabel = "Back",
                            onAction = onBack
                        )
                    }
                }
                editMode -> {
                    val file = pdfFile!!
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = G1Spacing.screenMargin,
                            end = G1Spacing.screenMargin,
                            top = G1Spacing.xs,
                            bottom = 110.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(G1Spacing.gridGap),
                        verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
                    ) {
                        itemsIndexed(editEntries, key = { _, e -> e.id }) { idx, entry ->
                            val thumb = thumbCache[entry.originalIndex]
                            LaunchedEffect(file, entry.originalIndex) {
                                if (!thumbCache.containsKey(entry.originalIndex)) {
                                    container.pdfEngine.renderPage(file, entry.originalIndex, 340)?.let {
                                        thumbCache[entry.originalIndex] = it
                                    }
                                }
                            }
                            G1BentoCard(contentPadding = PaddingValues(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.75f)
                                        .clip(RoundedCornerShape(G1Radius.sm))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    thumb?.let {
                                        Image(
                                            bitmap = it.asImageBitmap(),
                                            contentDescription = "Page ${idx + 1}",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer(rotationZ = entry.rotationDeg.toFloat())
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xCC0E0E10),
                                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                    ) {
                                        Text(
                                            "${idx + 1}",
                                            style = G1Type.monoLabel,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Move earlier",
                                        tint = if (idx > 0) colors.onCardPrimary else colors.onCardPrimaryMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(26.dp).clickable(enabled = idx > 0) {
                                            val t = editEntries[idx - 1]
                                            editEntries[idx - 1] = editEntries[idx]
                                            editEntries[idx] = t
                                            editDirty = true
                                        }
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.RotateRight,
                                        contentDescription = "Rotate 90",
                                        tint = colors.onCardPrimary,
                                        modifier = Modifier.size(22.dp).clickable {
                                            editEntries[idx] = entry.copy(rotationDeg = (entry.rotationDeg + 90) % 360)
                                            editDirty = true
                                        }
                                    )
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete page",
                                        tint = AccentRed,
                                        modifier = Modifier.size(22.dp).clickable(enabled = editEntries.size > 1) {
                                            editEntries.removeAt(idx)
                                            editDirty = true
                                        }
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Move later",
                                        tint = if (idx < editEntries.lastIndex) colors.onCardPrimary else colors.onCardPrimaryMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(26.dp).clickable(enabled = idx < editEntries.lastIndex) {
                                            val t = editEntries[idx + 1]
                                            editEntries[idx + 1] = editEntries[idx]
                                            editEntries[idx] = t
                                            editDirty = true
                                        }
                                    )
                                }
                            }
                        }
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.75f)
                                    .clip(RoundedCornerShape(G1Radius.card))
                                    .clickable {
                                        addImageToPdf.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                shape = RoundedCornerShape(G1Radius.card),
                                color = colors.cardPrimary,
                                border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add image pages", tint = colors.onCardPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Add pages", style = G1Type.label, color = colors.onCardPrimaryMuted)
                                }
                            }
                        }
                    }
                }
                zoomMode -> {
                    val bmp = pageCache[activePage]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = G1Spacing.screenMargin, vertical = G1Spacing.xs)
                            .clip(RoundedCornerShape(G1Radius.md))
                            .background(Color(0xFF141416))
                            .pointerInput(activePage) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoomScale > 1.15f) {
                                            zoomScale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            zoomScale = 2.4f
                                        }
                                    }
                                )
                            }
                            .pointerInput(activePage) {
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
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF page ${activePage + 1}",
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
                        } else {
                            G1LoadingState(label = "PAGE ${activePage + 1}")
                        }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clickable {
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                },
                            shape = RoundedCornerShape(G1Radius.pill),
                            color = Color(0xCC0D0D0F)
                        ) {
                            Text(
                                text = "${String.format(Locale.ENGLISH, "%.1f", zoomScale)}x",
                                style = G1Type.monoLabel,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                else -> {
                    val file = pdfFile!!
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = G1Spacing.screenMargin,
                            end = G1Spacing.screenMargin,
                            top = G1Spacing.xs,
                            bottom = 120.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
                    ) {
                        items(pageCount, key = { it }) { pageIdx ->
                            PdfPageCard(
                                pdfFile = file,
                                pageIndex = pageIdx,
                                pageCount = pageCount,
                                cached = pageCache[pageIdx],
                                container = container,
                                onRendered = { bmp ->
                                    if (pageCache.size > 10) {
                                        val farthest = pageCache.keys.maxByOrNull { kotlin.math.abs(it - pageIdx) }
                                        if (farthest != null && farthest != pageIdx) pageCache.remove(farthest)
                                    }
                                    pageCache[pageIdx] = bmp
                                },
                                onTapZoom = {
                                    activePage = pageIdx
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                    zoomMode = true
                                }
                            )
                        }
                    }
                }
            }
        }

        if (pdfFile != null && pageCount > 0 && !editMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin, vertical = G1Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (showJumpBar) {
                    val file = pdfFile!!
                    G1BentoCard(contentPadding = PaddingValues(G1Spacing.sm)) {
                        Text(
                            text = "Jump to page ${activePage + 1} / $pageCount",
                            style = G1Type.monoLabel,
                            color = colors.onCardPrimaryMuted
                        )
                        if (pageCount > 1) {
                            Slider(
                                value = activePage.toFloat(),
                                onValueChange = { next ->
                                    val idx = next.toInt().coerceIn(0, pageCount - 1)
                                    activePage = idx
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                    if (!zoomMode) scope.launch { listState.scrollToItem(idx) }
                                },
                                valueRange = 0f..(pageCount - 1).toFloat(),
                                colors = SliderDefaults.colors(thumbColor = AccentRed, activeTrackColor = colors.onCardPrimary)
                            )
                        }
                        G1DottedDivider()
                        Spacer(modifier = Modifier.height(G1Spacing.xs))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(minOf(pageCount, 30)) { idx ->
                                val thumb = thumbCache[idx]
                                LaunchedEffect(file, idx) {
                                    if (!thumbCache.containsKey(idx)) {
                                        container.pdfEngine.renderPage(file, idx, 180)?.let { thumbCache[idx] = it }
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 58.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            activePage = idx
                                            zoomScale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                            if (!zoomMode) scope.launch { listState.scrollToItem(idx) }
                                        },
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(
                                        if (idx == activePage) 2.dp else 1.dp,
                                        if (idx == activePage) AccentRed else colors.hairlineOnPrimary
                                    ),
                                    color = Color.White
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        thumb?.let {
                                            Image(
                                                bitmap = it.asImageBitmap(),
                                                contentDescription = "Page ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Text(
                                            text = "${idx + 1}",
                                            style = G1Type.monoLabel,
                                            color = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .background(Color(0xAA000000))
                                                .padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(G1Radius.pill),
                    color = colors.cardInverted,
                    contentColor = colors.onCardInverted,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, colors.hairlineOnInverted)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous page",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = activePage > 0) {
                                    val prev = activePage - 1
                                    activePage = prev
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                    if (!zoomMode) scope.launch { listState.animateScrollToItem(prev) }
                                }
                                .padding(6.dp)
                        )
                        Text(
                            text = "${activePage + 1} / $pageCount",
                            style = G1Type.monoLabel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(G1Radius.pill))
                                .clickable { showJumpBar = !showJumpBar }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next page",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = activePage < pageCount - 1) {
                                    val next = activePage + 1
                                    activePage = next
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                    if (!zoomMode) scope.launch { listState.animateScrollToItem(next) }
                                }
                                .padding(6.dp)
                        )
                        G1FilterChip(
                            label = if (zoomMode) "Scroll" else "Zoom",
                            selected = zoomMode,
                            onClick = {
                                zoomMode = !zoomMode
                                zoomScale = 1f
                                offsetX = 0f
                                offsetY = 0f
                                if (!zoomMode) scope.launch { listState.scrollToItem(activePage) }
                            }
                        )
                        Surface(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(G1Radius.pill))
                                .clickable(enabled = !ocrBusy) {
                                    val file = pdfFile ?: return@clickable
                                    ocrBusy = true
                                    scope.launch {
                                        val bmp = container.pdfEngine.renderPage(file, activePage, 2000)
                                        val tmp = container.fileStore.newScanFile("pdf_ocr", "jpg")
                                        val text = if (bmp != null) {
                                            runCatching {
                                                tmp.outputStream().use { out ->
                                                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                                                }
                                                bmp.recycle()
                                                val hindi = container.prefsStore.load().hindiOcrEnabled
                                                container.ocrEngine.extractWithBoxes(tmp.absolutePath, hindi, 0, highPrecision = true).fullText
                                            }.getOrDefault("")
                                        } else ""
                                        tmp.delete()
                                        ocrBusy = false
                                        if (text.isBlank()) {
                                            Toast.makeText(context, "No text detected on page", Toast.LENGTH_SHORT).show()
                                        } else {
                                            ocrText = text
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(G1Radius.pill),
                            color = colors.cardPrimary,
                            contentColor = colors.onCardPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = "Extract text", modifier = Modifier.size(16.dp))
                                Text(if (ocrBusy) "..." else "OCR", style = G1Type.monoLabel)
                            }
                        }
                    }
                }
            }
        } else if (editMode && editDirty) {
            G1PillButton(
                text = "Save edited PDF (${editEntries.size} pages)",
                icon = Icons.Rounded.Save,
                onClick = { showSaveDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin, vertical = G1Spacing.md)
            )
        }
    }
}

@Composable
private fun PdfPageCard(
    pdfFile: File,
    pageIndex: Int,
    pageCount: Int,
    cached: Bitmap?,
    container: G1Container,
    onRendered: (Bitmap) -> Unit,
    onTapZoom: () -> Unit
) {
    val colors = G1Theme.colors
    var bmp by remember(pdfFile, pageIndex) { mutableStateOf(cached) }
    LaunchedEffect(pdfFile, pageIndex, cached) {
        if (cached != null) bmp = cached else {
            val rendered = container.pdfEngine.renderPage(pdfFile, pageIndex, 1240)
            if (rendered != null) {
                bmp = rendered
                onRendered(rendered)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(G1Radius.md))
                .clickable(onClick = onTapZoom),
            shape = RoundedCornerShape(G1Radius.md),
            color = Color.White,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary),
            shadowElevation = 2.dp
        ) {
            val current = bmp
            if (current != null) {
                val ratio = (current.width.toFloat() / current.height.toFloat()).coerceIn(0.55f, 1.8f)
                Image(
                    bitmap = current.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(ratio)
                )
            } else {
                Box(modifier = Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
                    G1LoadingState(label = "PAGE ${pageIndex + 1}")
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PAGE ${pageIndex + 1} OF $pageCount", style = G1Type.monoLabel, color = colors.textMuted)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clickable(onClick = onTapZoom)
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom page", tint = colors.textMuted, modifier = Modifier.size(14.dp))
                Text("Tap to zoom", style = G1Type.monoLabel, color = colors.textMuted)
            }
        }
    }
}

@Composable
private fun HeaderIconCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    Surface(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) colors.cardInverted else colors.cardPrimary,
        contentColor = if (active) colors.onCardInverted else colors.onCardPrimary,
        border = BorderStroke(1.dp, if (active) colors.hairlineOnInverted else colors.hairlineOnPrimary)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(17.dp))
        }
    }
}
