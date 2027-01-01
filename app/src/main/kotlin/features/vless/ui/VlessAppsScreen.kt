// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.R
import app.modes.ProxyAppListModeBlacklist
import app.modes.ProxyAppListModeGlobal
import app.modes.ProxyAppListModeWhitelist
import coil3.compose.AsyncImage
import features.proxy.app.model.ProxyAppIconRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import system.ANDROID_APP_ICON_SIZE_DP
import system.ANDROID_PACKAGE_SCOPE_ALL
import system.ANDROID_PACKAGE_SCOPE_USER
import system.InstalledPackageInfo
import system.toAndroidUserId
import top.yukonga.miuix.kmp.blur.Backdrop

private data class SplitModeTab(
    val mode: Int,
    val label: String,
)

private val SplitModeTabs = listOf(
    SplitModeTab(ProxyAppListModeGlobal, "Global"),
    SplitModeTab(ProxyAppListModeWhitelist, "Whitelist"),
    SplitModeTab(ProxyAppListModeBlacklist, "Blacklist"),
)

@Composable
fun VlessAppsScreen(
    backdrop: Backdrop?,
    batterySaverEnabled: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val services = LocalAppServices.current
    val context = LocalContext.current
    val controller = services.vlessRootController
    val state by controller.uiState.collectAsState()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val iconSizePx = with(density) { ANDROID_APP_ICON_SIZE_DP.dp.roundToPx() }

    var showSystemApps by remember { mutableStateOf(false) }
    val searchState = rememberTextFieldState("")
    val searchQuery = searchState.text.toString()
    var packages by remember { mutableStateOf<List<InstalledPackageInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(showSystemApps) {
        isLoading = true
        val scopeName = if (showSystemApps) ANDROID_PACKAGE_SCOPE_ALL else ANDROID_PACKAGE_SCOPE_USER
        val selfPkg = context.packageName
        packages = withContext(Dispatchers.IO) {
            runCatching {
                services.packageCatalog.getCurrentUserPackagesInfo(scopeName)
                    .filterNot { it.packageName == selfPkg }
                    .distinctBy { "${it.uid}:${it.packageName}" }
                    .sortedBy { it.appLabel.ifBlank { it.packageName }.lowercase() }
            }.getOrDefault(emptyList())
        }
        isLoading = false
    }

    val selectedKeySet = remember(state.selectedAppKeys) { state.selectedAppKeys.toSet() }
    val bypassSet = remember(state.normalVpnBypassPackages) { state.normalVpnBypassPackages.toSet() }

    val filteredPackages = remember(packages, searchQuery, selectedKeySet) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isEmpty()) {
            packages
        } else {
            packages.filter { pkg ->
                pkg.appLabel.lowercase().contains(q) || pkg.packageName.lowercase().contains(q)
            }
        }
        matched.sortedWith(
            compareByDescending<InstalledPackageInfo> { pkg ->
                pkg.selectionKey() in selectedKeySet
            }.thenBy { pkg ->
                pkg.appLabel.ifBlank { pkg.packageName }.lowercase()
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding() + 14.dp,
                start = 16.dp,
                end = 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Stitch Routing Header: Title + subtitle left, filter & count pills right
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Routing",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "App Split Policy & Packet Topology",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (showSystemApps) colors.secondaryContainer else colors.surfaceContainerHighest,
                    border = BorderStroke(0.8.dp, if (showSystemApps) colors.secondary.copy(alpha = 0.4f) else colors.outlineVariant.copy(alpha = 0.4f)),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSystemApps = !showSystemApps
                    },
                ) {
                    Text(
                        text = if (showSystemApps) "All" else "User",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = if (showSystemApps) colors.onSecondaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                M3StatusPill(
                    text = if (state.appSplitMode == ProxyAppListModeGlobal) {
                        "Global"
                    } else {
                        "${state.selectedAppKeys.size} Selected"
                    },
                    containerColor = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                )
            }
        }

        // Stitch Segmented Mode Control (pill track, #2E3C4E indicator)
        AppleSegmentedModeControl(
            selectedMode = state.appSplitMode,
            onSelectMode = { mode ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                controller.setAppSplitPolicy(
                    mode = mode,
                    selectedAppKeys = state.selectedAppKeys,
                )
            },
        )

        // Kernel Packet Topology Card
        KernelPacketTopologyCard(
            isRunning = state.isRunning,
            normalVpnActive = state.activeNormalVpn.hasActiveNormalVpn,
            coexistenceEnabled = state.normalVpnCoexistenceEnabled,
            batterySaverEnabled = batterySaverEnabled,
        )

        // Stitch Search Pill
        M3TonalCard(
            shape = CircleShape,
            containerColor = colors.surfaceContainer,
            borderColor = colors.outlineVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ms_search),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search installed apps...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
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
                        painter = painterResource(R.drawable.ic_ms_close),
                        contentDescription = "Clear search",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchState.clearText() },
                    )
                }
            }
        }

        if (state.appSplitMode == ProxyAppListModeGlobal) {
            M3TonalCard(
                shape = RoundedCornerShape(16.dp),
                containerColor = colors.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Global mode proxies all UIDs with zero per-app lookup overhead. Bypassed Normal VPN apps stay excluded automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
        }

        Text(
            text = if (state.appSplitMode == ProxyAppListModeGlobal) "ALL INSTALLED APPS" else "SELECTED APPS",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.55.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = colors.connectedEmerald,
                    strokeWidth = 2.8.dp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    bottom = contentPadding.calculateBottomPadding() + 104.dp,
                ),
            ) {
                if (filteredPackages.isEmpty()) {
                    item(key = "apps-empty") {
                        M3TonalCard(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (searchQuery.isBlank()) "No apps found." else "No matching apps for \"$searchQuery\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                            )
                        }
                    }
                }
                itemsIndexed(
                    items = filteredPackages,
                    key = { _, pkg -> "${pkg.uid}:${pkg.packageName}" },
                    contentType = { _, _ -> "app_row" },
                ) { index, pkg ->
                    val isFirst = index == 0
                    val isLast = index == filteredPackages.lastIndex
                    val topCorner = if (isFirst) 16.dp else 0.dp
                    val bottomCorner = if (isLast) 16.dp else 0.dp
                    val rowShape = RoundedCornerShape(
                        topStart = topCorner,
                        topEnd = topCorner,
                        bottomStart = bottomCorner,
                        bottomEnd = bottomCorner,
                    )

                    val selectionKey = pkg.selectionKey()
                    val isChecked = selectionKey in selectedKeySet
                    val isNormalVpnBypassed = pkg.packageName in bypassSet
                    val interactive = state.appSplitMode != ProxyAppListModeGlobal

                    val toggleApp = { nextChecked: Boolean ->
                        if (interactive) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            controller.toggleAppSplitKey(
                                mode = state.appSplitMode,
                                appKey = selectionKey,
                                checked = nextChecked,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(colors.surfaceContainer)
                            .clickable(enabled = interactive) { toggleApp(!isChecked) },
                    ) {
                        if (!isFirst) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 66.dp, end = 14.dp)
                                    .height(0.8.dp)
                                    .background(colors.hairlineDivider),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = ProxyAppIconRequest(
                                        packageName = pkg.packageName,
                                        sizePx = iconSizePx,
                                    ),
                                    contentDescription = pkg.appLabel,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = pkg.appLabel.ifBlank { pkg.packageName },
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = pkg.packageName,
                                    style = VlessMonoSmallStyle.copy(fontSize = 11.sp),
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isNormalVpnBypassed) {
                                    M3StatusPill(
                                        text = "Normal VPN Bypass",
                                        containerColor = colors.secondaryContainer,
                                        contentColor = colors.onSecondaryContainer,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }

                            VlessM3Switch(
                                checked = if (interactive) isChecked else true,
                                onCheckedChange = { next -> if (interactive) toggleApp(next) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun AppleSegmentedModeControl(
    selectedMode: Int,
    onSelectMode: (Int) -> Unit,
) {
    val colors = LocalVlessColors.current
    val density = LocalDensity.current
    val selectedIdx = SplitModeTabs.indexOfFirst { it.mode == selectedMode }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.42f), CircleShape)
            .padding(4.dp),
    ) {
        val tabWidth = maxWidth / SplitModeTabs.size
        val tabWidthPx = with(density) { tabWidth.toPx() }
        val animatedIndex by animateFloatAsState(
            targetValue = selectedIdx.toFloat(),
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 460f),
            label = "m3-seg-index",
        )

        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = tabWidthPx * animatedIndex
                }
                .width(tabWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(colors.secondaryContainer),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            SplitModeTabs.forEach { tab ->
                val isSelected = tab.mode == selectedMode
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    animationSpec = tween(150),
                    label = "seg-label-color",
                )
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true, color = colors.secondary.copy(alpha = 0.25f)),
                        ) { onSelectMode(tab.mode) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = labelColor,
                    )
                }
            }
        }
    }
}

