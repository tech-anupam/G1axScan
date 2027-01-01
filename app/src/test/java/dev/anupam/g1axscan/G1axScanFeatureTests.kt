package dev.anupam.g1axscan

import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.engine.AiPayload
import dev.anupam.g1axscan.core.engine.AppUpdater
import dev.anupam.g1axscan.core.engine.DocExportBlock
import dev.anupam.g1axscan.core.engine.FormulaEvaluator
import dev.anupam.g1axscan.core.engine.GoogleFontCategory
import dev.anupam.g1axscan.core.engine.ImageEnhancer
import dev.anupam.g1axscan.core.engine.OfficeExporter
import dev.anupam.g1axscan.core.engine.ScanFilter
import dev.anupam.g1axscan.core.engine.SheetExportCell
import dev.anupam.g1axscan.core.engine.SheetExportModel
import dev.anupam.g1axscan.feature.ai.AiOutputParser
import dev.anupam.g1axscan.feature.ai.AiRenderSegment
import dev.anupam.g1axscan.feature.pdf.PdfToolMode
import dev.anupam.g1axscan.feature.pdf.subtitle
import dev.anupam.g1axscan.feature.scan.QrResult
import dev.anupam.g1axscan.feature.scan.ScanCaptureMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

class G1axScanFeatureTests {

    @Test
    fun updater_compareVersions_handlesAllCases() {
        assertTrue(AppUpdater.compareVersions("1.1.0", "1.0.0") > 0)
        assertTrue(AppUpdater.compareVersions("v2.0.0", "1.9.9") > 0)
        assertTrue(AppUpdater.compareVersions("1.0.10", "1.0.2") > 0)
        assertEquals(0, AppUpdater.compareVersions("v1.0.0", "1.0.0"))
        assertEquals(0, AppUpdater.compareVersions("1.1", "1.1.0"))
        assertTrue(AppUpdater.compareVersions("1.0.0", "1.1.0") < 0)
        assertTrue(AppUpdater.compareVersions("1.0.0", "v1.0.1") < 0)
    }

    @Test
    fun formulaEvaluator_handlesCoreAndEdgeExpressions() {
        val grid = mapOf(
            (0 to 0) to "10",
            (0 to 1) to "20",
            (0 to 2) to "30",
            (1 to 0) to "5",
            (1 to 1) to "15"
        )
        val get: (Int, Int) -> String = { c, r -> grid[c to r].orEmpty() }

        assertEquals("60", FormulaEvaluator.evaluate("=SUM(A1:A3)", get))
        assertEquals("20", FormulaEvaluator.evaluate("=AVG(A1:A3)", get))
        assertEquals("10", FormulaEvaluator.evaluate("=MIN(A1:A3)", get))
        assertEquals("30", FormulaEvaluator.evaluate("=MAX(A1:A3)", get))
        assertEquals("3", FormulaEvaluator.evaluate("=COUNT(A1:A3)", get))
        assertEquals("7", FormulaEvaluator.evaluate("=ABS(-7)", get))
        assertEquals("100", FormulaEvaluator.evaluate("=IF(A1=10,100,0)", get))
        // Regression test: chained function calls previously broke funcRegex
        assertEquals("80", FormulaEvaluator.evaluate("=SUM(A1:A3)+SUM(B1:B2)", get))
        assertEquals("120", FormulaEvaluator.evaluate("=SUM(A1:A3)*2", get))
        // Regression test: unary sign after binary operator
        assertEquals("-1", FormulaEvaluator.evaluate("=2+-3", get))
        assertEquals("5", FormulaEvaluator.evaluate("=10-3-2", get))
        assertEquals("21", FormulaEvaluator.evaluate("=(1+2)*(3+4)", get))
        // Division by zero must not crash
        assertEquals("#ERR", FormulaEvaluator.evaluate("=10/0", get))
        // Column mapping
        assertEquals("A", FormulaEvaluator.colLetter(0))
        assertEquals("Z", FormulaEvaluator.colLetter(25))
        assertEquals("AA", FormulaEvaluator.colLetter(26))
        assertEquals(26, FormulaEvaluator.colIndex("AA"))
    }

    @Test
    fun formulaEvaluator_circularRefReturnsError() {
        val get: (Int, Int) -> String = { c, r ->
            when (c to r) {
                0 to 0 -> "=B1"
                1 to 0 -> "=A1"
                else -> ""
            }
        }
        assertEquals("#ERR", FormulaEvaluator.evaluate("=A1", get))
    }

