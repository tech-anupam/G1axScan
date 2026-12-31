package dev.anupam.g1axscan.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.crash.CrashHandler
import dev.anupam.g1axscan.core.data.AiProvider
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1CircularToggle
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1InfoSheet
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Switch
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.designsystem.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: G1Container,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenAi: () -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    var prefs by remember { mutableStateOf(container.prefsStore.load()) }
    var keyInput by remember { mutableStateOf("") }
    var hasKey by remember(prefs.aiProvider) { mutableStateOf(container.secretBox.hasKey(prefs.aiProvider)) }
    var masked by remember(prefs.aiProvider) { mutableStateOf(container.secretBox.maskedKey(prefs.aiProvider)) }
    var testStatus by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var storage by remember { mutableStateOf(container.repository.storageBreakdown()) }
    var showInfo by remember { mutableStateOf(false) }

    fun updatePrefs(next: dev.anupam.g1axscan.core.data.AppPrefs) {
        prefs = next
        container.prefsStore.save(next)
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
            Text("SETTINGS", style = G1Type.displayPage, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            Text("dev.anupam.g1axscan  |  v1.0.0", style = G1Type.monoLabel, color = colors.textMuted)
        }

        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Appearance", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    G1CircularToggle(
                        icon = Icons.Rounded.DarkMode,
                        contentDescription = "Dark theme",
                        label = "Dark",
                        active = themeMode == ThemeMode.DARK,
                        onToggle = {
                            updatePrefs(prefs.copy(themeMode = ThemeMode.DARK))
                            onThemeModeChange(ThemeMode.DARK)
                        }
                    )
                    G1CircularToggle(
                        icon = Icons.Rounded.LightMode,
                        contentDescription = "Light theme",
                        label = "Light",
                        active = themeMode == ThemeMode.LIGHT,
                        onToggle = {
                            updatePrefs(prefs.copy(themeMode = ThemeMode.LIGHT))
                            onThemeModeChange(ThemeMode.LIGHT)
                        }
                    )
                    G1CircularToggle(
                        icon = Icons.Rounded.BrightnessAuto,
                        contentDescription = "System theme",
                        label = "System",
                        active = themeMode == ThemeMode.SYSTEM,
                        onToggle = {
                            updatePrefs(prefs.copy(themeMode = ThemeMode.SYSTEM))
                            onThemeModeChange(ThemeMode.SYSTEM)
                        }
                    )
                }
            }
        }

        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AI Notes (BYOK)", style = G1Type.displayCard, color = colors.onCardPrimary)
                    Icon(
                        imageVector = if (hasKey) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.onCardPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = "Encrypted with Android Keystore. Never logged. Stored key: $masked",
                    style = G1Type.caption,
                    color = colors.onCardPrimaryMuted
                )
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)
                ) {
                    AiProvider.entries.forEach { p ->
                        G1FilterChip(
                            label = p.label,
                            selected = prefs.aiProvider == p,
                            onClick = {
                                updatePrefs(
                                    prefs.copy(
                                        aiProvider = p,
                                        aiBaseUrl = p.defaultBaseUrl,
                                        aiModel = p.defaultModel
                                    )
                                )
                                hasKey = container.secretBox.hasKey(p)
                                masked = container.secretBox.maskedKey(p)
                                testStatus = ""
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                OutlinedTextField(
                    value = prefs.aiBaseUrl,
                    onValueChange = { updatePrefs(prefs.copy(aiBaseUrl = it)) },
                    label = { Text("Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                OutlinedTextField(
                    value = prefs.aiModel,
                    onValueChange = { updatePrefs(prefs.copy(aiModel = it)) },
                    label = { Text("Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                G1PillButton(
                    text = "Get ${prefs.aiProvider.label.substringBefore('-')} API key",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    inverted = false,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prefs.aiProvider.keyUrl)))
                        }.onFailure {
                            Toast.makeText(context, prefs.aiProvider.keyUrl, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton(
                        text = "Save key",
                        icon = Icons.Rounded.Key,
                        onClick = {
                            container.secretBox.saveKey(prefs.aiProvider, keyInput)
                            keyInput = ""
                            hasKey = container.secretBox.hasKey(prefs.aiProvider)
                            masked = container.secretBox.maskedKey(prefs.aiProvider)
                            Toast.makeText(context, if (hasKey) "Key encrypted & saved" else "Key cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    G1PillButton(
                        text = if (testing) "Testing..." else "Test",
                        inverted = false,
                        enabled = !testing && hasKey,
                        onClick = {
                            val raw = container.secretBox.readKey(prefs.aiProvider) ?: return@G1PillButton
                            testing = true
                            testStatus = "Checking..."
                            scope.launch {
                                val res = container.aiClient.testConnection(
                                    prefs.aiProvider,
                                    prefs.aiBaseUrl,
                                    prefs.aiModel,
                                    raw
                                )
                                testing = false
                                testStatus = res.fold(
                                    onSuccess = { it },
                                    onFailure = { it.message ?: "Failed" }
                                )
                            }
                        },
                        modifier = Modifier.weight(0.75f)
                    )
                }
                if (testStatus.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Text(testStatus, style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                }
                if (hasKey) {
                    Spacer(modifier = Modifier.height(G1Spacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                        G1PillButton("Open AI Notes", onClick = onOpenAi, modifier = Modifier.weight(1f))
                        G1PillButton("Clear key", inverted = false, onClick = {
                            container.secretBox.clearKey(prefs.aiProvider)
                            hasKey = false
                            masked = "Not set"
                            testStatus = ""
                        }, modifier = Modifier.weight(0.8f))
                    }
                }
            }
        }

        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Scan & OCR defaults", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                TogglePrefRow("Grid overlay", "Show rule-of-thirds guides in camera", prefs.gridOverlay) {
                    updatePrefs(prefs.copy(gridOverlay = it))
                }
                G1DottedDivider()
                TogglePrefRow("Hindi OCR pack", "Enable Devanagari alongside English", prefs.hindiOcrEnabled) {
                    updatePrefs(prefs.copy(hindiOcrEnabled = it))
                }
                G1DottedDivider()
                TogglePrefRow("Keep PDF text as text", "Preserve selectable text during compression", prefs.keepPdfText) {
                    updatePrefs(prefs.copy(keepPdfText = it))
                }
            }
        }

        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("Storage", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text("Scans: ${FileStore.formatBytes(storage.scansBytes)}  |  Imports: ${FileStore.formatBytes(storage.pdfsBytes)}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Text("Exports: ${FileStore.formatBytes(storage.exportsBytes)}  |  Cache: ${FileStore.formatBytes(storage.cacheBytes)}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1PillButton(
                    text = "Clear cache",
                    icon = Icons.Rounded.DeleteSweep,
                    inverted = false,
                    onClick = {
                        container.fileStore.clearCache()
                        storage = container.repository.storageBreakdown()
                        Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        item {
            val lastCrash = remember { CrashHandler.readLastCrash(context) }
            var showCrashLog by remember { mutableStateOf(false) }
            if (showCrashLog && lastCrash != null) {
                androidx.compose.ui.window.Dialog(onDismissRequest = { showCrashLog = false }) {
                    G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                        Text("Last crash log", style = G1Type.displayCard, color = colors.onCardPrimary)
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        Text(lastCrash.take(1600), style = G1Type.mono, color = colors.onCardPrimaryMuted)
                        Spacer(modifier = Modifier.height(G1Spacing.md))
                        Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                            G1PillButton("Clear", inverted = false, onClick = {
                                CrashHandler.clearLastCrash(context)
                                showCrashLog = false
                            }, modifier = Modifier.weight(1f))
                            G1PillButton("Close", onClick = { showCrashLog = false }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Text("About G1axScan", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text("Repository, portfolio, and paid development contact.", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(G1Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton(
                        text = "Links and contact",
                        icon = Icons.Rounded.Info,
                        inverted = false,
                        onClick = { showInfo = true }
                    )
                    if (lastCrash != null) {
                        G1PillButton(
                            text = "Crash log",
                            inverted = false,
                            onClick = { showCrashLog = true }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TogglePrefRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = G1Theme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = G1Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = G1Type.title, color = colors.onCardPrimary)
            Text(subtitle, style = G1Type.caption, color = colors.onCardPrimaryMuted)
        }
        G1Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
