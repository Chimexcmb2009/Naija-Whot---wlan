package com.example

import com.example.data.CloudinaryConfig
import com.example.data.CloudinaryPhotoService
import com.example.data.CloudinaryUploadResult
import com.example.data.ProfilePhotoManager
import com.example.game.PlayerState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CloudinaryPhotoServiceTest {

    @Test
    fun configValidation_enforcesHttpsAndNoSecrets() {
        val empty = CloudinaryConfig()
        assertFalse(empty.isConfigured)
        assertFalse(empty.isSignedModeReady)
        assertFalse(empty.isUnsignedModeReady)

        val signed = CloudinaryConfig(
            cloudName = "my-naija-whot",
            signingEndpoint = "https://signer.example.com/sign-upload"
        )
        assertTrue(signed.isConfigured)
        assertTrue(signed.isSignedModeReady)

        val insecure = CloudinaryConfig(
            cloudName = "my-naija-whot",
            signingEndpoint = "http://signer.example.com/sign-upload"
        )
        assertFalse(insecure.isSignedModeReady)

        val unsigned = CloudinaryConfig(
            cloudName = "my_cloud",
            unsignedUploadPreset = "whot_avatars_public"
        )
        assertTrue(unsigned.isConfigured)
        assertTrue(unsigned.isUnsignedModeReady)
    }

    @Test
    fun cloudinaryUrlValidation_acceptsOnlyHttpsCloudinaryHosts() {
        assertTrue(
            CloudinaryConfig.isValidCloudinaryUrl(
                "https://res.cloudinary.com/demo/image/upload/v1/naija_whot/avatars/p1.jpg"
            )
        )
        assertFalse(
            CloudinaryConfig.isValidCloudinaryUrl(
                "http://res.cloudinary.com/demo/image/upload/v1/p1.jpg"
            )
        )
        assertFalse(
            CloudinaryConfig.isValidCloudinaryUrl("https://evil.example.com/avatar.jpg")
        )
        assertFalse(CloudinaryConfig.isValidCloudinaryUrl("https://res.cloudinary.com/" + "a".repeat(520)))
    }

    @Test
    fun uploadProfilePhoto_handlesOfflineAndUnconfiguredGracefully() = runTest {
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

        val offline = CloudinaryPhotoService.uploadProfilePhoto(
            jpegBytes = fakeJpeg,
            playerKey = "alice",
            config = CloudinaryConfig("demo", "https://signer.example.com/sign"),
            isOnline = false
        )
        assertEquals(CloudinaryUploadResult.Offline, offline)

        val unconfigured = CloudinaryPhotoService.uploadProfilePhoto(
            jpegBytes = fakeJpeg,
            playerKey = "alice",
            config = CloudinaryConfig(),
            isOnline = true
        )
        assertEquals(CloudinaryUploadResult.NotConfigured, unconfigured)
    }

    @Test
    fun parseSigningAndUploadResponses_extractExpectedFields() {
        val signingJson = """
            {
              "signature": "abc123sig",
              "timestamp": "1734800000",
              "api_key": "987654321",
              "folder": "naija_whot/avatars",
              "public_id": "player_u1",
              "cloud_name": "naija_cloud"
            }
        """.trimIndent()
        val parsedSig = CloudinaryPhotoService.parseSigningResponse(signingJson)
        assertNotNull(parsedSig)
        assertEquals("abc123sig", parsedSig?.signature)
        assertEquals("naija_cloud", parsedSig?.cloudName)

        assertNull(CloudinaryPhotoService.parseSigningResponse("""{"signature":""}"""))

        val uploadOk = """
            {
              "secure_url": "https://res.cloudinary.com/naija_cloud/image/upload/v1/player_u1.jpg",
              "public_id": "naija_whot/avatars/player_u1"
            }
        """.trimIndent()
        val parsedUp = CloudinaryPhotoService.parseUploadResponse(uploadOk)
        assertNotNull(parsedUp)
        assertEquals(
            "https://res.cloudinary.com/naija_cloud/image/upload/v1/player_u1.jpg",
            parsedUp?.first
        )

        val uploadBadHost = """
            {
              "secure_url": "https://attacker.invalid/avatar.jpg",
              "public_id": "bad"
            }
        """.trimIndent()
        assertNull(CloudinaryPhotoService.parseUploadResponse(uploadBadHost))
    }

    @Test
    fun playerStateJson_roundTripsOptionalPhotoUrl() {
        val url = "https://res.cloudinary.com/demo/image/upload/v1/p1.jpg"
        val player = PlayerState(
            id = "p1",
            name = "Adaeze",
            photoUrl = url
        )
        val restored = PlayerState.fromJson(player.toJson(includeHand = false))
        assertEquals(url, restored.photoUrl)
        assertTrue(ProfilePhotoManager.sha256Short(url).length == 32)
    }
}