    @Test
    fun officeExporter_createsValidDocxAndXlsxAndSignatureDocx() {
        val dir = Files.createTempDirectory("g1test").toFile()
        try {
            val docx = File(dir, "doc.docx")
            OfficeExporter.exportDocx(
                title = "Physics & Notes <Unit 1>",
                blocks = listOf(
                    DocExportBlock("H1", "Kinematics"),
                    DocExportBlock("BODY", "F = m * a & v = u + at"),
                    DocExportBlock("BULLET", "Point one"),
                    DocExportBlock("NUMBERED", "Step one"),
                    DocExportBlock("TABLE", "", rows = listOf(listOf("A", "B"), listOf("1", "2")))
                ),
                outFile = docx
            )
            assertTrue(docx.exists() && docx.length() > 100)
            ZipFile(docx).use { z ->
                assertTrue(z.getEntry("[Content_Types].xml") != null)
                assertTrue(z.getEntry("word/document.xml") != null)
                val xml = z.getInputStream(z.getEntry("word/document.xml")).bufferedReader().readText()
                assertTrue(xml.contains("Physics &amp; Notes &lt;Unit 1&gt;"))
                assertTrue(xml.contains("<w:tbl>"))
            }

            val xlsx = File(dir, "sheet.xlsx")
            OfficeExporter.exportXlsx(
                title = "Budget/2027",
                model = SheetExportModel(
                    colCount = 2,
                    rowCount = 3,
                    colWidths = listOf(120, 120),
                    cells = listOf(
                        SheetExportCell(0, 0, "Item", "TEXT", "GRID"),
                        SheetExportCell(1, 0, "Price", "TEXT", "GRID"),
                        SheetExportCell(0, 1, "Pen", "TEXT", "GRID"),
                        SheetExportCell(1, 1, "25", "NUMBER", "GRID"),
                        SheetExportCell(1, 2, "=SUM(B2:B2)", "NUMBER", "GRID")
                    )
                ),
                outFile = xlsx
            )
            assertTrue(xlsx.exists() && xlsx.length() > 100)
            ZipFile(xlsx).use { z ->
                assertTrue(z.getEntry("xl/workbook.xml") != null)
                assertTrue(z.getEntry("xl/worksheets/sheet1.xml") != null)
                val sheetXml = z.getInputStream(z.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
                assertTrue(sheetXml.contains("<f>SUM(B2:B2)</f>"))
                assertTrue(sheetXml.contains("<v>25.0</v>"))
            }

            val sigDocx = File(dir, "sig.docx")
            val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
            OfficeExporter.exportSignatureDocx("Anupam <Sign>", fakePng, sigDocx)
            ZipFile(sigDocx).use { z ->
                assertTrue(z.getEntry("word/media/signature.png") != null)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun qrResult_parsesSupportedFormats() {
        val upi = QrResult.parse("upi://pay?pa=anupambuilds@fam&pn=Anupam", "QR")
        assertEquals("UPI Payment", upi.kind)
        assertTrue(upi.isUrl)

        val url = QrResult.parse("https://github.com/tech-anupam/G1axScan", "QR")
        assertEquals("Website Link", url.kind)
        assertTrue(url.isUrl)

        val wifi = QrResult.parse("WIFI:T:WPA;S:Home;P:secret;;", "QR")
        assertEquals("Wi-Fi Config", wifi.kind)
        assertFalse(wifi.isUrl)

        val mail = QrResult.parse("mailto:test@example.com", "QR")
        assertEquals("Email", mail.kind)
        assertTrue(mail.isUrl)

        val tel = QrResult.parse("tel:+911234567890", "QR")
        assertEquals("Phone", tel.kind)
        assertTrue(tel.isUrl)

        val vcard = QrResult.parse("BEGIN:VCARD\nFN:Anupam\nEND:VCARD", "QR")
        assertEquals("Contact Card", vcard.kind)
        assertFalse(vcard.isUrl)

        val txt = QrResult.parse("Hello world", "CODE-128")
        assertEquals("Text", txt.kind)
        assertFalse(txt.isUrl)
    }

    @Test
    fun aiOutputParser_parsesMarkdownDocsAndSheets() {
        val md = """
            # Exam Notes
            - First point
            - Second point
            | Topic | Marks |
            | --- | --- |
            | Optics | 12 |
        """.trimIndent()
        assertEquals("Exam Notes", AiOutputParser.suggestTitle(md, "Fallback"))
        val blocks = AiOutputParser.parseDocBlocks(md)
        assertTrue(blocks.any { it.kind == "H1" && it.text == "Exam Notes" })
        assertTrue(blocks.count { it.kind == "BULLET" } == 2)
        assertTrue(blocks.any { it.kind == "TABLE" && it.rows.size == 2 })

        val csv = "Name,Amount\nRent,12000\nFood,4500"
        assertTrue(AiOutputParser.looksLikeSheetData(csv))
        val sheet = AiOutputParser.parseSheetModel(csv)
        assertEquals(2, sheet.colCount)
        assertEquals(3, sheet.rowCount)
    }

    @Test
    fun aiOutputParser_separatesFilesFromProseAndNormalizesDashes() {
        val raw = """
            Here are your files — ready to download.
            ```md file=notes.md
            # Keep — Inside Code
            - Point A
            ```
            ```csv file=budget.csv
            Item,Cost
            Pen,20
            ```
            ```kotlin
            val x = 1
            ```
        """.trimIndent()

        val split = AiOutputParser.splitProseAndFiles(raw)
        assertEquals(2, split.files.size)
        assertEquals("notes.md", split.files[0].fileName)
        assertEquals("# Keep — Inside Code\n- Point A", split.files[0].content)
        assertEquals("budget.csv", split.files[1].fileName)
        assertFalse(split.proseSegments.any { it is AiRenderSegment.CodeOrFile && it.fileName != null })
        assertTrue(split.proseSegments.any { it is AiRenderSegment.CodeOrFile && it.language == "kotlin" })
        val firstPara = split.proseSegments.filterIsInstance<AiRenderSegment.Paragraph>().first().text
        assertFalse(firstPara.contains("\u2014"))
        assertTrue(firstPara.contains("files, ready"))

        // Duplicate filenames are made unique cleanly
        val dupRaw = """
            ```csv file=data.csv
            A,B
            ```
            ```csv file=data.csv
            C,D
            ```
        """.trimIndent()
        val dupFiles = AiOutputParser.parseFileBlocks(dupRaw)
        assertEquals(listOf("data.csv", "data_2.csv"), dupFiles.map { it.fileName })

        // Pure un-fenced CSV surfaces as standalone file card with no redundant prose
        val pureCsv = "Item,Amount\nMilk,60\nTotal,=SUM(B2:B2)"
        val pureSplit = AiOutputParser.splitProseAndFiles(pureCsv, treatPureCsvAsFile = true)
        assertTrue(pureSplit.proseSegments.isEmpty())
        assertEquals(1, pureSplit.files.size)
        assertTrue(pureSplit.files[0].fileName.endsWith(".csv"))

        // Unnamed fenced CSV also separates into a standalone sheet artifact card
        val mixedCsv = "Here is your sheet.\n```csv\nItem,Cost\nTea,15\n```"
        val mixedSplit = AiOutputParser.splitProseAndFiles(mixedCsv)
        assertEquals(1, mixedSplit.proseSegments.size)
        assertEquals(1, mixedSplit.files.size)
        assertEquals("sheet.csv", mixedSplit.files[0].fileName)
    }

    @Test
    fun aiPayload_includesG1axScanAppContextAndStrictRules() {
        val combined = AiPayload(
            prompt = "How do I compress a PDF?",
            outputMode = "Chat",
            webSearch = true,
            deepResearch = true
        ).buildCombinedPrompt()

        assertTrue(combined.contains("G1axScan v1.1.0"))
        assertTrue(combined.contains("Wolf-Jolion"))
        assertTrue(combined.contains("Reduce Size"))
        assertTrue(combined.contains("Google Fonts"))
        assertTrue(combined.contains("Never use em dashes"))
        assertTrue(combined.contains("Do not use emojis"))
        assertTrue(combined.contains("WEB SEARCH GROUNDING"))
        assertTrue(combined.contains("DEEP RESEARCH MODE"))
        assertTrue(combined.contains("How do I compress a PDF?"))
    }

    @Test
    fun enumsAndFormatters_exposeSimpleExpectedContracts() {
        // Upgraded filters include Photo and Book
        assertTrue(ScanFilter.entries.contains(ScanFilter.PHOTO))
        assertTrue(ScanFilter.entries.contains(ScanFilter.BOOK))
        assertTrue(ScanFilter.entries.all { it.label.isNotBlank() })
        assertTrue(ImageEnhancer.DEFAULT_STRENGTH in 30..90)

        // PDF tools use plain non-technical labels & non-blank subtitles
        assertEquals("Reduce Size", PdfToolMode.TARGET_KB.label)
        assertFalse(PdfToolMode.entries.any { it.label.contains("Target KB", ignoreCase = true) })
        assertTrue(PdfToolMode.entries.all { it.subtitle.isNotBlank() })

        // Camera swipe modes remain complete in order
        assertEquals(
            listOf("Single", "Batch", "ID Card", "QR", "Book"),
            ScanCaptureMode.entries.map { it.label }
        )

        // Google Fonts defaults to Handwriting first
        assertEquals(GoogleFontCategory.HANDWRITING, GoogleFontCategory.entries.first())

        // Byte formatting
        assertEquals("0 B", FileStore.formatBytes(0))
        assertEquals("512 B", FileStore.formatBytes(512))
        assertEquals("1.0 KB", FileStore.formatBytes(1024))
        assertEquals("1.00 MB", FileStore.formatBytes(1024L * 1024L))
        assertEquals("1.00 GB", FileStore.formatBytes(1024L * 1024L * 1024L))
    }
}
