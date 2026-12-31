package dev.anupam.g1axscan.feature.scan

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1ScannerReticle
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun CropScreen(
    imagePath: String,
    initialRotation: Int,
    destFile: File,
    onCancel: () -> Unit,
    onCropped: (File, Int) -> Unit
) {
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    var rotation by remember { mutableIntStateOf(initialRotation) }
    var fitA4 by remember { mutableStateOf(false) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var detecting by remember { mutableStateOf(false) }
    var processing by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableIntStateOf(-1) }
    var autoRanOnce by remember { mutableStateOf(false) }
    val corners = remember {
        mutableStateListOf(
            PointF(0.02f, 0.02f),
            PointF(0.98f, 0.02f),
            PointF(0.98f, 0.98f),
            PointF(0.02f, 0.98f)
        )
    }

    LaunchedEffect(imagePath, rotation) {
        detecting = true
        val bmp = withContext(Dispatchers.Default) {
            val base = ImageEnhancer.decodeNormalized(imagePath, 1400) ?: return@withContext null
            if (rotation % 360 == 0) base else {
                val m = android.graphics.Matrix().apply { postRotate((rotation % 360).toFloat()) }
                val r = Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
                if (r != base) base.recycle()
                r
            }
        }
        previewBmp = bmp
        if (bmp != null && !autoRanOnce) {
            autoRanOnce = true
            val detected = withContext(Dispatchers.Default) {
                ImageEnhancer.detectDocumentBounds(bmp)
            }
            corners[0] = detected[0]
            corners[1] = detected[1]
            corners[2] = detected[2]
            corners[3] = detected[3]
        }
        detecting = false
    }

    val tlX by animateFloatAsState(corners[0].x, spring(stiffness = Spring.StiffnessMediumLow), label = "tlX")
    val tlY by animateFloatAsState(corners[0].y, spring(stiffness = Spring.StiffnessMediumLow), label = "tlY")
    val trX by animateFloatAsState(corners[1].x, spring(stiffness = Spring.StiffnessMediumLow), label = "trX")
    val trY by animateFloatAsState(corners[1].y, spring(stiffness = Spring.StiffnessMediumLow), label = "trY")
    val brX by animateFloatAsState(corners[2].x, spring(stiffness = Spring.StiffnessMediumLow), label = "brX")
    val brY by animateFloatAsState(corners[2].y, spring(stiffness = Spring.StiffnessMediumLow), label = "brY")
    val blX by animateFloatAsState(corners[3].x, spring(stiffness = Spring.StiffnessMediumLow), label = "blX")
    val blY by animateFloatAsState(corners[3].y, spring(stiffness = Spring.StiffnessMediumLow), label = "blY")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E0F))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.md, vertical = G1Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(G1Spacing.minTouch)
                    .clip(CircleShape)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFFF2F2EF)
                )
            }
            Text(
                text = "CROP",
                style = G1Type.displayCard,
                color = Color(0xFFF2F2EF)
            )
            Surface(
                modifier = Modifier
                    .size(G1Spacing.minTouch)
                    .clip(CircleShape)
                    .clickable(enabled = !processing && previewBmp != null) {
                        processing = true
                        scope.launch {
                            runCatching {
                                ImageEnhancer.warpPerspective(
                                    sourcePath = imagePath,
                                    destFile = destFile,
                                    normalizedCorners = corners.map { PointF(it.x, it.y) },
                                    rotationDeg = rotation,
                                    fitA4 = fitA4
                                )
                            }.onSuccess { out ->
                                onCropped(out, 0)
                            }.onFailure {
                                processing = false
                            }
                        }
                    },
                shape = CircleShape,
                color = Color(0xFFF2F2EF),
                contentColor = Color(0xFF101011)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Apply crop"
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(G1Spacing.lg)
                .onSizeChanged { containerSize = it },
            contentAlignment = Alignment.Center
        ) {
            val bmp = previewBmp
            if (bmp == null || processing) {
                G1LoadingState(label = if (processing) "WARPING PERSPECTIVE" else "LOADING PAGE")
            } else {
                val cw = containerSize.width.toFloat().coerceAtLeast(1f)
                val ch = containerSize.height.toFloat().coerceAtLeast(1f)
                val scale = min(cw / bmp.width, ch / bmp.height)
                val imgW = bmp.width * scale
                val imgH = bmp.height * scale
                val offX = (cw - imgW) / 2f
                val offY = (ch - imgH) / 2f

                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page to crop",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(imgW, imgH, offX, offY) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        val pts = corners.map { Offset(offX + it.x * imgW, offY + it.y * imgH) }
                                        val mids = (0..3).map { i ->
                                            val a = pts[i]
                                            val b = pts[(i + 1) % 4]
                                            Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                                        }
                                        val hitCorner = pts.indexOfFirst { hypot(it.x - pos.x, it.y - pos.y) < 72f }
                                        if (hitCorner >= 0) {
                                            activeHandle = hitCorner
                                        } else {
                                            val hitEdge = mids.indexOfFirst { hypot(it.x - pos.x, it.y - pos.y) < 72f }
                                            activeHandle = if (hitEdge >= 0) 10 + hitEdge else -1
                                        }
                                    },
                                    onDragEnd = { activeHandle = -1 },
                                    onDragCancel = { activeHandle = -1 },
                                    onDrag = { change, drag ->
                                        if (activeHandle == -1) return@detectDragGestures
                                        change.consume()
                                        val dx = drag.x / imgW
                                        val dy = drag.y / imgH
                                        if (activeHandle in 0..3) {
                                            val p = corners[activeHandle]
                                            corners[activeHandle] = PointF(
                                                (p.x + dx).coerceIn(0f, 1f),
                                                (p.y + dy).coerceIn(0f, 1f)
                                            )
                                        } else if (activeHandle in 10..13) {
                                            val edge = activeHandle - 10
                                            val i1 = edge
                                            val i2 = (edge + 1) % 4
                                            val p1 = corners[i1]
                                            val p2 = corners[i2]
                                            corners[i1] = PointF((p1.x + dx).coerceIn(0f, 1f), (p1.y + dy).coerceIn(0f, 1f))
                                            corners[i2] = PointF((p2.x + dx).coerceIn(0f, 1f), (p2.y + dy).coerceIn(0f, 1f))
                                        }
                                    }
                                )
                            }
                    ) {
                        val drawCorners = listOf(
                            PointF(if (activeHandle >= 0) corners[0].x else tlX, if (activeHandle >= 0) corners[0].y else tlY),
                            PointF(if (activeHandle >= 0) corners[1].x else trX, if (activeHandle >= 0) corners[1].y else trY),
                            PointF(if (activeHandle >= 0) corners[2].x else brX, if (activeHandle >= 0) corners[2].y else brY),
                            PointF(if (activeHandle >= 0) corners[3].x else blX, if (activeHandle >= 0) corners[3].y else blY)
                        )
                        val pts = drawCorners.map { Offset(offX + it.x * imgW, offY + it.y * imgH) }
                        val quad = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            lineTo(pts[1].x, pts[1].y)
                            lineTo(pts[2].x, pts[2].y)
                            lineTo(pts[3].x, pts[3].y)
                            close()
                        }
                        drawPath(quad, color = Color(0x28FFFFFF))
                        drawPath(quad, color = Color(0xFFF2F2EF), style = Stroke(width = 3.dp.toPx()))
                        pts.forEachIndexed { idx, pt ->
                            val isActive = activeHandle == idx
                            drawCircle(
                                color = if (isActive) AccentRed else Color(0xFFF2F2EF),
                                radius = if (isActive) 13.dp.toPx() else 10.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = Color(0xFF101011),
                                radius = 4.dp.toPx(),
                                center = pt
                            )
                        }
                        for (i in 0..3) {
                            val a = pts[i]
                            val b = pts[(i + 1) % 4]
                            val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                            drawCircle(
                                color = if (activeHandle == 10 + i) AccentRed else Color(0xFFF2F2EF),
                                radius = 6.dp.toPx(),
                                center = mid
                            )
                        }
                    }
                    if (detecting) {
                        G1ScannerReticle(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            showGrid = false,
                            scanning = true,
                            bracketColor = Color(0xFFF2F2EF),
                            beamColor = AccentRed
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.md, vertical = G1Spacing.sm),
            shape = RoundedCornerShape(G1Radius.pill),
            color = Color(0xFF1B1B1D),
            border = BorderStroke(1.dp, Color(0x2EFFFFFF))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.sm, vertical = G1Spacing.xs),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CropBarButton(Icons.AutoMirrored.Rounded.RotateLeft, "Left") {
                    rotation = (rotation + 270) % 360
                }
                CropBarButton(Icons.AutoMirrored.Rounded.RotateRight, "Right") {
                    rotation = (rotation + 90) % 360
                }
                CropBarButton(Icons.Rounded.AutoFixHigh, "Auto") {
                    previewBmp?.let { bmp ->
                        val detected = ImageEnhancer.detectDocumentBounds(bmp)
                        corners[0] = detected[0]
                        corners[1] = detected[1]
                        corners[2] = detected[2]
                        corners[3] = detected[3]
                    }
                }
                CropBarButton(Icons.Rounded.Fullscreen, "All") {
                    corners[0] = PointF(0f, 0f)
                    corners[1] = PointF(1f, 0f)
                    corners[2] = PointF(1f, 1f)
                    corners[3] = PointF(0f, 1f)
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(G1Radius.md))
                        .background(if (fitA4) Color(0xFFF2F2EF) else Color.Transparent)
                        .clickable { fitA4 = !fitA4 }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "A4",
                        style = G1Type.title,
                        color = if (fitA4) Color(0xFF101011) else Color(0xFFF2F2EF)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (fitA4) "On" else "Free",
                        style = G1Type.label,
                        color = if (fitA4) Color(0xFF444448) else Color(0xFFD0D0CC)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(G1Spacing.sm))
    }
}

@Composable
private fun CropBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color(0xFFF2F2EF),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = G1Type.label,
            color = Color(0xFFD0D0CC)
        )
    }
}
