// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.killswitch

import android.os.Process
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import system.AndroidRootShell

internal data class KillSwitchResult(
    val active: Boolean,
    val error: String? = null,
)

/**
 * Strictly ROOT-only iptables/ip6tables kill switch using a dedicated chain (`ASTERISK_KS`).
 * When enabled, outbound cellular traffic is blocked unless it belongs to the app UID, carries
 * the protected VPN mark (`0x20000`), targets local/private networks, or uses loopback/TUN.
 * Never invoked by the VpnService path.
 */
internal object RootKillSwitch {
    const val ChainName = "ASTERISK_KS"
    const val ProtectMarkHex = "0x20000"

    private val CellularIfaces = listOf("rmnet+", "ccmni+", "pdp+", "seth+", "wwan+")
    private val PrivateV4Cidrs = listOf("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "127.0.0.0/8")

    fun buildEnableCommands(ownUid: Int, markHex: String = ProtectMarkHex): List<String> {
        require(ownUid >= 0) { "Invalid UID: $ownUid" }
        val v4 = buildChainRules(tool = "iptables", isIpv6 = false, ownUid = ownUid, markHex = markHex)
        val v6 = buildChainRules(tool = "ip6tables", isIpv6 = true, ownUid = ownUid, markHex = markHex)
        return v4 + v6
    }

    fun buildDisableCommands(): List<String> {
        return listOf("iptables", "ip6tables").flatMap { tool ->
            listOf(
                "$tool -D OUTPUT -j $ChainName 2>/dev/null || true",
                "$tool -F $ChainName 2>/dev/null || true",
                "$tool -X $ChainName 2>/dev/null || true",
            )
        }
    }

    private fun buildChainRules(
        tool: String,
        isIpv6: Boolean,
        ownUid: Int,
        markHex: String,
    ): List<String> {
        val cmds = mutableListOf(
            "$tool -N $ChainName 2>/dev/null || true",
            "$tool -F $ChainName",
            "$tool -A $ChainName -o lo -j RETURN",
            "$tool -A $ChainName -o tun+ -j RETURN",
            "$tool -A $ChainName -o asterisk0 -j RETURN",
            "$tool -A $ChainName -m mark --mark $markHex/$markHex -j RETURN",
            "$tool -A $ChainName -m owner --uid-owner $ownUid -j RETURN",
        )
        if (isIpv6) {
            cmds += "$tool -A $ChainName -d fe80::/10 -j RETURN"
            cmds += "$tool -A $ChainName -d fc00::/7 -j RETURN"
            cmds += "$tool -A $ChainName -d ff00::/8 -j RETURN"
        } else {
            PrivateV4Cidrs.forEach { cidr ->
                cmds += "$tool -A $ChainName -d $cidr -j RETURN"
            }
            cmds += "$tool -A $ChainName -p udp --dport 67:68 -j RETURN"
        }
        CellularIfaces.forEach { iface ->
            cmds += "$tool -A $ChainName -o $iface -j DROP"
        }
        cmds += "$tool -C OUTPUT -j $ChainName 2>/dev/null || $tool -I OUTPUT 1 -j $ChainName"
        return cmds
    }

    suspend fun enable(ownUid: Int = Process.myUid()): KillSwitchResult = withContext(Dispatchers.IO) {
        try {
            AndroidRootShell.configure()
            if (!Shell.getShell().isRoot) {
                return@withContext KillSwitchResult(active = false, error = "Root (su) unavailable")
            }
            val cmds = buildEnableCommands(ownUid)
            val res = Shell.cmd(*cmds.toTypedArray()).exec()
            if (res.isSuccess) {
                KillSwitchResult(active = true)
            } else {
                KillSwitchResult(active = false, error = res.err.firstOrNull()?.take(80) ?: "iptables failed")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            KillSwitchResult(active = false, error = t.message?.take(80) ?: t.javaClass.simpleName)
        }
    }

    suspend fun disable(): KillSwitchResult = withContext(Dispatchers.IO) {
        try {
            AndroidRootShell.configure()
            if (!Shell.getShell().isRoot) {
                return@withContext KillSwitchResult(active = false, error = "Root (su) unavailable")
            }
            Shell.cmd(*buildDisableCommands().toTypedArray()).exec()
            KillSwitchResult(active = false)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            KillSwitchResult(active = false, error = t.message?.take(80) ?: t.javaClass.simpleName)
        }
    }
}
