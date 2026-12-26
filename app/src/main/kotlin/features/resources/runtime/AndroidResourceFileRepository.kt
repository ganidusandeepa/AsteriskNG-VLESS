// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.resources.runtime

import android.content.Context
import android.net.Uri
import app.CustomResourceFileState
import app.R
import app.ResourceFileKind
import app.ResourceFileUpdateSource
import app.ResourceFilesStatus
import app.modes.isRootRunMode
import engine.root.publication.RootCoreRemovalCommand
import features.resources.ResourceFileUpdateOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import system.AndroidRootShellGateway
import system.RootShellGateway
import system.ShellExecOptions

internal class AndroidResourceFileRepository(
    context: Context,
    private val currentRunMode: () -> Int,
    private val rootShell: RootShellGateway = AndroidRootShellGateway(),
) {
    private val appContext = context.applicationContext
    private val store = AndroidResourceFileStore(appContext)
    private val downloader = AndroidResourceFileDownloader()

    suspend fun status(customResourceFiles: List<CustomResourceFileState> = emptyList()): ResourceFilesStatus =
        withContext(Dispatchers.IO) {
            store.status(customResourceFiles)
        }

    suspend fun hasCustomXrayCore(): Boolean = withContext(Dispatchers.IO) {
        store.hasCustomXrayCore()
    }

    private suspend fun removeCustomXrayCore() {
        val target = store.file(ResourceFileKind.XrayCore)
        sharedCoreReplacementCoordinator.execute(
            targetOwnerUid = target::coreBinaryOwnerUidOrNull,
            rootModeActive = { currentRunMode().isRootRunMode() },
            candidateFactory = { },
            installInitial = {},
            replaceAppOwned = { check(target.delete()) { "Failed to remove the custom Xray core" } },
            replaceWithRoot = {
                val result = rootShell.exec(
                    RootCoreRemovalCommand.build(target.absolutePath),
                    ShellExecOptions(logFailure = false),
                )
                check(result.errno == 0) { result.stderr.ifBlank { "Failed to remove the custom Xray core" } }
            },
            deferRootOwned = { error(appContext.getString(R.string.settings_root_required)) },
        )
    }

    suspend fun synchronizeBundledFilesAfterPackageUpdate(resourceFileSource: Int) {
        withContext(Dispatchers.IO) {
            store.synchronizeBundledFilesAfterPackageUpdate(resourceFileSource)
        }
    }

    suspend fun deleteCustom(
        customFile: CustomResourceFileState,
        customResourceFiles: List<CustomResourceFileState>,
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        store.deleteCustom(customFile)
        store.currentStatus(customResourceFiles)
    }

    suspend fun renameCustom(
        previousFile: CustomResourceFileState,
        customFile: CustomResourceFileState,
        customResourceFiles: List<CustomResourceFileState>,
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        store.renameCustom(previousFile, customFile)
        store.currentStatus(customResourceFiles)
    }

    suspend fun update(
        source: ResourceFileUpdateSource,
        options: ResourceFileUpdateOptions,
        customResourceFiles: List<CustomResourceFileState> = emptyList(),
        onProgress: (features.resources.ResourceFileUpdateTarget, Int?) -> Unit = { _, _ -> },
        onTargetOutcome: (features.resources.ResourceFileUpdateTarget, String?) -> Unit = { _, _ -> },
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        updateTargets(
            downloads = UpdateableResourceFileKinds.map { kind ->
                kind.toDownloadTarget(source)
            } + customResourceFiles.mapNotNull { customFile -> customFile.toDownloadTargetOrNull() },
            options = options,
            customResourceFiles = customResourceFiles,
            onProgress = onProgress,
            onTargetOutcome = onTargetOutcome,
        )
    }

    suspend fun update(
        kind: ResourceFileKind,
        source: ResourceFileUpdateSource,
        options: ResourceFileUpdateOptions,
        customResourceFiles: List<CustomResourceFileState> = emptyList(),
        onProgress: (features.resources.ResourceFileUpdateTarget, Int?) -> Unit = { _, _ -> },
        onTargetOutcome: (features.resources.ResourceFileUpdateTarget, String?) -> Unit = { _, _ -> },
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        updateTargets(
            downloads = listOf(kind.toDownloadTarget(source)),
            options = options,
            customResourceFiles = customResourceFiles,
            onProgress = onProgress,
            onTargetOutcome = onTargetOutcome,
        )
    }

    suspend fun updateCustom(
        customFile: CustomResourceFileState,
        options: ResourceFileUpdateOptions,
        customResourceFiles: List<CustomResourceFileState> = emptyList(),
        onProgress: (features.resources.ResourceFileUpdateTarget, Int?) -> Unit = { _, _ -> },
        onTargetOutcome: (features.resources.ResourceFileUpdateTarget, String?) -> Unit = { _, _ -> },
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        updateTargets(
            downloads = listOfNotNull(customFile.toDownloadTargetOrNull()),
            options = options,
            customResourceFiles = customResourceFiles,
            onProgress = onProgress,
            onTargetOutcome = onTargetOutcome,
        )
    }

    private suspend fun updateTargets(
        downloads: List<ResourceFileDownloadTarget>,
        options: ResourceFileUpdateOptions,
        customResourceFiles: List<CustomResourceFileState>,
        onProgress: (features.resources.ResourceFileUpdateTarget, Int?) -> Unit,
        onTargetOutcome: (features.resources.ResourceFileUpdateTarget, String?) -> Unit,
    ): ResourceFilesStatus {
        if (downloads.isEmpty()) {
            return store.currentStatus(customResourceFiles)
        }
        store.dataDir.mkdirs()
        store.assetsDir.mkdirs()
        AndroidResourceFileDownloadCancellation.begin()
        currentCoroutineContext().ensureActive()
        val notifier = AndroidResourceFileDownloadNotifier(appContext)
        val failures = mutableListOf<Pair<String, String>>()
        var lastFailure: Throwable? = null
        val result = runCatching {
            downloads.forEachIndexed { index, download ->
                try {
                    notifier.showProgress(download.displayName, progress = null, force = true)
                    onProgress(download.target, null)
                    downloader.download(download.url, download.targetFile, options) { downloadedBytes, totalBytes ->
                        val singlePct = if (totalBytes > 0L) {
                            ((downloadedBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                        } else {
                            null
                        }
                        onProgress(download.target, singlePct)
                        notifier.showProgress(
                            fileName = download.displayName,
                            progress = overallProgress(
                                fileIndex = index,
                                fileCount = downloads.size,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                            ),
                        )
                    }
                    download.applyPermissions()
                    onTargetOutcome(download.target, null)
                } catch (error: Throwable) {
                    if (error is AndroidResourceFileDownloadCancelledException) throw error
                    val reason = error.message?.take(80)?.ifBlank { null } ?: error::class.simpleName.orEmpty()
                    onTargetOutcome(download.target, reason)
                    failures += download.displayName to reason
                    lastFailure = error
                }
            }
            if (failures.isNotEmpty()) {
                val summary = if (failures.size == 1) {
                    "${failures[0].first}: ${failures[0].second}"
                } else {
                    val names = failures.joinToString(", ") { it.first }
                    "${failures.size}/${downloads.size} failed ($names)"
                }
                throw ResourceFileDownloadBatchException(summary, lastFailure)
            }
            store.currentStatus(customResourceFiles)
        }
        result.onSuccess {
            val _ = runCatching { notifier.dismiss() }
        }.onFailure { error ->
            if (error is AndroidResourceFileDownloadCancelledException) {
                AndroidResourceFileLogger.info("Resource file update cancelled")
                val _ = runCatching { notifier.dismiss() }
            } else {
                AndroidResourceFileLogger.error("Failed to update resource files", error)
                val _ = runCatching { notifier.showFailed(error.message ?: error::class.simpleName.orEmpty()) }
            }
        }
        return result.getOrElse { error ->
            if (error is AndroidResourceFileDownloadCancelledException) {
                throw AndroidResourceFileDownloadCancelledException(
                    appContext.getString(R.string.resource_file_download_notification_cancelled),
                )
            }
            throw error
        }
    }

    private fun CustomResourceFileState.toDownloadTargetOrNull(): ResourceFileDownloadTarget? {
        val target = store.file(this)
        if (ResourceFileKind.entries.any { kind -> kind.fileName == target.name }) return null
        val updateUrl = url.trim()
        if (updateUrl.isBlank()) return null
        return ResourceFileDownloadTarget(
            target = features.resources.ResourceFileUpdateTarget.Custom(id),
            displayName = name,
            url = updateUrl,
            targetFile = target,
        )
    }

    private fun ResourceFileKind.toDownloadTarget(source: ResourceFileUpdateSource): ResourceFileDownloadTarget {
        val updateUrl = when (this) {
            ResourceFileKind.GeoIp -> source.geoIpUrl
            ResourceFileKind.GeoSite -> source.geoSiteUrl
            ResourceFileKind.GeoIpOnlyCnPrivate -> source.geoIpOnlyCnPrivateUrl
            ResourceFileKind.DirectCidrIpv4 -> source.directCidrIpv4Url
            ResourceFileKind.DirectCidrIpv6 -> source.directCidrIpv6Url
            ResourceFileKind.XrayCore -> error("${ResourceFileKind.XrayCore.displayName} cannot be updated from URL")
        }
        return ResourceFileDownloadTarget(
            target = features.resources.ResourceFileUpdateTarget.BuiltIn(this),
            displayName = displayName,
            url = updateUrl,
            targetFile = store.file(this),
            applyPermissions = { store.applyPermissions(this) },
        )
    }

    suspend fun replaceCustom(
        customFile: CustomResourceFileState,
        uri: Uri,
        customResourceFiles: List<CustomResourceFileState> = emptyList(),
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        store.replaceCustom(customFile, uri)
        store.currentStatus(customResourceFiles)
    }

    suspend fun replace(
        kind: ResourceFileKind,
        uri: Uri,
        customResourceFiles: List<CustomResourceFileState> = emptyList(),
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        if (kind == ResourceFileKind.XrayCore) {
            installOrPublishCoreCandidate { store.stageXrayCoreCandidate(uri) }
        } else {
            store.replace(kind, uri)
        }
        store.currentStatus(customResourceFiles)
    }

    suspend fun restoreBundled(
        kind: ResourceFileKind,
        customResourceFiles: List<CustomResourceFileState> = emptyList(),
    ): ResourceFilesStatus = withContext(Dispatchers.IO) {
        if (kind == ResourceFileKind.XrayCore) {
            removeCustomXrayCore()
        } else {
            store.restoreBundled(kind)
        }
        store.currentStatus(customResourceFiles)
    }

    private suspend fun installOrPublishCoreCandidate(
        candidateFactory: () -> java.io.File,
    ) {
        executeCoreCandidateInstall(candidateFactory) {
            error(appContext.getString(R.string.settings_root_required))
        }
    }

    private suspend fun executeCoreCandidateInstall(
        candidateFactory: () -> java.io.File,
        deferRootOwned: suspend () -> Unit,
    ) {
        val target = store.file(ResourceFileKind.XrayCore)
        sharedCoreReplacementCoordinator.execute(
            targetOwnerUid = target::coreBinaryOwnerUidOrNull,
            rootModeActive = { currentRunMode().isRootRunMode() },
            candidateFactory = candidateFactory,
            installInitial = { candidate -> installInitialCoreCandidate(candidate) },
            replaceAppOwned = { candidate -> replaceAppOwnedCoreCandidate(candidate) },
            replaceWithRoot = { candidate -> replaceCoreCandidateWithRoot(candidate) },
            deferRootOwned = deferRootOwned,
        )
    }

    private fun installInitialCoreCandidate(
        candidate: java.io.File,
    ) {
        try {
            val installed = store.installInitialXrayCoreCandidate(candidate)
            require(installed || store.file(ResourceFileKind.XrayCore).isFile) {
                "Failed to install the initial Xray core"
            }
        } finally {
            candidate.delete()
        }
    }

    private fun replaceAppOwnedCoreCandidate(candidate: java.io.File) {
        try {
            store.replaceXrayCoreCandidate(candidate)
        } finally {
            candidate.delete()
        }
    }

    private suspend fun replaceCoreCandidateWithRoot(
        candidate: java.io.File,
    ) {
        try {
            val target = store.file(ResourceFileKind.XrayCore)
            val removal = rootShell.exec(
                RootCoreRemovalCommand.build(target.absolutePath),
                ShellExecOptions(logFailure = false),
            )
            if (removal.errno != 0) {
                error(removal.stderr.ifBlank { "Failed to remove the existing Xray core" })
            }
            store.replaceXrayCoreCandidate(candidate)
        } finally {
            candidate.delete()
        }
    }
}

private data class ResourceFileDownloadTarget(
    val target: features.resources.ResourceFileUpdateTarget,
    val displayName: String,
    val url: String,
    val targetFile: java.io.File,
    val applyPermissions: () -> Unit = {},
)

private val UpdateableResourceFileKinds = listOf(
    ResourceFileKind.GeoIp,
    ResourceFileKind.GeoSite,
    ResourceFileKind.GeoIpOnlyCnPrivate,
    ResourceFileKind.DirectCidrIpv4,
    ResourceFileKind.DirectCidrIpv6,
)

private class ResourceFileDownloadBatchException(
    message: String,
    cause: Throwable?,
) : RuntimeException(message, cause)
