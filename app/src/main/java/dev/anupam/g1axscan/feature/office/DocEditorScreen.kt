package dev.anupam.g1axscan.feature.office

import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.AccentRed
import dev.anupam.g1axscan.core.designsystem.G1BentoCard
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Radius
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.DocExportBlock
import dev.anupam.g1axscan.core.engine.OfficeExporter
import dev.anupam.g1axscan.core.engine.PdfTextLine
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class DocBlock(
    val kind: String = "BODY",
    val text: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: String = "left",
    val fontSizePt: Int = 12,
    val rows: List<List<String>> = emptyList()
)

@Composable
fun DocEditorScreen(
    itemId: String,
    container: G1Container,
    onBack: () -> Unit,
    onOpenAi: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    var entity by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var title by remember { mutableStateOf("Untitled doc") }
    val blocks = remember { mutableStateListOf<DocBlock>() }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var showPreview by remember { mutableStateOf(false) }

    LaunchedEffect(itemId) {
        val loaded = container.repository.getItem(itemId)
        entity = loaded
        title = loaded?.title ?: "Untitled doc"
        blocks.clear()
        val parsed = decodeDocBlocks(loaded?.contentJson.orEmpty())
        if (parsed.isEmpty()) {
            blocks.add(DocBlock(kind = "H1", text = title, bold = true, fontSizePt = 18))
            blocks.add(DocBlock(kind = "BODY", text = ""))
        } else {
            blocks.addAll(parsed)
        }
    }

    fun persist(showToast: Boolean = false) {
        val cur = entity ?: return
        val json = encodeDocBlocks(blocks)
        scope.launch {
            val updated = cur.copy(
                title = title.trim().ifEmpty { "Untitled doc" },
                contentJson = json,
                ocrText = blocks.joinToString("\n") { it.text },
                sizeBytes = json.toByteArray(Charsets.UTF_8).size.toLong()
            )
            container.repository.saveItem(updated)
            entity = updated
            if (showToast) Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportBlocks(): List<DocExportBlock> = blocks.map {
        DocExportBlock(it.kind, it.text, it.bold, it.italic, it.align, it.fontSizePt, it.rows)
    }

    val safeIdx = selectedIdx.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    val active = blocks.getOrNull(safeIdx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBottom)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = G1Spacing.screenMargin, vertical = G1Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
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
                    .clickable {
                        persist(false)
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("DOC", style = G1Type.displayCard, color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable { showPreview = !showPreview },
                    shape = CircleShape,
                    color = if (showPreview) colors.cardInverted else colors.cardPrimary,
                    contentColor = if (showPreview) colors.onCardInverted else colors.onCardPrimary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Visibility, contentDescription = "Live preview", modifier = Modifier.size(20.dp))
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(G1Spacing.minTouch)
                        .clip(CircleShape)
                        .clickable { persist(true) },
                    shape = CircleShape,
                    color = colors.cardInverted,
                    contentColor = colors.onCardInverted
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Document title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(G1Spacing.sm)
        ) {
            if (showPreview) {
                LiveDocPreviewCard(title = title, blocks = blocks)
            } else {
                blocks.forEachIndexed { idx, block ->
                    val isSelected = idx == safeIdx
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedIdx = idx },
                        shape = RoundedCornerShape(G1Radius.md),
                        color = if (isSelected) colors.cardPrimary else colors.cardSubtle,
                        border = BorderStroke(1.dp, if (isSelected) colors.onCardPrimary else colors.hairlineOnPrimary)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${block.kind}  |  ${block.fontSizePt}pt",
                                    style = G1Type.monoLabel,
                                    color = colors.onCardPrimaryMuted
                                )
                                if (blocks.size > 1) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove block",
                                        tint = AccentRed,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clickable { blocks.removeAt(idx) }
                                    )
                                }
                            }
                            if (block.kind == "TABLE") {
                                block.rows.forEachIndexed { rIdx, row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEachIndexed { cIdx, cellVal ->
                                            OutlinedTextField(
                                                value = cellVal,
                                                onValueChange = { nv ->
                                                    val newRows = block.rows.mapIndexed { ri, r ->
                                                        if (ri == rIdx) r.mapIndexed { ci, c -> if (ci == cIdx) nv else c } else r
                                                    }
                                                    blocks[idx] = block.copy(rows = newRows)
                                                },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            } else {
                                OutlinedTextField(
                                    value = block.text,
                                    onValueChange = { nv ->
                                        selectedIdx = idx
                                        blocks[idx] = block.copy(text = nv)
                                    },
                                    minLines = if (block.kind == "BODY") 2 else 1,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                LiveDocPreviewCard(title = title, blocks = blocks)
            }
        }

        if (active != null && !showPreview) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("H1", "H2", "BODY", "BULLET", "NUMBERED").forEach { k ->
                    G1FilterChip(k, selected = active.kind == k, onClick = {
                        val size = when (k) { "H1" -> 18; "H2" -> 15; else -> 12 }
                        blocks[safeIdx] = active.copy(kind = k, bold = k.startsWith("H"), fontSizePt = size)
                    })
                }
                G1FilterChip("+ Table", selected = false, onClick = {
                    blocks.add(
                        DocBlock(
                            kind = "TABLE",
                            rows = listOf(listOf("Column A", "Column B"), listOf("Item 1", "Value 1"))
                        )
                    )
                    selectedIdx = blocks.lastIndex
                })
                G1FilterChip("+ Block", selected = false, onClick = {
                    blocks.add(DocBlock(kind = "BODY", text = ""))
                    selectedIdx = blocks.lastIndex
                })
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormatIconBtn(Icons.Rounded.FormatBold, active.bold) {
                    blocks[safeIdx] = active.copy(bold = !active.bold)
                }
                FormatIconBtn(Icons.Rounded.FormatItalic, active.italic) {
                    blocks[safeIdx] = active.copy(italic = !active.italic)
                }
                FormatIconBtn(Icons.AutoMirrored.Rounded.FormatAlignLeft, active.align == "left") {
                    blocks[safeIdx] = active.copy(align = "left")
                }
                FormatIconBtn(Icons.Rounded.FormatAlignCenter, active.align == "center") {
                    blocks[safeIdx] = active.copy(align = "center")
                }
                FormatIconBtn(Icons.AutoMirrored.Rounded.FormatAlignRight, active.align == "right") {
                    blocks[safeIdx] = active.copy(align = "right")
                }
                G1FilterChip("${active.fontSizePt}pt -", selected = false, onClick = {
                    blocks[safeIdx] = active.copy(fontSizePt = (active.fontSizePt - 1).coerceAtLeast(10))
                })
                G1FilterChip("${active.fontSizePt}pt +", selected = false, onClick = {
                    blocks[safeIdx] = active.copy(fontSizePt = (active.fontSizePt + 1).coerceAtMost(28))
                })
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
        ) {
            G1PillButton(
                text = ".docx",
                icon = Icons.Rounded.IosShare,
                onClick = {
                    persist(false)
                    scope.launch {
                        val out = container.fileStore.newExportFile(title, "docx")
                        OfficeExporter.exportDocx(title, exportBlocks(), out)
                        container.fileStore.shareFile(
                            out,
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
            G1PillButton(
                text = ".pdf",
                icon = Icons.Rounded.IosShare,
                inverted = false,
                onClick = {
                    persist(false)
                    scope.launch {
                        val out = container.fileStore.newExportFile(title, "pdf")
                        val lines = blocks.flatMap { b ->
                            when (b.kind) {
                                "H1" -> listOf(PdfTextLine(b.text, 16f, true, b.italic, alignCode(b.align), 6f))
                                "H2" -> listOf(PdfTextLine(b.text, 13f, true, b.italic, alignCode(b.align), 4f))
                                "BULLET" -> listOf(PdfTextLine("- ${b.text}", b.fontSizePt.toFloat(), b.bold, b.italic, alignCode(b.align), 3f))
                                "NUMBERED" -> listOf(PdfTextLine("* ${b.text}", b.fontSizePt.toFloat(), b.bold, b.italic, alignCode(b.align), 3f))
                                "TABLE" -> b.rows.mapIndexed { rIdx, r ->
                                    PdfTextLine(r.joinToString("  |  "), 10f, rIdx == 0, false, 0, 2f)
                                }
                                else -> listOf(PdfTextLine(b.text, b.fontSizePt.toFloat(), b.bold, b.italic, alignCode(b.align), 5f))
                            }
                        }
                        container.pdfEngine.exportLinesToPdf(title, lines, out)
                        container.fileStore.shareFile(out, "application/pdf")
                    }
                },
                modifier = Modifier.weight(1f)
            )
            G1PillButton(
                text = "AI",
                icon = Icons.Rounded.AutoAwesome,
                inverted = false,
                onClick = { onOpenAi(blocks.joinToString("\n") { it.text }) },
                modifier = Modifier.weight(0.8f)
            )
        }
    }
}

@Composable
private fun LiveDocPreviewCard(title: String, blocks: List<DocBlock>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(G1Radius.md),
        color = Color.White,
        contentColor = Color(0xFF141416),
        border = BorderStroke(1.dp, Color(0x22000000))
    ) {
        Column(
            modifier = Modifier.padding(G1Spacing.md),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "LIVE PREVIEW",
                style = G1Type.monoLabel,
                color = Color(0xFF777777)
            )
            Text(
                text = title.ifBlank { "Untitled doc" },
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111112)
            )
            var numIdx = 1
            blocks.forEach { b ->
                val textAlign = when (b.align) {
                    "center" -> TextAlign.Center
                    "right" -> TextAlign.End
                    else -> TextAlign.Start
                }
                if (b.kind == "TABLE") {
                    numIdx = 1
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF4F4F2))
                            .padding(6.dp)
                    ) {
                        b.rows.forEachIndexed { rIdx, r ->
                            Text(
                                text = r.joinToString("  |  "),
                                fontSize = 12.sp,
                                fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                color = Color(0xFF111112)
                            )
                        }
                    }
                } else {
                    val prefix = when (b.kind) {
                        "BULLET" -> {
                            numIdx = 1
                            "- "
                        }
                        "NUMBERED" -> "${numIdx++}. "
                        else -> {
                            numIdx = 1
                            ""
                        }
                    }
                    Text(
                        text = prefix + b.text,
                        fontSize = b.fontSizePt.sp,
                        fontWeight = if (b.bold || b.kind.startsWith("H")) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (b.italic) FontStyle.Italic else FontStyle.Normal,
                        textAlign = textAlign,
                        color = Color(0xFF18181A),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatIconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, onClick: () -> Unit) {
    val colors = G1Theme.colors
    Surface(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) colors.cardInverted else colors.cardPrimary,
        contentColor = if (active) colors.onCardInverted else colors.onCardPrimary,
        border = BorderStroke(1.dp, colors.hairlineOnPrimary)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

private fun alignCode(align: String): Int = when (align) {
    "center" -> 1
    "right" -> 2
    else -> 0
}

fun encodeDocFromPlainText(text: String): String {
    val blocks = text.lines().filter { it.isNotBlank() }.map { line ->
        when {
            line.startsWith("# ") -> DocBlock("H1", line.removePrefix("# ").trim(), bold = true, fontSizePt = 18)
            line.startsWith("## ") -> DocBlock("H2", line.removePrefix("## ").trim(), bold = true, fontSizePt = 15)
            line.startsWith("- ") || line.startsWith("* ") -> DocBlock("BULLET", line.drop(2).trim())
            else -> DocBlock("BODY", line.trim())
        }
    }
    return encodeDocBlocks(blocks)
}

private fun encodeDocBlocks(blocks: List<DocBlock>): String {
    val arr = JSONArray()
    blocks.forEach { b ->
        val obj = JSONObject()
            .put("kind", b.kind)
            .put("text", b.text)
            .put("bold", b.bold)
            .put("italic", b.italic)
            .put("align", b.align)
            .put("size", b.fontSizePt)
        if (b.rows.isNotEmpty()) {
            val rArr = JSONArray()
            b.rows.forEach { r ->
                val cArr = JSONArray()
                r.forEach { cArr.put(it) }
                rArr.put(cArr)
            }
            obj.put("rows", rArr)
        }
        arr.put(obj)
    }
    return arr.toString()
}

private fun decodeDocBlocks(json: String): List<DocBlock> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val rowsArr = o.optJSONArray("rows")
                val rows = if (rowsArr != null) {
                    buildList {
                        for (r in 0 until rowsArr.length()) {
                            val ca = rowsArr.getJSONArray(r)
                            add(buildList { for (c in 0 until ca.length()) add(ca.optString(c)) })
                        }
                    }
                } else emptyList()
                add(
                    DocBlock(
                        kind = o.optString("kind", "BODY"),
                        text = o.optString("text", ""),
                        bold = o.optBoolean("bold", false),
                        italic = o.optBoolean("italic", false),
                        align = o.optString("align", "left"),
                        fontSizePt = o.optInt("size", 12),
                        rows = rows
                    )
                )
            }
        }
    }.getOrElse {
        listOf(DocBlock(kind = "BODY", text = json))
    }
}
