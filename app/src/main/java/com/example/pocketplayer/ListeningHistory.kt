package com.example.pocketplayer

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal val youtubeVideoId = Regex("[A-Za-z0-9_-]{11}")
private const val HISTORY_LIMIT = 50
private const val HISTORY_KEY = "tracks"

internal data class ListeningEntry(
    val id: String, val title: String, val artist: String, val durationMs: Long,
    val artworkUrl: String?, val remoteVideoId: String, val playCount: Int, val lastPlayedAtMs: Long
)

internal fun recordListening(entries: List<ListeningEntry>, played: ListeningEntry): List<ListeningEntry> {
    val previous = entries.firstOrNull { it.remoteVideoId == played.remoteVideoId }
    val count = (previous?.playCount ?: 0).coerceAtMost(Int.MAX_VALUE - 1) + 1
    return (listOf(played.copy(playCount = count)) + entries.filterNot { it.remoteVideoId == played.remoteVideoId })
        .take(HISTORY_LIMIT)
}

internal fun listeningSeeds(entries: List<ListeningEntry>): List<String> = entries.asSequence()
    .map { it.artist.trim() }.filter { it.isNotEmpty() && !it.equals("Unknown Artist", true) }
    .distinctBy { it.lowercase() }.take(3).toList()

internal fun encodeListening(entries: List<ListeningEntry>): String = JSONArray().apply {
    entries.forEach { entry -> put(JSONObject().apply {
        put("id", entry.id); put("title", entry.title); put("artist", entry.artist)
        put("durationMs", entry.durationMs); put("artworkUrl", entry.artworkUrl)
        put("remoteVideoId", entry.remoteVideoId); put("playCount", entry.playCount)
        put("lastPlayedAtMs", entry.lastPlayedAtMs)
    }) }
}.toString()

internal fun decodeListening(raw: String): List<ListeningEntry> {
    val array = try { JSONArray(raw) } catch (_: JSONException) { return emptyList() }
    return (0 until array.length()).asSequence().mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val videoId = item.optString("remoteVideoId")
        val title = item.optString("title")
        val duration = item.optLong("durationMs")
        if (!youtubeVideoId.matches(videoId) || title.isBlank() || duration <= 0) return@mapNotNull null
        ListeningEntry(item.optString("id", "yt_$videoId"), title, item.optString("artist"), duration,
            item.optString("artworkUrl").takeIf { !item.isNull("artworkUrl") && it.isNotBlank() },
            videoId, item.optInt("playCount", 1).coerceAtLeast(1), item.optLong("lastPlayedAtMs"))
    }.distinctBy { it.remoteVideoId }.take(HISTORY_LIMIT).toList()
}

internal class ListeningHistory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("listening_history", Context.MODE_PRIVATE)
    private fun read() = decodeListening(prefs.getString(HISTORY_KEY, "[]") ?: "[]")

    fun record(entry: ListeningEntry) {
        prefs.edit().putString(HISTORY_KEY, encodeListening(recordListening(read(), entry))).apply()
    }

    fun observe() = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == HISTORY_KEY) trySend(Unit)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().let { changes ->
        kotlinx.coroutines.flow.flow { changes.collect { emit(read()) } }.flowOn(Dispatchers.IO)
    }
}
