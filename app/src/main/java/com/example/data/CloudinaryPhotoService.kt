package com.example.data

import android.content.Context
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID

/**
 * Public, non-secret Cloudinary settings for the free tier.
 * Never store Cloudinary API secrets or private credentials in the Android APK.
 */
data class CloudinaryConfig(
    val cloudName: String = "",
    val signingEndpoint: String = "",
    val unsignedUploadPreset: String = ""
) {
    val hasCloudName: Boolean get() = cloudName.isNotBlank() && CLOUD_NAME_REGEX.matches(cloudName)
    val hasSigningEndpoint: Boolean get() = isValidHttpsUrl(signingEndpoint)
    val hasUnsignedPreset: Boolean get() = unsignedUploadPreset.isNotBlank()

    val isSignedModeReady: Boolean get() = hasCloudName && hasSigningEndpoint
    val isUnsignedModeReady: Boolean get() = hasCloudName && hasUnsignedPreset
    val isConfigured: Boolean get() = isSignedModeReady || isUnsignedModeReady

    companion object {
        private val CLOUD_NAME_REGEX = Regex("^[a-zA-Z0-9_-]{2,64}$")

        fun fromContext(context: Context): CloudinaryConfig = CloudinaryConfig(
            cloudName = context.getString(R.string.cloudinary_cloud_name).trim(),
            signingEndpoint = context.getString(R.string.cloudinary_signing_endpoint).trim(),
            unsignedUploadPreset = context.getString(R.string.cloudinary_unsigned_upload_preset).trim()
        )

        fun isValidHttpsUrl(raw: String?): Boolean {
            if (raw.isNullOrBlank() || raw.length > 512) return false
            return try {
                val uri = URI(raw.trim())
                uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
            } catch (_: Exception) {
                false
            }
        }

        fun isValidCloudinaryUrl(raw: String?): Boolean {
            if (!isValidHttpsUrl(raw)) return false
            val host = try { URI(raw!!.trim()).host?.lowercase() } catch (_: Exception) { null } ?: return false
            return host == "res.cloudinary.com" || host.endsWith(".cloudinary.com")
        }
    }
}

sealed interface CloudinaryUploadResult {
    data class Success(val secureUrl: String, val publicId: String) : CloudinaryUploadResult
    data object NotConfigured : CloudinaryUploadResult
    data object Offline : CloudinaryUploadResult
    data class Error(val message: String) : CloudinaryUploadResult
}

data class SignedUploadPayload(
    val signature: String,
    val timestamp: String,
    val apiKey: String,
    val folder: String,
    val publicId: String,
    val cloudName: String? = null
)

/**
 * Zero-secret Cloudinary uploader using Android's built-in HttpURLConnection.
 * Prefers backend signed uploads so CLOUDINARY_API_SECRET stays strictly server-side.
 * Falls back to a restricted unsigned upload preset only if explicitly configured.
 */
object CloudinaryPhotoService {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 18_000
    private const val DEFAULT_FOLDER = "naija_whot/avatars"
    private const val MAX_IMAGE_BYTES = 2 * 1024 * 1024 // 2 MB cap

    fun parseSigningResponse(json: String): SignedUploadPayload? = try {
        val obj = JSONObject(json)
        val signature = obj.optString("signature").trim()
        val timestamp = obj.optString("timestamp").trim()
        val apiKey = obj.optString("api_key").trim()
        val folder = obj.optString("folder", DEFAULT_FOLDER).trim().ifEmpty { DEFAULT_FOLDER }
        val publicId = obj.optString("public_id").trim()
        val cloudName = obj.optString("cloud_name").trim().takeIf { it.isNotEmpty() }
        if (signature.isEmpty() || timestamp.isEmpty() || apiKey.isEmpty()) null
        else SignedUploadPayload(
            signature = signature,
            timestamp = timestamp,
            apiKey = apiKey,
            folder = folder,
            publicId = publicId,
            cloudName = cloudName
        )
    } catch (_: Exception) {
        null
    }

    fun parseUploadResponse(json: String): Pair<String, String>? = try {
        val obj = JSONObject(json)
        val secureUrl = obj.optString("secure_url").trim()
        val publicId = obj.optString("public_id").trim()
        if (CloudinaryConfig.isValidCloudinaryUrl(secureUrl)) {
            secureUrl to publicId
        } else null
    } catch (_: Exception) {
        null
    }

