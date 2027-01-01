// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.LocalAppServices
import app.ProjectInfo
import app.R
import features.vless.updater.AppUpdater
import features.vless.updater.AppUpdaterStore
import features.vless.updater.DefaultFallbackApkBrowserUrl
import features.vless.updater.DefaultUpdateManifestUrl
import features.vless.updater.UpdateCheckResult
import features.vless.updater.UpdateDownloadProgress
import features.vless.updater.UpdateInstallResult
import features.vless.updater.UpdateManifest
import features.vless.updater.formatBytesCompact
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdaterUiPhase {
    data object Idle : UpdaterUiPhase
    data object Checking : UpdaterUiPhase
    data class UpToDate(val manifest: UpdateManifest) : UpdaterUiPhase
    data class Available(val manifest: UpdateManifest) : UpdaterUiPhase
    data class Downloading(val manifest: UpdateManifest, val progress: UpdateDownloadProgress) : UpdaterUiPhase
    data class ReadyToInstall(val manifest: UpdateManifest, val apkFile: File) : UpdaterUiPhase
    data object Installing : UpdaterUiPhase
    data class NeedsAuthOrBrowser(val message: String, val browserUrl: String) : UpdaterUiPhase
    data class Error(val message: String) : UpdaterUiPhase
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppUpdateSheet(
    isRootMode: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = LocalVlessColors.current
    val context = LocalContext.current
    val services = LocalAppServices.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var manifestUrlDraft by remember { mutableStateOf(AppUpdaterStore.getManifestUrl(context)) }
    var tokenDraft by remember { mutableStateOf(AppUpdaterStore.getGithubToken(context)) }
    var showToken by remember { mutableStateOf(false) }
    var rootSilentInstall by remember { mutableStateOf(AppUpdaterStore.getRootSilentInstall(context)) }
    var showAdvanced by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf<UpdaterUiPhase>(UpdaterUiPhase.Idle) }

    val openInBrowser: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            scope.launch { services.tipNotifier.show("Could not open browser") }
        }
    }

    val runCheck: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AppUpdaterStore.setManifestUrl(context, manifestUrlDraft)
        AppUpdaterStore.setGithubToken(context, tokenDraft)
        phase = UpdaterUiPhase.Checking
        scope.launch {
            phase = when (
                val res = AppUpdater.checkForUpdate(
                    manifestUrl = manifestUrlDraft,
                    githubToken = tokenDraft,
                    currentVersionName = ProjectInfo.VERSION_NAME,
                    currentVersionCode = ProjectInfo.VERSION_CODE,
                )
            ) {
                is UpdateCheckResult.Available -> UpdaterUiPhase.Available(res.manifest)
                is UpdateCheckResult.UpToDate -> UpdaterUiPhase.UpToDate(res.manifest)
                is UpdateCheckResult.NeedsAuthOrBrowser -> {
                    showAdvanced = true
                    UpdaterUiPhase.NeedsAuthOrBrowser(res.message, res.browserUrl)
                }
                is UpdateCheckResult.Error -> UpdaterUiPhase.Error(res.message)
            }
        }
    }

    val runDownload: (UpdateManifest) -> Unit = { manifest ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        phase = UpdaterUiPhase.Downloading(manifest, UpdateDownloadProgress(0L, manifest.sizeBytes, 0L))
        scope.launch {
            AppUpdater.downloadApk(
                context = context,
                manifest = manifest,
                githubToken = tokenDraft,
                onProgress = { progress ->
                    phase = UpdaterUiPhase.Downloading(manifest, progress)
                },
            ).onSuccess { apk ->
                phase = UpdaterUiPhase.ReadyToInstall(manifest, apk)
            }.onFailure { err ->
                phase = UpdaterUiPhase.Error(err.message ?: "Download failed")
            }
        }
    }

    val runInstall: (UpdateManifest, File) -> Unit = { manifest, apk ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        phase = UpdaterUiPhase.Installing
        scope.launch {
            when (
                val res = AppUpdater.installApk(
                    context = context,
                    apkFile = apk,
                    preferRootSilent = isRootMode && rootSilentInstall,
                )
            ) {
                UpdateInstallResult.InstalledViaRoot -> {
                    services.tipNotifier.show("Updated via Root — relaunching")
                    phase = UpdaterUiPhase.UpToDate(manifest)
                }
                UpdateInstallResult.LaunchedInstaller -> {
                    phase = UpdaterUiPhase.ReadyToInstall(manifest, apk)
                }
                UpdateInstallResult.NeedsInstallPermission -> {
                    services.tipNotifier.show("Allow 'Install unknown apps' then tap Install again")
                    phase = UpdaterUiPhase.ReadyToInstall(manifest, apk)
                }
                is UpdateInstallResult.Failed -> {
                    phase = UpdaterUiPhase.Error(res.message)
                }
            }
        }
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
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Stitch M3E Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                M3IconBadge(
                    iconRes = when (phase) {
                        is UpdaterUiPhase.UpToDate -> R.drawable.ic_ms_check_circle
                        is UpdaterUiPhase.Downloading -> R.drawable.ic_ms_download
                        is UpdaterUiPhase.Error,
                        is UpdaterUiPhase.NeedsAuthOrBrowser -> R.drawable.ic_ms_warning
                        else -> R.drawable.ic_ms_cloud_upload
                    },
                    tint = when (phase) {
                        is UpdaterUiPhase.UpToDate,
                        is UpdaterUiPhase.Available,
                        is UpdaterUiPhase.ReadyToInstall -> colors.connectedEmerald
                        is UpdaterUiPhase.Error -> colors.errorRed
                        is UpdaterUiPhase.NeedsAuthOrBrowser -> colors.latencyAmber
                        else -> colors.secondary
                    },
                    size = 44.dp,
                    iconSize = 22.dp,
                    containerShape = MaterialShapes.SoftBurst.toShape(),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "App Updates",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
                        color = colors.onSurface,
                    )
                    Text(
                        text = "arm64-v8a · SHA-256 verified · In-app installer",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                M3StatusPill(
                    text = "v${ProjectInfo.VERSION_NAME}",
                    containerColor = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    mono = true,
                )
            }

            // Status / Update Card
            M3TonalCard(
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.surfaceContainer,
                borderColor = when (phase) {
                    is UpdaterUiPhase.Available,
                    is UpdaterUiPhase.ReadyToInstall -> colors.connectedEmerald.copy(alpha = 0.42f)
                    is UpdaterUiPhase.NeedsAuthOrBrowser -> colors.latencyAmber.copy(alpha = 0.42f)
                    is UpdaterUiPhase.Error -> colors.errorRed.copy(alpha = 0.42f)
                    else -> colors.outlineVariant.copy(alpha = 0.4f)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val p = phase) {
                        UpdaterUiPhase.Idle -> {
                            Text(
                                text = "Ready to check for updates",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                            )
                            Text(
                                text = "Checks version.json on your AsteriskNG-VLESS apk branch (or any custom manifest / GitHub Release URL).",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        UpdaterUiPhase.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                LoadingIndicator(
                                    color = colors.connectedEmerald,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = "Checking for latest release…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                )
                            }
                        }

                        is UpdaterUiPhase.UpToDate -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ms_check_circle),
                                    contentDescription = null,
                                    tint = colors.connectedEmerald,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "You're up to date",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                )
                            }
                            Text(
                                text = "Latest available: v${p.manifest.versionName} (code ${p.manifest.versionCode})",
                                style = VlessMonoSmallStyle,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        is UpdaterUiPhase.Available -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "v${ProjectInfo.VERSION_NAME} → v${p.manifest.versionName}",
                                    style = VlessMonoStyle.copy(fontSize = 15.sp),
                                    color = colors.connectedEmerald,
                                )
                                if (p.manifest.sizeBytes > 0L) {
                                    M3StatusPill(
                                        text = formatBytesCompact(p.manifest.sizeBytes),
                                        containerColor = colors.primaryContainer.copy(alpha = 0.7f),
                                        contentColor = colors.onPrimaryContainer,
                                        mono = true,
                                    )
                                }
                            }
                            if (p.manifest.changelog.isNotBlank()) {
                                Text(
                                    text = p.manifest.changelog,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (p.manifest.sha256.isNotBlank()) {
                                Text(
                                    text = "SHA-256: ${p.manifest.sha256.take(16)}…",
                                    style = VlessMonoSmallStyle.copy(fontSize = 10.5.sp),
                                    color = colors.outline,
                                )
                            }
                        }

                        is UpdaterUiPhase.Downloading -> {
                            val pct = (p.progress.fraction * 100f).toInt().coerceIn(0, 100)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Downloading v${p.manifest.versionName}…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = "$pct%",
                                    style = VlessMonoSmallStyle,
                                    color = colors.connectedEmerald,
                                )
                            }
                            LinearWavyProgressIndicator(
                                progress = { p.progress.fraction },
                                color = colors.connectedEmerald,
                                trackColor = colors.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "${formatBytesCompact(p.progress.downloadedBytes)} / ${formatBytesCompact(p.progress.totalBytes)} · ${formatBytesCompact(p.progress.speedBytesPerSec)}/s",
                                style = VlessMonoSmallStyle.copy(fontSize = 11.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }

                        is UpdaterUiPhase.ReadyToInstall -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ms_check_circle),
                                    contentDescription = null,
                                    tint = colors.connectedEmerald,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Verified & ready to install",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                )
                            }
                            Text(
                                text = "v${p.manifest.versionName} · ${formatBytesCompact(p.apkFile.length())}",
                                style = VlessMonoSmallStyle,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        UpdaterUiPhase.Installing -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                LoadingIndicator(
                                    color = colors.connectedEmerald,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = if (isRootMode && rootSilentInstall) "Installing silently via Root…" else "Launching installer…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                )
                            }
                        }

                        is UpdaterUiPhase.NeedsAuthOrBrowser -> {
                            Text(
                                text = "Private repository access needed",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.latencyAmber,
                            )
                            Text(
                                text = p.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        is UpdaterUiPhase.Error -> {
                            Text(
                                text = "Update check failed",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.errorRed,
                            )
                            Text(
                                text = p.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Root Silent Install toggle (when Root mode is active)
            if (isRootMode) {
                M3TonalCard(
                    shape = RoundedCornerShape(16.dp),
                    containerColor = colors.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !rootSilentInstall
                                rootSilentInstall = next
                                AppUpdaterStore.setRootSilentInstall(context, next)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        M3IconBadge(
                            iconRes = R.drawable.ic_ms_bolt,
                            tint = colors.latencyAmber,
                            size = 34.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Silent Root Install",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                            )
                            Text(
                                text = "Install via pm install -r without confirmation prompt",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        VlessM3Switch(
                            checked = rootSilentInstall,
                            onCheckedChange = { next ->
                                rootSilentInstall = next
                                AppUpdaterStore.setRootSilentInstall(context, next)
                            },
                        )
                    }
                }
            }

            // Collapsible Source & Private Token Card
            M3TonalCard(
                shape = RoundedCornerShape(16.dp),
                containerColor = colors.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        M3IconBadge(
                            iconRes = R.drawable.ic_ms_lock,
                            tint = colors.onSurfaceVariant,
                            size = 34.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Update Source & Token",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                            )
                            Text(
                                text = if (tokenDraft.isNotBlank()) "GitHub token configured (private)" else "Optional for private GitHub repo",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Icon(
                            painter = painterResource(
                                if (showAdvanced) R.drawable.ic_ms_expand_less else R.drawable.ic_ms_expand_more,
                            ),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    AnimatedVisibility(visible = showAdvanced) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.connectedEmerald,
                                unfocusedBorderColor = colors.outlineVariant,
                                focusedLabelColor = colors.connectedEmerald,
                                unfocusedLabelColor = colors.onSurfaceVariant,
                                focusedTextColor = colors.onSurface,
                                unfocusedTextColor = colors.onSurface,
                                cursorColor = colors.connectedEmerald,
                            )
                            OutlinedTextField(
                                value = manifestUrlDraft,
                                onValueChange = { manifestUrlDraft = it },
                                label = { Text("Manifest or Release JSON URL") },
                                placeholder = { Text(DefaultUpdateManifestUrl) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                label = { Text("GitHub Read Token (Optional)") },
                                placeholder = { Text("github_pat_...") },
                                singleLine = true,
                                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showToken = !showToken }) {
                                        Icon(
                                            painter = painterResource(
                                                if (showToken) R.drawable.ic_ms_visibility_off else R.drawable.ic_ms_visibility,
                                            ),
                                            contentDescription = "Toggle token visibility",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "Stored locally only — never exported in backups or logged.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = colors.outline,
                            )
                        }
                    }
                }
            }

            // Primary Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val url = (phase as? UpdaterUiPhase.NeedsAuthOrBrowser)?.browserUrl
                            ?: (phase as? UpdaterUiPhase.Available)?.manifest?.apkUrl
                            ?: DefaultFallbackApkBrowserUrl
                        openInBrowser(url)
                    },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_ms_public),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Browser", style = MaterialTheme.typography.labelLarge)
                }

                when (val p = phase) {
                    is UpdaterUiPhase.Available -> Button(
                        onClick = { runDownload(p.manifest) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.connectedEmerald,
                            contentColor = colors.onConnectedEmerald,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ms_download),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Download", style = MaterialTheme.typography.labelLarge)
                    }

                    is UpdaterUiPhase.ReadyToInstall -> Button(
                        onClick = { runInstall(p.manifest, p.apkFile) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.connectedEmerald,
                            contentColor = colors.onConnectedEmerald,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp),
                    ) {
                        Text("Install Update", style = MaterialTheme.typography.labelLarge)
                    }

                    else -> Button(
                        onClick = runCheck,
                        enabled = phase !is UpdaterUiPhase.Checking && phase !is UpdaterUiPhase.Downloading && phase !is UpdaterUiPhase.Installing,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.connectedEmerald,
                            contentColor = colors.onConnectedEmerald,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(46.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ms_refresh),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (phase is UpdaterUiPhase.Checking) "Checking…" else "Check Updates",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerHighest,
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
