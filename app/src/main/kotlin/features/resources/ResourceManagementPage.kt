// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.resources

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.CustomResourceFileState
import app.CustomResourceFileStatus
import app.LocalAppServices
import app.LocalAppStateStore
import app.LocalNavigator
import app.LocalUpdateAppState
import app.R
import app.ResourceFileKind
import app.ResourceFileStatus
import app.ResourceFilesStatus
import app.collectAppState
import app.customResourceFileNameOrNull
import app.resourceFileUpdateSource
import app.statusOf
import features.resources.runtime.withScannedResourceFiles
import features.vless.ui.AsteriskVlessTheme
import features.vless.ui.LiquidGlassSurface
import features.vless.ui.LocalVlessColors
import features.vless.ui.VlessMonoStyle
import features.vless.ui.tactileClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import ui.components.BackNavigationIcon
import ui.components.DeleteConfirmationDialog
import ui.text.formatTemplate
import utils.ReadableByteUnit
import utils.toReadableBytes
import utils.toReadableDateTimeOrDash

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceManagementPage(
    padding: PaddingValues,
) {
    AsteriskVlessTheme {
        val colors = LocalVlessColors.current
        val navigator = LocalNavigator.current
        val appState by LocalAppStateStore.current.collectAppState()
        val updateAppState = LocalUpdateAppState.current
        val services = LocalAppServices.current
        val haptics = LocalHapticFeedback.current
        val resourceFileUseCase = services.resourceFileUseCase
        val resourceFileUpdateCoordinator = services.resourceFileUpdateCoordinator
        val updateQueueState by resourceFileUpdateCoordinator.state.collectAsState()
        val sourceOptions = settingsResourceFileSourceOptions()
        val tipNotifier = services.tipNotifier

        var status by remember { mutableStateOf(ResourceFilesStatus()) }
        var resourceActionRunning by remember { mutableStateOf(false) }
        var showSourceSheet by remember { mutableStateOf(false) }
        var showCustomSourceDialog by remember { mutableStateOf(false) }
        var showIntervalDialog by rememberSaveable { mutableStateOf(false) }
        val showCustomResourceFileDialog = remember { mutableStateOf(false) }
        var editingCustomResourceFile by remember { mutableStateOf<CustomResourceFileState?>(null) }
        var pendingCustomResourceFileDeletion by remember { mutableStateOf<CustomResourceFileState?>(null) }

        val customResourceFileNameState = rememberTextFieldState()
        val customResourceFileUrlState = rememberTextFieldState()
        val editCustomResourceFileNameState = rememberTextFieldState()
        val editCustomResourceFileUrlState = rememberTextFieldState()
        val geoIpUrlDraftState = rememberTextFieldState(initialText = appState.customResourceFileGeoIpUrl)
        val geoSiteUrlDraftState = rememberTextFieldState(initialText = appState.customResourceFileGeoSiteUrl)
        val geoIpOnlyCnPrivateUrlDraftState = rememberTextFieldState(initialText = appState.customResourceFileGeoIpOnlyCnPrivateUrl)
        val directCidrIpv4UrlDraftState = rememberTextFieldState(initialText = appState.customResourceFileDirectCidrIpv4Url)
        val directCidrIpv6UrlDraftState = rememberTextFieldState(initialText = appState.customResourceFileDirectCidrIpv6Url)
        val intervalDraftState = rememberTextFieldState(initialText = appState.resourceAutoUpdateInterval)

        val updatedMessage = stringResource(R.string.settings_resource_files_updated)
        val updatedOneMessage = stringResource(R.string.settings_resource_file_updated)
        val replacedMessage = stringResource(R.string.settings_resource_files_replaced)
        val restoredMessage = stringResource(R.string.settings_resource_files_restored)
        val deletedMessage = stringResource(R.string.settings_resource_files_deleted)
        val invalidNameMessage = stringResource(R.string.settings_resource_files_custom_name_invalid)
        val duplicateNameMessage = stringResource(R.string.settings_resource_files_custom_name_duplicate)

        fun runResourceFileAction(
            action: suspend () -> ResourceFilesStatus?,
            successMessage: String?,
        ) {
            if (resourceActionRunning) return
            resourceActionRunning = true
            services.appScope.launch {
                try {
                    action()?.let {
                        withContext(Dispatchers.Main.immediate) { status = it }
                        successMessage?.let { message -> tipNotifier.show(message) }
                    }
                } catch (error: Throwable) {
                    tipNotifier.showError(error)
                } finally {
                    withContext(Dispatchers.Main.immediate) { resourceActionRunning = false }
                }
            }
        }

        fun showResourceFileEditorError(message: String) {
            services.appScope.launch { tipNotifier.show(message) }
        }

        fun updateResourceFile(kind: ResourceFileKind) {
            resourceFileUpdateCoordinator.enqueue(
                ResourceFileUpdateRequest.BuiltIn(
                    kind = kind,
                    source = appState.resourceFileUpdateSource(),
                    options = appState.resourceFileUpdateOptions(),
                    customResourceFiles = appState.customResourceFiles.toList(),
                ),
            )
        }

        fun updateCustomResourceFile(file: CustomResourceFileState) {
            resourceFileUpdateCoordinator.enqueue(
                ResourceFileUpdateRequest.Custom(
                    file = file,
                    options = appState.resourceFileUpdateOptions(),
                    customResourceFiles = appState.customResourceFiles.toList(),
                ),
            )
        }

        fun updateAllFiles() {
            resourceFileUpdateCoordinator.enqueue(
                ResourceFileUpdateRequest.All(
                    source = appState.resourceFileUpdateSource(),
                    options = appState.resourceFileUpdateOptions(),
                    customResourceFiles = appState.customResourceFiles.toList(),
                ),
            )
        }

        fun reservedNames(editingFileId: Int? = null): Set<String> {
            return ResourceFileKind.entries.map { it.fileName }.toSet() +
                appState.customResourceFiles.filterNot { it.id == editingFileId }.map { it.name }
        }

        fun validateFileName(name: String, reserved: Set<String>): String? {
            val fileName = customResourceFileNameOrNull(name)
            if (fileName == null || !isSupportedCustomResourceName(fileName)) {
                showResourceFileEditorError(invalidNameMessage)
                return null
            }
            if (reserved.any { it.equals(fileName, ignoreCase = true) }) {
                showResourceFileEditorError(duplicateNameMessage)
                return null
            }
            return fileName
        }

        fun addCustomResourceFile(name: String, url: String): Boolean {
            val fileName = validateFileName(name, reservedNames()) ?: return false
            var addedFile: CustomResourceFileState? = null
            var nextList = appState.customResourceFiles
            updateAppState { state ->
                val id = state.nextCustomResourceFileId
                val next = CustomResourceFileState(id = id, name = fileName, url = url.trim())
                addedFile = next
                nextList = state.customResourceFiles + next
                state.copy(customResourceFiles = nextList, nextCustomResourceFileId = id + 1)
            }
            addedFile?.takeIf { it.url.isBlank() }?.let { file ->
                runResourceFileAction(
                    action = { resourceFileUseCase.replaceCustom(file, nextList) },
                    successMessage = replacedMessage.formatTemplate("name" to file.name),
                )
            }
            return true
        }

        fun editCustomResourceFile(file: CustomResourceFileState, name: String, url: String): Boolean {
            val fileName = validateFileName(name, reservedNames(file.id)) ?: return false
            var edited: CustomResourceFileState? = null
            var nextList = appState.customResourceFiles
            updateAppState { state ->
                val next = file.copy(name = fileName, url = url.trim())
                edited = next
                nextList = state.customResourceFiles.map { if (it.id == file.id) next else it }
                state.copy(customResourceFiles = nextList)
            }
            edited?.let { nextFile ->
                runResourceFileAction(
                    action = { resourceFileUseCase.renameCustom(file, nextFile, nextList) },
                    successMessage = null,
                )
            }
            return true
        }

        fun deleteCustomResourceFile(file: CustomResourceFileState) {
            runResourceFileAction(
                action = {
                    var remaining = emptyList<CustomResourceFileState>()
                    updateAppState { state ->
                        remaining = state.customResourceFiles.filterNot { it.id == file.id }
                        state.copy(customResourceFiles = remaining)
                    }
                    resourceFileUseCase.deleteCustom(file, remaining)
                },
                successMessage = deletedMessage.formatTemplate("name" to file.name),
            )
        }

        fun requestDelete(file: CustomResourceFileState) {
            if (appState.enableDeletionConfirmation) {
                pendingCustomResourceFileDeletion = file
            } else {
                deleteCustomResourceFile(file)
            }
        }

        LaunchedEffect(appState.customResourceFiles, updateQueueState.completionRevision, resourceActionRunning) {
            if (resourceActionRunning) return@LaunchedEffect
            val registered = appState.customResourceFiles
            status = resourceFileUseCase.status(registered)
            val scanned = status.customResourceFiles.map { it.file }
            updateAppState { current ->
                if (current.customResourceFiles == registered) current.withScannedResourceFiles(scanned) else current
            }
        }

        LaunchedEffect(resourceFileUpdateCoordinator, updatedMessage, updatedOneMessage) {
            resourceFileUpdateCoordinator.results.collect { result ->
                when (result) {
                    is ResourceFileUpdateResult.Success -> {
                        val message = when (val request = result.request) {
                            is ResourceFileUpdateRequest.All -> updatedMessage
                            is ResourceFileUpdateRequest.BuiltIn -> updatedOneMessage.formatTemplate(
                                "name" to request.kind.displayName,
                            )
                            is ResourceFileUpdateRequest.Custom -> updatedOneMessage.formatTemplate(
                                "name" to request.file.name,
                            )
                        }
                        tipNotifier.show(message)
                    }
                    is ResourceFileUpdateResult.Failure -> tipNotifier.showError(result.error)
                    is ResourceFileUpdateResult.Cancelled -> Unit
                }
            }
        }

        val dataFiles = remember { ResourceFileKind.entries.filterNot { it == ResourceFileKind.XrayCore } }
        val readyCount = dataFiles.count { status.statusOf(it).exists }
        val selectedSourceIndex = appState.resourceFileSource.takeIf { it in sourceOptions.indices } ?: 0
        val selectedSourceName = sourceOptions.getOrElse(selectedSourceIndex) { "Loyalsoldier" }
        val busy = updateQueueState.isBusy
        val listState = rememberLazyListState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 12.dp,
                    start = 20.dp,
                    end = 20.dp,
                    bottom = padding.calculateBottomPadding() + 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BackNavigationIcon(onClick = { navigator.pop() })
                            Column {
                                Text(
                                    text = "Geo & Rules",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = "Auto-fallback: jsDelivr CDN mirrors",
                                    style = VlessMonoStyle.copy(fontSize = 10.5.sp),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val badgeColor = if (readyCount == dataFiles.size) colors.connectedEmerald else colors.latencyAmber
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(badgeColor.copy(alpha = 0.14f))
                                    .border(0.8.dp, badgeColor.copy(alpha = 0.30f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "$readyCount/${dataFiles.size}",
                                    style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = badgeColor,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainerHigh)
                                    .border(0.8.dp, colors.glassBorder, CircleShape)
                                    .tactileClickable {
                                        customResourceFileNameState.clearText()
                                        customResourceFileUrlState.clearText()
                                        showCustomResourceFileDialog.value = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                                    contentDescription = stringResource(R.string.settings_resource_files_add_custom),
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Source & Auto-Update Control Card
                item(key = "source_card") {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        containerColor = colors.surfaceContainer,
                        glassAlpha = 0.92f,
                        batterySaverEnabled = true,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .clickable { showSourceSheet = true }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "RULE SOURCE",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                        color = colors.outline,
                                    )
                                    Text(
                                        text = selectedSourceName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "Change",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Auto-Update Rules",
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                        color = colors.onSurface,
                                    )
                                    Text(
                                        text = if (appState.enableResourceAutoUpdate) {
                                            "Every ${appState.resourceAutoUpdateInterval}h (tap to change)"
                                        } else {
                                            "Schedule periodic background refresh"
                                        },
                                        style = VlessMonoStyle.copy(fontSize = 11.sp),
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.clickable(enabled = appState.enableResourceAutoUpdate) {
                                            intervalDraftState.setTextAndPlaceCursorAtEnd(appState.resourceAutoUpdateInterval)
                                            showIntervalDialog = true
                                        },
                                    )
                                }
                                Switch(
                                    checked = appState.enableResourceAutoUpdate,
                                    onCheckedChange = { enabled ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateAppState { it.copy(enableResourceAutoUpdate = enabled) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.background,
                                        checkedTrackColor = colors.onSurface,
                                        uncheckedThumbColor = colors.onSurfaceVariant,
                                        uncheckedTrackColor = colors.surfaceContainerHigh,
                                    ),
                                )
                            }

                            AnimatedVisibility(visible = busy) {
                                val pct = updateQueueState.progressPercent
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val label = when (val target = updateQueueState.activeTarget) {
                                        is ResourceFileUpdateTarget.BuiltIn -> target.kind.displayName
                                        is ResourceFileUpdateTarget.Custom -> {
                                            appState.customResourceFiles.firstOrNull { it.id == target.id }?.name ?: "Custom file"
                                        }
                                        null -> "Preparing download..."
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Downloading $label",
                                            style = VlessMonoStyle.copy(fontSize = 11.sp),
                                            color = colors.latencyAmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = pct?.let { "$it%" } ?: "…",
                                            style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                            color = colors.onSurface,
                                        )
                                    }
                                    if (pct != null) {
                                        LinearProgressIndicator(
                                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                                            color = colors.onSurface,
                                            trackColor = colors.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(50)),
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            color = colors.onSurface,
                                            trackColor = colors.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(50)),
                                        )
                                    }
                                }
                            }

                            val ctaBg = if (busy) colors.errorRed.copy(alpha = 0.16f) else colors.onSurface
                            val ctaFg = if (busy) colors.errorRed else colors.background
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ctaBg)
                                    .tactileClickable(enabled = busy || !resourceActionRunning) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (busy) {
                                            resourceFileUpdateCoordinator.cancelAll()
                                        } else {
                                            updateAllFiles()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (busy) "Cancel Download" else "Update All Rule Files",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = ctaFg,
                                )
                            }
                        }
                    }
                }

                // Rule Databases Header
                item(key = "section_rules") {
                    Text(
                        text = "RULE DATABASES",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                        color = colors.outline,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }

                items(dataFiles, key = { it.fileName }) { kind ->
                    val target = ResourceFileUpdateTarget.BuiltIn(kind)
                    val displayState = updateQueueState.displayStateOf(target)
                    val progress = if (updateQueueState.activeTarget == target) updateQueueState.progressPercent else null
                    val errText = updateQueueState.lastErrors[target]
                    AmoledResourceCard(
                        title = kind.displayName,
                        subtitle = kind.friendlyDescription(),
                        status = status.statusOf(kind),
                        displayState = displayState,
                        progressPercent = progress,
                        errorMessage = errText,
                        actionsEnabled = !resourceActionRunning,
                        onUpdate = { updateResourceFile(kind) },
                        onReplace = {
                            runResourceFileAction(
                                action = { resourceFileUseCase.replace(kind, appState.customResourceFiles) },
                                successMessage = replacedMessage.formatTemplate("name" to kind.displayName),
                            )
                        },
                        onRestore = {
                            runResourceFileAction(
                                action = { resourceFileUseCase.restoreBundled(kind, appState.customResourceFiles) },
                                successMessage = restoredMessage.formatTemplate("name" to kind.displayName),
                            )
                        },
                    )
                }

                // Custom Rule Files
                if (appState.customResourceFiles.isNotEmpty()) {
                    item(key = "section_custom") {
                        Text(
                            text = "CUSTOM RULE FILES",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                            color = colors.outline,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                        )
                    }
                    items(appState.customResourceFiles, key = { "custom_${it.id}" }) { customFile ->
                        val target = ResourceFileUpdateTarget.Custom(customFile.id)
                        val customStatus = status.statusOf(customFile)
                        AmoledResourceCard(
                            title = customFile.name,
                            subtitle = customFile.url.ifBlank { "Imported local file" },
                            status = customStatus.status,
                            displayState = updateQueueState.displayStateOf(target),
                            progressPercent = if (updateQueueState.activeTarget == target) updateQueueState.progressPercent else null,
                            errorMessage = updateQueueState.lastErrors[target],
                            actionsEnabled = !resourceActionRunning,
                            onUpdate = if (customFile.url.isNotBlank()) ({ updateCustomResourceFile(customFile) }) else null,
                            onReplace = {
                                runResourceFileAction(
                                    action = { resourceFileUseCase.replaceCustom(customFile, appState.customResourceFiles) },
                                    successMessage = replacedMessage.formatTemplate("name" to customFile.name),
                                )
                            },
                            onEdit = {
                                editCustomResourceFileNameState.setTextAndPlaceCursorAtEnd(customFile.name)
                                editCustomResourceFileUrlState.setTextAndPlaceCursorAtEnd(customFile.url)
                                editingCustomResourceFile = customFile
                            },
                            onDelete = { requestDelete(customFile) },
                        )
                    }
                }

                // Core Engine Binary
                item(key = "section_core") {
                    Text(
                        text = "CORE ENGINE (ROOT)",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                        color = colors.outline,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }
                item(key = "xray_core") {
                    val coreKind = ResourceFileKind.XrayCore
                    AmoledResourceCard(
                        title = coreKind.displayName,
                        subtitle = if (status.statusOf(coreKind).isBundledCore) {
                            "Bundled arm64-v8a Xray core"
                        } else {
                            "Custom root-managed Xray core"
                        },
                        status = status.statusOf(coreKind),
                        displayState = ResourceFileUpdateDisplayState.Idle,
                        progressPercent = null,
                        errorMessage = null,
                        actionsEnabled = !resourceActionRunning,
                        onReplace = {
                            runResourceFileAction(
                                action = {
                                    resourceFileUseCase.replace(coreKind)?.also {
                                        services.refreshXrayCoreBoot(appState)
                                    }
                                },
                                successMessage = replacedMessage.formatTemplate("name" to coreKind.displayName),
                            )
                        },
                        onRestore = {
                            runResourceFileAction(
                                action = {
                                    services.restoreSharedXrayCore(
                                        state = appState,
                                        onRootStopped = { updateAppState { it.copy(proxyRunning = false) } },
                                    )
                                },
                                successMessage = restoredMessage.formatTemplate("name" to coreKind.displayName),
                            )
                        },
                    )
                }
            }

            // Source picker modal sheet
            if (showSourceSheet) {
                val sheetState = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                )
                ModalBottomSheet(
                    onDismissRequest = { showSourceSheet = false },
                    sheetState = sheetState,
                    containerColor = colors.surfaceContainerLow,
                    contentColor = colors.onSurface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Select Rule Source",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                            color = colors.onSurface,
                        )
                        sourceOptions.forEachIndexed { index, label ->
                            val selected = index == selectedSourceIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) colors.onSurface else colors.surfaceContainer)
                                    .clickable {
                                        showSourceSheet = false
                                        if (index == ResourceFileSourceCustom) {
                                            val cur = appState.resourceFileUpdateSource()
                                            geoIpUrlDraftState.setTextAndPlaceCursorAtEnd(appState.customResourceFileGeoIpUrl.ifBlank { cur.geoIpUrl })
                                            geoSiteUrlDraftState.setTextAndPlaceCursorAtEnd(appState.customResourceFileGeoSiteUrl.ifBlank { cur.geoSiteUrl })
                                            geoIpOnlyCnPrivateUrlDraftState.setTextAndPlaceCursorAtEnd(appState.customResourceFileGeoIpOnlyCnPrivateUrl.ifBlank { cur.geoIpOnlyCnPrivateUrl })
                                            directCidrIpv4UrlDraftState.setTextAndPlaceCursorAtEnd(appState.customResourceFileDirectCidrIpv4Url.ifBlank { cur.directCidrIpv4Url })
                                            directCidrIpv6UrlDraftState.setTextAndPlaceCursorAtEnd(appState.customResourceFileDirectCidrIpv6Url.ifBlank { cur.directCidrIpv6Url })
                                            showCustomSourceDialog = true
                                        } else {
                                            updateAppState { it.copy(resourceFileSource = index.coerceIn(sourceOptions.indices)) }
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                    color = if (selected) colors.background else colors.onSurface,
                                )
                                if (selected) {
                                    Text(
                                        text = "ACTIVE",
                                        style = VlessMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = colors.background,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // Custom source URLs editor
            OverlayDialog(
                show = showCustomSourceDialog,
                title = stringResource(R.string.settings_resource_files_source_custom_title),
                onDismissRequest = { showCustomSourceDialog = false },
                content = {
                    val cur = appState.resourceFileUpdateSource()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        TextField(geoIpUrlDraftState, label = ResourceFileGeoIpName, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
                        TextField(geoSiteUrlDraftState, label = ResourceFileGeoSiteName, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
                        TextField(geoIpOnlyCnPrivateUrlDraftState, label = ResourceFileGeoIpOnlyCnPrivateName, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
                        TextField(directCidrIpv4UrlDraftState, label = ResourceFileDirectCidrIpv4Name, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
                        TextField(directCidrIpv6UrlDraftState, label = ResourceFileDirectCidrIpv6Name, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            TextButton(stringResource(R.string.common_cancel), onClick = { showCustomSourceDialog = false }, modifier = Modifier.weight(1f))
                            TextButton(
                                text = stringResource(R.string.common_save),
                                onClick = {
                                    updateAppState { state ->
                                        state.copy(
                                            resourceFileSource = ResourceFileSourceCustom,
                                            customResourceFileGeoIpUrl = geoIpUrlDraftState.text.toString().trim().ifBlank { cur.geoIpUrl },
                                            customResourceFileGeoSiteUrl = geoSiteUrlDraftState.text.toString().trim().ifBlank { cur.geoSiteUrl },
                                            customResourceFileGeoIpOnlyCnPrivateUrl = geoIpOnlyCnPrivateUrlDraftState.text.toString().trim().ifBlank { cur.geoIpOnlyCnPrivateUrl },
                                            customResourceFileDirectCidrIpv4Url = directCidrIpv4UrlDraftState.text.toString().trim().ifBlank { cur.directCidrIpv4Url },
                                            customResourceFileDirectCidrIpv6Url = directCidrIpv6UrlDraftState.text.toString().trim().ifBlank { cur.directCidrIpv6Url },
                                        )
                                    }
                                    showCustomSourceDialog = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                },
            )

            // Auto-update interval dialog
            val intervalValid = resourceAutoUpdateIntervalMillis(true, intervalDraftState.text.toString()) != null
            OverlayDialog(
                show = showIntervalDialog,
                title = stringResource(R.string.settings_resource_files_auto_update_interval_title),
                onDismissRequest = { showIntervalDialog = false },
                content = {
                    Column {
                        TextField(
                            state = intervalDraftState,
                            label = stringResource(R.string.settings_resource_files_auto_update_interval),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!intervalValid) {
                            Text(
                                text = stringResource(R.string.common_error_update_interval),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.errorRed,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        Row(modifier = Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            TextButton(stringResource(R.string.common_cancel), onClick = { showIntervalDialog = false }, modifier = Modifier.weight(1f))
                            TextButton(
                                text = stringResource(R.string.common_save),
                                enabled = intervalValid,
                                onClick = {
                                    updateAppState { it.copy(resourceAutoUpdateInterval = intervalDraftState.text.toString().trim()) }
                                    showIntervalDialog = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                },
            )

            CustomResourceFileEditorDialog(
                show = showCustomResourceFileDialog.value,
                nameState = customResourceFileNameState,
                urlState = customResourceFileUrlState,
                onDismissRequest = { showCustomResourceFileDialog.value = false },
                onSave = ::addCustomResourceFile,
            )
            CustomResourceFileEditorDialog(
                show = editingCustomResourceFile != null,
                nameState = editCustomResourceFileNameState,
                urlState = editCustomResourceFileUrlState,
                onDismissRequest = { editingCustomResourceFile = null },
                onSave = { name, url ->
                    editingCustomResourceFile?.let { editCustomResourceFile(it, name, url) } ?: false
                },
            )
            pendingCustomResourceFileDeletion?.let { file ->
                DeleteConfirmationDialog(
                    show = true,
                    title = stringResource(R.string.deletion_confirmation_delete_resource_file),
                    onDismissRequest = { pendingCustomResourceFileDeletion = null },
                    onConfirm = {
                        pendingCustomResourceFileDeletion = null
                        deleteCustomResourceFile(file)
                    },
                )
            }
        }
    }
}

@Composable
private fun AmoledResourceCard(
    title: String,
    subtitle: String,
    status: ResourceFileStatus,
    displayState: ResourceFileUpdateDisplayState,
    progressPercent: Int?,
    errorMessage: String?,
    actionsEnabled: Boolean,
    onReplace: () -> Unit,
    onUpdate: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = LocalVlessColors.current
    val idle = displayState == ResourceFileUpdateDisplayState.Idle
    val buttonsEnabled = actionsEnabled && idle

    val dotColor = when {
        displayState != ResourceFileUpdateDisplayState.Idle -> colors.latencyAmber
        !errorMessage.isNullOrBlank() -> colors.errorRed
        status.exists -> colors.connectedEmerald
        else -> colors.errorRed
    }
    val statusText = when (displayState) {
        ResourceFileUpdateDisplayState.Running -> progressPercent?.let { "$it%" } ?: "SYNC"
        ResourceFileUpdateDisplayState.Queued -> "QUEUED"
        ResourceFileUpdateDisplayState.Idle -> when {
            !errorMessage.isNullOrBlank() -> "ERR"
            status.exists -> "READY"
            else -> "MISSING"
        }
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        backdrop = null,
        containerColor = colors.surfaceContainer,
        glassAlpha = 0.92f,
        batterySaverEnabled = true,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(dotColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = statusText,
                        style = VlessMonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = dotColor,
                    )
                }
            }

            if (status.exists) {
                val sizeStr = status.sizeBytes.toReadableBytes(maxUnit = ReadableByteUnit.MiB)
                val timeStr = if (status.isBundledCore) "Bundled" else status.updatedAtMillis.toReadableDateTimeOrDash()
                Text(
                    text = "$sizeStr · $timeStr",
                    style = VlessMonoStyle.copy(fontSize = 11.sp),
                    color = colors.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (displayState == ResourceFileUpdateDisplayState.Running) {
                if (progressPercent != null) {
                    LinearProgressIndicator(
                        progress = { (progressPercent / 100f).coerceIn(0f, 1f) },
                        color = colors.latencyAmber,
                        trackColor = colors.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                } else {
                    LinearProgressIndicator(
                        color = colors.latencyAmber,
                        trackColor = colors.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                }
            }

            if (!errorMessage.isNullOrBlank() && idle) {
                Text(
                    text = errorMessage,
                    style = VlessMonoStyle.copy(fontSize = 10.5.sp),
                    color = colors.errorRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onUpdate != null) {
                    if (displayState == ResourceFileUpdateDisplayState.Running) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = colors.latencyAmber,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        AmoledActionChip(
                            symbol = MiuixIcons.Symbol.Refresh,
                            label = "Update",
                            enabled = actionsEnabled && idle,
                            primary = true,
                            onClick = onUpdate,
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                AmoledIconAction(MiuixIcons.Symbol.Replace, "Replace", buttonsEnabled, colors.onSurface, onReplace)
                if (onRestore != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AmoledIconAction(MiuixIcons.Symbol.Reset, "Restore", buttonsEnabled, colors.onSurface, onRestore)
                }
                if (onEdit != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AmoledIconAction(MiuixIcons.Symbol.Edit, "Edit", buttonsEnabled, colors.onSurface, onEdit)
                }
                if (onDelete != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AmoledIconAction(MiuixIcons.Symbol.Delete, "Delete", buttonsEnabled, colors.errorRed, onDelete)
                }
            }
        }
    }
}

@Composable
private fun AmoledActionChip(
    symbol: VariableSymbol,
    label: String,
    enabled: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalVlessColors.current
    val bg = if (primary) colors.onSurface else colors.surfaceContainerHigh
    val fg = if (primary) colors.background else colors.onSurface
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) bg else colors.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = label,
            tint = if (enabled) fg else colors.outline,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = if (enabled) fg else colors.outline,
        )
    }
}

@Composable
private fun AmoledIconAction(
    symbol: VariableSymbol,
    contentDescription: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    val colors = LocalVlessColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            tint = if (enabled) tint else colors.outline,
            modifier = Modifier.size(15.dp),
        )
    }
}

private fun ResourceFileKind.friendlyDescription(): String = when (this) {
    ResourceFileKind.GeoIp -> "IP country & private LAN routing rules"
    ResourceFileKind.GeoSite -> "Domain categories, ads & regional bypass"
    ResourceFileKind.GeoIpOnlyCnPrivate -> "Compact CN + private IP lookup database"
    ResourceFileKind.DirectCidrIpv4 -> "Direct bypass IPv4 CIDR list"
    ResourceFileKind.DirectCidrIpv6 -> "Direct bypass IPv6 CIDR list"
    ResourceFileKind.XrayCore -> "Xray-core routing binary"
}

private fun ResourceFilesStatus.statusOf(customFile: CustomResourceFileState): CustomResourceFileStatus {
    return customResourceFiles.firstOrNull { it.file.id == customFile.id }
        ?: CustomResourceFileStatus(file = customFile)
}
