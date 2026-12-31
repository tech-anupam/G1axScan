package dev.anupam.g1axscan.feature.files

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.ItemType
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1SearchBar
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.feature.notes.WorkspaceItemRow
import kotlinx.coroutines.launch

@Composable
fun FilesScreen(
    container: G1Container,
    onOpenScan: () -> Unit,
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
    var menuTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var moveTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var tagTarget by remember { mutableStateOf<WorkspaceItemEntity?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val file = container.fileStore.copyUriToImport(uri, "pdf")
            if (file == null) {
                Toast.makeText(context, "Import failed", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (file.extension.equals("pdf", ignoreCase = true)) {
                val pages = container.pdfEngine.getPageCount(file)
                container.repository.registerPdf(file.nameWithoutExtension, file, pages)
                Toast.makeText(context, "PDF imported ($pages pages)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Saved ${file.name}", Toast.LENGTH_SHORT).show()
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
            items(filtered, key = { it.id }) { item ->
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
        }
    }
}
