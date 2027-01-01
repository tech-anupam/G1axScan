package dev.anupam.g1axscan.feature.scan

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.ScanDraft
import dev.anupam.g1axscan.core.data.ScanPageEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1CutoutScannerOverlay
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    container: G1Container,
    initialMode: ScanCaptureMode,
    targetFolderId: String?,
    onClose: () -> Unit,
    onScanCreated: (String, Boolean) -> Unit,
    onCreateNoteFromText: (String, String) -> Unit,
    appendToItemId: String? = null,
    initialFilterOverride: ScanFilter? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permRequestedOnce by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var gridOn by remember { mutableStateOf(container.prefsStore.load().gridOverlay) }
    val docFilter by remember(initialFilterOverride) {
        mutableStateOf(
            initialFilterOverride ?: runCatching { ScanFilter.valueOf(container.prefsStore.load().defaultFilter) }
                .getOrDefault(ScanFilter.ENHANCE)
        )
    }
    var showExitConfirm by remember { mutableStateOf(false) }
    var savedDraft by remember { mutableStateOf(container.scanDraftStore.load()) }
    val idSideBySide = false
    var idFrontPath by remember { mutableStateOf<String?>(null) }
    var showIdFlipCard by remember { mutableStateOf(false) }
    var idFlipDone by remember { mutableStateOf(false) }
    LaunchedEffect(idFrontPath) {
        if (idFrontPath != null) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            idFlipDone = false
            showIdFlipCard = true
            delay(140)
            idFlipDone = true
            delay(1300)
            showIdFlipCard = false
        } else {
            showIdFlipCard = false
            idFlipDone = false
        }
    }
    val idFlipDeg by animateFloatAsState(
        targetValue = if (idFlipDone) 180f else 0f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "idCardFlip"
    )
    var showAllModes by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var shutterFlash by remember { mutableStateOf(false) }
    var qrResult by remember { mutableStateOf<QrResult?>(null) }
    var tiltRoll by remember { mutableFloatStateOf(0f) }
    var pendingCropRaw by remember { mutableStateOf<File?>(null) }
    var lastThumb by remember { mutableStateOf<Bitmap?>(null) }
    val batchDraft = remember { mutableStateListOf<ScanPageEntity>() }

    fun saveCurrentDraft() {
        container.scanDraftStore.save(
            ScanDraft(
                mode = mode.name,
                pendingRawPath = pendingCropRaw?.absolutePath,
                idFrontPath = idFrontPath,
                batchPages = batchDraft.toList()
            )
        )
    }

    fun requestClose() {
        if (batchDraft.isNotEmpty() || idFrontPath != null || pendingCropRaw != null) {
            showExitConfirm = true
        } else {
            onClose()
        }
    }

    BackHandler {
        when {
            qrResult != null -> qrResult = null
            pendingCropRaw != null -> {
                saveCurrentDraft()
                pendingCropRaw = null
                Toast.makeText(context, "Captured photo saved in draft", Toast.LENGTH_SHORT).show()
            }
            else -> requestClose()
        }
    }

    fun switchMode(next: ScanCaptureMode) {
        if (next == mode) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        mode = next
        qrResult = null
        if (next != ScanCaptureMode.ID_CARD) idFrontPath = null
    }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val disposed = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        val sensorMgr = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sensorMgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                tiltRoll = event.values[0]
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        accel?.let { sensorMgr.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose {
            disposed.set(true)
            sensorMgr.unregisterListener(listener)
            runCatching { barcodeScanner.close() }
            runCatching { analysisExecutor.shutdownNow() }
        }
    }

    LaunchedEffect(batchDraft.size) {
        val last = batchDraft.lastOrNull() ?: run {
            lastThumb = null
            return@LaunchedEffect
        }
        lastThumb = withContext(Dispatchers.Default) {
            ImageEnhancer.decodeNormalized(last.processedPath, 160)
        }
    }

    LaunchedEffect(shutterFlash) {
        if (shutterFlash) {
            delay(130)
            shutterFlash = false
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permRequestedOnce = true
        hasCameraPerm = granted
    }

    val mlKitLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isNotEmpty()) {
                capturing = true
                scope.launch {
                    val created = mutableListOf<ScanPageEntity>()
                    uris.forEachIndexed { idx, uri ->
                        val imported = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEachIndexed
                        val out = container.fileStore.newScanFile("smart", "jpg")
                        runCatching {
                            ImageEnhancer.applyFilterToFile(imported.absolutePath, out, ScanFilter.ORIGINAL, 75, 0)
                        }.onSuccess {
                            created.add(
                                ScanPageEntity(
                                    id = UUID.randomUUID().toString(),
                                    itemId = "",
                                    orderIndex = idx,
                                    originalPath = imported.absolutePath,
                                    processedPath = it.absolutePath,
                                    filterName = ScanFilter.ORIGINAL.name,
                                    filterStrength = 75
                                )
                            )
                        }
                    }
                    capturing = false
                    if (created.isNotEmpty()) {
                        val item = container.repository.createScanItem("Document scan", targetFolderId, created)
                        onScanCreated(item.id, false)
                    }
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        capturing = true
        container.appScope.launch {
            try {
                when (mode) {
                    ScanCaptureMode.BATCH -> {
                        val added = mutableListOf<ScanPageEntity>()
                        uris.forEachIndexed { idx, uri ->
                            val imported = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEachIndexed
                            val processed = container.fileStore.newScanFile("enh", "jpg")
                            runCatching {
                                ImageEnhancer.applyFilterToFile(
                                    imported.absolutePath,
                                    processed,
                                    docFilter,
                                    ImageEnhancer.DEFAULT_STRENGTH,
                                    0
                                )
                            }.onSuccess { out ->
                                added.add(
                                    ScanPageEntity(
                                        id = UUID.randomUUID().toString(),
                                        itemId = "",
                                        orderIndex = batchDraft.size + idx,
                                        originalPath = imported.absolutePath,
                                        processedPath = out.absolutePath,
                                        filterName = docFilter.name,
                                        filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                    )
                                )
                            }
                        }
                        withContext(Dispatchers.Main) {
                            batchDraft.addAll(added)
                            saveCurrentDraft()
                            if (added.isNotEmpty()) {
                                Toast.makeText(context, "Added ${added.size} photo(s) to batch", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    ScanCaptureMode.BOOK -> {
                        val added = mutableListOf<ScanPageEntity>()
                        uris.forEach { uri ->
                            val imported = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEach
                            val left = container.fileStore.newScanFile("book_a", "jpg")
                            val right = container.fileStore.newScanFile("book_b", "jpg")
                            runCatching {
                                ImageEnhancer.splitBookSpread(imported.absolutePath, left, right)
                                listOf(left, right).forEach { f ->
                                    val enh = container.fileStore.newScanFile("book_enh", "jpg")
                                    ImageEnhancer.applyFilterToFile(
                                        f.absolutePath,
                                        enh,
                                        ScanFilter.BOOK,
                                        ImageEnhancer.DEFAULT_STRENGTH,
                                        0
                                    )
                                    added.add(
                                        ScanPageEntity(
                                            id = UUID.randomUUID().toString(),
                                            itemId = "",
                                            orderIndex = batchDraft.size + added.size,
                                            originalPath = f.absolutePath,
                                            processedPath = enh.absolutePath,
                                            filterName = ScanFilter.BOOK.name,
                                            filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                        )
                                    )
                                }
                            }
                        }
                        withContext(Dispatchers.Main) {
                            batchDraft.addAll(added)
                            saveCurrentDraft()
                            if (added.isNotEmpty()) {
                                Toast.makeText(context, "Added ${added.size} book page(s)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    ScanCaptureMode.ID_CARD -> {
                        val firstImported = container.fileStore.copyUriToImport(uris.first(), "jpg")
                        if (firstImported != null) {
                            val currentFront = idFrontPath
                            if (uris.size >= 2) {
                                val secondImported = container.fileStore.copyUriToImport(uris[1], "jpg")
                                if (secondImported != null) {
                                    val composite = container.fileStore.newScanFile("idcard", "jpg")
                                    ImageEnhancer.composeIdCard(
                                        firstImported.absolutePath,
                                        secondImported.absolutePath,
                                        composite,
                                        idSideBySide
                                    )
                                    val page = ScanPageEntity(
                                        id = UUID.randomUUID().toString(),
                                        itemId = "",
                                        orderIndex = 0,
                                        originalPath = composite.absolutePath,
                                        processedPath = composite.absolutePath,
                                        filterName = ScanFilter.ORIGINAL.name,
                                        filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                    )
                                    container.scanDraftStore.clear()
                                    val item = container.repository.createScanItem("ID Card", targetFolderId, listOf(page))
                                    withContext(Dispatchers.Main) {
                                        idFrontPath = null
                                        savedDraft = null
                                        onScanCreated(item.id, false)
                                    }
                                }
                            } else if (currentFront == null) {
                                withContext(Dispatchers.Main) {
                                    idFrontPath = firstImported.absolutePath
                                    saveCurrentDraft()
                                    Toast.makeText(context, "Front picked. Now pick or snap back.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                val composite = container.fileStore.newScanFile("idcard", "jpg")
                                ImageEnhancer.composeIdCard(currentFront, firstImported.absolutePath, composite, idSideBySide)
                                val page = ScanPageEntity(
                                    id = UUID.randomUUID().toString(),
                                    itemId = "",
                                    orderIndex = 0,
                                    originalPath = composite.absolutePath,
                                    processedPath = composite.absolutePath,
                                    filterName = ScanFilter.ORIGINAL.name,
                                    filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                )
                                container.scanDraftStore.clear()
                                val item = container.repository.createScanItem("ID Card", targetFolderId, listOf(page))
                                withContext(Dispatchers.Main) {
                                    idFrontPath = null
                                    savedDraft = null
                                    onScanCreated(item.id, false)
                                }
                            }
                        }
                    }
                    ScanCaptureMode.SINGLE, ScanCaptureMode.QR -> {
                        val created = mutableListOf<ScanPageEntity>()
                        uris.forEachIndexed { idx, uri ->
                            val imported = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEachIndexed
                            val processed = container.fileStore.newScanFile("enh", "jpg")
                            runCatching {
                                ImageEnhancer.applyFilterToFile(
                                    imported.absolutePath,
                                    processed,
                                    docFilter,
                                    ImageEnhancer.DEFAULT_STRENGTH,
                                    0
                                )
                            }.onSuccess { out ->
                                created.add(
                                    ScanPageEntity(
                                        id = UUID.randomUUID().toString(),
                                        itemId = "",
                                        orderIndex = idx,
                                        originalPath = imported.absolutePath,
                                        processedPath = out.absolutePath,
                                        filterName = docFilter.name,
                                        filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                    )
                                )
                            }
                        }
                        if (created.isNotEmpty()) {
                            val appendTarget = appendToItemId
                            if (appendTarget != null) {
                                val existing = container.repository.getPages(appendTarget).toMutableList()
                                created.forEach { p ->
                                    existing.add(p.copy(itemId = appendTarget, orderIndex = existing.size))
                                }
                                container.repository.updateScanPages(appendTarget, existing)
                                withContext(Dispatchers.Main) {
                                    onScanCreated(appendTarget, false)
                                }
                            } else {
                                val title = if (docFilter == ScanFilter.PHOTO) "Photo scan" else "Imported scan"
                                val item = container.repository.createScanItem(title, targetFolderId, created)
                                withContext(Dispatchers.Main) {
                                    onScanCreated(item.id, false)
                                }
                            }
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    capturing = false
                }
            }
        }
    }

    val qrGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imported = container.fileStore.copyUriToImport(uri, "jpg") ?: return@rememberLauncherForActivityResult
        val bmp = ImageEnhancer.decodeNormalized(imported.absolutePath, 1600) ?: return@rememberLauncherForActivityResult
        val img = InputImage.fromBitmap(bmp, 0)
        barcodeScanner.process(img)
            .addOnSuccessListener { codes ->
                val first = codes.firstOrNull()
                val raw = first?.rawValue
                if (!raw.isNullOrBlank()) {
                    qrResult = QrResult.parse(raw, "QR")
                } else {
                    Toast.makeText(context, "No QR code found in image", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnCompleteListener { bmp.recycle() }
    }

    LaunchedEffect(flashOn, cameraRef) {
        cameraRef?.cameraControl?.enableTorch(flashOn)
    }

    fun launchSmartScanner() {
        val activity = context as? Activity ?: return
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(30)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { sender ->
                mlKitLauncher.launch(IntentSenderRequest.Builder(sender).build())
            }
            .addOnFailureListener {
                Toast.makeText(context, "Smart Scan unavailable, use shutter below.", Toast.LENGTH_SHORT).show()
            }
    }

    fun finalizeBatch() {
        if (batchDraft.isEmpty()) return
        val snapshot = batchDraft.toList()
        batchDraft.clear()
        container.scanDraftStore.clear()
        savedDraft = null
        val isBook = mode == ScanCaptureMode.BOOK
        val appendTarget = appendToItemId
        container.appScope.launch {
            if (appendTarget != null) {
                val existing = container.repository.getPages(appendTarget).toMutableList()
                snapshot.forEach { p ->
                    existing.add(p.copy(itemId = appendTarget, orderIndex = existing.size))
                }
                container.repository.updateScanPages(appendTarget, existing)
                withContext(Dispatchers.Main) {
                    onScanCreated(appendTarget, false)
                }
            } else {
                val title = if (isBook) "Book scan" else if (docFilter == ScanFilter.PHOTO) "Photo scan" else "Document scan"
                val item = container.repository.createScanItem(title, targetFolderId, snapshot)
                withContext(Dispatchers.Main) {
                    onScanCreated(item.id, false)
                }
            }
        }
    }

    fun takePhoto() {
        val capture = imageCaptureRef ?: return
        if (capturing) return
        capturing = true
        shutterFlash = true
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        val rawFile = container.fileStore.newScanFile("raw", "jpg")
        val opts = ImageCapture.OutputFileOptions.Builder(rawFile).build()
        capture.takePicture(
            opts,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    container.appScope.launch {
                        try {
                            when (mode) {
                                ScanCaptureMode.SINGLE -> {
                                    container.scanDraftStore.save(
                                        ScanDraft(mode = mode.name, pendingRawPath = rawFile.absolutePath)
                                    )
                                    withContext(Dispatchers.Main) {
                                        pendingCropRaw = rawFile
                                        savedDraft = container.scanDraftStore.load()
                                    }
                                }
                                ScanCaptureMode.BATCH -> {
                                    val base = ImageEnhancer.decodeNormalized(rawFile.absolutePath, 2200)
                                    val srcFile = if (base != null) {
                                        val quad = ImageEnhancer.detectDocumentBounds(base)
                                        base.recycle()
                                        val hasMargin = quad[0].x > 0.03f || quad[0].y > 0.03f ||
                                            quad[2].x < 0.97f || quad[2].y < 0.97f
                                        if (hasMargin) {
                                            val autoOut = container.fileStore.newScanFile("acrop", "jpg")
                                            ImageEnhancer.warpPerspective(rawFile.absolutePath, autoOut, quad, 0, fitA4 = true)
                                        } else rawFile
                                    } else rawFile
                                    val processed = container.fileStore.newScanFile("enh", "jpg")
                                    ImageEnhancer.applyFilterToFile(srcFile.absolutePath, processed, docFilter, ImageEnhancer.DEFAULT_STRENGTH, 0)
                                    withContext(Dispatchers.Main) {
                                        batchDraft.add(
                                            ScanPageEntity(
                                                id = UUID.randomUUID().toString(),
                                                itemId = "",
                                                orderIndex = batchDraft.size,
                                                originalPath = srcFile.absolutePath,
                                                processedPath = processed.absolutePath,
                                                filterName = docFilter.name,
                                                filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                            )
                                        )
                                        saveCurrentDraft()
                                    }
                                }
                                ScanCaptureMode.ID_CARD -> {
                                    val front = idFrontPath
                                    if (front == null) {
                                        withContext(Dispatchers.Main) {
                                            idFrontPath = rawFile.absolutePath
                                            saveCurrentDraft()
                                            Toast.makeText(context, "Front saved. Flip card and snap back.", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        val composite = container.fileStore.newScanFile("idcard", "jpg")
                                        ImageEnhancer.composeIdCard(front, rawFile.absolutePath, composite, idSideBySide)
                                        val page = ScanPageEntity(
                                            id = UUID.randomUUID().toString(),
                                            itemId = "",
                                            orderIndex = 0,
                                            originalPath = composite.absolutePath,
                                            processedPath = composite.absolutePath,
                                            filterName = ScanFilter.ORIGINAL.name,
                                            filterStrength = 70
                                        )
                                        container.scanDraftStore.clear()
                                        val item = container.repository.createScanItem("ID Card", targetFolderId, listOf(page))
                                        withContext(Dispatchers.Main) {
                                            idFrontPath = null
                                            savedDraft = null
                                            onScanCreated(item.id, false)
                                        }
                                    }
                                }
                                ScanCaptureMode.BOOK -> {
                                    val left = container.fileStore.newScanFile("book_a", "jpg")
                                    val right = container.fileStore.newScanFile("book_b", "jpg")
                                    ImageEnhancer.splitBookSpread(rawFile.absolutePath, left, right)
                                    val added = mutableListOf<ScanPageEntity>()
                                    listOf(left, right).forEach { f ->
                                        val enhanced = container.fileStore.newScanFile("book_enh", "jpg")
                                        ImageEnhancer.applyFilterToFile(f.absolutePath, enhanced, ScanFilter.BOOK, ImageEnhancer.DEFAULT_STRENGTH, 0)
                                        added.add(
                                            ScanPageEntity(
                                                id = UUID.randomUUID().toString(),
                                                itemId = "",
                                                orderIndex = batchDraft.size + added.size,
                                                originalPath = f.absolutePath,
                                                processedPath = enhanced.absolutePath,
                                                filterName = ScanFilter.BOOK.name,
                                                filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                                            )
                                        )
                                    }
                                    withContext(Dispatchers.Main) {
                                        batchDraft.addAll(added)
                                        saveCurrentDraft()
                                        Toast.makeText(context, "Added 2 book pages (${batchDraft.size})", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                ScanCaptureMode.QR -> Unit
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, e.message ?: "Capture failed", Toast.LENGTH_SHORT).show()
                            }
                        } finally {
                            withContext(Dispatchers.Main) {
                                capturing = false
                            }
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    capturing = false
                    Toast.makeText(context, "Camera error: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    val pendingRaw = pendingCropRaw
    if (pendingRaw != null) {
        val destCrop = container.fileStore.newScanFile("crop", "jpg")
        CropScreen(
            imagePath = pendingRaw.absolutePath,
            initialRotation = 0,
            destFile = destCrop,
            onCancel = {
                saveCurrentDraft()
                pendingCropRaw = null
                savedDraft = container.scanDraftStore.load()
                Toast.makeText(context, "Photo kept in draft", Toast.LENGTH_SHORT).show()
            },
            onCropped = { croppedFile, rot ->
                pendingCropRaw = null
                capturing = true
                container.appScope.launch {
                    val processed = container.fileStore.newScanFile("enh", "jpg")
                    runCatching {
                        ImageEnhancer.applyFilterToFile(croppedFile.absolutePath, processed, docFilter, ImageEnhancer.DEFAULT_STRENGTH, rot)
                    }.onSuccess { out ->
                        val page = ScanPageEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = "",
                            orderIndex = 0,
                            originalPath = croppedFile.absolutePath,
                            processedPath = out.absolutePath,
                            filterName = docFilter.name,
                            filterStrength = ImageEnhancer.DEFAULT_STRENGTH
                        )
                        container.scanDraftStore.clear()
                        val appendTarget = appendToItemId
                        if (appendTarget != null) {
                            val existing = container.repository.getPages(appendTarget).toMutableList()
                            existing.add(page.copy(itemId = appendTarget, orderIndex = existing.size))
                            container.repository.updateScanPages(appendTarget, existing)
                            withContext(Dispatchers.Main) {
                                savedDraft = null
                                onScanCreated(appendTarget, false)
                            }
                        } else {
                            val title = if (docFilter == ScanFilter.PHOTO) "Photo scan" else "Document scan"
                            val item = container.repository.createScanItem(title, targetFolderId, listOf(page))
                            withContext(Dispatchers.Main) {
                                savedDraft = null
                                onScanCreated(item.id, false)
                            }
                        }
                    }.onFailure { err ->
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, err.message ?: "Filter failed", Toast.LENGTH_SHORT).show()
                        }
                    }
                    withContext(Dispatchers.Main) {
                        capturing = false
                    }
                }
            }
        )
        return
    }

    if (showExitConfirm) {
        Dialog(onDismissRequest = { showExitConfirm = false }) {
            G1BentoCard(contentPadding = PaddingValues(20.dp)) {
                Text("Unsaved scan draft", style = G1Type.displayCard)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Keep your captured pages safe in the background so you can resume anytime.",
                    style = G1Type.caption
                )
                Spacer(modifier = Modifier.height(12.dp))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(12.dp))
                G1PillButton(
                    text = "Save draft & exit",
                    inverted = true,
                    onClick = {
                        saveCurrentDraft()
                        showExitConfirm = false
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    G1PillButton(
                        text = "Discard",
                        inverted = false,
                        onClick = {
                            batchDraft.clear()
                            idFrontPath = null
                            pendingCropRaw = null
                            container.scanDraftStore.clear()
                            savedDraft = null
                            showExitConfirm = false
                            onClose()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    G1PillButton(
                        text = "Keep scanning",
                        inverted = false,
                        onClick = { showExitConfirm = false },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0B))
    ) {
        if (!hasCameraPerm) {
            val activity = context as? Activity
            val permanentlyDenied = permRequestedOnce &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(G1Spacing.screenMargin),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color(0xFFF2F2EF),
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .padding(12.dp)
                )
                G1EmptyState(
                    icon = Icons.Rounded.CameraAlt,
                    title = "Camera access needed",
                    message = if (permanentlyDenied) {
                        "Camera permission was disabled. Open settings to allow Camera."
                    } else {
                        "Needed only while scanning documents, ID cards, books, or QR codes."
                    },
                    actionLabel = if (permanentlyDenied) "Open settings" else "Grant camera",
                    onAction = {
                        if (permanentlyDenied) {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        } else {
                            permLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                )
                G1PillButton(
                    text = "Import images",
                    icon = Icons.Rounded.PhotoLibrary,
                    inverted = false,
                    onClick = {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        val provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                            .build()
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analysisExecutor) { proxy ->
                            val media = proxy.image
                            if (!disposed.get() && media != null && mode == ScanCaptureMode.QR && qrResult == null) {
                                val img = runCatching {
                                    InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                                }.getOrNull()
                                if (img == null) {
                                    proxy.close()
                                } else {
                                    runCatching {
                                        barcodeScanner.process(img)
                                            .addOnSuccessListener { codes ->
                                                if (disposed.get()) return@addOnSuccessListener
                                                val first = codes.firstOrNull()
                                                val raw = first?.rawValue
                                                if (!raw.isNullOrBlank()) {
                                                    val fmt = when (first.format) {
                                                        Barcode.FORMAT_QR_CODE -> "QR"
                                                        Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8 -> "EAN"
                                                        Barcode.FORMAT_CODE_128 -> "CODE-128"
                                                        else -> "BARCODE"
                                                    }
                                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                                    qrResult = QrResult.parse(raw, fmt)
                                                }
                                            }
                                            .addOnCompleteListener { proxy.close() }
                                    }.onFailure { proxy.close() }
                                }
                            } else {
                                proxy.close()
                            }
                        }
                        runCatching {
                            provider.unbindAll()
                            val cam = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture,
                                analysis
                            )
                            cameraRef = cam
                            imageCaptureRef = capture
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )

            val swipeThresholdPx = with(density) { 56.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 84.dp, bottom = 188.dp)
                    .pointerInput(mode, qrResult) {
                        var totalDrag = 0f
                        var handled = false
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDrag = 0f
                                handled = false
                            },
                            onDragEnd = {
                                totalDrag = 0f
                                handled = false
                            },
                            onDragCancel = {
                                totalDrag = 0f
                                handled = false
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                if (handled || qrResult != null) return@detectHorizontalDragGestures
                                totalDrag += dragAmount
                                val modes = ScanCaptureMode.entries
                                val curIdx = modes.indexOf(mode)
                                if (totalDrag <= -swipeThresholdPx && curIdx < modes.lastIndex) {
                                    handled = true
                                    switchMode(modes[curIdx + 1])
                                } else if (totalDrag >= swipeThresholdPx && curIdx > 0) {
                                    handled = true
                                    switchMode(modes[curIdx - 1])
                                }
                            }
                        )
                    }
            ) {
                when (mode) {
                    ScanCaptureMode.QR -> {
                        G1CutoutScannerOverlay(
                            boxWidthFraction = 0.72f,
                            boxAspect = 1f,
                            cornerRadius = 26.dp,
                            showBeam = qrResult == null,
                            showGrid = false,
                            detected = qrResult != null,
                            beamColor = AccentRed
                        )
                        if (qrResult == null) {
                            Text(
                                text = "Align QR or barcode inside frame",
                                style = G1Type.label,
                                color = Color(0xFFEAEAE6),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 28.dp)
                            )
                        }
                    }
                    ScanCaptureMode.ID_CARD -> {
                        val densityVal = LocalDensity.current.density
                        G1CutoutScannerOverlay(
                            boxWidthFraction = 0.86f,
                            boxAspect = 1.586f,
                            cornerRadius = 18.dp,
                            showBeam = false,
                            showGrid = gridOn
                        )
                        // 3D card-flip animation guiding the user from Front (1/2) to Back (2/2)
                        AnimatedVisibility(
                            visible = showIdFlipCard,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
                            exit = fadeOut(tween(280)) + scaleOut(targetScale = 0.96f, animationSpec = tween(240)),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .aspectRatio(1.586f)
                                    .graphicsLayer {
                                        rotationY = idFlipDeg
                                        cameraDistance = 14f * densityVal
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xCC111112))
                                    .border(
                                        width = 2.dp,
                                        color = if (idFlipDeg < 90f) Color(0xFF22C55E) else Color(0xFFF2F2EF),
                                        shape = RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (idFlipDeg < 90f) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "FRONT SAVED",
                                            style = G1Type.monoLabel,
                                            color = Color(0xFF22C55E)
                                        )
                                        Text(
                                            text = "Flipping card...",
                                            style = G1Type.label,
                                            color = Color(0xFFDCDCD8)
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.graphicsLayer { rotationY = 180f },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = Color(0xFFF2F2EF),
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Text(
                                            text = "FLIP TO BACK SIDE",
                                            style = G1Type.monoLabel,
                                            color = Color(0xFFF2F2EF)
                                        )
                                        Text(
                                            text = "Align back inside frame (2/2)",
                                            style = G1Type.label,
                                            color = Color(0xFFDCDCD8)
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (idFrontPath == null) Color(0xD90E0E0F) else Color(0xE6F2F2EF)
                            ) {
                                Text(
                                    text = if (idFrontPath == null) "FRONT SIDE (1/2)" else "BACK SIDE (2/2)",
                                    style = G1Type.monoLabel,
                                    color = if (idFrontPath == null) Color(0xFFF2F2EF) else Color(0xFF111112),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                )
                            }
                            if (idFrontPath != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xCC0E0E0F),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            idFrontPath = null
                                            saveCurrentDraft()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Retake front",
                                            tint = Color(0xFFF2F2EF),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text("Retake", style = G1Type.label, color = Color(0xFFF2F2EF))
                                    }
                                }
                            }
                        }
                    }
                    ScanCaptureMode.BOOK -> {
                        G1CutoutScannerOverlay(
                            boxWidthFraction = 0.90f,
                            boxAspect = 1.38f,
                            cornerRadius = 14.dp,
                            showBeam = false,
                            showSpineLine = true,
                            showGrid = gridOn
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(76.dp)
                        ) {
                            Text("PAGE A", style = G1Type.monoLabel, color = Color(0xFFF2F2EF))
                            Text("PAGE B", style = G1Type.monoLabel, color = Color(0xFFF2F2EF))
                        }
                    }
                    ScanCaptureMode.SINGLE, ScanCaptureMode.BATCH -> {
                        if (gridOn) {
                            G1CutoutScannerOverlay(
                                boxWidthFraction = 0.92f,
                                boxAspect = 0.72f,
                                cornerRadius = 14.dp,
                                showBeam = false,
                                showGrid = true
                            )
                        }
                        if (abs(tiltRoll) < 0.65f) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xA60E0E0F),
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                            ) {
                                Text(
                                    text = "LEVEL",
                                    style = G1Type.monoLabel,
                                    color = Color(0xFFF2F2EF),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (shutterFlash) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0x88FFFFFF)))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CamTopIcon(Icons.Rounded.Close, "Close", onClick = { requestClose() })
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (mode != ScanCaptureMode.QR && batchDraft.isNotEmpty()) {
                            CamTopIcon(Icons.Rounded.PhotoLibrary, "Add from gallery") {
                                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }
                        CamTopIcon(
                            if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            "Flash",
                            active = flashOn
                        ) { flashOn = !flashOn }
                        if (mode != ScanCaptureMode.QR) {
                            CamTopIcon(
                                if (gridOn) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                                "Grid",
                                active = gridOn
                            ) { gridOn = !gridOn }
                        }
                        CamTopIcon(Icons.Rounded.GridView, "All modes") {
                            showAllModes = true
                        }
                    }
                }
                val draft = savedDraft
                if (draft != null && batchDraft.isEmpty() && idFrontPath == null && pendingCropRaw == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                            .clip(RoundedCornerShape(G1Radius.pill))
                            .background(Color(0xE618181A))
                            .border(1.dp, AccentRed, RoundedCornerShape(G1Radius.pill))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Resume draft (${draft.count})",
                            style = G1Type.monoLabel,
                            color = Color(0xFFF5F5F2),
                            modifier = Modifier.weight(1f).clickable {
                                mode = runCatching { ScanCaptureMode.valueOf(draft.mode) }.getOrDefault(ScanCaptureMode.SINGLE)
                                batchDraft.clear()
                                batchDraft.addAll(draft.batchPages)
                                idFrontPath = draft.idFrontPath
                                draft.pendingRawPath?.let { p ->
                                    val f = File(p)
                                    if (f.exists()) pendingCropRaw = f
                                }
                                savedDraft = null
                            }
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Discard draft",
                            tint = AccentRed,
                            modifier = Modifier.size(18.dp).clickable {
                                container.scanDraftStore.clear()
                                savedDraft = null
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xD90A0A0C))
                    .navigationBarsPadding()
                    .padding(top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val modeScroll = rememberScrollState()
                LaunchedEffect(mode) {
                    val idx = ScanCaptureMode.entries.indexOf(mode)
                    val target = ((modeScroll.maxValue * idx) / (ScanCaptureMode.entries.lastIndex.coerceAtLeast(1)))
                    modeScroll.animateScrollTo(target)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(modeScroll)
                        .padding(horizontal = 16.dp)
                        .pointerInput(mode) {
                            var totalDrag = 0f
                            var handled = false
                            detectHorizontalDragGestures(
                                onDragStart = { totalDrag = 0f; handled = false },
                                onDragEnd = { totalDrag = 0f; handled = false },
                                onDragCancel = { totalDrag = 0f; handled = false },
                                onHorizontalDrag = { _, dragAmount ->
                                    if (handled) return@detectHorizontalDragGestures
                                    totalDrag += dragAmount
                                    val modes = ScanCaptureMode.entries
                                    val curIdx = modes.indexOf(mode)
                                    if (totalDrag <= -48f && curIdx < modes.lastIndex) {
                                        handled = true
                                        switchMode(modes[curIdx + 1])
                                    } else if (totalDrag >= 48f && curIdx > 0) {
                                        handled = true
                                        switchMode(modes[curIdx - 1])
                                    }
                                }
                            )
                        },
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ScanCaptureMode.entries.forEach { m ->
                        val active = mode == m
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { switchMode(m) }
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (active) 22.dp else 0.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color(0xFFFFFFFF) else Color.Transparent)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = m.label,
                                style = if (active) G1Type.title else G1Type.body,
                                color = if (active) Color(0xFFFFFFFF) else Color(0xFF9A9A96)
                            )
                        }
                    }
                }

                if (mode == ScanCaptureMode.QR) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        G1PillButton(
                            text = "Pick QR from gallery",
                            icon = Icons.Rounded.PhotoLibrary,
                            inverted = true,
                            onClick = {
                                qrGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (batchDraft.isNotEmpty()) {
                            CamBottomAction(Icons.AutoMirrored.Rounded.Undo, "Undo") {
                                val removed = batchDraft.removeAt(batchDraft.lastIndex)
                                File(removed.originalPath).delete()
                                File(removed.processedPath).delete()
                                saveCurrentDraft()
                            }
                        } else {
                            CamBottomAction(Icons.Rounded.PhotoLibrary, "Gallery") {
                                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }

                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed) 0.90f else 1f,
                            animationSpec = spring(),
                            label = "shutterScale"
                        )
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .graphicsLayer(scaleX = scale, scaleY = scale)
                                .clip(CircleShape)
                                .border(3.dp, Color(0xFFF5F5F2), CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF5F5F2))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    enabled = !capturing,
                                    role = Role.Button
                                ) { takePhoto() }
                        )

                        if (batchDraft.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { finalizeBatch() }
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 54.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF252528))
                                        .border(1.5.dp, Color(0xFFF5F5F2), RoundedCornerShape(8.dp))
                                ) {
                                    lastThumb?.let {
                                        Image(
                                            bitmap = it.asImageBitmap(),
                                            contentDescription = "Last page",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(AccentRed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${batchDraft.size}", style = G1Type.monoLabel, color = Color.White)
                                    }
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Done", tint = Color.White)
                            }
                        } else {
                            CamBottomAction(Icons.Rounded.AutoFixHigh, "Smart") {
                                launchSmartScanner()
                            }
                        }
                    }
                }
            }

            if (showAllModes) {
                ModalBottomSheet(
                    onDismissRequest = { showAllModes = false },
                    containerColor = Color(0xFF141416),
                    contentColor = Color(0xFFF2F2EF)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("All scan modes", style = G1Type.displayCard, color = Color(0xFFF2F2EF))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ScanCaptureMode.entries.take(3).forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (mode == m) Color(0xFFF2F2EF) else Color(0xFF232326),
                                    contentColor = if (mode == m) Color(0xFF101011) else Color(0xFFF2F2EF),
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable {
                                        mode = m
                                        showAllModes = false
                                    }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                                        Text(m.label, style = G1Type.label)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ScanCaptureMode.entries.drop(3).forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (mode == m) Color(0xFFF2F2EF) else Color(0xFF232326),
                                    contentColor = if (mode == m) Color(0xFF101011) else Color(0xFFF2F2EF),
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable {
                                        mode = m
                                        showAllModes = false
                                    }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                                        Text(m.label, style = G1Type.label)
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF232326),
                                contentColor = Color(0xFFF2F2EF),
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable {
                                    showAllModes = false
                                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                                    Text("Import", style = G1Type.label)
                                }
                            }
                        }
                        G1PillButton(
                            text = "Smart Auto-Edge Scan",
                            icon = Icons.Rounded.AutoFixHigh,
                            inverted = true,
                            onClick = {
                                showAllModes = false
                                launchSmartScanner()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (capturing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000))
                        .padding(G1Spacing.xl),
                    contentAlignment = Alignment.Center
                ) {
                    G1LoadingState(label = "CLEANING PAGE")
                }
            }

            AnimatedVisibility(
                visible = qrResult != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x66000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { qrResult = null }
                )
            }

            AnimatedVisibility(
                visible = qrResult != null,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { (it * 0.65f).toInt() }
                ) + scaleIn(
                    animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.88f
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    animationSpec = tween(160),
                    targetOffsetY = { (it * 0.5f).toInt() }
                ) + scaleOut(
                    animationSpec = tween(160),
                    targetScale = 0.92f
                ) + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 128.dp)
            ) {
                qrResult?.let { qr ->
                    QrResultCard(
                        result = qr,
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("QR Code", qr.raw))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        },
                        onOpen = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qr.raw))) }
                        },
                        onShare = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, qr.raw)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share scan"))
                        },
                        onSaveNote = { onCreateNoteFromText("${qr.kind} (${qr.formatLabel})", qr.raw) },
                        onDismiss = { qrResult = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun CamTopIcon(icon: ImageVector, desc: String, active: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (active) Color(0xFFF5F5F2) else Color(0x991A1A1C),
        contentColor = if (active) Color(0xFF101011) else Color(0xFFF5F5F2),
        modifier = Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun CamBottomAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = Color(0xFFF5F5F2), modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = G1Type.label, color = Color(0xFFD0D0CC))
    }
}

