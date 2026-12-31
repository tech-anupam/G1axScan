package dev.anupam.g1axscan.feature.home

import android.os.StatFs
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1InfoSheet
import dev.anupam.g1axscan.core.designsystem.G1ScannerReticle
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.feature.notes.WorkspaceItemRow
import dev.anupam.g1axscan.feature.scan.ScanCaptureMode
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HomeAction(
    val label: String,
    val icon: ImageVector,
    val highlighted: Boolean = false,
    val onClick: () -> Unit
)

private data class StorageSnapshot(
    val freeGb: String,
    val totalGb: String,
    val usedFraction: Float
)

@Composable
fun HomeScreen(
    container: G1Container,
    onOpenScanMode: (ScanCaptureMode) -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenItem: (WorkspaceItemEntity) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = G1Theme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by container.repository.items.collectAsState(initial = emptyList())
    val recent = remember(items) { items.take(5) }
    var showInfo by remember { mutableStateOf(false) }
    var menuTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }

    val today = remember {
        LocalDate.now()
            .format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.ENGLISH))
            .uppercase(Locale.ENGLISH)
    }
    val storage = remember(context) { readStorageSnapshot(context.filesDir.path) }
    val appBytes = remember(items) { container.repository.storageBreakdown().totalAppBytes }

    val actions = remember {
        listOf(
            HomeAction("Document", Icons.Rounded.CenterFocusStrong, highlighted = true) { onOpenScanMode(ScanCaptureMode.DOCUMENT) },
            HomeAction("ID Card", Icons.Rounded.Badge) { onOpenScanMode(ScanCaptureMode.ID_CARD) },
            HomeAction("QR Code", Icons.Rounded.QrCodeScanner) { onOpenScanMode(ScanCaptureMode.QR) },
            HomeAction("Book", Icons.Rounded.AutoStories) { onOpenScanMode(ScanCaptureMode.BOOK) },
            HomeAction("PDF Tools", Icons.Rounded.PictureAsPdf) { onOpenPdfTools() },
            HomeAction("AI Notes", Icons.Rounded.AutoAwesome) { onOpenAi() }
        )
    }

    if (showInfo) {
        G1InfoSheet(onDismiss = { showInfo = false })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = G1Spacing.screenMargin,
            end = G1Spacing.screenMargin,
            top = G1Spacing.lg,
            bottom = G1Spacing.dockClearance
        ),
        verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                    ) {
                        Text(
                            text = "G1AXSCAN",
                            style = G1Type.displayHero,
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                        G1StatusDot(size = 8.dp)
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Text(
                        text = "$today  |  OFFLINE READY",
                        style = G1Type.monoLabel,
                        color = colors.textMuted
                    )
                }
                Surface(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { showInfo = true },
                    shape = CircleShape,
                    color = colors.cardPrimary,
                    contentColor = colors.onCardPrimary,
                    border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About and links",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
            ) {
                G1BentoCard(
                    modifier = Modifier
                        .weight(1.08f)
                        .height(184.dp),
                    inverted = true,
                    contentPadding = PaddingValues(G1Spacing.cardPadding),
                    onClick = { onOpenScanMode(ScanCaptureMode.DOCUMENT) }
                ) {
                    Text(
                        text = "SCAN",
                        style = G1Type.displayMetric,
                        color = colors.onCardInverted
                    )
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        G1ScannerReticle(
                            modifier = Modifier.size(84.dp),
                            bracketColor = colors.onCardInverted,
                            beamColor = colors.accent
                        )
                    }
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Text(
                        text = "DOC / ID / QR / BOOK",
                        style = G1Type.monoLabel.copy(fontSize = 10.sp, letterSpacing = 0.2.sp),
                        color = colors.onCardInvertedMuted,
                        maxLines = 1
                    )
                }

                Column(
                    modifier = Modifier.weight(0.92f),
                    verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
                ) {
                    G1BentoCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(102.dp),
                        contentPadding = PaddingValues(horizontal = G1Spacing.cardPadding, vertical = 12.dp),
                        onClick = onOpenSettings
                    ) {
                        Text(
                            text = "${storage.freeGb} GB",
                            style = G1Type.displayCard,
                            color = colors.onCardPrimary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        StorageBars(usedFraction = storage.usedFraction)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "APP ${FileStore.formatBytes(appBytes)}",
                            style = G1Type.monoLabel,
                            color = colors.onCardPrimaryMuted,
                            maxLines = 1
                        )
                    }

                    G1BentoCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(70.dp),
                        contentPadding = PaddingValues(horizontal = G1Spacing.cardPadding, vertical = 10.dp),
                        onClick = { onOpenScanMode(ScanCaptureMode.DOCUMENT) }
                    ) {
                        Text(
                            text = "EN / HI",
                            style = G1Type.displayCard,
                            color = colors.onCardPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Offline OCR",
                            style = G1Type.caption,
                            color = colors.onCardPrimaryMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            G1BentoCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
            ) {
                Text(
                    text = "Scan studio",
                    style = G1Type.displayCard,
                    color = colors.onCardPrimary
                )
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(G1Spacing.md)) {
                    actions.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            rowItems.forEach { action ->
                                QuickActionCircle(action = action, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent",
                style = G1Type.displayPage,
                color = colors.textPrimary,
                modifier = Modifier.padding(top = G1Spacing.sm)
            )
        }

        if (recent.isEmpty()) {
            item {
                G1EmptyState(
                    icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    title = "No scans yet",
                    message = "Captured documents, ID cards, and books appear here with zero watermark.",
                    actionLabel = "Open scanner",
                    onAction = { onOpenScanMode(ScanCaptureMode.DOCUMENT) }
                )
            }
        } else {
            items(recent, key = { it.id }) { item ->
                WorkspaceItemRow(
                    item = item,
                    onClick = { onOpenItem(item) },
                    expanded = menuTarget?.id == item.id,
                    onOpenMenu = { menuTarget = item },
                    onDismissMenu = { menuTarget = null },
                    onTogglePin = {
                        menuTarget = null
                        scope.launch { container.repository.saveItem(item.copy(pinned = !item.pinned)) }
                    },
                    onMove = { menuTarget = null },
                    onTags = { menuTarget = null },
                    onDelete = {
                        menuTarget = null
                        scope.launch { container.repository.deleteItem(item) }
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickActionCircle(
    action: HomeAction,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    val bg = if (action.highlighted) colors.cardInverted else colors.cardSubtle
    val fg = if (action.highlighted) colors.onCardInverted else colors.onCardPrimary
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = action.onClick),
            shape = CircleShape,
            color = bg,
            contentColor = fg,
            border = BorderStroke(
                1.dp,
                if (action.highlighted) colors.hairlineOnInverted else colors.hairlineOnPrimary
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(G1Spacing.sm))
        Text(
            text = action.label,
            style = G1Type.label,
            color = colors.onCardPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StorageBars(usedFraction: Float) {
    val colors = G1Theme.colors
    val heights = listOf(0.28f, 0.45f, 0.35f, 0.6f, 0.42f, 0.52f, usedFraction.coerceIn(0.2f, 1f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEachIndexed { index, ratio ->
            val isActive = index == heights.lastIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((26f * ratio).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isActive) colors.barActive else colors.barInactive)
            )
        }
    }
}

private fun readStorageSnapshot(path: String): StorageSnapshot {
    return runCatching {
        val stat = StatFs(path)
        val total = stat.totalBytes.toDouble()
        val avail = stat.availableBytes.toDouble()
        val gb = 1024.0 * 1024.0 * 1024.0
        val freeText = String.format(Locale.ENGLISH, "%.1f", avail / gb)
        val totalText = String.format(Locale.ENGLISH, "%.0f", total / gb)
        val used = if (total > 0.0) ((total - avail) / total).toFloat() else 0.25f
        StorageSnapshot(freeGb = freeText, totalGb = totalText, usedFraction = used)
    }.getOrElse {
        StorageSnapshot(freeGb = "--", totalGb = "--", usedFraction = 0.25f)
    }
}
