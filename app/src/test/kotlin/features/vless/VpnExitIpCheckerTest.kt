// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnExitIpCheckerTest {
    @Test
    fun isValidIpLiteral_acceptsIpv4AndIpv6AndRejectsInvalid() {
        assertTrue(VpnExitIpChecker.isValidIpLiteral("104.28.212.14"))
        assertTrue(VpnExitIpChecker.isValidIpLiteral("2606:4700:4700::1111"))
        assertFalse(VpnExitIpChecker.isValidIpLiteral("999.1.1.1"))
        assertFalse(VpnExitIpChecker.isValidIpLiteral("<html>error</html>"))
        assertFalse(VpnExitIpChecker.isValidIpLiteral(""))
    }

    @Test
    fun parseExitIpResponse_handlesIpinfoIpifyPlainTextAndCloudflareTrace() {
        val ipinfo = VpnExitIpChecker.parseExitIpResponse(
            url = "https://ipinfo.io/json",
            body = """{"ip":"185.220.101.4","city":"Singapore","country":"SG","org":"AS13335 Cloudflare, Inc."}""",
            viaLocalProxy = true,
        )!!
        assertEquals("185.220.101.4", ipinfo.ip)
        assertEquals("SG", ipinfo.countryCode)
        assertEquals("Singapore", ipinfo.city)
        assertEquals("Cloudflare, Inc.", ipinfo.org)
        assertTrue(ipinfo.viaLocalProxy)

        val ipify = VpnExitIpChecker.parseExitIpResponse(
            url = "https://api.ipify.org?format=json",
            body = """{"ip":"45.121.90.9"}""",
            viaLocalProxy = false,
        )!!
        assertEquals("45.121.90.9", ipify.ip)
        assertFalse(ipify.viaLocalProxy)

        val trace = VpnExitIpChecker.parseExitIpResponse(
            url = "https://1.1.1.1/cdn-cgi/trace",
            body = "fl=12f\nip=203.0.113.7\nloc=sg\n",
            viaLocalProxy = true,
        )!!
        assertEquals("203.0.113.7", trace.ip)
        assertEquals("SG", trace.countryCode)

        val plain = VpnExitIpChecker.parseExitIpResponse(
            url = "https://ifconfig.me/ip",
            body = "198.51.100.22\n",
            viaLocalProxy = true,
        )!!
        assertEquals("198.51.100.22", plain.ip)

        assertNull(VpnExitIpChecker.parseExitIpResponse("https://ifconfig.me/ip", "<html>bad</html>", false))
    }
}
