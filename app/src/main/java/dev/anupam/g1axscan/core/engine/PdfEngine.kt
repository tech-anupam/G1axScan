package dev.anupam.g1axscan.core.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min

enum class CompressionMode(val label: String, val jpegQuality: Int, val maxImageDim: Int) {
    LOSSLESS("Lossless", 95, 2800),
    BALANCED("Balanced", 72, 1600),
    SMALL("Small", 45, 1100)
}

data class PdfCompressionResult(
    val outputFile: File,
    val beforeBytes: Long,
    val afterBytes: Long,
    val pageCount: Int,
    val imagesReencoded: Int,
    val keptOriginal: Boolean = false
)

class PdfEngine(context: Context) {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    suspend fun getPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        if (!pdfFile.exists()) return@withContext 0
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPage(pdfFile: File, pageIndex: Int, maxWidth: Int = 960): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!pdfFile.exists()) return@withContext null
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                        renderer.openPage(pageIndex).use { page ->
                            val scale = maxWidth.toFloat() / page.width.coerceAtLeast(1)
                            val w = max(1, (page.width * scale).toInt())
                            val h = max(1, (page.height * scale).toInt())
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }

    suspend fun imagesToPdf(
        imagePaths: List<String>,
        ocrTexts: List<String> = emptyList(),
        outFile: File
    ): File = withContext(Dispatchers.IO) {
        require(imagePaths.isNotEmpty()) { "No images selected" }
        PDDocument().use { doc ->
            imagePaths.forEachIndexed { idx, path ->
                val bmp = ImageEnhancer.decodeNormalized(path, 2200) ?: return@forEachIndexed
                val pageSize = PDRectangle.A4
                val page = PDPage(pageSize)
                doc.addPage(page)
                val xObj = JPEGFactory.createFromImage(doc, bmp, 0.88f)
                val margin = 18f
                val availW = pageSize.width - margin * 2f
                val availH = pageSize.height - margin * 2f
                val scale = min(availW / bmp.width, availH / bmp.height)
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val dx = (pageSize.width - drawW) / 2f
                val dy = (pageSize.height - drawH) / 2f
                bmp.recycle()

                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(xObj, dx, dy, drawW, drawH)
                    val text = ocrTexts.getOrNull(idx).orEmpty().trim()
                    if (text.isNotEmpty()) {
                        val asciiLines = text.lines()
                            .map { line -> line.filter { it.code in 32..126 } }
                            .filter { it.isNotBlank() }
                        if (asciiLines.isNotEmpty()) {
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA, 9f)
                            cs.setRenderingMode(RenderingMode.NEITHER)
                            cs.newLineAtOffset(margin, pageSize.height - margin - 12f)
                            cs.setLeading(11f)
                            asciiLines.take(65).forEach { line ->
                                runCatching { cs.showText(line.take(120)) }
                                cs.newLine()
                            }
                            cs.endText()
                        }
                    }
                }
            }
            outFile.parentFile?.mkdirs()
            doc.save(outFile)
        }
        outFile
    }

    suspend fun mergePdfs(inputFiles: List<File>, outFile: File): File = withContext(Dispatchers.IO) {
        require(inputFiles.size >= 2) { "Pick at least 2 PDF files" }
        val openDocs = mutableListOf<PDDocument>()
        try {
            PDDocument().use { merged ->
                inputFiles.forEach { file ->
                    val src = PDDocument.load(file)
                    openDocs.add(src)
                    for (i in 0 until src.numberOfPages) {
                        merged.importPage(src.getPage(i))
                    }
                }
                outFile.parentFile?.mkdirs()
                merged.save(outFile)
            }
        } finally {
            openDocs.forEach { runCatching { it.close() } }
        }
        outFile
    }

    suspend fun extractAndReorderPdf(
        inputFile: File,
        pageIndicesZeroBased: List<Int>,
        rotationsDeg: Map<Int, Int> = emptyMap(),
        outFile: File
    ): File = withContext(Dispatchers.IO) {
        require(pageIndicesZeroBased.isNotEmpty()) { "Select at least one page" }
        PDDocument.load(inputFile).use { src ->
            PDDocument().use { out ->
                pageIndicesZeroBased.forEach { idx ->
                    if (idx in 0 until src.numberOfPages) {
                        val imported = out.importPage(src.getPage(idx))
                        val extraRot = rotationsDeg[idx] ?: 0
                        if (extraRot != 0) {
                            imported.rotation = (imported.rotation + extraRot) % 360
                        }
                    }
                }
                outFile.parentFile?.mkdirs()
                out.save(outFile)
            }
        }
        outFile
    }

    suspend fun compressPdf(
        inputFile: File,
        outFile: File,
        mode: CompressionMode,
        keepTextAsText: Boolean = true
    ): PdfCompressionResult = withContext(Dispatchers.IO) {
        val beforeBytes = inputFile.length()
        var reencoded = 0
        var pageCount = 0
        PDDocument.load(inputFile).use { doc ->
            pageCount = doc.numberOfPages
            if (mode != CompressionMode.LOSSLESS && keepTextAsText) {
                for (i in 0 until doc.numberOfPages) {
                    val page = doc.getPage(i)
                    val resources = page.resources ?: continue
                    val names = resources.xObjectNames.toList()
                    for (name in names) {
                        val xObj = runCatching { resources.getXObject(name) }.getOrNull()
                        if (xObj is PDImageXObject) {
                            val existingBytes = xObj.cosObject.length
                            val bmp = runCatching { xObj.image }.getOrNull() ?: continue
                            val scaled = downscaleIfNeeded(bmp, mode.maxImageDim)
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, mode.jpegQuality, baos)
                            val bytes = baos.toByteArray()
                            val shouldReplace = existingBytes <= 0L || bytes.size.toLong() < existingBytes
                            if (shouldReplace) {
                                val replacement = runCatching {
                                    JPEGFactory.createFromByteArray(doc, bytes)
                                }.getOrNull()
                                if (replacement != null) {
                                    resources.put(name, replacement)
                                    reencoded++
                                }
                            }
                            if (scaled != bmp) scaled.recycle()
                            bmp.recycle()
                        }
                    }
                }
            } else if (!keepTextAsText && mode != CompressionMode.LOSSLESS) {
                val rendered = mutableListOf<Bitmap>()
                ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { p ->
                                val scale = mode.maxImageDim.toFloat() / max(p.width, p.height).coerceAtLeast(1)
                                val w = max(1, (p.width * scale).toInt())
                                val h = max(1, (p.height * scale).toInt())
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                rendered.add(bmp)
                            }
                        }
                    }
                }
                PDDocument().use { rebuilt ->
                    rendered.forEach { bmp ->
                        val isLandscape = bmp.width > bmp.height
                        val pageRect = if (isLandscape) {
                            PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                        } else {
                            PDRectangle.A4
                        }
                        val page = PDPage(pageRect)
                        rebuilt.addPage(page)
                        val xObj = JPEGFactory.createFromImage(rebuilt, bmp, mode.jpegQuality / 100f)
                        val scale = min(pageRect.width / bmp.width, pageRect.height / bmp.height)
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val dx = (pageRect.width - drawW) / 2f
                        val dy = (pageRect.height - drawH) / 2f
                        bmp.recycle()
                        PDPageContentStream(rebuilt, page).use { cs ->
                            cs.drawImage(xObj, dx, dy, drawW, drawH)
                        }
                        reencoded++
                    }
                    outFile.parentFile?.mkdirs()
                    rebuilt.save(outFile)
                }
                // Guarantee output never grows larger than input.
                if (outFile.length() >= beforeBytes) {
                    inputFile.copyTo(outFile, overwrite = true)
                    return@withContext PdfCompressionResult(
                        outputFile = outFile,
                        beforeBytes = beforeBytes,
                        afterBytes = outFile.length(),
                        pageCount = pageCount,
                        imagesReencoded = 0,
                        keptOriginal = true
                    )
                }
                return@withContext PdfCompressionResult(
                    outputFile = outFile,
                    beforeBytes = beforeBytes,
                    afterBytes = outFile.length(),
                    pageCount = pageCount,
                    imagesReencoded = reencoded,
                    keptOriginal = false
                )
            }
            doc.documentInformation.metadataKeys.toList().forEach { k ->
                doc.documentInformation.setCustomMetadataValue(k, null)
            }
            doc.documentCatalog.cosObject.removeItem(COSName.METADATA)
            outFile.parentFile?.mkdirs()
            doc.save(outFile)
        }
        // Never return a "compressed" PDF that is larger than the original.
        if (outFile.length() >= beforeBytes) {
            inputFile.copyTo(outFile, overwrite = true)
            return@withContext PdfCompressionResult(
                outputFile = outFile,
                beforeBytes = beforeBytes,
                afterBytes = outFile.length(),
                pageCount = pageCount,
                imagesReencoded = 0,
                keptOriginal = true
            )
        }
        val finalSize = outFile.length()
        PdfCompressionResult(
            outputFile = outFile,
            beforeBytes = beforeBytes,
            afterBytes = finalSize,
            pageCount = pageCount,
            imagesReencoded = reencoded,
            keptOriginal = false
        )
    }

    suspend fun exportLinesToPdf(
        title: String,
        lines: List<PdfTextLine>,
        outFile: File
    ): File = withContext(Dispatchers.IO) {
        PDDocument().use { doc ->
            var page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            var cs = PDPageContentStream(doc, page)
            val margin = 48f
            val pageW = PDRectangle.A4.width
            val pageH = PDRectangle.A4.height
            var y = pageH - margin

            fun ensureSpace(needed: Float) {
                if (y - needed < margin) {
                    cs.close()
                    page = PDPage(PDRectangle.A4)
                    doc.addPage(page)
                    cs = PDPageContentStream(doc, page)
                    y = pageH - margin
                }
            }

            fun drawWrapped(text: String, fontSize: Float, bold: Boolean, italic: Boolean, align: Int) {
                val font = when {
                    bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                    bold -> PDType1Font.HELVETICA_BOLD
                    italic -> PDType1Font.HELVETICA_OBLIQUE
                    else -> PDType1Font.HELVETICA
                }
                val safe = text.filter { it.code in 32..126 }
                val usableW = pageW - margin * 2f
                val avgChar = fontSize * 0.52f
                val maxChars = max(12, (usableW / avgChar).toInt())
                val wrapped = wrapWords(safe, maxChars)
                val lineHeight = fontSize * 1.42f
                wrapped.forEach { wLine ->
                    ensureSpace(lineHeight)
                    val textW = runCatching { font.getStringWidth(wLine) / 1000f * fontSize }.getOrDefault(0f)
                    val x = when (align) {
                        1 -> (pageW - textW) / 2f
                        2 -> pageW - margin - textW
                        else -> margin
                    }
                    cs.beginText()
                    cs.setFont(font, fontSize)
                    cs.newLineAtOffset(x.coerceAtLeast(margin), y)
                    runCatching { cs.showText(wLine) }
                    cs.endText()
                    y -= lineHeight
                }
            }

            drawWrapped(title, 20f, bold = true, italic = false, align = 0)
            y -= 8f
            lines.forEach { line ->
                if (line.text.isEmpty()) {
                    y -= 8f
                } else {
                    drawWrapped(line.text, line.fontSize, line.bold, line.italic, line.align)
                    y -= line.spaceAfter
                }
            }
            cs.close()
            outFile.parentFile?.mkdirs()
            doc.save(outFile)
        }
        outFile
    }

    private fun downscaleIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bmp.width, bmp.height)
        if (largest <= maxDim) return bmp
        val scale = maxDim.toFloat() / largest
        val nw = max(1, (bmp.width * scale).toInt())
        val nh = max(1, (bmp.height * scale).toInt())
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }

    private fun wrapWords(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val out = mutableListOf<String>()
        val words = text.split(" ")
        var current = StringBuilder()
        words.forEach { word ->
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxChars) {
                current.append(' ').append(word)
            } else {
                out.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) out.add(current.toString())
        return out
    }
}

data class PdfTextLine(
    val text: String,
    val fontSize: Float = 11f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: Int = 0,
    val spaceAfter: Float = 4f
)
