package com.example.pocketplayer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class UpdateManifest(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: URL,
    val sizeBytes: Long,
    val sha256: String,
    val mandatory: Boolean,
    val changelog: String
)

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
