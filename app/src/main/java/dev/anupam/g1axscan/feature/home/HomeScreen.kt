package dev.anupam.g1axscan.feature.home

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterNone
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
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.ScanPageEntity
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1InfoSheet
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.ScanFilter
import dev.anupam.g1axscan.feature.notes.WorkspaceItemRow
import dev.anupam.g1axscan.feature.scan.ScanCaptureMode
import kotlinx.coroutines.launch
import java.util.UUID

private data class HomeAction(
    val label: String,
    val icon: ImageVector,
    val highlighted: Boolean = false,
    val onClick: () -> Unit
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
    val recent = remember(items) { items.take(10) }
    var showInfo by remember { mutableStateOf(false) }
    var menuTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var addPageTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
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
                .getOrDefault(ScanFilter.ENHANCE)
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

    val actions = remember {
        listOf(
            HomeAction("Single", Icons.Rounded.CenterFocusStrong, highlighted = true) { onOpenScanMode(ScanCaptureMode.SINGLE) },
            HomeAction("Batch", Icons.Rounded.FilterNone) { onOpenScanMode(ScanCaptureMode.BATCH) },
            HomeAction("ID Card", Icons.Rounded.Badge) { onOpenScanMode(ScanCaptureMode.ID_CARD) },
            HomeAction("QR Code", Icons.Rounded.QrCodeScanner) { onOpenScanMode(ScanCaptureMode.QR) },
            HomeAction("Book", Icons.Rounded.AutoStories) { onOpenScanMode(ScanCaptureMode.BOOK) },
            HomeAction("PDF Tools", Icons.Rounded.PictureAsPdf) { onOpenPdfTools() }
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
            G1BentoCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
            ) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    message = "Tap Single, Batch, ID Card, QR Code, or Book above to start.",
                    actionLabel = "Scan now",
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
                        addPageTarget = item
                        addPagesLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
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
