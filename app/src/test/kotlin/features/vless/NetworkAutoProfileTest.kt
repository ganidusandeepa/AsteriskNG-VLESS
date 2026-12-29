// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkAutoProfileTest {

    @Test
    fun evaluate_handlesDisabledTrustedWifiAndCellularResume() {
        assertEquals(
            NetworkAutoProfile.Action.None,
            NetworkAutoProfile.evaluate(
                enabled = false,
                pauseOnWifi = true,
                isWifiConnected = true,
                isCellularConnected = false,
                currentWifiSsid = "\"HomeWiFi\"",
                trustedWifiSsid = "HomeWiFi",
            ),
        )
        assertEquals(
            NetworkAutoProfile.Action.PauseOnTrustedWifi,
            NetworkAutoProfile.evaluate(
                enabled = true,
                pauseOnWifi = true,
                isWifiConnected = true,
                isCellularConnected = false,
                currentWifiSsid = "\"HomeWiFi\"",
                trustedWifiSsid = "homewifi",
            ),
        )
        assertEquals(
            NetworkAutoProfile.Action.None,
            NetworkAutoProfile.evaluate(
                enabled = true,
                pauseOnWifi = true,
                isWifiConnected = true,
                isCellularConnected = false,
                currentWifiSsid = "\"CafeWiFi\"",
                trustedWifiSsid = "HomeWiFi",
            ),
        )
        assertEquals(
            NetworkAutoProfile.Action.PauseOnTrustedWifi,
            NetworkAutoProfile.evaluate(
                enabled = true,
                pauseOnWifi = true,
                isWifiConnected = true,
                isCellularConnected = false,
                currentWifiSsid = "<unknown ssid>",
                trustedWifiSsid = "",
            ),
        )
        assertEquals(
            NetworkAutoProfile.Action.ResumeOnCellular,
            NetworkAutoProfile.evaluate(
                enabled = true,
                pauseOnWifi = true,
                isWifiConnected = false,
                isCellularConnected = true,
                currentWifiSsid = null,
                trustedWifiSsid = "HomeWiFi",
            ),
        )
    }
}
