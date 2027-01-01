package dev.anupam.g1axscan.feature.ai

import dev.anupam.g1axscan.core.engine.DocExportBlock
import dev.anupam.g1axscan.core.engine.PdfTextLine
import dev.anupam.g1axscan.core.engine.SheetExportCell
import dev.anupam.g1axscan.core.engine.SheetExportModel
import org.json.JSONArray
import org.json.JSONObject

data class AiGeneratedFile(
    val fileName: String,
    val language: String,
    val content: String
)

data class AiParsedMessage(
    val proseSegments: List<AiRenderSegment>,
    val files: List<AiGeneratedFile>
)

sealed interface AiRenderSegment {
    data class Heading(val level: Int, val text: String) : AiRenderSegment
    data class Paragraph(val text: String) : AiRenderSegment
    data class Bullet(val text: String) : AiRenderSegment
    data class Numbered(val index: Int, val text: String) : AiRenderSegment
    data class Quote(val text: String) : AiRenderSegment
    data object Divider : AiRenderSegment
    data class Table(val rows: List<List<String>>) : AiRenderSegment
    data class CodeOrFile(val fileName: String?, val language: String, val content: String) : AiRenderSegment
}

object AiOutputParser {

    /**
     * Removes stray em dashes and en dashes from prose so AI responses stay crisp and direct.
     * Leaves content inside fenced code blocks untouched.
     */
    fun normalizeDashesOutsideCode(raw: String): String {
        val out = StringBuilder()
        var inFence = false
        raw.lines().forEachIndexed { idx, line ->
            if (idx > 0) out.append('\n')
            val trimmed = line.trimStart()
            if (trimmed.startsWith("```")) {
                inFence = !inFence
                out.append(line)
            } else if (inFence) {
                out.append(line)
            } else {
                out.append(
                    line
                        .replace(" \u2014 ", ", ")
                        .replace("\u2014", " - ")
                        .replace(" \u2013 ", " - ")
                        .replace("\u2013", "-")
                )
            }
        }
        return out.toString()
    }

    /**
     * Extracts Antigravity-style generated file blocks, e.g.:
     * ```csv file=budget.csv
     * Item,Amount
     * ```
     */
    fun parseFileBlocks(raw: String): List<AiGeneratedFile> {
        return splitProseAndFiles(raw).files
    }

    /**
     * Splits an AI message into separate chat prose segments and standalone Antigravity-style
     * generated file artifacts so file cards render outside the prose bubble.
     */
    fun splitProseAndFiles(
        raw: String,
        treatPureCsvAsFile: Boolean = false
    ): AiParsedMessage {
        val clean = normalizeDashesOutsideCode(raw)
        if (clean.isBlank()) return AiParsedMessage(emptyList(), emptyList())

        val segments = parseMarkdownSegments(clean)
        val prose = mutableListOf<AiRenderSegment>()
        val files = mutableListOf<AiGeneratedFile>()
        val seenNames = mutableSetOf<String>()

        fun uniqueName(base: String, fallback: String): String {
            val sanitized = sanitizeFileName(base, fallback)
            if (seenNames.add(sanitized.lowercase())) return sanitized
            val stem = sanitized.substringBeforeLast('.')
            val ext = sanitized.substringAfterLast('.', "")
            var n = 2
            while (true) {
                val candidate = if (ext.isNotEmpty() && sanitized.contains('.')) {
                    "${stem}_$n.$ext"
                } else {
                    "${sanitized}_$n"
                }
                if (seenNames.add(candidate.lowercase())) return candidate
                n++
            }
        }

        segments.forEach { seg ->
            if (seg is AiRenderSegment.CodeOrFile) {
                val isCsv = seg.language.equals("csv", ignoreCase = true) ||
                    seg.fileName?.endsWith(".csv", ignoreCase = true) == true
                if (!seg.fileName.isNullOrBlank()) {
                    val idx = files.size + 1
                    val fname = uniqueName(seg.fileName, "file_$idx.txt")
                    files.add(
                        AiGeneratedFile(
                            fileName = fname,
                            language = seg.language.ifBlank { fname.substringAfterLast('.', "txt") },
                            content = seg.content
                        )
                    )
                } else if (isCsv) {
                    val idx = files.size + 1
                    val fname = uniqueName(if (idx == 1) "sheet.csv" else "sheet_$idx.csv", "sheet.csv")
                    files.add(
                        AiGeneratedFile(
                            fileName = fname,
                            language = "csv",
                            content = seg.content
                        )
                    )
                } else {
                    prose.add(seg)
                }
            } else {
                prose.add(seg)
            }
        }

        // If the entire message is raw un-fenced CSV/table data (e.g. Excel mode), surface it as a standalone file card.
        val hasFences = clean.contains("```")
        val hasHeading = clean.lines().any { it.trimStart().startsWith("#") }
        if (files.isEmpty() && !hasFences && looksLikeSheetData(clean) && (treatPureCsvAsFile || !hasHeading)) {
            val base = suggestTitle(clean, "sheet")
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(28)
                .ifBlank { "sheet" }
            val fname = uniqueName("$base.csv", "sheet.csv")
            return AiParsedMessage(
                proseSegments = emptyList(),
                files = listOf(AiGeneratedFile(fileName = fname, language = "csv", content = clean.trim()))
            )
        }

        return AiParsedMessage(proseSegments = prose, files = files)
    }