    fun buildUploadUrl(cloudName: String): String =
        "https://api.cloudinary.com/v1_1/${cloudName.trim()}/image/upload"

    suspend fun uploadProfilePhoto(
        jpegBytes: ByteArray,
        playerKey: String,
        config: CloudinaryConfig,
        isOnline: Boolean,
        firebaseIdToken: String? = null
    ): CloudinaryUploadResult = withContext(Dispatchers.IO) {
        if (!isOnline) return@withContext CloudinaryUploadResult.Offline
        if (!config.isConfigured) return@withContext CloudinaryUploadResult.NotConfigured
        if (jpegBytes.isEmpty() || jpegBytes.size > MAX_IMAGE_BYTES) {
            return@withContext CloudinaryUploadResult.Error("Profile photo must be under 2 MB.")
        }

        val safePublicId = "player_" + playerKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifEmpty { "guest" }

        try {
            if (config.isSignedModeReady) {
                val signed = requestSignatureFromBackend(
                    endpoint = config.signingEndpoint,
                    folder = DEFAULT_FOLDER,
                    publicId = safePublicId,
                    firebaseIdToken = firebaseIdToken
                ) ?: return@withContext CloudinaryUploadResult.Error("Signing server did not return a valid signature.")

                val targetCloud = signed.cloudName?.takeIf { it.isNotBlank() } ?: config.cloudName
                val fields = linkedMapOf(
                    "api_key" to signed.apiKey,
                    "timestamp" to signed.timestamp,
                    "signature" to signed.signature,
                    "folder" to signed.folder
                )
                if (signed.publicId.isNotBlank()) {
                    fields["public_id"] = signed.publicId
                }
                return@withContext executeMultipartUpload(
                    uploadUrl = buildUploadUrl(targetCloud),
                    fields = fields,
                    jpegBytes = jpegBytes
                )
            } else {
                val fields = linkedMapOf(
                    "upload_preset" to config.unsignedUploadPreset,
                    "folder" to DEFAULT_FOLDER
                )
                return@withContext executeMultipartUpload(
                    uploadUrl = buildUploadUrl(config.cloudName),
                    fields = fields,
                    jpegBytes = jpegBytes
                )
            }
        } catch (e: Exception) {
            CloudinaryUploadResult.Error(e.message ?: "Upload failed. Photo remains saved locally.")
        }
    }

    private fun requestSignatureFromBackend(
        endpoint: String,
        folder: String,
        publicId: String,
        firebaseIdToken: String?
    ): SignedUploadPayload? {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            if (!firebaseIdToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $firebaseIdToken")
            }
        }
        return try {
            val body = JSONObject().apply {
                put("folder", folder)
                put("public_id", publicId)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
            if (code in 200..299) parseSigningResponse(text) else null
        } finally {
            conn.disconnect()
        }
    }

    private fun executeMultipartUpload(
        uploadUrl: String,
        fields: Map<String, String>,
        jpegBytes: ByteArray
    ): CloudinaryUploadResult {
        val boundary = "----NaijaWhot${UUID.randomUUID().toString().replace("-", "")}"
        val lineEnd = "\r\n"
        val conn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            DataOutputStream(conn.outputStream).use { out ->
                fields.forEach { (name, value) ->
                    out.writeBytes("--$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes(lineEnd)
                }
                out.writeBytes("--$boundary$lineEnd")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"avatar.jpg\"$lineEnd")
                out.writeBytes("Content-Type: image/jpeg$lineEnd$lineEnd")
                out.write(jpegBytes)
                out.writeBytes(lineEnd)
                out.writeBytes("--$boundary--$lineEnd")
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.use { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
            if (code in 200..299) {
                val parsed = parseUploadResponse(responseText)
                if (parsed != null) {
                    CloudinaryUploadResult.Success(secureUrl = parsed.first, publicId = parsed.second)
                } else {
                    CloudinaryUploadResult.Error("Invalid response received from Cloudinary.")
                }
            } else {
                val errMsg = try {
                    JSONObject(responseText).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) {
                    ""
                }.ifBlank { "Upload rejected (HTTP $code)." }
                CloudinaryUploadResult.Error(errMsg)
            }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadImageBytes(rawUrl: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!CloudinaryConfig.isValidHttpsUrl(rawUrl)) return@withContext null
        val conn = try {
            (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
            }
        } catch (_: Exception) {
            return@withContext null
        }
        try {
            if (conn.responseCode !in 200..299) return@withContext null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) null else bytes
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
