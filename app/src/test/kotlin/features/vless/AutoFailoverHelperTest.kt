// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import engine.proxy.latency.ProxyServerLatencyTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoFailoverHelperTest {

    @Test
    fun rankWorkingNodes_sortsFastestFirstAndSkipsFailedAndExcluded() {
        val results = mapOf(
            1 to ProxyServerLatencyTestResult.Failed,
            2 to ProxyServerLatencyTestResult.Success(180L),
            3 to ProxyServerLatencyTestResult.Success(65L),
            4 to ProxyServerLatencyTestResult.Unsupported,
            5 to ProxyServerLatencyTestResult.Success(120L),
        )
        val ranked = AutoFailoverHelper.rankWorkingNodes(results)
        assertEquals(listOf(3, 5, 2), ranked.map { it.serverId })
        assertEquals(3, AutoFailoverHelper.pickBestNodeId(results))
        assertEquals(5, AutoFailoverHelper.pickBestNodeId(results, excludeServerId = 3))
    }

    @Test
    fun pickBestNodeId_returnsNullWhenNoWorkingNodes() {
        val results = mapOf(
            1 to ProxyServerLatencyTestResult.Failed,
            2 to ProxyServerLatencyTestResult.Unsupported,
        )
        assertNull(AutoFailoverHelper.pickBestNodeId(results))
    }
}
