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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import dev.anupam.g1axscan.core.designsystem.G1ConfirmDeleteDialog
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1FolderCard
import dev.anupam.g1axscan.core.designsystem.G1FolderPickerDialog
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1RenameDialog
import dev.anupam.g1axscan.core.designsystem.G1SearchBar
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1TagsDialog
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import java.io.File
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
    var renameItemTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var moveItemTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var tagItemTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var deleteItemTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<FolderEntity?>(null) }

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
        val levelLabel = when (breadcrumb.size) {
            0 -> "New Subject"
            1 -> "New Chapter"
            2 -> "New Topic"
            else -> "New Subfolder"
        }
        G1RenameDialog(
            title = levelLabel,
            initialValue = "",
            placeholder = "Folder name",
            onDismiss = { showNewFolder = false },
            onSave = { name ->
                scope.launch { container.repository.createFolder(name, currentFolderId) }
                showNewFolder = false
            }
        )
    }

    renameFolderTarget?.let { target ->
        G1RenameDialog(
            title = "Rename folder",
            initialValue = target.name,
            placeholder = "Folder name",
            onDismiss = { renameFolderTarget = null },
            onSave = { name ->
                scope.launch { container.repository.renameFolder(target, name) }
                renameFolderTarget = null
            }
        )
    }

    deleteFolderTarget?.let { target ->
        G1ConfirmDeleteDialog(
            title = "Delete folder?",
            message = "Remove \"${target.name}\" and its organization. Keep important files safe first.",
            onDismiss = { deleteFolderTarget = null },
            onConfirm = {
                scope.launch { container.repository.deleteFolder(target) }
                deleteFolderTarget = null
            }
        )
    }

    moveFolderTarget?.let { target ->
        G1FolderPickerDialog(
            title = "Move folder",
            folders = allFolders,
            currentFolderId = target.parentId,
            excludeFolderId = target.id,
            rootLabel = "Main (Top level)",
            onDismiss = { moveFolderTarget = null },
            onSelect = { destId ->
                scope.launch { container.repository.moveFolder(target, destId) }
                moveFolderTarget = null
            },
            onCreateFolder = { name ->
                scope.launch { container.repository.createFolder(name, currentFolderId) }
            }
        )
    }

    renameItemTarget?.let { target ->
        G1RenameDialog(
            title = "Rename ${target.itemType.label.lowercase()}",
            initialValue = target.title,
            placeholder = "Enter title",
            onDismiss = { renameItemTarget = null },
            onSave = { name ->
                scope.launch { container.repository.saveItem(target.copy(title = name)) }
                renameItemTarget = null
            }
        )
    }

    moveItemTarget?.let { target ->
        G1FolderPickerDialog(
            title = "Move to folder",
            folders = allFolders,
            currentFolderId = target.folderId,
            onDismiss = { moveItemTarget = null },
            onSelect = { destId ->
                scope.launch { container.repository.saveItem(target.copy(folderId = destId)) }
                moveItemTarget = null
            },
            onCreateFolder = { name ->
                scope.launch { container.repository.createFolder(name, currentFolderId) }
            }
        )
    }

    tagItemTarget?.let { target ->
        G1TagsDialog(
            initialCsv = target.tagsCsv,
            onDismiss = { tagItemTarget = null },
            onSave = { csv ->
                scope.launch { container.repository.saveItem(target.copy(tagsCsv = csv)) }
                tagItemTarget = null
            }
        )
    }

    deleteItemTarget?.let { target ->
        G1ConfirmDeleteDialog(
            title = "Delete item?",
            message = "Delete \"${target.title}\" from this device?",
            onDismiss = { deleteItemTarget = null },
            onConfirm = {
                scope.launch { container.repository.deleteItem(target) }
                deleteItemTarget = null
            }
        )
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
                        text = breadcrumb.lastOrNull()?.name?.uppercase() ?: "SCANS",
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
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .clickable { folderMenuTarget = folder },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Folder options",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = folderMenuTarget?.id == folder.id,
                                        onDismissRequest = { folderMenuTarget = null },
                                        containerColor = colors.cardPrimary,
                                        shape = RoundedCornerShape(G1Radius.md),
                                        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                                    ) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                                            text = { Text(if (folder.pinned) "Unpin" else "Pin", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                                            onClick = {
                                                folderMenuTarget = null
                                                scope.launch { container.repository.toggleFolderPin(folder) }
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Rename", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                                            onClick = {
                                                folderMenuTarget = null
                                                renameFolderTarget = folder
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.DriveFileMove, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Move", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                                            onClick = {
                                                folderMenuTarget = null
                                                moveFolderTarget = folder
                                            }
                                        )
                                        HorizontalDivider(color = colors.hairlineOnPrimary)
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = AccentRed, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Delete", color = AccentRed, style = G1Type.bodyMedium) },
                                            onClick = {
                                                folderMenuTarget = null
                                                deleteFolderTarget = folder
                                            }
                                        )
                                    }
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
                    onRename = {
                        itemMenuTarget = null
                        renameItemTarget = item
                    },
                    onShare = if (item.filePath.isNotBlank() && File(item.filePath).exists()) {
                        {
                            itemMenuTarget = null
                            val mime = if (item.itemType == ItemType.PDF) "application/pdf" else "image/jpeg"
                            container.fileStore.shareFile(File(item.filePath), mime)
                        }
                    } else null,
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
                        deleteItemTarget = item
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
    onQuickAddPages: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null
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
                        containerColor = colors.cardPrimary,
                        shape = RoundedCornerShape(G1Radius.md),
                        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                            text = { Text(if (item.pinned) "Unpin" else "Pin", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                            onClick = onTogglePin
                        )
                        if (onRename != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                                text = { Text("Rename", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                                onClick = onRename
                            )
                        }
                        if (item.itemType == ItemType.SCAN && onQuickAddPages != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                                text = { Text("Add pages", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                                onClick = {
                                    onDismissMenu()
                                    onQuickAddPages()
                                }
                            )
                        }
                        if (onShare != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.IosShare, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                                text = { Text("Share", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                                onClick = onShare
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.DriveFileMove, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                            text = { Text("Move to folder", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                            onClick = onMove
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Label, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp)) },
                            text = { Text("Tags", color = colors.onCardPrimary, style = G1Type.bodyMedium) },
                            onClick = onTags
                        )
                        HorizontalDivider(color = colors.hairlineOnPrimary)
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = AccentRed, modifier = Modifier.size(18.dp)) },
                            text = { Text("Delete", color = AccentRed, style = G1Type.bodyMedium) },
                            onClick = onDelete
                        )
                    }
                }
            }
        }
    }
}