private fun InstalledPackageInfo.selectionKey(): String {
    return "${uid.toAndroidUserId()}:$packageName"
}

@Composable
private fun KernelPacketTopologyCard(
    isRunning: Boolean,
    normalVpnActive: Boolean,
    coexistenceEnabled: Boolean,
    batterySaverEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val packetProgress = if (isRunning) 0.5f else -1f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainer)
            .border(0.8.dp, colors.glassBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "KERNEL PACKET TOPOLOGY",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = colors.onSurfaceVariant,
            )
            M3StatusPill(
                text = if (isRunning) "0 FPS IDLE" else "STANDBY",
                containerColor = if (isRunning) colors.primaryContainer.copy(alpha = 0.72f) else colors.surfaceContainerHighest,
                contentColor = if (isRunning) colors.onPrimaryContainer else colors.onSurfaceVariant,
                mono = true,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Source node
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerLow)
                    .border(0.7.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Android",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                )
                Text(
                    text = "Apps (UID)",
                    style = VlessMonoStyle.copy(fontSize = 9.sp),
                    color = colors.onSurfaceVariant,
                )
            }

            // Branching vector schematic lines with optional sliding packet dot
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f
                val topY = h * 0.24f
                val botY = h * 0.76f
                val splitX = w * 0.26f

                val tproxyColor = if (isRunning) colors.connectedEmerald else colors.outlineVariant
                val vpnColor = if (normalVpnActive || coexistenceEnabled) colors.onSurfaceVariant else colors.outlineVariant.copy(alpha = 0.6f)

                val topPath = Path().apply {
                    moveTo(0f, midY)
                    lineTo(splitX, midY)
                    cubicTo(w * 0.52f, midY, w * 0.52f, topY, w, topY)
                }
                val botPath = Path().apply {
                    moveTo(splitX, midY)
                    cubicTo(w * 0.52f, midY, w * 0.52f, botY, w, botY)
                }

                drawPath(
                    path = topPath,
                    color = tproxyColor,
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = botPath,
                    color = vpnColor,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    ),
                )
                drawCircle(
                    color = colors.onSurface,
                    radius = 2.6.dp.toPx(),
                    center = Offset(splitX, midY),
                )

                if (packetProgress in 0f..1f) {
                    val px = w * packetProgress
                    val py = if (packetProgress <= 0.26f) {
                        midY
                    } else {
                        val t = ((packetProgress - 0.26f) / 0.74f).coerceIn(0f, 1f)
                        val s = t * t * (3f - 2f * t)
                        midY + (topY - midY) * s
                    }
                    drawCircle(
                        color = colors.connectedEmerald,
                        radius = 3.2.dp.toPx(),
                        center = Offset(px, py),
                    )
                }
            }

            // Two parallel destination lanes
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerLow)
                        .border(
                            0.7.dp,
                            if (isRunning) colors.connectedEmerald.copy(alpha = 0.42f) else colors.outlineVariant,
                            RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) colors.connectedEmerald else colors.outline),
                    )
                    Column {
                        Text(
                            text = "Asterisk TPROXY",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "UID · VLESS",
                            style = VlessMonoStyle.copy(fontSize = 8.5.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerLow)
                        .border(0.7.dp, colors.outlineVariant, RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .clip(CircleShape)
                            .background(if (normalVpnActive) colors.onSurface else colors.outlineVariant),
                    )
                    Column {
                        Text(
                            text = "Normal VPN",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                        )
                        Text(
                            text = if (normalVpnActive) "Coexist · Live" else if (coexistenceEnabled) "Coexist · Ready" else "Isolated",
                            style = VlessMonoStyle.copy(fontSize = 8.5.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

