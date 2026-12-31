package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min

data class TargetCompressResult(
    val outputFile: File,
    val beforeBytes: Long,
    val afterBytes: Long,
    val width: Int,
    val height: Int,
    val jpegQuality: Int,
    val qualityScore: Int,
    val qualityLabel: String,
    val hitTarget: Boolean
)

object TargetSizeCompressor {

    suspend fun compressImageToTarget(
        sourceFile: File,
        outFile: File,
        targetKb: Int,
        keepWhiteBg: Boolean = true
    ): TargetCompressResult = withContext(Dispatchers.Default) {
        val beforeBytes = sourceFile.length()
        val targetBytes = targetKb.coerceIn(10, 5120) * 1024L
        val original = ImageEnhancer.decodeNormalized(sourceFile.absolutePath, 2600)
            ?: throw IllegalStateException("Cannot decode image")

        val base = if (keepWhiteBg) flattenToWhite(original) else original.copy(Bitmap.Config.ARGB_8888, false)
        if (base != original) original.recycle()

        val dimTiers = listOf(2400, 1920, 1600, 1280, 1080, 880, 720, 580, 440)
            .filter { it <= max(base.width, base.height) }
            .ifEmpty { listOf(max(base.width, base.height)) }

        var chosenBytes: ByteArray? = null
        var chosenW = base.width
        var chosenH = base.height
        var chosenQ = 92
        var hitTarget = false

        try {
            for (maxDim in dimTiers) {
                val scaled = scaleMax(base, maxDim)
                val qRes = binarySearchQuality(scaled, targetBytes, minQ = 46, maxQ = 96)
                if (qRes != null) {
                    chosenBytes = qRes.first
                    chosenQ = qRes.second
                    chosenW = scaled.width
                    chosenH = scaled.height
                    hitTarget = true
                    if (scaled != base) scaled.recycle()
                    break
                }
                if (maxDim == dimTiers.last()) {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 38, baos)
                    chosenBytes = baos.toByteArray()
                    chosenQ = 38
                    chosenW = scaled.width
                    chosenH = scaled.height
                }
                if (scaled != base) scaled.recycle()
            }
        } finally {
            base.recycle()
        }

