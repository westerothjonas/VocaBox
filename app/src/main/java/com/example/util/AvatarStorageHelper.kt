package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

object AvatarStorageHelper {
    private const val MAX_DIMENSION_PX = 160
    private const val INITIAL_JPEG_QUALITY = 75
    private const val MIN_JPEG_QUALITY = 40
    private const val MAX_BASE64_CHARS = 55_000

    suspend fun encodeAvatarBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        try {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return@withContext null
            }

            val sampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                MAX_DIMENSION_PX,
                MAX_DIMENSION_PX
            )
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }

            val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
                readExifRotationDegrees(stream)
            } ?: 0f

            val rotatedBitmap = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    matrix,
                    true
                ).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            } else {
                rawBitmap
            }

            val finalBitmap = scaleToMaxDimension(rotatedBitmap, MAX_DIMENSION_PX).also {
                if (it !== rotatedBitmap) rotatedBitmap.recycle()
            }

            var quality = INITIAL_JPEG_QUALITY
            var encoded: String? = null
            while (quality >= MIN_JPEG_QUALITY) {
                val baos = ByteArrayOutputStream()
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val candidate = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                if (candidate.length <= MAX_BASE64_CHARS) {
                    encoded = candidate
                    break
                }
                quality -= 10
            }
            finalBitmap.recycle()
            encoded
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeAvatarBase64(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        }
    }

    private fun readExifRotationDegrees(stream: InputStream): Float {
        return try {
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Throwable) {
            0f
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val scale = maxDim.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
