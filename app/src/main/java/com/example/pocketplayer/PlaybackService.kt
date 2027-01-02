package com.example.pocketplayer

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private val repository = OnlineMusicRepository()
    private val retryAttempts = mutableMapOf<String, Int>()

    override fun onCreate() {
        super.onCreate()
        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000)
            val upstreamFactory = DefaultDataSource.Factory(this, httpFactory)
            val resolvingFactory = ResolvingDataSource.Factory(upstreamFactory) { dataSpec ->
                resolveDataSpec(dataSpec)
            }
            val player = ExoPlayer.Builder(this)
                .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()

            val history = ListeningHistory(this)
            var recordedMediaId: String? = null
            player.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (!events.contains(Player.EVENT_IS_PLAYING_CHANGED) &&
                        !events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) return
                    val item = player.currentMediaItem
                    if (recordedMediaId != item?.mediaId) recordedMediaId = null
                    if (!player.isPlaying || item == null || recordedMediaId == item.mediaId) return
                    val videoId = videoIdFor(item)?.takeIf(youtubeVideoId::matches) ?: return
                    val metadata = item.mediaMetadata
                    val title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: return
                    val duration = player.duration.takeIf { it > 0 }
                        ?: metadata.extras?.getLong("track_duration_ms")?.takeIf { it > 0 } ?: return
                    recordedMediaId = item.mediaId
                    history.record(ListeningEntry("yt_$videoId", title, metadata.artist?.toString().orEmpty(),
                        duration, metadata.extras?.getString("artwork_url"), videoId, 1, System.currentTimeMillis()))
                }

                override fun onPlayerError(error: PlaybackException) {
                    val item = player.currentMediaItem ?: return
                    val videoId = videoIdFor(item) ?: return
                    val responseCode = error.findInvalidResponseCode()
                    if (responseCode != 403 && responseCode != 410) return
                    val attempts = retryAttempts[videoId] ?: 0
                    if (attempts >= 1) return
                    retryAttempts[videoId] = attempts + 1
                    val position = player.currentPosition
                    repository.invalidateStream(videoId)
                    player.seekTo(position)
                    player.prepare()
                    player.play()
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    mediaItem?.let { videoIdFor(it)?.let { id -> retryAttempts.remove(id) } }
                    updateCurrentItemArtwork(player)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        player.currentMediaItem?.let { videoIdFor(it)?.let { id -> retryAttempts.remove(id) } }
                    }
                }
            })

            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val sessionActivity = PendingIntent.getActivity(
                this,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            mediaSession = MediaSession.Builder(this, player)
                .setSessionActivity(sessionActivity)
                .build()
        } catch (_: Throwable) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            } catch (_: Throwable) {
            }
        }
    }

    private fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != "yt") return dataSpec
        val videoId = dataSpec.uri.getQueryParameter("id")?.takeIf { it.isNotBlank() }
            ?: throw IOException("Online stream ID kosong")
        val resolved = try {
            runBlocking(Dispatchers.IO) {
                withTimeout(15_000L) { repository.resolveStream(videoId).getOrThrow() }
            }
        } catch (error: Throwable) {
            if (error is IOException || error is kotlin.coroutines.cancellation.CancellationException) throw error
            throw IOException("Online stream resolve failed", error)
        }
        val scheme = Uri.parse(resolved.url).scheme?.lowercase()
        if (scheme != "http" && scheme != "https") throw IOException("URL online tidak valid")
        val headers = resolved.headers.filterKeys { it.isNotBlank() && !it.equals("Range", ignoreCase = true) }
        return dataSpec.buildUpon()
            .setUri(Uri.parse(resolved.url))
            .setHttpRequestHeaders(headers)
            .build()
    }

    private fun videoIdFor(item: MediaItem): String? {
        if (item.localConfiguration?.uri?.scheme != "yt") return null
        return item.localConfiguration?.uri?.getQueryParameter("id")
            ?.takeIf { it.isNotBlank() }
            ?.takeIf { item.mediaId.startsWith("yt_") }
    }

    private fun PlaybackException.findInvalidResponseCode(): Int? {
        var current: Throwable? = cause
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException) return current.responseCode
            current = current.cause
        }
        return null
    }

    private fun updateCurrentItemArtwork(player: Player) {
        val currentItem = player.currentMediaItem ?: return
        val extras = currentItem.mediaMetadata.extras ?: return
        val uriStr = extras.getString("track_uri") ?: return
        val trackUri = Uri.parse(uriStr)
        if (trackUri.scheme == "yt") return
        val artUri = ArtworkProvider.artworkUri(this, trackUri) ?: return
        if (currentItem.mediaMetadata.artworkUri == artUri) return
        val updatedMetadata = currentItem.mediaMetadata.buildUpon().setArtworkUri(artUri).build()
        val updatedItem = currentItem.buildUpon().setMediaMetadata(updatedMetadata).build()
        val index = player.currentMediaItemIndex
        if (index in 0 until player.mediaItemCount) player.replaceMediaItem(index, updatedItem)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) stopSelf()
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
