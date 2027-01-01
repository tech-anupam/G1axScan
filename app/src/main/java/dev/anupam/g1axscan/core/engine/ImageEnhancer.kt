package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

import kotlin.math.sqrt

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCE("Magic"),
    PHOTO("Photo"),
    NO_SHADOW("No Shadow"),
    BOOK("Book"),
    BW("B&W"),
    INK_BLACK("Black Ink"),
    INK_BLUE("Blue Ink"),
    INK_RED("Red Ink"),
    LIGHTEN("Lighten"),
    GRAYSCALE("Gray"),
    INVERT("Invert")
}

object ImageEnhancer {

    const val DEFAULT_STRENGTH = 65

    fun decodeNormalized(path: String, maxDimension: Int = 2400): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null
        var sample = 1
        while (max(rawW, rawH) / sample > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(path, opts) ?: return null
        val rotation = readExifRotation(path)
        if (rotation == 0) return raw
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated != raw) raw.recycle()
        return rotated
    }

    suspend fun applyFilterToFile(
        sourcePath: String,
        destFile: File,
        filter: ScanFilter,
        strength: Int,
        rotationDeg: Int,
        maxDimension: Int = 2200
    ): File = withContext(Dispatchers.Default) {
        val base = decodeNormalized(sourcePath, maxDimension)
            ?: throw IllegalStateException("Cannot decode source image")
        val rotated = if (rotationDeg % 360 != 0) {
            val m = Matrix().apply { postRotate((rotationDeg % 360).toFloat()) }
            val r = Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
            if (r != base) base.recycle()
            r
        } else {
            base
        }
        val processed = applyFilter(rotated, filter, strength)
        if (processed != rotated) rotated.recycle()
        saveJpeg(processed, destFile, 92)
        processed.recycle()
        destFile
    }

    fun prepareForOcr(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.72f)
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val bi = i * 3
            val gR = (238f / bg[bi].coerceAtLeast(42f)).coerceIn(0.85f, 2.8f)
            val gG = (238f / bg[bi + 1].coerceAtLeast(42f)).coerceIn(0.85f, 2.8f)
            val gB = (238f / bg[bi + 2].coerceAtLeast(42f)).coerceIn(0.85f, 2.8f)
            val r = clampByte((((p ushr 16) and 0xFF) * gR).roundToInt())
            val g = clampByte((((p ushr 8) and 0xFF) * gG).roundToInt())
            val b = clampByte(((p and 0xFF) * gB).roundToInt())
            out[i] = Color.rgb(r, g, b)
        }
        applyNoHaloSharpen(out, w, h, 0.30f)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        return bmp
    }

    fun applyFilter(source: Bitmap, filter: ScanFilter, strength: Int): Bitmap {
        if (filter == ScanFilter.ORIGINAL) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val s = (strength.coerceIn(0, 100)) / 100f
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = IntArray(pixels.size)

        when (filter) {
            ScanFilter.ORIGINAL -> return source.copy(Bitmap.Config.ARGB_8888, true)

            ScanFilter.NO_SHADOW -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.55f, wideKernel = true)
                val mix = 0.55f + 0.45f * s
                val target = 248f
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rIn = ((p ushr 16) and 0xFF).toFloat()
                    val gIn = ((p ushr 8) and 0xFF).toFloat()
                    val bIn = (p and 0xFF).toFloat()
                    val rGain = ((target / bg[bi].coerceAtLeast(40f)) * mix + (1f - mix)).coerceIn(0.88f, 3.4f)
                    val gGain = ((target / bg[bi + 1].coerceAtLeast(40f)) * mix + (1f - mix)).coerceIn(0.88f, 3.4f)
                    val bGain = ((target / bg[bi + 2].coerceAtLeast(40f)) * mix + (1f - mix)).coerceIn(0.88f, 3.4f)
                    var rF = rIn * rGain
                    var gF = gIn * gGain
                    var bF = bIn * bGain
                    // Dampen amplified sensor chroma noise in deep lifted shadows
                    val maxGain = max(rGain, max(gGain, bGain))
                    if (maxGain > 1.85f) {
                        val lum = rF * 0.299f + gF * 0.587f + bF * 0.114f
                        val chroma = max(rF, max(gF, bF)) - min(rF, min(gF, bF))
                        if (chroma < 32f && lum > 150f) {
                            val pull = ((maxGain - 1.85f) / 1.55f).coerceIn(0f, 0.72f)
                            rF += (lum - rF) * pull
                            gF += (lum - gF) * pull
                            bF += (lum - bF) * pull
                        }
                    }
                    // Soft highlight roll-off to keep paper natural without harsh clipping
                    out[i] = Color.rgb(
                        softClipByte(rF),
                        softClipByte(gF),
                        softClipByte(bF)
                    )
                }
                suppressFlatNoise(out, w, h, threshold = 10, blend = 0.45f)
                applyNoHaloSharpen(out, w, h, 0.22f + 0.22f * s)
            }

            ScanFilter.ENHANCE -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.85f)
                val rNorm = FloatArray(pixels.size)
                val gNorm = FloatArray(pixels.size)
                val bNorm = FloatArray(pixels.size)
                val lumArr = FloatArray(pixels.size)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rN = (((p ushr 16) and 0xFF) / bg[bi].coerceAtLeast(42f)).coerceIn(0f, 1.12f)
                    val gN = (((p ushr 8) and 0xFF) / bg[bi + 1].coerceAtLeast(42f)).coerceIn(0f, 1.12f)
                    val bN = ((p and 0xFF) / bg[bi + 2].coerceAtLeast(42f)).coerceIn(0f, 1.12f)
                    rNorm[i] = rN
                    gNorm[i] = gN
                    bNorm[i] = bN
                    lumArr[i] = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1.10f)
                }
                // Robust black-point anchored levels (keeps faint ballpoint dark without crushing diagrams)
                val pBlack = samplePercentile(lumArr, 0.015f).coerceIn(0.04f, 0.50f) * (0.55f + 0.35f * s)
                val paperLo = 0.89f - 0.11f * s
                val paperHi = (paperLo + 0.09f).coerceAtMost(0.99f)
                val gamma = 1.04f + 0.56f * s
                val chromaNoiseFloor = 0.075f + 0.045f * s
                val satBoost = 1.0f + 0.42f * s

                for (i in pixels.indices) {
                    val rN = rNorm[i]
                    val gN = gNorm[i]
                    val bN = bNorm[i]
                    val lum = lumArr[i].coerceIn(0f, 1f)
                    val maxC = max(rN, max(gN, bN))
                    val minC = min(rN, min(gN, bN))
                    val chroma = maxC - minC

                    val paperFactor = if (chroma < chromaNoiseFloor) {
                        smoothstep(paperLo, paperHi, lum) * (1f - smoothstep(chromaNoiseFloor * 0.45f, chromaNoiseFloor, chroma))
                    } else 0f

                    val leveled = ((lum - pBlack) / (paperHi - pBlack).coerceAtLeast(0.32f)).coerceIn(0f, 1f)
                    val curved = leveled.pow(gamma)
                    val sCurve = curved * 0.65f + (curved * curved * (3f - 2f * curved)) * 0.35f
                    val finalLum = (sCurve * (1f - paperFactor) + paperFactor).coerceIn(0f, 1f)

                    val isRealColor = chroma > chromaNoiseFloor * 0.72f
                    val localSat = when {
                        paperFactor > 0.75f -> 0.12f
                        isRealColor -> satBoost
                        else -> (1f - 0.82f * paperFactor).coerceAtLeast(0.15f)
                    }
                    // Preserve hue relative to luminance safely
                    val scaleRatio = if (lum > 0.025f && finalLum < 0.995f) {
                        (finalLum / lum).coerceIn(0f, 1.85f)
                    } else 1f
                    val rScaled = (rN * scaleRatio).coerceIn(0f, 1f)
                    val gScaled = (gN * scaleRatio).coerceIn(0f, 1f)
                    val bScaled = (bN * scaleRatio).coerceIn(0f, 1f)
                    val rM = ((rScaled - finalLum) * localSat + finalLum).coerceIn(0f, 1f)
                    val gM = ((gScaled - finalLum) * localSat + finalLum).coerceIn(0f, 1f)
                    val bM = ((bScaled - finalLum) * localSat + finalLum).coerceIn(0f, 1f)

                    if (finalLum > 0.965f && chroma < chromaNoiseFloor) {
                        out[i] = Color.rgb(255, 255, 255)
                    } else {
                        out[i] = Color.rgb(
                            clampByte((rM * 255f).roundToInt()),
                            clampByte((gM * 255f).roundToInt()),
                            clampByte((bM * 255f).roundToInt())
                        )
                    }
                }
                suppressFlatNoise(out, w, h, threshold = 11, blend = 0.50f)
                applyNoHaloSharpen(out, w, h, 0.35f + 0.38f * s)
            }

            ScanFilter.PHOTO -> {
                // Dedicated natural color / ID card / receipt enhance:
                // 1) Conservative Gray-World white balance (keeps skin tones & card tints natural)
                // 2) Specular glare compression for laminated ID cards
                // 3) Tiled CLAHE on luminance + subtle percentile stretch
                // 4) Edge-preserving denoise + gentle crispness sharpen
                var sumR = 0.0
                var sumG = 0.0
                var sumB = 0.0
                val count = pixels.size.coerceAtLeast(1)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    sumR += (p ushr 16) and 0xFF
                    sumG += (p ushr 8) and 0xFF
                    sumB += p and 0xFF
                }
                val avgR = (sumR / count).toFloat().coerceAtLeast(1f)
                val avgG = (sumG / count).toFloat().coerceAtLeast(1f)
                val avgB = (sumB / count).toFloat().coerceAtLeast(1f)
                val avgGray = (avgR + avgG + avgB) / 3f
                val wbBlend = 0.42f + 0.25f * s
                val gainR = (1f + ((avgGray / avgR) - 1f) * wbBlend).coerceIn(0.78f, 1.28f)
                val gainG = (1f + ((avgGray / avgG) - 1f) * wbBlend).coerceIn(0.78f, 1.28f)
                val gainB = (1f + ((avgGray / avgB) - 1f) * wbBlend).coerceIn(0.78f, 1.28f)

                val lumF = FloatArray(pixels.size)
                val rBal = FloatArray(pixels.size)
                val gBal = FloatArray(pixels.size)
                val bBal = FloatArray(pixels.size)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    var r = ((p ushr 16) and 0xFF) * gainR
                    var g = ((p ushr 8) and 0xFF) * gainG
                    var b = (p and 0xFF) * gainB
                    val lum = 0.299f * r + 0.587f * g + 0.114f * b
                    val chroma = max(r, max(g, b)) - min(r, min(g, b))
                    // Soft glare shoulder for laminated plastic reflections
                    if (lum > 220f && chroma < 30f) {
                        val excess = (lum - 220f) / 35f
                        val drop = excess * (10f + 16f * s) * (1f - chroma / 30f)
                        r = (r - drop).coerceAtLeast(0f)
                        g = (g - drop).coerceAtLeast(0f)
                        b = (b - drop).coerceAtLeast(0f)
                    }
                    rBal[i] = r.coerceIn(0f, 255f)
                    gBal[i] = g.coerceIn(0f, 255f)
                    bBal[i] = b.coerceIn(0f, 255f)
                    lumF[i] = (0.299f * rBal[i] + 0.587f * gBal[i] + 0.114f * bBal[i]).coerceIn(0f, 255f)
                }

                val pLow = samplePercentile(lumF, 0.01f).coerceIn(0f, 65f)
                val pHigh = samplePercentile(lumF, 0.99f).coerceIn(185f, 255f)
                val span = (pHigh - pLow).coerceAtLeast(80f)
                val stretchedLum = IntArray(pixels.size) { i ->
                    clampByte((((lumF[i] - pLow) * 255f / span)).roundToInt())
                }
                val claheLum = applyTiledClahe(stretchedLum, w, h, tilesX = 8, tilesY = 8, clipLimit = 1.9f + 1.1f * s)
                val claheMix = 0.32f + 0.32f * s

                for (i in pixels.indices) {
                    val origLum = lumF[i].coerceAtLeast(1f)
                    val targetLum = stretchedLum[i] * (1f - claheMix) + claheLum[i] * claheMix
                    val ratio = (targetLum / origLum).coerceIn(0.65f, 1.55f)
                    val r = (rBal[i] * ratio)
                    val g = (gBal[i] * ratio)
                    val b = (bBal[i] * ratio)
                    // Subtle vibrance boost on colorful card elements / stamps
                    val lumN = 0.299f * r + 0.587f * g + 0.114f * b
                    val vib = 1.0f + 0.14f * s
                    out[i] = Color.rgb(
                        clampByte(((r - lumN) * vib + lumN).roundToInt()),
                        clampByte(((g - lumN) * vib + lumN).roundToInt()),
                        clampByte(((b - lumN) * vib + lumN).roundToInt())
                    )
                }
                suppressFlatNoise(out, w, h, threshold = 8, blend = 0.35f)
                applyNoHaloSharpen(out, w, h, 0.22f + 0.28f * s)
            }

            ScanFilter.BOOK -> {
                // Book page enhance: strong wide-kernel gutter-shadow removal + bleed-through ghost suppression
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.68f, wideKernel = true)
                val bleedStart = 0.80f - 0.10f * s
                val bleedEnd = (bleedStart + 0.11f).coerceAtMost(0.97f)
                val gamma = 1.08f + 0.42f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rN = (((p ushr 16) and 0xFF) / bg[bi].coerceAtLeast(40f)).coerceIn(0f, 1.08f)
                    val gN = (((p ushr 8) and 0xFF) / bg[bi + 1].coerceAtLeast(40f)).coerceIn(0f, 1.08f)
                    val bN = ((p and 0xFF) / bg[bi + 2].coerceAtLeast(40f)).coerceIn(0f, 1.08f)
                    val lum = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1f)
                    val chroma = max(rN, max(gN, bN)) - min(rN, min(gN, bN))
                    // Reverse-side bleed-through is faint, low-chroma gray in upper midtones
                    val bleedFade = if (chroma < 0.11f) smoothstep(bleedStart, bleedEnd, lum) else 0f
                    val inkLum = lum.pow(gamma)
                    val finalLum = (inkLum * (1f - bleedFade) + bleedFade).coerceIn(0f, 1f)
                    val ratio = if (lum > 0.02f) (finalLum / lum).coerceIn(0f, 1.6f) else 1f
                    val rM = ((rN * ratio - finalLum) * (1f - 0.72f * bleedFade) + finalLum).coerceIn(0f, 1f)
                    val gM = ((gN * ratio - finalLum) * (1f - 0.72f * bleedFade) + finalLum).coerceIn(0f, 1f)
                    val bM = ((bN * ratio - finalLum) * (1f - 0.72f * bleedFade) + finalLum).coerceIn(0f, 1f)
                    out[i] = Color.rgb(
                        clampByte((rM * 255f).roundToInt()),
                        clampByte((gM * 255f).roundToInt()),
                        clampByte((bM * 255f).roundToInt())
                    )
                }
                suppressFlatNoise(out, w, h, threshold = 11, blend = 0.48f)
                applyNoHaloSharpen(out, w, h, 0.34f + 0.32f * s)
            }

            ScanFilter.BW -> {
                // Background-normalized Wolf-Jolion adaptive binarization (beats Sauvola on shadowed
                // smartphone photos of ballpoint ink: suppresses paper specks and prevents stroke bloat).
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.0f)
                val gray = IntArray(pixels.size)
                var globalMin = 255
                val hist = IntArray(256)
                for (i in pixels.indices) {
                    val bgVal = bg[i * 3].coerceAtLeast(38f)
                    val g = clampByte(((luma(pixels[i]).toFloat() / bgVal) * 246f).roundToInt())
                    gray[i] = g
                    hist[g]++
                }
                // Robust global minimum (0.5th percentile avoids single dead-black speck skewing M_min)
                val minTarget = max(1, (pixels.size * 0.005f).roundToInt())
                var seen = 0
                for (b in 0..255) {
                    seen += hist[b]
                    if (seen >= minTarget) {
                        globalMin = b
                        break
                    }
                }
                // Light 3x3 cross smooth on flat noise before integral-image thresholding
                val smoothGray = gray.copyOf()
                for (y in 1 until h - 1) {
                    val row = y * w
                    for (x in 1 until w - 1) {
                        val c = gray[row + x]
                        val avg = (gray[row + x - 1] + gray[row + x + 1] + gray[row - w + x] + gray[row + w + x] + c * 2) / 6
                        if (abs(c - avg) < 12) smoothGray[row + x] = avg
                    }
                }
                val stride = w + 1
                val ii = DoubleArray(stride * (h + 1))
                val ii2 = DoubleArray(stride * (h + 1))
                for (y in 0 until h) {
                    var rowSum = 0.0
                    var rowSum2 = 0.0
                    val gOff = y * w
                    val cOff = (y + 1) * stride
                    val pOff = y * stride
                    for (x in 0 until w) {
                        val v = smoothGray[gOff + x].toDouble()
                        rowSum += v
                        rowSum2 += v * v
                        ii[cOff + x + 1] = ii[pOff + x + 1] + rowSum
                        ii2[cOff + x + 1] = ii2[pOff + x + 1] + rowSum2
                    }
                }
                val halfWin = max(12, min(w, h) / 42).coerceAtMost(40)
                // First pass (sampled) estimates R = robust max local std-dev across the page
                var maxStd = 36.0
                val sampleStep = max(2, min(w, h) / 140)
                var sy = 0
                while (sy < h) {
                    val y0 = max(0, sy - halfWin)
                    val y1 = min(h, sy + halfWin + 1)
                    val o0 = y0 * stride
                    val o1 = y1 * stride
                    var sx = 0
                    while (sx < w) {
                        val x0 = max(0, sx - halfWin)
                        val x1 = min(w, sx + halfWin + 1)
                        val count = ((x1 - x0) * (y1 - y0)).toDouble()
                        val sum = ii[o1 + x1] - ii[o0 + x1] - ii[o1 + x0] + ii[o0 + x0]
                        val sum2 = ii2[o1 + x1] - ii2[o0 + x1] - ii2[o1 + x0] + ii2[o0 + x0]
                        val mean = sum / count
                        val variance = (sum2 / count) - mean * mean
                        val std = sqrt(if (variance > 0.0) variance else 0.0)
                        if (std > maxStd) maxStd = std
                        sx += sampleStep
                    }
                    sy += sampleStep
                }
                val rMax = maxStd.coerceIn(36.0, 128.0)
                val alpha = 0.22 + 0.26 * s
                val mMin = globalMin.toDouble().coerceIn(0.0, 120.0)
                val softBand = 7.5
                val bin = IntArray(pixels.size)
                for (y in 0 until h) {
                    val y0 = max(0, y - halfWin)
                    val y1 = min(h, y + halfWin + 1)
                    val o0 = y0 * stride
                    val o1 = y1 * stride
                    val rowOff = y * w
                    for (x in 0 until w) {
                        val x0 = max(0, x - halfWin)
                        val x1 = min(w, x + halfWin + 1)
                        val count = ((x1 - x0) * (y1 - y0)).toDouble()
                        val sum = ii[o1 + x1] - ii[o0 + x1] - ii[o1 + x0] + ii[o0 + x0]
                        val sum2 = ii2[o1 + x1] - ii2[o0 + x1] - ii2[o1 + x0] + ii2[o0 + x0]
                        val mean = sum / count
                        val variance = (sum2 / count) - mean * mean
                        val std = sqrt(if (variance > 0.0) variance else 0.0)
                        val gVal = smoothGray[rowOff + x].toDouble()
                        // Flat paper safeguard keeps blank margins & ruled regions completely speck-free
                        if (std < 5.0 && gVal > mean - 11.0) {
                            bin[rowOff + x] = 255
                            continue
                        }
                        // Wolf-Jolion: T = (1 - a)*m + a*M_min + a*(s/R)*(m - M_min)
                        val thresh = (1.0 - alpha) * mean + alpha * mMin + alpha * (std / rMax) * (mean - mMin)
                        bin[rowOff + x] = when {
                            gVal >= thresh + softBand -> 255
                            gVal <= thresh - softBand -> 12
                            else -> {
                                val t = (gVal - (thresh - softBand)) / (softBand * 2.0)
                                clampByte((t * 243.0 + 12.0).roundToInt())
                            }
                        }
                    }
                }
                // Remove isolated 1-pixel dust specks
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        var v = bin[row + x]
                        if (v < 110 && x in 1 until w - 1 && y in 1 until h - 1) {
                            var darkNeighbors = 0
                            for (ky in -1..1) {
                                for (kx in -1..1) {
                                    if (kx == 0 && ky == 0) continue
                                    if (bin[(y + ky) * w + (x + kx)] < 150) darkNeighbors++
                                }
                            }
                            if (darkNeighbors <= 1) v = 255
                        }
                        out[row + x] = Color.rgb(v, v, v)
                    }
                }
            }

            ScanFilter.INK_BLACK -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.65f)
                val whiteStart = 0.84f - 0.14f * s
                val whiteEnd = (whiteStart + 0.11f).coerceAtMost(0.98f)
                val gamma = 1.25f + 0.75f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rN = (((p ushr 16) and 0xFF) / bg[bi].coerceAtLeast(42f)).coerceIn(0f, 1.06f)
                    val gN = (((p ushr 8) and 0xFF) / bg[bi + 1].coerceAtLeast(42f)).coerceIn(0f, 1.06f)
                    val bN = ((p and 0xFF) / bg[bi + 2].coerceAtLeast(42f)).coerceIn(0f, 1.06f)
                    val lum = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1f)
                    val wb = smoothstep(whiteStart, whiteEnd, lum)
                    val ink = (lum / whiteStart.coerceAtLeast(0.30f)).coerceIn(0f, 1f).pow(gamma)
                    val v = clampByte(((ink * (1f - wb) + wb) * 255f).roundToInt())
                    out[i] = Color.rgb(v, v, v)
                }
                applyNoHaloSharpen(out, w, h, 0.42f + 0.30f * s)
            }

            ScanFilter.INK_BLUE -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.80f)
                val whiteStart = 0.85f - 0.12f * s
                val whiteEnd = (whiteStart + 0.11f).coerceAtMost(0.98f)
                val blueGate = 0.08f - 0.025f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rN = (((p ushr 16) and 0xFF) / bg[bi].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val gN = (((p ushr 8) and 0xFF) / bg[bi + 1].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val bN = ((p and 0xFF) / bg[bi + 2].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val lum = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1f)
                    val blueExcess = (bN - max(rN, gN * 0.96f)).coerceAtLeast(0f)
                    val blueMix = smoothstep(blueGate, blueGate + 0.08f, blueExcess)
                    val wb = smoothstep(whiteStart, whiteEnd, lum)
                    // Keep neutral black text crisp & dark (not faded gray!)
                    val neutralInk = lum.pow(1.22f + 0.45f * s)
                    val grayV = (neutralInk * (1f - wb) + wb) * 255f
                    if (blueMix <= 0.01f) {
                        val v = clampByte(grayV.roundToInt())
                        out[i] = Color.rgb(v, v, v)
                    } else {
                        val inkStrength = ((blueExcess * 2.1f) + (1f - lum) * 0.65f).coerceIn(0.28f, 1f)
                        val rBlue = (1f - inkStrength) * 26f
                        val gBlue = (1f - inkStrength) * 74f + 22f
                        val bBlue = 158f + (1f - inkStrength) * 82f
                        out[i] = Color.rgb(
                            clampByte((grayV * (1f - blueMix) + rBlue * blueMix).roundToInt()),
                            clampByte((grayV * (1f - blueMix) + gBlue * blueMix).roundToInt()),
                            clampByte((grayV * (1f - blueMix) + bBlue * blueMix).roundToInt())
                        )
                    }
                }
                applyNoHaloSharpen(out, w, h, 0.36f + 0.28f * s)
            }

            ScanFilter.INK_RED -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.80f)
                val whiteStart = 0.85f - 0.12f * s
                val whiteEnd = (whiteStart + 0.11f).coerceAtMost(0.98f)
                val redGate = 0.09f - 0.025f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rN = (((p ushr 16) and 0xFF) / bg[bi].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val gN = (((p ushr 8) and 0xFF) / bg[bi + 1].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val bN = ((p and 0xFF) / bg[bi + 2].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val lum = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1f)
                    val redExcess = (rN - max(gN, bN)).coerceAtLeast(0f)
                    val redMix = smoothstep(redGate, redGate + 0.08f, redExcess)
                    val wb = smoothstep(whiteStart, whiteEnd, lum)
                    val neutralInk = lum.pow(1.22f + 0.45f * s)
                    val grayV = (neutralInk * (1f - wb) + wb) * 255f
                    if (redMix <= 0.01f) {
                        val v = clampByte(grayV.roundToInt())
                        out[i] = Color.rgb(v, v, v)
                    } else {
                        val inkStrength = ((redExcess * 2.1f) + (1f - lum) * 0.60f).coerceIn(0.28f, 1f)
                        val rRed = 168f + (1f - inkStrength) * 68f
                        val gRed = (1f - inkStrength) * 38f
                        val bRed = (1f - inkStrength) * 38f
                        out[i] = Color.rgb(
                            clampByte((grayV * (1f - redMix) + rRed * redMix).roundToInt()),
                            clampByte((grayV * (1f - redMix) + gRed * redMix).roundToInt()),
                            clampByte((grayV * (1f - redMix) + bRed * redMix).roundToInt())
                        )
                    }
                }
                applyNoHaloSharpen(out, w, h, 0.36f + 0.28f * s)
            }

            ScanFilter.GRAYSCALE -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.70f)
                val normArr = FloatArray(pixels.size)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rN = (((p ushr 16) and 0xFF) / bg[bi].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val gN = (((p ushr 8) and 0xFF) / bg[bi + 1].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    val bN = ((p and 0xFF) / bg[bi + 2].coerceAtLeast(42f)).coerceIn(0f, 1.08f)
                    normArr[i] = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1f)
                }
                val pBlack = samplePercentile(normArr, 0.015f).coerceIn(0.03f, 0.45f) * (0.45f + 0.40f * s)
                val wStart = 0.86f - 0.12f * s
                val wEnd = (wStart + 0.12f).coerceAtMost(0.98f)
                for (i in pixels.indices) {
                    val norm = normArr[i]
                    val whiteBlend = smoothstep(wStart, wEnd, norm)
                    val stretched = ((norm - pBlack) / (wEnd - pBlack).coerceAtLeast(0.35f)).coerceIn(0f, 1f)
                    val finalV = (stretched.pow(1.06f + 0.28f * s) * (1f - whiteBlend) + whiteBlend).coerceIn(0f, 1f)
                    val v = clampByte((finalV * 255f).roundToInt())
                    out[i] = Color.rgb(v, v, v)
                }
                suppressFlatNoise(out, w, h, threshold = 9, blend = 0.40f)
                applyNoHaloSharpen(out, w, h, 0.30f + 0.24f * s)
            }

            ScanFilter.LIGHTEN -> {
                // Brighten paper cleanly while keeping ink dark-point anchored (no washed-out text!)
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.60f)
                val liftMix = 0.45f + 0.40f * s
                val gamma = 0.90f - 0.18f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bi = i * 3
                    val rRaw = ((p ushr 16) and 0xFF) / 255f
                    val gRaw = ((p ushr 8) and 0xFF) / 255f
                    val bRaw = (p and 0xFF) / 255f
                    val rBg = (bg[bi] / 255f).coerceAtLeast(0.18f)
                    val gBg = (bg[bi + 1] / 255f).coerceAtLeast(0.18f)
                    val bBg = (bg[bi + 2] / 255f).coerceAtLeast(0.18f)
                    val rLift = (rRaw / rBg).coerceIn(0f, 1.04f) * liftMix + rRaw * (1f - liftMix)
                    val gLift = (gRaw / gBg).coerceIn(0f, 1.04f) * liftMix + gRaw * (1f - liftMix)
                    val bLift = (bRaw / bBg).coerceIn(0f, 1.04f) * liftMix + bRaw * (1f - liftMix)
                    val lum = (0.299f * rLift + 0.587f * gLift + 0.114f * bLift).coerceIn(0f, 1f)
                    // Only apply gamma lift above deep shadows so ink stays rich and readable
                    val darkProtect = smoothstep(0.12f, 0.48f, lum)
                    val gEff = 1f - (1f - gamma) * darkProtect
                    out[i] = Color.rgb(
                        clampByte((rLift.coerceIn(0f, 1f).pow(gEff) * 255f).roundToInt()),
                        clampByte((gLift.coerceIn(0f, 1f).pow(gEff) * 255f).roundToInt()),
                        clampByte((bLift.coerceIn(0f, 1f).pow(gEff) * 255f).roundToInt())
                    )
                }
            }

            ScanFilter.INVERT -> {
                val bg = estimatePaperSurfaceRgb(pixels, w, h, chromaWeight = 0.0f)
                for (i in pixels.indices) {
                    val bgVal = bg[i * 3].coerceAtLeast(42f)
                    val norm = (luma(pixels[i]).toFloat() / bgVal).coerceIn(0f, 1f)
                    val inv = clampByte(((1f - norm) * 255f).roundToInt())
                    val tint = if (inv > 205) 246 else if (inv < 32) 14 else inv
                    out[i] = Color.rgb(tint, tint, tint)
                }
            }
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(out, 0, w, 0, 0, w, h)
        return bitmap
    }

    suspend fun warpPerspective(
        sourcePath: String,
        destFile: File,
        normalizedCorners: List<PointF>,
        rotationDeg: Int = 0,
        fitA4: Boolean = false
    ): File = withContext(Dispatchers.Default) {
        require(normalizedCorners.size == 4)
        val base = decodeNormalized(sourcePath, 2600)
            ?: throw IllegalStateException("Cannot decode image for crop")
        val rotated = if (rotationDeg % 360 != 0) {
            val m = Matrix().apply { postRotate((rotationDeg % 360).toFloat()) }
            val r = Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
            if (r != base) base.recycle()
            r
        } else {
            base
        }
        val w = rotated.width.toFloat()
        val h = rotated.height.toFloat()
        val tl = PointF(normalizedCorners[0].x * w, normalizedCorners[0].y * h)
        val tr = PointF(normalizedCorners[1].x * w, normalizedCorners[1].y * h)
        val br = PointF(normalizedCorners[2].x * w, normalizedCorners[2].y * h)
        val bl = PointF(normalizedCorners[3].x * w, normalizedCorners[3].y * h)

        val estW = max(hypot(tr.x - tl.x, tr.y - tl.y), hypot(br.x - bl.x, br.y - bl.y)).roundToInt().coerceIn(240, 2480)
        val estH = max(hypot(bl.x - tl.x, bl.y - tl.y), hypot(br.x - tr.x, br.y - tr.y)).roundToInt().coerceIn(240, 3508)

        val src = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
        val dst = floatArrayOf(0f, 0f, estW.toFloat(), 0f, estW.toFloat(), estH.toFloat(), 0f, estH.toFloat())
        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(src, 0, dst, 0, 4)

        val warped = Bitmap.createBitmap(estW, estH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(warped)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (ok) {
            canvas.drawBitmap(rotated, matrix, paint)
        } else {
            canvas.drawBitmap(rotated, null, RectF(0f, 0f, estW.toFloat(), estH.toFloat()), paint)
        }
        rotated.recycle()
        val finalBmp = if (fitA4) {
            val isLandscape = estW > estH
            val targetW = if (isLandscape) 2480 else 1754
            val targetH = if (isLandscape) 1754 else 2480
            val a4 = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val c = Canvas(a4)
            c.drawColor(Color.WHITE)
            val s = min(targetW.toFloat() / estW, targetH.toFloat() / estH)
            val dw = estW * s
            val dh = estH * s
            val dx = (targetW - dw) / 2f
            val dy = (targetH - dh) / 2f
            c.drawBitmap(warped, null, RectF(dx, dy, dx + dw, dy + dh), paint)
            warped.recycle()
            a4
        } else {
            warped
        }
        saveJpeg(finalBmp, destFile, 95)
        finalBmp.recycle()
        destFile
    }

    suspend fun composeIdCard(
        frontPath: String,
        backPath: String,
        destFile: File,
        sideBySide: Boolean
    ): File = withContext(Dispatchers.Default) {
        val rawFront = decodeNormalized(frontPath, 2000) ?: throw IllegalStateException("Missing front image")
        val rawBack = decodeNormalized(backPath, 2000) ?: throw IllegalStateException("Missing back image")
        val front = centerCropToAspect(rawFront, 1.586f)
        val back = centerCropToAspect(rawBack, 1.586f)
        if (front != rawFront) rawFront.recycle()
        if (back != rawBack) rawBack.recycle()

        val pageW = 1654
        val pageH = 2339
        val out = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 185, 182)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(70, 70, 68)
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }

        if (sideBySide) {
            val margin = 72f
            val gap = 48f
            val cardW = (pageW - margin * 2 - gap) / 2f
            val cardH = cardW / 1.586f
            val topY = (pageH - cardH) / 2f
            drawCardFill(canvas, front, margin, topY, cardW, cardH, paint, borderPaint)
            canvas.drawText("FRONT", margin + cardW / 2f, topY + cardH + 46f, labelPaint)
            drawCardFill(canvas, back, margin + cardW + gap, topY, cardW, cardH, paint, borderPaint)
            canvas.drawText("BACK", margin + cardW + gap + cardW / 2f, topY + cardH + 46f, labelPaint)
        } else {
            val cardW = 1040f
            val cardH = cardW / 1.586f
            val leftX = (pageW - cardW) / 2f
            val totalH = cardH * 2f + 160f
            val startY = (pageH - totalH) / 2f
            drawCardFill(canvas, front, leftX, startY, cardW, cardH, paint, borderPaint)
            canvas.drawText("FRONT", pageW / 2f, startY + cardH + 48f, labelPaint)
            val secondY = startY + cardH + 112f
            drawCardFill(canvas, back, leftX, secondY, cardW, cardH, paint, borderPaint)
            canvas.drawText("BACK", pageW / 2f, secondY + cardH + 48f, labelPaint)
        }

        front.recycle()
        back.recycle()
        saveJpeg(out, destFile, 95)
        out.recycle()
        destFile
    }

    private fun centerCropToAspect(source: Bitmap, targetAspect: Float): Bitmap {
        val w = source.width.toFloat()
        val h = source.height.toFloat()
        val curAspect = w / h
        return if (curAspect > targetAspect) {
            val cropW = (h * targetAspect).roundToInt().coerceIn(1, source.width)
            val x = ((source.width - cropW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, x, 0, cropW, source.height)
        } else {
            val cropH = (w / targetAspect).roundToInt().coerceIn(1, source.height)
            val y = ((source.height - cropH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, 0, y, source.width, cropH)
        }
    }

    private fun drawCardFill(
        canvas: Canvas,
        bmp: Bitmap,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        paint: Paint,
        borderPaint: Paint
    ) {
        val rect = RectF(x, y, x + w, y + h)
        val clip = android.graphics.Path().apply {
            addRoundRect(rect, 18f, 18f, android.graphics.Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawBitmap(bmp, null, rect, paint)
        canvas.restore()
        canvas.drawRoundRect(rect, 18f, 18f, borderPaint)
    }

    suspend fun splitBookSpread(
        sourcePath: String,
        leftOut: File,
        rightOut: File,
        splitRatio: Float = 0.5f
    ): Pair<File, File> = withContext(Dispatchers.Default) {
        val full = decodeNormalized(sourcePath, 2600) ?: throw IllegalStateException("Cannot decode spread")
        val splitX = (full.width * splitRatio.coerceIn(0.35f, 0.65f)).roundToInt()
        val leftBmp = Bitmap.createBitmap(full, 0, 0, splitX, full.height)
        val rightBmp = Bitmap.createBitmap(full, splitX, 0, full.width - splitX, full.height)
        full.recycle()
        saveJpeg(leftBmp, leftOut, 92)
        saveJpeg(rightBmp, rightOut, 92)
        leftBmp.recycle()
        rightBmp.recycle()
        leftOut to rightOut
    }

    suspend fun stampWatermark(
        sourcePath: String,
        destFile: File,
        text: String,
        alphaPercent: Int,
        watermarkImagePath: String? = null,
        scalePercent: Int = 35,
        layoutMode: String = "TILE"
    ): File = withContext(Dispatchers.Default) {
        val base = decodeNormalized(sourcePath, 2200) ?: throw IllegalStateException("Cannot decode page")
        val copy = base.copy(Bitmap.Config.ARGB_8888, true)
        base.recycle()
        val canvas = Canvas(copy)
        val alphaVal = ((alphaPercent.coerceIn(8, 90) / 100f) * 255).roundToInt()

        val imgBmp = watermarkImagePath?.let { decodeNormalized(it, 800) }
        if (imgBmp != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphaVal
            }
            val frac = (scalePercent.coerceIn(12, 85) / 100f)
            val tw = (min(copy.width, copy.height) * frac).roundToInt().coerceAtLeast(80)
            val th = (tw * (imgBmp.height.toFloat() / imgBmp.width.coerceAtLeast(1))).roundToInt().coerceAtLeast(40)
            val stamp = Bitmap.createScaledBitmap(imgBmp, tw, th, true)
            imgBmp.recycle()
            when (layoutMode) {
                "CENTER" -> {
                    canvas.drawBitmap(stamp, (copy.width - tw) / 2f, (copy.height - th) / 2f, paint)
                }
                "CORNER" -> {
                    val m = copy.width * 0.05f
                    canvas.drawBitmap(stamp, copy.width - tw - m, copy.height - th - m, paint)
                }
                else -> {
                    canvas.save()
                    canvas.rotate(-25f, copy.width / 2f, copy.height / 2f)
                    val sx = (tw * 1.45f).coerceAtLeast(220f)
                    val sy = (th * 1.85f).coerceAtLeast(200f)
                    var y = -copy.height * 0.4f
                    while (y < copy.height * 1.4f) {
                        var x = -copy.width * 0.4f
                        while (x < copy.width * 1.4f) {
                            canvas.drawBitmap(stamp, x, y, paint)
                            x += sx
                        }
                        y += sy
                    }
                    canvas.restore()
                }
            }
            stamp.recycle()
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(40, 40, 40)
                alpha = alphaVal
                textSize = (min(copy.width, copy.height) * (0.04f + 0.06f * (scalePercent / 100f))).coerceAtLeast(28f)
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            val clean = text.trim()
            when (layoutMode) {
                "CENTER" -> {
                    canvas.drawText(clean, copy.width / 2f, copy.height / 2f, paint)
                }
                "CORNER" -> {
                    paint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(clean, copy.width - copy.width * 0.05f, copy.height - copy.height * 0.05f, paint)
                }
                else -> {
                    canvas.save()
                    canvas.rotate(-30f, copy.width / 2f, copy.height / 2f)
                    val stepY = copy.height / 3f
                    for (row in -1..4) {
                        canvas.drawText(clean, copy.width / 2f, row * stepY, paint)
                    }
                    canvas.restore()
                }
            }
        }
        saveJpeg(copy, destFile, 93)
        copy.recycle()
        destFile
    }

    suspend fun stampSignature(
        sourcePath: String,
        destFile: File,
        signatureBitmap: Bitmap,
        dateLabel: String?,
        centerXFrac: Float = 0.75f,
        centerYFrac: Float = 0.85f,
        widthFrac: Float = 0.34f,
        rotationDeg: Float = 0f
    ): File = withContext(Dispatchers.Default) {
        val base = decodeNormalized(sourcePath, 2200) ?: throw IllegalStateException("Cannot decode page")
        val copy = base.copy(Bitmap.Config.ARGB_8888, true)
        base.recycle()
        val canvas = Canvas(copy)
        val targetW = (copy.width * widthFrac.coerceIn(0.12f, 0.85f)).roundToInt().coerceAtLeast(100)
        val ratio = signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1)
        val targetH = (targetW * ratio).roundToInt().coerceAtLeast(40)
        val scaled = Bitmap.createScaledBitmap(signatureBitmap, targetW, targetH, true)
        val cx = (copy.width * centerXFrac.coerceIn(0.05f, 0.95f))
        val cy = (copy.height * centerYFrac.coerceIn(0.05f, 0.95f))
        canvas.save()
        canvas.rotate(rotationDeg, cx, cy)
        val left = cx - targetW / 2f
        val top = cy - targetH / 2f
        canvas.drawBitmap(scaled, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (!dateLabel.isNullOrBlank()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 30, 30)
                textSize = (copy.width * 0.024f).coerceAtLeast(22f)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(dateLabel, cx, top + targetH + dp.textSize * 1.35f, dp)
        }
        canvas.restore()
        scaled.recycle()
        saveJpeg(copy, destFile, 93)
        copy.recycle()
        destFile
    }

    fun detectDocumentBounds(source: Bitmap): List<PointF> {
        val w = source.width
        val h = source.height
        val ds = max(2, min(w, h) / 140)
        val cols = max(12, w / ds)
        val rows = max(12, h / ds)
        val lum = FloatArray(rows * cols)
        for (y in 0 until rows) {
            val sy = min(h - 1, y * ds)
            val off = y * cols
            for (x in 0 until cols) {
                val sx = min(w - 1, x * ds)
                lum[off + x] = luma(source.getPixel(sx, sy)).toFloat()
            }
        }
        val sorted = lum.copyOf().also { it.sort() }
        val p75 = sorted[(sorted.size * 0.72f).toInt().coerceIn(0, sorted.lastIndex)]
        val paperThresh = max(85f, p75 * 0.60f).coerceAtMost(180f)

        val topPts = mutableListOf<PointF>()
        val botPts = mutableListOf<PointF>()
        val leftPts = mutableListOf<PointF>()
        val rightPts = mutableListOf<PointF>()

        val samples = 18
        for (i in 2 until samples - 2) {
            val frac = i.toFloat() / (samples - 1)
            val x = (frac * (cols - 1)).roundToInt().coerceIn(0, cols - 1)
            for (y in 0 until rows / 2) {
                if (lum[y * cols + x] >= paperThresh) {
                    topPts.add(PointF(x.toFloat() / cols, y.toFloat() / rows))
                    break
                }
            }
            for (y in rows - 1 downTo rows / 2) {
                if (lum[y * cols + x] >= paperThresh) {
                    botPts.add(PointF(x.toFloat() / cols, (y + 1).toFloat() / rows))
                    break
                }
            }
            val y = (frac * (rows - 1)).roundToInt().coerceIn(0, rows - 1)
            for (x2 in 0 until cols / 2) {
                if (lum[y * cols + x2] >= paperThresh) {
                    leftPts.add(PointF(x2.toFloat() / cols, y.toFloat() / rows))
                    break
                }
            }
            for (x2 in cols - 1 downTo cols / 2) {
                if (lum[y * cols + x2] >= paperThresh) {
                    rightPts.add(PointF((x2 + 1).toFloat() / cols, y.toFloat() / rows))
                    break
                }
            }
        }
        if (topPts.size < 5 || botPts.size < 5 || leftPts.size < 5 || rightPts.size < 5) {
            return fullQuad()
        }
        val topLine = fitHorizontalLine(topPts, pickMin = true)
        val botLine = fitHorizontalLine(botPts, pickMin = false)
        val leftLine = fitVerticalLine(leftPts, pickMin = true)
        val rightLine = fitVerticalLine(rightPts, pickMin = false)

        val tl = intersect(topLine, leftLine)
        val tr = intersect(topLine, rightLine)
        val br = intersect(botLine, rightLine)
        val bl = intersect(botLine, leftLine)

        val quad = listOf(tl, tr, br, bl).map {
            PointF(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f))
        }
        val spanW = min(quad[1].x - quad[0].x, quad[2].x - quad[3].x)
        val spanH = min(quad[3].y - quad[0].y, quad[2].y - quad[1].y)
        if (spanW < 0.35f || spanH < 0.35f) return fullQuad()
        return quad
    }

    private data class Line2D(val a: Float, val b: Float, val c: Float)

    private fun fitHorizontalLine(pts: List<PointF>, pickMin: Boolean): Line2D {
        val sortedY = pts.map { it.y }.sorted()
        val medY = sortedY[sortedY.size / 2]
        val inliers = pts.filter { abs(it.y - medY) < 0.08f }.ifEmpty { pts }
        if (inliers.size < 2) {
            val y = if (pickMin) inliers.minOf { it.y } else inliers.maxOf { it.y }
            return Line2D(0f, 1f, -y)
        }
        val mx = inliers.map { it.x }.average().toFloat()
        val my = inliers.map { it.y }.average().toFloat()
        var num = 0f
        var den = 0f
        inliers.forEach { p ->
            val dx = p.x - mx
            num += dx * (p.y - my)
            den += dx * dx
        }
        val m = if (den > 1e-5f) (num / den).coerceIn(-0.45f, 0.45f) else 0f
        val b = my - m * mx
        return Line2D(m, -1f, b)
    }

    private fun fitVerticalLine(pts: List<PointF>, pickMin: Boolean): Line2D {
        val sortedX = pts.map { it.x }.sorted()
        val medX = sortedX[sortedX.size / 2]
        val inliers = pts.filter { abs(it.x - medX) < 0.08f }.ifEmpty { pts }
        if (inliers.size < 2) {
            val x = if (pickMin) inliers.minOf { it.x } else inliers.maxOf { it.x }
            return Line2D(1f, 0f, -x)
        }
        val mx = inliers.map { it.x }.average().toFloat()
        val my = inliers.map { it.y }.average().toFloat()
        var num = 0f
        var den = 0f
        inliers.forEach { p ->
            val dy = p.y - my
            num += dy * (p.x - mx)
            den += dy * dy
        }
        val m = if (den > 1e-5f) (num / den).coerceIn(-0.45f, 0.45f) else 0f
        val b = mx - m * my
        return Line2D(-1f, m, b)
    }

    private fun intersect(l1: Line2D, l2: Line2D): PointF {
        val det = l1.a * l2.b - l2.a * l1.b
        if (abs(det) < 1e-6f) return PointF(0f, 0f)
        val x = (l1.b * l2.c - l2.b * l1.c) / det
        val y = (l2.a * l1.c - l1.a * l2.c) / det
        return PointF(x, y)
    }

    private fun fullQuad(): List<PointF> = listOf(
        PointF(0f, 0f),
        PointF(1f, 0f),
        PointF(1f, 1f),
        PointF(0f, 1f)
    )

    fun saveJpeg(bitmap: Bitmap, dest: File, quality: Int) {
        dest.parentFile?.mkdirs()
        dest.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(25, 100), out)
        }
    }

    private fun drawCardFitted(
        canvas: Canvas,
        bmp: Bitmap,
        x: Float,
        y: Float,
        maxW: Float,
        maxH: Float,
        paint: Paint,
        borderPaint: Paint
    ) {
        val scale = min(maxW / bmp.width, maxH / bmp.height)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val dx = x + (maxW - drawW) / 2f
        val dy = y + (maxH - drawH) / 2f
        val rect = RectF(dx, dy, dx + drawW, dy + drawH)
        canvas.drawBitmap(bmp, null, rect, paint)
        canvas.drawRoundRect(rect, 12f, 12f, borderPaint)
    }

    private fun estimatePaperSurfaceRgb(
        pixels: IntArray,
        w: Int,
        h: Int,
        chromaWeight: Float,
        wideKernel: Boolean = false
    ): FloatArray {
        val targetSide = if (wideKernel) 144 else 160
        val ds = max(1, min(w, h) / targetSide)
        val sw = max(6, (w + ds - 1) / ds)
        val sh = max(6, (h + ds - 1) / ds)
        val smallR = FloatArray(sw * sh)
        val smallG = FloatArray(sw * sh)
        val smallB = FloatArray(sw * sh)

        // Block-percentile downsampling (inspired by Bako et al., ACCV / Google Research):
        // takes the 85th percentile per block so foreground ink never pulls the local paper color down
        // AND isolated bright glints don't spike it up (handles sharp hand/phone shadow edges far better).
        val sampleBufR = FloatArray(ds * ds + 4)
        val sampleBufG = FloatArray(ds * ds + 4)
        val sampleBufB = FloatArray(ds * ds + 4)
        for (sy in 0 until sh) {
            val yStart = sy * ds
            val yEnd = min(h, yStart + ds)
            for (sx in 0 until sw) {
                val xStart = sx * ds
                val xEnd = min(w, xStart + ds)
                var cnt = 0
                val yStep = if (yEnd - yStart > 6) 2 else 1
                val xStep = if (xEnd - xStart > 6) 2 else 1
                var y = yStart
                while (y < yEnd) {
                    val rowOff = y * w
                    var x = xStart
                    while (x < xEnd) {
                        val p = pixels[rowOff + x]
                        if (cnt < sampleBufR.size) {
                            sampleBufR[cnt] = ((p ushr 16) and 0xFF).toFloat()
                            sampleBufG[cnt] = ((p ushr 8) and 0xFF).toFloat()
                            sampleBufB[cnt] = (p and 0xFF).toFloat()
                            cnt++
                        }
                        x += xStep
                    }
                    y += yStep
                }
                val idx = sy * sw + sx
                if (cnt == 0) {
                    smallR[idx] = 200f; smallG[idx] = 200f; smallB[idx] = 200f
                } else {
                    val pIdx = ((cnt - 1) * 0.85f).roundToInt().coerceIn(0, cnt - 1)
                    java.util.Arrays.sort(sampleBufR, 0, cnt)
                    java.util.Arrays.sort(sampleBufG, 0, cnt)
                    java.util.Arrays.sort(sampleBufB, 0, cnt)
                    smallR[idx] = sampleBufR[pIdx]
                    smallG[idx] = sampleBufG[pIdx]
                    smallB[idx] = sampleBufB[pIdx]
                }
            }
        }

        val dilR = max(5, min(sw, sh) / if (wideKernel) 9 else 11)
        val blurR = max(5, min(sw, sh) / if (wideKernel) 10 else 12)
        val surfR = smoothChannelBackground(smallR, sw, sh, dilR, blurR)
        val surfG = smoothChannelBackground(smallG, sw, sh, dilR, blurR)
        val surfB = smoothChannelBackground(smallB, sw, sh, dilR, blurR)

        // Blend per-channel background with luminance background to control white-balance strength
        val cw = chromaWeight.coerceIn(0f, 1f)
        val lw = 1f - cw
        for (i in surfR.indices) {
            val l = (surfR[i] * 0.299f + surfG[i] * 0.587f + surfB[i] * 0.114f).coerceAtLeast(36f)
            surfR[i] = (surfR[i] * cw + l * lw).coerceAtLeast(36f)
            surfG[i] = (surfG[i] * cw + l * lw).coerceAtLeast(36f)
            surfB[i] = (surfB[i] * cw + l * lw).coerceAtLeast(36f)
        }

        // Bilinear upsample packed as R, G, B triplets
        val out = FloatArray(w * h * 3)
        val invDs = 1f / ds
        for (y in 0 until h) {
            val fy = (y * invDs).coerceIn(0f, (sh - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(sh - 1, y0 + 1)
            val ty = fy - y0
            val s0 = y0 * sw
            val s1 = y1 * sw
            val rowOut = y * w * 3
            for (x in 0 until w) {
                val fx = (x * invDs).coerceIn(0f, (sw - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(sw - 1, x0 + 1)
                val tx = fx - x0
                val oi = rowOut + x * 3
                val rTop = surfR[s0 + x0] + (surfR[s0 + x1] - surfR[s0 + x0]) * tx
                val rBot = surfR[s1 + x0] + (surfR[s1 + x1] - surfR[s1 + x0]) * tx
                out[oi] = rTop + (rBot - rTop) * ty

                val gTop = surfG[s0 + x0] + (surfG[s0 + x1] - surfG[s0 + x0]) * tx
                val gBot = surfG[s1 + x0] + (surfG[s1 + x1] - surfG[s1 + x0]) * tx
                out[oi + 1] = gTop + (gBot - gTop) * ty

                val bTop = surfB[s0 + x0] + (surfB[s0 + x1] - surfB[s0 + x0]) * tx
                val bBot = surfB[s1 + x0] + (surfB[s1 + x1] - surfB[s1 + x0]) * tx
                out[oi + 2] = bTop + (bBot - bTop) * ty
            }
        }
        return out
    }

    private fun smoothChannelBackground(src: FloatArray, sw: Int, sh: Int, dilR: Int, blurR: Int): FloatArray {
        // Fast separable morphological dilation (O(N) monotonic deque) bridges wide bold strokes & stamps
        val dil = separableMaxFilter(src, sw, sh, dilR)
        // Mild morphological erosion closes tiny specular spikes back to paper level
        val eroR = max(1, dilR / 4)
        val closed = separableMinFilter(dil, sw, sh, eroR)
        // Two-pass separable box blur approximates Gaussian low-pass illumination map
        val pass1 = separableBoxBlur(closed, sw, sh, blurR)
        val smooth = separableBoxBlur(pass1, sw, sh, max(2, blurR * 2 / 3))
        // Lightweight edge-aware snap: keep sharp real shadow boundaries tight (Bako et al.)
        // without bleeding dark text into the illumination field.
        val out = FloatArray(src.size)
        val edgeThresh = 26f
        for (i in src.indices) {
            val s = smooth[i]
            val local = src[i]
            val diff = local - s
            val ratio = if (s > 1f) local / s else 1f
            out[i] = if (diff < -edgeThresh && local > 95f && ratio in 0.42f..0.82f) {
                // Likely a sharp hand/phone shadow drop on paper rather than dark photo/ink
                s * 0.50f + local * 0.50f
            } else {
                s
            }
        }
        return out
    }

    private fun separableMaxFilter(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val horiz = FloatArray(w * h)
        val deque = IntArray(max(w, h))
        for (y in 0 until h) {
            val off = y * w
            var head = 0
            var tail = 0
            for (x in 0 until w + radius) {
                if (x < w) {
                    val v = src[off + x]
                    while (tail > head && src[off + deque[tail - 1]] <= v) tail--
                    deque[tail++] = x
                }
                val outX = x - radius
                if (outX >= 0) {
                    val minWin = outX - radius
                    while (head < tail && deque[head] < minWin) head++
                    horiz[off + outX] = src[off + deque[head]]
                }
            }
        }
        val out = FloatArray(w * h)
        for (x in 0 until w) {
            var head = 0
            var tail = 0
            for (y in 0 until h + radius) {
                if (y < h) {
                    val v = horiz[y * w + x]
                    while (tail > head && horiz[deque[tail - 1] * w + x] <= v) tail--
                    deque[tail++] = y
                }
                val outY = y - radius
                if (outY >= 0) {
                    val minWin = outY - radius
                    while (head < tail && deque[head] < minWin) head++
                    out[outY * w + x] = horiz[deque[head] * w + x]
                }
            }
        }
        return out
    }

    private fun separableMinFilter(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val horiz = FloatArray(w * h)
        val deque = IntArray(max(w, h))
        for (y in 0 until h) {
            val off = y * w
            var head = 0
            var tail = 0
            for (x in 0 until w + radius) {
                if (x < w) {
                    val v = src[off + x]
                    while (tail > head && src[off + deque[tail - 1]] >= v) tail--
                    deque[tail++] = x
                }
                val outX = x - radius
                if (outX >= 0) {
                    val minWin = outX - radius
                    while (head < tail && deque[head] < minWin) head++
                    horiz[off + outX] = src[off + deque[head]]
                }
            }
        }
        val out = FloatArray(w * h)
        for (x in 0 until w) {
            var head = 0
            var tail = 0
            for (y in 0 until h + radius) {
                if (y < h) {
                    val v = horiz[y * w + x]
                    while (tail > head && horiz[deque[tail - 1] * w + x] >= v) tail--
                    deque[tail++] = y
                }
                val outY = y - radius
                if (outY >= 0) {
                    val minWin = outY - radius
                    while (head < tail && deque[head] < minWin) head++
                    out[outY * w + x] = horiz[deque[head] * w + x]
                }
            }
        }
        return out
    }

    private fun separableBoxBlur(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val bH = FloatArray(w * h)
        for (y in 0 until h) {
            var sum = 0f
            var count = 0
            val off = y * w
            for (kx in 0 until min(w, radius + 1)) {
                sum += src[off + kx]
                count++
            }
            for (x in 0 until w) {
                bH[off + x] = sum / count
                val add = x + radius + 1
                if (add < w) {
                    sum += src[off + add]
                    count++
                }
                val rem = x - radius
                if (rem >= 0) {
                    sum -= src[off + rem]
                    count--
                }
            }
        }
        val out = FloatArray(w * h)
        for (x in 0 until w) {
            var sum = 0f
            var count = 0
            for (ky in 0 until min(h, radius + 1)) {
                sum += bH[ky * w + x]
                count++
            }
            for (y in 0 until h) {
                out[y * w + x] = sum / count
                val add = y + radius + 1
                if (add < h) {
                    sum += bH[add * w + x]
                    count++
                }
                val rem = y - radius
                if (rem >= 0) {
                    sum -= bH[rem * w + x]
                    count--
                }
            }
        }
        return out
    }

    private fun samplePercentile(values: FloatArray, frac: Float): Float {
        if (values.isEmpty()) return 0f
        val step = max(1, values.size / 4096)
        val sampled = FloatArray((values.size + step - 1) / step)
        var si = 0
        var i = 0
        while (i < values.size && si < sampled.size) {
            sampled[si++] = values[i]
            i += step
        }
        val slice = if (si == sampled.size) sampled else sampled.copyOf(si)
        slice.sort()
        val idx = ((slice.lastIndex) * frac.coerceIn(0f, 1f)).roundToInt().coerceIn(0, slice.lastIndex)
        return slice[idx]
    }

    private fun applyTiledClahe(
        lum: IntArray,
        w: Int,
        h: Int,
        tilesX: Int,
        tilesY: Int,
        clipLimit: Float
    ): IntArray {
        val tx = tilesX.coerceIn(2, 16)
        val ty = tilesY.coerceIn(2, 16)
        val tileW = (w.toFloat() / tx).coerceAtLeast(1f)
        val tileH = (h.toFloat() / ty).coerceAtLeast(1f)
        val cdfs = Array(tx * ty) { IntArray(256) }

        for (gy in 0 until ty) {
            val y0 = (gy * tileH).toInt().coerceIn(0, h - 1)
            val y1 = min(h, ((gy + 1) * tileH).roundToInt().coerceAtLeast(y0 + 1))
            for (gx in 0 until tx) {
                val x0 = (gx * tileW).toInt().coerceIn(0, w - 1)
                val x1 = min(w, ((gx + 1) * tileW).roundToInt().coerceAtLeast(x0 + 1))
                val hist = IntArray(256)
                var total = 0
                for (y in y0 until y1) {
                    val row = y * w
                    for (x in x0 until x1) {
                        hist[lum[row + x].coerceIn(0, 255)]++
                        total++
                    }
                }
                val limit = max(1, (clipLimit * (total.toFloat() / 256f)).roundToInt())
                var excess = 0
                for (b in 0..255) {
                    if (hist[b] > limit) {
                        excess += hist[b] - limit
                        hist[b] = limit
                    }
                }
                val bonus = excess / 256
                val rem = excess % 256
                for (b in 0..255) {
                    hist[b] += bonus + if (b < rem) 1 else 0
                }
                var sum = 0
                val cdf = cdfs[gy * tx + gx]
                val invTotal = 255f / total.coerceAtLeast(1)
                for (b in 0..255) {
                    sum += hist[b]
                    cdf[b] = clampByte((sum * invTotal).roundToInt())
                }
            }
        }

        val out = IntArray(w * h)
        for (y in 0 until h) {
            val fy = ((y + 0.5f) / tileH - 0.5f).coerceIn(0f, (ty - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(ty - 1, y0 + 1)
            val wy = fy - y0
            val row = y * w
            for (x in 0 until w) {
                val fx = ((x + 0.5f) / tileW - 0.5f).coerceIn(0f, (tx - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(tx - 1, x0 + 1)
                val wx = fx - x0
                val v = lum[row + x].coerceIn(0, 255)
                val c00 = cdfs[y0 * tx + x0][v]
                val c10 = cdfs[y0 * tx + x1][v]
                val c01 = cdfs[y1 * tx + x0][v]
                val c11 = cdfs[y1 * tx + x1][v]
                val top = c00 + (c10 - c00) * wx
                val bot = c01 + (c11 - c01) * wx
                out[row + x] = clampByte((top + (bot - top) * wy).roundToInt())
            }
        }
        return out
    }

    private fun suppressFlatNoise(pixels: IntArray, w: Int, h: Int, threshold: Int, blend: Float) {
        if (w < 3 || h < 3 || blend <= 0.01f) return
        val copy = pixels.copyOf()
        val inv = 1f - blend
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = copy[idx]
                val l = copy[idx - 1]
                val r = copy[idx + 1]
                val u = copy[idx - w]
                val d = copy[idx + w]
                val lc = luma(c)
                if (abs(lc - luma(l)) > threshold ||
                    abs(lc - luma(r)) > threshold ||
                    abs(lc - luma(u)) > threshold ||
                    abs(lc - luma(d)) > threshold
                ) {
                    continue
                }
                val rAvg = (((c ushr 16) and 0xFF) * 2 + ((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF) + ((u ushr 16) and 0xFF) + ((d ushr 16) and 0xFF)) / 6f
                val gAvg = (((c ushr 8) and 0xFF) * 2 + ((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF) + ((u ushr 8) and 0xFF) + ((d ushr 8) and 0xFF)) / 6f
                val bAvg = ((c and 0xFF) * 2 + (l and 0xFF) + (r and 0xFF) + (u and 0xFF) + (d and 0xFF)) / 6f
                pixels[idx] = Color.rgb(
                    clampByte((((c ushr 16) and 0xFF) * inv + rAvg * blend).roundToInt()),
                    clampByte((((c ushr 8) and 0xFF) * inv + gAvg * blend).roundToInt()),
                    clampByte(((c and 0xFF) * inv + bAvg * blend).roundToInt())
                )
            }
        }
    }

    private fun softClipByte(value: Float): Int {
        if (value <= 0f) return 0
        if (value <= 232f) return value.roundToInt()
        val excess = value - 232f
        val compressed = 232f + 23f * (excess / (excess + 23f))
        return compressed.roundToInt().coerceIn(0, 255)
    }

    private fun readExifRotation(path: String): Int {
        return runCatching {
            val exif = ExifInterface(path)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val span = (edge1 - edge0).coerceAtLeast(1e-4f)
        val t = ((x - edge0) / span).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun applyNoHaloSharpen(pixels: IntArray, w: Int, h: Int, amount: Float) {
        if (w < 3 || h < 3 || amount <= 0.01f) return
        val lum = IntArray(pixels.size)
        for (i in pixels.indices) {
            lum[i] = luma(pixels[i])
        }
        val copy = pixels.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            val up = row - w
            val dn = row + w
            for (x in 1 until w - 1) {
                val idx = row + x
                val blur = (
                    lum[up + x - 1] + 2 * lum[up + x] + lum[up + x + 1] +
                        2 * lum[row + x - 1] + 4 * lum[idx] + 2 * lum[row + x + 1] +
                        lum[dn + x - 1] + 2 * lum[dn + x] + lum[dn + x + 1]
                    ) shr 4
                val diff = lum[idx] - blur
                if (abs(diff) < 5) continue
                val delta = (diff * amount).coerceIn(-36f, 18f).roundToInt()
                val p = copy[idx]
                pixels[idx] = Color.rgb(
                    clampByte(((p ushr 16) and 0xFF) + delta),
                    clampByte(((p ushr 8) and 0xFF) + delta),
                    clampByte((p and 0xFF) + delta)
                )
            }
        }
    }

    private fun luma(pixel: Int): Int {
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 77 + g * 150 + b * 29) ushr 8
    }

    private fun clampByte(value: Int): Int = value.coerceIn(0, 255)
}
