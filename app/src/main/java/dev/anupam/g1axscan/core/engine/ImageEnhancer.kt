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
        return applyFilter(source, ScanFilter.GRAYSCALE, 85)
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
                val mix = 0.55f + 0.45f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(36f)
                    val ratio = ((252f / bgVal) * mix + (1f - mix)).coerceIn(0.85f, 4.5f)
                    val r = clampByte((((p ushr 16) and 0xFF) * ratio).roundToInt())
                    val g = clampByte((((p ushr 8) and 0xFF) * ratio).roundToInt())
                    val b = clampByte(((p and 0xFF) * ratio).roundToInt())
                    out[i] = Color.rgb(r, g, b)
                }
            }

            ScanFilter.ENHANCE -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val whiteClip = 0.80f - 0.14f * s
                val contrast = 1.25f + 0.55f * s
                val satBoost = 1.0f + 0.35f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(36f)
                    val rN = (((p ushr 16) and 0xFF) / bgVal).coerceIn(0f, 1.15f)
                    val gN = (((p ushr 8) and 0xFF) / bgVal).coerceIn(0f, 1.15f)
                    val bN = ((p and 0xFF) / bgVal).coerceIn(0f, 1.15f)
                    val lum = rN * 0.299f + gN * 0.587f + bN * 0.114f
                    val spread = max(rN, max(gN, bN)) - min(rN, min(gN, bN))
                    if (lum >= whiteClip && spread < 0.14f) {
                        out[i] = Color.WHITE
                    } else {
                        val mappedLum = ((lum - 0.52f) * contrast + 0.52f).coerceIn(0f, 1f)
                        val rM = ((rN - lum) * satBoost + mappedLum).coerceIn(0f, 1f)
                        val gM = ((gN - lum) * satBoost + mappedLum).coerceIn(0f, 1f)
                        val bM = ((bN - lum) * satBoost + mappedLum).coerceIn(0f, 1f)
                        val rf = if (rM > 0.88f && spread < 0.12f) 255 else clampByte((rM * 255f).roundToInt())
                        val gf = if (gM > 0.88f && spread < 0.12f) 255 else clampByte((gM * 255f).roundToInt())
                        val bf = if (bM > 0.88f && spread < 0.12f) 255 else clampByte((bM * 255f).roundToInt())
                        out[i] = Color.rgb(rf, gf, bf)
                    }
                }
            }

            ScanFilter.BW -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val whitePt = 0.84f - 0.10f * s
                val blackPt = 0.42f + 0.16f * s
                val span = (whitePt - blackPt).coerceAtLeast(0.10f)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(38f)
                    val norm = luma(p).toFloat() / bgVal
                    val v = when {
                        norm >= whitePt -> 255
                        norm <= blackPt -> 10
                        else -> {
                            val t = (norm - blackPt) / span
                            clampByte((t * t * 245f + 10f).roundToInt())
                        }
                    }
                    out[i] = Color.rgb(v, v, v)
                }
            }

            ScanFilter.GRAYSCALE -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val whitePt = 0.88f - 0.08f * s
                val blackPt = 0.20f + 0.12f * s
                val span = (whitePt - blackPt).coerceAtLeast(0.15f)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(38f)
                    val norm = luma(p).toFloat() / bgVal
                    val t = ((norm - blackPt) / span).coerceIn(0f, 1f)
                    val v = clampByte((t * 255f).roundToInt())
                    out[i] = Color.rgb(v, v, v)
                }
            }

            ScanFilter.LIGHTEN -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                val gamma = 0.85f - 0.30f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(48f)
                    val boost = ((250f / bgVal) * 0.55f + 0.45f).coerceIn(1f, 2.8f)
                    val r = clampByte(((((p ushr 16) and 0xFF) * boost / 255f).coerceIn(0f, 1f).pow(gamma) * 255f).roundToInt())
                    val g = clampByte(((((p ushr 8) and 0xFF) * boost / 255f).coerceIn(0f, 1f).pow(gamma) * 255f).roundToInt())
                    val b = clampByte((((p and 0xFF) * boost / 255f).coerceIn(0f, 1f).pow(gamma) * 255f).roundToInt())
                    out[i] = Color.rgb(r, g, b)
                }
            }

            ScanFilter.INVERT -> {
                val paperBg = estimatePaperSurface(pixels, w, h)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val bgVal = paperBg[i].coerceAtLeast(40f)
                    val norm = (luma(p).toFloat() / bgVal).coerceIn(0f, 1f)
                    val inv = clampByte(((1f - norm) * 255f).roundToInt())
                    val tint = if (inv > 190) 248 else if (inv < 45) 14 else inv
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
        rotationDeg: Int = 0
    ): File = withContext(Dispatchers.Default) {
        require(normalizedCorners.size == 4)
        val base = decodeNormalized(sourcePath, 2400)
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

        val outW = max(hypot(tr.x - tl.x, tr.y - tl.y), hypot(br.x - bl.x, br.y - bl.y)).roundToInt().coerceIn(200, 2400)
        val outH = max(hypot(bl.x - tl.x, bl.y - tl.y), hypot(br.x - tr.x, br.y - tr.y)).roundToInt().coerceIn(200, 3200)

        val src = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
        val dst = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())
        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(src, 0, dst, 0, 4)

        val warped = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(warped)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (ok) {
            canvas.drawBitmap(rotated, matrix, paint)
        } else {
            canvas.drawBitmap(rotated, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), paint)
        }
        rotated.recycle()
        saveJpeg(warped, destFile, 94)
        warped.recycle()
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
        alphaPercent: Int
    ): File = withContext(Dispatchers.Default) {
        val base = decodeNormalized(sourcePath, 2200) ?: throw IllegalStateException("Cannot decode page")
        val copy = base.copy(Bitmap.Config.ARGB_8888, true)
        base.recycle()
        val canvas = Canvas(copy)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(40, 40, 40)
            alpha = ((alphaPercent.coerceIn(8, 80) / 100f) * 255).roundToInt()
            textSize = (min(copy.width, copy.height) * 0.08f).coerceAtLeast(36f)
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.save()
        canvas.rotate(-30f, copy.width / 2f, copy.height / 2f)
        val stepY = copy.height / 3f
        val clean = text.trim()
        for (row in -1..4) {
            canvas.drawText(clean, copy.width / 2f, row * stepY, paint)
        }
        canvas.restore()
        saveJpeg(copy, destFile, 92)
        copy.recycle()
        destFile
    }

    suspend fun stampSignature(
        sourcePath: String,
        destFile: File,
        signatureBitmap: Bitmap,
        dateLabel: String?
    ): File = withContext(Dispatchers.Default) {
        val base = decodeNormalized(sourcePath, 2200) ?: throw IllegalStateException("Cannot decode page")
        val copy = base.copy(Bitmap.Config.ARGB_8888, true)
        base.recycle()
        val canvas = Canvas(copy)
        val targetW = (copy.width * 0.34f).roundToInt().coerceAtLeast(160)
        val ratio = signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1)
        val targetH = (targetW * ratio).roundToInt().coerceAtLeast(60)
        val scaled = Bitmap.createScaledBitmap(signatureBitmap, targetW, targetH, true)
        val left = (copy.width - targetW - copy.width * 0.08f)
        val top = (copy.height - targetH - copy.height * 0.08f)
        canvas.drawBitmap(scaled, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        scaled.recycle()
        if (!dateLabel.isNullOrBlank()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 30, 30)
                textSize = (copy.width * 0.025f).coerceAtLeast(22f)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(dateLabel, copy.width - copy.width * 0.08f, top + targetH + dp.textSize * 1.4f, dp)
        }
        saveJpeg(copy, destFile, 92)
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
        val dilR = max(2, min(sw, sh) / 26)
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
        val blurR = max(3, min(sw, sh) / 18)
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

    private fun luma(pixel: Int): Int {
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 77 + g * 150 + b * 29) ushr 8
    }

    private fun clampByte(value: Int): Int = value.coerceIn(0, 255)
}
