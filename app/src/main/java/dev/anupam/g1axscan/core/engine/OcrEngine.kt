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
        val bitmap = ImageEnhancer.decodeNormalized(imagePath, 2000)
            ?: throw IllegalStateException("Cannot load page for OCR")
        try {
            val latin = recognize(bitmap, useHindi = false).trim()
            if (!includeHindi) return@withContext latin
            val devanagari = runCatching { recognize(bitmap, useHindi = true).trim() }.getOrDefault("")
            val hasDevanagariChars = devanagari.any { it in '\u0900'..'\u097F' }
            when {
                hasDevanagariChars && latin.isNotEmpty() && devanagari != latin -> {
                    val latinLines = latin.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    val hindiOnly = devanagari.lines()
                        .map { it.trim() }
                        .filter { line -> line.isNotEmpty() && (line.any { it in '\u0900'..'\u097F' } || line !in latinLines) }
                    if (hindiOnly.isEmpty()) latin else (latin + "\n\n" + hindiOnly.joinToString("\n"))
                }
                hasDevanagariChars -> devanagari
                latin.isNotEmpty() -> latin
                else -> devanagari
            }
        } finally {
            bitmap.recycle()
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
