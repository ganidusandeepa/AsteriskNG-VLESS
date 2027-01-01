// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal const val DefaultUpdateManifestUrl =
    "https://raw.githubusercontent.com/ganidusandeepa/AsteriskNG-VLESS/apk/version.json"
internal const val DefaultFallbackApkBrowserUrl =
    "https://github.com/ganidusandeepa/AsteriskNG-VLESS/raw/apk/AsteriskNG-arm64-v8a-release.apk"

internal data class UpdateManifest(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val changelog: String,
    val publishedAt: String = "",
)

internal sealed interface UpdateCheckResult {
    data class Available(val manifest: UpdateManifest) : UpdateCheckResult
    data class UpToDate(val manifest: UpdateManifest) : UpdateCheckResult
    data class NeedsAuthOrBrowser(val message: String, val browserUrl: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

internal sealed interface UpdateInstallResult {
    data object LaunchedInstaller : UpdateInstallResult
    data object InstalledViaRoot : UpdateInstallResult
    data object NeedsInstallPermission : UpdateInstallResult
    data class Failed(val message: String) : UpdateInstallResult
}

internal data class UpdateDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

private val UpdaterJson = Json { ignoreUnknownKeys = true }

internal fun parseUpdateManifest(rawJson: String): Result<UpdateManifest> = runCatching {
    val root = UpdaterJson.parseToJsonElement(rawJson).jsonObject
    // Support both our compact version.json manifest and standard GitHub Releases API payloads.
    val versionName = root["versionName"]?.jsonPrimitive?.contentOrNull?.trim()
        ?: root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim()?.removePrefix("v")
        ?: error("Missing versionName in update manifest")
    val versionCode = root["versionCode"]?.jsonPrimitive?.intOrNull ?: 0
    val changelog = root["changelog"]?.jsonPrimitive?.contentOrNull?.trim()
        ?: root["body"]?.jsonPrimitive?.contentOrNull?.trim()
        .orEmpty()
    val publishedAt = root["publishedAt"]?.jsonPrimitive?.contentOrNull?.trim()
        ?: root["published_at"]?.jsonPrimitive?.contentOrNull?.trim()
        .orEmpty()

    var apkUrl = root["apkUrl"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    var sha256 = root["sha256"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase().orEmpty()
    var sizeBytes = root["sizeBytes"]?.jsonPrimitive?.longOrNull ?: 0L

    if (apkUrl.isEmpty()) {
        val assets = root["assets"] as? JsonArray
        val arm64Asset = assets
            ?.mapNotNull { it as? JsonObject }
            ?.firstOrNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                name.endsWith(".apk", ignoreCase = true) && name.contains("arm64", ignoreCase = true)
            }
            ?: assets?.mapNotNull { it as? JsonObject }?.firstOrNull { asset ->
                asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty().endsWith(".apk", ignoreCase = true)
            }
        if (arm64Asset != null) {
            apkUrl = arm64Asset["browser_download_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            sizeBytes = arm64Asset["size"]?.jsonPrimitive?.longOrNull ?: sizeBytes
            val digest = arm64Asset["digest"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (digest.startsWith("sha256:", ignoreCase = true)) {
                sha256 = digest.substringAfter(':').lowercase()
            }
        }
    }

    require(apkUrl.startsWith("https://") || apkUrl.startsWith("http://")) {
        "Update manifest does not contain a valid APK download URL"
    }

    UpdateManifest(
        versionName = versionName,
        versionCode = versionCode,
        apkUrl = apkUrl,
        sha256 = sha256,
        sizeBytes = sizeBytes.coerceAtLeast(0L),
        changelog = changelog,
        publishedAt = publishedAt,
    )
}

internal fun isUpdateAvailable(
    currentVersionName: String,
    currentVersionCode: Int,
    manifest: UpdateManifest,
): Boolean {
    if (manifest.versionCode > 0 && currentVersionCode > 0 && manifest.versionCode != currentVersionCode) {
        return manifest.versionCode > currentVersionCode
    }
    return compareSemver(manifest.versionName, currentVersionName) > 0
}

private fun compareSemver(candidate: String, current: String): Int {
    val cParts = extractVersionParts(candidate)
    val kParts = extractVersionParts(current)
    val maxLen = maxOf(cParts.size, kParts.size)
    for (i in 0 until maxLen) {
        val c = cParts.getOrElse(i) { 0 }
        val k = kParts.getOrElse(i) { 0 }
        if (c != k) return c.compareTo(k)
    }
    return candidate.trim().compareTo(current.trim(), ignoreCase = true).takeIf {
        extractVersionParts(candidate) == extractVersionParts(current) && candidate.trim() != current.trim()
    } ?: 0
}

private fun extractVersionParts(version: String): List<Int> {
    val core = version.trim().removePrefix("v").removePrefix("V").substringBefore('-')
    return core.split('.').mapNotNull { it.toIntOrNull() }
}

internal fun verifyFileSha256(file: File, expectedHex: String): Boolean {
    val normalizedExpected = expectedHex.trim().lowercase()
    if (normalizedExpected.isEmpty()) return true
    if (!file.isFile) return false
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            digest.update(buf, 0, read)
        }
    }
    val actual = digest.digest().joinToString("") { "%02x".format(it) }
    return actual.equals(normalizedExpected, ignoreCase = true)
}

internal fun formatBytesCompact(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> "%.2f MB".format(mb)
        kb >= 1.0 -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}

internal object AppUpdaterStore {
    private const val PrefsName = "asterisk_updater_prefs"
    private const val KeyManifestUrl = "manifest_url"
    private const val KeyGithubToken = "github_read_token"
    private const val KeyRootSilentInstall = "root_silent_install"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)

    fun getManifestUrl(context: Context): String =
        prefs(context).getString(KeyManifestUrl, null)?.trim()?.ifBlank { null } ?: DefaultUpdateManifestUrl

    fun setManifestUrl(context: Context, url: String) {
        val cleaned = url.trim().ifBlank { DefaultUpdateManifestUrl }
        prefs(context).edit().putString(KeyManifestUrl, cleaned).apply()
    }

    fun getGithubToken(context: Context): String =
        prefs(context).getString(KeyGithubToken, "").orEmpty()

    fun setGithubToken(context: Context, token: String) {
        prefs(context).edit().putString(KeyGithubToken, token.trim()).apply()
    }

    fun getRootSilentInstall(context: Context): Boolean =
        prefs(context).getBoolean(KeyRootSilentInstall, true)

    fun setRootSilentInstall(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KeyRootSilentInstall, enabled).apply()
    }
}

internal object AppUpdater {
    suspend fun checkForUpdate(
        manifestUrl: String,
        githubToken: String,
        currentVersionName: String,
        currentVersionCode: Int,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val urlText = manifestUrl.trim().ifBlank { DefaultUpdateManifestUrl }
        val conn = runCatching { URL(urlText).openConnection() as HttpURLConnection }
            .getOrElse { return@withContext UpdateCheckResult.Error(it.message ?: "Invalid update URL") }
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 10_000
            conn.readTimeout = 12_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("Accept", "application/json, application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "AsteriskNG-VLESS-Updater")
            val token = githubToken.trim()
            if (token.isNotEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED ||
                code == HttpURLConnection.HTTP_FORBIDDEN ||
                (code == HttpURLConnection.HTTP_NOT_FOUND && urlText.contains("github", ignoreCase = true))
            ) {
                return@withContext UpdateCheckResult.NeedsAuthOrBrowser(
                    message = "Repository is private (HTTP $code). Add a GitHub Read token below or download directly in your browser.",
                    browserUrl = DefaultFallbackApkBrowserUrl,
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("Update server returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val manifest = parseUpdateManifest(body).getOrElse { err ->
                return@withContext UpdateCheckResult.Error(err.message ?: "Failed to parse update manifest")
            }
            if (isUpdateAvailable(currentVersionName, currentVersionCode, manifest)) {
                UpdateCheckResult.Available(manifest)
            } else {
                UpdateCheckResult.UpToDate(manifest)
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.message ?: t.javaClass.simpleName)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        manifest: UpdateManifest,
        githubToken: String,
        onProgress: (UpdateDownloadProgress) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(updatesDir, "asteriskng-update.apk")
        val tmp = File(updatesDir, "asteriskng-update.apk.part")
        if (tmp.exists()) tmp.delete()

        val conn = runCatching { URL(manifest.apkUrl).openConnection() as HttpURLConnection }
            .getOrElse { return@withContext Result.failure(it) }
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "AsteriskNG-VLESS-Updater")
            val token = githubToken.trim()
            if (token.isNotEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
            }
            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: manifest.sizeBytes
            var downloaded = 0L
            val startedAt = System.nanoTime()
            var lastEmitNs = 0L

            conn.inputStream.buffered().use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.nanoTime()
                        if (now - lastEmitNs >= 100_000_000L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmitNs = now
                            val elapsedSec = ((now - startedAt) / 1_000_000_000.0).coerceAtLeast(0.05)
                            onProgress(
                                UpdateDownloadProgress(
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    speedBytesPerSec = (downloaded / elapsedSec).toLong(),
                                ),
                            )
                        }
                    }
                }
            }

