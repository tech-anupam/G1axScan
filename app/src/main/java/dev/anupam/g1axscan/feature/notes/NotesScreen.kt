package dev.anupam.g1axscan.feature.notes

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.data.FolderEntity
import dev.anupam.g1axscan.core.data.ItemType
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1AddFolderCard
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1FolderCard
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1SearchBar
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NotesScreen(
    container: G1Container,
    onOpenItem: (WorkspaceItemEntity) -> Unit,
    onCreateNote: (String?) -> Unit,
    onCreateDoc: (String?) -> Unit,
    onCreateSheet: (String?) -> Unit,
    onScanIntoFolder: (String?) -> Unit
) {
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    val allFolders by container.repository.folders.collectAsState(initial = emptyList())
    val allItems by container.repository.items.collectAsState(initial = emptyList())

    var currentFolderId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showNewFolder by remember { mutableStateOf(false) }
    var folderMenuTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var renameFolderTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var moveFolderTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var itemMenuTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var moveItemTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var tagItemTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }

    val folderMap = remember(allFolders) { allFolders.associateBy { it.id } }
    val breadcrumb = remember(currentFolderId, folderMap) {
        buildList {
            var cursor = currentFolderId
            val guard = mutableSetOf<String>()
            while (cursor != null && guard.add(cursor)) {
                val f = folderMap[cursor] ?: break
                add(f)
                cursor = f.parentId
            }
        }.reversed()
    }

    val childFolders = remember(allFolders, currentFolderId, query, selectedFilter) {
        allFolders.filter { f ->
            val parentOk = if (query.isNotBlank()) true else f.parentId == currentFolderId
            val queryOk = query.isBlank() || f.name.contains(query, ignoreCase = true)
            val pinOk = selectedFilter != "Pinned" || f.pinned
            parentOk && queryOk && pinOk
        }
    }

    val visibleItems = remember(allItems, currentFolderId, query, selectedFilter) {
        allItems.filter { it ->
            val parentOk = if (query.isNotBlank()) true else it.folderId == currentFolderId
            val queryOk = query.isBlank() ||
                it.title.contains(query, ignoreCase = true) ||
                it.ocrText.contains(query, ignoreCase = true) ||
                it.tagsCsv.contains(query, ignoreCase = true)
            val pinOk = selectedFilter != "Pinned" || it.pinned
            val tagOk = selectedFilter != "Tags" || it.tagsCsv.isNotBlank()
            parentOk && queryOk && pinOk && tagOk
        }
    }

    fun folderFileCount(folderId: String): Int {
        val direct = allItems.count { it.folderId == folderId }
        val sub = allFolders.filter { it.parentId == folderId }.sumOf { folderFileCount(it.id) }
        return direct + sub
    }

    if (showNewFolder) {
        var name by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showNewFolder = false }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                val levelLabel = when (breadcrumb.size) {
                    0 -> "New Subject"
                    1 -> "New Chapter"
                    2 -> "New Topic"
                    else -> "New Subfolder"
                }
                Text(levelLabel, style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", onClick = { showNewFolder = false }, inverted = false, modifier = Modifier.weight(1f))
                    G1PillButton("Create", onClick = {
                        scope.launch { container.repository.createFolder(name, currentFolderId) }
                        showNewFolder = false
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    renameFolderTarget?.let { target ->
        var name by remember(target) { mutableStateOf(target.name) }
        Dialog(onDismissRequest = { renameFolderTarget = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Rename folder", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", onClick = { renameFolderTarget = null }, inverted = false, modifier = Modifier.weight(1f))
                    G1PillButton("Save", onClick = {
                        scope.launch { container.repository.renameFolder(target, name) }
                        renameFolderTarget = null
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    moveFolderTarget?.let { target ->
        Dialog(onDismissRequest = { moveFolderTarget = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Move folder", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1PillButton("Root (Top level)", inverted = target.parentId == null, onClick = {
                    scope.launch { container.repository.moveFolder(target, null) }
                    moveFolderTarget = null
                }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                allFolders.filter { it.id != target.id }.take(6).forEach { dest ->
                    G1PillButton(dest.name, inverted = target.parentId == dest.id, onClick = {
                        scope.launch { container.repository.moveFolder(target, dest.id) }
                        moveFolderTarget = null
                    }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                }
            }
        }
    }

    moveItemTarget?.let { target ->
        Dialog(onDismissRequest = { moveItemTarget = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Move item", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1PillButton("Root (No folder)", inverted = target.folderId == null, onClick = {
                    scope.launch { container.repository.saveItem(target.copy(folderId = null)) }
                    moveItemTarget = null
                }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                allFolders.take(6).forEach { dest ->
                    G1PillButton(dest.name, inverted = target.folderId == dest.id, onClick = {
                        scope.launch { container.repository.saveItem(target.copy(folderId = dest.id)) }
                        moveItemTarget = null
                    }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                }
            }
        }
    }

    tagItemTarget?.let { target ->
        var csv by remember(target) { mutableStateOf(target.tagsCsv) }
        Dialog(onDismissRequest = { tagItemTarget = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Edit tags", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text("Comma separated, e.g. exam, unit2, important", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                OutlinedTextField(value = csv, onValueChange = { csv = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", onClick = { tagItemTarget = null }, inverted = false, modifier = Modifier.weight(1f))
                    G1PillButton("Save", onClick = {
                        scope.launch { container.repository.saveItem(target.copy(tagsCsv = csv)) }
                        tagItemTarget = null
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    val folderEntries = remember(childFolders) {
        val list = mutableListOf<FolderEntity?>(null)
        list.addAll(childFolders)
        list.chunked(2)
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (currentFolderId != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Up folder",
                            tint = colors.textPrimary,
                            modifier = Modifier
                                .size(G1Spacing.minTouch)
                                .clickable { currentFolderId = folderMap[currentFolderId]?.parentId }
                                .padding(12.dp)
                        )
                    }
                    Text(
                        text = breadcrumb.lastOrNull()?.name?.uppercase() ?: "NOTES",
                        style = G1Type.displayPage,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = "New folder",
                    tint = colors.textPrimary,
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clickable { showNewFolder = true }
                        .padding(12.dp)
                )
            }
            if (breadcrumb.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Root",
                        style = G1Type.monoLabel,
                        color = colors.textMuted,
                        modifier = Modifier.clickable { currentFolderId = null }
                    )
                    breadcrumb.forEach { node ->
                        Text(" > ", style = G1Type.monoLabel, color = colors.textMuted)
                        Text(
                            text = node.name,
                            style = G1Type.monoLabel,
                            color = if (node.id == currentFolderId) colors.textPrimary else colors.textMuted,
                            modifier = Modifier.clickable { currentFolderId = node.id }
                        )
                    }
                }
            }
        }

        item {
            G1SearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search subjects, notes, OCR, tags"
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
            ) {
                listOf("All", "Pinned", "Tags").forEach { label ->
                    G1FilterChip(
                        label = label,
                        selected = selectedFilter == label,
                        onClick = { selectedFilter = label }
                    )
                }
                G1FilterChip("+ Note", selected = false, onClick = { onCreateNote(currentFolderId) })
                G1FilterChip("+ Doc", selected = false, onClick = { onCreateDoc(currentFolderId) })
                G1FilterChip("+ Sheet", selected = false, onClick = { onCreateSheet(currentFolderId) })
                G1FilterChip("+ Scan", selected = false, onClick = { onScanIntoFolder(currentFolderId) })
            }
        }

        items(folderEntries) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
            ) {
                pair.forEach { folder ->
                    if (folder == null) {
                        val sub = when (breadcrumb.size) {
                            0 -> "New Subject"
                            1 -> "New Chapter"
                            2 -> "New Topic"
                            else -> "New Subfolder"
                        }
                        G1AddFolderCard(
                            title = "Add new",
                            subtitle = sub,
                            onClick = { showNewFolder = true },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Column(modifier = Modifier.weight(1f)) {
                            G1FolderCard(
                                title = folder.name,
                                fileCount = folderFileCount(folder.id),
                                pinned = folder.pinned,
                                onClick = { currentFolderId = folder.id }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "Options",
                                    style = G1Type.monoLabel,
                                    color = colors.textMuted,
                                    modifier = Modifier
                                        .clickable { folderMenuTarget = folder }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                                DropdownMenu(
                                    expanded = folderMenuTarget?.id == folder.id,
                                    onDismissRequest = { folderMenuTarget = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (folder.pinned) "Unpin" else "Pin") },
                                        onClick = {
                                            folderMenuTarget = null
                                            scope.launch { container.repository.toggleFolderPin(folder) }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        onClick = {
                                            folderMenuTarget = null
                                            renameFolderTarget = folder
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move") },
                                        onClick = {
                                            folderMenuTarget = null
                                            moveFolderTarget = folder
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        onClick = {
                                            folderMenuTarget = null
                                            scope.launch { container.repository.deleteFolder(folder) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (visibleItems.isNotEmpty()) {
            item {
                Text(
                    text = "Items",
                    style = G1Type.displayCard,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = G1Spacing.sm)
                )
            }
            items(visibleItems, key = { it.id }) { item ->
                WorkspaceItemRow(
                    item = item,
                    onClick = { onOpenItem(item) },
                    expanded = itemMenuTarget?.id == item.id,
                    onOpenMenu = { itemMenuTarget = item },
                    onDismissMenu = { itemMenuTarget = null },
                    onTogglePin = {
                        itemMenuTarget = null
                        scope.launch { container.repository.saveItem(item.copy(pinned = !item.pinned)) }
                    },
                    onMove = {
                        itemMenuTarget = null
                        moveItemTarget = item
                    },
                    onTags = {
                        itemMenuTarget = null
                        tagItemTarget = item
                    },
                    onDelete = {
                        itemMenuTarget = null
                        scope.launch { container.repository.deleteItem(item) }
                    }
                )
            }
        } else if (childFolders.isEmpty() && currentFolderId != null) {
            item {
                G1EmptyState(
                    icon = Icons.Rounded.EditNote,
                    title = "Topic is empty",
                    message = "Add a note, scan, doc, or sheet directly into this folder.",
                    actionLabel = "New note",
                    onAction = { onCreateNote(currentFolderId) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkspaceItemRow(
    item: WorkspaceItemEntity,
    onClick: () -> Unit,
    expanded: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onTogglePin: () -> Unit,
    onMove: () -> Unit,
    onTags: () -> Unit,
    onDelete: () -> Unit,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onQuickAddPages: (() -> Unit)? = null
) {
    val colors = G1Theme.colors
    var thumb by remember(item.filePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.filePath, item.type) {
        if (item.itemType == ItemType.SCAN && item.filePath.isNotBlank()) {
            thumb = withContext(Dispatchers.Default) {
                ImageEnhancer.decodeNormalized(item.filePath, 160)
            }
        }
    }
    val icon = when (item.itemType) {
        ItemType.SCAN -> Icons.Rounded.QrCodeScanner
        ItemType.NOTE -> Icons.Rounded.EditNote
        ItemType.DOC -> Icons.Rounded.Description
        ItemType.SHEET -> Icons.Rounded.GridOn
        ItemType.PDF -> Icons.Rounded.PictureAsPdf
    }
    G1BentoCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(G1Radius.card))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        inverted = selected,
        contentPadding = PaddingValues(horizontal = G1Spacing.md, vertical = 12.dp)
    ) {
        val fg = if (selected) colors.onCardInverted else colors.onCardPrimary
        val fgMuted = if (selected) colors.onCardInvertedMuted else colors.onCardPrimaryMuted
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(G1Radius.sm),
                color = if (selected) colors.onCardInverted.copy(alpha = 0.14f) else colors.cardSubtle,
                modifier = Modifier.size(width = 44.dp, height = 52.dp)
            ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = item.itemType.label,
                        tint = fg,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(G1Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.pinned) G1StatusDot(size = 6.dp)
                    Text(
                        text = item.title,
                        style = G1Type.title,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val meta = buildString {
                    append(item.itemType.label.uppercase())
                    if (item.pageCount > 0) append("  |  ${item.pageCount}p")
                    append("  |  ${FileStore.formatBytes(item.sizeBytes)}")
                }
                Text(meta, style = G1Type.monoLabel, color = fgMuted)
                if (item.tags.isNotEmpty()) {
                    Text(
                        text = item.tags.joinToString("  #") { it }.let { "#$it" },
                        style = G1Type.caption,
                        color = fgMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = fg,
                    modifier = Modifier.size(28.dp).padding(end = 4.dp)
                )
            } else {
                if (item.itemType == ItemType.SCAN && onQuickAddPages != null) {
                    Surface(
                        shape = CircleShape,
                        color = colors.cardSubtle,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onQuickAddPages)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add pages",
                                tint = fg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Box {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = fgMuted,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenMenu)
                            .padding(9.dp)
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = onDismissMenu,
                        containerColor = colors.cardPrimary
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, tint = colors.onCardPrimary) },
                            text = { Text(if (item.pinned) "Unpin" else "Pin", color = colors.onCardPrimary) },
                            onClick = onTogglePin
                        )
                        if (item.itemType == ItemType.SCAN && onQuickAddPages != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onCardPrimary) },
                                text = { Text("Add pages", color = colors.onCardPrimary) },
                                onClick = {
                                    onDismissMenu()
                                    onQuickAddPages()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Move to folder", color = colors.onCardPrimary) },
                            onClick = onMove
                        )
                        DropdownMenuItem(
                            text = { Text("Tags", color = colors.onCardPrimary) },
                            onClick = onTags
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = AccentRed) },
                            onClick = onDelete
                        )
                    }
                }
            }
        }
    }
}
