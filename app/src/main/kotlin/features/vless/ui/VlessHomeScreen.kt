// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.os.Build
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.LocalAppStateStore
import app.LocalUpdateAppState
import app.collectAppState
import engine.network.toPortOrNull
import engine.proxy.isLocalProxyProtected
import androidx.compose.runtime.rememberUpdatedState
import features.vless.DataCapLevel
import features.vless.MonthlyDataCapAlert
import features.vless.MonthlyDataUsageSnapshot
import features.vless.MonthlyDataUsageStore
import features.vless.NetworkAutoProfile
import features.vless.PhysicalThroughputSampler
import features.vless.VpnExitIpChecker
import features.vless.VpnExitIpInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.LocalNavigator
import app.R
import app.modes.ProxyAppListModeBlacklist
import app.modes.ProxyAppListModeGlobal
import app.modes.ProxyAppListModeWhitelist
import app.navigation.Route
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import engine.keepalive.formatKeepAliveSpeed
import engine.proxy.ProxyServiceResult
import engine.proxy.latency.ProxyServerLatencyTestMode
import engine.proxy.latency.ProxyServerLatencyTestResult
import features.settings.usecase.SwitchRunModeResult
import features.vless.RootTransportMode
import features.vless.VlessNodeSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.AuthenticityCheck
import top.yukonga.miuix.kmp.icon.symbol.BatteryPowerSavingMode
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun VlessHomeScreen(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    contentPadding: PaddingValues,
    onNavigateToNodes: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val services = LocalAppServices.current
    val navigator = LocalNavigator.current
    val controller = services.vlessRootController
    val state by controller.uiState.collectAsState()
    val keepAliveController = services.mobileKeepAliveController
    val keepAliveUi by keepAliveController.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val appState by LocalAppStateStore.current.collectAppState()
    val updateAppState = LocalUpdateAppState.current
    val context = LocalContext.current
    var isConnecting by remember { mutableStateOf(false) }
    var endpointExpanded by remember { mutableStateOf(true) }
    var showKeepAliveSheet by remember { mutableStateOf(false) }
    var rimSweepTrigger by remember { mutableIntStateOf(0) }
    var heroPingResult by remember { mutableStateOf<ProxyServerLatencyTestResult?>(null) }
    var isTestingLatency by remember { mutableStateOf(false) }
    var exitIpInfo by remember { mutableStateOf<VpnExitIpInfo?>(null) }
    var isFetchingExitIp by remember { mutableStateOf(false) }
    var exitIpError by remember { mutableStateOf<String?>(null) }
    var hideExitIp by remember { mutableStateOf(false) }

    val refreshExitIp: () -> Unit = {
        if (!isFetchingExitIp) {
            scope.launch {
                isFetchingExitIp = true
                exitIpError = null
                try {
                    val result = VpnExitIpChecker.fetch(
                        fallbackProxyPort = appState.localProxyPort.toPortOrNull(),
                        fallbackProxyUsername = appState.localProxyUsername.trim(),
                        fallbackProxyPassword = appState.localProxyPassword,
                    )
                    result.onSuccess { info ->
                        exitIpInfo = info
                        exitIpError = null
                    }.onFailure { err ->
                        exitIpError = err.message?.take(48) ?: "Lookup failed"
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    exitIpError = t.message?.take(48) ?: "Lookup failed"
                } finally {
                    isFetchingExitIp = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        controller.checkRootStatus()
        controller.refreshNormalVpnStatus()
    }

    LaunchedEffect(state.selectedServer?.id) {
        heroPingResult = null
    }

    // Fetch VPN exit IP once after tunnel connects (0 background polling timers).
    LaunchedEffect(state.isRunning, state.selectedServer?.id) {
        if (!state.isRunning) {
            exitIpInfo = null
            exitIpError = null
            isFetchingExitIp = false
            return@LaunchedEffect
        }
        delay(1_200L)
        isFetchingExitIp = true
        exitIpError = null
        try {
            val result = VpnExitIpChecker.fetch(
                fallbackProxyPort = appState.localProxyPort.toPortOrNull(),
                fallbackProxyUsername = appState.localProxyUsername.trim(),
                fallbackProxyPassword = appState.localProxyPassword,
            )
            result.onSuccess { info ->
                exitIpInfo = info
                exitIpError = null
            }.onFailure { err ->
                exitIpError = err.message?.take(48) ?: "Lookup failed"
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            exitIpError = t.message?.take(48) ?: "Lookup failed"
        } finally {
            isFetchingExitIp = false
        }
    }

    // Event-driven Per-Network Auto-Profile (zero polling; only registered while enabled).
    val latestRunning by rememberUpdatedState(state.isRunning)
    val latestSelectedServer by rememberUpdatedState(state.selectedServer)
    val latestPauseOnWifi by rememberUpdatedState(appState.autoProfilePauseOnWifi)
    val latestTrustedSsid by rememberUpdatedState(appState.autoProfileTrustedWifiSsid)
    val latestBusy by rememberUpdatedState(isConnecting)
    DisposableEffect(context, appState.enableNetworkAutoProfile) {
        if (!appState.enableNetworkAutoProfile) {
            return@DisposableEffect onDispose {}
        }
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return@DisposableEffect onDispose {}
        var lastAction: NetworkAutoProfile.Action? = null

        fun evaluateCurrentNetwork() {
            if (latestBusy) return
            val caps = cm.activeNetwork?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }
            val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            val isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val ssid = if (isWifi && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { (caps?.transportInfo as? WifiInfo)?.ssid }.getOrNull()
            } else {
                null
            }
            val action = NetworkAutoProfile.evaluate(
                enabled = true,
                pauseOnWifi = latestPauseOnWifi,
                isWifiConnected = isWifi,
                isCellularConnected = isCell,
                currentWifiSsid = ssid,
                trustedWifiSsid = latestTrustedSsid,
            )
            if (action == lastAction) return
            lastAction = action
            when (action) {
                NetworkAutoProfile.Action.PauseOnTrustedWifi -> {
                    if (latestRunning) {
                        scope.launch {
                            controller.toggle(services.requestVpnPermission)
                            services.tipNotifier.show("Auto-profile: paused on Wi-Fi")
                        }
                    }
                }
                NetworkAutoProfile.Action.ResumeOnCellular -> {
                    if (!latestRunning && latestSelectedServer != null) {
                        scope.launch {
                            controller.connect(services.requestVpnPermission)
                            services.tipNotifier.show("Auto-profile: resumed on mobile data")
                        }
                    }
                }
                NetworkAutoProfile.Action.None -> Unit
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch { evaluateCurrentNetwork() }
            }
            override fun onLost(network: Network) {
                scope.launch { evaluateCurrentNetwork() }
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                scope.launch { evaluateCurrentNetwork() }
            }
        }
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(req, callback) }
        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    val selectedServer = state.selectedServer

    val toggleTunnel: () -> Unit = {
        if (selectedServer == null && !state.isRunning) {
            scope.launch { services.tipNotifier.show("Import or select a VLESS node first") }
            onNavigateToNodes()
        } else {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            rimSweepTrigger += 1
            scope.launch {
                isConnecting = true
                try {
                    val result = controller.toggle(services.requestVpnPermission)
                    when (result) {
                        is ProxyServiceResult.Failed -> {
                            if (appState.enableAutoFailover && !state.isRunning && state.servers.size > 1) {
                                services.tipNotifier.show("Connection failed — trying fastest fallback node...")
                                val fallback = controller.findAndSelectBestNode(
                                    excludeServerId = selectedServer?.id,
                                    requestVpnPermission = services.requestVpnPermission,
                                )
                                if (fallback != null) {
                                    controller.connect(services.requestVpnPermission)
                                    services.tipNotifier.show("Switched to ${fallback.first.remarks} (${fallback.second} ms)")
                                } else {
                                    services.tipNotifier.show(result.error.message ?: "Connection failed")
                                }
                            } else {
                                services.tipNotifier.show(result.error.message ?: "Connection failed")
                            }
                        }
                        ProxyServiceResult.MissingServer -> {
                            services.tipNotifier.show("Select a VLESS node first")
                        }
                        is ProxyServiceResult.Success -> {
                            if (result.proxyRunning && selectedServer != null) {
                                isTestingLatency = true
                                try {
                                    heroPingResult = controller.testLatency(
                                        serverId = selectedServer.id,
                                        mode = ProxyServerLatencyTestMode.RealConnection,
                                    )
                                } finally {
                                    isTestingLatency = false
                                }
                            }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    services.tipNotifier.show(t.message ?: t.javaClass.simpleName)
                } finally {
                    isConnecting = false
                    isTestingLatency = false
                }
            }
        }
    }

    // Dynamic Island top status label
    val dynamicCapsuleText = when {
        isConnecting -> "Handshaking…"
        isTestingLatency -> "Testing RTT…"
        state.activeNormalVpn.hasActiveNormalVpn -> "Coexist · ${state.activeNormalVpn.interfaceNames.firstOrNull() ?: "tun0"}"
        state.isRootMode && state.rootAvailable != false -> "Root Ready"
        state.isRootMode -> "No Root"
        else -> "VpnService"
    }
    val dynamicDotColor = when {
        isConnecting || isTestingLatency -> colors.rootBlue
        state.isRootMode && state.rootAvailable == false -> colors.errorRed
        state.isRunning || state.rootAvailable == true -> colors.connectedEmerald
        else -> colors.latencyAmber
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
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        // Top Header Bar with Dynamic Island-Style Expanding Status Capsule
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Asterisk",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                maxLines = 1,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(50),
                    backdrop = backdrop,
                    blurRadius = 18.dp,
                    containerColor = colors.surfaceContainer,
                    glassAlpha = 0.88f,
                    batterySaverEnabled = batterySaverEnabled,
                    modifier = Modifier
                        .tactileClickable { onNavigateToSettings() }
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                        ),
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
                                .background(dynamicDotColor),
                        )
                        AnimatedContent(
                            targetState = dynamicCapsuleText,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                            label = "dynamic-island-label",
                        ) { label ->
                            Text(
                                text = label,
                                style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }

                LiquidGlassSurface(
                    shape = CircleShape,
                    backdrop = backdrop,
                    blurRadius = 18.dp,
                    containerColor = colors.surfaceContainer,
                    glassAlpha = 0.88f,
                    batterySaverEnabled = batterySaverEnabled,
                    modifier = Modifier
                        .size(34.dp)
                        .tactileClickable { navigator.push(Route.CoreLogs) },
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Activity),
                            contentDescription = "Core Logs",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                LiquidGlassSurface(
                    shape = CircleShape,
                    backdrop = backdrop,
                    blurRadius = 18.dp,
                    containerColor = if (state.lowBatteryModeEnabled) {
                        colors.rootBlue.copy(alpha = 0.16f)
                    } else {
                        colors.surfaceContainer
                    },
                    glassAlpha = 0.88f,
                    borderColor = if (state.lowBatteryModeEnabled) {
                        colors.rootBlue.copy(alpha = 0.36f)
                    } else {
                        colors.glassBorder
                    },
                    batterySaverEnabled = batterySaverEnabled,
                    modifier = Modifier
                        .size(34.dp)
                        .tactileClickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = !state.lowBatteryModeEnabled
                            controller.setLowBatteryMode(next)
                            scope.launch {
                                services.tipNotifier.show(
                                    if (next) "Deep Sleep enabled" else "Deep Sleep disabled",
                                )
                            }
                        },
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.BatteryPowerSavingMode),
                            contentDescription = "Deep Sleep",
                            tint = if (state.lowBatteryModeEnabled) colors.rootBlue else colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        if (state.isRootMode && state.rootAvailable == false) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                backdrop = backdrop,
                blurRadius = 18.dp,
                containerColor = colors.latencyAmber.copy(alpha = 0.12f),
                glassAlpha = 0.88f,
                borderColor = colors.latencyAmber.copy(alpha = 0.34f),
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Root Access Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Switch to Android VPN mode to run without root.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.latencyAmber.copy(alpha = 0.16f))
                            .border(0.8.dp, colors.latencyAmber.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    when (val res = controller.switchRootMode(RootTransportMode.VpnService)) {
                                        is SwitchRunModeResult.Success -> services.tipNotifier.show("Switched to VPN Mode")
                                        is SwitchRunModeResult.StopFailed -> services.tipNotifier.show(res.error.message ?: "Failed to switch")
                                        is SwitchRunModeResult.RootUnavailable -> services.tipNotifier.show("VPN mode ready")
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "Use VPN Mode",
                            style = VlessMonoStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.latencyAmber,
                        )
                    }
                }
            }
        }

        // Hero Card: Tailscale + Apple Control Center Style (NO Big Green Circle Button)
        Box(modifier = Modifier.fillMaxWidth()) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(26.dp),
                backdrop = backdrop,
                blurRadius = 24.dp,
                containerColor = colors.surfaceContainer,
                glassAlpha = 0.78f,
                borderColor = if (state.isRunning) {
                    colors.connectedEmerald.copy(alpha = 0.28f)
                } else {
                    colors.glassBorder
                },
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    // Top Row: Connection State + Rolling Session Timer + Tailscale/iOS Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val orbComp by rememberLottieComposition(
                                LottieCompositionSpec.RawRes(R.raw.anim_vpn_orbit),
                            )
                            // Animate only during handshake so connected idle state renders at 0 FPS (lower GPU/heat).
                            val orbPlaying = isConnecting && !batterySaverEnabled
                            val orbProgress by animateLottieCompositionAsState(
                                composition = orbComp,
                                isPlaying = orbPlaying,
                                iterations = LottieConstants.IterateForever,
                                speed = 1.65f,
                            )
                            Box(
                                modifier = Modifier.size(46.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (orbComp != null) {
                                    LottieAnimation(
                                        composition = orbComp,
                                        progress = { if (orbPlaying) orbProgress else if (state.isRunning) 0.5f else 0.28f },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    val fallbackColor by animateColorAsState(
                                        targetValue = when {
                                            isConnecting -> colors.rootBlue
                                            state.isRunning -> colors.connectedEmerald
                                            else -> colors.outline
                                        },
                                        animationSpec = tween(220),
                                        label = "hero-orb-fallback",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(fallbackColor),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                AnimatedContent(
                                    targetState = when {
                                        isConnecting -> "Connecting"
                                        state.isRunning -> "Connected"
                                        else -> "Standby"
                                    },
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                    label = "hero-title-state",
                                ) { title ->
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                                        color = colors.onSurface,
                                    )
                                }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (state.isRunning) "Session" else "Ready ·",
                                    style = VlessMonoStyle.copy(fontSize = 11.5.sp),
                                    color = colors.onSurfaceVariant,
                                )
                                if (state.isRunning) {
                                    SessionTimerText(
                                        isRunning = true,
                                        color = colors.onSurfaceVariant,
                                    )
                                } else {
                                    Text(
                                        text = state.transportMode.shortLabel(),
                                        style = VlessMonoStyle.copy(fontSize = 11.5.sp),
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                if (state.lowBatteryModeEnabled) {
                                    Text(
                                        text = "· Low Battery",
                                        style = VlessMonoStyle.copy(fontSize = 11.5.sp),
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        }

                        AppleCapsuleSwitch(
                            checked = state.isRunning,
                            isConnecting = isConnecting,
                            onToggle = toggleTunnel,
                        )
                    }

                    // Live Route Topology Strip (Pulse shoots across only while connecting)
                    RouteTopologyStrip(
                        engineLabel = state.transportMode.shortLabel(),
                        exitNodeLabel = selectedServer?.remarks ?: "Select Node",
                        isConnected = state.isRunning,
                        isConnecting = isConnecting,
                        batterySaverEnabled = batterySaverEnabled,
                    )

                    // Live Throughput Sparkline Waveform (physical WAN RX only; 0 FPS idle when disconnected or Battery Saver)
                    ThroughputSparkline(
                        isConnected = state.isRunning,
                        batterySaverEnabled = batterySaverEnabled,
                        hasActiveVpn = state.activeNormalVpn.hasActiveNormalVpn ||
                            !state.isRootMode ||
                            state.transportMode == RootTransportMode.Tun2Socks,
                        isRootMode = state.isRootMode,
                    )

                    // 3-Column Hairline-Divided Telemetry Bar
                    val pingSuccess = heroPingResult as? ProxyServerLatencyTestResult.Success
                    val latencyText = when {
                        isTestingLatency -> "..."
                        pingSuccess != null -> "${pingSuccess.elapsedMillis} ms"
                        heroPingResult is ProxyServerLatencyTestResult.Failed -> "Timeout"
                        else -> "Ping"
                    }
                    val latencyColor = when {
                        pingSuccess != null && pingSuccess.elapsedMillis < 100 -> colors.connectedEmerald
                        pingSuccess != null -> colors.latencyAmber
                        heroPingResult is ProxyServerLatencyTestResult.Failed -> colors.errorRed
                        else -> colors.onSurfaceVariant
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.8.dp)
                            .background(colors.hairlineDivider),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = selectedServer != null && !isTestingLatency) {
                                    val serverId = selectedServer?.id ?: return@clickable
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        isTestingLatency = true
                                        try {
                                            heroPingResult = controller.testLatency(
                                                serverId = serverId,
                                                mode = ProxyServerLatencyTestMode.RealConnection,
                                            )
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            throw e
                                        } catch (t: Throwable) {
                                            services.tipNotifier.show(t.message ?: "Latency test failed")
                                        } finally {
                                            isTestingLatency = false
                                        }
                                    }
                                }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "LATENCY",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                color = colors.outline,
                            )
                            RollingTickerText(
                                text = latencyText,
                                style = VlessMonoStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = latencyColor,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(0.8.dp)
                                .height(26.dp)
                                .background(colors.hairlineDivider),
                        )

                        TelemetryColumn(
                            label = "SECURITY",
                            value = selectedServer?.security?.ifBlank { "NONE" }?.uppercase() ?: "VLESS",
                            valueColor = colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )

                        Box(
                            modifier = Modifier
                                .width(0.8.dp)
                                .height(26.dp)
                                .background(colors.hairlineDivider),
                        )

                        val vpnStatusText = when {
                            state.activeNormalVpn.hasActiveNormalVpn -> {
                                "${state.activeNormalVpn.interfaceNames.firstOrNull() ?: "tun0"} Safe"
                            }
                            state.normalVpnCoexistenceEnabled -> "tun+ Ready"
                            else -> "Disabled"
                        }
                        TelemetryColumn(
                            label = "NORMAL VPN",
                            value = vpnStatusText,
                            valueColor = if (state.normalVpnCoexistenceEnabled) colors.rootBlue else colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    state.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.errorRed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // One-shot Apple Intelligence perimeter light sweep on toggle
            OneShotRimSweep(
                triggerKey = rimSweepTrigger,
                accentColor = colors.connectedEmerald,
                secondaryColor = colors.rootBlue,
                cornerRadius = 26.dp,
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier.matchParentSize(),
            )
        }

        // VPN Exit IP Card (fetched once on connect or manual refresh; zero polling)
        VpnExitIpCard(
            backdrop = backdrop,
            batterySaverEnabled = batterySaverEnabled,
            isConnected = state.isRunning,
            info = exitIpInfo,
            isLoading = isFetchingExitIp,
            error = exitIpError,
            hidden = hideExitIp,
            onToggleHidden = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                hideExitIp = !hideExitIp
            },
            onRefresh = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                refreshExitIp()
            },
            onCopyIp = { ip ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("VPN Exit IP", ip))
                scope.launch { services.tipNotifier.show("Copied exit IP") }
            },
            modifier = Modifier.m3StaggerEnter(1, batterySaverEnabled),
        )

        // Monthly Data Usage Card (physical WAN RX + TX; sampled only while visible)
        val usageLifecycle = LocalLifecycleOwner.current
        var monthlyUsage by remember {
            mutableStateOf(MonthlyDataUsageSnapshot(yearMonth = MonthlyDataUsageStore.currentYearMonth()))
        }
        LaunchedEffect(usageLifecycle, state.isRunning, state.isRootMode, appState.monthlyDataLimitGb) {
            usageLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val next = withContext(Dispatchers.IO) {
                    MonthlyDataUsageStore.sampleAndPersist(context, allowRootFallback = state.isRootMode)
                }
                monthlyUsage = next
                withContext(Dispatchers.IO) {
                    MonthlyDataCapAlert.checkAndNotify(context, next, appState.monthlyDataLimitGb)
                }
            }
        }
        MonthlyDataUsageCard(
            backdrop = backdrop,
            batterySaverEnabled = batterySaverEnabled,
            usage = monthlyUsage,
            limitGb = appState.monthlyDataLimitGb,
            onCycleLimit = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val presets = MonthlyDataCapAlert.PresetLimitsGb
                val idx = presets.indexOf(appState.monthlyDataLimitGb)
                val nextLimit = presets[(idx + 1).mod(presets.size)]
                updateAppState { it.copy(monthlyDataLimitGb = nextLimit) }
                scope.launch {
                    val label = if (nextLimit <= 0) "Off" else "$nextLimit GB"
                    services.tipNotifier.show("Monthly mobile cap: $label")
                }
            },
            onRefresh = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    val next = withContext(Dispatchers.IO) {
                        MonthlyDataUsageStore.sampleAndPersist(context, allowRootFallback = state.isRootMode)
                    }
                    monthlyUsage = next
                    withContext(Dispatchers.IO) {
                        MonthlyDataCapAlert.checkAndNotify(context, next, appState.monthlyDataLimitGb)
                    }
                }
            },
            onReset = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    monthlyUsage = withContext(Dispatchers.IO) {
                        MonthlyDataUsageStore.resetCurrentMonth(context, allowRootFallback = state.isRootMode)
                    }
                    services.tipNotifier.show("Reset monthly data usage")
                }
            },
            modifier = Modifier.m3StaggerEnter(2, batterySaverEnabled),
        )

        // Non-Root / Local Proxy Share Card (LAN/Hotspot IP:Port + credentials)
        if (!state.isRootMode || appState.localProxyListenAllInterfaces) {
            var localShareAddrs by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
            var showProxyPassword by remember { mutableStateOf(false) }
            LaunchedEffect(state.isRunning, state.isRootMode, appState.localProxyListenAllInterfaces) {
                localShareAddrs = withContext(Dispatchers.IO) {
                    controller.listLocalShareIpv4Addresses()
                }
            }
            NonRootProxyShareCard(
                backdrop = backdrop,
                batterySaverEnabled = batterySaverEnabled,
                addresses = localShareAddrs,
                port = appState.localProxyPort,
                username = appState.localProxyUsername,
                password = appState.localProxyPassword,
                listenAllInterfaces = appState.localProxyListenAllInterfaces,
                isProtected = appState.isLocalProxyProtected,
                showPassword = showProxyPassword,
                onTogglePassword = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showProxyPassword = !showProxyPassword
                },
                onCopy = { label, value ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText(label, value))
                    scope.launch { services.tipNotifier.show("Copied $label") }
                },
                modifier = Modifier.m3StaggerEnter(3, batterySaverEnabled),
            )
        }

        // Active Endpoint Card (Expandable, NO cheesy vertical left bar)
        val chevronRotation by animateFloatAsState(
            targetValue = if (endpointExpanded) 180f else 0f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
            label = "endpoint-chevron",
        )

        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            backdrop = backdrop,
            blurRadius = 22.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.88f,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .tactileClickable {
                    if (selectedServer == null) {
                        onNavigateToNodes()
                    } else {
                        endpointExpanded = !endpointExpanded
                    }
                }
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "ACTIVE ENDPOINT",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = colors.outline,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Switch",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.rootBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onNavigateToNodes() }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        if (selectedServer != null) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                                contentDescription = "Toggle details",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .size(14.dp)
                                    .rotate(chevronRotation),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = selectedServer?.remarks ?: "No VLESS node selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = selectedServer?.let { "${it.host}:${it.port}" }
                                ?: "Tap Switch to paste or scan a vless:// profile",
                            style = VlessMonoStyle.copy(fontSize = 12.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val pingSuccess = heroPingResult as? ProxyServerLatencyTestResult.Success
                    if (pingSuccess != null) {
                        val badgeColor = if (pingSuccess.elapsedMillis < 100) {
                            colors.connectedEmerald
                        } else {
                            colors.latencyAmber
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${pingSuccess.elapsedMillis} ms",
                                style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = badgeColor,
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = endpointExpanded && selectedServer != null) {
                    val srv = selectedServer ?: return@AnimatedVisibility
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EndpointDetailTile(
                            label = "FLOW CONTROL",
                            value = srv.flow.ifBlank { "none" },
                            modifier = Modifier.weight(1f),
                        )
                        EndpointDetailTile(
                            label = "TRANSPORT",
                            value = "VLESS · ${srv.transport.uppercase()} · ${srv.security.uppercase()}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Quick Kernel Engine Mode Selector
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
                text = "KERNEL ENGINE",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = colors.outline,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EngineQuickTile(
                    title = "TPROXY",
                    subtitle = "Lowest battery",
                    selected = state.transportMode == RootTransportMode.Tproxy,
                    backdrop = backdrop,
                    batterySaverEnabled = batterySaverEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            try {
                                when (val res = controller.switchRootMode(RootTransportMode.Tproxy)) {
                                    is SwitchRunModeResult.RootUnavailable -> services.tipNotifier.show("Root (su) unavailable")
                                    is SwitchRunModeResult.StopFailed -> services.tipNotifier.show(res.error.message ?: "Stop failed")
                                    is SwitchRunModeResult.Success -> Unit
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                services.tipNotifier.show(t.message ?: "Mode switch failed")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                EngineQuickTile(
                    title = "BPF2SOCKS",
                    subtitle = "eBPF hook",
                    selected = state.transportMode == RootTransportMode.Bpf2Socks,
                    backdrop = backdrop,
                    batterySaverEnabled = batterySaverEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            try {
                                when (val res = controller.switchRootMode(RootTransportMode.Bpf2Socks)) {
                                    is SwitchRunModeResult.RootUnavailable -> services.tipNotifier.show("Root (su) unavailable")
                                    is SwitchRunModeResult.StopFailed -> services.tipNotifier.show(res.error.message ?: "Stop failed")
                                    is SwitchRunModeResult.Success -> Unit
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                services.tipNotifier.show(t.message ?: "Mode switch failed")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                EngineQuickTile(
                    title = "TUN2SOCKS",
                    subtitle = "Virtual tun",
                    selected = state.transportMode == RootTransportMode.Tun2Socks,
                    backdrop = backdrop,
                    batterySaverEnabled = batterySaverEnabled,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            try {
                                when (val res = controller.switchRootMode(RootTransportMode.Tun2Socks)) {
                                    is SwitchRunModeResult.RootUnavailable -> services.tipNotifier.show("Root (su) unavailable")
                                    is SwitchRunModeResult.StopFailed -> services.tipNotifier.show(res.error.message ?: "Stop failed")
                                    is SwitchRunModeResult.Success -> Unit
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                services.tipNotifier.show(t.message ?: "Mode switch failed")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2-Up Bento Status Tiles (Split Routing & Coexistence)
        val splitSummary = when (state.appSplitMode) {
            ProxyAppListModeWhitelist -> "Whitelist · ${state.selectedAppKeys.size} apps"
            ProxyAppListModeBlacklist -> "Blacklist · ${state.selectedAppKeys.size} apps"
            else -> "Global · All UIDs"
        }
        val coexistSummary = buildString {
            append(if (state.normalVpnCoexistenceEnabled) "tun+ Auto" else "Disabled")
            if (state.normalVpnBypassPackages.isNotEmpty()) {
                append(" · ${state.normalVpnBypassPackages.size} bypassed")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                backdrop = backdrop,
                blurRadius = 20.dp,
                containerColor = colors.surfaceContainer,
                glassAlpha = 0.88f,
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier
                    .weight(1f)
                    .tactileClickable { onNavigateToApps() },
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.rootBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.GridView),
                            contentDescription = null,
                            tint = colors.rootBlue,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Split Routing",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = splitSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                backdrop = backdrop,
                blurRadius = 20.dp,
                containerColor = colors.surfaceContainer,
                glassAlpha = 0.88f,
                batterySaverEnabled = batterySaverEnabled,
                modifier = Modifier
                    .weight(1f)
                    .tactileClickable { onNavigateToSettings() },
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.connectedEmerald.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.AuthenticityCheck),
                            contentDescription = null,
                            tint = colors.connectedEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Coexistence",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = coexistSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Standalone Mobile Connection Keep-Alive Strip (works even with VPN OFF)
        val kaConfig = keepAliveUi.config
        val kaStatus = keepAliveUi.status
        val kaEngineTag = if (kaStatus.usingRustDaemon) {
            if (kaStatus.boundIface.isNotBlank()) "RUST ${kaStatus.boundIface}" else "RUST"
        } else {
            ""
        }
        val kaSubtitle = when {
            !kaConfig.enabled -> "${kaConfig.mode.shortLabel} · ${kaConfig.pulseMode.shortLabel} / ${kaConfig.sanitizedIntervalSeconds}s · No VPN"
            kaStatus.waitingForCellular -> listOfNotNull(kaEngineTag.ifBlank { null }, kaStatus.networkLabel, "Every ${kaConfig.sanitizedIntervalSeconds}s").joinToString(" · ")
            kaStatus.activeHost.isNotBlank() && kaStatus.lastLatencyMs != null -> {
                val speedSuffix = kaStatus.lastSpeedMbps?.let { " · ${formatKeepAliveSpeed(it)}" } ?: ""
                val prefix = if (kaEngineTag.isNotBlank()) "$kaEngineTag · " else ""
                "$prefix${kaStatus.activeHost} · ${kaStatus.lastLatencyMs} ms$speedSuffix"
            }
            kaStatus.activeHost.isNotBlank() -> "${kaStatus.activeHost} · ${kaConfig.pulseMode.shortLabel} / ${kaConfig.sanitizedIntervalSeconds}s"
            else -> "${kaConfig.mode.shortLabel} · ${kaConfig.pulseMode.shortLabel} · Starting..."
        }

        LiquidGlassSurface(
            shape = RoundedCornerShape(20.dp),
            backdrop = backdrop,
            blurRadius = 20.dp,
            containerColor = colors.surfaceContainer,
            glassAlpha = 0.88f,
            borderColor = if (kaConfig.enabled) colors.rootBlue.copy(alpha = 0.34f) else colors.glassBorder,
            batterySaverEnabled = batterySaverEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .tactileClickable { showKeepAliveSheet = true },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (kaConfig.enabled) colors.rootBlue.copy(alpha = 0.16f) else colors.surfaceContainerHigh,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Activity),
                        contentDescription = null,
                        tint = when {
                            kaConfig.enabled && !kaStatus.waitingForCellular -> colors.connectedEmerald
                            kaConfig.enabled -> colors.rootBlue
                            else -> colors.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Mobile Keep-Alive",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                        color = colors.onSurface,
                    )
                    Text(
                        text = kaSubtitle,
                        style = VlessMonoStyle.copy(fontSize = 11.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                VlessM3Switch(
                    checked = kaConfig.enabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAliveController.setEnabled(enabled)
                    },
                )
            }
        }
    }

    if (showKeepAliveSheet) {
        KeepAliveConfigSheet(onDismiss = { showKeepAliveSheet = false })
    }
}

@Composable
private fun RouteTopologyStrip(
    engineLabel: String,
    exitNodeLabel: String,
    isConnected: Boolean,
    isConnecting: Boolean,
    batterySaverEnabled: Boolean,
) {
    val colors = LocalVlessColors.current
    val pulseProgress = if (isConnecting && !batterySaverEnabled) {
        val infinite = rememberInfiniteTransition(label = "handshake-pulse")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 760, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "handshake-pulse-x",
        )
        value
    } else {
        -1f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerLow)
            .border(
                width = 0.7.dp,
                color = colors.hairlineDivider,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "DEVICE",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                color = colors.outline,
            )
            Text(
                text = "Root UIDs",
                style = VlessMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = size.height * 0.5f
                val lineColor = when {
                    isConnected -> colors.connectedEmerald.copy(alpha = 0.80f)
                    isConnecting -> colors.onSurface.copy(alpha = 0.65f)
                    else -> colors.outlineVariant
                }
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.4.dp.toPx(),
                )
                if (pulseProgress in 0f..1f) {
                    val px = size.width * pulseProgress
                    drawCircle(
                        color = if (isConnected) colors.connectedEmerald else colors.onSurface,
                        radius = 3.5.dp.toPx(),
                        center = Offset(px, y),
                    )
                }
            }
            val pillTint = when {
                isConnected -> colors.connectedEmerald
                isConnecting -> colors.onSurface
                else -> colors.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.surfaceContainer)
                    .border(0.7.dp, pillTint.copy(alpha = 0.38f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = engineLabel,
                    style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                    color = pillTint,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = "EXIT NODE",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                color = colors.outline,
            )
            Text(
                text = exitNodeLabel,
                style = VlessMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TelemetryColumn(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = colors.outline,
        )
        Text(
            text = value,
            style = VlessMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EndpointDetailTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
            color = colors.outline,
        )
        Text(
            text = value,
            style = VlessMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EngineQuickTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        backdrop = backdrop,
        blurRadius = 18.dp,
        containerColor = if (selected) colors.onSurface else colors.surfaceContainer,
        glassAlpha = if (selected) 1.0f else 0.92f,
        borderColor = if (selected) colors.onSurface else colors.glassBorder,
        showSpecularEdge = false,
        batterySaverEnabled = batterySaverEnabled,
        modifier = modifier.tactileClickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (selected) colors.background else colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                color = if (selected) colors.background.copy(alpha = 0.68f) else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun RootTransportMode.shortLabel(): String {
    return when (this) {
        RootTransportMode.Tproxy -> "TPROXY"
        RootTransportMode.Bpf2Socks -> "BPF2SOCKS"
        RootTransportMode.Tun2Socks -> "TUN2SOCKS"
        RootTransportMode.VpnService -> "VPN"
    }
}

@Composable
private fun SessionTimerText(
    isRunning: Boolean,
    color: Color,
) {
    var sessionSeconds by remember(isRunning) { mutableLongStateOf(0L) }
    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            sessionSeconds += 1L
        }
    }
    Text(
        text = formatDurationHms(sessionSeconds),
        style = VlessMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
        color = color,
    )
}

private fun formatDurationHms(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}

private fun isPhysicalWifiActive(cm: ConnectivityManager?): Boolean {
    if (cm == null) return false
    return try {
        val active = cm.activeNetwork
        val activeCaps = active?.let { cm.getNetworkCapabilities(it) }
        if (activeCaps != null && !activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            return activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        }
        // When a VPN is the default network, inspect underlying non-VPN networks for Wi-Fi.
        @Suppress("DEPRECATION")
        cm.allNetworks.any { net ->
            val caps = cm.getNetworkCapabilities(net) ?: return@any false
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    } catch (_: Throwable) {
        false
    }
}

@Composable
private fun ThroughputSparkline(
    isConnected: Boolean,
    batterySaverEnabled: Boolean,
    hasActiveVpn: Boolean,
    isRootMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val maxSamples = 20
    val samples = remember { mutableStateListOf<Float>() }
    var currentMbps by remember { mutableStateOf(0f) }
    var sampleUnavailable by remember { mutableStateOf(false) }

    LaunchedEffect(isConnected, batterySaverEnabled, hasActiveVpn, isRootMode, lifecycleOwner) {
        if (!isConnected || batterySaverEnabled) {
            currentMbps = 0f
            sampleUnavailable = false
            samples.clear()
            return@LaunchedEffect
        }
        val cm = context.getSystemService(ConnectivityManager::class.java)
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val readSample = suspend {
                val isWifiActive = isPhysicalWifiActive(cm)
                withContext(Dispatchers.IO) {
                    PhysicalThroughputSampler.readPhysicalRxBytes(
                        hasActiveVpn = hasActiveVpn,
                        isWifiActive = isWifiActive,
                        // Never spawn a root shell inside a repeating UI polling loop (saves CPU/heat).
                        isRootMode = false,
                    )
                }
            }
            var lastBytes = readSample()
            var lastTimeMs = System.currentTimeMillis()
            sampleUnavailable = lastBytes < 0L
            while (true) {
                delay(3_000L)
                val nowBytes = readSample()
                val nowTimeMs = System.currentTimeMillis()
                sampleUnavailable = nowBytes < 0L
                val dtSec = ((nowTimeMs - lastTimeMs).coerceAtLeast(1L)) / 1_000.0
                if (lastBytes >= 0L && nowBytes >= lastBytes) {
                    val deltaBytes = (nowBytes - lastBytes).toDouble()
                    val mbps = ((deltaBytes * 8.0) / 1_000_000.0 / dtSec).toFloat().coerceAtLeast(0f)
                    currentMbps = mbps
                    samples.add(mbps)
                    while (samples.size > maxSamples) {
                        samples.removeAt(0)
                    }
                }
                lastBytes = nowBytes
                lastTimeMs = nowTimeMs
            }
        }
    }

    val rateLabel = when {
        !isConnected -> "IDLE"
        batterySaverEnabled -> "SAVING"
        sampleUnavailable -> "TUNNEL"
        currentMbps >= 10f -> "%.1f Mbps".format(currentMbps)
        currentMbps >= 0.1f -> "%.2f Mbps".format(currentMbps)
        else -> "%.0f Kbps".format(currentMbps * 1_000f)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (hasActiveVpn) "THROUGHPUT (PHY RX)" else "THROUGHPUT (RX)",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                color = colors.outline,
            )
            Text(
                text = rateLabel,
                style = VlessMonoStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (isConnected && !batterySaverEnabled) colors.onSurface else colors.onSurfaceVariant,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val w = size.width
            val h = size.height
            val padY = 4.dp.toPx()
            val usableH = (h - padY * 2f).coerceAtLeast(1f)

            // Crisp horizontal hairline baseline grid (pure AMOLED neutral)
            drawLine(
                color = colors.hairlineDivider,
                start = Offset(0f, h - padY),
                end = Offset(w, h - padY),
                strokeWidth = 0.8.dp.toPx(),
            )
            drawLine(
                color = colors.hairlineDivider.copy(alpha = 0.5f),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 0.6.dp.toPx(),
            )

            if (!isConnected || samples.size < 2) {
                // Quiet monochrome flat baseline when idle or awaiting samples
                drawLine(
                    color = colors.outline.copy(alpha = 0.55f),
                    start = Offset(0f, h - padY),
                    end = Offset(w, h - padY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                return@Canvas
            }

            val peak = samples.maxOrNull()?.coerceAtLeast(1.0f) ?: 1.0f
            val stepX = w / (maxSamples - 1).coerceAtLeast(1)
            val startOffset = (maxSamples - samples.size) * stepX
            val path = Path()
            var lastX = 0f
            var lastY = h - padY

            samples.forEachIndexed { idx, value ->
                val x = startOffset + idx * stepX
                val normalized = (value / peak).coerceIn(0f, 1f)
                val y = (h - padY) - (normalized * usableH)
                if (idx == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
                lastX = x
                lastY = y
            }

            val fillPath = Path().apply {
                addPath(path)
                lineTo(lastX, h - padY)
                lineTo(startOffset, h - padY)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.connectedEmerald.copy(alpha = 0.22f), Color.Transparent),
                    startY = padY,
                    endY = h - padY,
                ),
            )
            drawPath(
                path = path,
                color = colors.connectedEmerald,
                style = Stroke(
                    width = 1.7.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawCircle(
                color = colors.connectedEmerald,
                radius = 3.dp.toPx(),
                center = Offset(lastX, lastY),
            )
        }
    }
}

@Composable
private fun VpnExitIpCard(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    isConnected: Boolean,
    info: VpnExitIpInfo?,
    isLoading: Boolean,
    error: String?,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    onRefresh: () -> Unit,
    onCopyIp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val statusDotColor = when {
        !isConnected -> colors.outline
        isLoading -> colors.latencyAmber
        info != null -> colors.connectedEmerald
        !error.isNullOrBlank() -> colors.errorRed
        else -> colors.outline
    }
    val ipDisplay = when {
        !isConnected -> "Not connected"
        isLoading && info == null -> "Detecting exit IP…"
        info != null && hidden -> "• • • • . • • • . • • •"
        info != null -> info.ip
        !error.isNullOrBlank() -> "Unavailable"
        else -> "Tap refresh"
    }
    val metaLine = when {
        !isConnected -> "Connect to inspect your tunnel exit IP"
        info != null -> {
            listOf(info.countryCode, info.city, info.org)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { if (info.viaLocalProxy) "Verified via tunnel SOCKS5" else "Direct tunnel route" }
        }
        !error.isNullOrBlank() -> error
        else -> "Single lookup on connect (0 polling)"
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        backdrop = backdrop,
        blurRadius = 22.dp,
        containerColor = colors.surfaceContainer,
        glassAlpha = 0.88f,
        batterySaverEnabled = batterySaverEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(statusDotColor),
                    )
                    Text(
                        text = "VPN EXIT IP",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = colors.outline,
                    )
                    if (isConnected && info?.viaLocalProxy == true) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.connectedEmerald.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "TUNNEL",
                                style = VlessMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.connectedEmerald,
                            )
                        }
                    }
                }

                if (isConnected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (info != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .clickable(onClick = onToggleHidden)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (hidden) "Show" else "Hide",
                                    style = VlessMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainerHigh)
                                    .clickable { onCopyIp(info.ip) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Copy),
                                    contentDescription = "Copy exit IP",
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHigh)
                                .clickable(enabled = !isLoading, onClick = onRefresh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                                contentDescription = "Refresh exit IP",
                                tint = if (isLoading) colors.latencyAmber else colors.onSurface,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = if (isConnected && info != null) {
                    Modifier.clickable { onCopyIp(info.ip) }
                } else {
                    Modifier
                },
            ) {
                Text(
                    text = ipDisplay,
                    style = VlessMonoStyle.copy(
                        fontSize = if (isConnected && info != null) 18.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (isConnected && info != null) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!error.isNullOrBlank() && info == null && isConnected) colors.errorRed else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MonthlyDataUsageCard(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    usage: MonthlyDataUsageSnapshot,
    limitGb: Int,
    onCycleLimit: () -> Unit,
    onRefresh: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val total = usage.totalBytes
    val mobileFraction = if (total > 0L) (usage.mobileTotalBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val wifiFraction = if (total > 0L) (usage.wifiTotalBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val capStatus = remember(usage.mobileTotalBytes, limitGb) {
        MonthlyDataCapAlert.evaluate(usage.mobileTotalBytes, limitGb)
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        backdrop = backdrop,
        blurRadius = 22.dp,
        containerColor = colors.surfaceContainer,
        glassAlpha = 0.88f,
        batterySaverEnabled = batterySaverEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "MONTHLY DATA · ${MonthlyDataUsageStore.formatMonthLabel(usage.yearMonth)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = colors.outline,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.onSurface.copy(alpha = 0.08f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = "PHY WAN",
                            style = VlessMonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when (capStatus?.level) {
                                    DataCapLevel.Exceeded100 -> colors.errorRed.copy(alpha = 0.18f)
                                    DataCapLevel.Warning80 -> colors.latencyAmber.copy(alpha = 0.18f)
                                    else -> colors.surfaceContainerHigh
                                },
                            )
                            .clickable(onClick = onCycleLimit)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (limitGb <= 0) "Cap: Off" else "Cap: ${limitGb}G",
                            style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                            color = when (capStatus?.level) {
                                DataCapLevel.Exceeded100 -> colors.errorRed
                                DataCapLevel.Warning80 -> colors.latencyAmber
                                else -> colors.onSurface
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceContainerHigh)
                            .clickable(onClick = onReset)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Reset",
                            style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .clickable(onClick = onRefresh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                            contentDescription = "Refresh monthly usage",
                            tint = colors.onSurface,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = MonthlyDataUsageStore.formatBytes(total),
                    style = VlessMonoStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "↓ ${MonthlyDataUsageStore.formatBytes(usage.totalRxBytes)}  ↑ ${MonthlyDataUsageStore.formatBytes(usage.totalTxBytes)}",
                    style = VlessMonoStyle.copy(fontSize = 11.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Crisp monochrome Mobile vs Wi-Fi proportion bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.hairlineDivider),
            ) {
                if (mobileFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(mobileFraction.coerceAtLeast(0.01f))
                            .height(4.dp)
                            .background(colors.connectedEmerald),
                    )
                }
                if (wifiFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(wifiFraction.coerceAtLeast(0.01f))
                            .height(4.dp)
                            .background(colors.secondary.copy(alpha = 0.72f)),
                    )
                }
                if (total <= 0L) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            if (capStatus != null) {
                val capColor = when (capStatus.level) {
                    DataCapLevel.Exceeded100 -> colors.errorRed
                    DataCapLevel.Warning80 -> colors.latencyAmber
                    DataCapLevel.Normal -> colors.connectedEmerald
                }
                val pctLabel = (capStatus.fraction * 100f).toInt().coerceIn(0, 100)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Mobile cap · ${MonthlyDataUsageStore.formatBytes(capStatus.usedBytes)} / $limitGb GB",
                            style = VlessMonoStyle.copy(fontSize = 10.sp),
                            color = colors.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(capColor.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = when (capStatus.level) {
                                    DataCapLevel.Exceeded100 -> "100% LIMIT"
                                    DataCapLevel.Warning80 -> "80%+ ($pctLabel%)"
                                    DataCapLevel.Normal -> "$pctLabel%"
                                },
                                style = VlessMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                color = capColor,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.hairlineDivider),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(capStatus.fraction.coerceIn(0f, 1f))
                                .height(3.dp)
                                .background(capColor),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Mobile ${MonthlyDataUsageStore.formatBytes(usage.mobileTotalBytes)}",
                    style = VlessMonoStyle.copy(fontSize = 10.5.sp),
                    color = colors.onSurface,
                )
                Text(
                    text = "Wi-Fi ${MonthlyDataUsageStore.formatBytes(usage.wifiTotalBytes)}",
                    style = VlessMonoStyle.copy(fontSize = 10.5.sp),
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NonRootProxyShareCard(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    addresses: List<Pair<String, String>>,
    port: String,
    username: String,
    password: String,
    listenAllInterfaces: Boolean,
    isProtected: Boolean,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val resolvedPort = port.trim().ifBlank { "10808" }
    val primaryEndpoint = if (listenAllInterfaces && isProtected && addresses.isNotEmpty()) {
        "${addresses.first().second}:$resolvedPort"
    } else {
        "127.0.0.1:$resolvedPort"
    }
    val secondaryAddrs = if (listenAllInterfaces && isProtected) addresses.drop(1) else emptyList()

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        backdrop = backdrop,
        blurRadius = 22.dp,
        containerColor = colors.surfaceContainer,
        glassAlpha = 0.88f,
        batterySaverEnabled = batterySaverEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "LOCAL / HOTSPOT PROXY",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = colors.outline,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (listenAllInterfaces && isProtected) {
                                colors.connectedEmerald.copy(alpha = 0.16f)
                            } else {
                                colors.onSurface.copy(alpha = 0.08f)
                            },
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (listenAllInterfaces && isProtected) "LAN SHARE" else "LOOPBACK",
                        style = VlessMonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
                        color = if (listenAllInterfaces && isProtected) colors.connectedEmerald else colors.onSurfaceVariant,
                    )
                }
            }

            if (listenAllInterfaces && !isProtected) {
                Text(
                    text = "Proxy password missing — bound to 127.0.0.1 only for safety.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.latencyAmber,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val ifaceLabel = if (listenAllInterfaces && isProtected && addresses.isNotEmpty()) {
                        addresses.first().first
                    } else {
                        "lo"
                    }
                    Text(
                        text = primaryEndpoint,
                        style = VlessMonoStyle.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Interface: $ifaceLabel · SOCKS5 / HTTP",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHigh)
                        .clickable { onCopy("Proxy Address", primaryEndpoint) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Copy),
                        contentDescription = "Copy proxy address",
                        tint = colors.onSurface,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            if (secondaryAddrs.isNotEmpty()) {
                Text(
                    text = "Other: ${secondaryAddrs.joinToString(" · ") { "${it.first} ${it.second}:$resolvedPort" }}",
                    style = VlessMonoStyle.copy(fontSize = 10.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isProtected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "User: $username",
                        style = VlessMonoStyle.copy(fontSize = 11.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceContainerHigh)
                            .clickable { onCopy("Username", username) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Copy",
                            style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Pass: ${if (showPassword) password else "•".repeat(10)}",
                        style = VlessMonoStyle.copy(fontSize = 11.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceContainerHigh)
                            .clickable(onClick = onTogglePassword)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (showPassword) "Hide" else "Show",
                            style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceContainerHigh)
                            .clickable { onCopy("Password", password) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Copy",
                            style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

