package dev.anupam.g1axscan.core.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCE("Enhance"),
    LIGHTEN("Lighten"),
    NO_SHADOW("No Shadow"),
    GRAYSCALE("Grayscale"),
    BW("B&W"),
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
            ScanFilter.GRAYSCALE -> {
                val contrast = 1.0f + 0.55f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val lum = luma(p)
                    val v = clampByte(((lum - 128f) * contrast + 128f + 16f * s).roundToInt())
                    out[i] = Color.rgb(v, v, v)
                }
            }
            ScanFilter.LIGHTEN -> {
                val lift = 1.0f + 0.45f * s
                val whitePt = 255f - 48f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val r = clampByte((((p ushr 16) and 0xFF) / whitePt * 255f * lift).roundToInt())
                    val g = clampByte((((p ushr 8) and 0xFF) / whitePt * 255f * lift).roundToInt())
                    val b = clampByte(((p and 0xFF) / whitePt * 255f * lift).roundToInt())
                    out[i] = Color.rgb(r, g, b)
                }
            }
            ScanFilter.ENHANCE -> {
                val bg = estimateBackgroundLuma(pixels, w, h, radius = max(18, min(w, h) / 24))
                val contrast = 1.0f + 0.72f * s
                val gain = 0.85f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val baseBg = bg[i].coerceAtLeast(38)
                    val scale = ((252f / baseBg) * gain + (1f - gain)).coerceIn(0.75f, 3.6f)
                    val r0 = ((p ushr 16) and 0xFF) * scale
                    val g0 = ((p ushr 8) and 0xFF) * scale
                    val b0 = (p and 0xFF) * scale
                    val lum0 = (r0 * 0.299f + g0 * 0.587f + b0 * 0.114f)
                    if (lum0 > 224f && abs(r0 - g0) < 22f && abs(g0 - b0) < 22f) {
                        out[i] = Color.WHITE
                    } else {
                        val r = clampByte(((r0 - 128f) * contrast + 128f + 10f * s).roundToInt())
                        val g = clampByte(((g0 - 128f) * contrast + 128f + 10f * s).roundToInt())
                        val b = clampByte(((b0 - 128f) * contrast + 128f + 10f * s).roundToInt())
                        out[i] = Color.rgb(r, g, b)
                    }
                }
                val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                result.setPixels(out, 0, w, 0, 0, w, h)
                return result
            }
            ScanFilter.NO_SHADOW -> {
                val bg = estimateBackgroundLuma(pixels, w, h, radius = max(16, min(w, h) / 22))
                val mix = 0.35f + 0.65f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val lumBg = bg[i].coerceAtLeast(24).toFloat()
                    val ratio = ((250f / lumBg) * mix + (1f - mix)).coerceIn(0.5f, 4.0f)
                    val r = clampByte((((p ushr 16) and 0xFF) * ratio).roundToInt())
                    val g = clampByte((((p ushr 8) and 0xFF) * ratio).roundToInt())
                    val b = clampByte(((p and 0xFF) * ratio).roundToInt())
                    out[i] = Color.rgb(r, g, b)
                }
            }
            ScanFilter.BW -> {
                val bg = estimateBackgroundLuma(pixels, w, h, radius = max(16, min(w, h) / 26))
                val delta = 14f + 22f * s
                for (i in pixels.indices) {
                    val lum = luma(pixels[i]).toFloat()
                    val localBg = bg[i].toFloat()
                    val diff = localBg - lum
                    val v = when {
                        localBg < 55f -> 255
                        diff > delta -> clampByte((255f - (diff - delta) * 7.5f).roundToInt())
                        else -> 255
                    }
                    out[i] = Color.rgb(v, v, v)
                }
            }
            ScanFilter.INVERT -> {
                val contrast = 1.0f + 0.35f * s
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val r = clampByte((255 - ((p ushr 16) and 0xFF)).let { ((it - 128f) * contrast + 128f).roundToInt() })
                    val g = clampByte((255 - ((p ushr 8) and 0xFF)).let { ((it - 128f) * contrast + 128f).roundToInt() })
                    val b = clampByte((255 - (p and 0xFF)).let { ((it - 128f) * contrast + 128f).roundToInt() })
                    out[i] = Color.rgb(r, g, b)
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
            val rect = android.graphics.RectF(0f, 0f, outW.toFloat(), outH.toFloat())
            canvas.drawBitmap(rotated, null, rect, paint)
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
        val front = decodeNormalized(frontPath, 1600) ?: throw IllegalStateException("Missing front image")
        val back = decodeNormalized(backPath, 1600) ?: throw IllegalStateException("Missing back image")
        val pageW = 1654
        val pageH = 2339
        val out = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val margin = 96f
        val gap = 64f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(215, 215, 212)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(90, 90, 88)
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }

        if (sideBySide) {
            val slotW = (pageW - margin * 2 - gap) / 2f
            val slotH = slotW * 0.65f
            val topY = (pageH - slotH) / 2f
            drawCardFitted(canvas, front, margin, topY, slotW, slotH, paint, borderPaint)
            canvas.drawText("FRONT", margin + slotW / 2f, topY + slotH + 46f, labelPaint)
            drawCardFitted(canvas, back, margin + slotW + gap, topY, slotW, slotH, paint, borderPaint)
            canvas.drawText("BACK", margin + slotW + gap + slotW / 2f, topY + slotH + 46f, labelPaint)
        } else {
            val slotW = (pageW - margin * 2) * 0.78f
            val slotH = slotW * 0.63f
            val leftX = (pageW - slotW) / 2f
            val totalH = slotH * 2f + 160f
            val startY = (pageH - totalH) / 2f
            drawCardFitted(canvas, front, leftX, startY, slotW, slotH, paint, borderPaint)
            canvas.drawText("FRONT", pageW / 2f, startY + slotH + 44f, labelPaint)
            val secondY = startY + slotH + 110f
            drawCardFitted(canvas, back, leftX, secondY, slotW, slotH, paint, borderPaint)
            canvas.drawText("BACK", pageW / 2f, secondY + slotH + 44f, labelPaint)
        }

        front.recycle()
        back.recycle()
        saveJpeg(out, destFile, 94)
        out.recycle()
        destFile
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
        val step = max(2, min(w, h) / 140)
        val cols = (w + step - 1) / step
        val rows = (h + step - 1) / step
        val rowBright = IntArray(rows)
        val colBright = IntArray(cols)
        val lumas = IntArray(rows * cols)
        var idx = 0
        for (ry in 0 until rows) {
            val y = min(h - 1, ry * step)
            for (cx in 0 until cols) {
                val x = min(w - 1, cx * step)
                val lum = luma(source.getPixel(x, y))
                lumas[idx++] = lum
            }
        }
        val sorted = lumas.copyOf().also { it.sort() }
        val median = sorted[(sorted.size * 0.50f).toInt().coerceIn(0, sorted.lastIndex)]
        val threshold = max(110, (median * 0.78f).roundToInt()).coerceAtMost(190)
        for (ry in 0 until rows) {
            val off = ry * cols
            for (cx in 0 until cols) {
                if (lumas[off + cx] >= threshold) {
                    rowBright[ry]++
                    colBright[cx]++
                }
            }
        }
        val minRowHits = (cols * 0.35f).toInt().coerceAtLeast(3)
        val minColHits = (rows * 0.35f).toInt().coerceAtLeast(3)
        val topIdx = rowBright.indexOfFirst { it >= minRowHits }
        val botIdx = rowBright.indexOfLast { it >= minRowHits }
        val leftIdx = colBright.indexOfFirst { it >= minColHits }
        val rightIdx = colBright.indexOfLast { it >= minColHits }
        if (topIdx < 0 || botIdx <= topIdx || leftIdx < 0 || rightIdx <= leftIdx) {
            return defaultQuad()
        }
        val l = (leftIdx.toFloat() / cols).coerceIn(0f, 0.25f)
        val t = (topIdx.toFloat() / rows).coerceIn(0f, 0.25f)
        val r = ((rightIdx + 1).toFloat() / cols).coerceIn(0.75f, 1f)
        val b = ((botIdx + 1).toFloat() / rows).coerceIn(0.75f, 1f)
        if (r - l < 0.45f || b - t < 0.45f) return defaultQuad()
        return listOf(PointF(l, t), PointF(r, t), PointF(r, b), PointF(l, b))
    }

    private fun defaultQuad(): List<PointF> = listOf(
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
        val rect = android.graphics.RectF(dx, dy, dx + drawW, dy + drawH)
        canvas.drawBitmap(bmp, null, rect, paint)
        canvas.drawRoundRect(rect, 12f, 12f, borderPaint)
    }

    private fun estimateBackgroundLuma(pixels: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val ds = max(1, min(w, h) / 180)
        val sw = max(4, w / ds)
        val sh = max(4, h / ds)
        val small = FloatArray(sw * sh)
        for (sy in 0 until sh) {
            val y = min(h - 1, sy * ds)
            val rowOff = y * w
            for (sx in 0 until sw) {
                val x = min(w - 1, sx * ds)
                small[sy * sw + sx] = luma(pixels[rowOff + x]).toFloat()
            }
        }
        val r = max(2, radius / ds)
        val horiz = FloatArray(sw * sh)
        for (sy in 0 until sh) {
            var sum = 0f
            var count = 0
            val off = sy * sw
            for (kx in 0 until min(sw, r + 1)) {
                sum += small[off + kx]
                count++
            }
            for (sx in 0 until sw) {
                horiz[off + sx] = sum / count
                val add = sx + r + 1
                if (add < sw) {
                    sum += small[off + add]
                    count++
                }
                val rem = sx - r
                if (rem >= 0) {
                    sum -= small[off + rem]
                    count--
                }
            }
        }
        val smooth = FloatArray(sw * sh)
        for (sx in 0 until sw) {
            var sum = 0f
            var count = 0
            for (ky in 0 until min(sh, r + 1)) {
                sum += horiz[ky * sw + sx]
                count++
            }
            for (sy in 0 until sh) {
                smooth[sy * sw + sx] = sum / count
                val add = sy + r + 1
                if (add < sh) {
                    sum += horiz[add * sw + sx]
                    count++
                }
                val rem = sy - r
                if (rem >= 0) {
                    sum -= horiz[rem * sw + sx]
                    count--
                }
            }
        }
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val sy = min(sh - 1, y / ds)
            val rowOff = y * w
            val sOff = sy * sw
            for (x in 0 until w) {
                val sx = min(sw - 1, x / ds)
                out[rowOff + x] = clampByte(smooth[sOff + sx].roundToInt())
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
