package dev.anupam.g1axscan.core.engine

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class DocExportBlock(
    val kind: String,
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: String = "left",
    val fontSizePt: Int = 12,
    val rows: List<List<String>> = emptyList()
)

data class SheetExportCell(
    val col: Int,
    val row: Int,
    val raw: String,
    val type: String,
    val border: String
)

data class SheetExportModel(
    val colCount: Int,
    val rowCount: Int,
    val colWidths: List<Int>,
    val cells: List<SheetExportCell>
)

object OfficeExporter {

    fun exportDocx(title: String, blocks: List<DocExportBlock>, outFile: File): File {
        outFile.parentFile?.mkdirs()
        val bodyXml = buildString {
            append(docxParagraphXml(title, bold = true, italic = false, align = "left", sizeHalfPt = 36, prefix = "", spaceAfter = 180))
            var numberedIndex = 1
            blocks.forEach { block ->
                when (block.kind) {
                    "H1" -> {
                        numberedIndex = 1
                        append(docxParagraphXml(block.text, true, block.italic, block.align, 32, "", 140))
                    }
                    "H2" -> {
                        numberedIndex = 1
                        append(docxParagraphXml(block.text, true, block.italic, block.align, 26, "", 100))
                    }
                    "BULLET" -> {
                        numberedIndex = 1
                        append(docxParagraphXml(block.text, block.bold, block.italic, block.align, block.fontSizePt * 2, "\u2022 ", 60))
                    }
                    "NUMBERED" -> {
                        append(docxParagraphXml(block.text, block.bold, block.italic, block.align, block.fontSizePt * 2, "${numberedIndex++}. ", 60))
                    }
                    "TABLE" -> {
                        numberedIndex = 1
                        append(docxTableXml(block.rows))
                    }
                    else -> {
                        numberedIndex = 1
                        append(docxParagraphXml(block.text, block.bold, block.italic, block.align, block.fontSizePt * 2, "", 80))
                    }
                }
            }
            append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/></w:sectPr>""")
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$bodyXml</w:body></w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        ZipOutputStream(outFile.outputStream()).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypes)
            writeZipEntry(zip, "_rels/.rels", rootRels)
            writeZipEntry(zip, "word/document.xml", documentXml)
        }
        return outFile
    }

    fun exportXlsx(title: String, model: SheetExportModel, outFile: File): File {
        outFile.parentFile?.mkdirs()
        val cellMap = model.cells.associateBy { it.col to it.row }
        val getter: (Int, Int) -> String = { c, r -> cellMap[c to r]?.raw.orEmpty() }

        val colsXml = buildString {
            append("<cols>")
            for (c in 0 until model.colCount) {
                val widthChars = ((model.colWidths.getOrNull(c) ?: 110) / 7.5).coerceIn(8.0, 48.0)
                append("""<col min="${c + 1}" max="${c + 1}" width="${String.format(java.util.Locale.ENGLISH, "%.2f", widthChars)}" customWidth="1"/>""")
            }
            append("</cols>")
        }

        val rowsXml = buildString {
            for (r in 0 until model.rowCount) {
                append("""<row r="${r + 1}">""")
                for (c in 0 until model.colCount) {
                    val cell = cellMap[c to r]
                    val ref = "${FormulaEvaluator.colLetter(c)}${r + 1}"
                    val raw = cell?.raw.orEmpty()
                    val styleIdx = when (cell?.border) {
                        "GRID" -> 1
                        "OUTLINE" -> 1
                        else -> when (cell?.type) {
                            "CURRENCY" -> 2
                            "PERCENT" -> 3
                            else -> 0
                        }
                    }
                    when {
                        raw.startsWith("=") -> {
                            val evaluated = FormulaEvaluator.evaluate(raw, getter)
                            val cached = evaluated.toDoubleOrNull()
                            append("""<c r="$ref" s="$styleIdx"><f>${xmlEscape(raw.drop(1))}</f>""")
                            if (cached != null) append("""<v>$cached</v>""")
                            append("</c>")
                        }
                        cell?.type == "NUMBER" || cell?.type == "CURRENCY" || cell?.type == "PERCENT" -> {
                            val num = raw.replace(",", "").replace("$", "").replace("%", "").trim().toDoubleOrNull()
                            if (num != null) {
                                val storeVal = if (cell.type == "PERCENT" && num > 1.0) num / 100.0 else num
                                append("""<c r="$ref" s="$styleIdx"><v>$storeVal</v></c>""")
                            } else if (raw.isNotEmpty()) {
                                append("""<c r="$ref" s="$styleIdx" t="inlineStr"><is><t>${xmlEscape(raw)}</t></is></c>""")
                            }
                        }
                        raw.isNotEmpty() -> {
                            append("""<c r="$ref" s="$styleIdx" t="inlineStr"><is><t>${xmlEscape(raw)}</t></is></c>""")
                        }
                        styleIdx == 1 -> {
                            append("""<c r="$ref" s="1"/>""")
                        }
                    }
                }
                append("</row>")
            }
        }

        val sheetName = title.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().take(30).ifEmpty { "Sheet1" }
        val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">$colsXml<sheetData>$rowsXml</sheetData></worksheet>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="${xmlEscape(sheetName)}" sheetId="1" r:id="rId1"/></sheets></workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="1"><numFmt numFmtId="164" formatCode="&quot;$&quot;#,##0.00"/></numFmts>
<fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
<fills count="1"><fill><patternFill patternType="none"/></fill></fills>
<borders count="2">
<border><left/><right/><top/><bottom/><diagonal/></border>
<border><left style="thin"><color rgb="FF444444"/></left><right style="thin"><color rgb="FF444444"/></right><top style="thin"><color rgb="FF444444"/></top><bottom style="thin"><color rgb="FF444444"/></bottom><diagonal/></border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="4">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="10" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
</cellXfs>
</styleSheet>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        ZipOutputStream(outFile.outputStream()).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypes)
            writeZipEntry(zip, "_rels/.rels", rootRels)
            writeZipEntry(zip, "xl/workbook.xml", workbookXml)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", wbRels)
            writeZipEntry(zip, "xl/styles.xml", stylesXml)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
        }
        return outFile
    }

    private fun docxParagraphXml(
        text: String,
        bold: Boolean,
        italic: Boolean,
        align: String,
        sizeHalfPt: Int,
        prefix: String,
        spaceAfter: Int
    ): String {
        val jc = when (align.lowercase()) {
            "center" -> "center"
            "right" -> "right"
            else -> "left"
        }
        val b = if (bold) "<w:b/>" else ""
        val i = if (italic) "<w:i/>" else ""
        val full = xmlEscape(prefix + text)
        return """<w:p><w:pPr><w:jc w:val="$jc"/><w:spacing w:after="$spaceAfter"/></w:pPr><w:r><w:rPr>$b$i<w:sz w:val="$sizeHalfPt"/><w:szCs w:val="$sizeHalfPt"/></w:rPr><w:t xml:space="preserve">$full</w:t></w:r></w:p>"""
    }

    private fun docxTableXml(rows: List<List<String>>): String {
        if (rows.isEmpty()) return ""
        return buildString {
            append("""<w:tbl><w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:color="333333"/><w:left w:val="single" w:sz="4" w:color="333333"/><w:bottom w:val="single" w:sz="4" w:color="333333"/><w:right w:val="single" w:sz="4" w:color="333333"/><w:insideH w:val="single" w:sz="4" w:color="999999"/><w:insideV w:val="single" w:sz="4" w:color="999999"/></w:tblBorders></w:tblPr>""")
            rows.forEachIndexed { rIdx, row ->
                append("<w:tr>")
                row.forEach { cell ->
                    append("<w:tc>")
                    append(docxParagraphXml(cell, bold = rIdx == 0, italic = false, align = "left", sizeHalfPt = 20, prefix = "", spaceAfter = 20))
                    append("</w:tc>")
                }
                append("</w:tr>")
            }
            append("</w:tbl>")
        }
    }

    fun exportSignatureDocx(name: String, pngBytes: ByteArray, outFile: File): File {
        outFile.parentFile?.mkdirs()
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="png" ContentType="image/png"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
        val docRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/signature.png"/>
</Relationships>"""
        val cx = 3657600L
        val cy = 1341120L
        val safeName = xmlEscape(name)
        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
<w:body>
<w:p><w:pPr><w:spacing w:after="160"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val="28"/></w:rPr><w:t>$safeName</w:t></w:r></w:p>
<w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="1" name="Signature"/><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="0" name="signature.png"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="rId1"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>
<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080"/></w:sectPr>
</w:body></w:document>"""

        ZipOutputStream(outFile.outputStream()).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypes)
            writeZipEntry(zip, "_rels/.rels", rootRels)
            writeZipEntry(zip, "word/_rels/document.xml.rels", docRels)
            writeZipEntry(zip, "word/document.xml", documentXml)
            zip.putNextEntry(ZipEntry("word/media/signature.png"))
            zip.write(pngBytes)
            zip.closeEntry()
        }
        return outFile
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun xmlEscape(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