    fun sanitizeFileName(name: String, fallback: String): String {
        val cleaned = name.trim()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
        return cleaned.ifBlank { fallback }
    }

    fun parseMarkdownSegments(raw: String): List<AiRenderSegment> {
        val lines = raw.lines()
        val segments = mutableListOf<AiRenderSegment>()
        var i = 0
        var numIdx = 1

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code or named file block
            if (trimmed.startsWith("```")) {
                numIdx = 1
                val header = trimmed.removePrefix("```").trim()
                val lang = header.substringBefore(' ').trim()
                val fileMatch = Regex("""(?:file|filename)\s*[:=]\s*"?([^\s"]+)"?""", RegexOption.IGNORE_CASE).find(header)
                val fileName = fileMatch?.groupValues?.getOrNull(1)?.trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // skip closing fence
                segments.add(
                    AiRenderSegment.CodeOrFile(
                        fileName = fileName,
                        language = lang,
                        content = codeLines.joinToString("\n")
                    )
                )
                continue
            }

            // Horizontal rule
            if (Regex("^[-*_]{3,}$").matches(trimmed)) {
                numIdx = 1
                segments.add(AiRenderSegment.Divider)
                i++
                continue
            }

            // Markdown table
            if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
                numIdx = 1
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
                    segments.add(AiRenderSegment.Table(tableRows))
                }
                continue
            }

            when {
                trimmed.startsWith("### ") -> {
                    numIdx = 1
                    segments.add(AiRenderSegment.Heading(3, trimmed.removePrefix("### ").trim()))
                }
                trimmed.startsWith("## ") -> {
                    numIdx = 1
                    segments.add(AiRenderSegment.Heading(2, trimmed.removePrefix("## ").trim()))
                }
                trimmed.startsWith("# ") -> {
                    numIdx = 1
                    segments.add(AiRenderSegment.Heading(1, trimmed.removePrefix("# ").trim()))
                }
                trimmed.startsWith("> ") -> {
                    numIdx = 1
                    segments.add(AiRenderSegment.Quote(trimmed.removePrefix("> ").trim()))
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    numIdx = 1
                    segments.add(AiRenderSegment.Bullet(trimmed.drop(2).trim()))
                }
                Regex("^\\d+\\.\\s+.*").matches(trimmed) -> {
                    val body = trimmed.replaceFirst(Regex("^\\d+\\.\\s+"), "").trim()
                    segments.add(AiRenderSegment.Numbered(numIdx++, body))
                }
                else -> {
                    numIdx = 1
                    segments.add(AiRenderSegment.Paragraph(trimmed))
                }
            }
            i++
        }
        return segments
    }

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
        val clean = normalizeDashesOutsideCode(stripOuterFence(raw))
        val segments = parseMarkdownSegments(clean)
        return segments.mapNotNull { seg ->
            when (seg) {
                is AiRenderSegment.Heading -> DocExportBlock(
                    kind = if (seg.level <= 1) "H1" else "H2",
                    text = cleanInline(seg.text),
                    bold = true,
                    fontSizePt = when (seg.level) { 1 -> 18; 2 -> 15; else -> 13 }
                )
                is AiRenderSegment.Bullet -> DocExportBlock("BULLET", cleanInline(seg.text))
                is AiRenderSegment.Numbered -> DocExportBlock("NUMBERED", cleanInline(seg.text))
                is AiRenderSegment.Quote -> DocExportBlock("BODY", cleanInline(seg.text), italic = true)
                is AiRenderSegment.Table -> DocExportBlock("TABLE", "", rows = seg.rows)
                is AiRenderSegment.Paragraph -> DocExportBlock("BODY", cleanInline(seg.text))
                is AiRenderSegment.CodeOrFile -> DocExportBlock("BODY", seg.content)
                AiRenderSegment.Divider -> null
            }
        }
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
                widths[c] = maxOf(widths[c], (v.length * 9 + 26).coerceIn(92, 220))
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
        val fenceRegex = Regex("```(?:csv|tsv|table|markdown)?(?:\\s+file=[^\\s]+)?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val match = fenceRegex.find(raw)
        if (match != null) return match.groupValues[1].trim()
        val openFence = Regex("```(?:csv|tsv|table|markdown)?(?:\\s+file=[^\\s]+)?\\s*\\n([\\s\\S]*)$", RegexOption.IGNORE_CASE)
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
        return text.replace("**", "").replace("__", "").replace("`", "").trim()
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
