package com.example.pocketplayer

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Environment
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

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

internal object UpdateApkValidation {
    fun accepts(manifestVersion: Long, apkVersion: Long, expectedSize: Long, actualSize: Long, apkPackage: String, appPackage: String): Boolean =
        manifestVersion > 0L && apkVersion == manifestVersion && expectedSize > 0L && actualSize == expectedSize && apkPackage == appPackage

    fun checksumMatches(expected: String, actual: String): Boolean =
        expected.matches(Regex("[0-9a-fA-F]{64}")) && expected.equals(actual, ignoreCase = true)

    fun matchesDownload(receivedId: Long, storedId: Long): Boolean =
        receivedId == storedId && receivedId != DownloadManager.INVALID_ID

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
    private val downloadManager = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("app_update", Context.MODE_PRIVATE)

    fun enqueue(manifest: UpdateManifest): Long {
        require(manifest.versionCode > 0L && manifest.sizeBytes > 0L && manifest.sha256.matches(Regex("[0-9a-fA-F]{64}")))
        val downloadUrl = AppUpdaterMetadata.resolveDownloadUrl(manifest.apkUrl)
        val downloadsDir = requireNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)) { "update storage unavailable" }.canonicalFile
        if (downloadsDir.exists()) require(downloadsDir.isDirectory) { "update storage is not a directory" }
        else require(downloadsDir.mkdirs()) { "cannot create update storage" }
        val destination = File(downloadsDir, "pocketplayer-${manifest.versionCode}.apk").canonicalFile
        require(destination.parentFile == downloadsDir) { "invalid update destination" }
        val id = downloadManager.enqueue(
            DownloadManager.Request(Uri.parse(downloadUrl.toString()))
                .setTitle("PocketPlayer update ${manifest.versionName}")
                .setDescription("Downloading update")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationUri(Uri.fromFile(destination))
        )
        prefs.edit()
            .putLong(KEY_DOWNLOAD_ID, id)
            .putLong(KEY_VERSION, manifest.versionCode)
            .putLong(KEY_SIZE, manifest.sizeBytes)
            .putString(KEY_HASH, manifest.sha256.lowercase())
            .putString(KEY_PACKAGE, context.packageName)
            .putLong(KEY_STARTED, SystemClock.elapsedRealtime())
            .apply()
        return id
    }

    fun handleDownload(id: Long): UpdateDownloadResult {
        val storedId = prefs.getLong(KEY_DOWNLOAD_ID, DownloadManager.INVALID_ID)
        val expectedVersion = prefs.getLong(KEY_VERSION, -1L)
        val expectedSize = prefs.getLong(KEY_SIZE, -1L)
        val expectedHash = prefs.getString(KEY_HASH, null) ?: return UpdateDownloadResult.NOT_FOUND
        val expectedPackage = prefs.getString(KEY_PACKAGE, null) ?: return UpdateDownloadResult.NOT_FOUND
        if (!UpdateApkValidation.matchesDownload(id, storedId)) return UpdateDownloadResult.NOT_FOUND
        val cursor = downloadManager.query(DownloadManager.Query().setFilterById(id)) ?: return UpdateDownloadResult.NOT_FOUND
        cursor.use {
            if (!it.moveToFirst()) return UpdateDownloadResult.CANCELLED
            val status = when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadState.SUCCESSFUL
                DownloadManager.STATUS_FAILED -> DownloadState.FAILED
                DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED -> DownloadState.RUNNING
                else -> DownloadState.CANCELLED
            }
            val timedOut = status == DownloadState.RUNNING && SystemClock.elapsedRealtime() - prefs.getLong(KEY_STARTED, SystemClock.elapsedRealtime()) >= DOWNLOAD_TIMEOUT_MS
            when (UpdateApkValidation.result(status, timedOut)) {
                UpdateDownloadResult.PENDING -> return UpdateDownloadResult.PENDING
                UpdateDownloadResult.TIMEOUT -> { downloadManager.remove(id); return UpdateDownloadResult.TIMEOUT }
                UpdateDownloadResult.FAILED -> return UpdateDownloadResult.FAILED
                UpdateDownloadResult.CANCELLED -> return UpdateDownloadResult.CANCELLED
                else -> Unit
            }
            val localUri = it.getString(it.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)) ?: return UpdateDownloadResult.NOT_FOUND
            val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.canonicalFile ?: return UpdateDownloadResult.NOT_FOUND
            val destination = File(downloadsDir, "pocketplayer-$expectedVersion.apk").canonicalFile
            val file = UpdateApkValidation.destinationFile(localUri, destination) ?: return UpdateDownloadResult.NOT_FOUND
            if (file.parentFile != downloadsDir || !file.isFile) return UpdateDownloadResult.NOT_FOUND
            if (expectedSize <= 0L || file.length() != expectedSize) return UpdateDownloadResult.INVALID_SIZE
            if (!UpdateApkValidation.checksumMatches(expectedHash, sha256(file))) return UpdateDownloadResult.INVALID_CHECKSUM
            val packageInfo = context.packageManager.getPackageArchiveInfo(file.path, 0) ?: return UpdateDownloadResult.INVALID_PACKAGE
            if (packageInfo.packageName != expectedPackage || expectedPackage != context.packageName) return UpdateDownloadResult.INVALID_PACKAGE
            val downloadedVersion = if (android.os.Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
            if (downloadedVersion != expectedVersion) return UpdateDownloadResult.INVALID_VERSION
            val installed = context.packageManager.getPackageInfo(context.packageName, 0)
            val installedVersion = if (android.os.Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
            if (downloadedVersion <= installedVersion) return UpdateDownloadResult.INVALID_VERSION
            return UpdateDownloadResult.SUCCESS
        }
    }

    fun install(file: File): Boolean {
        require(file.isFile && file.canonicalPath.startsWith(
            requireNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)).canonicalPath + File.separator
        )) { "update file is outside app update storage" }
        if (android.os.Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            return try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                false
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
        return try {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            context.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun currentDownloadId(): Long = prefs.getLong(KEY_DOWNLOAD_ID, DownloadManager.INVALID_ID)

    fun updateFile(): File? = prefs.getLong(KEY_VERSION, -1L).takeIf { it > 0L }?.let { version ->
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, "pocketplayer-$version.apk") }
    }

    fun clearDownload(id: Long) {
        if (prefs.getLong(KEY_DOWNLOAD_ID, DownloadManager.INVALID_ID) != id) return
        downloadManager.remove(id)
        prefs.edit().remove(KEY_DOWNLOAD_ID).remove(KEY_VERSION).remove(KEY_SIZE).remove(KEY_HASH).remove(KEY_PACKAGE).remove(KEY_STARTED).apply()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_VERSION = "version_code"
        const val KEY_SIZE = "size_bytes"
        const val KEY_HASH = "sha256"
        const val KEY_PACKAGE = "package_name"
        const val KEY_STARTED = "started_at"
        const val DOWNLOAD_TIMEOUT_MS = 30L * 60L * 1000L
    }
}

