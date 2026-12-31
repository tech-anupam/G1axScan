package dev.anupam.g1axscan.feature.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.core.data.AiOutputTarget
import dev.anupam.g1axscan.core.data.AiThread
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.FormulaEvaluator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiLivePreviewCard(
    text: String,
    target: AiOutputTarget,
    modifier: Modifier = Modifier
) {
    val showSheet = target == AiOutputTarget.SHEET || (target != AiOutputTarget.NOTE && AiOutputParser.looksLikeSheetData(text))
    if (showSheet) {
        AiSheetPreview(raw = text, modifier = modifier)
    } else {
        AiDocPreview(raw = text, modifier = modifier)
    }
}

@Composable
private fun AiDocPreview(raw: String, modifier: Modifier = Modifier) {
    val blocks = remember(raw) { AiOutputParser.parseDocBlocks(raw) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(G1Radius.sm),
        color = Color(0xFFFAFAFA),
        contentColor = Color(0xFF141416),
        border = BorderStroke(1.dp, Color(0x22000000))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (blocks.isEmpty()) {
                Text("Waiting for output...", style = G1Type.monoLabel, color = Color(0xFF777777))
            }
            var numIdx = 1
            blocks.forEach { b ->
                when (b.kind) {
                    "H1" -> {
                        numIdx = 1
                        Text(b.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF101012))
                    }
                    "H2" -> {
                        numIdx = 1
                        Text(b.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E22))
                    }
                    "BULLET" -> {
                        numIdx = 1
                        Text("- ${b.text}", fontSize = 12.5.sp, color = Color(0xFF222226))
                    }
                    "NUMBERED" -> {
                        Text("${numIdx++}. ${b.text}", fontSize = 12.5.sp, color = Color(0xFF222226))
                    }
                    "TABLE" -> {
                        numIdx = 1
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .border(1.dp, Color(0xFFCCCCCC), RoundedCornerShape(4.dp))
                        ) {
                            b.rows.forEachIndexed { rIdx, row ->
                                Row(
                                    modifier = Modifier.background(if (rIdx == 0) Color(0xFFECECE8) else Color.White)
                                ) {
                                    row.forEach { cell ->
                                        Text(
                                            text = cell,
                                            fontSize = 11.sp,
                                            fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                            color = Color(0xFF141416),
                                            modifier = Modifier
                                                .width(104.dp)
                                                .border(0.5.dp, Color(0xFFD0D0CC))
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        numIdx = 1
                        Text(b.text, fontSize = 12.5.sp, color = Color(0xFF242428))
                    }
                }
            }
        }
    }
}

@Composable
private fun AiSheetPreview(raw: String, modifier: Modifier = Modifier) {
    val model = remember(raw) { AiOutputParser.parseSheetModel(raw) }
    val cellMap = remember(model) { model.cells.associateBy { it.col to it.row } }
    val getter: (Int, Int) -> String = remember(cellMap) { { c, r -> cellMap[c to r]?.raw.orEmpty() } }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(G1Radius.sm),
        color = Color(0xFFFAFAFA),
        contentColor = Color(0xFF141416),
        border = BorderStroke(1.dp, Color(0x22000000))
    ) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Row(modifier = Modifier.background(Color(0xFF18181A))) {
                Box(modifier = Modifier.width(30.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                    Text("#", style = G1Type.monoLabel, color = Color(0xFFAAAAAA))
                }
                for (c in 0 until model.colCount) {
                    val w = (model.colWidths.getOrNull(c) ?: 104).coerceIn(84, 170)
                    Box(modifier = Modifier.width(w.dp).padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text(FormulaEvaluator.colLetter(c), style = G1Type.monoLabel, color = Color.White)
                    }
                }
            }
            for (r in 0 until minOf(model.rowCount, 30)) {
                Row(modifier = Modifier.background(if (r == 0) Color(0xFFECECE8) else Color.White)) {
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .border(0.5.dp, Color(0xFFD0D0CC))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${r + 1}", style = G1Type.monoLabel, color = Color(0xFF666666))
                    }
                    for (c in 0 until model.colCount) {
                        val w = (model.colWidths.getOrNull(c) ?: 104).coerceIn(84, 170)
                        val cell = cellMap[c to r]
                        val display = when {
                            cell == null -> ""
                            cell.raw.startsWith("=") -> FormulaEvaluator.evaluate(cell.raw, getter)
                            else -> cell.raw
                        }
                        Box(
                            modifier = Modifier
                                .width(w.dp)
                                .border(0.5.dp, Color(0xFFD0D0CC))
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = display,
                                fontSize = 11.5.sp,
                                fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                                color = Color(0xFF141416),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (model.rowCount > 30) {
                Text(
                    text = "+${model.rowCount - 30} more rows (all saved on export)",
                    style = G1Type.monoLabel,
                    color = Color(0xFF666666),
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}

@Composable
fun AiExportDialog(
    title: String,
    onDismiss: () -> Unit,
    onExportDocx: (share: Boolean) -> Unit,
    onExportXlsx: (share: Boolean) -> Unit,
    onExportPdf: (share: Boolean) -> Unit,
    onExportText: (share: Boolean) -> Unit
) {
    val colors = G1Theme.colors
    Dialog(onDismissRequest = onDismiss) {
        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Export & share", style = G1Type.displayCard, color = colors.onCardPrimary)
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colors.onCardPrimaryMuted,
                    modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, style = G1Type.monoLabel, color = colors.onCardPrimaryMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            G1DottedDivider()
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            ExportOptionRow("Word (.docx)", Icons.Rounded.Description, onShare = { onExportDocx(true) }, onSave = { onExportDocx(false) })
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            ExportOptionRow("Excel (.xlsx)", Icons.Rounded.GridOn, onShare = { onExportXlsx(true) }, onSave = { onExportXlsx(false) })
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            ExportOptionRow("Document (.pdf)", Icons.Rounded.PictureAsPdf, onShare = { onExportPdf(true) }, onSave = { onExportPdf(false) })
            Spacer(modifier = Modifier.height(G1Spacing.xs))
            ExportOptionRow("Markdown (.md)", Icons.Rounded.Description, onShare = { onExportText(true) }, onSave = { onExportText(false) })
        }
    }
}

@Composable
private fun ExportOptionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onShare: () -> Unit,
    onSave: () -> Unit
) {
    val colors = G1Theme.colors
    Surface(
        shape = RoundedCornerShape(G1Radius.sm),
        color = colors.cardSubtle,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.onCardPrimary, modifier = Modifier.size(18.dp))
            Text(label, style = G1Type.bodyMedium, color = colors.onCardPrimary, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.SaveAlt,
                contentDescription = "Save to Downloads",
                tint = colors.onCardPrimary,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onSave)
                    .padding(6.dp)
            )
            Icon(
                Icons.Rounded.IosShare,
                contentDescription = "Share",
                tint = colors.onCardPrimary,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onShare)
                    .padding(6.dp)
            )
        }
    }
}

