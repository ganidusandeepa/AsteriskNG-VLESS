// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

/**
 * Pure policy evaluator for per-network auto-profiles (Trusted Wi-Fi vs Mobile Data).
 */
internal object NetworkAutoProfile {
    enum class Action {
        None,
        PauseOnTrustedWifi,
        ResumeOnCellular,
    }

    fun normalizeSsid(raw: String?): String {
        return raw.orEmpty().trim().removePrefix("\"").removeSuffix("\"")
    }

    fun isTrustedWifi(currentSsid: String?, trustedSsidFilter: String): Boolean {
        val filter = normalizeSsid(trustedSsidFilter)
        if (filter.isEmpty()) return true // Any Wi-Fi matches when filter is blank.
        val current = normalizeSsid(currentSsid)
        if (current.isEmpty() || current.equals("<unknown ssid>", ignoreCase = true)) return false
        return current.equals(filter, ignoreCase = true)
    }

    fun evaluate(
        enabled: Boolean,
        pauseOnWifi: Boolean,
        isWifiConnected: Boolean,
        isCellularConnected: Boolean,
        currentWifiSsid: String?,
        trustedWifiSsid: String,
    ): Action {
        if (!enabled) return Action.None
        return when {
            isWifiConnected && pauseOnWifi && isTrustedWifi(currentWifiSsid, trustedWifiSsid) ->
                Action.PauseOnTrustedWifi
            !isWifiConnected && isCellularConnected ->
                Action.ResumeOnCellular
            else -> Action.None
        }
    }
}
