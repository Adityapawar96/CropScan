package com.example.cropscan.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object ImageUtils {
    private const val THUMBS_DIR = "scan_thumbs"
    private const val AVATARS_DIR = "profile_avatars"

    fun createScanImageContentValues(timestampMs: Long = System.currentTimeMillis()): ContentValues {
        return ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "crop_scan_$timestampMs.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CropScan")
            }
        }
    }

    fun createImageUri(context: Context): Uri? {
        return context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            createScanImageContentValues()
        )
    }

    /**
     * Produces a compact (~10-20 KB) JPEG thumbnail for free-tier Firestore sync.
     */
    fun createCompressedThumbnailBytes(
        context: Context,
        imageUriString: String,
        maxSizePx: Int = 240,
        maxBytes: Int = 45_000
    ): ByteArray? {
        if (imageUriString.isBlank()) return null
        val uri = Uri.parse(imageUriString)
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (
                bounds.outWidth / sampleSize > maxSizePx * 2 ||
                bounds.outHeight / sampleSize > maxSizePx * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotated = rotateIfNeeded(context, uri, decoded)
            val largest = max(rotated.width, rotated.height)
            val scaled = if (largest > maxSizePx) {
                val ratio = maxSizePx.toFloat() / largest.toFloat()
                val w = (rotated.width * ratio).roundToInt().coerceAtLeast(1)
                val h = (rotated.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rotated, w, h, true).also {
                    if (rotated !== decoded) rotated.recycle()
                }
            } else {
                rotated
            }

            if (decoded !== scaled && decoded !== rotated) decoded.recycle()

            var quality = 62
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 12
            } while (bytes.size > maxBytes && quality >= 26)

            scaled.recycle()
            bytes
        }.getOrNull()
    }

    fun saveRestoredThumbnail(context: Context, cloudId: String, bytes: ByteArray): String? {
        if (cloudId.isBlank() || bytes.isEmpty()) return null
        return runCatching {
            val dir = File(context.filesDir, THUMBS_DIR).apply { if (!exists()) mkdirs() }
            val file = File(dir, "$cloudId.jpg")
            file.writeBytes(bytes)
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    fun saveProfileAvatarBytes(context: Context, uid: String, bytes: ByteArray): String? {
        if (uid.isBlank() || bytes.isEmpty()) return null
        return runCatching {
            val dir = File(context.filesDir, AVATARS_DIR).apply { if (!exists()) mkdirs() }
            dir.listFiles { f -> f.name.startsWith("avatar_${uid}_") }?.forEach { it.delete() }
            val file = File(dir, "avatar_${uid}_${System.currentTimeMillis()}.jpg")
            file.writeBytes(bytes)
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    fun deleteLocalThumbnailIfOwned(context: Context, imagePath: String) {
        if (imagePath.isBlank()) return
        runCatching {
            val uri = Uri.parse(imagePath)
            if (uri.scheme == "file") {
                val path = uri.path ?: return
                val thumbsRoot = File(context.filesDir, THUMBS_DIR).canonicalPath
                val target = File(path)
                if (target.canonicalPath.startsWith(thumbsRoot)) {
                    target.delete()
                }
            }
        }
    }

    private fun rotateIfNeeded(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
