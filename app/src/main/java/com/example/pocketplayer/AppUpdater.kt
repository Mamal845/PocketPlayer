package com.example.pocketplayer

import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.io.File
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
    NOT_FOUND,
    FAILED,
    INVALID_SIZE,
    INVALID_CHECKSUM,
    INVALID_PACKAGE,
    INVALID_VERSION
}

internal class AppUpdateManager(private val context: Context) {
    private val downloadManager = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("app_update", Context.MODE_PRIVATE)

    fun enqueue(manifest: UpdateManifest): Long {
        rememberManifest(manifest)
        val fileName = "pocketplayer-${manifest.versionCode}.apk"
        val request = DownloadManager.Request(Uri.parse(manifest.apkUrl.toString()))
            .setTitle("PocketPlayer update ${manifest.versionName}")
            .setDescription("Downloading update")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        return downloadManager.enqueue(request).also {
            prefs.edit().putLong(KEY_DOWNLOAD_ID, it).apply()
        }
    }

    fun handleDownload(id: Long): UpdateDownloadResult {
        val query = downloadManager.query(DownloadManager.Query().setFilterById(id)) ?: return UpdateDownloadResult.NOT_FOUND
        query.use { cursor ->
            if (!cursor.moveToFirst()) return UpdateDownloadResult.NOT_FOUND
            if (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_SUCCESSFUL) {
                return UpdateDownloadResult.FAILED
            }
            val uri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)) ?: return UpdateDownloadResult.NOT_FOUND
            val file = File(Uri.parse(uri).path ?: return UpdateDownloadResult.NOT_FOUND)
            val expectedSize = prefs.getLong(KEY_SIZE, -1L)
            val expectedHash = prefs.getString(KEY_HASH, null)
            if (!file.isFile || expectedSize <= 0L || file.length() != expectedSize) return UpdateDownloadResult.INVALID_SIZE
            if (expectedHash == null || sha256(file) != expectedHash) return UpdateDownloadResult.INVALID_CHECKSUM
            val packageInfo = context.packageManager.getPackageArchiveInfo(file.path, 0) ?: return UpdateDownloadResult.INVALID_PACKAGE
            if (packageInfo.packageName != context.packageName) return UpdateDownloadResult.INVALID_PACKAGE
            val installed = context.packageManager.getPackageInfo(context.packageName, 0)
            val downloadedVersion = if (android.os.Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
            val installedVersion = if (android.os.Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
            if (downloadedVersion <= installedVersion) return UpdateDownloadResult.INVALID_VERSION
            return UpdateDownloadResult.SUCCESS
        }
    }

    fun rememberManifest(manifest: UpdateManifest) {
        prefs.edit().putLong(KEY_SIZE, manifest.sizeBytes).putString(KEY_HASH, manifest.sha256.lowercase()).apply()
    }

    fun clearDownload(id: Long) {
        downloadManager.remove(id)
        prefs.edit().remove(KEY_DOWNLOAD_ID).remove(KEY_SIZE).remove(KEY_HASH).apply()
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
        const val KEY_SIZE = "size_bytes"
        const val KEY_HASH = "sha256"
    }
}

internal object AppUpdaterMetadata {
    private const val latestReleaseUrl = "https://api.github.com/repos/Mamal845/PocketPlayer/releases/latest"
    private const val maxRedirects = 5
    private const val timeoutMs = 10_000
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
                return connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
        error("redirect loop")
    }
}
