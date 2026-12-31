package dev.anupam.g1axscan.feature.ai

import dev.anupam.g1axscan.core.engine.DocExportBlock
import dev.anupam.g1axscan.core.engine.PdfTextLine
import dev.anupam.g1axscan.core.engine.SheetExportCell
import dev.anupam.g1axscan.core.engine.SheetExportModel
import org.json.JSONArray
import org.json.JSONObject

object AiOutputParser {

    fun suggestTitle(raw: String, fallback: String): String {
        val firstHeading = raw.lines()
            .map { it.trim() }
            .firstOrNull { it.startsWith("# ") || it.startsWith("## ") }
            ?.removePrefix("## ")
            ?.removePrefix("# ")
            ?.trim()
        if (!firstHeading.isNullOrBlank()) return firstHeading.take(48)
        val firstLine = raw.lines()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && !it.startsWith("```") }
            ?.replace(Regex("[^A-Za-z0-9 _-]"), " ")
            ?.trim()
        return firstLine?.take(42)?.ifBlank { fallback } ?: fallback
    }

    fun parseDocBlocks(raw: String): List<DocExportBlock> {
        val lines = stripOuterFence(raw).lines()
        val blocks = mutableListOf<DocExportBlock>()
        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }
            if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
                val tableRows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (!rowLine.startsWith("|") || !rowLine.endsWith("|")) break
                    val cells = rowLine.trim('|').split("|").map { it.trim() }
                    val isSeparator = cells.all { cell ->
                        cell.isNotEmpty() && cell.all { ch -> ch == '-' || ch == ':' || ch == ' ' }
                    }
                    if (!isSeparator) tableRows.add(cells)
                    i++
                }
                if (tableRows.isNotEmpty()) {
                    blocks.add(DocExportBlock(kind = "TABLE", text = "", rows = tableRows))
                }
                continue
            }
            when {
                trimmed.startsWith("### ") -> blocks.add(
                    DocExportBlock("H2", cleanInline(trimmed.removePrefix("### ")), bold = true, fontSizePt = 13)
                )
                trimmed.startsWith("## ") -> blocks.add(
                    DocExportBlock("H2", cleanInline(trimmed.removePrefix("## ")), bold = true, fontSizePt = 15)
                )
                trimmed.startsWith("# ") -> blocks.add(
                    DocExportBlock("H1", cleanInline(trimmed.removePrefix("# ")), bold = true, fontSizePt = 18)
                )
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> blocks.add(
                    DocExportBlock("BULLET", cleanInline(trimmed.drop(2)))
                )
                Regex("^\\d+\\.\\s+.*").matches(trimmed) -> blocks.add(
                    DocExportBlock("NUMBERED", cleanInline(trimmed.replaceFirst(Regex("^\\d+\\.\\s+"), "")))
                )
                else -> blocks.add(
                    DocExportBlock("BODY", cleanInline(trimmed))
                )
            }
            i++
        }
        return blocks
    }

    fun toDocJson(blocks: List<DocExportBlock>): String {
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

    fun toPdfLines(blocks: List<DocExportBlock>): List<PdfTextLine> {
        return blocks.flatMap { b ->
            when (b.kind) {
                "H1" -> listOf(PdfTextLine(b.text, 16f, bold = true, italic = b.italic, spaceAfter = 6f))
                "H2" -> listOf(PdfTextLine(b.text, 13f, bold = true, italic = b.italic, spaceAfter = 4f))
                "BULLET" -> listOf(PdfTextLine("- ${b.text}", b.fontSizePt.toFloat(), b.bold, b.italic, spaceAfter = 3f))
                "NUMBERED" -> listOf(PdfTextLine("* ${b.text}", b.fontSizePt.toFloat(), b.bold, b.italic, spaceAfter = 3f))
                "TABLE" -> b.rows.mapIndexed { rIdx, row ->
                    PdfTextLine(row.joinToString("  |  "), 10f, bold = rIdx == 0, spaceAfter = 2f)
                }
                else -> listOf(PdfTextLine(b.text, b.fontSizePt.toFloat(), b.bold, b.italic, spaceAfter = 5f))
            }
        }
    }

    fun parseSheetModel(raw: String): SheetExportModel {
        val cleaned = extractTableBlock(raw)
        val rows = mutableListOf<List<String>>()
        cleaned.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val cells = if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
                val parts = trimmed.trim('|').split("|").map { it.trim() }
                val isSep = parts.all { p -> p.isNotEmpty() && p.all { it == '-' || it == ':' || it == ' ' } }
                if (isSep) return@forEach
                parts
            } else if (trimmed.contains("\t")) {
                trimmed.split("\t").map { it.trim() }
            } else {
                parseCsvRow(trimmed)
            }
            if (cells.any { it.isNotBlank() }) rows.add(cells)
        }
        if (rows.isEmpty()) {
            return SheetExportModel(
                colCount = 5,
                rowCount = 1,
                colWidths = listOf(110, 110, 110, 110, 110),
                cells = emptyList()
            )
        }
        val colCount = rows.maxOf { it.size }.coerceIn(1, 26)
        val rowCount = rows.size.coerceAtMost(200)
        val cells = mutableListOf<SheetExportCell>()
        val widths = MutableList(colCount) { 104 }
        for (r in 0 until rowCount) {
            val row = rows[r]
            for (c in 0 until row.size.coerceAtMost(colCount)) {
                val v = row[c].trim()
                if (v.isEmpty()) continue
                val type = detectCellType(v)
                cells.add(SheetExportCell(col = c, row = r, raw = v, type = type, border = "GRID"))
                widths[c] = maxOf(widths[c], (v.length * 9 + 24).coerceIn(92, 220))
            }
        }
        return SheetExportModel(
            colCount = colCount,
            rowCount = rowCount,
            colWidths = widths,
            cells = cells
        )
    }

    fun toSheetJson(model: SheetExportModel): String {
        val obj = JSONObject()
        val wArr = JSONArray().apply { model.colWidths.forEach { put(it) } }
        obj.put("widths", wArr)
        val cArr = JSONArray()
        model.cells.forEach { cell ->
            cArr.put(
                JSONObject()
                    .put("c", cell.col)
                    .put("r", cell.row)
                    .put("raw", cell.raw)
                    .put("type", cell.type)
                    .put("border", cell.border)
            )
        }
        obj.put("cells", cArr)
        return obj.toString()
    }

    fun looksLikeSheetData(raw: String): Boolean {
        val lines = extractTableBlock(raw).lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) return false
        val pipeCount = lines.count { it.startsWith("|") && it.endsWith("|") }
        val commaCount = lines.count { parseCsvRow(it).size >= 2 }
        return pipeCount >= 2 || commaCount >= 2
    }

    private fun extractTableBlock(raw: String): String {
        val fenceRegex = Regex("```(?:csv|tsv|table|markdown)?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val match = fenceRegex.find(raw)
        if (match != null) return match.groupValues[1].trim()
        val openFence = Regex("```(?:csv|tsv|table|markdown)?\\s*\\n([\\s\\S]*)$", RegexOption.IGNORE_CASE)
        val openMatch = openFence.find(raw)
        if (openMatch != null) return openMatch.groupValues[1].trim()
        return raw.trim()
    }

    private fun stripOuterFence(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("```") && trimmed.endsWith("```") && trimmed.lines().size >= 2) {
            return trimmed.lines().drop(1).dropLast(1).joinToString("\n")
        }
        return trimmed
    }

    private fun cleanInline(text: String): String {
        return text.replace("**", "").replace("__", "").trim()
    }

    private fun detectCellType(raw: String): String {
        if (raw.startsWith("=")) return "NUMBER"
        val stripped = raw.replace(",", "").trim()
        return when {
            stripped.startsWith("$") && stripped.drop(1).toDoubleOrNull() != null -> "CURRENCY"
            stripped.endsWith("%") && stripped.dropLast(1).toDoubleOrNull() != null -> "PERCENT"
            stripped.toDoubleOrNull() != null -> "NUMBER"
            else -> "TEXT"
        }
    }

    private fun parseCsvRow(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString().trim())
        return out
    }
}
