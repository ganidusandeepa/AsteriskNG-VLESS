// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import engine.proxy.latency.ProxyServerLatencyTestResult

/**
 * Pure helper for Auto-Failover / Smart Node Selection across saved VLESS profiles.
 */
internal object AutoFailoverHelper {
    data class RankedNode(
        val serverId: Int,
        val elapsedMillis: Long,
    )

    fun rankWorkingNodes(
        results: Map<Int, ProxyServerLatencyTestResult>,
        excludeServerId: Int? = null,
    ): List<RankedNode> {
        return results.entries
            .asSequence()
            .filter { (id, _) -> excludeServerId == null || id != excludeServerId }
            .mapNotNull { (id, res) ->
                val ok = res as? ProxyServerLatencyTestResult.Success ?: return@mapNotNull null
                RankedNode(serverId = id, elapsedMillis = ok.elapsedMillis)
            }
            .sortedBy(RankedNode::elapsedMillis)
            .toList()
    }

    fun pickBestNodeId(
        results: Map<Int, ProxyServerLatencyTestResult>,
        excludeServerId: Int? = null,
    ): Int? = rankWorkingNodes(results, excludeServerId).firstOrNull()?.serverId
}