            if (manifest.sha256.isNotBlank() && !verifyFileSha256(tmp, manifest.sha256)) {
                tmp.delete()
                return@withContext Result.failure(SecurityException("SHA-256 checksum mismatch — download discarded"))
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            Result.success(target)
        } catch (t: Throwable) {
            tmp.delete()
            Result.failure(t)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun installApk(
        context: Context,
        apkFile: File,
        preferRootSilent: Boolean,
    ): UpdateInstallResult = withContext(Dispatchers.IO) {
        if (!apkFile.isFile) {
            return@withContext UpdateInstallResult.Failed("Downloaded APK file is missing")
        }
        if (preferRootSilent) {
            val rootAvailable = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
            if (rootAvailable) {
                val safePath = apkFile.absolutePath.replace("'", "'\"'\"'")
                val size = apkFile.length()
                val res = runCatching {
                    Shell.cmd("cat '$safePath' | pm install -r -S $size").exec()
                }.getOrNull()
                if (res != null && res.isSuccess) {
                    return@withContext UpdateInstallResult.InstalledViaRoot
                }
            }
        }
        withContext(Dispatchers.Main) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(settingsIntent) }
                return@withContext UpdateInstallResult.NeedsInstallPermission
            }
            runCatching {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile,
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(installIntent)
                UpdateInstallResult.LaunchedInstaller
            }.getOrElse { err ->
                UpdateInstallResult.Failed(err.message ?: "Unable to launch package installer")
            }
        }
    }
}
