// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.killswitch

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootKillSwitchTest {

    @Test
    fun buildEnableCommands_includesV4AndV6GuardsAndDropsCellular() {
        val cmds = RootKillSwitch.buildEnableCommands(ownUid = 10234)
        assertTrue(cmds.any { it.contains("iptables -N ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("ip6tables -N ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("-o lo -j RETURN") })
        assertTrue(cmds.any { it.contains("-o tun+ -j RETURN") })
        assertTrue(cmds.any { it.contains("-o asterisk0 -j RETURN") })
        assertTrue(cmds.any { it.contains("--mark 0x20000/0x20000 -j RETURN") })
        assertTrue(cmds.any { it.contains("--uid-owner 10234 -j RETURN") })
        assertTrue(cmds.any { it.contains("192.168.0.0/16 -j RETURN") })
        assertTrue(cmds.any { it.contains("fe80::/10 -j RETURN") })
        assertTrue(cmds.any { it.contains("iptables -A ASTERISK_KS -o rmnet+ -j DROP") })
        assertTrue(cmds.any { it.contains("ip6tables -A ASTERISK_KS -o rmnet+ -j DROP") })
        assertTrue(cmds.any { it.contains("iptables -I OUTPUT 1 -j ASTERISK_KS") })
    }

    @Test
    fun buildDisableCommands_flushesAndDeletesChainReversibly() {
        val cmds = RootKillSwitch.buildDisableCommands()
        assertTrue(cmds.any { it.contains("iptables -D OUTPUT -j ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("iptables -F ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("iptables -X ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("ip6tables -D OUTPUT -j ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("ip6tables -F ASTERISK_KS") })
        assertTrue(cmds.any { it.contains("ip6tables -X ASTERISK_KS") })
        assertFalse(cmds.any { it.contains("-j DROP") })
    }
}
