// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import engine.network.ProxyCredentials
import engine.network.toSocksProxy
import engine.network.withProxyAuthenticator
import engine.proxy.availableLocalProxy
import engine.proxy.LocalProxyLoopbackAddress
import engine.proxy.LocalProxyOptions
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal data class VpnExitIpInfo(
    val ip: String,
    val countryCode: String = "",
    val city: String = "",
    val org: String = "",
    val viaLocalProxy: Boolean = false,
)

internal object VpnExitIpChecker {
    private const val TimeoutMs = 4_500
    private val Ipv4Regex = Regex("""^(?:\d{1,3}\.){3}\d{1,3}$""")
    private val Ipv6Regex = Regex("""^[0-9A-Fa-f:]{2,45}$""")

    private val Endpoints = listOf(
        "https://ipinfo.io/json",
        "https://api.ipify.org?format=json",
        "https://ifconfig.me/ip",
        "https://1.1.1.1/cdn-cgi/trace",
    )

    internal fun isValidIpLiteral(raw: String): Boolean {
        val candidate = raw.trim()
        if (candidate.isEmpty() || candidate.contains(' ') || candidate.contains('<')) return false
        if (Ipv4Regex.matches(candidate)) {
            return candidate.split('.').all { part ->
                val n = part.toIntOrNull() ?: return false
                n in 0..255
            }
        }
        return candidate.contains(':') && Ipv6Regex.matches(candidate)
    }

    internal fun parseExitIpResponse(url: String, body: String, viaLocalProxy: Boolean): VpnExitIpInfo? {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("<")) return null
        return when {
            url.contains("cdn-cgi/trace") -> {
                val map = trimmed.lineSequence()
                    .mapNotNull { line ->
                        val idx = line.indexOf('=')
                        if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                    }
                    .toMap()
                val ip = map["ip"]?.takeIf(::isValidIpLiteral) ?: return null
                VpnExitIpInfo(
                    ip = ip,
                    countryCode = map["loc"].orEmpty().uppercase(),
                    viaLocalProxy = viaLocalProxy,
                )
            }
            trimmed.startsWith("{") -> {
                val obj = runCatching { Json.parseToJsonElement(trimmed).jsonObject }.getOrNull() ?: return null
                val ip = obj["ip"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(::isValidIpLiteral) ?: return null
                VpnExitIpInfo(
                    ip = ip,
                    countryCode = obj["country"]?.jsonPrimitive?.contentOrNull?.trim()?.uppercase().orEmpty(),
                    city = obj["city"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                    org = obj["org"]?.jsonPrimitive?.contentOrNull?.trim()
                        ?.replace(Regex("^AS\\d+\\s+"), "")
                        ?.take(36)
                        .orEmpty(),
                    viaLocalProxy = viaLocalProxy,
                )
            }
            else -> {
                val firstLine = trimmed.lineSequence().firstOrNull()?.trim().orEmpty()
                firstLine.takeIf(::isValidIpLiteral)?.let { ip ->
                    VpnExitIpInfo(ip = ip, viaLocalProxy = viaLocalProxy)
                }
            }
        }
    }

    /**
     * Fetches the current VPN exit IP strictly through the active local SOCKS5 proxy when available
     * (so even if this app's UID is bypassed from Root TPROXY, the lookup still reports the VPN IP).
     * Never runs background timers; invoked only on connect or manual refresh.
     */
    suspend fun fetch(
        fallbackProxyPort: Int?,
        fallbackProxyUsername: String,
        fallbackProxyPassword: String,
    ): Result<VpnExitIpInfo> = withContext(Dispatchers.IO) {
        try {
            val proxy = availableLocalProxy {
                fallbackProxyPort?.let { port ->
                    LocalProxyOptions(
                        listenAddress = LocalProxyLoopbackAddress,
                        port = port,
                        username = fallbackProxyUsername,
                        password = fallbackProxyPassword,
                    )
                }
            }
            var lastError: String = "Unable to detect exit IP"
            for (endpoint in Endpoints) {
                try {
                    val body = proxy.withProxyAuthenticator {
                        httpGetText(endpoint, proxy)
                    }
                    val parsed = parseExitIpResponse(endpoint, body, viaLocalProxy = proxy != null)
                    if (parsed != null) {
                        return@withContext Result.success(parsed)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    lastError = t.message?.take(64)?.ifBlank { null } ?: t.javaClass.simpleName
                }
            }
            Result.failure(IllegalStateException(lastError))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun httpGetText(urlString: String, proxy: ProxyCredentials?): String {
        val url = URL(urlString)
        val conn = (if (proxy != null) {
            url.openConnection(proxy.toSocksProxy())
        } else {
            url.openConnection()
        }) as HttpURLConnection
        return try {
            conn.connectTimeout = TimeoutMs
            conn.readTimeout = TimeoutMs
            conn.instanceFollowRedirects = true
            conn.useCaches = false
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "curl/8.5.0")
            conn.setRequestProperty("Accept", "application/json,text/plain,*/*")
            if (conn.responseCode !in 200..299) {
                error("HTTP ${conn.responseCode}")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(1024)
                var total = 0
                while (total < 8192) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, n)
                    total += n
                }
                sb.toString()
            }
        } finally {
            conn.disconnect()
        }
    }
}
