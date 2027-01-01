package dev.anupam.g1axscan.feature.scan

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.ScanPageEntity
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1RenameDialog
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.OcrWord
import dev.anupam.g1axscan.core.engine.ScanFilter
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanViewerScreen(
    itemId: String,
    container: G1Container,
    onBack: () -> Unit,
    onSendTextToNote: (String, String) -> Unit,
    onSendTextToDoc: (String, String) -> Unit,
    onSendImagesToAi: (List<String>, String) -> Unit,
    initialOpenFilters: Boolean = false,
    onAddFromCamera: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    var item by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    val pages by container.repository.observePages(itemId).collectAsState(initial = emptyList())
    var selectedIdx by remember { mutableIntStateOf(0) }
    var gridMode by remember { mutableStateOf(false) }
    val selectedPageIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var showFilterDrawer by remember { mutableStateOf(initialOpenFilters) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSignature by remember { mutableStateOf(false) }
    var showWatermark by remember { mutableStateOf(false) }
    var showAddChoice by remember { mutableStateOf(false) }
    var croppingPage by remember { mutableStateOf<ScanPageEntity?>(null) }
    var compareOriginal by remember { mutableStateOf(false) }
    var applyToAll by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf<String?>(null) }
    var ocrOutput by remember { mutableStateOf("") }
    var lensMode by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var ocrWords by remember { mutableStateOf<List<OcrWord>>(emptyList()) }
    val selectedWordIndices = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    var imageBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFilter by remember { mutableStateOf(ScanFilter.ENHANCE) }
    var filterStrength by remember { mutableFloatStateOf(ImageEnhancer.DEFAULT_STRENGTH.toFloat()) }

    LaunchedEffect(itemId) {
        item = container.repository.getItem(itemId)
    }

    val safeIndex = selectedIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val activePage = pages.getOrNull(safeIndex)
    val filterThumbs = remember(activePage?.originalPath) { mutableStateOf<Map<ScanFilter, Bitmap>>(emptyMap()) }

    LaunchedEffect(activePage?.originalPath, activePage?.rotationDeg, showFilterDrawer) {
        if (!showFilterDrawer) return@LaunchedEffect
        val srcPath = activePage?.originalPath ?: return@LaunchedEffect
        val rot = activePage.rotationDeg
        val generated = withContext(Dispatchers.Default) {
            val base = ImageEnhancer.decodeNormalized(srcPath, 260) ?: return@withContext emptyMap()
            val tiny = if (rot % 360 == 0) base else {
                val m = android.graphics.Matrix().apply { postRotate((rot % 360).toFloat()) }
                Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true).also {
                    if (it != base) base.recycle()
                }
            }
            val map = linkedMapOf<ScanFilter, Bitmap>()
            ScanFilter.entries.forEach { f ->
                map[f] = ImageEnhancer.applyFilter(tiny, f, ImageEnhancer.DEFAULT_STRENGTH)
            }
            tiny.recycle()
            map
        }
        filterThumbs.value = generated
    }

    LaunchedEffect(activePage?.originalPath, activePage?.rotationDeg, selectedFilter, filterStrength, showFilterDrawer, compareOriginal) {
        if (!showFilterDrawer || compareOriginal) return@LaunchedEffect
        val target = activePage ?: return@LaunchedEffect
        val appliedName = runCatching { ScanFilter.valueOf(target.filterName) }.getOrDefault(ScanFilter.ORIGINAL)
        if (selectedFilter == appliedName && filterStrength.toInt() == target.filterStrength) {
            previewBmp = withContext(Dispatchers.Default) {
                ImageEnhancer.decodeNormalized(target.processedPath, 1600)
            }
            return@LaunchedEffect
        }
        val live = withContext(Dispatchers.Default) {
            val base = ImageEnhancer.decodeNormalized(target.originalPath, 1100) ?: return@withContext null
            val rotated = if (target.rotationDeg % 360 == 0) base else {
                val m = android.graphics.Matrix().apply { postRotate((target.rotationDeg % 360).toFloat()) }
                Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true).also {
                    if (it != base) base.recycle()
                }
            }
            val out = ImageEnhancer.applyFilter(rotated, selectedFilter, filterStrength.toInt())
            if (out != rotated) rotated.recycle()
            out
        }
        if (live != null) previewBmp = live
    }

    // Reset filter/zoom/OCR state ONLY when switching pages or saving a new processed image.
    LaunchedEffect(activePage?.id, activePage?.processedPath, activePage?.originalPath) {
        val target = activePage ?: return@LaunchedEffect
        selectedFilter = runCatching { ScanFilter.valueOf(target.filterName) }.getOrDefault(ScanFilter.ENHANCE)
        filterStrength = target.filterStrength.toFloat()
        compareOriginal = false
        selectedWordIndices.clear()
        ocrWords = emptyList()
        zoomScale = 1f
        panX = 0f
        panY = 0f
    }

    // Swap preview bitmap for Compare toggle without wiping selected filter, strength, zoom, or OCR.
    LaunchedEffect(activePage?.id, activePage?.processedPath, activePage?.originalPath, activePage?.rotationDeg, compareOriginal) {
        val target = activePage ?: return@LaunchedEffect
        if (!compareOriginal && showFilterDrawer) {
            val appliedName = runCatching { ScanFilter.valueOf(target.filterName) }.getOrDefault(ScanFilter.ORIGINAL)
            if (selectedFilter != appliedName || filterStrength.toInt() != target.filterStrength) {
                return@LaunchedEffect
            }
        }
        previewBmp = withContext(Dispatchers.Default) {
            val path = if (compareOriginal) target.originalPath else target.processedPath
            val base = ImageEnhancer.decodeNormalized(path, 1600) ?: return@withContext null
            // processedPath already has rotationDeg baked in; rotate originalPath to match when comparing.
            if (compareOriginal && target.rotationDeg % 360 != 0) {
                val m = android.graphics.Matrix().apply { postRotate((target.rotationDeg % 360).toFloat()) }
                Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true).also {
                    if (it != base) base.recycle()
                }
            } else {
                base
            }
        }
    }

    LaunchedEffect(lensMode, activePage?.id, activePage?.processedPath, activePage?.originalPath, activePage?.rotationDeg) {
        if (!lensMode) {
            selectedWordIndices.clear()
            return@LaunchedEffect
        }
        val target = activePage ?: return@LaunchedEffect
        if (ocrWords.isNotEmpty()) return@LaunchedEffect
        busyLabel = "FINDING TEXT"
        runCatching {
            val includeHi = container.prefsStore.load().hindiOcrEnabled
            val useProcessed = File(target.processedPath).exists() &&
                target.filterName != ScanFilter.BW.name &&
                target.filterName != ScanFilter.INVERT.name
            // processedPath already has rotationDeg baked in; never double-rotate it.
            val primaryPath = if (useProcessed) target.processedPath else target.originalPath
            val primaryRot = if (useProcessed) 0 else target.rotationDeg
            val fallbackPath = if (useProcessed) target.originalPath else target.processedPath
            val fallbackRot = if (useProcessed) target.rotationDeg else 0
            container.ocrEngine.extractWithBoxes(
                imagePath = primaryPath,
                includeHindi = includeHi,
                rotationDeg = primaryRot,
                highPrecision = true,
                fallbackPath = fallbackPath,
                fallbackRotationDeg = fallbackRot
            )
        }.onSuccess { res ->
            ocrWords = res.words
            ocrOutput = res.fullText
            if (res.words.isNotEmpty()) {
                val updated = pages.map { if (it.id == target.id) it.copy(ocrText = res.fullText) else it }
                container.repository.updateScanPages(itemId, updated)
            } else {
                Toast.makeText(context, "No text found on this page", Toast.LENGTH_SHORT).show()
                lensMode = false
            }
        }.onFailure { err ->
            Toast.makeText(context, err.message ?: "OCR failed", Toast.LENGTH_SHORT).show()
            lensMode = false
        }
        busyLabel = null
    }

    val addImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busyLabel = "ADDING PAGES"
        scope.launch {
            val existing = pages.toMutableList()
            uris.forEach { uri ->
                val imp = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEach
                val enh = container.fileStore.newScanFile("enh", "jpg")
                runCatching {
                    ImageEnhancer.applyFilterToFile(imp.absolutePath, enh, ScanFilter.ENHANCE, 68, 0)
                }.onSuccess { out ->
                    existing.add(
                        ScanPageEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = itemId,
                            orderIndex = existing.size,
                            originalPath = imp.absolutePath,
                            processedPath = out.absolutePath,
                            filterName = ScanFilter.ENHANCE.name,
                            filterStrength = 68
                        )
                    )
                }
            }
            container.repository.updateScanPages(itemId, existing)
            busyLabel = null
        }
    }

    val cropTarget = croppingPage
    if (cropTarget != null) {
        val outFile = container.fileStore.newScanFile("crop", "jpg")
        CropScreen(
            imagePath = cropTarget.originalPath,
            initialRotation = cropTarget.rotationDeg,
            destFile = outFile,
            onCancel = { croppingPage = null },
            onCropped = { croppedFile, newRot ->
                croppingPage = null
                busyLabel = "APPLYING FILTER"
                scope.launch {
                    val filtered = container.fileStore.newScanFile("enh", "jpg")
                    val f = runCatching { ScanFilter.valueOf(cropTarget.filterName) }.getOrDefault(ScanFilter.ENHANCE)
                    runCatching {
                        ImageEnhancer.applyFilterToFile(croppedFile.absolutePath, filtered, f, cropTarget.filterStrength, newRot)
                    }.onSuccess {
                        val updated = pages.map { p ->
                            if (p.id == cropTarget.id) p.copy(
                                originalPath = croppedFile.absolutePath,
                                processedPath = filtered.absolutePath,
                                rotationDeg = newRot
                            ) else p
                        }
                        container.repository.updateScanPages(itemId, updated)
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Filter failed", Toast.LENGTH_SHORT).show()
                    }
                    busyLabel = null
                }
            }
        )
        return
    }

    if (showSignature && activePage != null) {
        SignatureDialog(
            pagePreviewPath = activePage.processedPath,
            fileStore = container.fileStore,
            onDismiss = { showSignature = false },
            onApply = { placement ->
                showSignature = false
                busyLabel = "STAMPING SIGNATURE"
                scope.launch {
                    val out = container.fileStore.newScanFile("sig", "jpg")
                    ImageEnhancer.stampSignature(
                        sourcePath = activePage.processedPath,
                        destFile = out,
                        signatureBitmap = placement.bitmap,
                        dateLabel = placement.dateLabel,
                        centerXFrac = placement.centerXFrac,
                        centerYFrac = placement.centerYFrac,
                        widthFrac = placement.widthFrac,
                        rotationDeg = placement.rotationDeg
                    )
                    placement.bitmap.recycle()
                    val updated = pages.map { if (it.id == activePage.id) it.copy(processedPath = out.absolutePath) else it }
                    container.repository.updateScanPages(itemId, updated)
                    busyLabel = null
                }
            }
        )
    }

    if (showWatermark && activePage != null) {
        WatermarkDialog(
            fileStore = container.fileStore,
            onDismiss = { showWatermark = false },
            onApply = { opts ->
                showWatermark = false
                busyLabel = "ADDING WATERMARK"
                scope.launch {
                    val out = container.fileStore.newScanFile("wm", "jpg")
                    ImageEnhancer.stampWatermark(
                        sourcePath = activePage.processedPath,
                        destFile = out,
                        text = opts.text,
                        alphaPercent = opts.alphaPercent,
                        watermarkImagePath = opts.imagePath,
                        scalePercent = opts.scalePercent,
                        layoutMode = opts.layoutMode
                    )
                    val updated = pages.map { if (it.id == activePage.id) it.copy(processedPath = out.absolutePath) else it }
                    container.repository.updateScanPages(itemId, updated)
                    busyLabel = null
                }
            }
        )
    }

    if (showAddChoice) {
        Dialog(onDismissRequest = { showAddChoice = false }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Add pages", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    if (onAddFromCamera != null) {
                        G1PillButton("Camera", onClick = {
                            showAddChoice = false
                            onAddFromCamera(itemId)
                        }, modifier = Modifier.weight(1f))
                    }
                    G1PillButton("Gallery", inverted = onAddFromCamera == null, onClick = {
                        showAddChoice = false
                        addImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (showRenameDialog && item != null) {
        G1RenameDialog(
            title = "Rename scan",
            initialValue = item!!.title,
            placeholder = "Enter name",
            onDismiss = { showRenameDialog = false },
            onSave = { name ->
                val updated = item!!.copy(title = name)
                item = updated
                scope.launch { container.repository.saveItem(updated) }
                showRenameDialog = false
            }
        )
    }

    if (showOcrSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOcrSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardPrimary,
            contentColor = colors.onCardPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin)
                    .padding(bottom = G1Spacing.xl)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.md)
            ) {
                Text("OCR Text (EN / HI)", style = G1Type.displayCard, color = colors.onCardPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton(
                        text = "This page",
                        inverted = false,
                        onClick = {
                            val target = activePage ?: return@G1PillButton
                            busyLabel = "READING TEXT"
                            scope.launch {
                                val includeHi = container.prefsStore.load().hindiOcrEnabled
                                val ocrSrc = if (File(target.originalPath).exists()) target.originalPath else target.processedPath
                                val txt = runCatching { container.ocrEngine.extractText(ocrSrc, includeHi, target.rotationDeg) }
                                    .getOrElse { "OCR error: ${it.message}" }
                                ocrOutput = txt
                                val updated = pages.map { if (it.id == target.id) it.copy(ocrText = txt) else it }
                                container.repository.updateScanPages(itemId, updated)
                                busyLabel = null
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    G1PillButton(
                        text = "All pages",
                        inverted = true,
                        onClick = {
                            busyLabel = "READING ALL PAGES"
                            scope.launch {
                                val includeHi = container.prefsStore.load().hindiOcrEnabled
                                val updated = pages.map { p ->
                                    val ocrSrc = if (File(p.originalPath).exists()) p.originalPath else p.processedPath
                                    val txt = runCatching { container.ocrEngine.extractText(ocrSrc, includeHi, p.rotationDeg) }.getOrDefault("")
                                    p.copy(ocrText = txt)
                                }
                                ocrOutput = updated.map { it.ocrText.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
                                container.repository.updateScanPages(itemId, updated)
                                busyLabel = null
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (ocrOutput.isNotEmpty()) {
                    OutlinedTextField(
                        value = ocrOutput,
                        onValueChange = { ocrOutput = it },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SheetActionTile(Icons.Rounded.ContentCopy, "Copy") {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("OCR", ocrOutput))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        }
                        SheetActionTile(Icons.Rounded.Edit, "Note") {
                            showOcrSheet = false
                            onSendTextToNote(item?.title ?: "OCR Note", ocrOutput)
                        }
                        SheetActionTile(Icons.Rounded.PictureAsPdf, "Doc") {
                            showOcrSheet = false
                            onSendTextToDoc(item?.title ?: "OCR Doc", ocrOutput)
                        }
                        SheetActionTile(Icons.Rounded.AutoAwesome, "AI") {
                            showOcrSheet = false
                            onSendImagesToAi(pages.take(4).map { it.processedPath }, ocrOutput)
                        }
                    }
                } else {
                    Text(
                        text = "Extract English and Hindi Devanagari offline directly on your phone.",
                        style = G1Type.body,
                        color = colors.onCardPrimaryMuted
                    )
                }
            }
        }
    }

    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            containerColor = colors.cardPrimary,
            contentColor = colors.onCardPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin)
                    .padding(bottom = G1Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                Text("Export (no watermark)", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                ExportRow(Icons.Rounded.IosShare, "Share PDF") {
                    showExportSheet = false
                    busyLabel = "BUILDING PDF"
                    scope.launch {
                        runCatching {
                            val out = container.fileStore.newExportFile(item?.title ?: "scan", "pdf")
                            container.pdfEngine.imagesToPdf(
                                pages.map { it.processedPath },
                                pages.map { it.ocrText },
                                out
                            )
                            out
                        }.onSuccess { out ->
                            busyLabel = null
                            container.fileStore.shareFile(out, "application/pdf")
                        }.onFailure { err ->
                            busyLabel = null
                            Toast.makeText(context, err.message ?: "PDF export failed", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                ExportRow(Icons.Rounded.SaveAlt, "Save PDF to Downloads") {
                    showExportSheet = false
                    busyLabel = "SAVING PDF"
                    scope.launch {
                        val title = item?.title ?: "G1axScan"
                        val out = container.fileStore.newExportFile(title, "pdf")
                        container.pdfEngine.imagesToPdf(
                            pages.map { it.processedPath },
                            pages.map { it.ocrText },
                            out
                        )
                        val ok = container.fileStore.saveToDownloads(out, "$title.pdf", "application/pdf")
                        busyLabel = null
                        Toast.makeText(context, if (ok) "Saved to Downloads/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
                    }
                }
                ExportRow(Icons.Rounded.SaveAlt, "Save page image to Gallery") {
                    showExportSheet = false
                    val page = activePage ?: return@ExportRow
                    val title = "${item?.title ?: "scan"}_p${safeIndex + 1}.jpg"
                    val ok = container.fileStore.saveImageToGallery(File(page.processedPath), title)
                    Toast.makeText(context, if (ok) "Saved to Pictures/G1axScan" else "Save failed", Toast.LENGTH_SHORT).show()
                }
                ExportRow(Icons.Rounded.IosShare, "Share current image") {
                    showExportSheet = false
                    val page = activePage ?: return@ExportRow
                    container.fileStore.shareFile(File(page.processedPath), "image/jpeg")
                }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = colors.cardPrimary,
            contentColor = colors.onCardPrimary,
            shape = RoundedCornerShape(topStart = G1Radius.cardLarge, topEnd = G1Radius.cardLarge)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin)
                    .padding(bottom = G1Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.md)
            ) {
                Text("Page & doc tools", style = G1Type.displayCard, color = colors.onCardPrimary)
                G1DottedDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ToolGridCircle(Icons.Rounded.Edit, "Rename", Modifier.weight(1f)) {
                        showMoreSheet = false
                        showRenameDialog = true
                    }
                    ToolGridCircle(Icons.Rounded.Add, "Add pages", Modifier.weight(1f)) {
                        showMoreSheet = false
                        showAddChoice = true
                    }
                    ToolGridCircle(Icons.Rounded.TextFields, "Text Lens", Modifier.weight(1f)) {
                        showMoreSheet = false
                        lensMode = !lensMode
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ToolGridCircle(Icons.Rounded.Crop, "Crop", Modifier.weight(1f)) {
                        showMoreSheet = false
                        croppingPage = activePage
                    }
                    ToolGridCircle(Icons.Rounded.Draw, "Signature", Modifier.weight(1f)) {
                        showMoreSheet = false
                        showSignature = true
                    }
                    ToolGridCircle(Icons.Rounded.WaterDrop, "Watermark", Modifier.weight(1f)) {
                        showMoreSheet = false
                        showWatermark = true
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ToolGridCircle(Icons.Rounded.AutoAwesome, "AI Helper", Modifier.weight(1f)) {
                        showMoreSheet = false
                        onSendImagesToAi(pages.take(4).map { it.processedPath }, pages.joinToString("\n") { it.ocrText })
                    }
                    ToolGridCircle(Icons.Rounded.IosShare, "Export PDF", Modifier.weight(1f)) {
                        showMoreSheet = false
                        showExportSheet = true
                    }
                    ToolGridCircle(Icons.Rounded.Delete, "Delete", Modifier.weight(1f), tint = AccentRed) {
                        showMoreSheet = false
                        val target = item ?: return@ToolGridCircle
                        scope.launch {
                            container.repository.deleteItem(target)
                            onBack()
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvasBottom)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.sm, vertical = G1Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showRenameDialog = true }
                ) {
                    Text(
                        text = item?.title ?: "Scan",
                        style = G1Type.title,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (pages.isEmpty()) "0 pages" else "Page ${safeIndex + 1} of ${pages.size}",
                        style = G1Type.monoLabel,
                        color = colors.textMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable { gridMode = !gridMode },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (gridMode) Icons.Rounded.ViewDay else Icons.Rounded.GridView,
                        contentDescription = "Toggle grid",
                        tint = colors.textPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable { showMoreSheet = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More tools", tint = colors.textPrimary)
                }
            }

            if (gridMode) {
                if (selectedPageIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = G1Spacing.screenMargin, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Cancel selection",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(22.dp).clickable { selectedPageIds.clear() }
                            )
                            Text("${selectedPageIds.size} selected", style = G1Type.title, color = colors.textPrimary)
                        }
                        G1PillButton(
                            text = "Delete (${selectedPageIds.size})",
                            inverted = true,
                            onClick = {
                                val remaining = pages.filter { it.id !in selectedPageIds }
                                selectedPageIds.clear()
                                scope.launch { container.repository.updateScanPages(itemId, remaining) }
                            }
                        )
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(G1Spacing.screenMargin),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.gridGap),
                    verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
                ) {
                    itemsIndexed(pages, key = { _, p -> p.id }) { index, page ->
                        val isPageSelected = page.id in selectedPageIds
                        PageGridTile(
                            page = page,
                            index = index,
                            total = pages.size,
                            selected = isPageSelected,
                            onSelect = {
                                if (selectedPageIds.isNotEmpty()) {
                                    if (isPageSelected) selectedPageIds.remove(page.id) else selectedPageIds.add(page.id)
                                } else {
                                    selectedIdx = index
                                    gridMode = false
                                }
                            },
                            onLongSelect = {
                                if (isPageSelected) selectedPageIds.remove(page.id) else selectedPageIds.add(page.id)
                            },
                            onMoveLeft = {
                                if (index > 0) {
                                    val list = pages.toMutableList()
                                    val tmp = list[index - 1]
                                    list[index - 1] = list[index]
                                    list[index] = tmp
                                    scope.launch { container.repository.updateScanPages(itemId, list) }
                                }
                            },
                            onMoveRight = {
                                if (index < pages.lastIndex) {
                                    val list = pages.toMutableList()
                                    val tmp = list[index + 1]
                                    list[index + 1] = list[index]
                                    list[index] = tmp
                                    scope.launch { container.repository.updateScanPages(itemId, list) }
                                }
                            },
                            onDelete = {
                                val list = pages.toMutableList().apply { removeAt(index) }
                                scope.launch { container.repository.updateScanPages(itemId, list) }
                            }
                        )
                    }
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(G1Radius.card))
                                .clickable {
                                    showAddChoice = true
                                },
                            shape = RoundedCornerShape(G1Radius.card),
                            color = colors.cardPrimary,
                            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add pages", tint = colors.onCardPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Add page", style = G1Type.label, color = colors.onCardPrimaryMuted)
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(G1Spacing.md)
                        .clip(RoundedCornerShape(G1Radius.md))
                        .onSizeChanged { imageBoxSize = it }
                        .pointerInput(activePage?.id, lensMode) {
                            if (!lensMode) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoomScale > 1.15f) {
                                            zoomScale = 1f
                                            panX = 0f
                                            panY = 0f
                                        } else {
                                            zoomScale = 2.5f
                                        }
                                    }
                                )
                            }
                        }
                        .pointerInput(activePage?.id, lensMode, imageBoxSize) {
                            if (!lensMode) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val next = (zoomScale * zoom).coerceIn(1f, 5f)
                                    zoomScale = next
                                    if (next > 1.01f) {
                                        val maxX = imageBoxSize.width * (next - 1f) / 2f
                                        val maxY = imageBoxSize.height * (next - 1f) / 2f
                                        panX = (panX + pan.x).coerceIn(-maxX, maxX)
                                        panY = (panY + pan.y).coerceIn(-maxY, maxY)
                                    } else {
                                        panX = 0f
                                        panY = 0f
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBmp
                    if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = panX,
                                    translationY = panY
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Scanned page",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(G1Radius.md))
                        )
                        if (lensMode && ocrWords.isNotEmpty() && imageBoxSize.width > 0 && imageBoxSize.height > 0) {
                            val cw = imageBoxSize.width.toFloat()
                            val ch = imageBoxSize.height.toFloat()
                            val scale = min(cw / bmp.width, ch / bmp.height)
                            val imgW = bmp.width * scale
                            val imgH = bmp.height * scale
                            val offX = (cw - imgW) / 2f
                            val offY = (ch - imgH) / 2f

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(ocrWords, imgW, imgH, offX, offY) {
                                        detectTapGestures { pos ->
                                            val hitIdx = ocrWords.indexOfFirst { w ->
                                                val l = offX + w.box.left * imgW
                                                val t = offY + w.box.top * imgH
                                                val r = offX + w.box.right * imgW
                                                val b = offY + w.box.bottom * imgH
                                                pos.x in (l - 10f)..(r + 10f) && pos.y in (t - 10f)..(b + 10f)
                                            }
                                            if (hitIdx >= 0) {
                                                if (hitIdx in selectedWordIndices) selectedWordIndices.remove(hitIdx)
                                                else selectedWordIndices.add(hitIdx)
                                            }
                                        }
                                    }
                                    .pointerInput(ocrWords, imgW, imgH, offX, offY) {
                                        detectDragGestures { change, _ ->
                                            change.consume()
                                            val pos = change.position
                                            val hitIdx = ocrWords.indexOfFirst { w ->
                                                val l = offX + w.box.left * imgW
                                                val t = offY + w.box.top * imgH
                                                val r = offX + w.box.right * imgW
                                                val b = offY + w.box.bottom * imgH
                                                pos.x in (l - 14f)..(r + 14f) && pos.y in (t - 14f)..(b + 14f)
                                            }
                                            if (hitIdx >= 0 && hitIdx !in selectedWordIndices) {
                                                selectedWordIndices.add(hitIdx)
                                            }
                                        }
                                    }
                            ) {
                                ocrWords.forEachIndexed { idx, w ->
                                    val l = offX + w.box.left * imgW
                                    val t = offY + w.box.top * imgH
                                    val rw = (w.box.right - w.box.left) * imgW
                                    val rh = (w.box.bottom - w.box.top) * imgH
                                    val isSel = idx in selectedWordIndices
                                    drawRoundRect(
                                        color = if (isSel) AccentRed.copy(alpha = 0.36f) else Color(0x4038BDF8),
                                        topLeft = Offset(l - 3f, t - 2f),
                                        size = Size(rw + 6f, rh + 4f),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    drawRoundRect(
                                        color = if (isSel) AccentRed else Color(0xCC0284C7),
                                        topLeft = Offset(l - 3f, t - 2f),
                                        size = Size(rw + 6f, rh + 4f),
                                        cornerRadius = CornerRadius(6f, 6f),
                                        style = Stroke(width = if (isSel) 2.5f else 1.4f)
                                    )
                                }
                            }
                        }
                        }
                    } else if (pages.isEmpty()) {
                        Text("No pages left", style = G1Type.body, color = colors.textMuted)
                    }
                    if (zoomScale > 1.05f && !lensMode) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .clickable {
                                    zoomScale = 1f
                                    panX = 0f
                                    panY = 0f
                                },
                            shape = CircleShape,
                            color = colors.cardInverted,
                            contentColor = colors.onCardInverted
                        ) {
                            Text(
                                text = "${String.format(java.util.Locale.ENGLISH, "%.1f", zoomScale)}x",
                                style = G1Type.monoLabel,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (pages.size > 1 && !lensMode) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.cardPrimary,
                                border = BorderStroke(1.dp, colors.hairlineOnPrimary),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = safeIndex > 0) { selectedIdx = safeIndex - 1 }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous", modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = colors.cardPrimary,
                                border = BorderStroke(1.dp, colors.hairlineOnPrimary),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = safeIndex < pages.lastIndex) { selectedIdx = safeIndex + 1 }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    val hasCompareDiff = activePage != null && (
                        compareOriginal ||
                            activePage.filterName != ScanFilter.ORIGINAL.name ||
                            (showFilterDrawer && selectedFilter != ScanFilter.ORIGINAL)
                        )
                    if (hasCompareDiff && !lensMode) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { compareOriginal = !compareOriginal },
                                shape = CircleShape,
                                color = if (compareOriginal) colors.cardInverted else colors.cardPrimary,
                                contentColor = if (compareOriginal) colors.onCardInverted else colors.onCardPrimary,
                                border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(if (compareOriginal) "Original" else "Compare", style = G1Type.label)
                                }
                            }
                        }
                    }
                    if (lensMode) {
                        val selText = selectedWordIndices.sorted().mapNotNull { ocrWords.getOrNull(it)?.text }.joinToString(" ")
                        val copyLabel = if (selectedWordIndices.isEmpty()) "Copy all" else "Copy (${selectedWordIndices.size})"
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(G1Radius.pill),
                            color = colors.cardPrimary,
                            border = BorderStroke(1.dp, colors.hairlineOnPrimary),
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                G1FilterChip(copyLabel, selected = true, onClick = {
                                    val copyText = if (selText.isNotEmpty()) selText else ocrOutput
                                    if (copyText.isNotBlank()) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("OCR", copyText))
                                        Toast.makeText(context, "Copied text", Toast.LENGTH_SHORT).show()
                                    }
                                })
                                G1FilterChip(
                                    if (selectedWordIndices.size == ocrWords.size && ocrWords.isNotEmpty()) "None" else "All",
                                    selected = false,
                                    onClick = {
                                        if (selectedWordIndices.size == ocrWords.size) {
                                            selectedWordIndices.clear()
                                        } else {
                                            selectedWordIndices.clear()
                                            ocrWords.indices.forEach { selectedWordIndices.add(it) }
                                        }
                                    }
                                )
                                G1FilterChip("Save", selected = false, onClick = {
                                    val useText = selText.ifBlank { ocrOutput }
                                    if (useText.isNotBlank()) onSendTextToNote(item?.title ?: "OCR Scan", useText)
                                })
                                G1FilterChip("Doc", selected = false, onClick = {
                                    val useText = selText.ifBlank { ocrOutput }
                                    if (useText.isNotBlank()) onSendTextToDoc(item?.title ?: "OCR Doc", useText)
                                })
                                G1FilterChip("Done", selected = false, onClick = { lensMode = false })
                            }
                        }
                    }
                }
            }

            if (pages.size > 1 && !gridMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = G1Spacing.md, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.forEachIndexed { idx, p ->
                        val active = idx == safeIndex
                        var pThumb by remember(p.processedPath) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(p.processedPath) {
                            pThumb = withContext(Dispatchers.Default) {
                                ImageEnhancer.decodeNormalized(p.processedPath, 140)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(width = 44.dp, height = 56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedIdx = idx },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.cardSubtle,
                            border = BorderStroke(
                                if (active) 2.dp else 1.dp,
                                if (active) AccentRed else colors.hairlineOnPrimary
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                pThumb?.let {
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
                    Surface(
                        modifier = Modifier
                            .size(width = 44.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAddChoice = true },
                        shape = RoundedCornerShape(8.dp),
                        color = colors.cardPrimary,
                        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add pages", tint = colors.onCardPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showFilterDrawer && activePage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                activePage?.let { currentActivePage ->
                G1BentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = G1Spacing.md, vertical = G1Spacing.xs),
                    contentPadding = PaddingValues(G1Spacing.cardPadding)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                    ) {
                        ScanFilter.entries.forEach { f ->
                            val thumb = filterThumbs.value[f]
                            val isSel = selectedFilter == f
                            Column(
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedFilter = f },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 84.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.cardSubtle,
                                    border = BorderStroke(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) colors.onCardPrimary else colors.hairlineOnPrimary
                                    )
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = f.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = f.label,
                                    style = G1Type.monoLabel,
                                    color = if (isSel) colors.onCardPrimary else colors.onCardPrimaryMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                    ) {
                        Text("Intensity", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                        Slider(
                            value = filterStrength,
                            onValueChange = { filterStrength = it },
                            valueRange = 10f..100f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.onCardPrimary,
                                activeTrackColor = colors.onCardPrimary,
                                inactiveTrackColor = colors.barInactive
                            )
                        )
                        Text("${filterStrength.toInt()}%", style = G1Type.monoLabel, color = colors.onCardPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = applyToAll, onCheckedChange = { applyToAll = it })
                            Text("All pages", style = G1Type.label, color = colors.onCardPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedFilter != ScanFilter.ORIGINAL) {
                                G1PillButton(
                                    text = "Original",
                                    inverted = false,
                                    onClick = {
                                        selectedFilter = ScanFilter.ORIGINAL
                                        busyLabel = "REVERTING"
                                        scope.launch {
                                            val updated = pages.map { p ->
                                                if (applyToAll || p.id == currentActivePage.id) {
                                                    val out = container.fileStore.newScanFile("orig", "jpg")
                                                    ImageEnhancer.applyFilterToFile(p.originalPath, out, ScanFilter.ORIGINAL, ImageEnhancer.DEFAULT_STRENGTH, p.rotationDeg)
                                                    p.copy(processedPath = out.absolutePath, filterName = ScanFilter.ORIGINAL.name)
                                                } else p
                                            }
                                            container.repository.updateScanPages(itemId, updated)
                                            compareOriginal = false
                                            busyLabel = null
                                            Toast.makeText(context, "Reverted to original", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                            G1PillButton(
                                text = "Apply",
                                inverted = true,
                                onClick = {
                                    busyLabel = "APPLYING FILTER"
                                    val chosen = selectedFilter
                                    val str = filterStrength.toInt()
                                    val all = applyToAll
                                    scope.launch {
                                        val updated = pages.map { p ->
                                            if (all || p.id == currentActivePage.id) {
                                                val out = container.fileStore.newScanFile("flt", "jpg")
                                                ImageEnhancer.applyFilterToFile(p.originalPath, out, chosen, str, p.rotationDeg)
                                                p.copy(
                                                    processedPath = out.absolutePath,
                                                    filterName = chosen.name,
                                                    filterStrength = str
                                                )
                                            } else p
                                        }
                                        container.repository.updateScanPages(itemId, updated)
                                        compareOriginal = false
                                        busyLabel = null
                                        Toast.makeText(context, "Saved ${chosen.label}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.md, vertical = G1Spacing.sm),
                shape = RoundedCornerShape(G1Radius.pill),
                color = colors.cardPrimary,
                border = BorderStroke(1.dp, colors.hairlineOnPrimary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = G1Spacing.xs, vertical = G1Spacing.xs),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ViewerBarBtn(Icons.Rounded.Add, "Add") {
                        showAddChoice = true
                    }
                    ViewerBarBtn(Icons.Rounded.Crop, "Crop") {
                        croppingPage = activePage
                    }
                    ViewerBarBtn(Icons.AutoMirrored.Rounded.RotateRight, "Rotate") {
                        val target = activePage ?: return@ViewerBarBtn
                        busyLabel = "ROTATING"
                        scope.launch {
                            val newRot = (target.rotationDeg + 90) % 360
                            val f = runCatching { ScanFilter.valueOf(target.filterName) }.getOrDefault(ScanFilter.ORIGINAL)
                            val out = container.fileStore.newScanFile("rot", "jpg")
                            ImageEnhancer.applyFilterToFile(target.originalPath, out, f, target.filterStrength, newRot)
                            val updated = pages.map { if (it.id == target.id) it.copy(processedPath = out.absolutePath, rotationDeg = newRot) else it }
                            container.repository.updateScanPages(itemId, updated)
                            busyLabel = null
                        }
                    }
                    ViewerBarBtn(Icons.Rounded.AutoAwesome, "Filter") {
                        showFilterDrawer = !showFilterDrawer
                    }
                    ViewerBarBtn(Icons.Rounded.TextFields, if (lensMode) "OCR On" else "OCR") {
                        // Directly highlight detected words inline on the page — no modal required!
                        compareOriginal = false
                        showFilterDrawer = false
                        gridMode = false
                        lensMode = !lensMode
                        if (lensMode) {
                            zoomScale = 1f
                            panX = 0f
                            panY = 0f
                        }
                    }
                    ViewerBarBtn(Icons.Rounded.IosShare, "Export") {
                        showExportSheet = true
                    }
                }
            }
        }

        val busy = busyLabel
        if (busy != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color(0x99000000))
                    .padding(G1Spacing.xl),
                contentAlignment = Alignment.Center
            ) {
                G1LoadingState(label = busy)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageGridTile(
    page: ScanPageEntity,
    index: Int,
    total: Int,
    selected: Boolean = false,
    onSelect: () -> Unit,
    onLongSelect: () -> Unit = {},
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = G1Theme.colors
    var thumb by remember(page.processedPath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page.processedPath) {
        thumb = withContext(Dispatchers.Default) {
            ImageEnhancer.decodeNormalized(page.processedPath, 420)
        }
    }
    G1BentoCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(G1Radius.card))
            .combinedClickable(onClick = onSelect, onLongClick = onLongSelect),
        inverted = selected,
        contentPadding = PaddingValues(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.cardSubtle)
        ) {
            thumb?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "Page ${index + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = AccentRed,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp)
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                shape = CircleShape,
                color = colors.cardPrimary.copy(alpha = 0.85f)
            ) {
                Text(
                    text = String.format("%02d", index + 1),
                    style = G1Type.monoLabel,
                    color = colors.onCardPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Move earlier",
                tint = if (index > 0) colors.onCardPrimary else colors.onCardPrimaryMuted.copy(alpha = 0.3f),
                modifier = Modifier
                    .size(32.dp)
                    .clickable(enabled = index > 0, onClick = onMoveLeft)
                    .padding(6.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Delete page",
                tint = AccentRed,
                modifier = Modifier
                    .size(32.dp)
                    .clickable(onClick = onDelete)
                    .padding(6.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Move later",
                tint = if (index < total - 1) colors.onCardPrimary else colors.onCardPrimaryMuted.copy(alpha = 0.3f),
                modifier = Modifier
                    .size(32.dp)
                    .clickable(enabled = index < total - 1, onClick = onMoveRight)
                    .padding(6.dp)
            )
        }
    }
}

@Composable
private fun ToolGridCircle(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val fg = tint ?: colors.onCardPrimary
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            shape = CircleShape,
            color = colors.cardSubtle,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = G1Type.label,
            color = if (tint != null) fg else colors.onCardPrimaryMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ViewerBarBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = G1Theme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = colors.onCardPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = G1Type.label, color = colors.onCardPrimaryMuted)
    }
}

@Composable
private fun SheetActionTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = G1Theme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = colors.onCardPrimary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = G1Type.label, color = colors.onCardPrimary)
    }
}

@Composable
private fun ExportRow(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val fg = tint ?: colors.onCardPrimary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(G1Radius.md),
        color = colors.cardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = G1Spacing.md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(G1Spacing.md))
            Text(label, style = G1Type.bodyMedium, color = fg)
        }
    }
}
