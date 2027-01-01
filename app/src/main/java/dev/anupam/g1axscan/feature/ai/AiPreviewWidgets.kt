package dev.anupam.g1axscan.feature.ai

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.anupam.g1axscan.core.data.AiOutputTarget
import dev.anupam.g1axscan.core.data.AiThread
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1DottedDivider
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.FormulaEvaluator
import dev.anupam.g1axscan.core.designsystem.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiProseSegmentsView(
    segments: List<AiRenderSegment>,
    modifier: Modifier = Modifier,
    emptyPlaceholder: String = "Thinking...",
    onCopySnippet: ((AiGeneratedFile) -> Unit)? = null
) {
    val colors = G1Theme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (segments.isEmpty()) {
            Text(emptyPlaceholder, style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
        }
        segments.forEach { seg ->
            when (seg) {
                is AiRenderSegment.Heading -> {
                    when (seg.level) {
                        1 -> {
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                Text(
                                    text = renderInlineMarkdown(seg.text, colors.onCardPrimary),
                                    fontSize = 18.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onCardPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider(color = colors.hairlineOnPrimary)
                            }
                        }
                        2 -> Text(
                            text = renderInlineMarkdown(seg.text, colors.onCardPrimary),
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onCardPrimary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        else -> Text(
                            text = renderInlineMarkdown(seg.text, colors.onCardPrimary),
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onCardPrimary
                        )
                    }
                }
                is AiRenderSegment.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentRed,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = renderInlineMarkdown(seg.text, colors.onCardPrimary),
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = colors.onCardPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is AiRenderSegment.Numbered -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${seg.index}.",
                            style = G1Type.monoLabel,
                            color = AccentRed,
                            modifier = Modifier.padding(top = 3.dp, end = 8.dp)
                        )
                        Text(
                            text = renderInlineMarkdown(seg.text, colors.onCardPrimary),
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = colors.onCardPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is AiRenderSegment.Quote -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(G1Radius.sm),
                        color = colors.cardSubtle,
                        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                    ) {
                        Text(
                            text = renderInlineMarkdown(seg.text, colors.onCardPrimaryMuted),
                            fontSize = 13.sp,
                            fontStyle = FontStyle.Italic,
                            lineHeight = 19.sp,
                            color = colors.onCardPrimaryMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                AiRenderSegment.Divider -> G1DottedDivider(modifier = Modifier.padding(vertical = 2.dp))
                is AiRenderSegment.Table -> {
                    val colCount = seg.rows.maxOfOrNull { it.size } ?: 0
                    if (colCount > 0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(G1Radius.sm),
                            color = colors.cardSubtle,
                            border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                        ) {
                            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                seg.rows.forEachIndexed { rIdx, row ->
                                    val isHeader = rIdx == 0
                                    val rowBg = when {
                                        isHeader -> colors.cardInverted
                                        rIdx % 2 == 0 -> colors.cardPrimary
                                        else -> colors.cardSubtle
                                    }
                                    val rowFg = if (isHeader) colors.onCardInverted else colors.onCardPrimary
                                    Row(modifier = Modifier.background(rowBg)) {
                                        for (c in 0 until colCount) {
                                            val cell = row.getOrNull(c).orEmpty()
                                            val isNum = cell.replace(",", "").replace("$", "").replace("%", "").trim().toDoubleOrNull() != null
                                            Box(
                                                modifier = Modifier
                                                    .width(120.dp)
                                                    .border(0.5.dp, colors.hairlineOnPrimary)
                                                    .padding(horizontal = 9.dp, vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = renderInlineMarkdown(cell, rowFg),
                                                    fontSize = 12.sp,
                                                    fontFamily = if (!isHeader && isNum) MonoFontFamily else null,
                                                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                                    textAlign = if (!isHeader && isNum) TextAlign.End else TextAlign.Start,
                                                    color = rowFg,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is AiRenderSegment.CodeOrFile -> {
                    val snippetObj = remember(seg) {
                        AiGeneratedFile(
                            fileName = AiOutputParser.sanitizeFileName(
                                seg.fileName ?: "snippet.${seg.language.ifBlank { "txt" }}",
                                "snippet.txt"
                            ),
                            language = seg.language.ifBlank { "txt" },
                            content = seg.content
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(G1Radius.sm),
                        color = colors.cardSubtle,
                        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardInverted.copy(alpha = 0.90f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, tint = colors.onCardInverted, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = seg.language.uppercase().ifBlank { "CODE" },
                                        style = G1Type.monoLabel,
                                        color = colors.onCardInverted
                                    )
                                }
                                if (onCopySnippet != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .clickable { onCopySnippet(snippetObj) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", tint = colors.onCardInverted, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            Text(
                                text = seg.content,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = colors.onCardPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            )
                        }
                    }
                }
                is AiRenderSegment.Paragraph -> {
                    Text(
                        text = renderInlineMarkdown(seg.text, colors.onCardPrimary),
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        color = colors.onCardPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun AiFileArtifactCard(
    file: AiGeneratedFile,
    isLive: Boolean,
    modifier: Modifier = Modifier,
    onCopyFile: (AiGeneratedFile) -> Unit,
    onSaveFile: (AiGeneratedFile) -> Unit,
    onShareFile: (AiGeneratedFile) -> Unit,
    onOpenAsSheet: ((AiGeneratedFile) -> Unit)? = null,
    onSaveAsNote: ((AiGeneratedFile) -> Unit)? = null,
    onSaveAsDoc: ((AiGeneratedFile) -> Unit)? = null
) {
    val colors = G1Theme.colors
    val ext = remember(file.fileName, file.language) {
        file.fileName.substringAfterLast('.', file.language).lowercase(Locale.ROOT).ifBlank { "txt" }
    }
    val isCsv = ext == "csv" || ext == "tsv"
    val isMarkdown = ext == "md" || ext == "markdown"
    val lineCount = remember(file.content) { if (file.content.isEmpty()) 0 else file.content.lines().size }
    val byteLabel = remember(file.content) {
        FileStore.formatBytes(file.content.toByteArray(Charsets.UTF_8).size.toLong())
    }
    val badgeColor = when (ext) {
        "csv", "tsv", "xlsx" -> Color(0xFF16A34A)
        "md", "txt" -> Color(0xFF2563EB)
        "json", "xml", "yaml", "yml" -> Color(0xFFD97706)
        "html", "htm" -> AccentRed
        else -> colors.cardInverted
    }
    val badgeIcon = when {
        isCsv -> Icons.Rounded.GridOn
        isMarkdown || ext == "txt" -> Icons.Rounded.Description
        ext in setOf("kt", "java", "py", "js", "ts", "html", "htm", "css", "json", "xml", "sql", "sh") -> Icons.Rounded.Code
        else -> Icons.Rounded.InsertDriveFile
    }
    var expanded by remember(file.fileName) {
        mutableStateOf(isLive || isCsv || lineCount <= 14)
    }
    val mdSegments = remember(file.content, isMarkdown) {
        if (isMarkdown) AiOutputParser.parseMarkdownSegments(file.content) else emptyList()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(G1Radius.md),
        color = colors.cardPrimary,
        contentColor = colors.onCardPrimary,
        border = BorderStroke(1.dp, if (isLive) AccentRed.copy(alpha = 0.65f) else colors.hairlineOnPrimary),
        shadowElevation = 1.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(9.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.30f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = file.fileName,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onCardPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLive) {
                            Surface(
                                shape = RoundedCornerShape(G1Radius.pill),
                                color = AccentRed.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "LIVE",
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentRed,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${ext.uppercase(Locale.ROOT)}  |  $lineCount lines  |  $byteLabel",
                        style = G1Type.monoLabel,
                        color = colors.onCardPrimaryMuted,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse file" else "Expand file",
                    tint = colors.onCardPrimaryMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(color = colors.hairlineOnPrimary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardSubtle)
                    ) {
                        when {
                            isCsv -> AiSheetPreview(raw = file.content, modifier = Modifier.padding(8.dp))
                            isMarkdown -> AiProseSegmentsView(
                                segments = mdSegments,
                                emptyPlaceholder = "Writing markdown...",
                                modifier = Modifier.padding(12.dp)
                            )
                            else -> Text(
                                text = file.content.ifBlank { "Writing file..." },
                                fontFamily = MonoFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = colors.onCardPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.hairlineOnPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtifactActionPill("Copy", Icons.Rounded.ContentCopy) { onCopyFile(file) }
                ArtifactActionPill("Save", Icons.Rounded.SaveAlt) { onSaveFile(file) }
                ArtifactActionPill("Share", Icons.Rounded.IosShare) { onShareFile(file) }
                if (isCsv && onOpenAsSheet != null) {
                    ArtifactActionPill("Sheet", Icons.Rounded.GridOn) { onOpenAsSheet(file) }
                }
                if ((isMarkdown || ext == "txt") && onSaveAsNote != null) {
                    ArtifactActionPill("Note", Icons.Rounded.Description) { onSaveAsNote(file) }
                }
                if ((isMarkdown || ext == "txt") && onSaveAsDoc != null) {
                    ArtifactActionPill("Doc", Icons.Rounded.InsertDriveFile) { onSaveAsDoc(file) }
                }
            }
        }
    }
}

@Composable
private fun ArtifactActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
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
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = colors.onCardPrimary, modifier = Modifier.size(13.dp))
            Text(label, style = G1Type.monoLabel, color = colors.onCardPrimary)
        }
    }
}

private fun renderInlineMarkdown(text: String, baseColor: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            background = baseColor.copy(alpha = 0.10f),
                            color = baseColor
                        )
                    )
                    append(" ${text.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '*' && (i == 0 || text[i - 1] != '*') -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

@Composable
private fun AiSheetPreview(raw: String, modifier: Modifier = Modifier) {
    val colors = G1Theme.colors
    val model = remember(raw) { AiOutputParser.parseSheetModel(raw) }
    val cellMap = remember(model) { model.cells.associateBy { it.col to it.row } }
    val getter: (Int, Int) -> String = remember(cellMap) { { c, r -> cellMap[c to r]?.raw.orEmpty() } }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(G1Radius.md),
        color = colors.cardSubtle,
        contentColor = colors.onCardPrimary,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardInverted)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.GridOn, contentDescription = null, tint = colors.onCardInverted, modifier = Modifier.size(14.dp))
                    Text("SHEET PREVIEW", style = G1Type.monoLabel, color = colors.onCardInverted)
                }
                Text(
                    text = "${model.rowCount} rows x ${model.colCount} cols",
                    style = G1Type.monoLabel,
                    color = colors.onCardInvertedMuted
                )
            }
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                // Column letters bar
                Row(modifier = Modifier.background(colors.cardPrimary)) {
                    Box(modifier = Modifier.width(34.dp).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                        Text("#", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                    }
                    for (c in 0 until model.colCount) {
                        val w = (model.colWidths.getOrNull(c) ?: 108).coerceIn(88, 176)
                        Box(
                            modifier = Modifier
                                .width(w.dp)
                                .border(0.5.dp, colors.hairlineOnPrimary)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                FormulaEvaluator.colLetter(c),
                                style = G1Type.monoLabel,
                                color = colors.onCardPrimaryMuted
                            )
                        }
                    }
                }
                for (r in 0 until minOf(model.rowCount, 40)) {
                    val isHeader = r == 0
                    val rowBg = when {
                        isHeader -> colors.cardSubtle
                        r % 2 == 0 -> colors.cardPrimary
                        else -> colors.cardSubtle.copy(alpha = 0.65f)
                    }
                    Row(modifier = Modifier.background(rowBg)) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .border(0.5.dp, colors.hairlineOnPrimary)
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${r + 1}", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                        }
                        for (c in 0 until model.colCount) {
                            val w = (model.colWidths.getOrNull(c) ?: 108).coerceIn(88, 176)
                            val cell = cellMap[c to r]
                            val isFormula = cell?.raw?.startsWith("=") == true
                            val display = when {
                                cell == null -> ""
                                isFormula -> FormulaEvaluator.evaluate(cell.raw, getter)
                                else -> cell.raw
                            }
                            val isNumeric = cell?.type == "NUMBER" || cell?.type == "CURRENCY" || cell?.type == "PERCENT"
                            Box(
                                modifier = Modifier
                                    .width(w.dp)
                                    .border(0.5.dp, colors.hairlineOnPrimary)
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = display,
                                    fontSize = 12.sp,
                                    fontFamily = if (!isHeader && (isNumeric || isFormula)) MonoFontFamily else null,
                                    fontWeight = if (isHeader || isFormula) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = if (!isHeader && (isNumeric || isFormula)) TextAlign.End else TextAlign.Start,
                                    color = if (isFormula) Color(0xFF22C55E) else colors.onCardPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                if (model.rowCount > 40) {
                    Text(
                        text = "+${model.rowCount - 40} more rows (all saved on export)",
                        style = G1Type.monoLabel,
                        color = colors.onCardPrimaryMuted,
                        modifier = Modifier.padding(10.dp)
                    )
                }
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