internal object AppUpdaterMetadata {
    private const val latestReleaseUrl = "https://api.github.com/repos/Mamal845/PocketPlayer/releases/latest"
    private const val maxRedirects = 5
    private const val timeoutMs = 10_000
    private const val maxMetadataBytes = 64 * 1024
    private val allowedHosts = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )
    private var checkedInProcess = false

    internal fun resetForTests() {
        checkedInProcess = false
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
        require(sizeBytes > 0) { "sizeBytes must be positive" }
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

    internal fun resolveDownloadUrl(initialUrl: URL): URL {
        var url = validateRedirect(initialUrl)
        repeat(maxRedirects + 1) { attempt ->
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("Range", "bytes=0-0")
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
                require(response in 200..299) { "APK request failed: HTTP $response" }
                return url
            } finally {
                connection.disconnect()
            }
        }
        error("redirect loop")
    }

    internal suspend fun fetchLatestUpdate(): Result<UpdateManifest?> = withContext(Dispatchers.IO) {
        runCatching {
            if (checkedInProcess) return@runCatching null
            val release = JSONObject(fetchText(URL(latestReleaseUrl)))
            val assets = release.optJSONArray("assets") ?: return@runCatching null
            val metadataUrl = assets.findAssetUrl("update.json") ?: return@runCatching null
            val manifest = parseManifest(fetchText(metadataUrl))
            checkedInProcess = true
            manifest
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

    private fun fetchText(initialUrl: URL): String {
        var url = validateRedirect(initialUrl)
        repeat(maxRedirects + 1) { attempt ->
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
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
                        val count = input.read(buffer)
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
