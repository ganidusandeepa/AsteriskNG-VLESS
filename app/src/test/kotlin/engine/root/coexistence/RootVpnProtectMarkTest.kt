// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.coexistence

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.int
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RootVpnProtectMarkTest {
    @Test
    fun addsProtectMarkToProxyAndDirectOutbounds_andSkipsBlockLoopbackDnsWireguard() {
        val input = """
            {
              "outbounds": [
                {"tag": "proxy", "protocol": "vless", "streamSettings": {"network": "ws", "sockopt": {"domainStrategy": "UseIPv4"}}},
                {"tag": "direct", "protocol": "freedom", "streamSettings": {"sockopt": {"domainStrategy": "UseIPv4"}}},
                {"tag": "block", "protocol": "freedom", "settings": {"firewall": [{"action": "block"}]}},
                {"tag": "dns-out", "protocol": "dns"},
                {"tag": "loop", "protocol": "loopback"},
                {"tag": "wg", "protocol": "wireguard"}
              ]
            }
        """.trimIndent()

        val root = Json.parseToJsonElement(input.withRootVpnProtectMark()).jsonObject
        val byTag = root["outbounds"]!!.jsonArray.associateBy {
            it.jsonObject["tag"]!!.jsonPrimitive.content
        }

        assertEquals(
            AndroidFwmarkProtectedFromVpn,
            byTag["proxy"]!!.jsonObject["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["mark"]!!.jsonPrimitive.int,
        )
        assertEquals(
            "UseIPv4",
            byTag["proxy"]!!.jsonObject["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["domainStrategy"]!!.jsonPrimitive.content,
        )
        assertEquals(
            AndroidFwmarkProtectedFromVpn,
            byTag["direct"]!!.jsonObject["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["mark"]!!.jsonPrimitive.int,
        )
        assertNull(byTag["block"]!!.jsonObject["streamSettings"])
        assertNull(byTag["dns-out"]!!.jsonObject["streamSettings"])
        assertNull(byTag["loop"]!!.jsonObject["streamSettings"])
        assertNull(byTag["wg"]!!.jsonObject["streamSettings"])
    }

    @Test
    fun preservesExplicitMark_andSkipsParentWithDialerProxy_andMarksXhttpDownloadAndUdpHop() {
        val input = """
            {
              "outbounds": [
                {"tag": "custom-mark", "protocol": "vless", "streamSettings": {"sockopt": {"mark": 65537}}},
                {"tag": "chained", "protocol": "vless", "streamSettings": {"sockopt": {"dialerProxy": "proxy"}}},
                {"tag": "xhttp", "protocol": "vless", "streamSettings": {"xhttpSettings": {"extra": {"downloadSettings": {"sockopt": {}}}}}},
                {"tag": "hy2", "protocol": "hysteria", "streamSettings": {"finalmask": {"udp": [{"type": "udphop", "settings": {"sockopt": {}}}]}}}
              ]
            }
        """.trimIndent()

        val root = Json.parseToJsonElement(input.withRootVpnProtectMark()).jsonObject
        val byTag = root["outbounds"]!!.jsonArray.associateBy {
            it.jsonObject["tag"]!!.jsonPrimitive.content
        }

        assertEquals(
            65537,
            byTag["custom-mark"]!!.jsonObject["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["mark"]!!.jsonPrimitive.int,
        )
        assertNull(
            byTag["chained"]!!.jsonObject["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["mark"],
        )
        assertEquals(
            AndroidFwmarkProtectedFromVpn,
            byTag["xhttp"]!!.jsonObject["streamSettings"]!!.jsonObject["xhttpSettings"]!!
                .jsonObject["extra"]!!.jsonObject["downloadSettings"]!!
                .jsonObject["sockopt"]!!.jsonObject["mark"]!!.jsonPrimitive.int,
        )
        assertEquals(
            AndroidFwmarkProtectedFromVpn,
            byTag["hy2"]!!.jsonObject["streamSettings"]!!.jsonObject["finalmask"]!!
                .jsonObject["udp"]!!.jsonArray[0].jsonObject["settings"]!!
                .jsonObject["sockopt"]!!.jsonObject["mark"]!!.jsonPrimitive.int,
        )
    }

    @Test
    fun returnsOriginalString_onInvalidJson() {
        val invalid = "{not valid json"
        assertEquals(invalid, invalid.withRootVpnProtectMark())
    }
}
