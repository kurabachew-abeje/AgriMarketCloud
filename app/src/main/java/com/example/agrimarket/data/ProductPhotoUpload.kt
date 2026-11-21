package com.example.agrimarket.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.agrimarket.R
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

private const val MAX_EDGE_PX = 1600
private const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024

/** Decodes and compresses a picked or captured photo off the main thread. */
internal suspend fun prepareProductPhotoBytes(context: Context, uri: Uri): ByteArray =
    withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException(appContext.getString(R.string.product_photo_open_error))
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException(appContext.getString(R.string.product_photo_invalid_error))
        }

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_EDGE_PX || bounds.outHeight / sampleSize > MAX_EDGE_PX) {
            sampleSize *= 2
        }
        val bitmap = resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(
                input,
                null,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            )
        } ?: throw IOException(appContext.getString(R.string.product_photo_decode_error))

        val rotation = runCatching {
            val orientation = resolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_UNDEFINED
                )
            } ?: ExifInterface.ORIENTATION_UNDEFINED
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                ExifInterface.ORIENTATION_TRANSPOSE -> 90
                ExifInterface.ORIENTATION_TRANSVERSE -> 270
                else -> 0
            }
        }.getOrDefault(0)
        val orientedBitmap = if (rotation == 0) {
            bitmap
        } else {
            Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.width,
                bitmap.height,
                Matrix().apply { postRotate(rotation.toFloat()) },
                true
            ).also { if (it !== bitmap) bitmap.recycle() }
        }

        try {
            var quality = 86
            var bytes: ByteArray
            do {
                val output = ByteArrayOutputStream()
                if (!orientedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    throw IOException(appContext.getString(R.string.product_photo_compress_error))
                }
                bytes = output.toByteArray()
                quality -= 8
            } while (bytes.size > MAX_UPLOAD_BYTES && quality >= 62)

            if (bytes.size > MAX_UPLOAD_BYTES) {
                throw IOException(appContext.getString(R.string.product_photo_size_error))
            }

            bytes
        } finally {
            orientedBitmap.recycle()
        }
    }

/** Keeps the legacy PHP multipart endpoint compatible with the shared image processing path. */
internal suspend fun prepareProductPhotoPart(context: Context, uri: Uri): MultipartBody.Part {
    val body = prepareProductPhotoBytes(context, uri)
        .toRequestBody("image/jpeg".toMediaType())
    return MultipartBody.Part.createFormData("image", "product-photo.jpg", body)
}
