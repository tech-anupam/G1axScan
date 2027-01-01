package dev.anupam.g1axscan.feature.signature

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1SearchBar
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.GoogleFontCategory
import dev.anupam.g1axscan.core.engine.GoogleFontItem
import dev.anupam.g1axscan.core.engine.GoogleFontsClient
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleFontsPickerSheet(
    sampleText: String,
    activeFontFamilyName: String?,
    onDismiss: () -> Unit,
    onSelectFont: (family: String, typeface: Typeface) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var loadingCatalog by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var allFonts by remember { mutableStateOf<List<GoogleFontItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GoogleFontCategory.HANDWRITING) }
    var visibleCount by remember { mutableIntStateOf(PAGE_SIZE) }
    var selectingFamily by remember { mutableStateOf<String?>(null) }

    val loadedTypefaces = remember { mutableStateMapOf<String, Typeface>() }
    val failedFamilies = remember { mutableStateMapOf<String, Boolean>() }

    fun loadCatalog(force: Boolean) {
        loadingCatalog = true
        catalogError = null
        scope.launch {
            GoogleFontsClient.loadCatalog(context, forceRefresh = force)
                .onSuccess { list ->
                    allFonts = list
                    loadingCatalog = false
                }
                .onFailure { err ->
                    catalogError = err.message ?: "Failed to load Google Fonts"
                    loadingCatalog = false
                }
        }
    }

    LaunchedEffect(Unit) {
        loadCatalog(force = false)
    }

    val filtered = remember(allFonts, query, category) {
        val q = query.trim()
        allFonts.filter { item ->
            val catOk = category.apiValue == null || item.category.equals(category.apiValue, ignoreCase = true)
            val qOk = q.isEmpty() || item.family.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    LaunchedEffect(query, category) {
        visibleCount = PAGE_SIZE
        listState.scrollToItem(0)
    }

    val pageItems = remember(filtered, visibleCount) {
        filtered.take(visibleCount)
    }
    val hasMore = visibleCount < filtered.size

    // Lazy infinite-scroll pagination: automatically append next page of 20 fonts near bottom
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= (pageItems.size - 4).coerceAtLeast(0)
        }
    }
    LaunchedEffect(shouldLoadMore, hasMore, pageItems.size) {
        if (shouldLoadMore && hasMore) {
            visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(filtered.size)
        }
    }

    val previewText = sampleText.trim().take(18).ifEmpty { "Signature" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardPrimary,
        contentColor = colors.onCardPrimary,
        shape = RoundedCornerShape(topStart = G1Radius.cardLarge, topEnd = G1Radius.cardLarge)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = G1Spacing.screenMargin)
                .padding(bottom = G1Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Google Fonts", style = G1Type.displayPage, color = colors.onCardPrimary)
                    Text(
                        text = if (filtered.isNotEmpty()) {
                            "Showing ${pageItems.size} of ${filtered.size} fonts"
                        } else "Live online font library",
                        style = G1Type.monoLabel,
                        color = colors.onCardPrimaryMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = colors.onCardPrimaryMuted)
                }
            }

            G1SearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search fonts (e.g. Great Vibes, Pacifico)"
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
            ) {
                GoogleFontCategory.entries.forEach { cat ->
                    G1FilterChip(
                        label = cat.label,
                        selected = category == cat,
                        onClick = { category = cat }
                    )
                }
            }

            G1DottedDivider()

            when {
                loadingCatalog -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = colors.onCardPrimary
                            )
                            Text("Loading Google Fonts...", style = G1Type.caption, color = colors.onCardPrimaryMuted)
                        }
                    }
                }
                catalogError != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = colors.onCardPrimaryMuted, modifier = Modifier.size(30.dp))
                            Text(catalogError ?: "Offline", style = G1Type.body, color = colors.onCardPrimaryMuted)
                            G1PillButton(
                                text = "Retry",
                                icon = Icons.Rounded.Refresh,
                                inverted = false,
                                onClick = { loadCatalog(force = true) }
                            )
                        }
                    }
                }
                pageItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No fonts match \"$query\"", style = G1Type.body, color = colors.onCardPrimaryMuted)
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 260.dp, max = 430.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        itemsIndexed(pageItems, key = { _, item -> item.family }) { _, fontItem ->
                            val tf = loadedTypefaces[fontItem.family]
                            val failed = failedFamilies[fontItem.family] == true
                            val isSelected = activeFontFamilyName == fontItem.family
                            val isCached = remember(fontItem.family, tf) {
                                tf != null || GoogleFontsClient.isCachedOnDisk(context, fontItem.family)
                            }
                            val isBusySelecting = selectingFamily == fontItem.family

                            LaunchedEffect(fontItem.family) {
                                if (loadedTypefaces.containsKey(fontItem.family) || failedFamilies.containsKey(fontItem.family)) {
                                    return@LaunchedEffect
                                }
                                GoogleFontsClient.cachedTypeface(context, fontItem.family)?.let { cached ->
                                    loadedTypefaces[fontItem.family] = cached
                                    return@LaunchedEffect
                                }
                                GoogleFontsClient.fetchTypeface(context, fontItem.family)
                                    .onSuccess { fetched -> loadedTypefaces[fontItem.family] = fetched }
                                    .onFailure { failedFamilies[fontItem.family] = true }
                            }

                            val bg = if (isSelected) colors.cardInverted else colors.cardSubtle
                            val fg = if (isSelected) colors.onCardInverted else colors.onCardPrimary
                            val fgMuted = if (isSelected) colors.onCardInvertedMuted else colors.onCardPrimaryMuted

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(G1Radius.md))
                                    .clickable(enabled = !isBusySelecting) {
                                        val ready = loadedTypefaces[fontItem.family]
                                        if (ready != null) {
                                            onSelectFont(fontItem.family, ready)
                                            onDismiss()
                                        } else {
                                            selectingFamily = fontItem.family
                                            scope.launch {
                                                GoogleFontsClient.fetchTypeface(context, fontItem.family)
                                                    .onSuccess { fetched ->
                                                        loadedTypefaces[fontItem.family] = fetched
                                                        onSelectFont(fontItem.family, fetched)
                                                        onDismiss()
                                                    }
                                                    .onFailure {
                                                        failedFamilies[fontItem.family] = true
                                                    }
                                                selectingFamily = null
                                            }
                                        }
                                    },
                                shape = RoundedCornerShape(G1Radius.md),
                                color = bg,
                                contentColor = fg,
                                border = BorderStroke(1.dp, if (isSelected) colors.hairlineOnInverted else colors.hairlineOnPrimary)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = previewText,
                                            fontFamily = if (tf != null) FontFamily(tf) else FontFamily.Cursive,
                                            fontSize = 24.sp,
                                            color = if (tf != null) fg else fgMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${fontItem.family}  |  ${fontItem.category}",
                                            style = G1Type.monoLabel,
                                            color = fgMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    when {
                                        isSelected -> Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = fg,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        isBusySelecting || (tf == null && !failed) -> CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = fgMuted
                                        )
                                        isCached -> Box(
                                            modifier = Modifier
                                                .size(20.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Cached",
                                                tint = Color(0xFF22C55E),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        else -> Icon(
                                            Icons.Rounded.CloudDownload,
                                            contentDescription = "Tap to load",
                                            tint = fgMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (hasMore) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    G1PillButton(
                                        text = "Load more (${filtered.size - pageItems.size} left)",
                                        inverted = false,
                                        onClick = { visibleCount = (visibleCount + PAGE_SIZE).coerceAtMost(filtered.size) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
