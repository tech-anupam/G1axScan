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

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCE("Magic"),
    NO_SHADOW("No Shadow"),
    BW("B&W"),
    INK_BLACK("Black Ink"),
    INK_BLUE("Blue Ink"),
    INK_RED("Red Ink"),
    LIGHTEN("Lighten"),
    GRAYSCALE("Gray"),
    INVERT("Invert")
}

object ImageEnhancer {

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
        val bg = estimatePaperSurface(pixels, w, h)
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val bgVal = bg[i].coerceAtLeast(48f)
            val gain = (232f / bgVal).coerceIn(0.85f, 2.4f)
            val r = clampByte((((p ushr 16) and 0xFF) * gain).roundToInt())
            val g = clampByte((((p ushr 8) and 0xFF) * gain).roundToInt())
            val b = clampByte(((p and 0xFF) * gain).roundToInt())
            out[i] = Color.rgb(r, g, b)
        }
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
                val paperBg = estimatePaperSurface(pixels, w, h)
                val mix = 0.50f + 0.50f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(42f)
                    val target = 248f
                    val ratio = ((target / bgVal) * mix + (1f - mix)).coerceIn(0.88f, 3.8f)
                    val r = clampByte((((p ushr 16) and 0xFF) * ratio).roundToInt())
                    val g = clampByte((((p ushr 8) and 0xFF) * ratio).roundToInt())
                    val b = clampByte(((p and 0xFF) * ratio).roundToInt())
                    out[i] = Color.rgb(r, g, b)
                }
            }

            ScanFilter.ENHANCE -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val gamma = 1.45f + 2.4f * s
                val whiteStart = 0.95f - 0.06f * s
                val whiteEnd = (whiteStart + 0.05f).coerceAtMost(1.0f)
                val satBoost = 1.0f + 0.85f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(48f)
                    val rN = (((p ushr 16) and 0xFF) / bgVal).coerceIn(0f, 1.06f)
                    val gN = (((p ushr 8) and 0xFF) / bgVal).coerceIn(0f, 1.06f)
                    val bN = ((p and 0xFF) / bgVal).coerceIn(0f, 1.06f)
                    val lum = (rN * 0.299f + gN * 0.587f + bN * 0.114f).coerceIn(0f, 1f)
                    val maxC = max(rN, max(gN, bN))
                    val minC = min(rN, min(gN, bN))
                    val sat = if (maxC > 0.01f) (maxC - minC) / maxC else 0f
                    val isInk = lum < whiteStart || sat >= 0.08f
                    val whiteBlend = if (!isInk) smoothstep(whiteStart, whiteEnd, lum) else 0f
                    val inkLum = if (lum < 0.96f) lum.pow(gamma) else lum
                    val finalLum = (inkLum * (1f - whiteBlend) + whiteBlend).coerceIn(0f, 1f)
                    val localSat = if (sat > 0.05f) satBoost else 1f - 0.65f * whiteBlend
                    val rM = ((rN - lum) * localSat + finalLum).coerceIn(0f, 1f)
                    val gM = ((gN - lum) * localSat + finalLum).coerceIn(0f, 1f)
                    val bM = ((bN - lum) * localSat + finalLum).coerceIn(0f, 1f)
                    out[i] = Color.rgb(
                        clampByte((rM * 255f).roundToInt()),
                        clampByte((gM * 255f).roundToInt()),
                        clampByte((bM * 255f).roundToInt())
                    )
                }
                applyNoHaloSharpen(out, w, h, 0.50f + 0.45f * s)
            }

            ScanFilter.BW -> {
                val gray = IntArray(pixels.size)
                for (i in pixels.indices) {
                    gray[i] = luma(pixels[i])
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
                        val v = gray[gOff + x].toDouble()
                        rowSum += v
                        rowSum2 += v * v
                        ii[cOff + x + 1] = ii[pOff + x + 1] + rowSum
                        ii2[cOff + x + 1] = ii2[pOff + x + 1] + rowSum2
                    }
                }
                val halfWin = max(10, min(w, h) / 48).coerceAtMost(38)
                val k = 0.05 + 0.14 * s
                val rRange = 128.0
                val softBand = 7.0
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
                        val std = kotlin.math.sqrt(if (variance > 0.0) variance else 0.0)
                        val gVal = gray[rowOff + x].toDouble()
                        if (std < 3.5 && gVal > mean - 6.0) {
                            out[rowOff + x] = Color.rgb(255, 255, 255)
                            continue
                        }
                        val thresh = mean * (1.0 + k * ((std / rRange) - 1.0))
                        val v = when {
                            gVal >= thresh + softBand -> 255
                            gVal <= thresh - softBand -> 14
                            else -> {
                                val t = (gVal - (thresh - softBand)) / (softBand * 2.0)
                                clampByte((t * 241.0 + 14.0).roundToInt())
                            }
                        }
                        out[rowOff + x] = Color.rgb(v, v, v)
                    }
                }
            }

            ScanFilter.INK_BLACK -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val whiteStart = 0.80f - 0.12f * s
                val whiteEnd = (whiteStart + 0.12f).coerceAtMost(0.98f)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(44f)
                    val rN = (((p ushr 16) and 0xFF) / bgVal).coerceIn(0f, 1.05f)
                    val gN = (((p ushr 8) and 0xFF) / bgVal).coerceIn(0f, 1.05f)
                    val bN = ((p and 0xFF) / bgVal).coerceIn(0f, 1.05f)
                    val lum = rN * 0.299f + gN * 0.587f + bN * 0.114f
                    val wb = smoothstep(whiteStart, whiteEnd, lum)
                    val ink = (lum / (whiteStart.coerceAtLeast(0.30f))).coerceIn(0f, 1f)
                    val crisp = (ink * ink * 0.85f).coerceIn(0f, 1f)
                    val v = clampByte(((crisp * (1f - wb) + wb) * 255f).roundToInt())
                    out[i] = Color.rgb(v, v, v)
                }
                applyNoHaloSharpen(out, w, h, 0.55f + 0.35f * s)
            }

            ScanFilter.INK_BLUE -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val whiteStart = 0.82f - 0.10f * s
                val whiteEnd = (whiteStart + 0.12f).coerceAtMost(0.98f)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(44f)
                    val rN = (((p ushr 16) and 0xFF) / bgVal).coerceIn(0f, 1.08f)
                    val gN = (((p ushr 8) and 0xFF) / bgVal).coerceIn(0f, 1.08f)
                    val bN = ((p and 0xFF) / bgVal).coerceIn(0f, 1.08f)
                    val lum = rN * 0.299f + gN * 0.587f + bN * 0.114f
                    val blueExcess = (bN - max(rN, gN * 0.96f)).coerceAtLeast(0f)
                    val isBlueInk = blueExcess > 0.08f - 0.03f * s
                    if (isBlueInk) {
                        val strength = ((blueExcess * 2.2f + (1f - lum) * 0.6f)).coerceIn(0.3f, 1f)
                        val rOut = clampByte(((1f - strength) * 20f).roundToInt())
                        val gOut = clampByte(((1f - strength) * 58f + 16f).roundToInt())
                        val bOut = clampByte((165f + (1f - strength) * 75f).roundToInt())
                        out[i] = Color.rgb(rOut, gOut, bOut)
                    } else {
                        val wb = smoothstep(whiteStart, whiteEnd, lum)
                        val dark = ((lum - 0.42f) * (1.2f + 0.4f * s) + 0.42f).coerceIn(0f, 1f)
                        val v = clampByte(((dark * (1f - wb) + wb) * 255f).roundToInt())
                        out[i] = Color.rgb(v, v, v)
                    }
                }
                applyNoHaloSharpen(out, w, h, 0.45f + 0.30f * s)
            }

            ScanFilter.INK_RED -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val whiteStart = 0.82f - 0.10f * s
                val whiteEnd = (whiteStart + 0.12f).coerceAtMost(0.98f)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(44f)
                    val rN = (((p ushr 16) and 0xFF) / bgVal).coerceIn(0f, 1.08f)
                    val gN = (((p ushr 8) and 0xFF) / bgVal).coerceIn(0f, 1.08f)
                    val bN = ((p and 0xFF) / bgVal).coerceIn(0f, 1.08f)
                    val lum = rN * 0.299f + gN * 0.587f + bN * 0.114f
                    val redExcess = (rN - max(gN, bN)).coerceAtLeast(0f)
                    val isRedInk = redExcess > 0.10f - 0.03f * s
                    if (isRedInk) {
                        val strength = ((redExcess * 2.2f + (1f - lum) * 0.55f)).coerceIn(0.3f, 1f)
                        val rOut = clampByte((175f + (1f - strength) * 60f).roundToInt())
                        val gOut = clampByte(((1f - strength) * 38f).roundToInt())
                        val bOut = clampByte(((1f - strength) * 38f).roundToInt())
                        out[i] = Color.rgb(rOut, gOut, bOut)
                    } else {
                        val wb = smoothstep(whiteStart, whiteEnd, lum)
                        val dark = ((lum - 0.42f) * (1.2f + 0.4f * s) + 0.42f).coerceIn(0f, 1f)
                        val v = clampByte(((dark * (1f - wb) + wb) * 255f).roundToInt())
                        out[i] = Color.rgb(v, v, v)
                    }
                }
                applyNoHaloSharpen(out, w, h, 0.45f + 0.30f * s)
            }

            ScanFilter.GRAYSCALE -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val wStart = 0.82f - 0.10f * s
                val wEnd = (wStart + 0.14f).coerceAtMost(0.98f)
                for (i in pixels.indices) {
                    val bgVal = paperBg[i].coerceAtLeast(42f)
                    val norm = (luma(pixels[i]).toFloat() / bgVal).coerceIn(0f, 1.05f)
                    val whiteBlend = smoothstep(wStart, wEnd, norm)
                    val boosted = ((norm - 0.45f) * (1.20f + 0.25f * s) + 0.45f).coerceIn(0f, 1f)
                    val finalV = boosted * (1f - whiteBlend) + whiteBlend
                    val v = clampByte((finalV * 255f).roundToInt())
                    out[i] = Color.rgb(v, v, v)
                }
                applyNoHaloSharpen(out, w, h, 0.35f + 0.25f * s)
            }

            ScanFilter.LIGHTEN -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val gamma = 0.84f - 0.28f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(48f)
                    val boost = ((248f / bgVal) * 0.50f + 0.50f).coerceIn(1f, 2.6f)
                    val r = clampByte(((((p ushr 16) and 0xFF) * boost / 255f).coerceIn(0f, 1f).pow(gamma) * 255f).roundToInt())
                    val g = clampByte(((((p ushr 8) and 0xFF) * boost / 255f).coerceIn(0f, 1f).pow(gamma) * 255f).roundToInt())
                    val b = clampByte((((p and 0xFF) * boost / 255f).coerceIn(0f, 1f).pow(gamma) * 255f).roundToInt())
                    out[i] = Color.rgb(r, g, b)
                }
            }

            ScanFilter.INVERT -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                for (i in pixels.indices) {
                    val bgVal = paperBg[i].coerceAtLeast(42f)
                    val norm = (luma(pixels[i]).toFloat() / bgVal).coerceIn(0f, 1f)
                    val inv = clampByte(((1f - norm) * 255f).roundToInt())
                    val tint = if (inv > 195) 248 else if (inv < 40) 14 else inv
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

    private fun estimatePaperSurface(pixels: IntArray, w: Int, h: Int): FloatArray {
        val ds = max(1, min(w, h) / 140)
        val sw = max(6, w / ds)
        val sh = max(6, h / ds)
        val small = FloatArray(sw * sh)
        for (sy in 0 until sh) {
            val y = min(h - 1, sy * ds)
            val rowOff = y * w
            for (sx in 0 until sw) {
                val x = min(w - 1, sx * ds)
                small[sy * sw + sx] = luma(pixels[rowOff + x]).toFloat()
            }
        }
        val dilR = max(4, min(sw, sh) / 13)
        val dilH = FloatArray(sw * sh)
        for (sy in 0 until sh) {
            val off = sy * sw
            for (sx in 0 until sw) {
                var mx = 0f
                val x0 = max(0, sx - dilR)
                val x1 = min(sw - 1, sx + dilR)
                for (kx in x0..x1) {
                    val v = small[off + kx]
                    if (v > mx) mx = v
                }
                dilH[off + sx] = mx
            }
        }
        val dil = FloatArray(sw * sh)
        for (sx in 0 until sw) {
            for (sy in 0 until sh) {
                var mx = 0f
                val y0 = max(0, sy - dilR)
                val y1 = min(sh - 1, sy + dilR)
                for (ky in y0..y1) {
                    val v = dilH[ky * sw + sx]
                    if (v > mx) mx = v
                }
                dil[sy * sw + sx] = mx
            }
        }
        val blurR = max(4, min(sw, sh) / 14)
        val bH = FloatArray(sw * sh)
        for (sy in 0 until sh) {
            var sum = 0f
            var count = 0
            val off = sy * sw
            for (kx in 0 until min(sw, blurR + 1)) {
                sum += dil[off + kx]
                count++
            }
            for (sx in 0 until sw) {
                bH[off + sx] = sum / count
                val add = sx + blurR + 1
                if (add < sw) {
                    sum += dil[off + add]
                    count++
                }
                val rem = sx - blurR
                if (rem >= 0) {
                    sum -= dil[off + rem]
                    count--
                }
            }
        }
        val smooth = FloatArray(sw * sh)
        for (sx in 0 until sw) {
            var sum = 0f
            var count = 0
            for (ky in 0 until min(sh, blurR + 1)) {
                sum += bH[ky * sw + sx]
                count++
            }
            for (sy in 0 until sh) {
                smooth[sy * sw + sx] = (sum / count).coerceAtLeast(32f)
                val add = sy + blurR + 1
                if (add < sh) {
                    sum += bH[add * sw + sx]
                    count++
                }
                val rem = sy - blurR
                if (rem >= 0) {
                    sum -= bH[rem * sw + sx]
                    count--
                }
            }
        }
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = (y.toFloat() / ds).coerceIn(0f, (sh - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(sh - 1, y0 + 1)
            val ty = fy - y0
            val rowOff = y * w
            val s0 = y0 * sw
            val s1 = y1 * sw
            for (x in 0 until w) {
                val fx = (x.toFloat() / ds).coerceIn(0f, (sw - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(sw - 1, x0 + 1)
                val tx = fx - x0
                val top = smooth[s0 + x0] + (smooth[s0 + x1] - smooth[s0 + x0]) * tx
                val bot = smooth[s1 + x0] + (smooth[s1 + x1] - smooth[s1 + x0]) * tx
                out[rowOff + x] = top + (bot - top) * ty
            }
        }
        return out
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
                if (abs(diff) < 6) continue
                val delta = (diff * amount).coerceIn(-38f, 12f).roundToInt()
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
