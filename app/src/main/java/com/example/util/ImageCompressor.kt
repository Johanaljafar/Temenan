package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

object ImageCompressor {
    suspend fun compressChatImageToDataUri(
        context: Context,
        uri: Uri,
        maxWidth: Int = 640,
        targetMaxLength: Int = 380_000
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(context, uri, maxWidth)
                ?: error("Gagal membaca file gambar.")
            try {
                var quality = 76
                var encoded = encodeJpegDataUri(bitmap, quality)
                while (encoded.length > targetMaxLength && quality > 28) {
                    quality -= 12
                    encoded = encodeJpegDataUri(bitmap, quality)
                }
                if (encoded.length > 440_000) {
                    error("Ukuran foto masih terlalu besar setelah dikompresi.")
                }
                encoded
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun compressAvatarToDataUri(
        context: Context,
        uri: Uri,
        size: Int = 256,
        targetMaxLength: Int = 120_000
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val source = decodeScaledBitmap(context, uri, 720)
                ?: error("Gagal membaca foto profil.")
            try {
                var result = renderSquareAvatar(source, size, 84, targetMaxLength)
                if (result.length > targetMaxLength) {
                    result = renderSquareAvatar(source, 192, 72, targetMaxLength)
                }
                if (result.length > 145_000) {
                    error("Ukuran foto profil masih terlalu besar. Pilih gambar lain.")
                }
                result
            } finally {
                source.recycle()
            }
        }
    }

    private fun renderSquareAvatar(
        source: Bitmap,
        dim: Int,
        initialQuality: Int,
        maxLength: Int
    ): String {
        val side = min(source.width, source.height)
        val sx = ((source.width - side) / 2).coerceAtLeast(0)
        val sy = ((source.height - side) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(source, sx, sy, side, side)
        val target = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(target)
            canvas.drawColor(0xFF171822.toInt())
            val scaled = Bitmap.createScaledBitmap(cropped, dim, dim, true)
            try {
                canvas.drawBitmap(scaled, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                if (scaled != cropped) scaled.recycle()
            }

            var quality = initialQuality
            var output = encodeJpegDataUri(target, quality)
            while (output.length > maxLength && quality > 34) {
                quality -= 10
                output = encodeJpegDataUri(target, quality)
            }
            return output
        } finally {
            cropped.recycle()
            target.recycle()
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDim * 2 || origH / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotated = applyExifOrientation(decoded, orientation)
        if (rotated != decoded) decoded.recycle()

        if (rotated.width <= maxDim && rotated.height <= maxDim) {
            return rotated
        }
        val scale = min(maxDim.toFloat() / rotated.width, maxDim.toFloat() / rotated.height)
        val targetW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
        if (scaled != rotated) rotated.recycle()
        return scaled
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun encodeJpegDataUri(bitmap: Bitmap, quality: Int): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$b64"
    }
}