@Composable
fun AiThreadsDialog(
    threads: List<AiThread>,
    activeThreadId: String,
    onDismiss: () -> Unit,
    onNewThread: () -> Unit,
    onSelectThread: (AiThread) -> Unit,
    onDeleteThread: (String) -> Unit
) {
    val colors = G1Theme.colors
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.ENGLISH) }
    Dialog(onDismissRequest = onDismiss) {
        G1BentoCard(contentPadding = PaddingValues(G1Spacing.cardPaddingLarge)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved sessions", style = G1Type.displayCard, color = colors.onCardPrimary)
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colors.onCardPrimaryMuted,
                    modifier = Modifier.size(22.dp).clickable(onClick = onDismiss)
                )
            }
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            G1PillButton(
                text = "New session",
                icon = Icons.Rounded.Add,
                onClick = {
                    onNewThread()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            G1DottedDivider()
            Spacer(modifier = Modifier.height(G1Spacing.sm))
            if (threads.isEmpty()) {
                Text("No saved sessions yet.", style = G1Type.caption, color = colors.onCardPrimaryMuted)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(threads, key = { it.id }) { t ->
                        val active = t.id == activeThreadId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(G1Radius.sm))
                                .clickable {
                                    onSelectThread(t)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(G1Radius.sm),
                            color = if (active) colors.cardInverted else colors.cardSubtle,
                            contentColor = if (active) colors.onCardInverted else colors.onCardPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, style = G1Type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${t.messages.size} msgs  |  ${fmt.format(Date(t.updatedAt))}",
                                        style = G1Type.monoLabel,
                                        color = if (active) colors.onCardInvertedMuted else colors.onCardPrimaryMuted
                                    )
                                }
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete session",
                                    tint = AccentRed,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onDeleteThread(t.id) }
                                        .padding(5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
