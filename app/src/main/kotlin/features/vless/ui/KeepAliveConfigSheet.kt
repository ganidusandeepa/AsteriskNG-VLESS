// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.R
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import engine.keepalive.KeepAliveIntervalPresetsSeconds
import engine.keepalive.KeepAliveProbeSample
import engine.keepalive.MaxKeepAliveStabilitySamples
import engine.keepalive.calculateKeepAliveLossPercent
import engine.keepalive.KeepAlivePulseMode
import engine.keepalive.KeepAliveQuickPresets
import engine.keepalive.KeepAliveTargetMode
import engine.keepalive.MaxKeepAliveIntervalSeconds
import engine.keepalive.MinKeepAliveIntervalSeconds
import engine.keepalive.formatKeepAliveBytes
import engine.keepalive.formatKeepAliveSpeed
import engine.keepalive.normalizeKeepAliveTargetInput
import kotlinx.coroutines.launch
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KeepAliveConfigSheet(
    onDismiss: () -> Unit,
) {
    val colors = LocalVlessColors.current
    val services = LocalAppServices.current
    val keepAlive = services.mobileKeepAliveController
    val uiState by keepAlive.uiState.collectAsState()
    val config = uiState.config
    val status = uiState.status
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var customHostDraft by remember(config.customHost) { mutableStateOf(config.customHost) }
    var customIntervalDraft by remember(config.intervalSeconds) {
        mutableStateOf(config.sanitizedIntervalSeconds.toString())
    }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHigh)
                        .border(1.dp, colors.outlineVariant.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.connectedEmerald.copy(alpha = if (config.enabled) 0.18f else 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (config.enabled) colors.connectedEmerald else colors.outline),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Mobile Keep-Alive",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                        color = colors.onSurface,
                    )
                    Text(
                        text = if (status.usingRustDaemon) {
                            "Rust root daemon · SO_BINDTODEVICE · No VPN needed"
                        } else {
                            "Real Speedtest / Fast.com HTTP pulses · No VPN needed"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                VlessM3Switch(
                    checked = config.enabled,
                    onCheckedChange = { enabled ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        keepAlive.setEnabled(enabled)
                    },
                )
            }

            // Live Probe Status & Speed Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceContainer)
                    .border(0.8.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val kaSheetComp by rememberLottieComposition(
                                LottieCompositionSpec.RawRes(R.raw.anim_keepalive_pulse),
                            )
                            val kaSheetProgress by animateLottieCompositionAsState(
                                composition = kaSheetComp,
                                isPlaying = config.enabled,
                                iterations = LottieConstants.IterateForever,
                            )
                            if (config.enabled && kaSheetComp != null) {
                                LottieAnimation(
                                    composition = kaSheetComp,
                                    progress = { kaSheetProgress },
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                val dotColor = when {
                                    !config.enabled -> colors.outline
                                    status.waitingForCellular -> colors.latencyAmber
                                    status.lastLatencyMs != null -> colors.connectedEmerald
                                    status.lastError != null -> colors.errorRed
                                    else -> colors.rootBlue
                                }
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                            Text(
                                text = when {
                                    !config.enabled -> "Standby"
                                    status.waitingForCellular -> status.networkLabel
                                    status.activeHost.isNotBlank() -> status.activeHost
                                    else -> "Resolving live server..."
                                },
                                style = VlessMonoStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (status.usingRustDaemon && config.enabled) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.connectedEmerald.copy(alpha = 0.16f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = if (status.boundIface.isNotBlank()) "RUST · ${status.boundIface}" else "RUST",
                                        style = VlessMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        color = colors.connectedEmerald,
                                    )
                                }
                            }
                        }

                        val speedPart = if (status.lastSpeedMbps != null) {
                            " · ${formatKeepAliveSpeed(status.lastSpeedMbps)}"
                        } else {
                            ""
                        }
                        val bytesPart = if (status.lastBytes > 0L) {
                            " · ${formatKeepAliveBytes(status.lastBytes)}"
                        } else {
                            ""
                        }
                        Text(
                            text = when {
                                !config.enabled -> "Tap Pulse to test ${config.mode.shortLabel} (${config.pulseMode.shortLabel})"
                                status.lastError != null -> status.lastError
                                status.probeMethod.isNotBlank() ->
                                    "${status.probeMethod}$bytesPart$speedPart · #${status.pingCount}"
                                else -> "${status.networkLabel} · Ready"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (status.lastError != null) colors.errorRed else colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        status.lastLatencyMs?.let { ms ->
                            val rttColor = if (ms < 120) colors.connectedEmerald else colors.latencyAmber
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(rttColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "$ms ms",
                                    style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = rttColor,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.connectedEmerald)
                                .tactileClickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    keepAlive.pingNow()
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ms_speed),
                                    contentDescription = null,
                                    tint = colors.onConnectedEmerald,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Pulse",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.onConnectedEmerald,
                                )
                            }
                        }
                    }
                }

                // 14-bar Real Cellular Probe Stability Chart (Stitch AMOLED)
                KeepAliveStabilityBars(
                    samples = status.recentSamples,
                    isEnabled = config.enabled,
                )

                // Live Recent Pulse Log
                if (status.recentLog.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceContainerLowest)
                            .border(0.6.dp, colors.hairlineDivider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = status.recentLog,
                            style = VlessMonoStyle.copy(fontSize = 10.sp, lineHeight = 14.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            // Target Source Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TARGET SOURCE",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeepAliveTargetMode.entries.forEach { mode ->
                        val selected = config.mode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) colors.onSurface else colors.surfaceContainer,
                                )
                                .border(
                                    0.8.dp,
                                    if (selected) colors.onSurface else colors.glassBorder,
                                    RoundedCornerShape(50),
                                )
                                .tactileClickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    keepAlive.setTargetMode(mode)
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.background else colors.onSurface,
                            )
                        }
                    }
                }
            }

            // Carrier Quick Presets (Stitch 3-Column Horizontal Grid)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .m3StaggerEnter(1),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "CARRIER PRESETS",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                    color = colors.onSurfaceVariant,
                )
                KeepAliveQuickPresets.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = preset.matches(config)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) colors.primaryContainer else colors.surfaceContainer,
                                    )
                                    .border(
                                        if (selected) 1.dp else 0.8.dp,
                                        if (selected) colors.connectedEmerald else colors.glassBorder,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .tactileClickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        customHostDraft = preset.customHost
                                        customIntervalDraft = preset.intervalSeconds.toString()
                                        keepAlive.applyPreset(preset)
                                        scope.launch {
                                            services.tipNotifier.show(
                                                "Applied ${preset.label} preset (${preset.intervalSeconds}s · ${preset.pulseMode.shortLabel})",
                                            )
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                    ),
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = VlessMonoStyle.copy(fontSize = 9.sp),
                                    color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(3 - rowPresets.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Pulse Payload Size Selector (Mimics Speedtest Go / reload!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PULSE BURST SIZE (KEEPS FULL SPEED)",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeepAlivePulseMode.entries.forEach { pm ->
                        val selected = config.pulseMode == pm
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) colors.onSurface else colors.surfaceContainer,
                                )
                                .border(
                                    0.8.dp,
                                    if (selected) colors.onSurface else colors.glassBorder,
                                    RoundedCornerShape(50),
                                )
                                .tactileClickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    keepAlive.setPulseMode(pm)
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = pm.shortLabel,
                                style = VlessMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = if (selected) colors.background else colors.onSurface,
                            )
                        }
                    }
                }
                Text(
                    text = "${config.pulseMode.description} · Use 64 KB or 256 KB if carrier drops after Speedtest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            // Custom Domain / URL Input
            AnimatedVisibility(visible = config.mode == KeepAliveTargetMode.Custom) {
                val validTarget = remember(customHostDraft) { normalizeKeepAliveTargetInput(customHostDraft) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customHostDraft,
                            onValueChange = { customHostDraft = it },
                            placeholder = {
                                Text(
                                    text = "speedtest.net, fast.com, host:8080, or https://...",
                                    style = VlessMonoStyle.copy(fontSize = 12.sp),
                                    color = colors.outline,
                                )
                            },
                            singleLine = true,
                            textStyle = VlessMonoStyle.copy(fontSize = 12.5.sp, color = colors.onSurface),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.rootBlue,
                                unfocusedBorderColor = colors.outlineVariant,
                                focusedContainerColor = colors.surfaceContainerLowest,
                                unfocusedContainerColor = colors.surfaceContainerLowest,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val normalized = normalizeKeepAliveTargetInput(customHostDraft)
                                if (normalized == null) {
                                    scope.launch { services.tipNotifier.show("Enter a valid domain, host:port, or URL") }
                                } else {
                                    customHostDraft = normalized
                                    keepAlive.setCustomHost(normalized)
                                    scope.launch { services.tipNotifier.show("Target set to $normalized") }
                                }
                            },
                            enabled = validTarget != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.rootBlue,
                                contentColor = colors.onRootBlue,
                            ),
                            modifier = Modifier.height(52.dp),
                        ) {
                            Text("Set", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (customHostDraft.isNotBlank() && validTarget == null) {
                        Text(
                            text = "Invalid domain or URL format.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.errorRed,
                        )
                    } else {
                        Text(
                            text = "Tip: Entering speedtest.net or fast.com automatically discovers live high-speed CDN servers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            // Ping Interval Presets + Custom Seconds
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PULSE INTERVAL",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeepAliveIntervalPresetsSeconds.forEach { sec ->
                        val selected = config.sanitizedIntervalSeconds == sec
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) colors.onSurface else colors.surfaceContainer,
                                )
                                .border(
                                    0.8.dp,
                                    if (selected) colors.onSurface else colors.glassBorder,
                                    RoundedCornerShape(50),
                                )
                                .tactileClickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    customIntervalDraft = sec.toString()
                                    keepAlive.setIntervalSeconds(sec)
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "${sec}s",
                                style = VlessMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = if (selected) colors.background else colors.onSurface,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customIntervalDraft,
                        onValueChange = { input ->
                            customIntervalDraft = input.filter { it.isDigit() }.take(3)
                        },
                        label = {
                            Text(
                                text = "Custom interval (${MinKeepAliveIntervalSeconds}–${MaxKeepAliveIntervalSeconds}s)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = VlessMonoStyle.copy(fontSize = 13.sp, color = colors.onSurface),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.onSurface,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedContainerColor = colors.surfaceContainerLowest,
                            unfocusedContainerColor = colors.surfaceContainerLowest,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val sec = customIntervalDraft.toIntOrNull()
                            if (sec == null || sec !in MinKeepAliveIntervalSeconds..MaxKeepAliveIntervalSeconds) {
                                scope.launch {
                                    services.tipNotifier.show(
                                        "Enter $MinKeepAliveIntervalSeconds–$MaxKeepAliveIntervalSeconds seconds",
                                    )
                                }
                            } else {
                                keepAlive.setIntervalSeconds(sec)
                                scope.launch { services.tipNotifier.show("Interval set to ${sec}s") }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                        ),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Text("Apply", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Separate Cellular & Screen-Off Battery Policy Switches (with Stitch icon badges)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .m3StaggerEnter(2)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceContainer)
                    .border(0.7.dp, colors.glassBorder, RoundedCornerShape(18.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepAlive.setCellularOnly(!config.cellularOnly) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KeepAliveRuleBadge(R.drawable.ic_ms_cell_tower, colors.onSurfaceVariant)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Mobile Data Only",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Bind directly to cellular (works even under VPN; pauses on Wi-Fi)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    VlessM3Switch(
                        checked = config.cellularOnly,
                        onCheckedChange = { keepAlive.setCellularOnly(it) },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(0.7.dp)
                        .background(colors.hairlineDivider),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepAlive.setScreenOffBackoff(!config.screenOffBackoff) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KeepAliveRuleBadge(R.drawable.ic_ms_bedtime, colors.onSurfaceVariant)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Screen-Off Low-Power Backoff",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Slow cadence (3× / 60s min · 5 min for Hutch LK) while locked",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    VlessM3Switch(
                        checked = config.screenOffBackoff,
                        onCheckedChange = { keepAlive.setScreenOffBackoff(it) },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(0.7.dp)
                        .background(colors.hairlineDivider),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepAlive.setAutoStopOnMobileDisconnect(!config.autoStopOnMobileDisconnect) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KeepAliveRuleBadge(R.drawable.ic_ms_signal_cellular_off, colors.errorRed)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Auto-Stop on Mobile Data Off",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Stop keep-alive automatically when mobile data disconnects",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    VlessM3Switch(
                        checked = config.autoStopOnMobileDisconnect,
                        onCheckedChange = { keepAlive.setAutoStopOnMobileDisconnect(it) },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(0.7.dp)
                        .background(colors.hairlineDivider),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { keepAlive.setAutoStartOnMobileConnect(!config.autoStartOnMobileConnect) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KeepAliveRuleBadge(R.drawable.ic_ms_signal_cellular_alt, colors.connectedEmerald)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Auto-Start on Mobile Data On",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "Start keep-alive automatically when mobile data connects",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    VlessM3Switch(
                        checked = config.autoStartOnMobileConnect,
                        onCheckedChange = { keepAlive.setAutoStartOnMobileConnect(it) },
                    )
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun KeepAliveStabilityBars(
    samples: List<KeepAliveProbeSample>,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVlessColors.current
    val lossPct = calculateKeepAliveLossPercent(samples)
    val labelColor = when {
        samples.isEmpty() -> colors.outline
        lossPct == 0 -> colors.connectedEmerald
        lossPct < 25 -> colors.latencyAmber
        else -> colors.errorRed
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "CELLULAR STABILITY",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                color = colors.outline,
            )
            Text(
                text = if (samples.isEmpty()) {
                    if (isEnabled) "WAITING" else "STANDBY"
                } else {
                    "$lossPct% LOSS · ${samples.size}/$MaxKeepAliveStabilitySamples"
                },
                style = VlessMonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                color = labelColor,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
        ) {
            val count = MaxKeepAliveStabilitySamples
            val gap = 4.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            val emptyCount = (count - samples.size).coerceAtLeast(0)

            for (i in 0 until count) {
                val x = i * (barW + gap)
                val sampleIndex = i - emptyCount
                if (sampleIndex < 0) {
                    val h = size.height * 0.42f
                    drawRoundRect(
                        color = colors.outlineVariant,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = corner,
                    )
                } else {
                    val s = samples[sampleIndex]
                    val isLatest = sampleIndex == samples.lastIndex
                    val barColor = when {
                        !s.ok -> colors.errorRed
                        isLatest -> colors.connectedEmerald
                        else -> colors.onSurface
                    }
                    val heightFrac = when {
                        !s.ok -> 0.36f
                        s.latencyMs == null -> 0.72f
                        s.latencyMs < 60L -> 1.0f
                        s.latencyMs < 140L -> 0.80f
                        s.latencyMs < 300L -> 0.62f
                        else -> 0.48f
                    }
                    val h = size.height * heightFrac
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = corner,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeepAliveRuleBadge(
    @DrawableRes iconRes: Int,
    tint: Color,
) {
    M3IconBadge(
        iconRes = iconRes,
        tint = tint,
        containerColor = tint.copy(alpha = 0.16f),
        size = 36.dp,
        iconSize = 19.dp,
        cornerRadius = 10.dp,
    )
}

