// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicalThroughputSamplerTest {
    @Test
    fun isPhysicalWanInterface_filtersVpnClatAndLoopback() {
        assertTrue(PhysicalThroughputSampler.isPhysicalWanInterface("rmnet_data0"))
        assertTrue(PhysicalThroughputSampler.isPhysicalWanInterface("ccmni0"))
        assertTrue(PhysicalThroughputSampler.isPhysicalWanInterface("wlan0"))
        assertTrue(PhysicalThroughputSampler.isPhysicalWanInterface("eth0"))

        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("lo"))
        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("tun0"))
        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("tun1"))
        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("wg0"))
        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("v4-rmnet_data0"))
        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("rmnet_r_ims00"))
        assertFalse(PhysicalThroughputSampler.isPhysicalWanInterface("dummy0"))
    }

    @Test
    fun parseProcNetDevRxBytes_sumsOnlyPhysicalWan() {
        val sample = """
            Inter-|   Receive                                                |  Transmit
             face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets
                lo: 5000000 100 0 0 0 0 0 0 5000000 100 0 0 0 0 0 0
              tun0: 9000000 200 0 0 0 0 0 0 1000000 50 0 0 0 0 0 0
            v4-rmnet_data0: 8000000 150 0 0 0 0 0 0 500000 40 0 0 0 0 0 0
            rmnet_data0: 10000000 300 0 0 0 0 0 0 2000000 80 0 0 0 0 0 0
            rmnet_r_ims00: 12345 10 0 0 0 0 0 0 12345 10 0 0 0 0 0 0
             wlan0: 2500000 90 0 0 0 0 0 0 400000 30 0 0 0 0 0 0
        """.trimIndent()
        assertEquals(12_500_000L, PhysicalThroughputSampler.parseProcNetDevRxBytes(sample))
        assertNull(PhysicalThroughputSampler.parseProcNetDevRxBytes("lo: 123 1 0 0\ntun0: 456 2 0 0\n"))
    }

    @Test
    fun selectPhysicalRxBytes_avoidsDoubleCountingWhenVpnActive() {
        // Prefers /proc/net/dev whenever readable.
        assertEquals(
            42L,
            PhysicalThroughputSampler.selectPhysicalRxBytes(
                hasActiveVpn = true,
                isWifiActive = true,
                procNetDevRxBytes = { 42L },
                mobileRxBytes = { 10L },
                totalRxBytes = { 999L },
            ),
        )
        // Cellular VPN without /proc/net/dev uses mobileRxBytes (excludes tun*).
        assertEquals(
            123L,
            PhysicalThroughputSampler.selectPhysicalRxBytes(
                hasActiveVpn = true,
                isWifiActive = false,
                procNetDevRxBytes = { null },
                mobileRxBytes = { 123L },
                totalRxBytes = { 246L },
            ),
        )
        // Wi-Fi VPN without /proc/net/dev returns -1 instead of fake doubled totalRxBytes.
        assertEquals(
            -1L,
            PhysicalThroughputSampler.selectPhysicalRxBytes(
                hasActiveVpn = true,
                isWifiActive = true,
                procNetDevRxBytes = { null },
                mobileRxBytes = { 0L },
                totalRxBytes = { 999L },
            ),
        )
        // No VPN falls back cleanly to totalRxBytes.
        assertEquals(
            777L,
            PhysicalThroughputSampler.selectPhysicalRxBytes(
                hasActiveVpn = false,
                isWifiActive = true,
                procNetDevRxBytes = { null },
                mobileRxBytes = { 100L },
                totalRxBytes = { 777L },
            ),
        )
    }
}
