package com.example.pocketplayer

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "AppUpdater"

internal data class UpdateManifest(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: URL,
    val sizeBytes: Long,
    val sha256: String,
    val mandatory: Boolean,
    val changelog: String
)

internal enum class UpdateDownloadResult {
    SUCCESS,
    PENDING,
    NOT_FOUND,
    FAILED,
    CANCELLED,
    TIMEOUT,
    INVALID_SIZE,
    INVALID_CHECKSUM,
    INVALID_PACKAGE,
    INVALID_VERSION
}

internal enum class DownloadState { RUNNING, SUCCESSFUL, FAILED, CANCELLED }

internal const val INVALID_DOWNLOAD_ID = -1L
internal const val DOWNLOAD_TIMEOUT_MS = 30L * 60L * 1000L

private const val APK_BUFFER_BYTES = 64 * 1024
private const val MIB = 1024.0 * 1024

internal fun tempFileName(versionCode: Long) = ".${apkFileName(versionCode)}.download"
internal fun apkFileName(versionCode: Long) = "pocketplayer-$versionCode.apk"

internal data class UpdateProgress(
    val bytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val verifying: Boolean = false
) {
    val fraction: Float get() = if (totalBytes > 0) (bytes.toDouble() / totalBytes).coerceIn(0.0, 1.0).toFloat() else 0f
    val percent: Int get() = if (totalBytes > 0) (bytes.toDouble() / totalBytes * 100).toInt().coerceIn(0, 100) else 0
}

internal fun shouldEmitProgress(elapsedMs: Long, previousPercent: Int, percent: Int) =
    elapsedMs >= 150 || previousPercent != percent

internal fun formatProgressText(progress: UpdateProgress): String = buildString {
    if (progress.totalBytes > 0) {
        append(String.format(Locale.ROOT, "%d%% · %.1f / %.1f MiB", progress.percent, progress.bytes / MIB, progress.totalBytes / MIB))
    } else {
        append(String.format(Locale.ROOT, "%.1f MiB downloaded", progress.bytes / MIB))
    }
    if (progress.bytesPerSecond > 0) append(String.format(Locale.ROOT, " · %.1f MiB/s", progress.bytesPerSecond / MIB))
}

private fun MessageDigest.hexDigest() = digest().joinToString("") { "%02x".format(it) }

internal object UpdateApkValidation {
    fun accepts(manifestVersion: Long, apkVersion: Long, expectedSize: Long, actualSize: Long, apkPackage: String, appPackage: String): Boolean =
        manifestVersion > 0L && apkVersion == manifestVersion && expectedSize > 0L && actualSize == expectedSize && apkPackage == appPackage

    fun checksumMatches(expected: String, actual: String): Boolean =
        expected.matches(Regex("[0-9a-fA-F]{64}")) && expected.equals(actual, ignoreCase = true)

    fun matchesDownload(receivedId: Long, storedId: Long): Boolean =
        receivedId == storedId && receivedId != INVALID_DOWNLOAD_ID

    fun remainingTimeoutMs(startedAt: Long, now: Long, timeoutMs: Long): Long =
        (timeoutMs - (now - startedAt)).coerceAtLeast(0L)

    fun destinationFile(localUri: String, destination: File): File? {
        val uri = runCatching { java.net.URI(localUri) }.getOrNull() ?: return null
        if (uri.scheme != "file") return null
        val file = runCatching { File(uri).canonicalFile }.getOrNull() ?: return null
        return file.takeIf { it == destination.canonicalFile }
    }

    fun result(state: DownloadState, timedOut: Boolean): UpdateDownloadResult = when {
        timedOut && state == DownloadState.RUNNING -> UpdateDownloadResult.TIMEOUT
        state == DownloadState.RUNNING -> UpdateDownloadResult.PENDING
        state == DownloadState.SUCCESSFUL -> UpdateDownloadResult.SUCCESS
        state == DownloadState.CANCELLED -> UpdateDownloadResult.CANCELLED
        else -> UpdateDownloadResult.FAILED
    }
}

