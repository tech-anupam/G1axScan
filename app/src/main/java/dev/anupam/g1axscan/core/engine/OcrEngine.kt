package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class OcrWord(
    val text: String,
    val box: RectF
)

data class OcrResult(
    val fullText: String,
    val words: List<OcrWord>
)

class OcrEngine {
    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    suspend fun extractText(
        imagePath: String,
        includeHindi: Boolean,
        rotationDeg: Int = 0
    ): String = extractWithBoxes(imagePath, includeHindi, rotationDeg, highPrecision = false).fullText

    suspend fun extractWithBoxes(
        imagePath: String,
        includeHindi: Boolean,
        rotationDeg: Int = 0,
        highPrecision: Boolean = false
    ): OcrResult = withContext(Dispatchers.Default) {
        val base = ImageEnhancer.decodeNormalized(imagePath, if (highPrecision) 3200 else 2400)
            ?: throw IllegalStateException("Cannot load page for OCR")
        val natural = if (rotationDeg % 360 != 0) {
            val m = Matrix().apply { postRotate((rotationDeg % 360).toFloat()) }
            val r = Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
            if (r != base) base.recycle()
            r
        } else {
            base
        }
        var softNorm: Bitmap? = null
        try {
            var best = runPass(natural, includeHindi)
            if (highPrecision || best.words.size < 16) {
                val tiled = runTiledPass(natural, includeHindi)
                if (tiled.words.isNotEmpty()) {
                    val mergedWords = mergeWords(best.words, tiled.words)
                    val textOut = if (tiled.words.size > best.words.size) tiled.fullText else best.fullText
                    best = OcrResult(
                        fullText = reconstructLines(mergedWords).ifBlank { textOut },
                        words = mergedWords
                    )
                }
            }
            if (best.words.size < 12) {
                softNorm = ImageEnhancer.prepareForOcr(natural)
                val normPass = runPass(softNorm, includeHindi)
                if (normPass.words.size > best.words.size) {
                    best = normPass
                } else if (normPass.words.isNotEmpty()) {
                    val merged = mergeWords(best.words, normPass.words)
                    best = OcrResult(reconstructLines(merged).ifBlank { best.fullText }, merged)
                }
            }
            best
        } finally {
            softNorm?.recycle()
            natural.recycle()
        }
    }

    private suspend fun runTiledPass(source: Bitmap, includeHindi: Boolean): OcrResult {
        val w = source.width
        val h = source.height
        if (w < 400 || h < 400) return OcrResult("", emptyList())
        val tileW = (w * 0.58f).roundToInt().coerceAtMost(w)
        val tileH = (h * 0.58f).roundToInt().coerceAtMost(h)
        val xs = listOf(0, (w - tileW).coerceAtLeast(0))
        val ys = listOf(0, (h - tileH).coerceAtLeast(0))
        val allWords = mutableListOf<OcrWord>()
        for (ty in ys) {
            for (tx in xs) {
                val crop = Bitmap.createBitmap(source, tx, ty, tileW, tileH)
                val scale = if (max(tileW, tileH) < 1500) 1.5f else 1f
                val tileBmp = if (scale > 1f) {
                    val sw = (tileW * scale).roundToInt()
                    val sh = (tileH * scale).roundToInt()
                    Bitmap.createScaledBitmap(crop, sw, sh, true).also {
                        if (it != crop) crop.recycle()
                    }
                } else crop
                try {
                    val res = runPass(tileBmp, includeHindi)
                    res.words.forEach { word ->
                        val gx0 = ((tx + word.box.left * tileW) / w).coerceIn(0f, 1f)
                        val gy0 = ((ty + word.box.top * tileH) / h).coerceIn(0f, 1f)
                        val gx1 = ((tx + word.box.right * tileW) / w).coerceIn(0f, 1f)
                        val gy1 = ((ty + word.box.bottom * tileH) / h).coerceIn(0f, 1f)
                        allWords.add(OcrWord(word.text, RectF(gx0, gy0, gx1, gy1)))
                    }
                } finally {
                    tileBmp.recycle()
                }
            }
        }
        val deduped = mergeWords(emptyList(), allWords)
        return OcrResult(reconstructLines(deduped), deduped)
    }

