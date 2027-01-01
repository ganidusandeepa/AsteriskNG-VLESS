// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.LocalAppStateStore
import app.LocalNavigator
import app.LocalUpdateAppState
import app.R
import app.collectAppState
import app.navigation.Route
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import engine.proxy.ProxyServiceResult
import engine.proxy.latency.ProxyServerLatencyTestMode
import engine.proxy.latency.ProxyServerLatencyTestResult
import features.proxy.server.list.ProxyServerEditResultHandler
import features.proxy.server.list.proxyServerListMessages
import features.proxy.server.usecase.CertificateCheck
import features.proxy.server.usecase.TlsCertFingerprintFetcher
import features.proxy.server.usecase.TlsCertFingerprintInfo
import features.proxy.server.usecase.compareWithSaved
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import features.vless.AutoFailoverHelper
import features.vless.VlessNodeSummary
import features.vless.parseAndValidateVlessUri
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ConnectionSpeed
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import ui.clipboard.getPlainText
import ui.clipboard.setPlainText
import utils.generateQrCodeImageBitmap

private const val VlessEditResultKey = "vless-node-edit-result"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VlessNodesScreen(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val services = LocalAppServices.current
    val navigator = LocalNavigator.current
    val clipboard = LocalClipboard.current
    val appState by LocalAppStateStore.current.collectAppState()
    val updateAppState = LocalUpdateAppState.current
    val controller = services.vlessRootController
    val state by controller.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val messages = proxyServerListMessages()

    ProxyServerEditResultHandler(
        navigator = navigator,
        resultKey = VlessEditResultKey,
        messages = messages,
        updateAppState = updateAppState,
        tipNotifier = services.tipNotifier,
        onSelectedGroupIdChange = {},
    )

    val searchState = rememberTextFieldState("")
    val searchQuery = searchState.text.toString()
    var showImportSheet by remember { mutableStateOf(false) }
    var importUriDraft by remember { mutableStateOf("") }
    var isTestingAll by remember { mutableStateOf(false) }
    var pendingDeleteNode by remember { mutableStateOf<VlessNodeSummary?>(null) }
    var isDeletingNode by remember { mutableStateOf(false) }
    var isFetchingCertPin by remember { mutableStateOf(false) }
    var fetchedCertStatus by remember { mutableStateOf<String?>(null) }
    var pendingTrustCert by remember { mutableStateOf<TlsCertFingerprintInfo?>(null) }
    var pendingShareNode by remember { mutableStateOf<Pair<VlessNodeSummary, String>?>(null) }
    val latencyResults = remember { mutableStateMapOf<Int, ProxyServerLatencyTestResult>() }

    val filteredServers = remember(state.servers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            state.servers
        } else {
            state.servers.filter { node ->
                node.remarks.lowercase().contains(q) ||
                    node.host.lowercase().contains(q) ||
                    node.security.lowercase().contains(q) ||
                    node.transport.lowercase().contains(q) ||
                    node.flow.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            start = 20.dp,
            end = 20.dp,
            bottom = contentPadding.calculateBottomPadding() + 108.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "nodes-header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Nodes",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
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
                            glassAlpha = 0.78f,
                            batterySaverEnabled = batterySaverEnabled,
                        ) {
                            Text(
                                text = "${filteredServers.size} Profile${if (filteredServers.size == 1) "" else "s"}",
                                style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }

                        LiquidGlassSurface(
                            shape = RoundedCornerShape(50),
                            backdrop = backdrop,
                            blurRadius = 18.dp,
                            containerColor = colors.connectedEmerald,
                            glassAlpha = 1f,
                            borderColor = Color.Transparent,
                            batterySaverEnabled = batterySaverEnabled,
                            modifier = Modifier.tactileClickable {
                                importUriDraft = ""
                                showImportSheet = true
                            },
                        ) {
                            Text(
                                text = "+ Import",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.onConnectedEmerald,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Search Pill
                LiquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    backdrop = backdrop,
                    blurRadius = 18.dp,
                    containerColor = colors.surfaceContainer,
                    glassAlpha = 0.78f,
                    batterySaverEnabled = batterySaverEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                            contentDescription = null,
                            tint = colors.outline,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search remarks, host, SNI...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.outline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                state = searchState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                                cursorBrush = SolidColor(colors.connectedEmerald),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.SearchBoxClear),
                                contentDescription = "Clear search",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { searchState.clearText() },
                            )
                        }
                    }
                }

                // 3-Button Utility Strip with Tactile Detents
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NodesActionTile(
                        symbol = MiuixIcons.Symbol.Paste,
                        label = "Paste URI",
                        accentColor = colors.connectedEmerald,
                        backdrop = backdrop,
                        batterySaverEnabled = batterySaverEnabled,
                        onClick = {
                            scope.launch {
                                try {
                                    val clip = clipboard.getPlainText()?.trim().orEmpty()
                                    if (clip.startsWith("vless://", ignoreCase = true) &&
                                        parseAndValidateVlessUri(clip).isSuccess
                                    ) {
                                        controller.importVlessUri(clip, selectAfterImport = true)
                                            .onSuccess { imported ->
                                                services.tipNotifier.show("Imported ${imported.remarks}")
                                            }
                                            .onFailure {
                                                importUriDraft = clip
                                                showImportSheet = true
                                            }
                                    } else {
                                        importUriDraft = clip
                                        showImportSheet = true
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (t: Throwable) {
                                    services.tipNotifier.show(t.message ?: "Clipboard import failed")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )

                    NodesActionTile(
                        symbol = MiuixIcons.Symbol.Scan,
                        label = "Scan QR",
                        accentColor = colors.rootBlue,
                        backdrop = backdrop,
                        batterySaverEnabled = batterySaverEnabled,
                        onClick = {
                            scope.launch {
                                try {
                                    val scanned = services.qrScanner()?.trim().orEmpty()
                                    if (scanned.isEmpty()) return@launch
                                    controller.importVlessUri(scanned, selectAfterImport = true)
                                        .onSuccess { imported ->
                                            services.tipNotifier.show("Imported ${imported.remarks}")
                                        }
                                        .onFailure { error ->
                                            importUriDraft = scanned
                                            showImportSheet = true
                                            services.tipNotifier.show(error.message ?: "Invalid QR VLESS URI")
                                        }
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (t: Throwable) {
                                    services.tipNotifier.show(t.message ?: "QR scanner failed")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )

                    NodesActionTile(
                        symbol = MiuixIcons.Symbol.ConnectionSpeed,
                        label = if (isTestingAll) "Testing..." else "Test All",
                        accentColor = colors.latencyAmber,
                        backdrop = backdrop,
                        batterySaverEnabled = batterySaverEnabled,
                        enabled = !isTestingAll && filteredServers.isNotEmpty(),
                        isLoading = isTestingAll,
                        onClick = {
                            scope.launch {
                                isTestingAll = true
                                try {
                                    for (node in filteredServers) {
                                        val res = controller.testLatency(
                                            serverId = node.id,
                                            mode = ProxyServerLatencyTestMode.RealConnection,
                                        )
                                        latencyResults[node.id] = res
                                    }
                                    if (appState.enableAutoFailover) {
                                        val bestId = AutoFailoverHelper.pickBestNodeId(latencyResults.toMap())
                                        if (bestId != null) {
                                            val bestNode = filteredServers.firstOrNull { it.id == bestId }
                                            if (bestNode != null) {
                                                controller.selectServer(bestId, services.requestVpnPermission)
                                                services.tipNotifier.show("Auto-selected fastest: ${bestNode.remarks}")
                                            }
                                        }
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (t: Throwable) {
                                    services.tipNotifier.show(t.message ?: "Latency test failed")
                                } finally {
                                    isTestingAll = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (filteredServers.isEmpty()) {
            item(key = "nodes-empty") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    backdrop = backdrop,
                    blurRadius = 20.dp,
                    containerColor = colors.surfaceContainer,
                    glassAlpha = 0.76f,
                    batterySaverEnabled = batterySaverEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (state.servers.isEmpty()) "No VLESS nodes yet" else "No matching nodes",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Paste a vless:// link or scan a QR code to add a profile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                importUriDraft = ""
                                showImportSheet = true
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.connectedEmerald,
                                contentColor = colors.onConnectedEmerald,
                            ),
                        ) {
                            Text("Import vless:// URI", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = filteredServers,
                key = { _, node -> node.id },
                contentType = { _, _ -> "vless_node" },
            ) { index, node ->
                val isFirst = index == 0
                val isLast = index == filteredServers.lastIndex
                val rowShape = RoundedCornerShape(
                    topStart = if (isFirst) 22.dp else 0.dp,
                    topEnd = if (isFirst) 22.dp else 0.dp,
                    bottomStart = if (isLast) 22.dp else 0.dp,
                    bottomEnd = if (isLast) 22.dp else 0.dp,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(colors.surfaceContainer.copy(alpha = if (colors.isDark) 0.88f else 0.98f)),
                ) {
                    if (!isFirst) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(0.7.dp)
                                .background(colors.hairlineDivider),
                        )
                    }
                    VlessGroupedNodeRow(
                        node = node,
                        isSelected = node.id == state.selectedServer?.id,
                        latencyResult = latencyResults[node.id],
                        onSelect = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                try {
                                    val result = controller.selectServer(
                                        serverId = node.id,
                                        requestVpnPermission = services.requestVpnPermission,
                                    )
                                    if (result is ProxyServiceResult.Failed) {
                                        services.tipNotifier.show(result.error.message ?: "Failed to switch server")
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (t: Throwable) {
                                    services.tipNotifier.show(t.message ?: "Failed to switch server")
                                }
                            }
                        },
                        onEdit = {
                            val record = appState.proxyServers.firstOrNull { it.id == node.id }
                            if (record != null) {
                                navigator.navigateForResult(
                                    route = Route.ProxyServerEditor(
                                        ps = record.server,
                                        serverId = record.id,
                                        groupId = record.groupId,
                                        returnGroupId = record.groupId,
                                        resultKey = VlessEditResultKey,
                                    ),
                                    requestKey = VlessEditResultKey,
                                )
                            }
                        },
                        onShare = {
                            val url = controller.exportNodeShareUrl(node.id)
                            if (url.isNullOrBlank()) {
                                scope.launch { services.tipNotifier.show("Could not export VLESS URI") }
                            } else {
                                pendingShareNode = node to url
                            }
                        },
                        onDelete = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            pendingDeleteNode = node
                        },
                    )
                }
            }
        }
    }

    if (showImportSheet) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        val parsedPreview = remember(importUriDraft) {
            if (importUriDraft.isBlank()) null else parseAndValidateVlessUri(importUriDraft)
        }
        val parsedNode = parsedPreview?.getOrNull()

        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            sheetState = sheetState,
            containerColor = colors.surfaceContainerLow,
            contentColor = colors.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Import VLESS URI",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = colors.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceContainerHigh)
                            .clickable {
                                scope.launch {
                                    try {
                                        clipboard.getPlainText()?.trim()?.let {
                                            importUriDraft = it
                                        }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (_: Throwable) {
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Clipboard",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.rootBlue,
                        )
                    }
                }

                OutlinedTextField(
                    value = importUriDraft,
                    onValueChange = { importUriDraft = it },
                    placeholder = {
                        Text(
                            text = "vless://uuid@host:443?security=reality&flow=xtls-rprx-vision...",
                            style = VlessMonoStyle.copy(fontSize = 12.sp),
                            color = colors.outline,
                        )
                    },
                    textStyle = VlessMonoStyle.copy(fontSize = 12.sp, color = colors.onSurface),
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.connectedEmerald,
                        unfocusedBorderColor = colors.outlineVariant,
                        focusedContainerColor = colors.surfaceContainerLowest,
                        unfocusedContainerColor = colors.surfaceContainerLowest,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (parsedNode != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PreviewBadgeCard(
                            title = "Transport",
                            value = "${parsedNode.parms.type.uppercase()} · ${parsedNode.parms.security.uppercase()}",
                            accent = colors.rootBlue,
                            modifier = Modifier.weight(1f),
                        )
                        PreviewBadgeCard(
                            title = "Flow Control",
                            value = parsedNode.flow.ifBlank { "none" },
                            accent = colors.connectedEmerald,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (parsedNode.parms.security.equals("tls", ignoreCase = true)) {
                        val target = remember(importUriDraft) {
                            TlsCertFingerprintFetcher.extractTargetFromVlessUri(importUriDraft)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .clickable(enabled = !isFetchingCertPin && target != null) {
                                        val (host, port, sni) = target ?: return@clickable
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            isFetchingCertPin = true
                                            fetchedCertStatus = "Fetching TLS cert from $host:$port..."
                                            try {
                                                val result = TlsCertFingerprintFetcher.fetch(host, port, sni)
                                                result.onSuccess { info ->
                                                    when (info.compareWithSaved(parsedNode.parms.pcs)) {
                                                        CertificateCheck.AlreadyValid -> {
                                                            fetchedCertStatus = "Already trusted by Android (no pin needed)"
                                                        }
                                                        CertificateCheck.SameAsSaved -> {
                                                            fetchedCertStatus = "Matches saved pin: ${info.sha256Hex.take(12)}..."
                                                        }
                                                        CertificateCheck.New,
                                                        CertificateCheck.Changed -> {
                                                            pendingTrustCert = info
                                                        }
                                                    }
                                                }.onFailure { err ->
                                                    fetchedCertStatus = "Fetch failed: ${err.message?.take(60) ?: err.javaClass.simpleName}"
                                                }
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (t: Throwable) {
                                                fetchedCertStatus = "Fetch failed: ${t.message?.take(60) ?: t.javaClass.simpleName}"
                                            } finally {
                                                isFetchingCertPin = false
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = if (isFetchingCertPin) "Fetching..." else "Fetch Cert Pin (SHA-256)",
                                    style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = if (isFetchingCertPin) colors.latencyAmber else colors.onSurface,
                                )
                            }
                            if (!parsedNode.parms.pcs.isNullOrBlank()) {
                                Text(
                                    text = "pcs set",
                                    style = VlessMonoStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.connectedEmerald,
                                )
                            }
                        }
                        fetchedCertStatus?.let { statusText ->
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    statusText.startsWith("Pinned") -> colors.connectedEmerald
                                    statusText.startsWith("Fetch failed") -> colors.errorRed
                                    else -> colors.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val hadLegacyInsecure = importUriDraft.contains("allowInsecure", ignoreCase = true) ||
                        importUriDraft.contains("insecure=", ignoreCase = true)
                    if (hadLegacyInsecure) {
                        val inferredVcn = parsedNode.parms.vcn.orEmpty()
                        Text(
                            text = if (inferredVcn.isNotBlank()) {
                                "Auto-converted insecure TLS → vcn=$inferredVcn (or tap Fetch Cert Pin above)"
                            } else {
                                "Stripped unsupported allowInsecure flag for Xray v26+ (tap Fetch Cert Pin above for self-signed certs)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.latencyAmber,
                        )
                    }
                } else if (importUriDraft.isNotBlank()) {
                    Text(
                        text = parsedPreview?.exceptionOrNull()?.message
                            ?: "Enter a valid vless:// URI with UUID, host, and port.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.errorRed,
                    )
                }

                Button(
                    onClick = {
                        controller.importVlessUri(importUriDraft, selectAfterImport = true)
                            .onSuccess { imported ->
                                showImportSheet = false
                                importUriDraft = ""
                                scope.launch {
                                    services.tipNotifier.show("Saved ${imported.remarks}")
                                }
                            }
                            .onFailure { error ->
                                scope.launch {
                                    services.tipNotifier.show(error.message ?: "Failed to import VLESS URI")
                                }
                            }
                    },
                    enabled = parsedNode != null,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.connectedEmerald,
                        contentColor = colors.onConnectedEmerald,
                        disabledContainerColor = colors.surfaceContainerHigh,
                        disabledContentColor = colors.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text("Save VLESS Profile", fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    pendingTrustCert?.let { info ->
        val existingPcs = remember(importUriDraft) {
            parseAndValidateVlessUri(importUriDraft).getOrNull()?.parms?.pcs
        }
        TrustCertificateDialog(
            info = info,
            savedPins = existingPcs,
            onTrust = { trusted ->
                importUriDraft = TlsCertFingerprintFetcher.applyPinToVlessUri(
                    importUriDraft,
                    trusted.sha256Hex,
                )
                fetchedCertStatus = "Pinned pcs=${trusted.sha256Hex.take(12)}... (SNI ${trusted.sni})"
                pendingTrustCert = null
                scope.launch { services.tipNotifier.show("Certificate fingerprint pinned") }
            },
            onDismiss = {
                fetchedCertStatus = "Certificate not pinned"
                pendingTrustCert = null
            },
        )
    }

    pendingShareNode?.let { (node, shareUrl) ->
        val qrBitmap = remember(shareUrl) {
            runCatching { generateQrCodeImageBitmap(shareUrl, 512) }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { pendingShareNode = null },
            containerColor = colors.surfaceContainerLow,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            title = {
                Text(
                    text = node.remarks,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "VLESS QR Code",
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(10.dp),
                        )
                    } else {
                        Text(
                            text = "Could not render QR code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.errorRed,
                        )
                    }
                    Text(
                        text = shareUrl,
                        style = VlessMonoStyle.copy(fontSize = 10.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            clipboard.setPlainText(shareUrl)
                            services.tipNotifier.show("Copied ${node.remarks} URI")
                        }
                    },
                ) {
                    Text("Copy URI", color = colors.onSurface)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, node.remarks)
                                putExtra(Intent.EXTRA_TEXT, shareUrl)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share VLESS Config"))
                        }
                        pendingShareNode = null
                    },
                ) {
                    Text("Share", color = colors.connectedEmerald, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    pendingDeleteNode?.let { targetNode ->
        val isActiveRunning = state.isRunning && targetNode.id == state.selectedServer?.id
        AlertDialog(
            onDismissRequest = { if (!isDeletingNode) pendingDeleteNode = null },
            containerColor = colors.surfaceContainerLow,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            title = {
                Text(
                    text = "Delete Config?",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
            },
            text = {
                Text(
                    text = if (isActiveRunning) {
                        "\"${targetNode.remarks}\" is currently connected. Deleting it will disconnect the tunnel and remove this profile."
                    } else {
                        "Remove \"${targetNode.remarks}\" (${targetNode.host}:${targetNode.port}) from your saved configs?"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteNode = null },
                    enabled = !isDeletingNode,
                ) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingNode,
                    onClick = {
                        scope.launch {
                            isDeletingNode = true
                            try {
                                val res = controller.deleteServer(targetNode.id)
                                res.onSuccess { wasRunning ->
                                    latencyResults.remove(targetNode.id)
                                    pendingDeleteNode = null
                                    services.tipNotifier.show(
                                        if (wasRunning) "Disconnected & deleted ${targetNode.remarks}"
                                        else "Deleted ${targetNode.remarks}",
                                    )
                                }.onFailure { err ->
                                    services.tipNotifier.show(err.message ?: "Failed to delete config")
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                services.tipNotifier.show(t.message ?: "Failed to delete config")
                            } finally {
                                isDeletingNode = false
                            }
                        }
                    },
                ) {
                    Text(
                        text = if (isDeletingNode) "Deleting..." else "Delete",
                        color = colors.errorRed,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
        )
    }
}

@Composable
private fun NodesActionTile(
    symbol: VariableSymbol,
    label: String,
    accentColor: Color,
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(14.dp),
        backdrop = backdrop,
        blurRadius = 18.dp,
        containerColor = colors.surfaceContainer,
        glassAlpha = 0.88f,
        batterySaverEnabled = batterySaverEnabled,
        modifier = modifier.tactileClickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLoading && !batterySaverEnabled) {
                val scanComp by rememberLottieComposition(
                    LottieCompositionSpec.RawRes(R.raw.anim_node_scan),
                )
                val scanProgress by animateLottieCompositionAsState(
                    composition = scanComp,
                    isPlaying = true,
                    iterations = LottieConstants.IterateForever,
                )
                if (scanComp != null) {
                    LottieAnimation(
                        composition = scanComp,
                        progress = { scanProgress },
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        painter = rememberSymbolPainter(symbol),
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
            } else {
                Icon(
                    painter = rememberSymbolPainter(symbol),
                    contentDescription = label,
                    tint = if (enabled) accentColor else colors.outline,
                    modifier = Modifier.size(15.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                color = if (enabled) colors.onSurface else colors.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VlessGroupedNodeRow(
    node: VlessNodeSummary,
    isSelected: Boolean,
    latencyResult: ProxyServerLatencyTestResult?,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalVlessColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) colors.onSurface.copy(alpha = 0.06f) else Color.Transparent,
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = node.remarks,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isSelected) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                        contentDescription = "Selected",
                        tint = colors.connectedEmerald,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Text(
                text = "${node.host}:${node.port}",
                style = VlessMonoStyle.copy(fontSize = 12.sp),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (node.security.isNotBlank()) {
                    NodeChip(
                        text = node.security.uppercase(),
                        color = if (node.security.equals("reality", ignoreCase = true)) {
                            colors.connectedEmerald
                        } else {
                            colors.rootBlue
                        },
                    )
                }
                NodeChip(text = node.transport.uppercase(), color = colors.onSurfaceVariant)
                if (node.flow.isNotBlank()) {
                    NodeChip(
                        text = if (node.flow.contains("vision", ignoreCase = true)) "Vision" else node.flow,
                        color = colors.rootBlue,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (latencyResult) {
                is ProxyServerLatencyTestResult.Success -> {
                    val badgeColor = if (latencyResult.elapsedMillis < 100) {
                        colors.connectedEmerald
                    } else {
                        colors.latencyAmber
                    }
                    val signalBars = when {
                        latencyResult.elapsedMillis < 60 -> 4
                        latencyResult.elapsedMillis < 150 -> 3
                        latencyResult.elapsedMillis < 300 -> 2
                        else -> 1
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NodeSignalBars(activeBars = signalBars)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            RollingTickerText(
                                text = "${latencyResult.elapsedMillis} ms",
                                style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = badgeColor,
                            )
                        }
                    }
                }
                is ProxyServerLatencyTestResult.Failed,
                is ProxyServerLatencyTestResult.Unsupported -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NodeSignalBars(activeBars = 0)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.errorRed.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Failed",
                                style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.errorRed,
                            )
                        }
                    }
                }
                null -> Box(modifier = Modifier.height(20.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainerHigh)
                        .clickable(onClick = onEdit)
                        .padding(horizontal = 8.dp, vertical = 4.5.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                        contentDescription = "Edit node",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = colors.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainerHigh)
                        .clickable(onClick = onShare)
                        .padding(horizontal = 8.dp, vertical = 4.5.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Share),
                        contentDescription = "Share or QR",
                        tint = colors.onSurface,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "QR",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = colors.onSurface,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.errorRed.copy(alpha = 0.12f))
                        .border(0.7.dp, colors.errorRed.copy(alpha = 0.40f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onDelete)
                        .padding(horizontal = 8.dp, vertical = 4.5.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                        contentDescription = "Delete node",
                        tint = colors.errorRed,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = colors.errorRed,
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeChip(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
    ) {
        Text(
            text = text,
            style = VlessMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun PreviewBadgeCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Text(
            text = value,
            style = VlessMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NodeSignalBars(
    activeBars: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    Canvas(
        modifier = modifier
            .width(15.dp)
            .height(12.dp),
    ) {
        val barCount = 4
        val gap = 2.dp.toPx()
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1.5f)
        val corner = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        for (i in 0 until barCount) {
            val hFrac = 0.30f + (i * 0.233f)
            val h = size.height * hFrac
            val x = i * (barW + gap)
            drawRoundRect(
                color = if (i < activeBars) colors.onSurface else colors.outlineVariant,
                topLeft = Offset(x, size.height - h),
                size = Size(barW, h),
                cornerRadius = corner,
            )
        }
    }
}

