package com.example.pocketplayer

import org.junit.Assert.assertEquals
import org.junit.Test

class OnlineHomeTest {
    @Test fun artworkPrioritizesResolutionAndKeepsOriginalFallback() {
        val original = "https://i.ytimg.com/vi/12345678901/mqdefault.jpg"
        assertEquals(original, bestArtwork(listOf(
            ArtworkThumbnail("file:///invalid", 2000, 2000),
            ArtworkThumbnail(original, 320, 180),
            ArtworkThumbnail("https://example.com/small.jpg", 120, 90)
        )))
        assertEquals(listOf("maxresdefault", "sddefault", "hqdefault", "mqdefault")
            .map { original.replace("mqdefault", it) }, artworkCandidates(original))
        val square = "https://lh3.googleusercontent.com/cover=w60-h60-l90-rj"
        assertEquals(listOf(square.replace("w60-h60", "w800-h800"), square), artworkCandidates(square))
        assertEquals(listOf("https://notytimg.com/vi/id/default.jpg"),
            artworkCandidates("https://notytimg.com/vi/id/default.jpg"))
    }

    @Test fun mixedPlaylistKeepsOrderAndSharedTrackWhenRemovedFromOnePlaylist() {
        val local = "content://media/external/audio/media/42"
        val online = "yt_12345678901"
        val keys = listOf(local, "yt://track?id=12345678901", online).map(::canonicalPlaylistKey).distinct()
        assertEquals(listOf(local, online), keys)

        val playlists = listOf(UserPlaylist("one", "One", keys), UserPlaylist("two", "Two", listOf(online)))
        assertEquals(playlists, addTrackToPlaylist(playlists, "one", online))
        assertEquals(listOf(listOf(local), listOf(online)),
            removeTrackFromPlaylist(playlists, "one", online).map { it.trackIds })
    }

    @Test fun historyRoundTripsDeduplicatesAndKeepsRecentSeeds() {
        fun entry(n: Int, artist: String = "Artist $n") =
            ListeningEntry("yt_$n", "Song $n", artist, 1000, null, "%011d".format(n), 1, n.toLong())
        var entries = emptyList<ListeningEntry>()
        for (n in 1..55) entries = recordListening(entries, entry(n))
        entries = recordListening(entries, entry(54, "Artist 55").copy(lastPlayedAtMs = 56))
        val restored = decodeListening(encodeListening(entries))
        assertEquals(entries, restored)
        assertEquals(50, restored.size)
        assertEquals(2, restored.first().playCount)
        assertEquals(listOf("Artist 55", "Artist 53", "Artist 52"), listeningSeeds(restored))
    }
}