    private suspend fun runPass(bitmap: Bitmap, includeHindi: Boolean): OcrResult {
        val iw = bitmap.width.toFloat().coerceAtLeast(1f)
        val ih = bitmap.height.toFloat().coerceAtLeast(1f)
        val latinRes = recognize(bitmap, useHindi = false)
        val latinWords = flattenWords(latinRes, iw, ih)
        val latinText = buildOrderedText(latinRes)
        if (!includeHindi) {
            return OcrResult(latinText, latinWords)
        }
        val devRes = runCatching { recognize(bitmap, useHindi = true) }.getOrNull() ?: return OcrResult(latinText, latinWords)
        val devWords = flattenWords(devRes, iw, ih)
        val devText = buildOrderedText(devRes)
        val hasDevanagari = devWords.any { w -> w.text.any { ch -> ch in '\u0900'..'\u097F' } }
        if (!hasDevanagari) {
            return if (devWords.size > latinWords.size + 2) {
                OcrResult(devText, devWords)
            } else {
                OcrResult(latinText, latinWords)
            }
        }
        val mergedWords = mergeWords(latinWords, devWords)
        val combinedText = if (latinText.isBlank()) {
            devText
        } else {
            val latinLines = latinText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val extraDevLines = devText.lines()
                .map { it.trim() }
                .filter { line -> line.isNotEmpty() && (line.any { it in '\u0900'..'\u097F' } || line !in latinLines) }
            if (extraDevLines.isEmpty()) latinText else "$latinText\n\n${extraDevLines.joinToString("\n")}"
        }
        return OcrResult(combinedText, mergedWords)
    }

    private fun reconstructLines(words: List<OcrWord>): String {
        if (words.isEmpty()) return ""
        val sorted = words.sortedWith(compareBy({ it.box.centerY() }, { it.box.left }))
        val lines = mutableListOf<MutableList<OcrWord>>()
        sorted.forEach { w ->
            val h = (w.box.bottom - w.box.top).coerceAtLeast(0.01f)
            val match = lines.lastOrNull { line ->
                val refY = line.map { it.box.centerY() }.average().toFloat()
                val refH = line.map { it.box.bottom - it.box.top }.average().toFloat().coerceAtLeast(0.01f)
                kotlin.math.abs(w.box.centerY() - refY) <= max(h, refH) * 0.6f
            }
            if (match != null) match.add(w) else lines.add(mutableListOf(w))
        }
        return lines.joinToString("\n") { line ->
            line.sortedBy { it.box.left }.joinToString(" ") { it.text }
        }.trim()
    }

    private fun buildOrderedText(result: Text): String {
        if (result.textBlocks.isEmpty()) return result.text.orEmpty().trim()
        val sortedBlocks = result.textBlocks.sortedWith(
            compareBy({ it.boundingBox?.top ?: 0 }, { it.boundingBox?.left ?: 0 })
        )
        return sortedBlocks.joinToString("\n\n") { block ->
            block.lines
                .sortedWith(compareBy({ it.boundingBox?.top ?: 0 }, { it.boundingBox?.left ?: 0 }))
                .joinToString("\n") { it.text.trim() }
        }.trim()
    }

    private fun mergeWords(primary: List<OcrWord>, secondary: List<OcrWord>): List<OcrWord> {
        val merged = primary.toMutableList()
        secondary.forEach { cand ->
            val hitIdx = merged.indexOfFirst { existing -> boxIoU(existing.box, cand.box) > 0.40f }
            if (hitIdx < 0) {
                merged.add(cand)
            } else {
                val candHasHi = cand.text.any { it in '\u0900'..'\u097F' }
                val existingHasHi = merged[hitIdx].text.any { it in '\u0900'..'\u097F' }
                if ((candHasHi && !existingHasHi) || cand.text.length > merged[hitIdx].text.length + 1) {
                    merged[hitIdx] = cand
                }
            }
        }
        return merged.sortedWith(compareBy({ (it.box.top * 48f).toInt() }, { it.box.left }))
    }

    private fun boxIoU(a: RectF, b: RectF): Float {
        val ix0 = max(a.left, b.left)
        val iy0 = max(a.top, b.top)
        val ix1 = min(a.right, b.right)
        val iy1 = min(a.bottom, b.bottom)
        if (ix1 <= ix0 || iy1 <= iy0) return 0f
        val inter = (ix1 - ix0) * (iy1 - iy0)
        val areaA = (a.right - a.left).coerceAtLeast(0f) * (a.bottom - a.top).coerceAtLeast(0f)
        val areaB = (b.right - b.left).coerceAtLeast(0f) * (b.bottom - b.top).coerceAtLeast(0f)
        val union = (areaA + areaB - inter).coerceAtLeast(1e-6f)
        return inter / union
    }

    private fun flattenWords(result: Text, iw: Float, ih: Float): List<OcrWord> {
        val out = mutableListOf<OcrWord>()
        result.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                line.elements.forEach { el ->
                    val b = el.boundingBox
                    if (b != null && el.text.isNotBlank()) {
                        out.add(
                            OcrWord(
                                text = el.text,
                                box = RectF(
                                    (b.left / iw).coerceIn(0f, 1f),
                                    (b.top / ih).coerceIn(0f, 1f),
                                    (b.right / iw).coerceIn(0f, 1f),
                                    (b.bottom / ih).coerceIn(0f, 1f)
                                )
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    private suspend fun recognize(bitmap: Bitmap, useHindi: Boolean): Text {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = if (useHindi) devanagariRecognizer else latinRecognizer
        return suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result -> cont.resume(result) }
                .addOnFailureListener { error -> cont.resumeWithException(error) }
        }
    }
}
