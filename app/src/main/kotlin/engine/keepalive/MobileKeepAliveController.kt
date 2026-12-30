// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.keepalive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.PowerManager
import androidx.core.content.ContextCompat
import app.AppState
import data.AndroidAppStateStore
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MobileKeepAliveUiState(
    val config: KeepAliveConfig = KeepAliveConfig(),
    val status: KeepAliveStatusSnapshot = KeepAliveStatusSnapshot(),
)

internal class MobileKeepAliveController(
    context: Context,
    private val appScope: CoroutineScope,
    private val stateStore: AndroidAppStateStore,
) {
    private val appContext = context.applicationContext
    private val rustDaemon = RustKeepAliveDaemon(appContext)
    private val statusFlow = MutableStateFlow(KeepAliveStatusSnapshot())
    private val pulseNonce = AtomicLong(1L)
    private val powerManager: PowerManager? = appContext.getSystemService(PowerManager::class.java)
    private val connectivityManager: ConnectivityManager? =
        appContext.getSystemService(ConnectivityManager::class.java)

    private val activeCellularNetworks = HashSet<Network>()

    @Volatile
    private var usingRustMode = false

    @Volatile
    private var screenInteractive = true

    @Volatile
    private var receiverRegistered = false

    @Volatile
    private var screenReceiverRegistered = false

    @Volatile
    private var mobileCallbackRegistered = false

    @Volatile
    private var uiActive = true

    private var rustPollJob: Job? = null
    private var reconcileJob: Job? = null
    private var mobileDisconnectJob: Job? = null

    val configFlow: StateFlow<KeepAliveConfig> = stateStore.state
        .map { state -> state.toKeepAliveConfig() }
        .distinctUntilChanged()
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = stateStore.state.value.toKeepAliveConfig(),
        )

    val uiState: StateFlow<MobileKeepAliveUiState> = combine(
        configFlow,
        statusFlow,
    ) { config, status ->
        MobileKeepAliveUiState(config = config, status = status)
    }.stateIn(
        scope = appScope,
        started = SharingStarted.Eagerly,
        initialValue = MobileKeepAliveUiState(
            config = stateStore.state.value.toKeepAliveConfig(),
            status = statusFlow.value,
        ),
    )

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != MobileKeepAliveService.ActionStatusBroadcast) return
            if (usingRustMode) return
            val latencyRaw = intent.getLongExtra(MobileKeepAliveService.ExtraStatusLatencyMs, -1L)
            val speedRaw = intent.getDoubleExtra(MobileKeepAliveService.ExtraStatusSpeedMbps, -1.0)
            val next = KeepAliveStatusSnapshot(
                isRunning = intent.getBooleanExtra(MobileKeepAliveService.ExtraStatusRunning, false),
                activeHost = intent.getStringExtra(MobileKeepAliveService.ExtraStatusHost).orEmpty(),
                activeUrl = intent.getStringExtra(MobileKeepAliveService.ExtraStatusUrl).orEmpty(),
                lastLatencyMs = latencyRaw.takeIf { it >= 0L },
                lastSpeedMbps = speedRaw.takeIf { it > 0.0 },
                lastBytes = intent.getLongExtra(MobileKeepAliveService.ExtraStatusBytes, 0L),
                lastHttpCode = intent.getIntExtra(MobileKeepAliveService.ExtraStatusHttpCode, 0),
                probeMethod = intent.getStringExtra(MobileKeepAliveService.ExtraStatusMethod).orEmpty(),
                networkLabel = intent.getStringExtra(MobileKeepAliveService.ExtraStatusNetwork) ?: "Idle",
                usingRustDaemon = false,
                waitingForCellular = intent.getBooleanExtra(
                    MobileKeepAliveService.ExtraStatusWaitingCellular,
                    false,
                ),
                pingCount = intent.getLongExtra(MobileKeepAliveService.ExtraStatusPingCount, 0L),
                lastSuccessEpochMs = intent.getLongExtra(MobileKeepAliveService.ExtraStatusLastSuccessMs, 0L),
                lastError = intent.getStringExtra(MobileKeepAliveService.ExtraStatusError),
                recentLog = intent.getStringExtra(MobileKeepAliveService.ExtraStatusRecentLog).orEmpty(),
            )
            publishSnapshot(next)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val interactive = when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> true
                Intent.ACTION_SCREEN_OFF -> false
                else -> powerManager?.isInteractive ?: true
            }
            screenInteractive = interactive
            if (usingRustMode) {
                val cfg = stateStore.state.value.toKeepAliveConfig()
                val nonce = pulseNonce.get()
                appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    rustDaemon.writeConfig(cfg, screenInteractive, nonce)
                }
            }
        }
    }

    private val mobileDataCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val hasCellular = synchronized(activeCellularNetworks) {
                activeCellularNetworks.add(network)
                activeCellularNetworks.isNotEmpty()
            }
            if (hasCellular) {
                handleMobileDataChanged(connected = true)
            }
        }

        override fun onLost(network: Network) {
            val hasCellular = synchronized(activeCellularNetworks) {
                activeCellularNetworks.remove(network)
                activeCellularNetworks.isNotEmpty()
            }
            if (!hasCellular) {
                handleMobileDataChanged(connected = false)
            }
        }
    }

    init {
        screenInteractive = try {
            powerManager?.isInteractive ?: true
        } catch (_: Throwable) {
            true
        }
        try {
            val filter = IntentFilter(MobileKeepAliveService.ActionStatusBroadcast)
            ContextCompat.registerReceiver(
                appContext,
                statusReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        } catch (_: Throwable) {
            receiverRegistered = false
        }
        try {
            val screenFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            ContextCompat.registerReceiver(
                appContext,
                screenReceiver,
                screenFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenReceiverRegistered = true
        } catch (_: Throwable) {
            screenReceiverRegistered = false
        }
        val initial = stateStore.state.value.toKeepAliveConfig()
        syncMobileDataMonitor(initial)
        if (initial.enabled) {
            reconcile(initial)
        }
    }

    fun dispose() {
        rustPollJob?.cancel()
        rustPollJob = null
        reconcileJob?.cancel()
        reconcileJob = null
        unregisterMobileDataMonitor()
        if (receiverRegistered) {
            receiverRegistered = false
            try {
                appContext.unregisterReceiver(statusReceiver)
            } catch (_: Throwable) {
            }
        }
        if (screenReceiverRegistered) {
            screenReceiverRegistered = false
            try {
                appContext.unregisterReceiver(screenReceiver)
            } catch (_: Throwable) {
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        updateConfig { it.copy(enableMobileKeepAlive = enabled) }
    }

    fun setTargetMode(mode: KeepAliveTargetMode) {
        updateConfig { it.copy(mobileKeepAliveMode = mode.id) }
    }

    fun setPulseMode(pulseMode: KeepAlivePulseMode) {
        updateConfig { it.copy(mobileKeepAlivePulseMode = pulseMode.id) }
    }

    fun setCustomHost(host: String) {
        val normalized = normalizeKeepAliveTargetInput(host) ?: host.trim()
        updateConfig { it.copy(mobileKeepAliveCustomHost = normalized) }
    }

    fun setIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MinKeepAliveIntervalSeconds, MaxKeepAliveIntervalSeconds)
        updateConfig { it.copy(mobileKeepAliveIntervalSeconds = clamped) }
    }

    fun setCellularOnly(enabled: Boolean) {
        updateConfig { it.copy(mobileKeepAliveCellularOnly = enabled) }
    }

    fun setScreenOffBackoff(enabled: Boolean) {
        updateConfig { it.copy(mobileKeepAliveScreenOffBackoff = enabled) }
    }

    fun setAutoStopOnMobileDisconnect(enabled: Boolean) {
        updateConfig { it.copy(mobileKeepAliveAutoStopOnDisconnect = enabled) }
    }

    fun setAutoStartOnMobileConnect(enabled: Boolean) {
        updateConfig { it.copy(mobileKeepAliveAutoStartOnConnect = enabled) }
    }

    fun applyPreset(preset: KeepAliveQuickPreset) {
        val normalized = normalizeKeepAliveTargetInput(preset.customHost) ?: preset.customHost.trim()
        val clampedInterval = preset.intervalSeconds.coerceIn(MinKeepAliveIntervalSeconds, MaxKeepAliveIntervalSeconds)
        updateConfig {
            it.copy(
                mobileKeepAliveMode = preset.mode.id,
                mobileKeepAliveCustomHost = normalized,
                mobileKeepAliveIntervalSeconds = clampedInterval,
                mobileKeepAlivePulseMode = preset.pulseMode.id,
                mobileKeepAliveCellularOnly = preset.cellularOnly,
            )
        }
    }

    fun pingNow() {
        val current = stateStore.state.value.toKeepAliveConfig()
        pulseNonce.incrementAndGet()
        if (!current.enabled) {
            setEnabled(true)
        } else {
            reconcile(current, forcePulse = true)
        }
    }

    private fun updateConfig(transform: (AppState) -> AppState) {
        stateStore.update(transform)
        val next = stateStore.state.value.toKeepAliveConfig()
        pulseNonce.incrementAndGet()
        syncMobileDataMonitor(next)
        reconcile(next)
    }

    private fun reconcile(
        config: KeepAliveConfig,
        forcePulse: Boolean = false,
        stoppedLabel: String = "Stopped",
    ) {
        reconcileJob?.cancel()
        reconcileJob = appScope.launch {
            try {
                if (!config.enabled) {
                    usingRustMode = false
                    rustPollJob?.cancel()
                    rustPollJob = null
                    rustDaemon.stop()
                    MobileKeepAliveService.stop(appContext)
                    statusFlow.value = KeepAliveStatusSnapshot(isRunning = false, networkLabel = stoppedLabel)
                    return@launch
                }

                // Prefer the ~1.2 MB Rust root daemon (SO_BINDTODEVICE, zero FGS crashes, ~1-2 MB RAM).
                val rustReady = rustDaemon.ensureStarted(
                    config = config,
                    screenInteractive = screenInteractive,
                    pulseNonce = pulseNonce.get(),
                )
                if (rustReady) {
                    usingRustMode = true
                    MobileKeepAliveService.stop(appContext)
                    startRustPolling()
                    return@launch
                }

                // Graceful fallback to hardened Kotlin foreground service on unrooted devices.
                usingRustMode = false
                rustPollJob?.cancel()
                rustPollJob = null
                val started = if (forcePulse) {
                    MobileKeepAliveService.pingNow(appContext, config)
                } else {
                    MobileKeepAliveService.startOrUpdate(appContext, config)
                }
                if (!started) {
                    reportStartBlocked()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                usingRustMode = false
                statusFlow.value = statusFlow.value.copy(
                    isRunning = false,
                    networkLabel = "Error",
                    lastError = t.message?.take(80) ?: t.javaClass.simpleName,
                )
            }
        }
    }

    fun setUiActive(active: Boolean) {
        uiActive = active
        if (!active) {
            rustPollJob?.cancel()
            rustPollJob = null
        } else if (usingRustMode) {
            startRustPolling()
        }
    }

    private fun startRustPolling() {
        if (!uiActive) return
        rustDaemon.readStatusSnapshot()?.let { snap ->
            publishSnapshot(snap)
        }
        if (rustPollJob?.isActive == true) return
        rustPollJob = appScope.launch {
            while (isActive && usingRustMode && uiActive) {
                rustDaemon.readStatusSnapshot()?.let { snap ->
                    publishSnapshot(snap)
                }
                delay(1_000L)
            }
        }
    }

    private fun publishSnapshot(next: KeepAliveStatusSnapshot) {
        val prev = statusFlow.value
        val hasNewProbe = next.pingCount > prev.pingCount ||
            (next.lastSuccessEpochMs > 0L && next.lastSuccessEpochMs != prev.lastSuccessEpochMs)
        val hasNewError = !next.lastError.isNullOrBlank() && next.lastError != prev.lastError
        val updatedSamples = when {
            hasNewProbe && next.lastError.isNullOrBlank() -> appendKeepAliveSample(
                existing = prev.recentSamples,
                sample = KeepAliveProbeSample(ok = true, latencyMs = next.lastLatencyMs),
            )
            hasNewProbe || hasNewError -> appendKeepAliveSample(
                existing = prev.recentSamples,
                sample = KeepAliveProbeSample(ok = false, latencyMs = next.lastLatencyMs),
            )
            else -> prev.recentSamples
        }
        statusFlow.value = next.copy(recentSamples = updatedSamples)
    }

    private fun syncMobileDataMonitor(config: KeepAliveConfig) {
        val needed = config.autoStopOnMobileDisconnect || config.autoStartOnMobileConnect
        if (!needed) {
            unregisterMobileDataMonitor()
            return
        }
        val cm = connectivityManager ?: return
        if (!mobileCallbackRegistered) {
            seedActiveCellularNetworks(cm)
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            try {
                cm.registerNetworkCallback(request, mobileDataCallback)
                mobileCallbackRegistered = true
            } catch (_: Throwable) {
                mobileCallbackRegistered = false
            }
        }
    }

    private fun unregisterMobileDataMonitor() {
        mobileDisconnectJob?.cancel()
        mobileDisconnectJob = null
        synchronized(activeCellularNetworks) {
            activeCellularNetworks.clear()
        }
        if (mobileCallbackRegistered) {
            mobileCallbackRegistered = false
            try {
                connectivityManager?.unregisterNetworkCallback(mobileDataCallback)
            } catch (_: Throwable) {
            }
        }
    }

    private fun seedActiveCellularNetworks(cm: ConnectivityManager) {
        val matched = try {
            @Suppress("DEPRECATION")
            cm.allNetworks.filter { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@filter false
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        } catch (_: Throwable) {
            emptyList()
        }
        synchronized(activeCellularNetworks) {
            activeCellularNetworks.clear()
            activeCellularNetworks.addAll(matched)
        }
    }

    private fun handleMobileDataChanged(connected: Boolean) {
        if (connected) {
            mobileDisconnectJob?.cancel()
            mobileDisconnectJob = null
            applyMobileDataPolicy(connected = true)
        } else {
            // Debounce brief cellular handoffs / Dual-SIM flips before auto-stopping.
            mobileDisconnectJob?.cancel()
            mobileDisconnectJob = appScope.launch {
                delay(2_000L)
                val stillDisconnected = synchronized(activeCellularNetworks) {
                    activeCellularNetworks.isEmpty()
                }
                if (stillDisconnected) {
                    applyMobileDataPolicy(connected = false)
                }
            }
        }
    }

    private fun applyMobileDataPolicy(connected: Boolean) {
        val current = stateStore.state.value.toKeepAliveConfig()
        when (
            evaluateKeepAliveMobileDataAction(
                mobileDataConnected = connected,
                isEnabled = current.enabled,
                autoStopOnDisconnect = current.autoStopOnMobileDisconnect,
                autoStartOnConnect = current.autoStartOnMobileConnect,
            )
        ) {
            KeepAliveMobileDataAction.AutoStop -> {
                stateStore.update { it.copy(enableMobileKeepAlive = false) }
                val next = stateStore.state.value.toKeepAliveConfig()
                reconcile(next, stoppedLabel = "Stopped (No Mobile Data)")
            }
            KeepAliveMobileDataAction.AutoStart -> {
                stateStore.update { it.copy(enableMobileKeepAlive = true) }
                val next = stateStore.state.value.toKeepAliveConfig()
                pulseNonce.incrementAndGet()
                reconcile(next)
            }
            KeepAliveMobileDataAction.None -> Unit
        }
    }

    private fun reportStartBlocked() {
        statusFlow.value = statusFlow.value.copy(
            isRunning = false,
            networkLabel = "Blocked",
            lastError = "Android blocked background service start — grant root for Rust daemon or reopen app",
        )
    }
}

private fun AppState.toKeepAliveConfig(): KeepAliveConfig {
    return KeepAliveConfig(
        enabled = enableMobileKeepAlive,
        mode = KeepAliveTargetMode.fromId(mobileKeepAliveMode),
        pulseMode = KeepAlivePulseMode.fromId(mobileKeepAlivePulseMode),
        customHost = mobileKeepAliveCustomHost,
        intervalSeconds = mobileKeepAliveIntervalSeconds,
        cellularOnly = mobileKeepAliveCellularOnly,
        screenOffBackoff = mobileKeepAliveScreenOffBackoff,
        autoStopOnMobileDisconnect = mobileKeepAliveAutoStopOnDisconnect,
        autoStartOnMobileConnect = mobileKeepAliveAutoStartOnConnect,
        preferredIface = preferredCellularInterface,
    )
}
