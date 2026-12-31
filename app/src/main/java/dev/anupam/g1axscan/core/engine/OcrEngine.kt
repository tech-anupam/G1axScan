package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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
    ): String = withContext(Dispatchers.Default) {
        val raw = ImageEnhancer.decodeNormalized(imagePath, 2200)
            ?: throw IllegalStateException("Cannot load page for OCR")
        val clean = ImageEnhancer.prepareForOcr(raw)
        try {
            val latin = recognize(clean, useHindi = false).trim()
            if (!includeHindi) return@withContext latin
            val devanagari = runCatching { recognize(clean, useHindi = true).trim() }.getOrDefault("")
            val hasHindi = devanagari.any { it in '\u0900'..'\u097F' }
            when {
                hasHindi && latin.isNotEmpty() && devanagari != latin -> {
                    val latinSet = latin.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    val hindiLines = devanagari.lines()
                        .map { it.trim() }
                        .filter { line -> line.isNotEmpty() && (line.any { it in '\u0900'..'\u097F' } || line !in latinSet) }
                    if (hindiLines.isEmpty()) latin else (latin + "\n\n" + hindiLines.joinToString("\n"))
                }
                hasHindi -> devanagari
                latin.isNotEmpty() -> latin
                else -> devanagari
            }
        } finally {
            clean.recycle()
            raw.recycle()
        }
    }

    private suspend fun recognize(bitmap: Bitmap, useHindi: Boolean): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = if (useHindi) devanagariRecognizer else latinRecognizer
        return suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result -> cont.resume(result.text.orEmpty()) }
                .addOnFailureListener { error -> cont.resumeWithException(error) }
        }
    }
}
