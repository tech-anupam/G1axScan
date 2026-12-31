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
    ): String = extractWithBoxes(imagePath, includeHindi, rotationDeg).fullText

    suspend fun extractWithBoxes(
        imagePath: String,
        includeHindi: Boolean,
        rotationDeg: Int = 0
    ): OcrResult = withContext(Dispatchers.Default) {
        val base = ImageEnhancer.decodeNormalized(imagePath, 2400)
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
            val pass1 = runPass(natural, includeHindi)
            if (pass1.words.size >= 12) {
                return@withContext pass1
            }
            softNorm = ImageEnhancer.prepareForOcr(natural)
            val pass2 = runPass(softNorm, includeHindi)
            if (pass2.words.size > pass1.words.size) pass2 else pass1
        } finally {
            softNorm?.recycle()
            natural.recycle()
        }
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
            val overlaps = merged.any { existing -> boxIoU(existing.box, cand.box) > 0.42f }
            if (!overlaps) {
                merged.add(cand)
            } else if (cand.text.any { it in '\u0900'..'\u097F' }) {
                val idx = merged.indexOfFirst { boxIoU(it.box, cand.box) > 0.42f }
                if (idx >= 0) merged[idx] = cand
            }
        }
        return merged.sortedWith(compareBy({ (it.box.top * 40f).toInt() }, { it.box.left }))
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
