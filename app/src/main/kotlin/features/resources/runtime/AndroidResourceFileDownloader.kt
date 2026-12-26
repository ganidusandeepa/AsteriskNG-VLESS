// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.resources.runtime

import engine.network.NetworkDefaults
import engine.network.ProxyCredentials
import engine.network.toSocksProxy
import engine.network.withProxyAuthenticator
import features.resources.ResourceFileUpdateOptions
import features.resources.resourceFileMirrorUrls
import features.resources.resolveResourceProxy
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.delay
import features.resources.runtime.writeResourceAtomically as writeAtomically

internal class HttpStatusException(val code: Int) : IOException("HTTP $code")

internal fun isRetryableHttpCode(code: Int): Boolean {
    return code in setOf(403, 408, 429) || code in 500..599
}

internal fun looksLikeHtmlErrorPayload(firstBytes: ByteArray, length: Int, targetFileName: String): Boolean {
    if (!targetFileName.endsWith(".dat", ignoreCase = true)) return false
    if (length <= 0) return true
    val prefix = String(firstBytes, 0, minOf(length, 128), Charsets.UTF_8).trimStart().lowercase()
    return prefix.startsWith("<!doctype html") ||
        prefix.startsWith("<html") ||
        prefix.startsWith("<?xml")
}

internal class AndroidResourceFileDownloader {
    suspend fun download(
        url: String,
        target: File,
        options: ResourceFileUpdateOptions,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ) {
        val candidateUrls = (listOf(url.trim()) + resourceFileMirrorUrls(url))
            .filter { it.isNotBlank() }
            .distinct()
        val resolvedProxy = if (options.useRunningProxy) options.resolveResourceProxy() else null
        val proxyAttempts: List<ProxyCredentials?> = if (resolvedProxy != null) {
            listOf(resolvedProxy, null)
        } else {
            listOf(null)
        }

        var lastError: Throwable? = null
        for (candidateUrl in candidateUrls) {
            for (proxy in proxyAttempts) {
                AndroidResourceFileDownloadCancellation.throwIfCancelled()
                var attempt = 0
                while (attempt < MaxRetriesPerRoute) {
                    AndroidResourceFileDownloadCancellation.throwIfCancelled()
                    try {
                        if (proxy != null) {
                            AndroidResourceFileLogger.info(
                                "Resource file update using local proxy ${proxy.host}:${proxy.port}",
                            )
                        }
                        proxy.withProxyAuthenticator {
                            downloadWithRedirects(candidateUrl, target, proxy, onProgress)
                        }
                        return
                    } catch (error: Throwable) {
                        AndroidResourceFileDownloadCancellation.throwIfCancelled()
                        lastError = error
                        val retryable = error is IOException
                        if (!retryable) break
                        attempt += 1
                        if (attempt < MaxRetriesPerRoute) {
                            delay(RetryBackoffMs * attempt)
                        }
                    }
                }
            }
        }
        throw (lastError ?: IOException("Download failed"))
    }

    private fun downloadWithRedirects(
        url: String,
        target: File,
        proxy: ProxyCredentials?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        var currentUrl = url
        repeat(MaxRedirects) {
            val connection = URI.create(currentUrl).toUrlConnection(proxy)
            try {
                AndroidResourceFileDownloadCancellation.track(connection)
                AndroidResourceFileDownloadCancellation.throwIfCancelled()
                val code = connection.responseCode
                AndroidResourceFileDownloadCancellation.throwIfCancelled()
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IOException("Redirect location missing")
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    return@repeat
                }
                if (code !in 200..299) {
                    if (isRetryableHttpCode(code)) {
                        throw HttpStatusException(code)
                    }
                    error("HTTP $code")
                }
                val totalBytes = connection.contentLengthLong
                connection.inputStream.use { input ->
                    writeAtomically(target) { output ->
                        input.copyToWithProgress(output, target.name, totalBytes, onProgress)
                    }
                }
                return
            } finally {
                AndroidResourceFileDownloadCancellation.untrack(connection)
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }
}

private fun URI.toUrlConnection(proxy: ProxyCredentials?): HttpURLConnection {
    val url = toURL()
    val connection = if (proxy == null) {
        url.openConnection()
    } else {
        url.openConnection(proxy.toSocksProxy())
    }
    return (connection as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 45_000
        instanceFollowRedirects = false
        requestMethod = "GET"
        setRequestProperty("User-Agent", BrowserCompatUserAgent)
        setRequestProperty("Accept", "*/*")
        setRequestProperty("Accept-Encoding", "identity")
    }
}

private const val BrowserCompatUserAgent =
    "${NetworkDefaults.PROJECT_HTTP_USER_AGENT} (Android)"
private const val MaxRedirects = 8
private const val MaxRetriesPerRoute = 2
private const val RetryBackoffMs = 700L
private const val MinDatFileSizeBytes = 1024L

internal fun overallProgress(
    fileIndex: Int,
    fileCount: Int,
    downloadedBytes: Long,
    totalBytes: Long,
): Int? {
    if (totalBytes <= 0L || fileCount <= 0) return null
    val completedFiles = fileIndex.coerceAtLeast(0).toDouble()
    val currentFileProgress = (downloadedBytes.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0)
    return (((completedFiles + currentFileProgress) / fileCount.toDouble()) * 100).toInt().coerceIn(0, 100)
}

private fun java.io.InputStream.copyToWithProgress(
    output: java.io.OutputStream,
    targetFileName: String,
    totalBytes: Long,
    onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var downloadedBytes = 0L
    var checkedHeader = false
    onProgress(downloadedBytes, totalBytes)
    while (true) {
        AndroidResourceFileDownloadCancellation.throwIfCancelled()
        val bytesRead = read(buffer)
        if (bytesRead < 0) break
        if (!checkedHeader) {
            checkedHeader = true
            if (looksLikeHtmlErrorPayload(buffer, bytesRead, targetFileName)) {
                throw IOException("Received HTML page instead of $targetFileName")
            }
        }
        AndroidResourceFileDownloadCancellation.throwIfCancelled()
        output.write(buffer, 0, bytesRead)
        downloadedBytes += bytesRead
        onProgress(downloadedBytes, totalBytes)
    }
    if (targetFileName.endsWith(".dat", ignoreCase = true) && downloadedBytes < MinDatFileSizeBytes) {
        throw IOException("$targetFileName too small ($downloadedBytes bytes)")
    }
}
