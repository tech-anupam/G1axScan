package dev.anupam.g1axscan.feature.scan

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.widget.Toast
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import dev.anupam.g1axscan.core.data.ScanPageEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1ScannerReticle
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.ScanFilter
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

@Composable
fun ScanScreen(
    container: G1Container,
    initialMode: ScanCaptureMode,
    targetFolderId: String?,
    onScanCreated: (String) -> Unit,
    onCreateNoteFromText: (String, String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = G1Theme.colors
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permRequestedOnce by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var gridOn by remember { mutableStateOf(container.prefsStore.load().gridOverlay) }
    var idSideBySide by remember { mutableStateOf(true) }
    var idFrontPath by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var qrResult by remember { mutableStateOf<QrResult?>(null) }
    var tiltRoll by remember { mutableFloatStateOf(0f) }
    var pendingCropRaw by remember { mutableStateOf<File?>(null) }
    val batchDraft = remember { mutableStateListOf<ScanPageEntity>() }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val disposed = remember { AtomicBoolean(false) }
    var docFilter by remember {
        mutableStateOf(
            runCatching { ScanFilter.valueOf(container.prefsStore.load().defaultFilter) }
                .getOrDefault(ScanFilter.ENHANCE)
        )
    }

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
                        val out = container.fileStore.newScanFile("mlkit", "jpg")
                        runCatching {
                            ImageEnhancer.applyFilterToFile(imported.absolutePath, out, ScanFilter.ORIGINAL, 70, 0)
                        }.onSuccess {
                            created.add(
                                ScanPageEntity(
                                    id = UUID.randomUUID().toString(),
                                    itemId = "",
                                    orderIndex = idx,
                                    originalPath = imported.absolutePath,
                                    processedPath = it.absolutePath,
                                    filterName = ScanFilter.ORIGINAL.name,
                                    filterStrength = 70
                                )
                            )
                        }
                    }
                    capturing = false
                    if (created.isNotEmpty()) {
                        val item = container.repository.createScanItem("Document scan", targetFolderId, created)
                        onScanCreated(item.id)
                    }
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            capturing = true
            scope.launch {
                val created = mutableListOf<ScanPageEntity>()
                uris.forEachIndexed { idx, uri ->
                    val imported = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEachIndexed
                    val processed = container.fileStore.newScanFile("enh", "jpg")
                    runCatching {
                        ImageEnhancer.applyFilterToFile(imported.absolutePath, processed, ScanFilter.ENHANCE, 68, 0)
                    }.onSuccess { out ->
                        created.add(
                            ScanPageEntity(
                                id = UUID.randomUUID().toString(),
                                itemId = "",
                                orderIndex = batchDraft.size + idx,
                                originalPath = imported.absolutePath,
                                processedPath = out.absolutePath,
                                filterName = ScanFilter.ENHANCE.name,
                                filterStrength = 68
                            )
                        )
                    }
                }
                capturing = false
                if (created.isNotEmpty()) {
                    val item = container.repository.createScanItem("Imported scan", targetFolderId, created)
                    onScanCreated(item.id)
                }
            }
        }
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
                Toast.makeText(context, "Smart scanner unavailable, use camera shutter below.", Toast.LENGTH_SHORT).show()
            }
    }

    fun finalizeBatch() {
        if (batchDraft.isEmpty()) return
        val snapshot = batchDraft.toList()
        batchDraft.clear()
        scope.launch {
            val title = if (mode == ScanCaptureMode.BOOK) "Book scan" else "Document scan"
            val item = container.repository.createScanItem(title, targetFolderId, snapshot)
            onScanCreated(item.id)
        }
    }

    fun takePhoto() {
        val capture = imageCaptureRef ?: return
        if (capturing) return
        capturing = true
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        val rawFile = container.fileStore.newScanFile("raw", "jpg")
        val opts = ImageCapture.OutputFileOptions.Builder(rawFile).build()
        capture.takePicture(
            opts,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        try {
                            when (mode) {
                                ScanCaptureMode.ID_CARD -> {
                                    val front = idFrontPath
                                    if (front == null) {
                                        idFrontPath = rawFile.absolutePath
                                        Toast.makeText(context, "Front captured. Flip and capture back.", Toast.LENGTH_SHORT).show()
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
                                        idFrontPath = null
                                        val item = container.repository.createScanItem("ID Card", targetFolderId, listOf(page))
                                        onScanCreated(item.id)
                                    }
                                }
                                ScanCaptureMode.BOOK -> {
                                    val left = container.fileStore.newScanFile("book_a", "jpg")
                                    val right = container.fileStore.newScanFile("book_b", "jpg")
                                    ImageEnhancer.splitBookSpread(rawFile.absolutePath, left, right)
                                    listOf(left, right).forEach { f ->
                                        val enhanced = container.fileStore.newScanFile("book_enh", "jpg")
                                        ImageEnhancer.applyFilterToFile(f.absolutePath, enhanced, ScanFilter.ENHANCE, 68, 0)
                                        batchDraft.add(
                                            ScanPageEntity(
                                                id = UUID.randomUUID().toString(),
                                                itemId = "",
                                                orderIndex = batchDraft.size,
                                                originalPath = f.absolutePath,
                                                processedPath = enhanced.absolutePath,
                                                filterName = ScanFilter.ENHANCE.name,
                                                filterStrength = 68
                                            )
                                        )
                                    }
                                    Toast.makeText(context, "Split into 2 pages (${batchDraft.size} total)", Toast.LENGTH_SHORT).show()
                                }
                                ScanCaptureMode.DOCUMENT -> {
                                    pendingCropRaw = rawFile
                                }
                                ScanCaptureMode.QR -> Unit
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "Capture failed", Toast.LENGTH_SHORT).show()
                        } finally {
                            capturing = false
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
            onCancel = { pendingCropRaw = null },
            onCropped = { croppedFile, rot ->
                pendingCropRaw = null
                capturing = true
                scope.launch {
                    val processed = container.fileStore.newScanFile("enh", "jpg")
                    runCatching {
                        ImageEnhancer.applyFilterToFile(croppedFile.absolutePath, processed, docFilter, 74, rot)
                    }.onSuccess { out ->
                        batchDraft.add(
                            ScanPageEntity(
                                id = UUID.randomUUID().toString(),
                                itemId = "",
                                orderIndex = batchDraft.size,
                                originalPath = croppedFile.absolutePath,
                                processedPath = out.absolutePath,
                                filterName = docFilter.name,
                                filterStrength = 74
                            )
                        )
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Filter failed", Toast.LENGTH_SHORT).show()
                    }
                    capturing = false
                }
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(
                start = G1Spacing.screenMargin,
                end = G1Spacing.screenMargin,
                top = G1Spacing.md,
                bottom = G1Spacing.dockClearance
            ),
        verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                Text(
                    text = "SCAN",
                    style = G1Type.displayPage,
                    color = colors.textPrimary
                )
                if (abs(tiltRoll) < 0.7f && hasCameraPerm && mode != ScanCaptureMode.QR) {
                    Text(
                        text = "LEVEL",
                        style = G1Type.monoLabel,
                        color = colors.textMuted
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                MiniCircleBtn(
                    icon = if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    active = flashOn,
                    desc = "Flash"
                ) { flashOn = !flashOn }
                MiniCircleBtn(
                    icon = if (gridOn) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                    active = gridOn,
                    desc = "Grid"
                ) { gridOn = !gridOn }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            ScanCaptureMode.entries.forEach { m ->
                G1FilterChip(
                    label = m.label,
                    selected = mode == m,
                    onClick = {
                        mode = m
                        qrResult = null
                        if (m != ScanCaptureMode.ID_CARD) idFrontPath = null
                    }
                )
            }
        }

        if (!hasCameraPerm) {
            val activity = context as? Activity
            val permanentlyDenied = permRequestedOnce &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            G1EmptyState(
                icon = Icons.Rounded.CameraAlt,
                title = "Camera access needed",
                message = if (permanentlyDenied) {
                    "Camera permission was disabled. Open app settings to allow Camera so you can scan documents, ID cards, books, and QR codes."
                } else {
                    "G1axScan requests camera permission only while scanning documents, ID cards, books, or QR codes."
                },
                actionLabel = if (permanentlyDenied) "Open settings" else "Grant camera",
                onAction = {
                    if (permanentlyDenied) {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    } else {
                        permLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            G1PillButton(
                text = "Import from gallery",
                icon = Icons.Rounded.PhotoLibrary,
                inverted = false,
                onClick = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(G1Radius.card))
                    .background(Color(0xFF0A0A0B))
                    .border(1.dp, colors.hairlineOnPrimary, RoundedCornerShape(G1Radius.card))
            ) {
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
                                    val img = runCatching { InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees) }.getOrNull()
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

                G1ScannerReticle(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (mode == ScanCaptureMode.QR) 52.dp else 28.dp,
                            vertical = if (mode == ScanCaptureMode.ID_CARD) 108.dp else 36.dp
                        ),
                    showGrid = gridOn,
                    scanning = mode == ScanCaptureMode.QR || capturing,
                    bracketColor = Color(0xFFF2F2EF),
                    beamColor = AccentRed
                )

                if (mode == ScanCaptureMode.BOOK) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(1.5.dp)
                            .fillMaxSize()
                            .padding(vertical = 48.dp)
                            .background(Color(0x99F2F2EF))
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(64.dp)
                    ) {
                        Text("PAGE A", style = G1Type.monoLabel, color = Color(0xFFF2F2EF))
                        Text("PAGE B", style = G1Type.monoLabel, color = Color(0xFFF2F2EF))
                    }
                }

                if (mode == ScanCaptureMode.ID_CARD) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp),
                        shape = CircleShape,
                        color = Color(0xCC0E0E0F)
                    ) {
                        Text(
                            text = if (idFrontPath == null) "STEP 1 / 2: FRONT SIDE" else "STEP 2 / 2: BACK SIDE",
                            style = G1Type.monoLabel,
                            color = Color(0xFFF2F2EF),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .clip(CircleShape)
                            .clickable { idSideBySide = !idSideBySide },
                        shape = CircleShape,
                        color = Color(0xCC0E0E0F)
                    ) {
                        Text(
                            text = if (idSideBySide) "Layout: Side by side" else "Layout: Top / Bottom",
                            style = G1Type.label,
                            color = Color(0xFFF2F2EF),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (mode == ScanCaptureMode.DOCUMENT) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val next = when (docFilter) {
                                        ScanFilter.ENHANCE -> ScanFilter.BW
                                        ScanFilter.BW -> ScanFilter.ORIGINAL
                                        else -> ScanFilter.ENHANCE
                                    }
                                    docFilter = next
                                    val cur = container.prefsStore.load()
                                    container.prefsStore.save(cur.copy(defaultFilter = next.name))
                                },
                            shape = CircleShape,
                            color = Color(0xD90E0E0F),
                            border = BorderStroke(1.dp, Color(0x33FFFFFF))
                        ) {
                            Text(
                                text = "Auto: ${docFilter.label}",
                                style = G1Type.label,
                                color = Color(0xFFF2F2EF),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { launchSmartScanner() },
                            shape = CircleShape,
                            color = Color(0xFFF2F2EF),
                            border = BorderStroke(1.dp, Color(0x33000000))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = Color(0xFF101011),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Smart Scan", style = G1Type.label, color = Color(0xFF101011))
                            }
                        }
                    }
                }

                if (capturing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99000000))
                            .padding(G1Spacing.xl),
                        contentAlignment = Alignment.Center
                    ) {
                        G1LoadingState(label = "ENHANCING CAPTURE")
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = qrResult != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(G1Spacing.md)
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
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qr.raw)))
                                }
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

            if (mode != ScanCaptureMode.QR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (batchDraft.isNotEmpty()) {
                        MiniCircleBtn(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            active = false,
                            desc = "Undo last"
                        ) {
                            val removed = batchDraft.removeAt(batchDraft.lastIndex)
                            File(removed.originalPath).delete()
                            File(removed.processedPath).delete()
                        }
                    } else {
                        MiniCircleBtn(
                            icon = Icons.Rounded.PhotoLibrary,
                            active = false,
                            desc = "Import images"
                        ) {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .border(3.dp, colors.textPrimary, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(colors.textPrimary)
                            .clickable(enabled = !capturing, role = Role.Button) { takePhoto() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (capturing) {
                            G1StatusDot(color = AccentRed, size = 12.dp)
                        }
                    }

                    if (batchDraft.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .height(52.dp)
                                .clip(CircleShape)
                                .clickable { finalizeBatch() },
                            shape = CircleShape,
                            color = colors.cardInverted,
                            contentColor = colors.onCardInverted
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${batchDraft.size}",
                                    style = G1Type.displayCard,
                                    color = colors.onCardInverted
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Review scan",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        MiniCircleBtn(
                            icon = Icons.Rounded.QrCodeScanner,
                            active = false,
                            desc = "QR mode"
                        ) { mode = ScanCaptureMode.QR }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCircleBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    desc: String,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    Surface(
        modifier = Modifier
            .size(G1Spacing.minTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = if (active) colors.cardInverted else colors.cardPrimary,
        contentColor = if (active) colors.onCardInverted else colors.onCardPrimary,
        border = BorderStroke(1.dp, if (active) colors.hairlineOnInverted else colors.hairlineOnPrimary)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = desc, modifier = Modifier.size(21.dp))
        }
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
    val colors = G1Theme.colors
    G1BentoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(G1Spacing.cardPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${result.kind} (${result.formatLabel})",
                style = G1Type.monoLabel,
                color = colors.onCardPrimaryMuted
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
            }
        }
        Spacer(modifier = Modifier.height(G1Spacing.xs))
        Text(
            text = result.raw,
            style = G1Type.bodyMedium,
            color = colors.onCardPrimary,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(G1Spacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            QrActionIcon(Icons.Rounded.ContentCopy, "Copy", onCopy)
            if (result.isUrl) {
                QrActionIcon(Icons.AutoMirrored.Rounded.OpenInNew, "Open", onOpen)
            }
            QrActionIcon(Icons.Rounded.Share, "Share", onShare)
            QrActionIcon(Icons.Rounded.EditNote, "Note", onSaveNote)
        }
    }
}

@Composable
private fun QrActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(G1Radius.sm))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = colors.onCardPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = G1Type.label, color = colors.onCardPrimaryMuted)
    }
}
