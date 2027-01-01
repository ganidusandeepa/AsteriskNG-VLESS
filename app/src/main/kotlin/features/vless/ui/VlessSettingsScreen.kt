// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.LocalAppStateStore
import app.LocalNavigator
import app.LocalUpdateAppState
import app.collectAppState
import app.navigation.Route
import data.backup.AppBackupRestorePreview
import engine.keepalive.KeepAliveTargetMode
import engine.keepalive.formatKeepAliveSpeed
import engine.proxy.ProxyServiceResult
import engine.root.sharing.RootTetherStatus
import features.settings.SettingsRestoreConfirmDialog
import features.settings.sheets.sanitizeExternalInterfaces
import features.settings.usecase.RootBootScriptResult
import features.settings.usecase.SwitchRunModeResult
import features.vless.MonthlyDataUsageStore
import features.vless.RootTransportMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import system.ANDROID_PACKAGE_SCOPE_ALL
import system.InstalledPackageInfo
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.AuthenticityCheck
import top.yukonga.miuix.kmp.icon.symbol.BatteryPowerSavingMode
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.ConnectionSpeed
import top.yukonga.miuix.kmp.icon.symbol.GlobalVpn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import top.yukonga.miuix.kmp.icon.symbol.ConvertFile
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.MindMap
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Power
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Sleep
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VlessSettingsScreen(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val services = LocalAppServices.current
    val navigator = LocalNavigator.current
    val appState by LocalAppStateStore.current.collectAppState()
    val updateAppState = LocalUpdateAppState.current
    val controller = services.vlessRootController
    val state by controller.uiState.collectAsState()
    val keepAliveController = services.mobileKeepAliveController
    val keepAliveUi by keepAliveController.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current

    var showBypassPicker by remember { mutableStateOf(false) }
    var showKeepAliveSheet by remember { mutableStateOf(false) }
    var showSimPicker by remember { mutableStateOf(false) }
    var tetherStatus by remember { mutableStateOf<RootTetherStatus?>(null) }
    var isRefreshingTether by remember { mutableStateOf(false) }
    var activeCellularIfaces by remember { mutableStateOf<List<String>>(emptyList()) }
    var backupRestoreBusy by remember { mutableStateOf(false) }
    var pendingRestorePreview by remember { mutableStateOf<AppBackupRestorePreview?>(null) }

    LaunchedEffect(Unit) {
        controller.checkRootStatus()
        controller.refreshNormalVpnStatus()
        controller.refreshLowLatencyTcpStatus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                top = contentPadding.calculateTopPadding() + 12.dp,
                start = 20.dp,
                end = 20.dp,
                bottom = contentPadding.calculateBottomPadding() + 108.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Bold Left-Aligned Header + Root Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
            )

            val rootBadgeColor = when (state.rootAvailable) {
                true -> colors.connectedEmerald
                false -> colors.errorRed
                null -> colors.latencyAmber
            }
            val rootBadgeText = when (state.rootAvailable) {
                true -> "su · Root"
                false -> "No Root"
                null -> "Checking..."
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(50),
                backdrop = backdrop,
                blurRadius = 18.dp,
                containerColor = rootBadgeColor.copy(alpha = 0.12f),
                glassAlpha = 0.78f,
                borderColor = rootBadgeColor.copy(alpha = 0.30f),
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier.tactileClickable {
                    scope.launch {
                        try {
                            controller.checkRootStatus()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            services.tipNotifier.show(t.message ?: "Root check failed")
                        }
                    }
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(rootBadgeColor),
                    )
                    Text(
                        text = rootBadgeText,
                        style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = rootBadgeColor,
                    )
                }
            }
        }

        // Section 1: Kernel Engine (Stitch 3-segment horizontal capsule bar)
        SettingsSectionLabel(title = "Root Engine")
        val engineModes = remember {
            listOf(
                Triple(RootTransportMode.Bpf2Socks, "eBPF", "Cgroup socket hook · High throughput"),
                Triple(RootTransportMode.Tproxy, "TProxy", "Zero-copy kernel intercept · Lowest battery"),
                Triple(RootTransportMode.Tun2Socks, "TUN", "Virtual interface compatibility mode"),
            )
        }
        val selectedEngineIdx = engineModes.indexOfFirst { it.first == state.transportMode }.coerceAtLeast(0)
        val density = LocalDensity.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .m3StaggerEnter(0, batterySaverEnabled),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                backdrop = backdrop,
                blurRadius = 22.dp,
                containerColor = colors.surfaceContainer,
                glassAlpha = 0.86f,
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(4.dp),
                ) {
                    val segW = maxWidth / engineModes.size
                    val segWPx = with(density) { segW.toPx() }
                    val animIdx by animateFloatAsState(
                        targetValue = selectedEngineIdx.toFloat(),
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                        label = "root-engine-seg",
                    )
                    Box(
                        modifier = Modifier
                            .graphicsLayer { translationX = segWPx * animIdx }
                            .width(segW)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.primaryContainer)
                            .border(0.8.dp, colors.connectedEmerald.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        engineModes.forEach { (mode, label, _) ->
                            val selected = state.transportMode == mode
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (state.transportMode == mode) return@clickable
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            try {
                                                when (val res = controller.switchRootMode(mode)) {
                                                    is SwitchRunModeResult.RootUnavailable -> services.tipNotifier.show("Root (su) unavailable")
                                                    is SwitchRunModeResult.StopFailed -> services.tipNotifier.show(res.error.message ?: "Stop failed")
                                                    is SwitchRunModeResult.Success -> services.tipNotifier.show("Switched to Root $label")
                                                }
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (t: Throwable) {
                                                services.tipNotifier.show(t.message ?: "Mode switch failed")
                                            }
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                        contentDescription = null,
                                        tint = colors.onPrimaryContainer,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = engineModes[selectedEngineIdx].third,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        // Section 2: Power & Throughput
        SettingsSectionLabel(title = "Power & Throughput")
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.BatteryPowerSavingMode,
                    badgeColor = colors.rootBlue,
                    title = "Deep Sleep Freeze",
                    subtitle = "Suspend idle core wakeups when off-screen",
                    checked = state.lowBatteryModeEnabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.setLowBatteryMode(enabled)
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Sleep,
                    badgeColor = colors.onSurfaceVariant,
                    title = "Silent Traffic Mode",
                    subtitle = "Disable notification polling for 0 idle wakeups",
                    checked = !appState.enableTrafficStatsNotification,
                    onCheckedChange = { disabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateAppState { current ->
                            current.copy(enableTrafficStatsNotification = !disabled)
                        }
                    },
                )
                SettingsInsetDivider()
                val tcpStatus = state.lowLatencyTcpStatus
                val tcpSubtitle = when {
                    tcpStatus.error != null -> "Root error: ${tcpStatus.error}"
                    state.lowLatencyTcpEnabled && tcpStatus.congestionControl.isNotBlank() -> {
                        val bbrTag = if (tcpStatus.bbrSupported) " · fq pacing" else " · kernel lacks BBR"
                        "Active: ${tcpStatus.congestionControl}$bbrTag · MTU probe"
                    }
                    tcpStatus.congestionControl.isNotBlank() && tcpStatus.bbrSupported -> {
                        "Opt-in BBR, fq pacing & MTU probe (now ${tcpStatus.congestionControl})"
                    }
                    tcpStatus.congestionControl.isNotBlank() -> {
                        "Opt-in buffers, TFO & MTU probe (now ${tcpStatus.congestionControl}, no BBR)"
                    }
                    else -> "Opt-in BBR, fq pacing & MTU probing (reversible)"
                }
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.ConnectionSpeed,
                    badgeColor = colors.connectedEmerald,
                    title = "Low-Latency TCP (BBR)",
                    subtitle = tcpSubtitle,
                    checked = state.lowLatencyTcpEnabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            try {
                                val res = controller.setRootLowLatencyTcp(enabled)
                                val msg = when {
                                    res.error != null -> res.error
                                    enabled && res.bbrSupported -> "Applied ${res.congestionControl} + ${res.appliedCount} TCP sysctls"
                                    enabled -> "Applied ${res.appliedCount} TCP sysctls (kernel has no BBR)"
                                    else -> "Restored default kernel TCP settings"
                                }
                                services.tipNotifier.show(msg)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                services.tipNotifier.show(t.message ?: "TCP tuning failed")
                            }
                        }
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Tune,
                    badgeColor = colors.onSurfaceVariant,
                    title = "Packet Sniffing",
                    subtitle = if (appState.enableSniffing) {
                        "On · Required for domain/geosite routing rules"
                    } else {
                        "Off · Lower Xray CPU & heat on global routing"
                    },
                    checked = appState.enableSniffing,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateAppState { current ->
                            current.copy(enableSniffing = enabled)
                        }
                    },
                )
                SettingsInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            controller.applyLowBatteryFullSpeedPreset(fullSpeedGlobalRouting = true)
                            scope.launch {
                                services.tipNotifier.show("Applied Full-Speed Low-Heat VLESS preset")
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(symbol = MiuixIcons.Symbol.ConnectionSpeed, tint = colors.latencyAmber)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Full-Speed Direct Preset",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "No Mux · No Sniff · Stale DNS · Root TPROXY",
                            style = VlessMonoStyle.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.connectedEmerald.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Apply",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.connectedEmerald,
                        )
                    }
                }
            }
        }

        // Section 3: Normal VPN Coexistence
        SettingsSectionLabel(title = "Normal VPN Coexistence")
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.AuthenticityCheck,
                    badgeColor = colors.connectedEmerald,
                    title = "Auto-Ignore tun+ Interfaces",
                    subtitle = if (state.activeNormalVpn.hasActiveNormalVpn) {
                        "Coexisting with ${state.activeNormalVpn.interfaceNames.joinToString(", ")}"
                    } else {
                        "Coexist with WireGuard, Proton & Android VPNs"
                    },
                    checked = state.normalVpnCoexistenceEnabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.setNormalVpnCoexistence(enabled)
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.GlobalVpn,
                    badgeColor = colors.onSurface,
                    title = "NetMerge FOSS Coexistence",
                    subtitle = if (state.activeNormalVpn.netMergeInstalled) {
                        "org.netmerge.android detected · UID auto-bypassed"
                    } else {
                        "Auto-bypass org.netmerge.android (Wi-Fi + Cellular)"
                    },
                    checked = state.netMergeCoexistenceEnabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        controller.setNetMergeCoexistence(enabled)
                    },
                )
                SettingsInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBypassPicker = true }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(symbol = MiuixIcons.Symbol.GridView, tint = colors.rootBlue)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Bypassed VPN Apps",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = if (state.normalVpnBypassPackages.isEmpty()) {
                                "Exclude control sockets from root intercept"
                            } else {
                                "${state.normalVpnBypassPackages.size} app(s) isolated"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.rootBlue.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${state.normalVpnBypassPackages.size}",
                            style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.rootBlue,
                        )
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                            contentDescription = null,
                            tint = colors.rootBlue,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }

        // Section 4: Root VPN Sharing (Hotspot / USB Tethering)
        SettingsSectionLabel(title = "VPN Sharing (Root Hotspot & USB)")
        val activeExt = remember(appState.externalInterfaces) {
            appState.externalInterfaces.sanitizeExternalInterfaces().toSet()
        }
        val wifiHotspotPrefixes = listOf("wlan+", "ap+", "softap+")
        val usbTetherPrefixes = listOf("rndis+", "usb+", "ncm+")
        val btTetherPrefixes = listOf("bnep+", "bt-pan+")
        val ethTetherPrefixes = listOf("eth+")
        fun toggleExtGroup(prefixes: List<String>, enabled: Boolean) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            updateAppState { current ->
                val next = if (enabled) {
                    (current.externalInterfaces + prefixes).sanitizeExternalInterfaces()
                } else {
                    current.externalInterfaces.filterNot { it in prefixes }.sanitizeExternalInterfaces()
                }
                current.copy(externalInterfaces = next)
            }
            if (state.isRunning) {
                scope.launch {
                    services.tipNotifier.show("Reconnect VPN to apply sharing change")
                }
            }
        }
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.GlobalVpn,
                    badgeColor = colors.connectedEmerald,
                    title = "Wi-Fi Hotspot",
                    subtitle = "Share root VPN over wlan+, ap+, softap+",
                    checked = wifiHotspotPrefixes.any { it in activeExt },
                    onCheckedChange = { enabled -> toggleExtGroup(wifiHotspotPrefixes, enabled) },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.ConnectionSpeed,
                    badgeColor = colors.rootBlue,
                    title = "USB Tethering",
                    subtitle = "Share root VPN over rndis+, usb+, ncm+",
                    checked = usbTetherPrefixes.any { it in activeExt },
                    onCheckedChange = { enabled -> toggleExtGroup(usbTetherPrefixes, enabled) },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Tune,
                    badgeColor = colors.onSurfaceVariant,
                    title = "Bluetooth Tethering",
                    subtitle = "Share root VPN over bnep+, bt-pan+",
                    checked = btTetherPrefixes.any { it in activeExt },
                    onCheckedChange = { enabled -> toggleExtGroup(btTetherPrefixes, enabled) },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.GridView,
                    badgeColor = colors.onSurfaceVariant,
                    title = "Ethernet Sharing",
                    subtitle = "Share root VPN over eth+",
                    checked = ethTetherPrefixes.any { it in activeExt },
                    onCheckedChange = { enabled -> toggleExtGroup(ethTetherPrefixes, enabled) },
                )
                SettingsInsetDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Connected Clients & Tether Traffic",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = colors.onSurface,
                            )
                            val summaryText = when (val ts = tetherStatus) {
                                null -> "Tap refresh to inspect ARP & DHCP leases"
                                else -> {
                                    val count = ts.clients.size
                                    val rx = MonthlyDataUsageStore.formatBytes(ts.traffic.rxBytes)
                                    val tx = MonthlyDataUsageStore.formatBytes(ts.traffic.txBytes)
                                    "$count client(s) · ↓ $rx  ↑ $tx"
                                }
                            }
                            Text(
                                text = summaryText,
                                style = VlessMonoStyle.copy(fontSize = 10.5.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceContainerHigh)
                                .clickable(enabled = !isRefreshingTether) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        isRefreshingTether = true
                                        try {
                                            tetherStatus = controller.inspectTetherClients(appState.externalInterfaces)
                                        } finally {
                                            isRefreshingTether = false
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                                    contentDescription = "Refresh tether clients",
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (isRefreshingTether) "..." else "Refresh",
                                    style = VlessMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                    color = colors.onSurface,
                                )
                            }
                        }
                    }
                    val clients = tetherStatus?.clients.orEmpty()
                    if (clients.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            clients.forEach { client ->
                                val title = client.hostname.ifBlank { client.ip }
                                Text(
                                    text = "$title · ${client.ip} (${client.iface})",
                                    style = VlessMonoStyle.copy(fontSize = 10.sp),
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Mobile Keep-Alive (No VPN Required)
        SettingsSectionLabel(title = "Mobile Keep-Alive (No VPN)")
        val kaCfg = keepAliveUi.config
        val kaStat = keepAliveUi.status
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Activity,
                    badgeColor = colors.rootBlue,
                    title = "Keep Mobile Data Alive",
                    subtitle = when {
                        !kaCfg.enabled -> "HTTP Range bursts to speedtest.net / fast.com"
                        kaStat.waitingForCellular -> kaStat.networkLabel
                        kaStat.activeHost.isNotBlank() && kaStat.lastLatencyMs != null -> {
                            val spd = kaStat.lastSpeedMbps?.let { " · ${formatKeepAliveSpeed(it)}" } ?: ""
                            "${kaStat.activeHost} · ${kaStat.lastLatencyMs} ms$spd"
                        }
                        else -> "${kaCfg.mode.shortLabel} · ${kaCfg.pulseMode.shortLabel} / ${kaCfg.sanitizedIntervalSeconds}s"
                    },
                    checked = kaCfg.enabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAliveController.setEnabled(enabled)
                    },
                )
                SettingsInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showKeepAliveSheet = true }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(symbol = MiuixIcons.Symbol.ConnectionSpeed, tint = colors.connectedEmerald)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Target, Burst Size & Interval",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = colors.onSurface,
                        )
                        val targetLabel = if (kaCfg.mode == KeepAliveTargetMode.Custom) {
                            kaCfg.customHost.ifBlank { "Custom domain / URL" }
                        } else {
                            kaCfg.mode.shortLabel
                        }
                        Text(
                            text = "$targetLabel · ${kaCfg.pulseMode.shortLabel} every ${kaCfg.sanitizedIntervalSeconds}s",
                            style = VlessMonoStyle.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                        contentDescription = null,
                        tint = colors.outline,
                        modifier = Modifier.size(14.dp),
                    )
                }
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.GlobalVpn,
                    badgeColor = colors.connectedEmerald,
                    title = "Mobile Data Only",
                    subtitle = "Pause on Wi-Fi · still runs over cellular with VPN on",
                    checked = kaCfg.cellularOnly,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAliveController.setCellularOnly(enabled)
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Sleep,
                    badgeColor = colors.onSurfaceVariant,
                    title = "Screen-Off Low-Power Backoff",
                    subtitle = "At least 5 min between pulses when display is off",
                    checked = kaCfg.screenOffBackoff,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAliveController.setScreenOffBackoff(enabled)
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Power,
                    badgeColor = colors.errorRed,
                    title = "Auto-Stop on Mobile Data Off",
                    subtitle = "Stop keep-alive when mobile data disconnects",
                    checked = kaCfg.autoStopOnMobileDisconnect,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAliveController.setAutoStopOnMobileDisconnect(enabled)
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Activity,
                    badgeColor = colors.connectedEmerald,
                    title = "Auto-Start on Mobile Data On",
                    subtitle = "Start keep-alive when mobile data connects",
                    checked = kaCfg.autoStartOnMobileConnect,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAliveController.setAutoStartOnMobileConnect(enabled)
                    },
                )
            }
        }

        // Section 6: Automation, Kill Switch & Failover
        SettingsSectionLabel(title = "Automation, Kill Switch & Failover")
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Power,
                    badgeColor = colors.connectedEmerald,
                    title = "Root Boot Auto-Start",
                    subtitle = "Install boot script for Root mode startup",
                    checked = appState.enableRootBootScript,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            val result = controller.setRootBootScript(enabled)
                            when (result) {
                                RootBootScriptResult.Success -> services.tipNotifier.show(
                                    if (enabled) "Root boot script enabled" else "Root boot script removed",
                                )
                                RootBootScriptResult.RootUnavailable -> services.tipNotifier.show("Root access unavailable")
                                RootBootScriptResult.MissingServer -> services.tipNotifier.show("Select a VLESS node first")
                                is RootBootScriptResult.Failed -> services.tipNotifier.show(
                                    result.error.message ?: "Boot script update failed",
                                )
                            }
                        }
                    },
                )
                SettingsInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            controller.refreshQuickSettingsTile()
                            scope.launch { services.tipNotifier.show("Quick Settings tile synced") }
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(symbol = MiuixIcons.Symbol.Refresh, tint = colors.rootBlue)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Sync Quick Settings Tile",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Force refresh status bar VPN toggle tile",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                        contentDescription = null,
                        tint = colors.outline,
                        modifier = Modifier.size(14.dp),
                    )
                }
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.AuthenticityCheck,
                    badgeColor = colors.errorRed,
                    title = "Root Kill Switch",
                    subtitle = "ROOT-only iptables chain (ASTERISK_KS) blocks cellular leaks",
                    checked = appState.enableRootKillSwitch,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            val res = controller.setRootKillSwitch(enabled)
                            val msg = when {
                                res.error != null -> res.error
                                enabled && res.active -> "Root kill switch active"
                                else -> "Root kill switch disabled"
                            }
                            services.tipNotifier.show(msg)
                        }
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.ConnectionSpeed,
                    badgeColor = colors.latencyAmber,
                    title = "Auto-Failover & Smart Node",
                    subtitle = "Pick fastest working node on Test All or connect failure",
                    checked = appState.enableAutoFailover,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateAppState { it.copy(enableAutoFailover = enabled) }
                    },
                )
                SettingsInsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                activeCellularIfaces = withContext(Dispatchers.IO) {
                                    controller.listActiveCellularInterfaces()
                                }
                                showSimPicker = true
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(symbol = MiuixIcons.Symbol.GlobalVpn, tint = colors.onSurfaceVariant)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Dual-SIM Cellular Interface",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = appState.preferredCellularInterface.ifBlank { "Auto (default cellular interface)" },
                            style = VlessMonoStyle.copy(fontSize = 11.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                        contentDescription = null,
                        tint = colors.outline,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        // Section 7: Per-Network Auto-Profiles
        SettingsSectionLabel(title = "Per-Network Auto-Profiles")
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Activity,
                    badgeColor = colors.rootBlue,
                    title = "Enable Auto-Profiles",
                    subtitle = "Event-driven Wi-Fi / Mobile switch (zero polling)",
                    checked = appState.enableNetworkAutoProfile,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateAppState { it.copy(enableNetworkAutoProfile = enabled) }
                    },
                )
                SettingsInsetDivider()
                SettingsSwitchRow(
                    symbol = MiuixIcons.Symbol.Sleep,
                    badgeColor = colors.onSurfaceVariant,
                    title = "Pause on Wi-Fi / Resume on Mobile",
                    subtitle = "Disconnect on trusted Wi-Fi and reconnect on cellular",
                    checked = appState.autoProfilePauseOnWifi,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateAppState { it.copy(autoProfilePauseOnWifi = enabled) }
                    },
                )
                SettingsInsetDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Trusted Wi-Fi SSID (Optional)",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                        color = colors.onSurface,
                    )
                    val ssidState = rememberTextFieldState(appState.autoProfileTrustedWifiSsid)
                    LaunchedEffect(appState.autoProfileTrustedWifiSsid) {
                        if (ssidState.text.toString() != appState.autoProfileTrustedWifiSsid) {
                            ssidState.edit { replace(0, length, appState.autoProfileTrustedWifiSsid) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            if (ssidState.text.isEmpty()) {
                                Text(
                                    text = "Blank = any Wi-Fi network",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                )
                            }
                            BasicTextField(
                                state = ssidState,
                                textStyle = VlessMonoStyle.copy(fontSize = 12.sp, color = colors.onSurface),
                                lineLimits = TextFieldLineLimits.SingleLine,
                                cursorBrush = SolidColor(colors.onSurface),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.connectedEmerald)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val saved = ssidState.text.toString().trim()
                                    updateAppState { it.copy(autoProfileTrustedWifiSsid = saved) }
                                    scope.launch {
                                        services.tipNotifier.show(
                                            if (saved.isBlank()) "Auto-profile matches any Wi-Fi" else "Saved SSID: $saved",
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = colors.onConnectedEmerald,
                            )
                        }
                    }
                }
            }
        }

        // Section 8: Backup & Restore
        SettingsSectionLabel(title = "Backup & Restore")
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DiagnosticNavRow(MiuixIcons.Symbol.ConvertFile, colors.connectedEmerald, "Export Backup (JSON)") {
                    if (!backupRestoreBusy) {
                        val current = appState
                        backupRestoreBusy = true
                        scope.launch {
                            try {
                                runCatching {
                                    services.appBackupUseCase.export(current)
                                }.onSuccess { exported ->
                                    if (exported) services.tipNotifier.show("Backup exported")
                                }.onFailure { err ->
                                    services.tipNotifier.show(err.message ?: "Backup export failed")
                                }
                            } finally {
                                backupRestoreBusy = false
                            }
                        }
                    }
                }
                SettingsInsetDivider()
                DiagnosticNavRow(MiuixIcons.Symbol.Replace, colors.rootBlue, "Restore Backup (JSON)") {
                    if (!backupRestoreBusy) {
                        backupRestoreBusy = true
                        scope.launch {
                            try {
                                runCatching {
                                    services.appBackupUseCase.readRestorePreview()
                                }.onSuccess { preview ->
                                    pendingRestorePreview = preview
                                }.onFailure { err ->
                                    services.tipNotifier.show(err.message ?: "Failed to read backup")
                                }
                            } finally {
                                backupRestoreBusy = false
                            }
                        }
                    }
                }
            }
        }

        // Section 9: Core & Diagnostics
        SettingsSectionLabel(title = "Core & Diagnostics")
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.78f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .m3StaggerEnter(5, batterySaverEnabled),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DiagnosticNavRow(MiuixIcons.Symbol.Stopwatch, colors.rootBlue, "Core & Engine Logs") {
                    navigator.push(Route.CoreLogs)
                }
                SettingsInsetDivider()
                DiagnosticNavRow(MiuixIcons.Symbol.Share, colors.connectedEmerald, "Subscriptions & Groups") {
                    navigator.push(Route.SubscriptionGroupList)
                }
                SettingsInsetDivider()
                DiagnosticNavRow(MiuixIcons.Symbol.GlobalVpn, colors.latencyAmber, "GeoIP & Rule Resources") {
                    navigator.push(Route.ResourceManagement)
                }
                SettingsInsetDivider()
                DiagnosticNavRow(MiuixIcons.Symbol.Info, colors.onSurfaceVariant, "About AsteriskNG") {
                    navigator.push(Route.About)
                }
            }
        }
    }

    if (showBypassPicker) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        var allPackages by remember { mutableStateOf<List<InstalledPackageInfo>>(emptyList()) }
        val pickerQueryState = rememberTextFieldState("")
        val pickerQuery = pickerQueryState.text.toString()
        var draftSelection by remember(state.normalVpnBypassPackages) {
            mutableStateOf(state.normalVpnBypassPackages.toSet())
        }

        LaunchedEffect(Unit) {
            val selfPkg = context.packageName
            allPackages = withContext(Dispatchers.IO) {
                runCatching {
                    services.packageCatalog.getCurrentUserPackagesInfo(ANDROID_PACKAGE_SCOPE_ALL)
                        .filterNot { it.packageName == selfPkg }
                        .distinctBy { it.packageName }
                        .sortedWith(
                            compareByDescending<InstalledPackageInfo> { it.packageName in draftSelection }
                                .thenBy { it.appLabel.ifBlank { it.packageName }.lowercase() },
                        )
                }.getOrDefault(emptyList())
            }
        }

        val visibleApps = remember(allPackages, pickerQuery) {
            val q = pickerQuery.trim().lowercase()
            if (q.isEmpty()) {
                allPackages
            } else {
                allPackages.filter {
                    it.appLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showBypassPicker = false },
            sheetState = sheetState,
            containerColor = colors.surfaceContainerLow,
            contentColor = colors.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Bypass Normal VPN App UIDs",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    color = colors.onSurface,
                )
                Text(
                    text = "Select VPN clients (e.g. WireGuard, Proton, Cloudflare) to keep them isolated from root TPROXY.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerLowest)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (pickerQuery.isEmpty()) {
                            Text(
                                text = "Search installed VPN apps...",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }
                        BasicTextField(
                            state = pickerQueryState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.rootBlue),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(visibleApps, key = { it.packageName }) { pkg ->
                        val checked = pkg.packageName in draftSelection
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    draftSelection = if (checked) {
                                        draftSelection - pkg.packageName
                                    } else {
                                        draftSelection + pkg.packageName
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { next ->
                                    draftSelection = if (next) {
                                        draftSelection + pkg.packageName
                                    } else {
                                        draftSelection - pkg.packageName
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.rootBlue,
                                    checkmarkColor = colors.onRootBlue,
                                    uncheckedColor = colors.outline,
                                ),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pkg.appLabel.ifBlank { pkg.packageName },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = pkg.packageName,
                                    style = VlessMonoStyle.copy(fontSize = 11.sp),
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        controller.setNormalVpnBypassPackages(draftSelection.sorted())
                        showBypassPicker = false
                        scope.launch {
                            services.tipNotifier.show("Saved ${draftSelection.size} bypassed app(s)")
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.rootBlue,
                        contentColor = colors.onRootBlue,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Save Bypass List", fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showKeepAliveSheet) {
        KeepAliveConfigSheet(onDismiss = { showKeepAliveSheet = false })
    }

    if (showSimPicker) {
        val simSheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        val options = remember(activeCellularIfaces) {
            listOf("" to "Auto (default active SIM)") + activeCellularIfaces.map { it to it }
        }
        ModalBottomSheet(
            onDismissRequest = { showSimPicker = false },
            sheetState = simSheetState,
            containerColor = colors.surfaceContainer,
            contentColor = colors.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Dual-SIM Cellular Interface",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Text(
                    text = if (activeCellularIfaces.isEmpty()) {
                        "No active cellular interfaces detected right now. Auto will follow Android's default SIM."
                    } else {
                        "Select which cellular interface the Rust keep-alive daemon binds first."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                options.forEach { (iface, label) ->
                    val selected = appState.preferredCellularInterface == iface
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.onSurface.copy(alpha = 0.12f) else colors.surfaceContainerHigh)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updateAppState { it.copy(preferredCellularInterface = iface) }
                                showSimPicker = false
                                scope.launch {
                                    services.tipNotifier.show(
                                        if (iface.isBlank()) "Cellular interface: Auto" else "Preferred SIM: $iface",
                                    )
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = label,
                            style = VlessMonoStyle.copy(fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                            color = colors.onSurface,
                        )
                        if (selected) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                contentDescription = "Selected",
                                tint = colors.connectedEmerald,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    SettingsRestoreConfirmDialog(
        preview = pendingRestorePreview,
        onDismissRequest = { pendingRestorePreview = null },
        onRestore = {
            val restorePreview = pendingRestorePreview
            if (restorePreview != null && !backupRestoreBusy) {
                backupRestoreBusy = true
                scope.launch {
                    try {
                        when (val result = services.proxyServiceUseCase.shutdown(appState.runMode)) {
                            is ProxyServiceResult.Success -> Unit
                            ProxyServiceResult.MissingServer -> Unit
                            is ProxyServiceResult.Failed -> {
                                services.tipNotifier.show(result.error.message ?: "Failed to stop service")
                                return@launch
                            }
                        }
                        if (appState.enableRootBootScript) {
                            when (val result = services.rootBootScriptUseCase.uninstall()) {
                                RootBootScriptResult.Success,
                                RootBootScriptResult.MissingServer -> Unit
                                RootBootScriptResult.RootUnavailable -> {
                                    services.tipNotifier.show("Root access unavailable")
                                    return@launch
                                }
                                is RootBootScriptResult.Failed -> {
                                    services.tipNotifier.show(result.error.message ?: "Boot script removal failed")
                                    return@launch
                                }
                            }
                        }
                        updateAppState { restorePreview.restoredState }
                        pendingRestorePreview = null
                        services.tipNotifier.show("Backup restored")
                    } catch (err: Throwable) {
                        services.tipNotifier.show(err.message ?: "Restore failed")
                    } finally {
                        backupRestoreBusy = false
                    }
                }
            }
        },
    )
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
        color = LocalVlessColors.current.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

@Composable
private fun SettingsInsetDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 56.dp, end = 16.dp)
            .height(0.7.dp)
            .background(LocalVlessColors.current.hairlineDivider),
    )
}

@Composable
private fun IconBadge(
    symbol: VariableSymbol,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun RootEngineRow(
    symbol: VariableSymbol,
    badgeColor: Color,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalVlessColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(symbol = symbol, tint = badgeColor)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (selected) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                contentDescription = "Selected",
                tint = colors.connectedEmerald,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    symbol: VariableSymbol,
    badgeColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalVlessColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(symbol = symbol, tint = badgeColor)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                color = colors.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        VlessM3Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun DiagnosticNavRow(
    symbol: VariableSymbol,
    badgeColor: Color,
    title: String,
    onClick: () -> Unit,
) {
    val colors = LocalVlessColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(symbol = symbol, tint = badgeColor)
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
            contentDescription = null,
            tint = colors.outline,
            modifier = Modifier.size(14.dp),
        )
    }
}
