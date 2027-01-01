package dev.anupam.g1axscan.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.anupam.g1axscan.core.data.FolderEntity

@Composable
fun G1RenameDialog(
    title: String,
    initialValue: String,
    placeholder: String = "Enter name",
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = G1Theme.colors
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val trimmed = text.trim()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        G1BentoCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin),
            contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = G1Type.displayCard, color = colors.onCardPrimary)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.onCardPrimaryMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(G1Spacing.md))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(80) },
                placeholder = { Text(placeholder, style = G1Type.body) },
                singleLine = true,
                shape = RoundedCornerShape(G1Radius.md),
                trailingIcon = {
                    if (text.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = colors.onCardPrimaryMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { text = "" }
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.onCardPrimary,
                    unfocusedBorderColor = colors.hairlineOnPrimary,
                    focusedTextColor = colors.onCardPrimary,
                    unfocusedTextColor = colors.onCardPrimary,
                    cursorColor = colors.onCardPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                G1PillButton(
                    text = "Cancel",
                    inverted = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                G1PillButton(
                    text = "Save",
                    enabled = trimmed.isNotEmpty(),
                    onClick = { onSave(trimmed) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun G1FolderPickerDialog(
    title: String = "Move to folder",
    folders: List<FolderEntity>,
    currentFolderId: String?,
    excludeFolderId: String? = null,
    rootLabel: String = "Main (No folder)",
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
    onCreateFolder: ((String) -> Unit)? = null
) {
    val colors = G1Theme.colors
    var creating by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    val folderMap = remember(folders) { folders.associateBy { it.id } }

    val available = remember(folders, excludeFolderId) {
        folders
            .filter { it.id != excludeFolderId }
            .sortedWith(compareByDescending<FolderEntity> { it.pinned }.thenBy { it.name.lowercase() })
    }

    fun folderPath(folder: FolderEntity): String {
        val parts = mutableListOf<String>()
        var cursor = folder.parentId
        val guard = mutableSetOf(folder.id)
        while (cursor != null && guard.add(cursor)) {
            val parent = folderMap[cursor] ?: break
            parts.add(parent.name)
            cursor = parent.parentId
        }
        return if (parts.isEmpty()) "Top level" else parts.reversed().joinToString(" / ")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        G1BentoCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin),
            contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = G1Type.displayCard, color = colors.onCardPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onCreateFolder != null) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { creating = !creating },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.CreateNewFolder,
                                contentDescription = "New folder",
                                tint = colors.onCardPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.onCardPrimaryMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            if (creating && onCreateFolder != null) {
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it.take(40) },
                        placeholder = { Text("New folder name", style = G1Type.body) },
                        singleLine = true,
                        shape = RoundedCornerShape(G1Radius.md),
                        modifier = Modifier.weight(1f)
                    )
                    G1PillButton(
                        text = "Add",
                        enabled = newFolderName.trim().isNotEmpty(),
                        onClick = {
                            val name = newFolderName.trim()
                            newFolderName = ""
                            creating = false
                            onCreateFolder(name)
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            G1DottedDivider()
            Spacer(modifier = Modifier.height(G1Spacing.sm))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(G1Spacing.xs)
            ) {
                item {
                    FolderPickerRow(
                        label = rootLabel,
                        subtitle = "Not inside any folder",
                        selected = currentFolderId == null,
                        isRoot = true,
                        pinned = false,
                        onClick = { onSelect(null) }
                    )
                }
                items(available, key = { it.id }) { folder ->
                    FolderPickerRow(
                        label = folder.name,
                        subtitle = folderPath(folder),
                        selected = currentFolderId == folder.id,
                        isRoot = false,
                        pinned = folder.pinned,
                        onClick = { onSelect(folder.id) }
                    )
                }
            }
            if (available.isEmpty()) {
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = "No folders yet. Tap the folder+ icon above to create one.",
                    style = G1Type.caption,
                    color = colors.onCardPrimaryMuted
                )
            }
        }
    }
}

@Composable
private fun FolderPickerRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    isRoot: Boolean,
    pinned: Boolean,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    val bg = if (selected) colors.cardInverted else colors.cardSubtle
    val fg = if (selected) colors.onCardInverted else colors.onCardPrimary
    val fgMuted = if (selected) colors.onCardInvertedMuted else colors.onCardPrimaryMuted
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(G1Radius.md))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(G1Radius.md),
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, if (selected) colors.hairlineOnInverted else colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isRoot) Icons.Rounded.Home else Icons.Rounded.Folder,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(G1Spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pinned) G1StatusDot(size = 6.dp)
                    Text(
                        text = label,
                        style = G1Type.bodyMedium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = subtitle,
                    style = G1Type.caption,
                    color = fgMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun G1TagsDialog(
    initialCsv: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = G1Theme.colors
    var csv by remember(initialCsv) { mutableStateOf(initialCsv) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        G1BentoCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin),
            contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tags", style = G1Type.displayCard, color = colors.onCardPrimary)
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colors.onCardPrimaryMuted,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(2.dp)
                )
            }
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            Text(
                text = "Separate tags with commas (example: office, id, bills)",
                style = G1Type.caption,
                color = colors.onCardPrimaryMuted
            )
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            OutlinedTextField(
                value = csv,
                onValueChange = { csv = it },
                placeholder = { Text("work, important, 2027", style = G1Type.body) },
                singleLine = true,
                shape = RoundedCornerShape(G1Radius.md),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.onCardPrimary,
                    unfocusedBorderColor = colors.hairlineOnPrimary,
                    focusedTextColor = colors.onCardPrimary,
                    unfocusedTextColor = colors.onCardPrimary,
                    cursorColor = colors.onCardPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                G1PillButton("Cancel", inverted = false, onClick = onDismiss, modifier = Modifier.weight(1f))
                G1PillButton("Save", onClick = { onSave(csv.trim()) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun G1ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = G1Theme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        G1BentoCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin),
            contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)
        ) {
            Text(title, style = G1Type.displayCard, color = colors.onCardPrimary)
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            Text(message, style = G1Type.body, color = colors.onCardPrimaryMuted)
            Spacer(modifier = Modifier.height(G1Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                G1PillButton(
                    text = "Cancel",
                    inverted = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onConfirm),
                    shape = CircleShape,
                    color = AccentRed,
                    contentColor = Color.White
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(confirmLabel, style = G1Type.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun G1SelectionActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClear: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onPin: () -> Unit,
    onMove: (() -> Unit)? = null,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = G1Theme.colors
    G1BentoCard(
        modifier = modifier.fillMaxWidth(),
        inverted = true,
        shape = RoundedCornerShape(G1Radius.pill),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClear),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = colors.onCardInverted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "$selectedCount selected",
                    style = G1Type.title,
                    color = colors.onCardInverted
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onToggleSelectAll),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SelectAll,
                        contentDescription = if (allSelected) "Select none" else "Select all",
                        tint = colors.onCardInverted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onPin),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = "Pin or unpin selected",
                        tint = colors.onCardInverted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (onMove != null) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onMove),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.DriveFileMove,
                            contentDescription = "Move selected",
                            tint = colors.onCardInverted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete selected",
                        tint = AccentRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
