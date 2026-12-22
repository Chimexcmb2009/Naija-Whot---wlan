package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.min

/**
 * Compresses, crops, saves, and caches profile photos locally so they work
 * 100% offline, share over Local Wi-Fi Hotspot, and sync via Cloudinary when online.
 */
object ProfilePhotoManager {
    private const val LOCAL_PHOTO_FILE = "my_profile_photo.jpg"
    private const val PEER_CACHE_DIR = "peer_photos"
    private const val REMOTE_CACHE_DIR = "remote_avatar_cache"
    private const val TARGET_SIZE_PX = 160
    private const val JPEG_QUALITY = 76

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

    fun loadLocalProfilePhotoBytes(context: Context): ByteArray? {
        val file = File(context.filesDir, LOCAL_PHOTO_FILE)
        if (!file.exists()) return null
        return try {
            file.readBytes().takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun loadLocalProfilePhotoBase64(context: Context): String? {
        val bytes = loadLocalProfilePhotoBytes(context) ?: return null
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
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

    fun remoteCacheFile(context: Context, url: String): File {
        val dir = File(context.cacheDir, REMOTE_CACHE_DIR).apply { mkdirs() }
        val key = sha256Short(url.trim())
        return File(dir, "$key.jpg")
    }

    fun loadCachedRemoteBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        val file = remoteCacheFile(context, url)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun cacheRemotePhotoBytes(context: Context, url: String, bytes: ByteArray): Bitmap? {
        if (url.isBlank() || bytes.isEmpty()) return null
        return try {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            remoteCacheFile(context, url).writeBytes(bytes)
            bmp
        } catch (_: Exception) {
            null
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

    fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
