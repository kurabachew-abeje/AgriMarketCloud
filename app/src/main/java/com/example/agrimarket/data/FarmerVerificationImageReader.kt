package com.example.agrimarket.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocumentUpload
import java.io.ByteArrayOutputStream
import java.io.IOException

private const val MAX_VERIFICATION_IMAGE_BYTES = 5 * 1024 * 1024

/** Reads and validates a selected source image before account creation or upload. */
internal fun readFarmerVerificationImage(
    context: Context,
    document: FarmerVerificationDocument,
    uriString: String
): FarmerVerificationDocumentUpload {
    val uri = Uri.parse(uriString)
    val resolver = context.contentResolver
    val advertisedSize = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
    }.getOrNull() ?: -1L
    if (advertisedSize > MAX_VERIFICATION_IMAGE_BYTES) {
        throw IOException("${document.title}: the image must be 5 MB or smaller.")
    }

    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_VERIFICATION_IMAGE_BYTES) {
                throw IOException("${document.title}: the image must be 5 MB or smaller.")
            }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IOException("${document.title}: this image could not be opened.")

    if (bytes.isEmpty()) throw IOException("${document.title}: choose a non-empty image.")

    val detected = when {
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() ->
            "jpg" to "image/jpeg"
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(
            byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        ) -> "png" to "image/png"
        bytes.size >= 12 &&
            bytes.copyOfRange(0, 4).contentEquals("RIFF".toByteArray()) &&
            bytes.copyOfRange(8, 12).contentEquals("WEBP".toByteArray()) -> "webp" to "image/webp"
        else -> throw IOException("${document.title}: use a JPEG, PNG, or WebP image.")
    }

    val declaredMime = resolver.getType(uri)?.lowercase()?.let {
        if (it == "image/jpg" || it == "image/pjpeg") "image/jpeg" else it
    }
    if (declaredMime != null && declaredMime != detected.second) {
        throw IOException("${document.title}: the selected file is not a valid ${detected.first.uppercase()} image.")
    }

    val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dimensions)
    if (dimensions.outWidth <= 0 || dimensions.outHeight <= 0) {
        throw IOException("${document.title}: the selected image could not be decoded.")
    }

    return FarmerVerificationDocumentUpload(document, detected.first, bytes)
}
