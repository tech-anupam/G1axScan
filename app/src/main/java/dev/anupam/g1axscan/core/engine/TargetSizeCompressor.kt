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
    val hitTarget: Boolean,
    val keptOriginal: Boolean = false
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

        // Never inflate or needlessly re-encode an image that is already within the max size limit.
        if (beforeBytes in 1..targetBytes) {
            val origW = original.width
            val origH = original.height
            original.recycle()
            outFile.parentFile?.mkdirs()
            sourceFile.copyTo(outFile, overwrite = true)
            return@withContext TargetCompressResult(
                outputFile = outFile,
                beforeBytes = beforeBytes,
                afterBytes = outFile.length(),
                width = origW,
                height = origH,
                jpegQuality = 100,
                qualityScore = 100,
                qualityLabel = "Already fits",
                hitTarget = true,
                keptOriginal = true
            )
        }

        val base = if (keepWhiteBg) flattenToWhite(original) else original.copy(Bitmap.Config.ARGB_8888, false)
        if (base != original) original.recycle()
        val origW = base.width
        val origH = base.height

        val dimTiers = listOf(2400, 1920, 1600, 1280, 1080, 880, 720, 580, 440)
            .filter { it <= max(base.width, base.height) }
            .ifEmpty { listOf(max(base.width, base.height)) }

        var chosenBytes: ByteArray? = null
        var chosenW = base.width
        var chosenH = base.height
        var chosenQ = 92
        var hitTarget = false

        try {
            val effectiveTarget = min(targetBytes, (beforeBytes - 1L).coerceAtLeast(1L))
            for (maxDim in dimTiers) {
                val scaled = scaleMax(base, maxDim)
                val qRes = binarySearchQuality(scaled, effectiveTarget, minQ = 44, maxQ = 94)
                if (qRes != null) {
                    chosenBytes = qRes.first
                    chosenQ = qRes.second
                    chosenW = scaled.width
                    chosenH = scaled.height
                    hitTarget = qRes.first.size <= targetBytes
                    if (scaled != base) scaled.recycle()
                    break
                }
                if (maxDim == dimTiers.last()) {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 36, baos)
                    val candidate = baos.toByteArray()
                    if (candidate.size < beforeBytes) {
                        chosenBytes = candidate
                        chosenQ = 36
                        chosenW = scaled.width
                        chosenH = scaled.height
                    }
                }
                if (scaled != base) scaled.recycle()
            }
        } finally {
            base.recycle()
        }

        val finalBytes = chosenBytes
        outFile.parentFile?.mkdirs()
        if (finalBytes == null || finalBytes.size.toLong() >= beforeBytes) {
            sourceFile.copyTo(outFile, overwrite = true)
            return@withContext TargetCompressResult(
                outputFile = outFile,
                beforeBytes = beforeBytes,
                afterBytes = outFile.length(),
                width = origW,
                height = origH,
                jpegQuality = 100,
                qualityScore = 95,
                qualityLabel = "Already smallest",
                hitTarget = outFile.length() <= targetBytes,
                keptOriginal = true
            )
        }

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
            hitTarget = hitTarget || afterBytes <= targetBytes,
            keptOriginal = false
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

        // Never inflate or re-encode a PDF that already fits within the requested size.
        if (beforeBytes in 1..targetBytes) {
            outFile.parentFile?.mkdirs()
            sourceFile.copyTo(outFile, overwrite = true)
            return@withContext TargetCompressResult(
                outputFile = outFile,
                beforeBytes = beforeBytes,
                afterBytes = outFile.length(),
                width = 0,
                height = 0,
                jpegQuality = 100,
                qualityScore = 100,
                qualityLabel = "Already fits",
                hitTarget = true,
                keptOriginal = true
            )
        }

        val attempts = listOf(
            2000 to 82,
            1650 to 70,
            1400 to 60,
            1180 to 50,
            960 to 42,
            780 to 34
        )
        var bestFile: File? = null
        var bestSize = beforeBytes
        var bestDim = 1650
        var bestQ = 70
        var hit = false

        val tmpDir = outFile.parentFile?.apply { mkdirs() }
        for ((maxDim, q) in attempts) {
            val trial = File(tmpDir, "trial_${System.nanoTime()}.pdf")
            val ok = runCatching {
                compressPdfTrial(sourceFile, trial, maxDim, q, keepText, pdfEngine)
            }.isSuccess
            if (ok && trial.exists()) {
                val sz = trial.length()
                if (sz in 1 until bestSize) {
                    bestFile?.delete()
                    bestFile = trial
                    bestSize = sz
                    bestDim = maxDim
                    bestQ = q
                } else {
                    trial.delete()
                }
                if (sz <= targetBytes && sz < beforeBytes) {
                    hit = true
                    break
                }
            } else {
                trial.delete()
            }
        }

        if (outFile.exists()) outFile.delete()
        val winner = bestFile
        if (winner == null || bestSize >= beforeBytes) {
            winner?.delete()
            outFile.parentFile?.mkdirs()
            sourceFile.copyTo(outFile, overwrite = true)
            return@withContext TargetCompressResult(
                outputFile = outFile,
                beforeBytes = beforeBytes,
                afterBytes = outFile.length(),
                width = 0,
                height = 0,
                jpegQuality = 100,
                qualityScore = 95,
                qualityLabel = "Already smallest",
                hitTarget = outFile.length() <= targetBytes,
                keptOriginal = true
            )
        }

        if (!winner.renameTo(outFile)) {
            winner.copyTo(outFile, overwrite = true)
            winner.delete()
        }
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
            hitTarget = hit || after <= targetBytes,
            keptOriginal = false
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
                            val existingBytes = xObj.cosObject.length
                            val bmp = runCatching { xObj.image }.getOrNull() ?: continue
                            val scaled = scaleMax(bmp, maxDim)
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                            val newBytes = baos.toByteArray()
                            val shouldReplace = existingBytes <= 0L || newBytes.size.toLong() < existingBytes
                            if (shouldReplace) {
                                val replacement = runCatching {
                                    JPEGFactory.createFromByteArray(doc, newBytes)
                                }.getOrNull()
                                if (replacement != null) resources.put(name, replacement)
                            }
                            if (scaled != bmp) scaled.recycle()
                            bmp.recycle()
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
                    val isLandscape = bmp.width > bmp.height
                    val pageRect = if (isLandscape) {
                        PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                    } else {
                        PDRectangle.A4
                    }
                    val page = PDPage(pageRect)
                    rebuilt.addPage(page)
                    val xObj = JPEGFactory.createFromImage(rebuilt, bmp, quality / 100f)
                    val scale = min(pageRect.width / bmp.width, pageRect.height / bmp.height)
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val dx = (pageRect.width - drawW) / 2f
                    val dy = (pageRect.height - drawH) / 2f
                    bmp.recycle()
                    PDPageContentStream(rebuilt, page).use { cs ->
                        cs.drawImage(xObj, dx, dy, drawW, drawH)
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
