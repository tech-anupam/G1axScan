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
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class OcrWord(
    val text: String,
    val box: RectF,
    val confidence: Float = 0.85f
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

    /**
     * Runs Google ML Kit text recognition at its optimal resolution (<= 2048px) with:
     * 1) Primary pass on the clean upright bitmap
     * 2) Shadow-removed paper normalization pass (prepareForOcr) when sparse or low confidence
     * 3) Optional 2x2 overlapping tiled pass for dense/small text
     * 4) Confidence-aware word deduplication & reading-order line reconstruction
     */
    suspend fun extractWithBoxes(
        imagePath: String,
        includeHindi: Boolean,
        rotationDeg: Int = 0,
        highPrecision: Boolean = false,
        fallbackPath: String? = null,
        fallbackRotationDeg: Int = 0
    ): OcrResult = withContext(Dispatchers.Default) {
        val targetMax = if (highPrecision) 2048 else 1800
        val base = ImageEnhancer.decodeNormalized(imagePath, targetMax)
            ?: throw IllegalStateException("Cannot load page for OCR")
        val natural = rotateIfNeeded(base, rotationDeg)

        var softNorm: Bitmap? = null
        var fallbackBmp: Bitmap? = null
        try {
            var best = runPass(natural, includeHindi)
            val avgConf = averageConfidence(best.words)

            // Pass 2: Illumination-normalized OCR image helps heavily with dim/shadowed ink
            if (highPrecision || best.words.size < 24 || avgConf < 0.82f) {
                softNorm = ImageEnhancer.prepareForOcr(natural)
                val normPass = runPass(softNorm, includeHindi)
                best = combineResults(best, normPass)
            }

            // Optional fallback image (e.g., original un-filtered photo if processed image was harsh B&W)
            if (!fallbackPath.isNullOrBlank() &&
                fallbackPath != imagePath &&
                File(fallbackPath).exists() &&
                (best.words.size < 14 || averageConfidence(best.words) < 0.78f)
            ) {
                val fbBase = ImageEnhancer.decodeNormalized(fallbackPath, targetMax)
                if (fbBase != null) {
                    fallbackBmp = rotateIfNeeded(fbBase, fallbackRotationDeg)
                    val fbNorm = ImageEnhancer.prepareForOcr(fallbackBmp)
                    val fbPass = runPass(fbNorm, includeHindi)
                    fbNorm.recycle()
                    best = combineResults(best, fbPass)
                }
            }

            // Pass 3: Overlapping 2x2 tiles for small/dense text on high-res photos
            if (highPrecision && max(natural.width, natural.height) >= 1000 &&
                (best.words.size < 20 || averageConfidence(best.words) < 0.80f)
            ) {
                val srcForTiles = softNorm ?: natural
                val tiled = runTiledPass(srcForTiles, includeHindi)
                best = combineResults(best, tiled)
            }

            best
        } finally {
            fallbackBmp?.recycle()
            softNorm?.recycle()
            natural.recycle()
        }
    }

    private fun rotateIfNeeded(source: Bitmap, rotationDeg: Int): Bitmap {
        val normRot = ((rotationDeg % 360) + 360) % 360
        if (normRot == 0) return source
        val m = Matrix().apply { postRotate(normRot.toFloat()) }
        val r = Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        if (r != source) source.recycle()
        return r
    }

    private fun combineResults(primary: OcrResult, candidate: OcrResult): OcrResult {
        if (candidate.words.isEmpty()) return primary
        if (primary.words.isEmpty()) return candidate
        val merged = mergeWords(primary.words, candidate.words)
        val reconstructed = reconstructLines(merged)
        val bestText = when {
            reconstructed.isNotBlank() && merged.size >= primary.words.size -> reconstructed
            candidate.words.size > primary.words.size -> candidate.fullText
            else -> primary.fullText
        }
        return OcrResult(fullText = bestText, words = merged)
    }

    private fun averageConfidence(words: List<OcrWord>): Float {
        if (words.isEmpty()) return 0f
        var sum = 0f
        words.forEach { sum += it.confidence }
        return sum / words.size
    }

    private suspend fun runTiledPass(source: Bitmap, includeHindi: Boolean): OcrResult {
        val w = source.width
        val h = source.height
        if (w < 480 || h < 480) return OcrResult("", emptyList())
        val tileW = (w * 0.58f).roundToInt().coerceAtMost(w)
        val tileH = (h * 0.58f).roundToInt().coerceAtMost(h)
        val xs = listOf(0, (w - tileW).coerceAtLeast(0))
        val ys = listOf(0, (h - tileH).coerceAtLeast(0))
        val allWords = mutableListOf<OcrWord>()
        for (ty in ys) {
            for (tx in xs) {
                val crop = Bitmap.createBitmap(source, tx, ty, tileW, tileH)
                val scale = if (max(tileW, tileH) < 1280) 1.35f else 1f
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
                        // Skip tiny fragments clipped strictly against an internal tile cut boundary
                        val clippedLeft = tx > 0 && word.box.left < 0.015f
                        val clippedRight = tx + tileW < w && word.box.right > 0.985f
                        val clippedTop = ty > 0 && word.box.top < 0.015f
                        val clippedBottom = ty + tileH < h && word.box.bottom > 0.985f
                        if (clippedLeft || clippedRight || clippedTop || clippedBottom) return@forEach

                        val gx0 = ((tx + word.box.left * tileW) / w).coerceIn(0f, 1f)
                        val gy0 = ((ty + word.box.top * tileH) / h).coerceIn(0f, 1f)
                        val gx1 = ((tx + word.box.right * tileW) / w).coerceIn(0f, 1f)
                        val gy1 = ((ty + word.box.bottom * tileH) / h).coerceIn(0f, 1f)
                        allWords.add(OcrWord(word.text, RectF(gx0, gy0, gx1, gy1), word.confidence))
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
        val devRes = runCatching { recognize(bitmap, useHindi = true) }.getOrNull()
            ?: return OcrResult(latinText, latinWords)
        val devWords = flattenWords(devRes, iw, ih)
        val devText = buildOrderedText(devRes)
        val hasDevanagari = devWords.any { w -> w.text.any { ch -> ch in '\u0900'..'\u097F' } }
        if (!hasDevanagari) {
            return if (devWords.size > latinWords.size + 2 && averageConfidence(devWords) >= averageConfidence(latinWords)) {
                OcrResult(devText, devWords)
            } else {
                OcrResult(latinText, latinWords)
            }
        }
        val mergedWords = mergeWords(latinWords, devWords)
        val combinedText = reconstructLines(mergedWords).ifBlank {
            if (latinText.isBlank()) devText else latinText
        }
        return OcrResult(combinedText, mergedWords)
    }

    private fun reconstructLines(words: List<OcrWord>): String {
        if (words.isEmpty()) return ""
        val sorted = words.sortedWith(compareBy({ it.box.centerY() }, { it.box.left }))
        val lines = mutableListOf<MutableList<OcrWord>>()
        sorted.forEach { w ->
            val h = (w.box.bottom - w.box.top).coerceAtLeast(0.008f)
            val match = lines.lastOrNull { line ->
                val refY = line.map { it.box.centerY() }.average().toFloat()
                val refH = line.map { it.box.bottom - it.box.top }.average().toFloat().coerceAtLeast(0.008f)
                abs(w.box.centerY() - refY) <= max(h, refH) * 0.58f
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
            val hitIdx = merged.indexOfFirst { existing -> boxIoU(existing.box, cand.box) > 0.42f }
            if (hitIdx < 0) {
                merged.add(cand)
            } else {
                val existing = merged[hitIdx]
                val candHasHi = cand.text.any { it in '\u0900'..'\u097F' }
                val existingHasHi = existing.text.any { it in '\u0900'..'\u097F' }
                val shouldReplace = when {
                    candHasHi && !existingHasHi && cand.confidence >= 0.55f -> true
                    !candHasHi && existingHasHi -> false
                    cand.confidence > existing.confidence + 0.06f -> true
                    abs(cand.confidence - existing.confidence) <= 0.06f && cand.text.length > existing.text.length -> true
                    else -> false
                }
                if (shouldReplace) merged[hitIdx] = cand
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
                        val conf = el.confidence.let { if (it in 0.01f..1f) it else 0.78f }
                        out.add(
                            OcrWord(
                                text = el.text,
                                box = RectF(
                                    (b.left / iw).coerceIn(0f, 1f),
                                    (b.top / ih).coerceIn(0f, 1f),
                                    (b.right / iw).coerceIn(0f, 1f),
                                    (b.bottom / ih).coerceIn(0f, 1f)
                                ),
                                confidence = conf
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
