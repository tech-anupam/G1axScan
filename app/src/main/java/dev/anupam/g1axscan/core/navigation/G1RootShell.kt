package dev.anupam.g1axscan.core.navigation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.ItemType
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.G1CanvasBackground
import dev.anupam.g1axscan.core.designsystem.G1Destination
import dev.anupam.g1axscan.core.designsystem.G1FloatingDock
import dev.anupam.g1axscan.core.designsystem.ThemeMode
import dev.anupam.g1axscan.feature.ai.AiStudyScreen
import dev.anupam.g1axscan.feature.files.FilesScreen
import dev.anupam.g1axscan.feature.home.HomeScreen
import dev.anupam.g1axscan.feature.notes.NoteEditorScreen
import dev.anupam.g1axscan.feature.notes.NotesScreen
import dev.anupam.g1axscan.feature.office.DocEditorScreen
import dev.anupam.g1axscan.feature.office.SheetEditorScreen
import dev.anupam.g1axscan.feature.office.encodeDocFromPlainText
import dev.anupam.g1axscan.feature.pdf.PdfToolsScreen
import dev.anupam.g1axscan.feature.pdf.PdfViewerScreen
import dev.anupam.g1axscan.feature.scan.ScanCaptureMode
import dev.anupam.g1axscan.feature.scan.ScanScreen
import dev.anupam.g1axscan.feature.scan.ScanViewerScreen
import dev.anupam.g1axscan.feature.settings.SettingsScreen
import kotlinx.coroutines.launch
import java.io.File

private sealed interface OverlayRoute {
    data class ScanViewer(val itemId: String, val openFilters: Boolean = false) : OverlayRoute
    data class PdfViewer(val itemId: String) : OverlayRoute
    data class NoteEditor(val itemId: String) : OverlayRoute
    data class DocEditor(val itemId: String) : OverlayRoute
    data class SheetEditor(val itemId: String) : OverlayRoute
    data class PdfTools(val initialPdfFile: File? = null) : OverlayRoute
    data class AiStudy(val images: List<String>, val prompt: String) : OverlayRoute
}

