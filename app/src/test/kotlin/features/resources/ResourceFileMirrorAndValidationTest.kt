// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.resources

import features.resources.runtime.isRetryableHttpCode
import features.resources.runtime.looksLikeHtmlErrorPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceFileMirrorAndValidationTest {
    @Test
    fun resourceFileMirrorUrls_returnsJsDelivrFallbacksForBuiltInAndRawUrls() {
        val geoIpMirrors = resourceFileMirrorUrls(ResourceFileLoyalsoldierGeoIpUrl)
        assertTrue(geoIpMirrors.any { it.contains("cdn.jsdelivr.net") && it.endsWith("/geoip.dat") })
        assertFalse(geoIpMirrors.contains(ResourceFileLoyalsoldierGeoIpUrl))

        val cidrMirrors = resourceFileMirrorUrls(ResourceFileDirectCidrIpv4Url)
        assertTrue(cidrMirrors.any { it.contains("jsdelivr.net") && it.endsWith("/chnroute.txt") })

        val customRaw = "https://raw.githubusercontent.com/example/rules/main/custom.dat"
        assertEquals(
            listOf("https://cdn.jsdelivr.net/gh/example/rules@main/custom.dat"),
            resourceFileMirrorUrls(customRaw),
        )
    }

    @Test
    fun isRetryableHttpCode_retriesWafRateLimitAndServerErrors() {
        assertTrue(isRetryableHttpCode(403))
        assertTrue(isRetryableHttpCode(408))
        assertTrue(isRetryableHttpCode(429))
        assertTrue(isRetryableHttpCode(502))
        assertTrue(isRetryableHttpCode(503))
        assertFalse(isRetryableHttpCode(404))
        assertFalse(isRetryableHttpCode(200))
    }

    @Test
    fun looksLikeHtmlErrorPayload_rejectsHtmlForDatFilesOnly() {
        val html = "<!DOCTYPE html><html><body>Blocked</body></html>".toByteArray()
        assertTrue(looksLikeHtmlErrorPayload(html, html.size, "geoip.dat"))
        assertFalse(looksLikeHtmlErrorPayload(html, html.size, "direct-cidr-v4.txt"))

        val binaryDat = byteArrayOf(0x0A, 0x10, 0x08, 0x01, 0x12, 0x02, 0x43, 0x4E)
        assertFalse(looksLikeHtmlErrorPayload(binaryDat, binaryDat.size, "geoip.dat"))
    }
}
