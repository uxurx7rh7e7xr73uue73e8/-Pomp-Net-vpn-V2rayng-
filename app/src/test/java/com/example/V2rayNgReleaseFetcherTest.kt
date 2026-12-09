package com.example

import com.example.core.V2rayNgReleaseFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V2rayNgReleaseFetcherTest {

    private val sampleOfficialReleaseJson = """
        {
          "tag_name": "2.3.15",
          "name": "",
          "draft": false,
          "prerelease": false,
          "published_at": "2026-11-01T06:59:32Z",
          "html_url": "https://github.com/2dust/v2rayNG/releases/tag/2.3.15",
          "body": "Update Xray-core and fix routing rules.",
          "assets": [
            {
              "name": "v2rayNG_2.3.15-fdroid_arm64-v8a.apk",
              "state": "uploaded",
              "size": 32462388,
              "digest": "sha256:00062932a45dfa609c40f02bc7af4753dc9b4811da7ebf675804d66948a6ebd9",
              "browser_download_url": "https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15-fdroid_arm64-v8a.apk"
            },
            {
              "name": "v2rayNG_2.3.15_arm64-v8a.apk",
              "state": "uploaded",
              "size": 32462468,
              "digest": "sha256:ec53590f042ebb3998169506164ca72eeb84de938d6ed8e888d3b10031f548e3",
              "browser_download_url": "https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15_arm64-v8a.apk"
            },
            {
              "name": "v2rayNG_2.3.15_arm64-v8a.apk.sig",
              "state": "uploaded",
              "size": 171,
              "browser_download_url": "https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15_arm64-v8a.apk.sig"
            },
            {
              "name": "v2rayNG_2.3.15_universal.apk",
              "state": "uploaded",
              "size": 71869497,
              "digest": "sha256:561df11add49967981e4393db30344fea6ee76b72fca052db9a8114fb0ba9d7d",
              "browser_download_url": "https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15_universal.apk"
            },
            {
              "name": "spoofed_untrusted.apk",
              "state": "uploaded",
              "size": 10000,
              "digest": "sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
              "browser_download_url": "https://evil.example.com/fake.apk"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parseReleaseJson selects verified standard arm64-v8a apk and filters untrusted URLs`() {
        val info = V2rayNgReleaseFetcher.parseReleaseJson(
            jsonBody = sampleOfficialReleaseJson,
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a")
        )

        assertEquals("2.3.15", info.versionTag)
        assertEquals("v2rayNG 2.3.15", info.versionName)
        assertFalse(info.isPrerelease)

        // Spoofed URL must be filtered out
        assertTrue(info.availableApks.none { it.name == "spoofed_untrusted.apk" })
        assertEquals(3, info.availableApks.size)

        val preferred = info.preferredApk
        assertNotNull(preferred)
        assertEquals("v2rayNG_2.3.15_arm64-v8a.apk", preferred!!.name)
        assertEquals("arm64-v8a", preferred.abi)
        assertFalse(preferred.isFdroid)
        assertEquals(
            "ec53590f042ebb3998169506164ca72eeb84de938d6ed8e888d3b10031f548e3",
            preferred.cleanSha256Hex
        )
        assertEquals(
            "https://github.com/2dust/v2rayNG/releases/download/2.3.15/v2rayNG_2.3.15_arm64-v8a.apk.sig",
            preferred.signatureUrl
        )
    }

    @Test
    fun `parseReleaseJson falls back to universal apk when device ABI has no direct match`() {
        val info = V2rayNgReleaseFetcher.parseReleaseJson(
            jsonBody = sampleOfficialReleaseJson,
            supportedAbis = listOf("riscv64")
        )

        assertEquals("v2rayNG_2.3.15_universal.apk", info.preferredApk?.name)
    }

    @Test(expected = IllegalStateException::class)
    fun `parseReleaseJson rejects draft releases`() {
        val draftJson = """{"tag_name": "2.4.0", "draft": true, "assets": []}"""
        V2rayNgReleaseFetcher.parseReleaseJson(draftJson)
    }

    @Test
    fun `verifyFileSha256 matches real cryptographic digest and rejects tampering`() {
        val tempFile = File.createTempFile("v2rayng_verify_", ".apk")
        try {
            val payload = "PK\u0003\u0004verified-xray-binary-content".toByteArray()
            tempFile.writeBytes(payload)

            val shaHex = MessageDigest.getInstance("SHA-256")
                .digest(payload)
                .joinToString("") { "%02x".format(it) }

            assertTrue(V2rayNgReleaseFetcher.verifyFileSha256(tempFile, "sha256:$shaHex"))
            assertFalse(
                V2rayNgReleaseFetcher.verifyFileSha256(
                    tempFile,
                    "sha256:0000000000000000000000000000000000000000000000000000000000000000"
                )
            )
            assertNull(
                V2rayNgReleaseFetcher.parseReleaseJson("""{"tag_name":"1.0","assets":[]}""").preferredApk
            )
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `isNewerVersion compares semantic version tags accurately`() {
        assertTrue(V2rayNgReleaseFetcher.isNewerVersion("1.10.0", "2.3.15"))
        assertTrue(V2rayNgReleaseFetcher.isNewerVersion("v2.3.14", "v2.3.15"))
        assertFalse(V2rayNgReleaseFetcher.isNewerVersion("2.3.15", "2.3.15"))
        assertFalse(V2rayNgReleaseFetcher.isNewerVersion("2.4.0", "2.3.15"))
    }
}
