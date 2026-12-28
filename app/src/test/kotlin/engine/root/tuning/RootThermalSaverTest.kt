// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.root.tuning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RootThermalSaverTest {
    @Test
    fun onlyAllowlistedLowHeatKeysResolveToProcPaths() {
        assertEquals("/proc/sys/vm/swappiness", RootThermalProfile.sysctlKeyToProcPath("vm.swappiness"))
        assertEquals("/proc/sys/vm/stat_interval", RootThermalProfile.sysctlKeyToProcPath("vm.stat_interval"))
        assertNull(RootThermalProfile.sysctlKeyToProcPath("kernel.panic"))
        assertNull(RootThermalProfile.sysctlKeyToProcPath("sys.thermal.disable"))
    }

    @Test
    fun safeValueValidationRejectsInjection() {
        assertTrue(RootThermalProfile.isSafeValue("20"))
        assertTrue(RootThermalProfile.isSafeValue("1500"))
        assertFalse(RootThermalProfile.isSafeValue("20; rm -rf /"))
        assertFalse(RootThermalProfile.isSafeValue("-1"))
        assertFalse(RootThermalProfile.isSafeValue(""))
    }

    @Test
    fun backupRoundTripPreservesOnlyAllowedKeys() {
        val kv = RootThermalProfile.formatBackupKv(
            mapOf(
                "vm.swappiness" to "60",
                "vm.stat_interval" to "1",
                "net.core.evil" to "99",
            ),
        )
        val parsed = RootThermalProfile.parseBackupKv(kv)
        assertEquals(mapOf("vm.swappiness" to "60", "vm.stat_interval" to "1"), parsed)
    }
}
