package dev.anupam.g1axscan.feature.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.BuildConfig
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.crash.CrashHandler
import dev.anupam.g1axscan.core.data.AiProvider
import dev.anupam.g1axscan.core.data.AppPrefs
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1CircularToggle
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1InfoSheet
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1StatusDot
import dev.anupam.g1axscan.core.designsystem.G1Switch
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.designsystem.ThemeMode
import dev.anupam.g1axscan.core.engine.AppUpdater
import dev.anupam.g1axscan.core.engine.ScanFilter
import dev.anupam.g1axscan.core.engine.UpdateCheckResult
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
    var aiExpanded by remember { mutableStateOf(false) }
    var storage by remember { mutableStateOf(container.repository.storageBreakdown()) }
    var showInfo by remember { mutableStateOf(false) }

    // Update UI only appears when internet is connected OR user explicitly clicks Check for updates.
    var internetOn by remember { mutableStateOf(AppUpdater.isInternetConnected(context)) }
    var userRequestedUpdateCheck by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    fun runUpdateCheck(manual: Boolean) {
        if (manual) userRequestedUpdateCheck = true
        val connected = AppUpdater.isInternetConnected(context)
        internetOn = connected
        if (!connected) {
            if (manual) {
                updateResult = UpdateCheckResult.Offline
            }
            return
        }
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val res = AppUpdater.checkLatestRelease(context)
            updateResult = res
            checkingUpdate = false
        }
    }

    LaunchedEffect(Unit) {
        val connected = AppUpdater.isInternetConnected(context)
        internetOn = connected
        if (connected) {
            runUpdateCheck(manual = false)
        }
    }

    fun updatePrefs(next: AppPrefs) {
        prefs = next
        container.prefsStore.save(next)
    }

    if (showInfo) {
        G1InfoSheet(onDismiss = { showInfo = false })
    }

    val showUpdateCard = userRequestedUpdateCheck || (internetOn && updateResult != null)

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SETTINGS", style = G1Type.displayPage, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(G1Spacing.xs))
                    Text(
                        text = "dev.anupam.g1axscan  |  v${BuildConfig.VERSION_NAME}",
                        style = G1Type.monoLabel,
                        color = colors.textMuted
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colors.cardPrimary,
                    contentColor = colors.onCardPrimary,
                    border = BorderStroke(1.dp, colors.hairlineOnPrimary),
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable { showInfo = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Info, contentDescription = "About", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        // Update banner card: strictly hidden unless internet is connected or user clicked Check for updates
        item {
            AnimatedVisibility(
                visible = showUpdateCard,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val res = updateResult
                when {
                    checkingUpdate -> {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPadding)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onCardPrimary
                                )
                                Text(
                                    text = "Checking GitHub for updates...",
                                    style = G1Type.bodyMedium,
                                    color = colors.onCardPrimary
                                )
                            }
                        }
                    }
                    res is UpdateCheckResult.UpdateAvailable -> {
                        G1BentoCard(inverted = true, contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = AccentRed,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Update ${res.release.tagName}",
                                        style = G1Type.displayCard,
                                        color = colors.onCardInverted
                                    )
                                }
                                G1StatusDot(size = 8.dp)
                            }
                            Spacer(modifier = Modifier.height(G1Spacing.xs))
                            val sizePart = if (res.release.apkSizeBytes > 0) {
                                "  |  ${FileStore.formatBytes(res.release.apkSizeBytes)}"
                            } else ""
                            Text(
                                text = "Installed v${res.currentVersion}$sizePart",
                                style = G1Type.monoLabel,
                                color = colors.onCardInvertedMuted
                            )
                            if (res.release.releaseNotes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(G1Spacing.sm))
                                Text(
                                    text = res.release.releaseNotes.take(280),
                                    style = G1Type.caption,
                                    color = colors.onCardInvertedMuted,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(G1Spacing.md))
                            Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                                val dlUrl = res.release.apkDownloadUrl ?: res.release.releasePageUrl
                                G1PillButton(
                                    text = if (res.release.apkDownloadUrl != null) "Download APK" else "Open Release",
                                    icon = Icons.Rounded.Download,
                                    inverted = false,
                                    onClick = { AppUpdater.openReleaseUrl(context, dlUrl) },
                                    modifier = Modifier.weight(1f)
                                )
                                G1PillButton(
                                    text = "Details",
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    inverted = false,
                                    onClick = { AppUpdater.openReleaseUrl(context, res.release.releasePageUrl) },
                                    modifier = Modifier.weight(0.75f)
                                )
                            }
                        }
                    }
                    res is UpdateCheckResult.UpToDate -> {
                        G1BentoCard(contentPadding = PaddingValues(horizontal = G1Spacing.cardPadding, vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF22C55E),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text("Up to date", style = G1Type.title, color = colors.onCardPrimary)
                                        Text(
                                            text = "Running v${res.currentVersion} (latest on GitHub)",
                                            style = G1Type.caption,
                                            color = colors.onCardPrimaryMuted
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { runUpdateCheck(manual = true) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-check", tint = colors.onCardPrimaryMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    res is UpdateCheckResult.Offline -> {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPadding)) {
                            Text("No internet connection", style = G1Type.title, color = colors.onCardPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Connect to Wi-Fi or mobile data and tap Check for updates again.",
                                style = G1Type.caption,
                                color = colors.onCardPrimaryMuted
                            )
                        }
                    }
                    res is UpdateCheckResult.Error -> {
                        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPadding)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Could not check updates", style = G1Type.title, color = colors.onCardPrimary)
                                    Text(res.message, style = G1Type.caption, color = colors.onCardPrimaryMuted, maxLines = 2)
                                }
                                G1PillButton("Retry", inverted = false, onClick = { runUpdateCheck(manual = true) })
                            }
                        }
                    }
                }
            }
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
                Text("Scanner & PDF", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Text("Default scan style", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
                ) {
                    listOf(
                        ScanFilter.ENHANCE,
                        ScanFilter.ORIGINAL,
                        ScanFilter.PHOTO,
                        ScanFilter.NO_SHADOW,
                        ScanFilter.BOOK,
                        ScanFilter.BW,
                        ScanFilter.LIGHTEN
                    ).forEach { f ->
                        G1FilterChip(
                            label = f.label,
                            selected = prefs.defaultFilter == f.name,
                            onClick = { updatePrefs(prefs.copy(defaultFilter = f.name)) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                G1DottedDivider()
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                TogglePrefRow("Grid overlay", "Show alignment grid on camera", prefs.gridOverlay) {
                    updatePrefs(prefs.copy(gridOverlay = it))
                }
                G1DottedDivider()
                TogglePrefRow("Hindi OCR pack", "Read Hindi text along with English", prefs.hindiOcrEnabled) {
                    updatePrefs(prefs.copy(hindiOcrEnabled = it))
                }
                G1DottedDivider()
                TogglePrefRow("Keep PDF text selectable", "Keep text searchable when compressing", prefs.keepPdfText) {
                    updatePrefs(prefs.copy(keepPdfText = it))
                }
            }
        }

        // Collapsible optional AI helper so everyday users get a calm, uncluttered Settings screen
        item {
            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(G1Radius.sm))
                        .clickable { aiExpanded = !aiExpanded }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.cardSubtle,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.onCardPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text("AI Helper (Optional)", style = G1Type.title, color = colors.onCardPrimary)
                            Text(
                                text = if (hasKey) "Key saved ($masked)" else "Tap to add your own API key",
                                style = G1Type.caption,
                                color = colors.onCardPrimaryMuted
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (hasKey) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (hasKey) Color(0xFF22C55E) else colors.onCardPrimaryMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = if (aiExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (aiExpanded) "Collapse" else "Expand",
                            tint = colors.onCardPrimaryMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = aiExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(G1Spacing.md))
                        G1DottedDivider()
                        Spacer(modifier = Modifier.height(G1Spacing.sm))
                        Text(
                            text = "Keys are encrypted on your phone with Android Keystore and never shared.",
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
                            shape = RoundedCornerShape(G1Radius.md),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.xs))
                        OutlinedTextField(
                            value = prefs.aiModel,
                            onValueChange = { updatePrefs(prefs.copy(aiModel = it)) },
                            label = { Text("Model") },
                            singleLine = true,
                            shape = RoundedCornerShape(G1Radius.md),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(G1Spacing.xs))
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            label = { Text("API key") },
                            singleLine = true,
                            shape = RoundedCornerShape(G1Radius.md),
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
                                G1PillButton("Open AI Helper", onClick = onOpenAi, modifier = Modifier.weight(1f))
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
            }
        }

        item {
            val total = storage.totalAppBytes.coerceAtLeast(1L).toFloat()
            val scanFrac = (storage.scansBytes / total).coerceIn(0f, 1f)
            val importFrac = (storage.pdfsBytes / total).coerceIn(0f, 1f)
            val exportFrac = (storage.exportsBytes / total).coerceIn(0f, 1f)
            val cacheFrac = (storage.cacheBytes / total).coerceIn(0f, 1f)

            G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Storage", style = G1Type.displayCard, color = colors.onCardPrimary)
                    Text(
                        text = FileStore.formatBytes(storage.totalAppBytes),
                        style = G1Type.monoLabel,
                        color = colors.onCardPrimaryMuted
                    )
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                // Stacked horizontal breakdown bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(G1Radius.pill))
                        .background(colors.barInactive),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (scanFrac > 0.01f) {
                        Box(modifier = Modifier.weight(scanFrac).height(10.dp).background(colors.onCardPrimary))
                    }
                    if (importFrac > 0.01f) {
                        Box(modifier = Modifier.weight(importFrac).height(10.dp).background(colors.onCardPrimaryMuted))
                    }
                    if (exportFrac > 0.01f) {
                        Box(modifier = Modifier.weight(exportFrac).height(10.dp).background(Color(0xFF34D399)))
                    }
                    if (cacheFrac > 0.01f) {
                        Box(modifier = Modifier.weight(cacheFrac).height(10.dp).background(AccentRed))
                    }
                }
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StorageLegend("Scans", FileStore.formatBytes(storage.scansBytes), colors.onCardPrimary)
                    StorageLegend("Imports", FileStore.formatBytes(storage.pdfsBytes), colors.onCardPrimaryMuted)
                    StorageLegend("Exports", FileStore.formatBytes(storage.exportsBytes), Color(0xFF34D399))
                    StorageLegend("Cache", FileStore.formatBytes(storage.cacheBytes), AccentRed)
                }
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
                Dialog(onDismissRequest = { showCrashLog = false }) {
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
                Text("App & Updates", style = G1Type.displayCard, color = colors.onCardPrimary)
                Spacer(modifier = Modifier.height(G1Spacing.xs))
                Text(
                    text = "Check GitHub for new releases or open links and support.",
                    style = G1Type.caption,
                    color = colors.onCardPrimaryMuted
                )
                Spacer(modifier = Modifier.height(G1Spacing.md))
                G1PillButton(
                    text = if (checkingUpdate) "Checking..." else "Check for updates",
                    icon = Icons.Rounded.SystemUpdate,
                    inverted = true,
                    enabled = !checkingUpdate,
                    onClick = { runUpdateCheck(manual = true) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(G1Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(G1Spacing.sm)) {
                    G1PillButton(
                        text = "About & links",
                        icon = Icons.Rounded.Info,
                        inverted = false,
                        onClick = { showInfo = true },
                        modifier = Modifier.weight(1f)
                    )
                    if (lastCrash != null) {
                        G1PillButton(
                            text = "Crash log",
                            inverted = false,
                            onClick = { showCrashLog = true },
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageLegend(label: String, value: String, color: Color) {
    val colors = G1Theme.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(label, style = G1Type.caption, color = colors.onCardPrimaryMuted)
        }
        Spacer(modifier = Modifier.width(2.dp))
        Text(value, style = G1Type.monoLabel, color = colors.onCardPrimary)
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
