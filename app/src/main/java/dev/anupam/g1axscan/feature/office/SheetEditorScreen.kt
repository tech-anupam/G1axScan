package dev.anupam.g1axscan.feature.office

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anupam.g1axscan.G1Container
import dev.anupam.g1axscan.core.data.WorkspaceItemEntity
import dev.anupam.g1axscan.core.designsystem.G1FilterChip
import dev.anupam.g1axscan.core.designsystem.G1PillButton
import dev.anupam.g1axscan.core.designsystem.G1Spacing
import dev.anupam.g1axscan.core.designsystem.G1Theme
import dev.anupam.g1axscan.core.designsystem.G1Type
import dev.anupam.g1axscan.core.engine.FormulaEvaluator
import dev.anupam.g1axscan.core.engine.OfficeExporter
import dev.anupam.g1axscan.core.engine.PdfTextLine
import dev.anupam.g1axscan.core.engine.SheetExportCell
import dev.anupam.g1axscan.core.engine.SheetExportModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class SheetCellData(
    val raw: String = "",
    val type: String = "TEXT",
    val border: String = "GRID"
)

@Composable
fun SheetEditorScreen(
    itemId: String,
    container: G1Container,
    onBack: () -> Unit,
    onOpenAi: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = G1Theme.colors
    val scope = rememberCoroutineScope()

    var entity by remember { mutableStateOf<WorkspaceItemEntity?>(null) }
    var title by remember { mutableStateOf("Untitled sheet") }
    var colCount by remember { mutableIntStateOf(5) }
    var rowCount by remember { mutableIntStateOf(12) }
    val colWidths = remember { mutableStateListOf(108, 108, 108, 108, 108) }
    val cells = remember { mutableStateMapOf<Pair<Int, Int>, SheetCellData>() }
    var activeCol by remember { mutableIntStateOf(0) }
    var activeRow by remember { mutableIntStateOf(0) }

    LaunchedEffect(itemId) {
        val loaded = container.repository.getItem(itemId)
        entity = loaded
        title = loaded?.title ?: "Untitled sheet"
        cells.clear()
        val parsed = decodeSheet(loaded?.contentJson.orEmpty())
        val maxCol = parsed.second.keys.maxOfOrNull { it.first } ?: 4
        val maxRow = parsed.second.keys.maxOfOrNull { it.second } ?: 11
        colCount = maxOf(5, maxCol + 1).coerceAtMost(26)
        rowCount = maxOf(12, maxRow + 1).coerceAtMost(200)
        colWidths.clear()
        for (c in 0 until colCount) {
            colWidths.add(parsed.first.getOrNull(c) ?: 108)
        }
        cells.putAll(parsed.second)
    }

    val activeKey = activeCol to activeRow
    val activeCell = cells[activeKey] ?: SheetCellData()
    val evalGetter: (Int, Int) -> String = { c, r -> cells[c to r]?.raw.orEmpty() }

    fun displayValue(c: Int, r: Int): String {
        val data = cells[c to r] ?: return ""
        val base = if (data.raw.startsWith("=")) FormulaEvaluator.evaluate(data.raw, evalGetter) else data.raw
        if (base.isEmpty()) return ""
        return when (data.type) {
            "CURRENCY" -> if (base.startsWith("$")) base else "$$base"
            "PERCENT" -> if (base.endsWith("%")) base else "$base%"
            else -> base
        }
    }

    fun persist(showToast: Boolean = false) {
        val cur = entity ?: return
        val json = encodeSheet(colWidths, cells)
        scope.launch {
            val updated = cur.copy(
                title = title.trim().ifEmpty { "Untitled sheet" },
                contentJson = json,
                ocrText = cells.values.joinToString(" ") { it.raw },
                sizeBytes = json.toByteArray(Charsets.UTF_8).size.toLong()
            )
            container.repository.saveItem(updated)
            entity = updated
            if (showToast) Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
        }
    }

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
            Text("SHEET", style = G1Type.displayCard, color = colors.textPrimary)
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

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Sheet title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = activeCell.raw,
            onValueChange = { nv ->
                cells[activeKey] = activeCell.copy(raw = nv)
            },
            label = { Text("${FormulaEvaluator.colLetter(activeCol)}${activeRow + 1}  (try =SUM(A1:A5))") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
        ) {
            listOf("TEXT", "NUMBER", "CURRENCY", "PERCENT", "DATE").forEach { t ->
                G1FilterChip(t, selected = activeCell.type == t, onClick = {
                    cells[activeKey] = activeCell.copy(type = t)
                })
            }
            G1FilterChip(
                label = "Border: ${activeCell.border}",
                selected = activeCell.border != "NONE",
                onClick = {
                    val next = if (activeCell.border == "GRID") "NONE" else "GRID"
                    cells[activeKey] = activeCell.copy(border = next)
                }
            )
            G1FilterChip("Col +", selected = false, onClick = {
                colWidths[activeCol] = (colWidths[activeCol] + 24).coerceAtMost(240)
            })
            G1FilterChip("Col -", selected = false, onClick = {
                colWidths[activeCol] = (colWidths[activeCol] - 24).coerceAtLeast(68)
            })
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Row {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(34.dp)
                        .background(colors.cardPrimary)
                        .border(0.5.dp, colors.hairlineOnPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text("#", style = G1Type.monoLabel, color = colors.onCardPrimaryMuted)
                }
                for (c in 0 until colCount) {
                    Box(
                        modifier = Modifier
                            .width(colWidths[c].dp)
                            .height(34.dp)
                            .background(if (c == activeCol) colors.cardInverted else colors.cardPrimary)
                            .border(0.5.dp, colors.hairlineOnPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = FormulaEvaluator.colLetter(c),
                            style = G1Type.monoLabel,
                            color = if (c == activeCol) colors.onCardInverted else colors.onCardPrimary
                        )
                    }
                }
            }

            for (r in 0 until rowCount) {
                Row {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(42.dp)
                            .background(if (r == activeRow) colors.cardInverted else colors.cardPrimary)
                            .border(0.5.dp, colors.hairlineOnPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${r + 1}",
                            style = G1Type.monoLabel,
                            color = if (r == activeRow) colors.onCardInverted else colors.onCardPrimary
                        )
                    }
                    for (c in 0 until colCount) {
                        val isActive = c == activeCol && r == activeRow
                        val data = cells[c to r]
                        val borderColor = when {
                            isActive -> colors.accent
                            data?.border == "NONE" -> Color.Transparent
                            else -> Color(0x33888888)
                        }
                        Box(
                            modifier = Modifier
                                .width(colWidths[c].dp)
                                .height(42.dp)
                                .background(Color.White)
                                .border(if (isActive) 2.dp else 0.75.dp, borderColor)
                                .clickable {
                                    activeCol = c
                                    activeRow = r
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = displayValue(c, r),
                                style = G1Type.mono,
                                color = Color(0xFF121214),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(G1Spacing.xs)
        ) {
            G1PillButton(
                text = ".xlsx",
                icon = Icons.Rounded.IosShare,
                onClick = {
                    persist(false)
                    scope.launch {
                        val out = container.fileStore.newExportFile(title, "xlsx")
                        val model = SheetExportModel(
                            colCount = colCount,
                            rowCount = rowCount,
                            colWidths = colWidths.toList(),
                            cells = cells.map { (k, v) ->
                                SheetExportCell(k.first, k.second, v.raw, v.type, v.border)
                            }
                        )
                        OfficeExporter.exportXlsx(title, model, out)
                        container.fileStore.shareFile(
                            out,
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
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
                        val lines = (0 until rowCount).mapNotNull { r ->
                            val rowText = (0 until colCount).joinToString("  |  ") { c -> displayValue(c, r) }
                            if (rowText.replace("|", "").isBlank()) null
                            else PdfTextLine(rowText, 10f, r == 0, false, 0, 3f)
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
                onClick = {
                    val summary = (0 until rowCount).mapNotNull { r ->
                        val rowText = (0 until colCount).joinToString(",") { c -> displayValue(c, r) }
                        if (rowText.replace(",", "").isBlank()) null else rowText
                    }.joinToString("\n")
                    onOpenAi(summary)
                },
                modifier = Modifier.weight(0.8f)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

private fun encodeSheet(widths: List<Int>, cells: Map<Pair<Int, Int>, SheetCellData>): String {
    val obj = JSONObject()
    val wArr = JSONArray()
    widths.forEach { wArr.put(it) }
    obj.put("widths", wArr)
    val cArr = JSONArray()
    cells.forEach { (k, v) ->
        if (v.raw.isNotEmpty() || v.type != "TEXT" || v.border != "GRID") {
            cArr.put(
                JSONObject()
                    .put("c", k.first)
                    .put("r", k.second)
                    .put("raw", v.raw)
                    .put("type", v.type)
                    .put("border", v.border)
            )
        }
    }
    obj.put("cells", cArr)
    return obj.toString()
}

private fun decodeSheet(json: String): Pair<List<Int>, Map<Pair<Int, Int>, SheetCellData>> {
    if (json.isBlank()) return emptyList<Int>() to emptyMap()
    return runCatching {
        val obj = JSONObject(json)
        val wArr = obj.optJSONArray("widths")
        val widths = if (wArr != null) {
            buildList { for (i in 0 until wArr.length()) add(wArr.optInt(i, 108)) }
        } else emptyList()
        val cArr = obj.optJSONArray("cells")
        val map = mutableMapOf<Pair<Int, Int>, SheetCellData>()
        if (cArr != null) {
            for (i in 0 until cArr.length()) {
                val o = cArr.getJSONObject(i)
                map[o.getInt("c") to o.getInt("r")] = SheetCellData(
                    raw = o.optString("raw", ""),
                    type = o.optString("type", "TEXT"),
                    border = o.optString("border", "GRID")
                )
            }
        }
        widths to map
    }.getOrDefault(emptyList<Int>() to emptyMap())
}
