package io.github.hoadev69.aulaandroid.protocol.s75pro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.provider.OpenableColumns
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DecodedTftFrame(
    val bitmap: Bitmap,
    val delayMs: Int
)

data class DecodedTftMedia(
    val fileName: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val frames: List<DecodedTftFrame>
)

/**
 * Pure scaling math matching `ref-aulatoolkit/src/renderer/src/media.ts` `drawInto`.
 * Upstream: Livvaa / AULA Toolkit (https://github.com/livvaa/AulaToolkit),
 * Copyright (C) 2026 Livvaa, GPL-3.0-or-later.
 * Modification notice (GPLv3 §5a): Adapted to Kotlin `RectF` for `computeTftScaledRect` on 2026-12-01;
 * remaining SAF URI, `BitmapFactory`, `Movie`, and `Canvas` decoding in this file are independent Android code.
 * Cover = fill 135x240 cropping overflow centered; Fit = contain inside 135x240 with black padding.
 */
fun computeTftScaledRect(
    srcWidth: Int,
    srcHeight: Int,
    dstWidth: Int = S75ProProfile.Screen.WIDTH,
    dstHeight: Int = S75ProProfile.Screen.HEIGHT,
    coverMode: Boolean
): RectF {
    if (srcWidth <= 0 || srcHeight <= 0) return RectF(0f, 0f, dstWidth.toFloat(), dstHeight.toFloat())
    val scale = if (coverMode) {
        max(dstWidth.toFloat() / srcWidth, dstHeight.toFloat() / srcHeight)
    } else {
        min(dstWidth.toFloat() / srcWidth, dstHeight.toFloat() / srcHeight)
    }
    val dw = srcWidth * scale
    val dh = srcHeight * scale
    val left = (dstWidth - dw) * 0.5f
    val top = (dstHeight - dh) * 0.5f
    return RectF(left, top, left + dw, top + dh)
}

fun computeSampleSize(srcWidth: Int, srcHeight: Int, maxTargetW: Int = 540, maxTargetH: Int = 960): Int {
    var sampleSize = 1
    while ((srcWidth / (sampleSize * 2)) >= maxTargetW && (srcHeight / (sampleSize * 2)) >= maxTargetH) {
        sampleSize *= 2
    }
    if ((srcWidth / sampleSize) > 2160 || (srcHeight / sampleSize) > 2160) {
        while ((srcWidth / sampleSize) > 2160 || (srcHeight / sampleSize) > 2160) {
            sampleSize *= 2
        }
    }
    return sampleSize.coerceAtLeast(1)
}

fun argbPixelsToRgbaBytes(argb: IntArray): ByteArray {
    val rgba = ByteArray(argb.size * 4)
    var o = 0
    for (px in argb) {
        rgba[o++] = ((px ushr 16) and 0xFF).toByte()
        rgba[o++] = ((px ushr 8) and 0xFF).toByte()
        rgba[o++] = (px and 0xFF).toByte()
        rgba[o++] = ((px ushr 24) and 0xFF).toByte()
    }
    return rgba
}

fun renderTftScaledBitmap(
    source: Bitmap,
    coverMode: Boolean,
    dstWidth: Int = S75ProProfile.Screen.WIDTH,
    dstHeight: Int = S75ProProfile.Screen.HEIGHT
): Bitmap {
    val out = Bitmap.createBitmap(dstWidth, dstHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.BLACK)
    val dstRect = computeTftScaledRect(source.width, source.height, dstWidth, dstHeight, coverMode)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, null, dstRect, paint)
    return out
}

fun bitmapToScreenFrame(
    source: Bitmap,
    coverMode: Boolean,
    delayMs: Int
): S75ProProfile.ScreenFrame {
    val scaled = renderTftScaledBitmap(source, coverMode)
    val w = S75ProProfile.Screen.WIDTH
    val h = S75ProProfile.Screen.HEIGHT
    val pixels = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
    if (scaled !== source) scaled.recycle()
    val rgb565 = S75ProProfile.rgbaToRgb565(argbPixelsToRgbaBytes(pixels), w, h)
    return S75ProProfile.ScreenFrame(pixelsRgb565 = rgb565, delayMs = delayMs.coerceIn(30, 500))
}

private fun resolveUriDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "image"
}

@Suppress("DEPRECATION")
fun decodeTftMediaUri(context: Context, uri: Uri): DecodedTftMedia {
    val resolver = context.contentResolver
    val fileName = resolveUriDisplayName(context, uri)

    // Peek 6-byte header first without loading huge files into RAM
    val header = ByteArray(6)
    val headerLen = resolver.openInputStream(uri)?.use { it.read(header) }
        ?: throw IllegalArgumentException("Cannot open selected image")
    if (headerLen <= 0) throw IllegalArgumentException("Selected file is empty")

    val isGif = headerLen >= 6 &&
        header[0] == 'G'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte()

    if (isGif) {
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Cannot read GIF stream")
        val movie = Movie.decodeByteArray(rawBytes, 0, rawBytes.size)
        if (movie != null && movie.duration() > 0 && movie.width() > 0 && movie.height() > 0) {
            val totalMs = movie.duration()
            val stepMs = max(30, (totalMs.toDouble() / S75ProProfile.Screen.MAX_FRAMES).roundToInt())
            val timed = mutableListOf<S75ProProfile.TimedFrame>()
            val sampledTimes = mutableListOf<Int>()
            var t = 0
            while (t < totalMs && sampledTimes.size < S75ProProfile.Screen.MAX_FRAMES) {
                sampledTimes.add(t)
                timed.add(S75ProProfile.TimedFrame(stepMs.coerceIn(30, 500)))
                t += stepMs
            }
            if (sampledTimes.size > 1) {
                val fitted = S75ProProfile.fitFrames(
                    timed,
                    maxFrames = S75ProProfile.Screen.MAX_FRAMES,
                    minDelayMs = S75ProProfile.Screen.MIN_FRAME_DELAY_MS
                )
                val frames = fitted.map { f ->
                    val bmp = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.BLACK)
                    movie.setTime(sampledTimes[f.index])
                    movie.draw(canvas, 0f, 0f)
                    DecodedTftFrame(bmp, f.delayMs.coerceIn(30, 500))
                }
                return DecodedTftMedia(fileName, movie.width(), movie.height(), frames)
            }
        }
    }

    // Stream bounds first, then decode downsampled static bitmap to prevent OOM on large photos
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: throw IllegalArgumentException("Cannot read image bounds")
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalArgumentException("Unsupported or corrupted image")
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        ?: throw IllegalArgumentException("Failed to decode image")
    return DecodedTftMedia(fileName, bounds.outWidth, bounds.outHeight, listOf(DecodedTftFrame(bmp, 100)))
}
