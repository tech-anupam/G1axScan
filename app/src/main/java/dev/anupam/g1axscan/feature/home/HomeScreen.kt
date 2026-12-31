package dev.anupam.g1axscan.feature.home

import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import dev.anupam.g1axscan.core.data.ScanPageEntity
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DonateDialog
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1InfoSheet
import dev.anupam.g1axscan.core.designsystem.G1ScannerReticle
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.ScanFilter
import dev.anupam.g1axscan.feature.notes.WorkspaceItemRow
import dev.anupam.g1axscan.feature.scan.ScanCaptureMode
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private data class HomeAction(
    val label: String,
    val icon: ImageVector,
    val highlighted: Boolean = false,
    val onClick: () -> Unit
)

private data class StorageSnapshot(
    val freeGb: String,
    val usedFraction: Float
)

@Composable
fun HomeScreen(
    container: G1Container,
    onOpenScanMode: (ScanCaptureMode) -> Unit,
    onAddFromCamera: (String) -> Unit,
    onOpenFiles: () -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenTargetKb: () -> Unit,
    onOpenSignatureStudio: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenItem: (WorkspaceItemEntity) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = G1Theme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by container.repository.items.collectAsState(initial = emptyList())
    var visibleLimit by remember { mutableStateOf(8) }
    val recent = remember(items, visibleLimit) { items.take(visibleLimit) }
    val draftCount = remember(items) { container.scanDraftStore.load()?.count ?: 0 }
    var showInfo by remember { mutableStateOf(false) }
    var showDonate by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val prefs = container.prefsStore.load()
        val nextCount = prefs.launchCount + 1
        val now = System.currentTimeMillis()
        val elapsed = now - prefs.lastDonatePromptAt
        val due = nextCount >= 3 && elapsed > 18L * 60L * 60L * 1000L && (nextCount % 2 == 1)
        container.prefsStore.save(
            prefs.copy(
                launchCount = nextCount,
                lastDonatePromptAt = if (due) now else prefs.lastDonatePromptAt
            )
        )
        if (due) {
            kotlinx.coroutines.delay(1400L)
            showDonate = true
        }
    }
    var menuTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var addPageTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var showAddChoiceFor by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val addPagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        val target = addPageTarget
        addPageTarget = null
        if (target == null || uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val existing = container.repository.getPages(target.id).toMutableList()
            val filter = runCatching { ScanFilter.valueOf(container.prefsStore.load().defaultFilter) }
                .getOrDefault(ScanFilter.ORIGINAL)
            uris.forEach { uri ->
                val imp = container.fileStore.copyUriToImport(uri, "jpg") ?: return@forEach
                val out = container.fileStore.newScanFile("enh", "jpg")
                runCatching {
                    ImageEnhancer.applyFilterToFile(imp.absolutePath, out, filter, 78, 0)
                }.onSuccess { f ->
                    existing.add(
                        ScanPageEntity(
                            id = UUID.randomUUID().toString(),
                            itemId = target.id,
                            orderIndex = existing.size,
                            originalPath = imp.absolutePath,
                            processedPath = f.absolutePath,
                            filterName = filter.name,
                            filterStrength = 78
                        )
                    )
                }
            }
            container.repository.updateScanPages(target.id, existing)
            Toast.makeText(context, "Added ${uris.size} page(s)", Toast.LENGTH_SHORT).show()
            onOpenItem(target)
        }
    }

    val today = remember {
        LocalDate.now()
            .format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy", Locale.ENGLISH))
            .uppercase(Locale.ENGLISH)
    }
    val storage = remember(context) { readStorageSnapshot(context.filesDir.path) }
    val appBytes = remember(items) { container.repository.storageBreakdown().totalAppBytes }

    val actions = remember {
        listOf(
            HomeAction("Document", Icons.Rounded.CenterFocusStrong, highlighted = true) { onOpenScanMode(ScanCaptureMode.SINGLE) },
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

    if (showDonate) {
        G1DonateDialog(onDismiss = { showDonate = false })
    }

    showAddChoiceFor?.let { target ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { showAddChoiceFor = null }) {
            G1BentoCard(contentPadding = PaddingValues(20.dp)) {
                Text("Add pages", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(target.title, style = G1Type.monoLabel, color = colors.onCardPrimaryMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    dev.anupam.g1axscan.core.designsystem.G1PillButton(
                        text = "Camera",
                        icon = Icons.Rounded.CenterFocusStrong,
                        onClick = {
                            showAddChoiceFor = null
                            onAddFromCamera(target.id)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    dev.anupam.g1axscan.core.designsystem.G1PillButton(
                        text = "Gallery",
                        icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                        inverted = false,
                        onClick = {
                            showAddChoiceFor = null
                            addPageTarget = target
                            addPagesLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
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
                        text = today,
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
                    onClick = { onOpenScanMode(ScanCaptureMode.SINGLE) }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            ScanCaptureMode.SINGLE to Icons.Rounded.CenterFocusStrong,
                            ScanCaptureMode.ID_CARD to Icons.Rounded.Badge,
                            ScanCaptureMode.QR to Icons.Rounded.QrCodeScanner,
                            ScanCaptureMode.BOOK to Icons.Rounded.AutoStories
                        ).forEach { (m, ic) ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.onCardInverted.copy(alpha = 0.08f))
                                    .clickable { onOpenScanMode(m) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = ic,
                                    contentDescription = m.label,
                                    tint = colors.onCardInverted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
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
                        onClick = {
                            if (draftCount > 0) onOpenScanMode(ScanCaptureMode.BATCH) else onOpenFiles()
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (draftCount > 0) "DRAFT $draftCount" else "${items.size} ITEMS",
                                style = G1Type.displayCard,
                                color = colors.onCardPrimary,
                                maxLines = 1
                            )
                            if (draftCount > 0) G1StatusDot(size = 8.dp)
                        }
                        Text(
                            text = if (draftCount > 0) "Tap to resume" else "${items.count { it.itemType.name == "PDF" }} PDF  |  ${items.count { it.itemType.name == "SCAN" }} Scans",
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
            ) {
                dev.anupam.g1axscan.core.designsystem.G1PillButton(
                    text = "Sign Studio",
                    icon = Icons.Rounded.Draw,
                    inverted = false,
                    onClick = onOpenSignatureStudio,
                    modifier = Modifier.weight(1f)
                )
                dev.anupam.g1axscan.core.designsystem.G1PillButton(
                    text = "Target KB",
                    icon = Icons.Rounded.Compress,
                    inverted = false,
                    onClick = onOpenTargetKb,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedIds.isNotEmpty()) {
            item {
                G1BentoCard(
                    inverted = true,
                    contentPadding = PaddingValues(horizontal = G1Spacing.md, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear selection",
                                tint = colors.onCardInverted,
                                modifier = Modifier.size(22.dp).clickable { selectedIds.clear() }
                            )
                            Text("${selectedIds.size} selected", style = G1Type.title, color = colors.onCardInverted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (selectedIds.size == items.size) "None" else "All",
                                style = G1Type.monoLabel,
                                color = colors.onCardInverted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        if (selectedIds.size == items.size) {
                                            selectedIds.clear()
                                        } else {
                                            selectedIds.clear()
                                            selectedIds.addAll(items.map { it.id })
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Pin selected",
                                tint = colors.onCardInverted,
                                modifier = Modifier.size(24.dp).clickable {
                                    val targets = items.filter { it.id in selectedIds }
                                    selectedIds.clear()
                                    scope.launch {
                                        targets.forEach { container.repository.saveItem(it.copy(pinned = !it.pinned)) }
                                    }
                                }
                            )
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete selected",
                                tint = AccentRed,
                                modifier = Modifier.size(24.dp).clickable {
                                    val targets = items.filter { it.id in selectedIds }
                                    selectedIds.clear()
                                    scope.launch {
                                        targets.forEach { container.repository.deleteItem(it) }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = G1Spacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent",
                    style = G1Type.displayPage,
                    color = colors.textPrimary
                )
                if (recent.isNotEmpty() && selectedIds.isEmpty()) {
                    Text(
                        text = "Hold to select",
                        style = G1Type.monoLabel,
                        color = colors.textMuted
                    )
                }
            }
        }

        if (recent.isEmpty()) {
            item {
                G1EmptyState(
                    icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    title = "No scans yet",
                    message = "Captured documents, ID cards, and books appear here with zero watermark.",
                    actionLabel = "Open scanner",
                    onAction = { onOpenScanMode(ScanCaptureMode.SINGLE) }
                )
            }
        } else {
            items(recent, key = { it.id }) { item ->
                val isSelected = item.id in selectedIds
                WorkspaceItemRow(
                    item = item,
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                        } else {
                            onOpenItem(item)
                        }
                    },
                    onLongClick = {
                        if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                    },
                    selected = isSelected,
                    onQuickAddPages = {
                        showAddChoiceFor = item
                    },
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
            if (items.size > recent.size) {
                item {
                    dev.anupam.g1axscan.core.designsystem.G1PillButton(
                        text = "Load more (${items.size - recent.size} left)",
                        inverted = false,
                        onClick = { visibleLimit += 10 },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
        val used = if (total > 0.0) ((total - avail) / total).toFloat() else 0.25f
        StorageSnapshot(freeGb = freeText, usedFraction = used)
    }.getOrElse {
        StorageSnapshot(freeGb = "--", usedFraction = 0.25f)
    }
}
