// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.sharing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootTetherInspectorTest {

    @Test
    fun parseArpTable_joinsDhcpHostnamesAndFiltersStaleEntries() {
        val leases = RootTetherInspector.parseDnsmasqLeases(
            """
            1700000000 aa:bb:cc:dd:ee:01 192.168.43.10 MyLaptop *
            1700000000 aa:bb:cc:dd:ee:02 192.168.43.11 * *
            """.trimIndent(),
        )
        val arp = """
            IP address       HW type     Flags       HW address            Mask     Device
            192.168.43.10    0x1         0x2         aa:bb:cc:dd:ee:01     *        ap0
            192.168.43.11    0x1         0x2         aa:bb:cc:dd:ee:02     *        rndis0
            192.168.43.12    0x1         0x0         00:00:00:00:00:00     *        ap0
            10.0.0.1         0x1         0x2         11:22:33:44:55:66     *        rmnet_data0
        """.trimIndent()

        val clients = RootTetherInspector.parseArpTable(arp, leases)
        assertEquals(2, clients.size)
        assertEquals("MyLaptop", clients[0].hostname)
        assertEquals("ap0", clients[0].iface)
        assertEquals("", clients[1].hostname)
        assertEquals("rndis0", clients[1].iface)

        val usbOnly = RootTetherInspector.parseArpTable(arp, leases, listOf("rndis+"))
        assertEquals(1, usbOnly.size)
        assertEquals("192.168.43.11", usbOnly[0].ip)
    }

    @Test
    fun parseTetherTraffic_sumsOnlyMatchingTetherInterfaces() {
        val netDev = """
            Inter-|   Receive                                                |  Transmit
             face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
            rmnet_data0: 5000 10 0 0 0 0 0 0 6000 10 0 0 0 0 0 0
               ap0: 1000 2 0 0 0 0 0 0 2000 4 0 0 0 0 0 0
            rndis0: 300 1 0 0 0 0 0 0 700 2 0 0 0 0 0 0
        """.trimIndent()

        val all = RootTetherInspector.parseTetherTraffic(netDev)
        assertEquals(1300L, all.rxBytes)
        assertEquals(2700L, all.txBytes)
        assertEquals(listOf("ap0", "rndis0"), all.activeInterfaces)

        val apOnly = RootTetherInspector.parseTetherTraffic(netDev, listOf("ap+"))
        assertEquals(1000L, apOnly.rxBytes)
        assertEquals(2000L, apOnly.txBytes)
    }

    @Test
    fun isCellularInterface_excludesV4ClatAndIms() {
        assertTrue(RootTetherInspector.isCellularInterface("rmnet_data0"))
        assertTrue(RootTetherInspector.isCellularInterface("ccmni1"))
        assertFalse(RootTetherInspector.isCellularInterface("v4-rmnet_data0"))
        assertFalse(RootTetherInspector.isCellularInterface("rmnet_ims0"))
        assertFalse(RootTetherInspector.isCellularInterface("wlan0"))
    }
}
