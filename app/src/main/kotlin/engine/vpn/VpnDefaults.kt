// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.vpn

object VpnDefaults {
    const val LOCAL_PROXY_PORT = 10_808
    const val VPN_APPEND_HTTP_PROXY_FALLBACK_PORT = 10_809
    const val MTU = 1500
    const val MTU_MIN = 1280
    const val MTU_MAX = 65_535
    // An address inside the tunnel, answered by Xray. With a public resolver such as 8.8.8.8, Android
    // switches to encrypted DNS over UDP 443, which default rules block, causing DNS timeouts.
    const val IPV4_DNS = "172.19.0.2"
    /** Public upstream DNS fallback when no custom server is configured. */
    const val PUBLIC_IPV4_DNS = "8.8.8.8"
    val PROXY_DNS_SERVERS = listOf("https://8.8.8.8/dns-query")
    val DIRECT_DNS_SERVERS = listOf("localhost")
    const val IPV4_CIDR = "172.19.0.1/30"
    const val IPV6_CIDR = "fdfe:dcba:9876::1/126"
}
