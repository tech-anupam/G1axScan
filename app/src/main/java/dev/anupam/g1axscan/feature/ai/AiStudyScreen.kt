package dev.anupam.g1axscan.feature.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.AiMessage
import dev.anupam.g1axscan.core.data.AiOutputTarget
import dev.anupam.g1axscan.core.data.AiQueuedPrompt
import dev.anupam.g1axscan.core.data.AiThread
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.AiChatTurn
import dev.anupam.g1axscan.core.engine.AiPayload
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.OfficeExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import java.io.File
import java.util.UUID

@Composable
fun AiStudyScreen(
    container: G1Container,
    initialImages: List<String>,
    initialPrompt: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveAsNote: (String, String) -> Unit,
    onSaveAsDoc: (String, String) -> Unit,
    onSaveAsSheet: (String, String) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val prefs = remember { container.prefsStore.load() }
    val hasKey = remember(prefs.aiProvider) { container.secretBox.hasKey(prefs.aiProvider) }

    var threads by remember { mutableStateOf(container.aiChatStore.loadAll()) }
    var activeThreadId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var threadTitle by remember { mutableStateOf("New session") }
    val messages = remember { mutableStateListOf<AiMessage>() }
    val queue = remember { mutableStateListOf<AiQueuedPrompt>() }

    LaunchedEffect(Unit) {
        if (initialImages.isEmpty() && initialPrompt.isBlank() && threads.isNotEmpty()) {
            val latest = threads.first()
            activeThreadId = latest.id
            threadTitle = latest.title
            messages.clear()
            messages.addAll(latest.messages)
            queue.clear()
            queue.addAll(latest.queue)
        }
    }

    val attachedImages = remember { mutableStateListOf<String>().apply { addAll(initialImages) } }
    var prompt by remember { mutableStateOf(initialPrompt) }
    var syllabus by remember { mutableStateOf("") }
    var pyq by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(if (initialImages.isNotEmpty()) AiOutputTarget.NOTE else AiOutputTarget.DOC) }
    var showContext by remember { mutableStateOf(initialImages.isNotEmpty()) }
    var showThreads by remember { mutableStateOf(false) }
    var showPreSend by remember { mutableStateOf(false) }
    var reviewBeforeSend by remember { mutableStateOf(false) }
    var webSearchOn by remember { mutableStateOf(false) }
    var deepResearchOn by remember { mutableStateOf(false) }
    var queuePaused by remember { mutableStateOf(false) }

    var isStreaming by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var activeCall by remember { mutableStateOf<Call?>(null) }
    var stoppedByUser by remember { mutableStateOf(false) }

    val rawToggleMap = remember { mutableStateMapOf<String, Boolean>() }
    var editTargetMsg by remember { mutableStateOf<AiMessage?>(null) }
    var exportTargetMsg by remember { mutableStateOf<AiMessage?>(null) }

    val pickImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        uris.forEach { uri ->
            container.fileStore.copyUriToImport(uri, "jpg")?.let { attachedImages.add(it.absolutePath) }
        }
        if (uris.isNotEmpty()) showContext = true
    }

    fun persistThread() {
        if (messages.isEmpty() && queue.isEmpty()) return
        val thread = AiThread(
            id = activeThreadId,
            title = threadTitle,
            updatedAt = System.currentTimeMillis(),
            messages = messages.toList(),
            queue = queue.toList()
        )
        threads = container.aiChatStore.upsertThread(thread)
    }

    fun startNewThread() {
        activeCall?.cancel()
        activeJob?.cancel()
        isStreaming = false
        activeThreadId = UUID.randomUUID().toString()
        threadTitle = "New session"
        messages.clear()
        queue.clear()
        attachedImages.clear()
        prompt = ""
        syllabus = ""
        pyq = ""
        queuePaused = false
    }

    fun loadThread(t: AiThread) {
        activeCall?.cancel()
        activeJob?.cancel()
        isStreaming = false
        activeThreadId = t.id
        threadTitle = t.title
        messages.clear()
        messages.addAll(t.messages)
        queue.clear()
        queue.addAll(t.queue)
    }

    fun executeRequest(req: AiQueuedPrompt) {
        val key = container.secretBox.readKey(prefs.aiProvider)
        if (key.isNullOrBlank()) {
            Toast.makeText(context, "API key missing", Toast.LENGTH_SHORT).show()
            return
        }
        if (messages.isEmpty()) {
            threadTitle = req.text.trim().take(36).ifEmpty { "${req.target.label} session" }
        }
        val history = messages
            .filter { it.status == "done" && it.text.isNotBlank() }
            .takeLast(8)
            .map { AiChatTurn(it.role, it.text) }

        val userMsg = AiMessage(
            role = "user",
            text = req.text.ifBlank { "Analyze attached images." },
            target = req.target,
            imagePaths = req.imagePaths,
            status = "done"
        )
        val assistantMsg = AiMessage(
            role = "assistant",
            text = "",
            target = req.target,
            status = "streaming"
        )
        messages.add(userMsg)
        messages.add(assistantMsg)
        val assistantIdx = messages.lastIndex
        persistThread()

        stoppedByUser = false
        isStreaming = true

        val job = scope.launch {
            listState.animateScrollToItem(messages.lastIndex)
            val payload = AiPayload(
                prompt = req.text.ifBlank { "Analyze the attached images and extract clean structured output." },
                syllabus = req.syllabus,
                pyq = req.pyq,
                imagePaths = req.imagePaths,
                outputMode = req.target.label,
                history = history,
                webSearch = req.webSearch,
                deepResearch = req.deepResearch
            )
            val result = try {
                container.aiClient.streamGenerate(
                    provider = prefs.aiProvider,
                    baseUrl = prefs.aiBaseUrl,
                    model = prefs.aiModel,
                    apiKey = key,
                    payload = payload,
                    onCallCreated = { call -> activeCall = call },
                    onDelta = { partial ->
                        scope.launch(Dispatchers.Main.immediate) {
                            val idx = messages.indexOfFirst { it.id == assistantMsg.id }
                            if (idx >= 0) {
                                messages[idx] = messages[idx].copy(text = partial, status = "streaming")
                            }
                        }
                    }
                )
            } catch (_: CancellationException) {
                Result.failure(CancellationException("Stopped"))
            }

            activeCall = null
            isStreaming = false
            val finalIdx = messages.indexOfFirst { it.id == assistantMsg.id }.takeIf { it >= 0 } ?: assistantIdx
            if (stoppedByUser) {
                val cur = messages.getOrNull(finalIdx)
                if (cur != null) {
                    messages[finalIdx] = cur.copy(
                        text = cur.text.ifBlank { "Generation stopped." },
                        status = "stopped"
                    )
                }
            } else {
                result.onSuccess { fullText ->
                    val cur = messages.getOrNull(finalIdx)
                    if (cur != null) {
                        val textOut = fullText.ifBlank { cur.text }
                        messages[finalIdx] = cur.copy(text = textOut, status = "done")
                    }
                }.onFailure { err ->
                    val cur = messages.getOrNull(finalIdx)
                    if (cur != null) {
                        val msg = if (cur.text.isNotBlank()) cur.text else "Error: ${err.message ?: "Request failed"}"
                        messages[finalIdx] = cur.copy(text = msg, status = "error")
                    }
                }
            }
            persistThread()
            if (!queuePaused && !stoppedByUser && queue.isNotEmpty()) {
                val next = queue.removeAt(0)
                persistThread()
                executeRequest(next)
            }
        }
        activeJob = job
    }

    fun stopActiveGeneration() {
        stoppedByUser = true
        activeCall?.cancel()
        activeJob?.cancel()
        isStreaming = false
        val idx = messages.indexOfLast { it.role == "assistant" && it.status == "streaming" }
        if (idx >= 0) {
            val cur = messages[idx]
            messages[idx] = cur.copy(
                text = cur.text.ifBlank { "Generation stopped." },
                status = "stopped"
            )
            persistThread()
        }
    }

    fun enqueueOrSend(forceReview: Boolean = false) {
        val text = prompt.trim()
        if (text.isEmpty() && attachedImages.isEmpty()) return
        if (forceReview || (reviewBeforeSend && !isStreaming)) {
            showPreSend = true
            return
        }
        val req = AiQueuedPrompt(
            text = text,
            target = target,
            imagePaths = attachedImages.toList(),
            syllabus = syllabus.trim(),
            pyq = pyq.trim(),
            webSearch = webSearchOn,
            deepResearch = deepResearchOn
        )
        prompt = ""
        attachedImages.clear()
        if (isStreaming) {
            queue.add(req)
            persistThread()
            Toast.makeText(context, "Added to queue (${queue.size})", Toast.LENGTH_SHORT).show()
        } else {
            executeRequest(req)
        }
    }

    if (showThreads) {
        AiThreadsDialog(
            threads = threads,
            activeThreadId = activeThreadId,
            onDismiss = { showThreads = false },
            onNewThread = { startNewThread() },
            onSelectThread = { loadThread(it) },
            onDeleteThread = { id ->
                threads = container.aiChatStore.deleteThread(id)
                if (id == activeThreadId) startNewThread()
            }
        )
    }

    if (showPreSend) {
        val totalImgBytes = attachedImages.sumOf { File(it).takeIf { f -> f.exists() }?.length() ?: 0L }
        Dialog(onDismissRequest = { showPreSend = false }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Review before sending", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text("Provider: ${prefs.aiProvider.label}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Model: ${prefs.aiModel}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Output: ${target.label}  |  Images: ${attachedImages.size} (${FileStore.formatBytes(totalImgBytes)})", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Syllabus: ${syllabus.length} chars  |  PYQ: ${pyq.length} chars", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text(prompt.take(260).ifBlank { "Image prompt" }, style = G1Type.caption, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", inverted = false, onClick = { showPreSend = false }, modifier = Modifier.weight(1f))
                    G1PillButton(if (isStreaming) "Queue" else "Send now", onClick = {
                        showPreSend = false
                        val req = AiQueuedPrompt(
                            text = prompt.trim(),
                            target = target,
                            imagePaths = attachedImages.toList(),
                            syllabus = syllabus.trim(),
                            pyq = pyq.trim(),
                            webSearch = webSearchOn,
                            deepResearch = deepResearchOn
                        )
                        prompt = ""
                        attachedImages.clear()
                        if (isStreaming) {
                            queue.add(req)
                            persistThread()
                        } else {
                            executeRequest(req)
                        }
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    editTargetMsg?.let { msg ->
        var draft by remember(msg) { mutableStateOf(msg.text) }
        Dialog(onDismissRequest = { editTargetMsg = null }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Edit output", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 8,
                    maxLines = 14,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", inverted = false, onClick = { editTargetMsg = null }, modifier = Modifier.weight(1f))
                    G1PillButton("Apply", onClick = {
                        val idx = messages.indexOfFirst { it.id == msg.id }
                        if (idx >= 0) {
                            messages[idx] = messages[idx].copy(text = draft)
                            persistThread()
                        }
                        editTargetMsg = null
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    exportTargetMsg?.let { msg ->
        val docTitle = remember(msg) { AiOutputParser.suggestTitle(msg.text, "G1axScan AI") }
        AiExportDialog(
            title = docTitle,
            onDismiss = { exportTargetMsg = null },
            onExportDocx = { share ->
                exportTargetMsg = null
                scope.launch {
                    val blocks = AiOutputParser.parseDocBlocks(msg.text)
                    val out = container.fileStore.newExportFile(docTitle, "docx")
                    withContext(Dispatchers.IO) { OfficeExporter.exportDocx(docTitle, blocks, out) }
                    val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    if (share) container.fileStore.shareFile(out, mime)
                    else {
                        val ok = container.fileStore.saveToDownloads(out, out.name, mime)
                        Toast.makeText(context, if (ok) "Saved ${out.name}" else "Save failed", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onExportXlsx = { share ->
                exportTargetMsg = null
                scope.launch {
                    val model = AiOutputParser.parseSheetModel(msg.text)
                    val out = container.fileStore.newExportFile(docTitle, "xlsx")
                    withContext(Dispatchers.IO) { OfficeExporter.exportXlsx(docTitle, model, out) }
                    val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    if (share) container.fileStore.shareFile(out, mime)
                    else {
                        val ok = container.fileStore.saveToDownloads(out, out.name, mime)
                        Toast.makeText(context, if (ok) "Saved ${out.name}" else "Save failed", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onExportPdf = { share ->
                exportTargetMsg = null
                scope.launch {
                    val lines = AiOutputParser.toPdfLines(AiOutputParser.parseDocBlocks(msg.text))
                    val out = container.fileStore.newExportFile(docTitle, "pdf")
                    container.pdfEngine.exportLinesToPdf(docTitle, lines, out)
                    if (share) container.fileStore.shareFile(out, "application/pdf")
                    else {
                        val ok = container.fileStore.saveToDownloads(out, out.name, "application/pdf")
                        Toast.makeText(context, if (ok) "Saved ${out.name}" else "Save failed", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onExportText = { share ->
                exportTargetMsg = null
                scope.launch {
                    val out = container.fileStore.newExportFile(docTitle, "md")
                    withContext(Dispatchers.IO) { out.writeText(msg.text, Charsets.UTF_8) }
                    if (share) container.fileStore.shareFile(out, "text/markdown")
                    else {
                        val ok = container.fileStore.saveToDownloads(out, out.name, "text/markdown")
                        Toast.makeText(context, if (ok) "Saved ${out.name}" else "Save failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBottom)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.sm, vertical = G1Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(G1Spacing.minTouch)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("AI HELPER", style = G1Type.displayCard, color = colors.textPrimary, maxLines = 1)
                Text(
                    text = if (hasKey) "${prefs.aiProvider.label}  |  ${prefs.aiModel}" else "BYOK locked",
                    style = G1Type.monoLabel,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (hasKey) {
                CircleActionIcon(Icons.Rounded.Add, "New session") { startNewThread() }
                CircleActionIcon(Icons.Rounded.History, "Sessions") {
                    threads = container.aiChatStore.loadAll()
                    showThreads = true
                }
            }
        }

        if (!hasKey) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(G1Spacing.screenMargin),
                contentAlignment = Alignment.Center
            ) {
                G1EmptyState(
                    icon = Icons.Rounded.Lock,
                    title = "Locked (BYOK)",
                    message = "Add your OpenAI-compatible, Anthropic, or Gemini API key in Settings. Prompting, queueing, image analysis, and exports unlock instantly.",
                    actionLabel = "Open AI settings",
                    onAction = onOpenSettings
                )
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = G1Spacing.screenMargin,
                vertical = G1Spacing.sm
            ),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            if (messages.isEmpty()) {
                item {
                    G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                        Text("Chat, research & create files", style = G1Type.displayCard, color = colors.onCardPrimary)
                        Spacer(modifier = Modifier.height(G1Spacing.xs))
                        Text(
                            "Clean Markdown with zero filler or em dashes. Generate downloadable files, live Excel sheets, or run Search and Deep Research.",
                            style = G1Type.caption,
                            color = colors.onCardPrimaryMuted
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        G1DottedDivider()
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
                        ) {
                            StarterChip("About G1axScan") {
                                target = AiOutputTarget.CHAT
                                prompt = "Explain what G1axScan can do, which filters work best for ID cards and books, and how it keeps my files private."
                            }
                            StarterChip("Create Files") {
                                target = AiOutputTarget.CHAT
                                prompt = "Create two files: summary.md (key points) and checklist.csv (Task, Owner, Status). Wrap each file with ```ext file=name.ext."
                            }
                            StarterChip("Deep Research") {
                                target = AiOutputTarget.DOC
                                deepResearchOn = true
                                webSearchOn = true
                                prompt = "Run deep research comparing solar vs battery storage costs for homes with a comparison table and recommendations."
                            }
                            StarterChip("Budget Excel") {
                                target = AiOutputTarget.SHEET
                                prompt = "Create a monthly budget Excel sheet in CSV with Category, Budget, Actual, Variance, and =SUM totals."
                            }
                            StarterChip("Study Notes") {
                                target = AiOutputTarget.NOTE
                                prompt = "Create structured exam notes with key formulas, definitions, and likely questions."
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                if (msg.role == "user") {
                    UserPromptBubble(msg)
                } else {
                    val showRaw = rawToggleMap[msg.id] ?: false
                    AssistantTurnBlock(
                        msg = msg,
                        showRaw = showRaw,
                        onToggleRaw = { rawToggleMap[msg.id] = !showRaw },
                        onStop = { stopActiveGeneration() },
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("AI Output", msg.text))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        },
                        onEdit = { editTargetMsg = msg },
                        onSaveNote = {
                            onSaveAsNote(AiOutputParser.suggestTitle(msg.text, "AI Note"), msg.text)
                        },
                        onSaveDoc = {
                            val title = AiOutputParser.suggestTitle(msg.text, "AI Doc")
                            val json = AiOutputParser.toDocJson(AiOutputParser.parseDocBlocks(msg.text))
                            onSaveAsDoc(title, json)
                        },
                        onSaveSheet = {
                            val title = AiOutputParser.suggestTitle(msg.text, "AI Sheet")
                            val json = AiOutputParser.toSheetJson(AiOutputParser.parseSheetModel(msg.text))
                            onSaveAsSheet(title, json)
                        },
                        onExport = { exportTargetMsg = msg },
                        onCopyFile = { f ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(f.fileName, f.content))
                            Toast.makeText(context, "Copied ${f.fileName}", Toast.LENGTH_SHORT).show()
                        },
                        onSaveFile = { f ->
                            scope.launch {
                                val base = f.fileName.substringBeforeLast('.').ifBlank { "file" }
                                val ext = f.fileName.substringAfterLast('.', "txt").ifBlank { "txt" }
                                val out = container.fileStore.newExportFile(base, ext)
                                withContext(Dispatchers.IO) { out.writeText(f.content, Charsets.UTF_8) }
                                val mime = mimeForExtension(ext)
                                val ok = container.fileStore.saveToDownloads(out, f.fileName, mime)
                                Toast.makeText(context, if (ok) "Saved ${f.fileName} to Downloads" else "Save failed", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onShareFile = { f ->
                            scope.launch {
                                val base = f.fileName.substringBeforeLast('.').ifBlank { "file" }
                                val ext = f.fileName.substringAfterLast('.', "txt").ifBlank { "txt" }
                                val out = container.fileStore.newExportFile(base, ext)
                                withContext(Dispatchers.IO) { out.writeText(f.content, Charsets.UTF_8) }
                                container.fileStore.shareFile(out, mimeForExtension(ext))
                            }
                        },
                        onOpenFileAsSheet = { f ->
                            val title = f.fileName.substringBeforeLast('.').ifBlank { "AI Sheet" }
                            val json = AiOutputParser.toSheetJson(AiOutputParser.parseSheetModel(f.content))
                            onSaveAsSheet(title, json)
                        },
                        onSaveFileAsNote = { f ->
                            val title = f.fileName.substringBeforeLast('.').ifBlank { "AI Note" }
                            onSaveAsNote(title, f.content)
                        },
                        onSaveFileAsDoc = { f ->
                            val title = f.fileName.substringBeforeLast('.').ifBlank { "AI Doc" }
                            val json = AiOutputParser.toDocJson(AiOutputParser.parseDocBlocks(f.content))
                            onSaveAsDoc(title, json)
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = queue.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin, vertical = 4.dp),
                shape = RoundedCornerShape(G1Radius.md),
                color = colors.cardPrimary,
                border = BorderStroke(1.dp, colors.hairlineOnPrimary)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("QUEUE (${queue.size})", style = G1Type.monoLabel, color = colors.onCardPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(G1Radius.pill))
                                    .clickable {
                                        queuePaused = !queuePaused
                                        if (!queuePaused && !isStreaming && queue.isNotEmpty()) {
                                            val next = queue.removeAt(0)
                                            persistThread()
                                            executeRequest(next)
                                        }
                                    },
                                shape = RoundedCornerShape(G1Radius.pill),
                                color = colors.cardSubtle
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        if (queuePaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = "Toggle queue",
                                        tint = colors.onCardPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(if (queuePaused) "Resume" else "Auto", style = G1Type.monoLabel, color = colors.onCardPrimary)
                                }
                            }
                            if (!isStreaming) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(G1Radius.pill))
                                        .clickable {
                                            val next = queue.removeAt(0)
                                            persistThread()
                                            executeRequest(next)
                                        },
                                    shape = RoundedCornerShape(G1Radius.pill),
                                    color = colors.cardInverted
                                ) {
                                    Text(
                                        "Run next",
                                        style = G1Type.monoLabel,
                                        color = colors.onCardInverted,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    queue.forEachIndexed { idx, q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(G1Radius.sm))
                                .background(colors.cardSubtle)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${idx + 1}", style = G1Type.monoLabel, color = AccentRed)
                            Text(q.target.label.uppercase(), style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                            Text(
                                q.text.ifBlank { "${q.imagePaths.size} image(s)" },
                                style = G1Type.caption,
                                color = colors.onCardPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (idx > 0) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = colors.onCardPrimaryMuted, modifier = Modifier.size(16.dp).clickable {
                                    val t = queue[idx - 1]; queue[idx - 1] = queue[idx]; queue[idx] = t; persistThread()
                                })
                            }
                            if (idx < queue.lastIndex) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = colors.onCardPrimaryMuted, modifier = Modifier.size(16.dp).clickable {
                                    val t = queue[idx + 1]; queue[idx + 1] = queue[idx]; queue[idx] = t; persistThread()
                                })
                            }
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = AccentRed, modifier = Modifier.size(16.dp).clickable {
                                queue.removeAt(idx); persistThread()
                            })
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showContext) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin, vertical = 4.dp),
                shape = RoundedCornerShape(G1Radius.md),
                color = colors.cardPrimary,
                border = BorderStroke(1.dp, colors.hairlineOnPrimary)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(G1Radius.sm))
                                .clickable {
                                    pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            shape = RoundedCornerShape(G1Radius.sm),
                            color = colors.cardSubtle
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Add images", tint = colors.onCardPrimary)
                            }
                        }
                        attachedImages.forEachIndexed { idx, path ->
                            AiThumb(path = path, onRemove = { attachedImages.removeAt(idx) })
                        }
                    }
                    OutlinedTextField(
                        value = syllabus,
                        onValueChange = { syllabus = it },
                        label = { Text("Syllabus (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pyq,
                        onValueChange = { pyq = it },
                        label = { Text("Previous year questions (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.cardPrimary,
            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G1Spacing.screenMargin, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AiOutputTarget.entries.forEach { t ->
                        G1FilterChip(t.label, selected = target == t, onClick = { target = t })
                    }
                    G1FilterChip(
                        label = "Search",
                        selected = webSearchOn,
                        onClick = { webSearchOn = !webSearchOn }
                    )
                    G1FilterChip(
                        label = "Research",
                        selected = deepResearchOn,
                        onClick = { deepResearchOn = !deepResearchOn }
                    )
                    G1FilterChip(
                        label = if (attachedImages.isNotEmpty()) "Context (${attachedImages.size})" else "Context",
                        selected = showContext,
                        onClick = { showContext = !showContext }
                    )
                    G1FilterChip(
                        label = "Review",
                        selected = reviewBeforeSend,
                        onClick = { reviewBeforeSend = !reviewBeforeSend }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircleActionIcon(Icons.Rounded.Tune, "Toggle context") { showContext = !showContext }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = {
                            Text(
                                if (isStreaming) "Type next prompt to queue..." else "Ask AI to build ${target.label}...",
                                style = G1Type.caption
                            )
                        },
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    if (isStreaming && (prompt.isNotBlank() || attachedImages.isNotEmpty())) {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { enqueueOrSend() },
                            shape = CircleShape,
                            color = colors.cardSubtle,
                            contentColor = colors.onCardPrimary,
                            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Queue, contentDescription = "Queue prompt", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    if (isStreaming) {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { stopActiveGeneration() },
                            shape = CircleShape,
                            color = AccentRed,
                            contentColor = Color.White
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(22.dp))
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(enabled = prompt.isNotBlank() || attachedImages.isNotEmpty()) {
                                    enqueueOrSend()
                                },
                            shape = CircleShape,
                            color = if (prompt.isNotBlank() || attachedImages.isNotEmpty()) colors.cardInverted else colors.cardSubtle,
                            contentColor = if (prompt.isNotBlank() || attachedImages.isNotEmpty()) colors.onCardInverted else colors.onCardPrimaryMuted
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserPromptBubble(msg: AiMessage) {
    val colors = G1Theme.colors
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
            color = colors.cardInverted,
            contentColor = colors.onCardInverted,
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = msg.target.label.uppercase(),
                    style = G1Type.monoLabel,
                    color = colors.onCardInvertedMuted
                )
                if (msg.imagePaths.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        msg.imagePaths.forEach { path ->
                            AiThumb(path = path, onRemove = null)
                        }
                    }
                }
                Text(msg.text, style = G1Type.body, color = colors.onCardInverted)
            }
        }
    }
}

@Composable
private fun AssistantTurnBlock(
    msg: AiMessage,
    showRaw: Boolean,
    onToggleRaw: () -> Unit,
    onStop: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onSaveNote: () -> Unit,
    onSaveDoc: () -> Unit,
    onSaveSheet: () -> Unit,
    onExport: () -> Unit,
    onCopyFile: (AiGeneratedFile) -> Unit,
    onSaveFile: (AiGeneratedFile) -> Unit,
    onShareFile: (AiGeneratedFile) -> Unit,
    onOpenFileAsSheet: (AiGeneratedFile) -> Unit,
    onSaveFileAsNote: (AiGeneratedFile) -> Unit,
    onSaveFileAsDoc: (AiGeneratedFile) -> Unit
) {
    val colors = G1Theme.colors
    val parsed = remember(msg.text, msg.target) {
        AiOutputParser.splitProseAndFiles(
            raw = msg.text,
            treatPureCsvAsFile = msg.target == AiOutputTarget.SHEET
        )
    }
    val isStreaming = msg.status == "streaming"
    val showBubble = showRaw || parsed.proseSegments.isNotEmpty() || parsed.files.isEmpty() || (isStreaming && parsed.files.isEmpty())

    Column(
        modifier = Modifier.fillMaxWidth(0.95f),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showBubble) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
                color = colors.cardPrimary,
                contentColor = colors.onCardPrimary,
                border = BorderStroke(1.dp, if (isStreaming) AccentRed.copy(alpha = 0.55f) else colors.hairlineOnPrimary)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (msg.status) {
                                "streaming" -> "AI HELPER  |  LIVE"
                                "stopped" -> "AI HELPER  |  STOPPED"
                                "error" -> "AI HELPER  |  ERROR"
                                else -> "AI HELPER  |  ${msg.target.label.uppercase()}"
                            },
                            style = G1Type.monoLabel,
                            color = if (isStreaming || msg.status == "error") AccentRed else colors.onCardPrimaryMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(G1Radius.pill))
                                    .clickable(onClick = onToggleRaw),
                                shape = RoundedCornerShape(G1Radius.pill),
                                color = colors.cardSubtle
                            ) {
                                Text(
                                    text = if (showRaw) "Preview" else "Raw",
                                    style = G1Type.monoLabel,
                                    color = colors.onCardPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (isStreaming) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(G1Radius.pill))
                                        .clickable(onClick = onStop),
                                    shape = RoundedCornerShape(G1Radius.pill),
                                    color = AccentRed
                                ) {
                                    Text(
                                        "Stop",
                                        style = G1Type.monoLabel,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (showRaw) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(G1Radius.sm),
                            color = colors.cardSubtle
                        ) {
                            Text(
                                text = msg.text.ifBlank { "Generating..." },
                                style = G1Type.monoLabel,
                                color = colors.onCardPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        AiProseSegmentsView(
                            segments = parsed.proseSegments,
                            emptyPlaceholder = if (isStreaming) "Thinking..." else "",
                            onCopySnippet = onCopyFile
                        )
                    }
                }
            }
        }

        // Separate Antigravity-style standalone file artifact cards outside the prose bubble
        if (!showRaw && parsed.files.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (parsed.files.size == 1) "CREATED FILE" else "CREATED FILES (${parsed.files.size})",
                    style = G1Type.monoLabel,
                    color = colors.textMuted
                )
                if (!showBubble && isStreaming) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(G1Radius.pill))
                            .clickable(onClick = onStop),
                        shape = RoundedCornerShape(G1Radius.pill),
                        color = AccentRed
                    ) {
                        Text(
                            "Stop",
                            style = G1Type.monoLabel,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            parsed.files.forEachIndexed { idx, fileObj ->
                AiFileArtifactCard(
                    file = fileObj,
                    isLive = isStreaming && idx == parsed.files.lastIndex,
                    onCopyFile = onCopyFile,
                    onSaveFile = onSaveFile,
                    onShareFile = onShareFile,
                    onOpenAsSheet = onOpenFileAsSheet,
                    onSaveAsNote = onSaveFileAsNote,
                    onSaveAsDoc = onSaveFileAsDoc
                )
            }
        }

        if (msg.text.isNotBlank() && !isStreaming) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!showBubble) {
                    ActionMiniPill("Raw", onToggleRaw)
                }
                ActionMiniPill("Save Note", onSaveNote)
                ActionMiniPill("Save Doc", onSaveDoc)
                ActionMiniPill("Save Excel", onSaveSheet)
                ActionMiniPill("Export", onExport, icon = Icons.Rounded.IosShare)
                ActionMiniPill("Edit", onEdit, icon = Icons.Rounded.Edit)
                ActionMiniPill("Copy", onCopy, icon = Icons.Rounded.ContentCopy)
            }
        }
    }
}

@Composable
private fun ActionMiniPill(
    label: String,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val colors = G1Theme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(G1Radius.pill))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(G1Radius.pill),
        color = colors.cardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(13.dp))
            }
            Text(label, style = G1Type.monoLabel, color = colors.onCardPrimary)
        }
    }
}

@Composable
private fun StarterChip(label: String, onClick: () -> Unit) {
    val colors = G1Theme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(G1Radius.pill))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(G1Radius.pill),
        color = colors.cardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Text(
            label,
            style = G1Type.monoLabel,
            color = colors.onCardPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun CircleActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val colors = G1Theme.colors
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = colors.cardSubtle,
        contentColor = colors.onCardPrimary,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(18.dp))
        }
    }
}

private fun mimeForExtension(ext: String): String = when (ext.lowercase()) {
    "csv" -> "text/csv"
    "json" -> "application/json"
    "md" -> "text/markdown"
    "html", "htm" -> "text/html"
    "xml" -> "application/xml"
    else -> "text/plain"
}

@Composable
private fun AiThumb(path: String, onRemove: (() -> Unit)?) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = withContext(Dispatchers.Default) { ImageEnhancer.decodeNormalized(path, 200) }
    }
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(G1Radius.sm))
            .background(Color(0xFF1D1D1F))
    ) {
        bmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "Attached image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(AccentRed)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}
