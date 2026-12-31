package dev.anupam.g1axscan.feature.files

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.ItemType
import dev.anupam.g1axscan.core.data.ScanPageEntity
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1SearchBar
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateListOf
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.ScanFilter
import dev.anupam.g1axscan.feature.notes.WorkspaceItemRow
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun FilesScreen(
    container: G1Container,
    onOpenScan: () -> Unit,
    onAddFromCamera: (String) -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenItem: (WorkspaceItemEntity) -> Unit,
    onCreateDoc: () -> Unit,
    onCreateSheet: () -> Unit,
    onOpenAi: () -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    val allItems by container.repository.items.collectAsState(initial = emptyList())
    val allFolders by container.repository.folders.collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("All") }
    var visibleLimit by remember { mutableStateOf(12) }
    var menuTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var moveTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var tagTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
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

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawName = container.fileStore.getDisplayName(uri)
            val file = container.fileStore.copyUriToImport(uri, "pdf")
            if (file == null) {
                Toast.makeText(context, "Import failed", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (file.extension.equals("pdf", ignoreCase = true)) {
                val displayTitle = rawName?.substringBeforeLast('.')?.trim().takeUnless { it.isNullOrBlank() } ?: "Imported PDF"
                val pages = container.pdfEngine.getPageCount(file)
                val item = container.repository.registerPdf(displayTitle, file, pages)
                Toast.makeText(context, "PDF imported ($pages pages)", Toast.LENGTH_SHORT).show()
                onOpenItem(item)
            } else {
                val filter = runCatching { ScanFilter.valueOf(container.prefsStore.load().defaultFilter) }
                    .getOrDefault(ScanFilter.ENHANCE)
                val out = container.fileStore.newScanFile("enh", "jpg")
                val processed = runCatching { ImageEnhancer.applyFilterToFile(file.absolutePath, out, filter, 78, 0) }
                    .getOrDefault(file)
                val title = rawName?.substringBeforeLast('.')?.trim().takeUnless { it.isNullOrBlank() } ?: "Imported scan"
                val page = ScanPageEntity(
                    id = UUID.randomUUID().toString(),
                    itemId = "",
                    orderIndex = 0,
                    originalPath = file.absolutePath,
                    processedPath = processed.absolutePath,
                    filterName = filter.name,
                    filterStrength = 78
                )
                val item = container.repository.createScanItem(title, null, listOf(page))
                onOpenItem(item)
            }
        }
    }

    val filtered = remember(allItems, query, selectedType) {
        allItems.filter { item ->
            val typeOk = when (selectedType) {
                "Scans" -> item.itemType == ItemType.SCAN
                "Notes" -> item.itemType == ItemType.NOTE
                "Docs" -> item.itemType == ItemType.DOC
                "Sheets" -> item.itemType == ItemType.SHEET
                "PDF" -> item.itemType == ItemType.PDF
                else -> true
            }
            val queryOk = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.ocrText.contains(query, ignoreCase = true) ||
                item.tagsCsv.contains(query, ignoreCase = true)
            typeOk && queryOk
        }
    }

    showAddChoiceFor?.let { target ->
        Dialog(onDismissRequest = { showAddChoiceFor = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Add pages", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Camera", onClick = {
                        showAddChoiceFor = null
                        onAddFromCamera(target.id)
                    }, modifier = Modifier.weight(1f))
                    G1PillButton("Gallery", inverted = false, onClick = {
                        showAddChoiceFor = null
                        addPageTarget = target
                        addPagesLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    moveTarget?.let { target ->
        Dialog(onDismissRequest = { moveTarget = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Move to folder", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1PillButton("Root", inverted = target.folderId == null, onClick = {
                    scope.launch { container.repository.saveItem(target.copy(folderId = null)) }
                    moveTarget = null
                }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                allFolders.take(6).forEach { f ->
                    G1PillButton(f.name, inverted = target.folderId == f.id, onClick = {
                        scope.launch { container.repository.saveItem(target.copy(folderId = f.id)) }
                        moveTarget = null
                    }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                }
            }
        }
    }

    tagTarget?.let { target ->
        var csv by remember(target) { mutableStateOf(target.tagsCsv) }
        Dialog(onDismissRequest = { tagTarget = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Tags", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                OutlinedTextField(value = csv, onValueChange = { csv = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", onClick = { tagTarget = null }, inverted = false, modifier = Modifier.weight(1f))
                    G1PillButton("Save", onClick = {
                        scope.launch { container.repository.saveItem(target.copy(tagsCsv = csv)) }
                        tagTarget = null
                    }, modifier = Modifier.weight(1f))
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
            Text(
                text = "FILES",
                style = G1Type.displayPage,
                color = colors.textPrimary
            )
        }
        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPadding)) {
                Text("Tools & create", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    G1PillButton("PDF tools", icon = Icons.Rounded.PictureAsPdf, onClick = onOpenPdfTools, modifier = Modifier.weight(1f))
                    G1PillButton("Import PDF", icon = Icons.Rounded.FileUpload, inverted = false, onClick = {
                        importLauncher.launch(arrayOf("application/pdf", "image/*"))
                    }, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    G1PillButton("Doc", icon = Icons.Rounded.Description, inverted = false, onClick = onCreateDoc, modifier = Modifier.weight(1f))
                    G1PillButton("Sheet", icon = Icons.Rounded.GridOn, inverted = false, onClick = onCreateSheet, modifier = Modifier.weight(1f))
                    G1PillButton("AI", icon = Icons.Rounded.AutoAwesome, inverted = false, onClick = onOpenAi, modifier = Modifier.weight(1f))
                }
            }
        }
        item {
            G1SearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search local files, OCR, tags"
            )
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                listOf("All", "Scans", "PDF", "Notes", "Docs", "Sheets").forEach { label ->
                    G1FilterChip(
                        label = label,
                        selected = selectedType == label,
                        onClick = { selectedType = label }
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                G1EmptyState(
                    icon = Icons.Rounded.FolderOpen,
                    title = "No matching files",
                    message = "Everything stays offline on your device. No watermark, no account required.",
                    actionLabel = "Scan page",
                    onAction = onOpenScan
                )
            }
        } else {
            if (selectedIds.isNotEmpty()) {
                item {
                    G1BentoCard(
                        inverted = true,
                        contentPadding = PaddingValues(horizontal = G1Spacing.md, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.onCardInverted, modifier = Modifier.size(22.dp).clickable { selectedIds.clear() })
                                Text("${selectedIds.size} selected", style = G1Type.title, color = colors.onCardInverted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.md)) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = colors.onCardInverted, modifier = Modifier.size(22.dp).clickable {
                                    val targets = allItems.filter { it.id in selectedIds }
                                    selectedIds.clear()
                                    scope.launch { targets.forEach { container.repository.saveItem(it.copy(pinned = !it.pinned)) } }
                                })
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = AccentRed, modifier = Modifier.size(22.dp).clickable {
                                    val targets = allItems.filter { it.id in selectedIds }
                                    selectedIds.clear()
                                    scope.launch { targets.forEach { container.repository.deleteItem(it) } }
                                })
                            }
                        }
                    }
                }
            }
            items(filtered.take(visibleLimit), key = { it.id }) { item ->
                val isSel = item.id in selectedIds
                WorkspaceItemRow(
                    item = item,
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            if (isSel) selectedIds.remove(item.id) else selectedIds.add(item.id)
                        } else {
                            onOpenItem(item)
                        }
                    },
                    onLongClick = { if (isSel) selectedIds.remove(item.id) else selectedIds.add(item.id) },
                    selected = isSel,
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
                    onMove = {
                        menuTarget = null
                        moveTarget = item
                    },
                    onTags = {
                        menuTarget = null
                        tagTarget = item
                    },
                    onDelete = {
                        menuTarget = null
                        scope.launch { container.repository.deleteItem(item) }
                    }
                )
            }
            if (filtered.size > visibleLimit) {
                item {
                    G1PillButton(
                        text = "Load more (${filtered.size - visibleLimit} left)",
                        inverted = false,
                        onClick = { visibleLimit += 12 },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
