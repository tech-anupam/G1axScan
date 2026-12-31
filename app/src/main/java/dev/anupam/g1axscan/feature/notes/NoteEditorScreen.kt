package dev.anupam.g1axscan.feature.notes

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(
    itemId: String,
    container: G1Container,
    onBack: () -> Unit,
    onSendToDoc: (String, String) -> Unit,
    onSendToAi: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    var entity by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }

    LaunchedEffect(itemId) {
        val loaded = container.repository.getItem(itemId)
        entity = loaded
        title = loaded?.title.orEmpty()
        body = loaded?.contentJson.orEmpty()
        tags = loaded?.tagsCsv.orEmpty()
    }

    fun persist(closeAfter: Boolean = false) {
        val current = entity ?: return
        scope.launch {
            val updated = current.copy(
                title = title.trim().ifEmpty { "Untitled note" },
                contentJson = body,
                ocrText = body,
                tagsCsv = tags,
                sizeBytes = body.toByteArray(Charsets.UTF_8).size.toLong()
            )
            container.repository.saveItem(updated)
            entity = updated
            Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
            if (closeAfter) onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBottom)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = G1Spacing.screenMargin, vertical = G1Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(G1Spacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(G1Spacing.minTouch)
                    .clip(CircleShape)
                    .clickable { persist(closeAfter = true) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("NOTE", style = G1Type.displayCard, color = colors.textPrimary)
            Surface(
                modifier = Modifier
                    .size(G1Spacing.minTouch)
                    .clip(CircleShape)
                    .clickable { persist(closeAfter = false) },
                shape = CircleShape,
                color = colors.cardInverted,
                contentColor = colors.onCardInverted
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, contentDescription = "Save")
                }
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = tags,
            onValueChange = { tags = it },
            label = { Text("Tags (comma separated)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Content") },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            G1PillButton(
                text = "To Doc",
                icon = Icons.Rounded.Description,
                inverted = false,
                onClick = { onSendToDoc(title, body) },
                modifier = Modifier.weight(1f)
            )
            G1PillButton(
                text = "Ask AI",
                icon = Icons.Rounded.AutoAwesome,
                inverted = true,
                onClick = { onSendToAi(body) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(G1Spacing.xs))
    }
}
