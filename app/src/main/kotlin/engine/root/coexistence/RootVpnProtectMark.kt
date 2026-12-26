// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.coexistence

import engine.xray.updated
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * Android netd `Fwmark.protectedFromVpn` bit (bit 17).
 *
 * Setting this on Xray's root-mode outbound sockets prevents Android VPN `ip rule`s
 * (such as Surfshark/WireGuard `tun0` rules at priorities 12000/20000) from capturing
 * Xray's own upstream tunnel connections and creating a deadlock loop, while leaving
 * `netId` (bits 0..15) unset so traffic follows netd's default physical table (31000).
 *
 * Does not overlap with asteriskd marks (`0x61000000` mask in `rules/marks.h`).
 */
internal const val AndroidFwmarkProtectedFromVpn: Int = 0x00020000

private val SkippedOutboundProtocols = setOf(
    "blackhole",
    "dns",
    "loopback",
    "wireguard",
)

internal fun String.withRootVpnProtectMark(
    mark: Int = AndroidFwmarkProtectedFromVpn,
): String {
    if (mark == 0) return this
    return runCatching {
        val root = Json.parseToJsonElement(this) as? JsonObject ?: return this
        val outboundsKey = root.findKeyIgnoreCase("outbounds") ?: return this
        val outbounds = root[outboundsKey] as? JsonArray ?: return this
        var changed = false
        val updatedOutbounds = outbounds.map { element ->
            val outbound = element as? JsonObject ?: return@map element
            val rewritten = outbound.withProtectedOutboundMark(mark)
            if (rewritten !== outbound) changed = true
            rewritten
        }
        if (!changed) return this
        root.updated {
            put(outboundsKey, JsonArray(updatedOutbounds))
        }.toString()
    }.getOrDefault(this)
}

private fun JsonObject.withProtectedOutboundMark(mark: Int): JsonObject {
    val protocol = stringValueIgnoreCase("protocol")?.trim()?.lowercase().orEmpty()
    if (protocol.isEmpty() || protocol in SkippedOutboundProtocols) return this
    val tag = stringValueIgnoreCase("tag")?.trim()?.lowercase().orEmpty()
    if (tag == "block") return this

    val streamKey = findKeyIgnoreCase("streamSettings") ?: "streamSettings"
    val existingStream = get(streamKey) as? JsonObject
    val updatedStream = (existingStream ?: JsonObject(emptyMap())).withProtectedStreamSettings(mark)
    if (existingStream != null && updatedStream === existingStream) return this

    return updated {
        put(streamKey, updatedStream)
    }
}

private fun JsonObject.withProtectedStreamSettings(mark: Int): JsonObject {
    var result = this

    val sockoptKey = result.findKeyIgnoreCase("sockopt") ?: "sockopt"
    val existingSockopt = result[sockoptKey] as? JsonObject
    val hasDialerProxy = existingSockopt?.stringValueIgnoreCase("dialerProxy")?.isNotBlank() == true
    if (!hasDialerProxy) {
        val updatedSockopt = (existingSockopt ?: JsonObject(emptyMap())).withMarkIfUnset(mark)
        if (existingSockopt == null || updatedSockopt !== existingSockopt) {
            result = result.updated { put(sockoptKey, updatedSockopt) }
        }
    }

    val xhttpKey = result.findKeyIgnoreCase("xhttpSettings")
    val xhttp = xhttpKey?.let { result[it] as? JsonObject }
    if (xhttpKey != null && xhttp != null) {
        val updatedXhttp = xhttp.withProtectedXhttpDownloadMark(mark)
        if (updatedXhttp !== xhttp) {
            result = result.updated { put(xhttpKey, updatedXhttp) }
        }
    }

    val finalmaskKey = result.findKeyIgnoreCase("finalmask")
    val finalmask = finalmaskKey?.let { result[it] as? JsonObject }
    if (finalmaskKey != null && finalmask != null) {
        val updatedMask = finalmask.withProtectedUdpHopMark(mark)
        if (updatedMask !== finalmask) {
            result = result.updated { put(finalmaskKey, updatedMask) }
        }
    }

    return result
}

private fun JsonObject.withProtectedXhttpDownloadMark(mark: Int): JsonObject {
    val extraKey = findKeyIgnoreCase("extra")
    val extra = extraKey?.let { get(it) as? JsonObject }
    val options = extra ?: this
    val downloadKey = options.findKeyIgnoreCase("downloadSettings") ?: return this
    val download = options[downloadKey] as? JsonObject ?: return this

    val sockoptKey = download.findKeyIgnoreCase("sockopt") ?: "sockopt"
    val existingSockopt = download[sockoptKey] as? JsonObject
    if (existingSockopt?.stringValueIgnoreCase("dialerProxy")?.isNotBlank() == true) return this

    val updatedSockopt = (existingSockopt ?: JsonObject(emptyMap())).withMarkIfUnset(mark)
    if (existingSockopt != null && updatedSockopt === existingSockopt) return this

    val updatedDownload = download.updated { put(sockoptKey, updatedSockopt) }
    val updatedOptions = options.updated { put(downloadKey, updatedDownload) }
    return if (extraKey == null) {
        updatedOptions
    } else {
        updated { put(extraKey, updatedOptions) }
    }
}

private fun JsonObject.withProtectedUdpHopMark(mark: Int): JsonObject {
    val udpKey = findKeyIgnoreCase("udp") ?: return this
    val masks = get(udpKey) as? JsonArray ?: return this
    var changed = false
    val updatedMasks = masks.map { item ->
        val mask = item as? JsonObject ?: return@map item
        if (!mask.stringValueIgnoreCase("type").equals("udphop", ignoreCase = true)) {
            return@map mask
        }
        val settingsKey = mask.findKeyIgnoreCase("settings") ?: "settings"
        val settings = mask[settingsKey] as? JsonObject ?: JsonObject(emptyMap())
        val sockoptKey = settings.findKeyIgnoreCase("sockopt") ?: "sockopt"
        val existingSockopt = settings[sockoptKey] as? JsonObject
        if (existingSockopt?.stringValueIgnoreCase("dialerProxy")?.isNotBlank() == true) {
            return@map mask
        }
        val updatedSockopt = (existingSockopt ?: JsonObject(emptyMap())).withMarkIfUnset(mark)
        if (existingSockopt != null && updatedSockopt === existingSockopt) return@map mask
        changed = true
        mask.updated {
            put(settingsKey, settings.updated { put(sockoptKey, updatedSockopt) })
        }
    }
    if (!changed) return this
    return updated { put(udpKey, JsonArray(updatedMasks)) }
}

private fun JsonObject.withMarkIfUnset(mark: Int): JsonObject {
    val markKey = findKeyIgnoreCase("mark")
    val existingMark = markKey?.let { (get(it) as? JsonPrimitive)?.intOrNull }
    if (existingMark != null && existingMark != 0) return this
    return updated {
        put(markKey ?: "mark", JsonPrimitive(mark))
    }
}

private fun JsonObject.findKeyIgnoreCase(name: String): String? =
    keys.lastOrNull { it.equals(name, ignoreCase = true) }

private fun JsonObject.stringValueIgnoreCase(name: String): String? {
    val key = findKeyIgnoreCase(name) ?: return null
    return (get(key) as? JsonPrimitive)?.contentOrNull
}
