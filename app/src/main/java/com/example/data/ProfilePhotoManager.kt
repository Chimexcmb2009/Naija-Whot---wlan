package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Compresses, crops, saves, and caches profile photos locally so they can be
 * shared over Local Wi-Fi Hotspot AND Online Firestore with minimal data usage.
 */
object ProfilePhotoManager {
    private const val LOCAL_PHOTO_FILE = "my_profile_photo.jpg"
    private const val PEER_CACHE_DIR = "peer_photos"
    private const val TARGET_SIZE_PX = 160
    private const val JPEG_QUALITY = 72

    fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Crops a bitmap using normalized center offset (-1..1) and zoom (>= 1f),
     * then scales cleanly to a lightweight square thumbnail.
     */
    fun cropAndScaleSquare(
        source: Bitmap,
        zoom: Float = 1f,
        offsetXFraction: Float = 0f,
        offsetYFraction: Float = 0f,
        targetSize: Int = TARGET_SIZE_PX
    ): Bitmap {
        val safeZoom = zoom.coerceIn(1f, 3.5f)
        val minDim = min(source.width, source.height).toFloat()
        val cropSize = (minDim / safeZoom).toInt().coerceAtLeast(32)
        val maxShiftX = (source.width - cropSize) / 2f
        val maxShiftY = (source.height - cropSize) / 2f
        val centerX = source.width / 2f + offsetXFraction.coerceIn(-1f, 1f) * maxShiftX
        val centerY = source.height / 2f + offsetYFraction.coerceIn(-1f, 1f) * maxShiftY
        val left = (centerX - cropSize / 2f).toInt().coerceIn(0, (source.width - cropSize).coerceAtLeast(0))
        val top = (centerY - cropSize / 2f).toInt().coerceIn(0, (source.height - cropSize).coerceAtLeast(0))
        val cropped = Bitmap.createBitmap(source, left, top, cropSize, cropSize)
        return Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
    }

    fun saveLocalProfilePhoto(context: Context, bitmap: Bitmap): Pair<String, String> {
        val file = File(context.filesDir, LOCAL_PHOTO_FILE)
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
        val bytes = baos.toByteArray()
        FileOutputStream(file).use { it.write(bytes) }
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return file.absolutePath to base64
    }

    fun loadLocalProfilePhotoBase64(context: Context): String? {
        val file = File(context.filesDir, LOCAL_PHOTO_FILE)
        if (!file.exists()) return null
        return try {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun deleteLocalProfilePhoto(context: Context) {
        try {
            File(context.filesDir, LOCAL_PHOTO_FILE).delete()
        } catch (_: Exception) {
        }
    }

    fun cachePeerPhoto(context: Context, peerId: String, base64: String) {
        try {
            val safeId = peerId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val dir = File(context.cacheDir, PEER_CACHE_DIR).apply { mkdirs() }
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            File(dir, "$safeId.jpg").writeBytes(bytes)
        } catch (_: Exception) {
        }
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
