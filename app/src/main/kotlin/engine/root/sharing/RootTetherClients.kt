// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.sharing

import com.topjohnwu.superuser.Shell
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class TetherClient(
    val ip: String,
    val mac: String,
    val iface: String,
    val hostname: String = "",
)

internal data class TetherTrafficSnapshot(
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val activeInterfaces: List<String> = emptyList(),
)

internal data class RootTetherStatus(
    val clients: List<TetherClient> = emptyList(),
    val traffic: TetherTrafficSnapshot = TetherTrafficSnapshot(),
)

/**
 * Reads connected hotspot/USB/Ethernet tether clients and interface traffic on demand
 * without running any background polling loop.
 */
internal object RootTetherInspector {
    private val TetherPrefixes = listOf(
        "ap",
        "softap",
        "swlan",
        "wlan",
        "rndis",
        "usb",
        "ncm",
        "bnep",
        "bt-pan",
        "eth",
    )

    fun isTetherInterface(iface: String): Boolean {
        val name = iface.trim().lowercase()
        return name.isNotEmpty() && TetherPrefixes.any { name.startsWith(it) }
    }

    fun isCellularInterface(iface: String): Boolean {
        val name = iface.trim().lowercase()
        if (name.isEmpty()) return false
        if (name.startsWith("v4-") || name.contains("ims")) return false
        return name.startsWith("rmnet") ||
            name.startsWith("ccmni") ||
            name.startsWith("pdp") ||
            name.startsWith("seth") ||
            name.startsWith("wwan")
    }

    fun parseArpTable(
        arpText: String,
        dhcpLeases: Map<String, String> = emptyMap(),
        allowedPrefixes: List<String> = emptyList(),
    ): List<TetherClient> {
        val normalizedPrefixes = allowedPrefixes.map { it.trim().trimEnd('+').lowercase() }.filter(String::isNotEmpty)
        return arpText.lineSequence()
            .drop(1) // Header: IP address HW type Flags HW address Mask Device
            .mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size < 6) return@mapNotNull null
                val ip = parts[0]
                val flags = parts[2]
                val mac = parts[3].lowercase()
                val iface = parts[5]
                if (flags == "0x0" || mac == "00:00:00:00:00:00") return@mapNotNull null
                if (!isTetherInterface(iface)) return@mapNotNull null
                if (normalizedPrefixes.isNotEmpty() &&
                    normalizedPrefixes.none { iface.lowercase().startsWith(it) }
                ) {
                    return@mapNotNull null
                }
                TetherClient(
                    ip = ip,
                    mac = mac,
                    iface = iface,
                    hostname = dhcpLeases[mac].orEmpty(),
                )
            }
            .distinctBy { "${it.mac}@${it.ip}" }
            .sortedBy { it.ip }
            .toList()
    }

    fun parseDnsmasqLeases(leasesText: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        leasesText.lineSequence().forEach { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size >= 4) {
                val mac = parts[1].lowercase()
                val host = parts[3].takeUnless { it == "*" }.orEmpty()
                if (host.isNotBlank()) map[mac] = host
            }
        }
        return map
    }

    fun parseTetherTraffic(procNetDevText: String, allowedPrefixes: List<String> = emptyList()): TetherTrafficSnapshot {
        val normalizedPrefixes = allowedPrefixes.map { it.trim().trimEnd('+').lowercase() }.filter(String::isNotEmpty)
        var rxTotal = 0L
        var txTotal = 0L
        val active = mutableListOf<String>()
        procNetDevText.lineSequence().forEach { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) return@forEach
            val iface = line.substring(0, colon).trim()
            if (!isTetherInterface(iface)) return@forEach
            if (normalizedPrefixes.isNotEmpty() &&
                normalizedPrefixes.none { iface.lowercase().startsWith(it) }
            ) {
                return@forEach
            }
            val fields = line.substring(colon + 1).trim().split(Regex("\\s+"))
            if (fields.size < 9) return@forEach
            val rx = fields[0].toLongOrNull()?.coerceAtLeast(0L) ?: return@forEach
            val tx = fields[8].toLongOrNull()?.coerceAtLeast(0L) ?: return@forEach
            rxTotal += rx
            txTotal += tx
            if (rx > 0L || tx > 0L) active += iface
        }
        return TetherTrafficSnapshot(rxBytes = rxTotal, txBytes = txTotal, activeInterfaces = active.sorted())
    }

    fun listActiveCellularInterfaces(): List<String> {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            ifaces
                .filter { iface ->
                    isCellularInterface(iface.name) && runCatching { iface.isUp }.getOrDefault(false)
                }
                .map { it.name }
                .distinct()
                .sorted()
        }.getOrDefault(emptyList())
    }

    /**
     * Returns non-loopback IPv4 addresses on this phone (Wi-Fi/Hotspot/USB) for Non-Root proxy sharing.
     */
    fun listLocalShareIpv4Addresses(): List<Pair<String, String>> {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                        .map { addr -> iface.name to (addr.hostAddress ?: "") }
                        .filter { it.second.isNotBlank() }
                }
                .distinctBy { it.second }
                .sortedWith(compareByDescending<Pair<String, String>> { isTetherInterface(it.first) }.thenBy { it.first })
        }.getOrDefault(emptyList())
    }

    suspend fun inspect(allowedPrefixes: List<String> = emptyList()): RootTetherStatus = withContext(Dispatchers.IO) {
        val arpText = readFileOrRoot("/proc/net/arp")
        val leaseText = readFileOrRoot("/data/misc/dhcp/dnsmasq.leases")
        val netDevText = readFileOrRoot("/proc/net/dev")
        val leases = if (leaseText.isNotBlank()) parseDnsmasqLeases(leaseText) else emptyMap()
        val clients = if (arpText.isNotBlank()) parseArpTable(arpText, leases, allowedPrefixes) else emptyList()
        val traffic = if (netDevText.isNotBlank()) parseTetherTraffic(netDevText, allowedPrefixes) else TetherTrafficSnapshot()
        RootTetherStatus(clients = clients, traffic = traffic)
    }

    private fun readFileOrRoot(path: String): String {
        val direct = runCatching {
            val f = File(path)
            if (f.canRead()) f.readText() else null
        }.getOrNull()
        if (!direct.isNullOrBlank()) return direct
        return runCatching {
            val shell = Shell.getCachedShell() ?: return@runCatching ""
            if (!shell.isRoot) return@runCatching ""
            val res = shell.newJob().add("cat '$path' 2>/dev/null").exec()
            if (res.isSuccess) res.out.joinToString("\n") else ""
        }.getOrDefault("")
    }
}
