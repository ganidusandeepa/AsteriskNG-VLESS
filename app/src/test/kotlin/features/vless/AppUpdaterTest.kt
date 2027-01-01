package features.vless

import features.vless.updater.formatBytesCompact
import features.vless.updater.isUpdateAvailable
import features.vless.updater.parseUpdateManifest
import features.vless.updater.verifyFileSha256
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class AppUpdaterTest {

    @Test
    fun parsesCompactVersionManifest() {
        val raw = """
            {
              "versionName": "1.5.10-vless",
              "versionCode": 450,
              "apkUrl": "https://raw.githubusercontent.com/ganidusandeepa/AsteriskNG-VLESS/apk/AsteriskNG-arm64-v8a-release.apk",
              "sha256": "ABCDEF0123456789",
              "sizeBytes": 26409612,
              "changelog": "- Added updater\n- Updated bpf2socks"
            }
        """.trimIndent()
        val manifest = parseUpdateManifest(raw).getOrThrow()
        assertEquals("1.5.10-vless", manifest.versionName)
        assertEquals(450, manifest.versionCode)
        assertEquals("abcdef0123456789", manifest.sha256)
        assertEquals(26409612L, manifest.sizeBytes)
        assertTrue(manifest.changelog.contains("Added updater"))
    }

    @Test
    fun parsesGithubReleasePayloadPickingArm64Asset() {
        val raw = """
            {
              "tag_name": "v1.6.0",
              "body": "Release notes",
              "published_at": "2027-01-02T00:00:00Z",
              "assets": [
                {
                  "name": "app-armeabi-v7a-release.apk",
                  "browser_download_url": "https://example.com/v7a.apk",
                  "size": 100
                },
                {
                  "name": "AsteriskNG-arm64-v8a-release.apk",
                  "browser_download_url": "https://example.com/arm64.apk",
                  "size": 25000000,
                  "digest": "sha256:1234abcd"
                }
              ]
            }
        """.trimIndent()
        val manifest = parseUpdateManifest(raw).getOrThrow()
        assertEquals("1.6.0", manifest.versionName)
        assertEquals("https://example.com/arm64.apk", manifest.apkUrl)
        assertEquals("1234abcd", manifest.sha256)
        assertEquals(25000000L, manifest.sizeBytes)
    }

    @Test
    fun comparesVersionCodeAndSemverProperly() {
        val newerCode = parseUpdateManifest(
            """{"versionName":"1.5.9-vless","versionCode":200,"apkUrl":"https://example.com/a.apk"}""",
        ).getOrThrow()
        assertTrue(isUpdateAvailable("1.5.9-vless", 150, newerCode))
        assertFalse(isUpdateAvailable("1.5.9-vless", 200, newerCode))
        assertFalse(isUpdateAvailable("1.5.9-vless", 210, newerCode))

        val newerSemver = parseUpdateManifest(
            """{"versionName":"1.5.10","versionCode":0,"apkUrl":"https://example.com/a.apk"}""",
        ).getOrThrow()
        assertTrue(isUpdateAvailable("1.5.9-vless", 150, newerSemver))
        assertFalse(isUpdateAvailable("1.6.0", 150, newerSemver))
    }

    @Test
    fun verifiesFileSha256Checksum() {
        val tmp = File.createTempFile("upd-test", ".bin")
        try {
            val payload = "asteriskng-updater-check".toByteArray()
            tmp.writeBytes(payload)
            val expected = MessageDigest.getInstance("SHA-256")
                .digest(payload)
                .joinToString("") { "%02x".format(it) }
            assertTrue(verifyFileSha256(tmp, expected))
            assertTrue(verifyFileSha256(tmp, ""))
            assertFalse(verifyFileSha256(tmp, "deadbeef"))
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun formatsBytesCompactly() {
        assertEquals("0 B", formatBytesCompact(0L))
        assertEquals("512 B", formatBytesCompact(512L))
        assertEquals("4 KB", formatBytesCompact(4096L))
        assertEquals("2.50 MB", formatBytesCompact((2.5 * 1024 * 1024).toLong()))
    }
}