        val finalBytes = chosenBytes ?: throw IllegalStateException("Compression failed")
        outFile.parentFile?.mkdirs()
        outFile.writeBytes(finalBytes)
        val afterBytes = outFile.length()
        val resScale = (max(chosenW, chosenH).toFloat() / 1600f).coerceIn(0.3f, 1f)
        val score = ((chosenQ * 0.72f) + (resScale * 28f)).toInt().coerceIn(10, 100)
        val label = when {
            score >= 82 -> "Sharp / High"
            score >= 66 -> "Good / Clear"
            score >= 50 -> "Balanced"
            else -> "Soft / Smaller"
        }
        TargetCompressResult(
            outputFile = outFile,
            beforeBytes = beforeBytes,
            afterBytes = afterBytes,
            width = chosenW,
            height = chosenH,
            jpegQuality = chosenQ,
            qualityScore = score,
            qualityLabel = label,
            hitTarget = hitTarget || afterBytes <= targetBytes
        )
    }

    suspend fun compressPdfToTarget(
        sourceFile: File,
        outFile: File,
        targetKb: Int,
        keepText: Boolean,
        pdfEngine: PdfEngine
    ): TargetCompressResult = withContext(Dispatchers.IO) {
        val beforeBytes = sourceFile.length()
        val targetBytes = targetKb.coerceIn(20, 10240) * 1024L
        val attempts = listOf(
            2000 to 84,
            1650 to 72,
            1400 to 62,
            1180 to 52,
            960 to 44,
            780 to 36
        )
        var bestFile: File? = null
        var bestSize = Long.MAX_VALUE
        var bestDim = 1650
        var bestQ = 72
        var hit = false

        val tmpDir = outFile.parentFile?.apply { mkdirs() }
        for ((maxDim, q) in attempts) {
            val trial = File(tmpDir, "trial_${System.nanoTime()}.pdf")
            val ok = runCatching {
                compressPdfTrial(sourceFile, trial, maxDim, q, keepText, pdfEngine)
            }.isSuccess
            if (ok && trial.exists()) {
                val sz = trial.length()
                if (sz < bestSize) {
                    bestFile?.delete()
                    bestFile = trial
                    bestSize = sz
                    bestDim = maxDim
                    bestQ = q
                } else {
                    trial.delete()
                }
                if (sz <= targetBytes) {
                    hit = true
                    break
                }
            } else {
                trial.delete()
            }
        }
        val winner = bestFile ?: throw IllegalStateException("PDF compression failed")
        if (outFile.exists()) outFile.delete()
        winner.renameTo(outFile)
        val after = outFile.length()
        val resScale = (bestDim.toFloat() / 1800f).coerceIn(0.3f, 1f)
        val score = ((bestQ * 0.72f) + (resScale * 28f)).toInt().coerceIn(10, 100)
        val label = when {
            score >= 82 -> "Sharp / High"
            score >= 66 -> "Good / Clear"
            score >= 50 -> "Balanced"
            else -> "Soft / Smaller"
        }
        TargetCompressResult(
            outputFile = outFile,
            beforeBytes = beforeBytes,
            afterBytes = after,
            width = bestDim,
            height = (bestDim * 1.414f).toInt(),
            jpegQuality = bestQ,
            qualityScore = score,
            qualityLabel = label,
            hitTarget = hit || after <= targetBytes
        )
    }

    private suspend fun compressPdfTrial(
        inputFile: File,
        outFile: File,
        maxDim: Int,
        quality: Int,
        keepText: Boolean,
        pdfEngine: PdfEngine
    ) {
        if (keepText) {
            PDDocument.load(inputFile).use { doc ->
                for (i in 0 until doc.numberOfPages) {
                    val page = doc.getPage(i)
                    val resources = page.resources ?: continue
                    val names = resources.xObjectNames.toList()
                    for (name in names) {
                        val xObj = runCatching { resources.getXObject(name) }.getOrNull()
                        if (xObj is PDImageXObject) {
                            val bmp = runCatching { xObj.image }.getOrNull() ?: continue
                            val scaled = scaleMax(bmp, maxDim)
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                            val replacement = runCatching {
                                JPEGFactory.createFromByteArray(doc, baos.toByteArray())
                            }.getOrNull()
                            if (scaled != bmp) scaled.recycle()
                            bmp.recycle()
                            if (replacement != null) resources.put(name, replacement)
                        }
                    }
                }
                doc.documentInformation.metadataKeys.toList().forEach { k ->
                    doc.documentInformation.setCustomMetadataValue(k, null)
                }
                doc.documentCatalog.cosObject.removeItem(COSName.METADATA)
                doc.save(outFile)
            }
        } else {
            val count = pdfEngine.getPageCount(inputFile)
            PDDocument().use { rebuilt ->
                for (i in 0 until count) {
                    val bmp = pdfEngine.renderPage(inputFile, i, maxDim) ?: continue
                    val page = PDPage(PDRectangle.A4)
                    rebuilt.addPage(page)
                    val xObj = JPEGFactory.createFromImage(rebuilt, bmp, quality / 100f)
                    bmp.recycle()
                    PDPageContentStream(rebuilt, page).use { cs ->
                        cs.drawImage(xObj, 0f, 0f, PDRectangle.A4.width, PDRectangle.A4.height)
                    }
                }
                rebuilt.save(outFile)
            }
        }
    }

    private fun binarySearchQuality(bmp: Bitmap, targetBytes: Long, minQ: Int, maxQ: Int): Pair<ByteArray, Int>? {
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, maxQ, baos)
        if (baos.size() <= targetBytes) {
            return baos.toByteArray() to maxQ
        }
        baos.reset()
        bmp.compress(Bitmap.CompressFormat.JPEG, minQ, baos)
        if (baos.size() > targetBytes) return null
        var bestBytes = baos.toByteArray()
        var bestQ = minQ
        var lo = minQ + 1
        var hi = maxQ - 1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            baos.reset()
            bmp.compress(Bitmap.CompressFormat.JPEG, mid, baos)
            if (baos.size() <= targetBytes) {
                bestBytes = baos.toByteArray()
                bestQ = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return bestBytes to bestQ
    }

    private fun scaleMax(bmp: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bmp.width, bmp.height)
        if (largest <= maxDim) return bmp
        val s = maxDim.toFloat() / largest
        val nw = max(1, (bmp.width * s).toInt())
        val nh = max(1, (bmp.height * s).toInt())
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }

    private fun flattenToWhite(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }
}
