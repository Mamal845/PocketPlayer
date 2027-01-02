package com.example.pocketplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val genres = listOf("Pop", "Rock", "Hip-Hop", "R&B", "Indie", "Electronic", "Jazz", "K-Pop", "Lo-Fi")
private val cardShape = RoundedCornerShape(22.dp)
private val cardScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)), startY = 90f)

private sealed interface Feed {
    data object Loading : Feed
    data object Failed : Feed
    data object Empty : Feed
    data class Ready(val tracks: List<AudioTrack>) : Feed
}

@Composable
private fun rememberFeed(key: Any, load: suspend () -> Result<List<AudioTrack>>): Pair<Feed, () -> Unit> {
    var retry by remember(key) { mutableIntStateOf(0) }
    var feed by remember(key, retry) { mutableStateOf<Feed>(Feed.Loading) }
    LaunchedEffect(key, retry) {
        feed = load().fold({ if (it.isEmpty()) Feed.Empty else Feed.Ready(it) }, { Feed.Failed })
    }
    return feed to { retry++ }
}

@Composable
internal fun HomeTab(
    repository: OnlineMusicRepository,
    history: ListeningHistory,
    currentTrackId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    listState: LazyListState,
    onOpenSettings: () -> Unit,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit
) {
    var genre by rememberSaveable { mutableStateOf(genres.first()) }
    val historyFlow = remember(history) { history.observe() }
    val entries by historyFlow.collectAsState(initial = null)
    val seeds = remember(entries) { listeningSeeds(entries.orEmpty()) }
    val recent = remember(entries) { entries.orEmpty().take(8).map { it.remoteVideoId }.toSet() }
    val (trending, retryTrending) = rememberFeed(repository) { repository.globalTrending() }
    val (genreFeed, retryGenre) = rememberFeed(genre) { repository.genreSongs(genre) }
    val (recommended, retryRecommended) = rememberFeed(seeds to recent) {
        if (seeds.isEmpty()) Result.success(emptyList()) else repository.recommendedSongs(seeds, recent)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "home_header", contentType = "home_header") {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Home", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                GlassStyleSettingsButton(onClick = onOpenSettings)
            }
        }
        feed("trending", "Sedang Banyak Didengar Internasional", trending, retryTrending, currentTrackId, isPlaying, onPlay, onAddToPlaylist)
        item(key = "genre_header", contentType = "section_title") { SectionTitle("Genre") }
        item(key = "genre_chips", contentType = "genre_chips") {
            LazyRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres, key = { it }, contentType = { "genre_chip" }) { name ->
                    val selected = genre == name
                    Box(
                        Modifier.heightIn(min = 48.dp).clip(CircleShape)
                            .selectable(selected, role = Role.RadioButton) { genre = name }
                            .liquidGlassPill(CircleShape, selected).padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(name, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
        feed("genre_$genre", null, genreFeed, retryGenre, currentTrackId, isPlaying, onPlay, onAddToPlaylist)
        feed("recommended", "Untuk Kamu", if (entries == null) Feed.Loading else recommended,
            retryRecommended, currentTrackId, isPlaying, onPlay, onAddToPlaylist,
            emptyText = if (seeds.isEmpty()) "Putar lagu online untuk mendapatkan rekomendasi." else null)
    }
}

private fun LazyListScope.feed(
    key: String, title: String?, feed: Feed, retry: () -> Unit, activeId: String?, isPlaying: Boolean,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit, onAddToPlaylist: (AudioTrack) -> Unit, emptyText: String? = null
) {
    if (title != null) item(key = "${key}_title", contentType = "section_title") { SectionTitle(title) }
    item(key = "${key}_body", contentType = if (feed is Feed.Ready) "track_shelf" else "feed_status") {
        when (feed) {
            is Feed.Ready -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(feed.tracks, key = { it.id }, contentType = { "track_card" }) { track ->
                    HomeTrackCard(track, track.id == activeId, track.id == activeId && isPlaying,
                        onAddToPlaylist = { onAddToPlaylist(track) }) { onPlay(feed.tracks, track) }
                }
            }
            else -> Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                val message = when (feed) {
                    Feed.Loading -> "Memuat lagu…"
                    Feed.Failed -> "Lagu tidak bisa dimuat. Periksa koneksi."
                    else -> emptyText ?: "Belum ada lagu di bagian ini."
                }
                Text(message, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyMedium)
                if (feed != Feed.Loading && emptyText == null) TextButton(onClick = retry) {
                    Text("Coba Lagi", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun HomeTrackCard(track: AudioTrack, active: Boolean, playing: Boolean, onAddToPlaylist: () -> Unit, onClick: () -> Unit) {
    Box(Modifier.size(160.dp).clip(cardShape)
        .clickable(role = Role.Button, onClickLabel = if (playing) "Jeda" else "Putar", onClick = onClick)
        .border(1.dp, Color.White.copy(alpha = if (active) 0.5f else 0.16f), cardShape)) {
        TrackArtwork(track.uri, 160.dp, 22.dp, Modifier.fillMaxSize(), artworkUrl = track.artworkUrl)
        Box(Modifier.matchParentSize().background(cardScrim))
        IconButton(onClick = onAddToPlaylist, modifier = Modifier.align(Alignment.TopStart)) {
            Icon(PocketIcons.PlaylistAdd, contentDescription = "Add to playlist: ${track.title}", tint = Color.White,
                modifier = Modifier.liquidGlassPanel(CircleShape, elevated = true).padding(6.dp))
        }
        Icon(if (playing) PocketIcons.pause else PocketIcons.play, contentDescription = null, tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(6.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(track.title, color = Color.White, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
