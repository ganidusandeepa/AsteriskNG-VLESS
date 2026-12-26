// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.proxy.server.model

import features.vless.parseAndValidateVlessUri
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VlessInsecureTlsImportTest {
    @Test
    fun parseVless_autoStripsInsecureFlagsAndInfersVcnWhenSniDiffersFromHost() {
        val uri = "vless://00000000-0000-4000-8000-000000000001@example-node.site:443" +
            "?path=%2F&security=tls&encryption=none&insecure=1&host=example-node.site" +
            "&fp=chrome&type=ws&allowInsecure=1&sni=youtube.com#Test-Sg"

        val parsed = parseAndValidateVlessUri(uri).getOrThrow()
        assertEquals("tls", parsed.parms.security)
        assertEquals("youtube.com", parsed.parms.sni)
        assertEquals("example-node.site", parsed.parms.vcn)
        assertEquals("example-node.site", parsed.parms.host)
        assertEquals("websocket", parsed.parms.type)

        val streamSettings = parsed.toXrayOutbound("proxy").streamSettings!!
        val tlsSettings = streamSettings["tlsSettings"]!!.jsonObject
        assertFalse(tlsSettings.containsKey("allowInsecure"))
        assertEquals("youtube.com", tlsSettings["serverName"]!!.jsonPrimitive.content)
        assertEquals("example-node.site", tlsSettings["verifyPeerCertByName"]!!.jsonPrimitive.content)
    }

    @Test
    fun parseVless_preservesExplicitPcsWithoutOverridingWithVcn() {
        val fakePin = "a".repeat(64)
        val uri = "vless://00000000-0000-4000-8000-000000000001@example-node.site:443" +
            "?security=tls&allowInsecure=1&sni=youtube.com&pcs=$fakePin#Pinned"

        val parsed = parseAndValidateVlessUri(uri).getOrThrow()
        assertEquals(fakePin, parsed.parms.pcs)
        assertTrue(parsed.parms.vcn.isNullOrBlank())
    }

    @Test
    fun parseVless_stripsInsecureFlagsEvenWhenSniMatchesHost() {
        val uri = "vless://00000000-0000-4000-8000-000000000001@example-node.site:443" +
            "?security=tls&insecure=1&sni=example-node.site#SameHost"

        val parsed = parseAndValidateVlessUri(uri).getOrThrow()
        assertEquals("example-node.site", parsed.parms.sni)
        assertTrue(parsed.parms.vcn.isNullOrBlank())
    }
}
