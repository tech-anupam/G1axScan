package dev.anupam.g1axscan.feature.ai

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1EmptyState
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1LoadingState
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.AiPayload
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AiStudyScreen(
    container: G1Container,
    initialImages: List<String>,
    initialPrompt: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveAsNote: (String, String) -> Unit,
    onSaveAsDoc: (String, String) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    val prefs = remember { container.prefsStore.load() }
    val hasKey = remember(prefs.aiProvider) { container.secretBox.hasKey(prefs.aiProvider) }

    val images = remember { mutableStateListOf<String>().apply { addAll(initialImages) } }
    var prompt by remember {
        mutableStateOf(
            if (initialPrompt.isNotBlank()) initialPrompt
            else "Create clear, structured study notes with key formulas, definitions, and likely exam questions."
        )
    }
    var syllabus by remember { mutableStateOf("") }
    var pyq by remember { mutableStateOf("") }
    var outputFormat by remember { mutableStateOf("Study Notes") }
    var showPreSend by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var aiOutput by remember { mutableStateOf("") }

    val pickImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        uris.forEach { uri ->
            container.fileStore.copyUriToImport(uri, "jpg")?.let { images.add(it.absolutePath) }
        }
    }

    if (showPreSend) {
        val totalImgBytes = images.sumOf { File(it).takeIf { f -> f.exists() }?.length() ?: 0L }
        Dialog(onDismissRequest = { showPreSend = false }) {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Review before sending", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text("Provider: ${prefs.aiProvider.label}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Model: ${prefs.aiModel}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Images: ${images.size} (${FileStore.formatBytes(totalImgBytes)})", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Syllabus: ${syllabus.length} chars  |  PYQ: ${pyq.length} chars", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text(prompt.take(260), style = G1Type.caption, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton("Cancel", inverted = false, onClick = { showPreSend = false }, modifier = Modifier.weight(1f))
                    G1PillButton("Send now", onClick = {
                        showPreSend = false
                        val key = container.secretBox.readKey(prefs.aiProvider)
                        if (key.isNullOrBlank()) {
                            Toast.makeText(context, "API key missing", Toast.LENGTH_SHORT).show()
                            return@G1PillButton
                        }
                        generating = true
                        scope.launch {
                            val payload = AiPayload(prompt, syllabus, pyq, images.toList(), outputFormat)
                            val res = container.aiClient.generate(prefs.aiProvider, prefs.aiBaseUrl, prefs.aiModel, key, payload)
                            generating = false
                            res.onSuccess { text ->
                                aiOutput = text
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Request failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    }, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvasBottom)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = G1Spacing.screenMargin,
                end = G1Spacing.screenMargin,
                top = G1Spacing.md,
                bottom = G1Spacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.gridGap)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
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
                    Text("AI NOTES", style = G1Type.displayPage, color = colors.textPrimary)
                }
            }

            if (!hasKey) {
                item {
                    G1EmptyState(
                        icon = Icons.Rounded.Lock,
                        title = "Locked (BYOK)",
                        message = "Add your OpenAI-compatible, Anthropic, or Gemini API key in Settings. Both image analysis and note generation stay locked until you bring your key.",
                        actionLabel = "Open AI settings",
                        onAction = onOpenSettings
                    )
                }
            } else {
                item {
                    G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                        Text("Attach 3 to 4+ images", style = G1Type.displayCard, color = colors.onCardPrimary)
                        Spacer(modifier = Modifier.height(G1Spacing.xs))
                        Text(
                            "Add textbook photos, syllabus pages, and previous year questions for deeper notes.",
                            style = G1Type.caption,
                            color = colors.onCardPrimaryMuted
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(78.dp)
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
                            images.forEachIndexed { idx, path ->
                                AiThumb(path = path, onRemove = { images.removeAt(idx) })
                            }
                        }
                    }
                }

                item {
                    G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                            listOf("Study Notes", "Rich Doc", "Summary").forEach { fmt ->
                                G1FilterChip(fmt, selected = outputFormat == fmt, onClick = { outputFormat = fmt })
                            }
                        }
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        OutlinedTextField(
                            value = syllabus,
                            onValueChange = { syllabus = it },
                            label = { Text("Syllabus (optional, improves depth)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        OutlinedTextField(
                            value = pyq,
                            onValueChange = { pyq = it },
                            label = { Text("Previous year questions (optional)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text("Prompt") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.md))
                        G1PillButton(
                            text = "Preview & send",
                            icon = Icons.AutoMirrored.Rounded.Send,
                            onClick = { showPreSend = true },
                            enabled = prompt.isNotBlank() || images.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (aiOutput.isNotEmpty()) {
                    item {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                            Text("Editable output preview", style = G1Type.displayCard, color = colors.onCardPrimary)
                            Spacer(modifier = Modifier.height(G1Spacing.sm))
                            OutlinedTextField(
                                value = aiOutput,
                                onValueChange = { aiOutput = it },
                                minLines = 8,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                                G1PillButton("Save as Note", inverted = false, onClick = {
                                    onSaveAsNote("AI Study Note", aiOutput)
                                }, modifier = Modifier.weight(1f))
                                G1PillButton("Save as Doc", onClick = {
                                    onSaveAsDoc("AI Study Doc", aiOutput)
                                }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (generating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .padding(G1Spacing.xl),
                contentAlignment = Alignment.Center
            ) {
                G1LoadingState(label = "GENERATING WITH ${prefs.aiProvider.label.uppercase()}")
            }
        }
    }
}

@Composable
private fun AiThumb(path: String, onRemove: () -> Unit) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = withContext(Dispatchers.Default) { ImageEnhancer.decodeNormalized(path, 220) }
    }
    Box(
        modifier = Modifier
            .size(78.dp)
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
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(AccentRed)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}
