package com.example.pocketplayer

import android.net.Uri
import android.os.SystemClock
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.exceptions.ParsingException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

internal data class ResolvedStream(
    val url: String,
    val headers: Map<String, String>,
    val mimeType: String?,
    val bitrateKbps: Int?,
    val expiresAtMs: Long
)

internal class OnlineMusicRepository {
    private val downloader = HttpUrlConnectionDownloader()
    private val streamCache = sharedStreamCache

    init {
        synchronized(initLock) {
            if (!initialized) {
                NewPipe.init(downloader)
                initialized = true
            }
        }
    }

    private val homeCache = ConcurrentHashMap<String, Pair<Long, List<AudioTrack>>>()

    suspend fun searchSongs(query: String): Result<List<AudioTrack>> = safeIoCall { songs(query) }

    private fun songs(query: String): List<AudioTrack> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()
        val searchQuery = ServiceList.YouTube.searchQHFactory.fromQuery(
            cleanQuery, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS), ""
        )
        return youtubeTracks(SearchInfo.getInfo(ServiceList.YouTube, searchQuery).relatedItems)
    }

    private suspend fun homeFeed(key: String, load: () -> List<AudioTrack>) = safeIoCall {
        homeCache[key]?.takeIf { SystemClock.elapsedRealtime() - it.first < 15 * 60_000L }
            ?.let { return@safeIoCall it.second }
        load().take(16).also { tracks ->
            if (tracks.isNotEmpty()) homeCache[key] = SystemClock.elapsedRealtime() to tracks
        }
    }

    suspend fun globalTrending() = homeFeed("trending") {
        val kiosk = try {
            val extractor = ServiceList.YouTube.kioskList.getExtractorById("trending_music", null).apply {
                forceLocalization(Localization("en", "US"))
                forceContentCountry(ContentCountry("US"))
                fetchPage()
            }
            youtubeTracks(KioskInfo.getInfo(extractor).relatedItems)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            emptyList()
        }
        // ponytail: the music kiosk is regional, not a world chart; search global charts if it goes away.
        kiosk.ifEmpty { songs("global top music charts") }
    }

    suspend fun genreSongs(genre: String) = homeFeed("genre:$genre") { songs("$genre music") }

    suspend fun recommendedSongs(seeds: List<String>, recentIds: Set<String>) = safeIoCall {
        val tracks = mutableListOf<AudioTrack>()
        var failure: Throwable? = null
        for (seed in seeds.take(3)) {
            homeFeed("artist:$seed") { songs("$seed similar artists songs") }
                .fold({ tracks += it.take(8) }, { failure = it })
        }
        if (tracks.isEmpty()) failure?.let { throw it }
        val unique = tracks.distinctBy { it.id }
        unique.filterNot { it.remoteVideoId in recentIds }.takeIf { it.size >= 4 }?.take(16)
            ?: unique.take(16)
    }

    private fun youtubeTracks(items: List<InfoItem>): List<AudioTrack> = items.asSequence()
        .filterIsInstance<StreamInfoItem>()
        .filter { it.streamType in listOf(StreamType.VIDEO_STREAM, StreamType.AUDIO_STREAM) &&
            it.name.isNotBlank() && it.duration in 1..Long.MAX_VALUE / 1000 }
        .mapNotNull { item ->
            val videoId = try { ServiceList.YouTube.streamLHFactory.getId(item.url) }
                catch (_: ParsingException) { return@mapNotNull null }
            if (!youtubeVideoId.matches(videoId)) return@mapNotNull null
            AudioTrack(
                id = "yt_$videoId", title = item.name,
                artist = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                durationMs = item.duration * 1000, uri = buildYouTubeUri(videoId),
                format = "STREAM", album = "YouTube Music", source = TrackSource.YOUTUBE,
                remoteVideoId = videoId,
                artworkUrl = bestArtwork(item.thumbnails.map { ArtworkThumbnail(it.url, it.width, it.height) })
            )
        }.distinctBy { it.id }.toList()

    suspend fun resolveStream(videoId: String, forceRefresh: Boolean = false): Result<ResolvedStream> = safeIoCall {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            streamCache[videoId]?.takeIf { it.expiresAtMs - now > CACHE_BUFFER_MS }?.let { return@safeIoCall it }
        }

        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
        val stream = info.audioStreams
            .filter { it.content.isNotBlank() }
            .filter { audioStream ->
                val format = audioStream.format
                val name = format?.name?.lowercase().orEmpty()
                val mime = format?.mimeType?.lowercase().orEmpty()
                name.contains("opus") || name.contains("webm") || name.contains("m4a") ||
                    name.contains("mp4") || mime.contains("opus") || mime.contains("webm") ||
                    mime.contains("mp4")
            }
            .maxByOrNull { it.averageBitrate }
            ?: throw IOException("No compatible audio stream for $videoId")
        val expiresAtMs = Uri.parse(stream.content).getQueryParameter("expire")?.toLongOrNull()
            ?.times(1_000L) ?: now + FALLBACK_TTL_MS
        ResolvedStream(
            url = stream.content,
            headers = emptyMap(),
            mimeType = stream.format?.mimeType,
            bitrateKbps = stream.averageBitrate.takeIf { it > 0 }?.div(1_000),
            expiresAtMs = expiresAtMs
        ).also { streamCache[videoId] = it }
    }

    suspend fun loadLyrics(track: AudioTrack): Result<LyricsData> = safeIoCall {
        val query = "https://lrclib.net/api/get?track_name=${encode(track.title)}&artist_name=${encode(track.artist)}"
        val connection = (URL(query).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) return@safeIoCall LyricsData.None
            val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val synced = json.optString("syncedLyrics").takeIf { it.isNotBlank() }
            val plain = json.optString("plainLyrics").takeIf { it.isNotBlank() }
            MetadataLoader.parseLyricsPayload(synced ?: plain)
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value.trim(), StandardCharsets.UTF_8.name())

    fun getCachedStream(videoId: String): ResolvedStream? = streamCache[videoId]

    fun invalidateStream(videoId: String) {
        streamCache.remove(videoId)
    }

    fun buildYouTubeUri(videoId: String): Uri = Uri.parse("yt://track?id=$videoId")

    private suspend fun <T> safeIoCall(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private class HttpUrlConnectionDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val connection = (URL(request.url()).openConnection() as HttpURLConnection).apply {
                requestMethod = request.httpMethod()
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                val requestHeaders = request.headers().entries.associate { (name, values) -> name.lowercase() to values }
                setRequestProperty("User-Agent", requestHeaders["user-agent"]?.firstOrNull() ?: USER_AGENT)
                setRequestProperty("Accept-Language", requestHeaders["accept-language"]?.firstOrNull() ?: ACCEPT_LANGUAGE)
                request.headers().forEach { (name, values) ->
                    if (name.lowercase() != "user-agent" && name.lowercase() != "accept-language") values.forEach { setRequestProperty(name, it) }
                }
                request.dataToSend()?.let { body ->
                    doOutput = true
                    outputStream.use { it.write(body) }
                }
            }
            try {
                val code = connection.responseCode
                if (code == HTTP_TOO_MANY_REQUESTS) {
                    throw ReCaptchaException("HTTP 429 Too Many Requests", connection.url.toString())
                }
                val stream = if (code >= HttpURLConnection.HTTP_BAD_REQUEST) connection.errorStream else connection.inputStream
                val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                val headers = connection.headerFields
                    .filterKeys { it != null }
                    .mapKeys { it.key!! }
                    .mapValues { it.value ?: emptyList() }
                return Response(code, connection.responseMessage, headers, body, connection.url.toString())
            } finally {
                connection.disconnect()
            }
        }
    }

    companion object {
        private const val TIMEOUT_MS = 15_000
        private const val CACHE_BUFFER_MS = 300_000L
        private const val FALLBACK_TTL_MS = 3_600_000L
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val USER_AGENT = "PocketPlayer/1.0 (Android)"
        private const val ACCEPT_LANGUAGE = "en-US,en;q=0.9"
        private val initLock = Any()
        private var initialized = false
        private val sharedStreamCache = ConcurrentHashMap<String, ResolvedStream>()
        fun getCachedStreamShared(videoId: String): ResolvedStream? = sharedStreamCache[videoId]
    }
}