@Composable
fun G1RootShell(
    container: G1Container,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentTab by remember { mutableStateOf(G1Destination.HOME) }
    var scanMode by remember { mutableStateOf(ScanCaptureMode.SINGLE) }
    var scanTargetFolder by remember { mutableStateOf<String?>(null) }
    var overlay by remember { mutableStateOf<OverlayRoute?>(null) }

    BackHandler(enabled = overlay != null) {
        overlay = null
    }

    fun openWorkspaceItem(item: WorkspaceItemEntity) {
        when (item.itemType) {
            ItemType.SCAN -> overlay = OverlayRoute.ScanViewer(item.id)
            ItemType.NOTE -> overlay = OverlayRoute.NoteEditor(item.id)
            ItemType.DOC -> overlay = OverlayRoute.DocEditor(item.id)
            ItemType.SHEET -> overlay = OverlayRoute.SheetEditor(item.id)
            ItemType.PDF -> overlay = OverlayRoute.PdfViewer(item.id)
        }
    }

    fun createAndOpenNote(title: String, body: String, folderId: String?) {
        scope.launch {
            val item = container.repository.createNote(title, body, folderId)
            overlay = OverlayRoute.NoteEditor(item.id)
        }
    }

    fun createAndOpenDoc(title: String, plainText: String, folderId: String?) {
        scope.launch {
            val content = if (plainText.isBlank()) "" else encodeDocFromPlainText(plainText)
            val item = container.repository.createDoc(title, content, folderId)
            overlay = OverlayRoute.DocEditor(item.id)
        }
    }

    fun createAndOpenSheet(title: String = "Untitled sheet", contentJson: String = "", folderId: String? = null) {
        scope.launch {
            val item = container.repository.createSheet(title, contentJson, folderId)
            overlay = OverlayRoute.SheetEditor(item.id)
        }
    }

    G1CanvasBackground {
        Crossfade(
            targetState = overlay,
            animationSpec = tween(220),
            label = "overlayFade",
            modifier = Modifier.fillMaxSize()
        ) { activeOverlay ->
        if (activeOverlay != null) {
            when (activeOverlay) {
                is OverlayRoute.ScanViewer -> ScanViewerScreen(
                    itemId = activeOverlay.itemId,
                    container = container,
                    onBack = { overlay = null },
                    onSendTextToNote = { t, b -> createAndOpenNote(t, b, null) },
                    onSendTextToDoc = { t, b -> createAndOpenDoc(t, b, null) },
                    onSendImagesToAi = { imgs, prompt -> overlay = OverlayRoute.AiStudy(imgs, prompt) },
                    initialOpenFilters = activeOverlay.openFilters
                )
                is OverlayRoute.PdfViewer -> PdfViewerScreen(
                    itemId = activeOverlay.itemId,
                    container = container,
                    onBack = { overlay = null },
                    onOpenTools = { pdfFile -> overlay = OverlayRoute.PdfTools(pdfFile) },
                    onSendTextToNote = { t, b -> createAndOpenNote(t, b, null) },
                    onSendTextToDoc = { t, b -> createAndOpenDoc(t, b, null) },
                    onSendToAi = { p -> overlay = OverlayRoute.AiStudy(emptyList(), p) }
                )
                is OverlayRoute.NoteEditor -> NoteEditorScreen(
                    itemId = activeOverlay.itemId,
                    container = container,
                    onBack = { overlay = null },
                    onSendToDoc = { t, b -> createAndOpenDoc(t, b, null) },
                    onSendToAi = { p -> overlay = OverlayRoute.AiStudy(emptyList(), p) }
                )
                is OverlayRoute.DocEditor -> DocEditorScreen(
                    itemId = activeOverlay.itemId,
                    container = container,
                    onBack = { overlay = null },
                    onOpenAi = { p -> overlay = OverlayRoute.AiStudy(emptyList(), p) }
                )
                is OverlayRoute.SheetEditor -> SheetEditorScreen(
                    itemId = activeOverlay.itemId,
                    container = container,
                    onBack = { overlay = null },
                    onOpenAi = { p -> overlay = OverlayRoute.AiStudy(emptyList(), p) }
                )
                is OverlayRoute.PdfTools -> PdfToolsScreen(
                    container = container,
                    onBack = { overlay = null },
                    initialPdfFile = activeOverlay.initialPdfFile
                )
                is OverlayRoute.AiStudy -> AiStudyScreen(
                    container = container,
                    initialImages = activeOverlay.images,
                    initialPrompt = activeOverlay.prompt,
                    onBack = { overlay = null },
                    onOpenSettings = {
                        overlay = null
                        currentTab = G1Destination.SETTINGS
                    },
                    onSaveAsNote = { t, b -> createAndOpenNote(t, b, null) },
                    onSaveAsDoc = { t, contentJson ->
                        scope.launch {
                            val item = container.repository.createDoc(t, contentJson, null)
                            overlay = OverlayRoute.DocEditor(item.id)
                        }
                    },
                    onSaveAsSheet = { t, json -> createAndOpenSheet(t, json, null) }
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Crossfade(
                    targetState = currentTab,
                    animationSpec = tween(160),
                    label = "tabFade",
                    modifier = Modifier.fillMaxSize()
                ) { destination ->
                    when (destination) {
                        G1Destination.HOME -> HomeScreen(
                            container = container,
                            onOpenScanMode = { mode ->
                                scanMode = mode
                                scanTargetFolder = null
                                currentTab = G1Destination.SCAN
                            },
                            onOpenPdfTools = { overlay = OverlayRoute.PdfTools() },
                            onOpenAi = { overlay = OverlayRoute.AiStudy(emptyList(), "") },
                            onOpenItem = { openWorkspaceItem(it) },
                            onOpenSettings = { currentTab = G1Destination.SETTINGS }
                        )
                        G1Destination.NOTES -> NotesScreen(
                            container = container,
                            onOpenItem = { openWorkspaceItem(it) },
                            onCreateNote = { fId -> createAndOpenNote("New note", "", fId) },
                            onCreateDoc = { fId -> createAndOpenDoc("New doc", "", fId) },
                            onCreateSheet = { fId -> createAndOpenSheet(folderId = fId) },
                            onScanIntoFolder = { fId ->
                                scanMode = ScanCaptureMode.SINGLE
                                scanTargetFolder = fId
                                currentTab = G1Destination.SCAN
                            }
                        )
                        G1Destination.SCAN -> ScanScreen(
                            container = container,
                            initialMode = scanMode,
                            targetFolderId = scanTargetFolder,
                            onClose = { currentTab = G1Destination.HOME },
                            onScanCreated = { id, openFilters ->
                                overlay = OverlayRoute.ScanViewer(id, openFilters)
                            },
                            onCreateNoteFromText = { t, b ->
                                createAndOpenNote(t, b, scanTargetFolder)
                                Toast.makeText(context, "Saved QR to Note", Toast.LENGTH_SHORT).show()
                            }
                        )
                        G1Destination.FILES -> FilesScreen(
                            container = container,
                            onOpenScan = {
                                scanMode = ScanCaptureMode.SINGLE
                                scanTargetFolder = null
                                currentTab = G1Destination.SCAN
                            },
                            onOpenPdfTools = { overlay = OverlayRoute.PdfTools() },
                            onOpenItem = { openWorkspaceItem(it) },
                            onCreateDoc = { createAndOpenDoc("New doc", "", null) },
                            onCreateSheet = { createAndOpenSheet() },
                            onOpenAi = { overlay = OverlayRoute.AiStudy(emptyList(), "") }
                        )
                        G1Destination.SETTINGS -> SettingsScreen(
                            container = container,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onOpenAi = { overlay = OverlayRoute.AiStudy(emptyList(), "") }
                        )
                    }
                }
                if (currentTab != G1Destination.SCAN) {
                    G1FloatingDock(
                        current = currentTab,
                        onSelect = { target ->
                            if (target == G1Destination.SCAN) {
                                scanTargetFolder = null
                            }
                            currentTab = target
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
        }
    }
}