internal class AppUpdateManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("app_update", Context.MODE_PRIVATE)

    fun enqueue(manifest: UpdateManifest, onProgress: (Long, UpdateProgress) -> Unit, isCancelled: () -> Boolean): Long = synchronized(transferLock) {
        if (isCancelled()) throw CancellationException()
        AppUpdaterMetadata.validateManifest(manifest.versionCode, manifest.versionName, manifest.apkUrl, manifest.sizeBytes, manifest.sha256, manifest.changelog)
        val downloadsDir = requireNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)) { "update storage unavailable" }.canonicalFile
        require(downloadsDir.isDirectory || downloadsDir.mkdirs()) { "cannot create update storage" }
        val destination = File(downloadsDir, apkFileName(manifest.versionCode))
        require(destination.canonicalFile == destination) { "invalid update destination" }
        val temp = File(downloadsDir, tempFileName(manifest.versionCode))
        val expectedHash = manifest.sha256.lowercase()
        val startedAt = SystemClock.elapsedRealtime()
        val id = maxOf(startedAt, currentDownloadId() + 1)
        activeDownloadId = id
        lastVerified = null
        prefs.edit()
            .putLong(KEY_DOWNLOAD_ID, id)
            .putLong(KEY_VERSION, manifest.versionCode)
            .putLong(KEY_SIZE, manifest.sizeBytes)
            .putString(KEY_HASH, expectedHash)
            .putString(KEY_PACKAGE, context.packageName)
            .putString(KEY_STATUS, STATUS_RUNNING)
            .apply()
        var stage = "APK download"
        try {
            Files.deleteIfExists(temp.toPath())
            val hash = AppUpdaterMetadata.downloadApk(manifest.apkUrl, temp, manifest.sizeBytes, startedAt, { onProgress(id, it) }, isCancelled)
            stage = "APK verification"
            onProgress(id, UpdateProgress(manifest.sizeBytes, manifest.sizeBytes, 0, verifying = true))
            val verificationStart = SystemClock.elapsedRealtime()
            require(temp.length() == manifest.sizeBytes) { "APK size is invalid" }
            require(UpdateApkValidation.checksumMatches(expectedHash, hash)) { "APK checksum is invalid" }
            Log.i(TAG, "Streaming checksum verified in ${SystemClock.elapsedRealtime() - verificationStart} ms")
            if (isCancelled()) throw CancellationException()
            stage = "APK finalization"
            val finalizationStart = SystemClock.elapsedRealtime()
            Files.move(temp.toPath(), destination.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            lastVerified = VerifiedApk(id, manifest.versionCode, manifest.sizeBytes, expectedHash, destination.lastModified())
            prefs.edit().putString(KEY_STATUS, STATUS_SUCCESSFUL).apply()
            Log.i(TAG, "APK finalized in ${SystemClock.elapsedRealtime() - finalizationStart} ms")
        } catch (error: Exception) {
            if (error is CancellationException) {
                prefs.edit().putString(KEY_STATUS, STATUS_CANCELLED).apply()
                throw error
            }
            Log.w(TAG, "$stage failed (${error.javaClass.simpleName})")
            prefs.edit().putString(KEY_STATUS, if (error is SocketTimeoutException) STATUS_TIMEOUT else STATUS_FAILED).apply()
        } finally {
            activeDownloadId = INVALID_DOWNLOAD_ID
            if (!temp.delete() && Files.exists(temp.toPath())) Log.w(TAG, "Could not remove temporary APK")
        }
        context.sendBroadcast(Intent(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
            .setPackage(context.packageName).putExtra(DownloadManager.EXTRA_DOWNLOAD_ID, id))
        id
    }

    fun handleDownload(id: Long, onVerifying: () -> Unit): UpdateDownloadResult {
        val active = activeDownloadId == id
        val storedId = currentDownloadId()
        val expectedVersion = prefs.getLong(KEY_VERSION, -1L)
        val expectedSize = prefs.getLong(KEY_SIZE, -1L)
        val expectedHash = prefs.getString(KEY_HASH, null) ?: return UpdateDownloadResult.NOT_FOUND
        val expectedPackage = prefs.getString(KEY_PACKAGE, null) ?: return UpdateDownloadResult.NOT_FOUND
        if (id != storedId || id == INVALID_DOWNLOAD_ID) return UpdateDownloadResult.NOT_FOUND
        val status = when (prefs.getString(KEY_STATUS, null)) {
            STATUS_RUNNING -> DownloadState.RUNNING
            STATUS_SUCCESSFUL -> DownloadState.SUCCESSFUL
            STATUS_FAILED -> DownloadState.FAILED
            STATUS_TIMEOUT -> return UpdateDownloadResult.TIMEOUT
            else -> DownloadState.CANCELLED
        }
        when (status) {
            DownloadState.RUNNING -> return if (active || activeDownloadId == id) UpdateDownloadResult.PENDING else UpdateDownloadResult.CANCELLED
            DownloadState.FAILED -> return UpdateDownloadResult.FAILED
            DownloadState.CANCELLED -> return UpdateDownloadResult.CANCELLED
            DownloadState.SUCCESSFUL -> Unit
        }
        onVerifying()
        val startedAt = SystemClock.elapsedRealtime()
        val file = updateFile() ?: return UpdateDownloadResult.NOT_FOUND
        if (expectedSize <= 0L || file.length() != expectedSize) return UpdateDownloadResult.INVALID_SIZE
        val candidate = VerifiedApk(id, expectedVersion, expectedSize, expectedHash, file.lastModified())
        val cached = candidate == lastVerified
        if (!cached && !UpdateApkValidation.checksumMatches(expectedHash, sha256(file))) return UpdateDownloadResult.INVALID_CHECKSUM
        if (file.length() != expectedSize || file.lastModified() != candidate.lastModified) return UpdateDownloadResult.INVALID_CHECKSUM
        val packageInfo = context.packageManager.getPackageArchiveInfo(file.path, 0) ?: return UpdateDownloadResult.INVALID_PACKAGE
        if (packageInfo.packageName != expectedPackage || expectedPackage != context.packageName) return UpdateDownloadResult.INVALID_PACKAGE
        val downloadedVersion = if (android.os.Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
        if (downloadedVersion != expectedVersion) return UpdateDownloadResult.INVALID_VERSION
        val installed = context.packageManager.getPackageInfo(context.packageName, 0)
        val installedVersion = if (android.os.Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
        if (downloadedVersion <= installedVersion) return UpdateDownloadResult.INVALID_VERSION
        lastVerified = candidate
        Log.i(TAG, "APK verified in ${SystemClock.elapsedRealtime() - startedAt} ms (cached checksum=$cached)")
        return UpdateDownloadResult.SUCCESS
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun installerIntent(id: Long): Intent {
        val verified = checkNotNull(lastVerified?.takeIf { it.id == id && currentDownloadId() == id })
        val file = checkNotNull(updateFile())
        check(file.length() == verified.size && file.lastModified() == verified.lastModified)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun currentDownloadId(): Long = prefs.getLong(KEY_DOWNLOAD_ID, INVALID_DOWNLOAD_ID)

    fun canReuseDownload(manifest: UpdateManifest): Boolean =
        prefs.getString(KEY_STATUS, null) == STATUS_SUCCESSFUL &&
            prefs.getLong(KEY_VERSION, -1L) == manifest.versionCode &&
            prefs.getLong(KEY_SIZE, -1L) == manifest.sizeBytes &&
            prefs.getString(KEY_HASH, null).equals(manifest.sha256, ignoreCase = true)

    private fun updateFile(): File? {
        val version = prefs.getLong(KEY_VERSION, -1L)
        if (version <= 0L) return null
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.canonicalFile ?: return null
        val file = File(dir, apkFileName(version))
        return file.takeIf { it.canonicalFile == it && it.isFile }
    }

    fun clearDownload(id: Long) {
        if (currentDownloadId() != id) return
        if (lastVerified?.id == id) lastVerified = null
        prefs.edit().clear().apply()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(APK_BUFFER_BYTES)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.hexDigest()
    }

    private data class VerifiedApk(val id: Long, val version: Long, val size: Long, val hash: String, val lastModified: Long)

    private companion object {
        val transferLock = Any()
        @Volatile var activeDownloadId = INVALID_DOWNLOAD_ID
        @Volatile var lastVerified: VerifiedApk? = null
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_VERSION = "version_code"
        const val KEY_SIZE = "size_bytes"
        const val KEY_HASH = "sha256"
        const val KEY_PACKAGE = "package_name"
        const val KEY_STATUS = "status"
        const val STATUS_RUNNING = "running"
        const val STATUS_SUCCESSFUL = "successful"
        const val STATUS_FAILED = "failed"
        const val STATUS_CANCELLED = "cancelled"
        const val STATUS_TIMEOUT = "timeout"
    }
}

internal object AppUpdaterMetadata {
    private const val latestReleaseUrl = "https://api.github.com/repos/Mamal845/PocketPlayer/releases/latest"
    private const val maxRedirects = 5
    private const val timeoutMs = 10_000
    private const val maxMetadataBytes = 64 * 1024
    internal const val MAX_APK_SIZE_BYTES = 200L * 1024 * 1024
    private val allowedHosts = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )
    @Volatile private var checkedInProcess = false
    @Volatile private var cachedManifest: UpdateManifest? = null

    internal fun resetForTests() {
        checkedInProcess = false
        cachedManifest = null
    }

    internal fun parseManifest(raw: String): UpdateManifest {
        val json = JSONObject(raw)
        val versionCode = json.getLong("versionCode")
        val versionName = json.getString("versionName")
        val apkUrl = URL(json.getString("apkUrl"))
        val sizeBytes = json.getLong("sizeBytes")
        val sha256 = json.getString("sha256")
        val mandatory = json.optBoolean("mandatory", false)
        val changelog = json.optString("changelog", "")
        validateManifest(versionCode, versionName, apkUrl, sizeBytes, sha256, changelog)
        return UpdateManifest(versionCode, versionName, apkUrl, sizeBytes, sha256.lowercase(), mandatory, changelog)
    }

    internal fun validateManifest(
        versionCode: Long,
        versionName: String,
        apkUrl: URL,
        sizeBytes: Long,
        sha256: String,
        changelog: String
    ) {
        require(versionCode > 0) { "versionCode must be positive" }
        require(versionName.isNotBlank() && versionName.length <= 64) { "versionName is invalid" }
        require(sizeBytes in 1..MAX_APK_SIZE_BYTES) { "sizeBytes is invalid" }
        require(changelog.length <= 4_000) { "changelog is too long" }
        require(sha256.matches(Regex("[0-9a-fA-F]{64}"))) { "sha256 is invalid" }
        require(isAllowedUrl(apkUrl)) { "apkUrl host is not allowed" }
    }

    internal fun isAllowedUrl(url: URL): Boolean =
        url.protocol.equals("https", ignoreCase = true) &&
            url.host.lowercase() in allowedHosts

    internal fun validateRedirect(url: URL): URL {
        require(isAllowedUrl(url)) { "redirect host is not allowed" }
        return url
    }

    internal fun downloadApk(
        initialUrl: URL,
        destination: File,
        expectedSize: Long,
        startedAt: Long,
        onProgress: (UpdateProgress) -> Unit,
        isCancelled: () -> Boolean
    ): String {
        var url = validateRedirect(initialUrl)
        val deadline = startedAt + DOWNLOAD_TIMEOUT_MS
        repeat(maxRedirects + 1) { attempt ->
            if (isCancelled()) throw CancellationException()
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = boundedTimeout(deadline, 15_000)
                readTimeout = boundedTimeout(deadline, 25_000)
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "PocketPlayer-Updater")
            }
            var stage = "response headers"
            try {
                val response = connection.responseCode
                if (response in 300..399) {
                    if (attempt == maxRedirects) error("too many redirects")
                    val location = connection.getHeaderField("Location") ?: error("redirect missing location")
                    url = validateRedirect(URL(url, location))
                    return@repeat
                }
                require(response in 200..299) { "APK request failed: HTTP $response" }
                val contentLength = connection.getHeaderFieldLong("Content-Length", -1L)
                require(contentLength < 0L || contentLength == expectedSize) { "APK size is invalid" }
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                var firstByteAt = 0L
                var lastEmitAt = 0L
                var lastPercent = -1
                stage = "APK body"
                connection.inputStream.use { input ->
                    BufferedOutputStream(FileOutputStream(destination), APK_BUFFER_BYTES).use { output ->
                        val buffer = ByteArray(APK_BUFFER_BYTES)
                        // ponytail: cancellation is cooperative; a blocked read can still wait for its socket timeout.
                        while (true) {
                            if (isCancelled()) throw CancellationException()
                            boundedTimeout(deadline, 25_000)
                            val count = input.read(buffer)
                            val now = SystemClock.elapsedRealtime()
                            if (now >= deadline) throw SocketTimeoutException("APK deadline exceeded")
                            if (count < 0) break
                            if (count == 0) continue
                            if (total == 0L) {
                                firstByteAt = now
                                Log.i(TAG, "APK first byte in ${now - startedAt} ms")
                            }
                            total += count
                            require(total <= expectedSize) { "APK is too large" }
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            val percent = (total * 100 / expectedSize).toInt()
                            if (shouldEmitProgress(now - lastEmitAt, lastPercent, percent)) {
                                val speed = if (now > firstByteAt) total * 1000 / (now - firstByteAt) else 0L
                                onProgress(UpdateProgress(total, expectedSize, speed))
                                lastEmitAt = now
                                lastPercent = percent
                            }
                        }
                        require(total == expectedSize) { "APK size is invalid" }
                    }
                }
                boundedTimeout(deadline, 25_000)
                val elapsed = (SystemClock.elapsedRealtime() - firstByteAt).coerceAtLeast(1)
                Log.i(TAG, "APK transferred in $elapsed ms (${total * 1000 / elapsed} B/s average)")
                return digest.hexDigest()
            } catch (error: SocketTimeoutException) {
                if (isCancelled()) throw CancellationException()
                Log.w(TAG, "APK socket timeout or deadline during $stage (${SystemClock.elapsedRealtime() - startedAt} ms)")
                throw error
            } finally {
                connection.disconnect()
            }
        }
        error("redirect loop")
    }

    private fun boundedTimeout(deadline: Long, capMs: Int): Int {
        val remaining = deadline - SystemClock.elapsedRealtime()
        if (remaining <= 0) throw SocketTimeoutException("Update request deadline exceeded")
        return minOf(capMs.toLong(), remaining).toInt()
    }

    internal suspend fun fetchLatestUpdate(force: Boolean = false): Result<UpdateManifest?> = withContext(Dispatchers.IO) {
        if (!force && checkedInProcess) return@withContext Result.success(cachedManifest)
        var stage = "Latest release request"
        try {
            val releaseBody = fetchText(URL(latestReleaseUrl)) { !coroutineContext.isActive }
            stage = "Release metadata parsing"
            val assets = JSONObject(releaseBody).optJSONArray("assets") ?: return@withContext Result.success(null)
            val metadataUrl = assets.findAssetUrl("update.json") ?: return@withContext Result.success(null)
            stage = "Update manifest request"
            val manifestBody = fetchText(metadataUrl) { !coroutineContext.isActive }
            stage = "Update manifest parsing/validation"
            val manifest = parseManifest(manifestBody)
            cachedManifest = manifest
            checkedInProcess = true
            Result.success(manifest)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.w(TAG, "$stage failed (${error.javaClass.simpleName})")
            Result.failure(error)
        }
    }

    private fun JSONArray.findAssetUrl(name: String): URL? {
        for (index in 0 until length()) {
            val asset = optJSONObject(index) ?: continue
            if (asset.optString("name") == name) {
                return URL(asset.getString("browser_download_url")).also(::validateRedirect)
            }
        }
        return null
    }

    private fun fetchText(initialUrl: URL, isCancelled: () -> Boolean): String {
        var url = validateRedirect(initialUrl)
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        repeat(maxRedirects + 1) { attempt ->
            if (isCancelled()) throw CancellationException()
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = boundedTimeout(deadline, timeoutMs)
                readTimeout = boundedTimeout(deadline, timeoutMs)
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PocketPlayer-Updater")
            }
            try {
                val response = connection.responseCode
                if (response in 300..399) {
                    if (attempt == maxRedirects) error("too many redirects")
                    val location = connection.getHeaderField("Location") ?: error("redirect missing location")
                    url = validateRedirect(URL(url, location))
                    return@repeat
                }
                require(response in 200..299) { "update request failed: HTTP $response" }
                val contentLength = connection.getHeaderFieldLong("Content-Length", -1L)
                require(contentLength < 0L || contentLength <= maxMetadataBytes) { "update metadata is too large" }
                val bytes = ByteArrayOutputStream(minOf(maxMetadataBytes, contentLength.takeIf { it >= 0L }?.toInt() ?: 8 * 1024))
                connection.inputStream.use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0
                    while (true) {
                        if (isCancelled()) throw CancellationException()
                        boundedTimeout(deadline, timeoutMs)
                        val count = input.read(buffer)
                        boundedTimeout(deadline, timeoutMs)
                        if (count < 0) break
                        total += count
                        require(total <= maxMetadataBytes) { "update metadata is too large" }
                        bytes.write(buffer, 0, count)
                    }
                }
                return bytes.toString(Charsets.UTF_8.name())
            } finally {
                connection.disconnect()
            }
        }
        error("redirect loop")
    }
}