@Composable
private fun QrResultCard(
    result: QrResult,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveNote: () -> Unit,
    onDismiss: () -> Unit
) {
    val badgeIcon = when (result.kind) {
        "UPI Payment" -> Icons.Rounded.Payments
        "Website Link" -> Icons.Rounded.Link
        "Wi-Fi Config" -> Icons.Rounded.Wifi
        "Email" -> Icons.Rounded.Email
        "Phone" -> Icons.Rounded.Phone
        "Contact Card" -> Icons.Rounded.ContactPhone
        else -> Icons.Rounded.QrCode2
    }
    var popped by remember(result.raw) { mutableStateOf(false) }
    LaunchedEffect(result.raw) { popped = true }
    val badgeScale by animateFloatAsState(
        targetValue = if (popped) 1f else 0.5f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "qrBadgeScale"
    )
    val colors = dev.anupam.g1axscan.core.designsystem.G1Theme.colors
    G1BentoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF34D399).copy(alpha = 0.16f),
                    contentColor = Color(0xFF34D399),
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer(scaleX = badgeScale, scaleY = badgeScale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(badgeIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
                Column {
                    Text(result.kind, style = G1Type.title, color = colors.onCardPrimary)
                    Text(result.formatLabel, style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = colors.onCardPrimaryMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(G1Spacing.sm))
        G1DottedDivider()
        Spacer(modifier = Modifier.height(G1Spacing.sm))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(G1Radius.md),
            color = colors.cardSubtle,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
        ) {
            Text(
                text = result.raw,
                style = G1Type.bodyMedium,
                color = colors.onCardPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        Spacer(modifier = Modifier.height(G1Spacing.md))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            QrAction(Icons.Rounded.ContentCopy, "Copy", onCopy)
            if (result.isUrl) QrAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open", onOpen)
            QrAction(Icons.Rounded.Share, "Share", onShare)
            QrAction(Icons.Rounded.EditNote, "Save", onSaveNote)
            QrAction(Icons.Rounded.Refresh, "Again", onDismiss)
        }
    }
}

@Composable
private fun QrAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = dev.anupam.g1axscan.core.designsystem.G1Theme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "qrActionScale"
    )
    Column(
        modifier = Modifier
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = colors.cardSubtle,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = G1Type.label, color = colors.onCardPrimary)
    }
}
