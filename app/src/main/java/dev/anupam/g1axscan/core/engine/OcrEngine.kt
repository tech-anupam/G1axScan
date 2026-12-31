package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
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
        includeHindi: Boolean
    ): String = extractWithBoxes(imagePath, includeHindi).fullText

    suspend fun extractWithBoxes(
        imagePath: String,
        includeHindi: Boolean
    ): OcrResult = withContext(Dispatchers.Default) {
        val raw = ImageEnhancer.decodeNormalized(imagePath, 2200)
            ?: throw IllegalStateException("Cannot load page for OCR")
        val clean = ImageEnhancer.prepareForOcr(raw)
        val iw = clean.width.toFloat().coerceAtLeast(1f)
        val ih = clean.height.toFloat().coerceAtLeast(1f)
        try {
            val latinRes = recognize(clean, useHindi = false)
            val latinText = latinRes.text.orEmpty().trim()
            val latinWords = flattenWords(latinRes, iw, ih)
            if (!includeHindi) {
                return@withContext OcrResult(latinText, latinWords)
            }
            val devRes = runCatching { recognize(clean, useHindi = true) }.getOrNull()
            val devText = devRes?.text.orEmpty().trim()
            val hasHindi = devText.any { it in '\u0900'..'\u097F' }
            if (hasHindi && devRes != null) {
                val devWords = flattenWords(devRes, iw, ih).filter { w ->
                    w.text.any { ch -> ch in '\u0900'..'\u097F' }
                }
                val combinedText = if (latinText.isEmpty()) devText else {
                    val latinSet = latinText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    val hindiLines = devText.lines()
                        .map { it.trim() }
                        .filter { line -> line.isNotEmpty() && (line.any { it in '\u0900'..'\u097F' } || line !in latinSet) }
                    if (hindiLines.isEmpty()) latinText else "$latinText\n\n${hindiLines.joinToString("\n")}"
                }
                OcrResult(combinedText, latinWords + devWords)
            } else if (latinText.isNotEmpty()) {
                OcrResult(latinText, latinWords)
            } else if (devRes != null) {
                OcrResult(devText, flattenWords(devRes, iw, ih))
            } else {
                OcrResult("", emptyList())
            }
        } finally {
            clean.recycle()
            raw.recycle()
        }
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
