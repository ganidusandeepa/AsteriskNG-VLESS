// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.resources

const val ResourceFileSourceLoyalsoldierGithub = 0
const val ResourceFileSourceV2FlyGithub = 1
const val ResourceFileSourceChocolate4UGithub = 2
const val ResourceFileSourceRunetFreedomGithub = 3
const val ResourceFileSourceCustom = 4

const val ResourceFileGeoIpName = "geoip.dat"
const val ResourceFileGeoSiteName = "geosite.dat"
const val ResourceFileGeoIpOnlyCnPrivateName = "geoip-only-cn-private.dat"
const val ResourceFileDirectCidrIpv4Name = "direct-cidr-v4.txt"
const val ResourceFileDirectCidrIpv6Name = "direct-cidr-v6.txt"
const val ResourceFileXrayCoreName = "xray"

const val ResourceFileLoyalsoldierGeoIpUrl =
    "https://github.com/Loyalsoldier/v2ray-rules-dat/releases/latest/download/geoip.dat"
const val ResourceFileLoyalsoldierGeoSiteUrl =
    "https://github.com/Loyalsoldier/v2ray-rules-dat/releases/latest/download/geosite.dat"
const val ResourceFileV2FlyGeoIpUrl = "https://github.com/v2fly/geoip/releases/latest/download/geoip.dat"
const val ResourceFileV2FlyGeoIpOnlyCnPrivateUrl =
    "https://github.com/v2fly/geoip/releases/latest/download/geoip-only-cn-private.dat"
const val ResourceFileV2FlyGeoSiteUrl = "https://github.com/v2fly/domain-list-community/releases/latest/download/dlc.dat"
const val ResourceFileChocolate4UGeoIpUrl =
    "https://github.com/Chocolate4U/Iran-v2ray-rules/releases/latest/download/geoip.dat"
const val ResourceFileChocolate4UGeoSiteUrl =
    "https://github.com/Chocolate4U/Iran-v2ray-rules/releases/latest/download/geosite.dat"
const val ResourceFileRunetFreedomGeoIpUrl =
    "https://github.com/runetfreedom/russia-v2ray-rules-dat/releases/latest/download/geoip.dat"
const val ResourceFileRunetFreedomGeoSiteUrl =
    "https://github.com/runetfreedom/russia-v2ray-rules-dat/releases/latest/download/geosite.dat"
const val ResourceFileDirectCidrIpv4Url =
    "https://raw.githubusercontent.com/mayaxcn/china-ip-list/master/chnroute.txt"
const val ResourceFileDirectCidrIpv6Url =
    "https://raw.githubusercontent.com/mayaxcn/china-ip-list/master/chnroute_v6.txt"

/**
 * Returns verified CDN mirror fallback URLs when GitHub is blocked, rate-limited, or slow.
 */
internal fun resourceFileMirrorUrls(primaryUrl: String): List<String> {
    val trimmed = primaryUrl.trim()
    val mirrors = when (trimmed) {
        ResourceFileLoyalsoldierGeoIpUrl -> listOf(
            "https://cdn.jsdelivr.net/gh/Loyalsoldier/v2ray-rules-dat@release/geoip.dat",
            "https://testingcf.jsdelivr.net/gh/Loyalsoldier/v2ray-rules-dat@release/geoip.dat",
        )
        ResourceFileLoyalsoldierGeoSiteUrl -> listOf(
            "https://cdn.jsdelivr.net/gh/Loyalsoldier/v2ray-rules-dat@release/geosite.dat",
            "https://testingcf.jsdelivr.net/gh/Loyalsoldier/v2ray-rules-dat@release/geosite.dat",
        )
        ResourceFileV2FlyGeoIpUrl -> listOf(
            "https://cdn.jsdelivr.net/gh/v2fly/geoip@release/geoip.dat",
        )
        ResourceFileV2FlyGeoIpOnlyCnPrivateUrl -> listOf(
            "https://cdn.jsdelivr.net/gh/v2fly/geoip@release/geoip-only-cn-private.dat",
        )
        ResourceFileV2FlyGeoSiteUrl -> listOf(
            "https://cdn.jsdelivr.net/gh/v2fly/domain-list-community@release/dlc.dat",
        )
        ResourceFileDirectCidrIpv4Url -> listOf(
            "https://fastly.jsdelivr.net/gh/mayaxcn/china-ip-list@master/chnroute.txt",
            "https://cdn.jsdelivr.net/gh/mayaxcn/china-ip-list@master/chnroute.txt",
        )
        ResourceFileDirectCidrIpv6Url -> listOf(
            "https://fastly.jsdelivr.net/gh/mayaxcn/china-ip-list@master/chnroute_v6.txt",
            "https://cdn.jsdelivr.net/gh/mayaxcn/china-ip-list@master/chnroute_v6.txt",
        )
        else -> {
            // Auto-derive jsDelivr mirror for raw.githubusercontent.com/<owner>/<repo>/<ref>/<path>.
            val rawPrefix = "https://raw.githubusercontent.com/"
            if (trimmed.startsWith(rawPrefix, ignoreCase = true)) {
                val parts = trimmed.substring(rawPrefix.length).split("/", limit = 4)
                if (parts.size == 4 && parts.all { it.isNotBlank() }) {
                    listOf("https://cdn.jsdelivr.net/gh/${parts[0]}/${parts[1]}@${parts[2]}/${parts[3]}")
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
        }
    }
    return mirrors.filterNot { it.equals(trimmed, ignoreCase = true) }.distinct()
}

