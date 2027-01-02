package com.example.pocketplayer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class LibraryDestination {
    ROOT, PLAYLISTS, PLAYLIST_DETAIL, SONGS, LIKED, ARTISTS, ARTIST_DETAIL, ALBUMS, ALBUM_DETAIL
}

@Composable
internal fun LibraryScreen(
    tracks: List<AudioTrack>,
    playlistOnlineTracks: Map<String, AudioTrack>,
    playlists: List<UserPlaylist>,
    selectedPlaylistId: String?,
    onSelectPlaylist: (String?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onRenamePlaylistClick: (UserPlaylist) -> Unit,
    onDeletePlaylistClick: (UserPlaylist) -> Unit,
    onRemoveTrackFromPlaylist: (String, AudioTrack) -> Unit,
    currentTrackId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    listState: LazyListState,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    var destination by remember { mutableStateOf<LibraryDestination>(LibraryDestination.ROOT) }
    var selectedPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    val playlistTracksByKey = remember(tracks, playlistOnlineTracks) {
        tracks.associateBy { it.playlistKey() } + playlistOnlineTracks
    }

    val selected = selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } } ?: selectedPlaylist
    if (selected != null && destination == LibraryDestination.ROOT) {
        destination = LibraryDestination.PLAYLIST_DETAIL
    }

    val gridState = rememberLazyGridState()
    val listState2 = rememberLazyListState()
    val returnToLibraryRoot = {
        selectedPlaylist = null
        selectedArtist = null
        selectedAlbum = null
        onSelectPlaylist(null)
        destination = LibraryDestination.ROOT
    }
    BackHandler(enabled = destination != LibraryDestination.ROOT) {
        returnToLibraryRoot()
    }

    when (destination) {
        LibraryDestination.ROOT -> LibraryRoot(
            tracks = tracks,
            playlists = playlists,
            bottomPadding = bottomPadding,
            listState = listState2,
            onPlaylists = { destination = LibraryDestination.PLAYLISTS },
            onSongs = { destination = LibraryDestination.SONGS },
            onArtists = { destination = LibraryDestination.ARTISTS },
            onAlbums = { destination = LibraryDestination.ALBUMS },
            onLiked = { destination = LibraryDestination.LIKED },
            onCreatePlaylist = onCreatePlaylistClick,
            onOpenSettings = onOpenSettings,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue
        )
        LibraryDestination.PLAYLISTS -> LibraryPlaylists(
            playlists = playlists,
            tracksByKey = playlistTracksByKey,
            bottomPadding = bottomPadding,
            listState = listState2,
            onBack = returnToLibraryRoot,
            onOpen = { playlist -> selectedPlaylist = playlist; onSelectPlaylist(playlist.id); destination = LibraryDestination.PLAYLIST_DETAIL },
            onCreate = onCreatePlaylistClick,
            onRename = onRenamePlaylistClick,
            onDelete = onDeletePlaylistClick,
            onRemoveTrack = { playlist, track -> onRemoveTrackFromPlaylist(playlist.id, track) },
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue
        )
        LibraryDestination.PLAYLIST_DETAIL -> if (selected != null) {
            PlaylistDetailView(
                playlist = selected,
                tracksByKey = playlistTracksByKey,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                bottomPadding = bottomPadding,
                onBack = { selectedPlaylist = null; onSelectPlaylist(null); destination = LibraryDestination.PLAYLISTS },
                onPlayAll = { list -> list.firstOrNull()?.let { onPlay(list, it) } },
                onPlayTrack = { list, track -> onPlay(list, track) },
                onRemoveTrack = { track -> onRemoveTrackFromPlaylist(selected.id, track) },
                onRename = { onRenamePlaylistClick(selected) },
                onDelete = { onDeletePlaylistClick(selected) }
            )
        } else {
            LibraryRoot(
                tracks = tracks,
                playlists = playlists,
                bottomPadding = bottomPadding,
                listState = listState2,
                onPlaylists = { destination = LibraryDestination.PLAYLISTS },
                onSongs = { destination = LibraryDestination.SONGS },
                onArtists = { destination = LibraryDestination.ARTISTS },
                onAlbums = { destination = LibraryDestination.ALBUMS },
                onLiked = { destination = LibraryDestination.LIKED },
                onCreatePlaylist = onCreatePlaylistClick,
                onOpenSettings = onOpenSettings,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                onPlay = onPlay,
                onToggleLike = onToggleLike,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue
            )
        }
        LibraryDestination.SONGS -> LibrarySongs(
            tracks = tracks,
            bottomPadding = bottomPadding,
            listState = listState2,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onBack = { destination = LibraryDestination.ROOT }
        )
        LibraryDestination.LIKED -> LibrarySongs(
            tracks = tracks.filter { it.liked },
            bottomPadding = bottomPadding,
            listState = listState2,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onBack = { destination = LibraryDestination.ROOT }
        )
        LibraryDestination.ARTISTS -> LibraryArtists(
            tracks = tracks,
            bottomPadding = bottomPadding,
            listState = listState2,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onBack = { destination = LibraryDestination.ROOT },
            onSelectArtist = { selectedArtist = it; destination = LibraryDestination.ARTIST_DETAIL }
        )
        LibraryDestination.ARTIST_DETAIL -> LibrarySongs(
            tracks = tracks.filter { it.artist == selectedArtist },
            title = selectedArtist ?: "Artist",
            bottomPadding = bottomPadding,
            listState = listState2,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onBack = { destination = LibraryDestination.ARTISTS }
        )
        LibraryDestination.ALBUMS -> LibraryAlbums(
            tracks = tracks,
            bottomPadding = bottomPadding,
            gridState = gridState,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onBack = { destination = LibraryDestination.ROOT },
            onSelectAlbum = { selectedAlbum = it; destination = LibraryDestination.ALBUM_DETAIL }
        )
        LibraryDestination.ALBUM_DETAIL -> LibrarySongs(
            tracks = tracks.filter { it.album == selectedAlbum },
            title = selectedAlbum ?: "Album",
            bottomPadding = bottomPadding,
            listState = listState2,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onPlay = onPlay,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onBack = { destination = LibraryDestination.ALBUMS }
        )
    }
}

@Composable
private fun LibraryRoot(
    tracks: List<AudioTrack>,
    playlists: List<UserPlaylist>,
    bottomPadding: Dp,
    listState: LazyListState,
    onPlaylists: () -> Unit,
    onSongs: () -> Unit,
    onArtists: () -> Unit,
    onAlbums: () -> Unit,
    onLiked: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    currentTrackId: String?,
    isPlaying: Boolean,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    val recent = tracks.reversed().take(12)
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 18.dp)
            .clipToBounds(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "library_header", contentType = "library_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Library",
                    color = Color.White,
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = PocketIcons.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        item(key = "library_groups", contentType = "library_groups") {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Spacer(Modifier.height(6.dp))
                LibraryGroupRow(icon = PocketIcons.PlaylistPlay, label = "Playlists", count = playlists.size, onClick = onPlaylists)
                LibraryGroupRow(icon = PocketIcons.music, label = "Artists", count = tracks.map { it.artist }.distinct().size, onClick = onArtists)
                LibraryGroupRow(icon = PocketIcons.album, label = "Albums", count = tracks.map { it.album }.filter { it.isNotBlank() }.distinct().size, onClick = onAlbums)
                LibraryGroupRow(icon = PocketIcons.MusicNote, label = "Songs", count = tracks.size, onClick = onSongs)
                LibraryGroupRow(icon = PocketIcons.Favorite, label = "Liked", count = tracks.count { it.liked }, onClick = onLiked)
            }
        }
        item(key = "recent_header", contentType = "recent_header") {
            Text(
                text = "Recently Added",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 10.dp, bottom = 0.dp)
            )
        }
        itemsIndexed(
            items = recent.chunked(2),
            key = { index, row -> "recent_row_${row.firstOrNull()?.id ?: index}" },
            contentType = { _, _ -> "recent_item" }
        ) { _, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LibraryGridCard(track = row.getOrNull(0), onPlay = { row.firstOrNull()?.let { onPlay(recent, it) } })
                LibraryGridCard(track = row.getOrNull(1), onPlay = { row.getOrNull(1)?.let { onPlay(recent, it) } })
            }
        }
    }
}

@Composable
private fun LibraryGroupRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(16.dp))
            .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(horizontal = 2.dp, vertical = 5.dp)
        , verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).background(Color.White.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text = label, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text(text = "$count", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelMedium)
        Icon(imageVector = PocketIcons.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LibraryGridCard(
    track: AudioTrack?,
    onPlay: () -> Unit
) {
    if (track == null) {
        Spacer(Modifier.width(0.dp))
        return
    }
    Box(
        modifier = Modifier
            .width(160.dp)
            .height(160.dp)
            .clickable(onClick = onPlay)
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(18.dp))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
    ) {
        TrackArtwork(
            uri = track.uri,
            size = 132.dp,
            corner = 14.dp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
            isActive = false,
            isPlaying = false
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp, 8.dp, 6.dp, 10.dp)
                .width(144.dp)
            , verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (track.artist.isNotBlank()) track.artist else "Unknown Artist",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LibraryPlaylists(
    playlists: List<UserPlaylist>,
    tracksByKey: Map<String, AudioTrack>,
    bottomPadding: Dp,
    listState: LazyListState,
    onBack: () -> Unit,
    onOpen: (UserPlaylist) -> Unit,
    onCreate: () -> Unit,
    onRename: (UserPlaylist) -> Unit,
    onDelete: (UserPlaylist) -> Unit,
    onRemoveTrack: (UserPlaylist, AudioTrack) -> Unit,
    currentTrackId: String?,
    isPlaying: Boolean,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).clickable(onClick = onBack).background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.ArrowBack, contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(text = "Playlists", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.size(36.dp).clickable(onClick = onCreate).background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.Add, contentDescription = "Buat playlist", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        if (playlists.isEmpty()) {
            Text(text = "Belum ada playlist", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(playlists, key = { it.id }, contentType = { "playlist_row" }) { playlist ->
                    val resolvedTracks = remember(playlist.trackIds, tracksByKey) {
                        playlist.trackIds.mapNotNull { tracksByKey[it] }
                    }
                    LibraryPlaylistRow(
                        playlist = playlist,
                        tracks = resolvedTracks,
                        currentTrackId = currentTrackId,
                        isPlaying = isPlaying,
                        onOpen = onOpen,
                        onRename = onRename,
                        onDelete = onDelete,
                        onRemoveTrack = { track -> onRemoveTrack(playlist, track) },
                        onPlay = onPlay,
                        onToggleLike = onToggleLike,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaylistRow(
    playlist: UserPlaylist,
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onOpen: (UserPlaylist) -> Unit,
    onRename: (UserPlaylist) -> Unit,
    onDelete: (UserPlaylist) -> Unit,
    onRemoveTrack: (AudioTrack) -> Unit,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = { onOpen(playlist) })
            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(18.dp))
            .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .padding(12.dp)
        , verticalAlignment = Alignment.CenterVertically
    ) {
        val cover = tracks.firstOrNull()
        if (cover != null) {
            TrackArtwork(cover.uri, 52.dp, 12.dp, artworkUrl = cover.artworkUrl)
        } else {
            Box(
                modifier = Modifier.size(52.dp).background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.PlaylistPlay, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = playlist.name,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${tracks.size} lagu",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium
            )
        }
        Spacer(Modifier.weight(1f))
        Icon(imageVector = PocketIcons.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LibrarySongs(
    tracks: List<AudioTrack>,
    title: String = "Songs",
    bottomPadding: Dp,
    listState: LazyListState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clickable(onClick = onBack).background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.ArrowBack, contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(text = title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
        if (tracks.isEmpty()) {
            Text(text = "Belum ada lagu", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(tracks, key = { it.id }, contentType = { "song_row" }) { track ->
                    val isActive = track.id == currentTrackId
                    LibrarySongRow(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        onPlay = { onPlay(tracks, track) },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySongRow(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .background(if (isActive) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f), CircleShape)
            .border(if (isActive) 0.9.dp else 0.7.dp, Color.White.copy(alpha = if (isActive) 0.32f else 0.16f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
        , verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(uri = track.uri, size = 42.dp, corner = 12.dp, isActive = isActive, isPlaying = isPlaying)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (track.artist.isNotBlank()) track.artist else "Unknown Artist",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = if (track.liked) PocketIcons.Favorite else PocketIcons.heartOutline,
            contentDescription = "Like",
            tint = Color.White,
            modifier = Modifier.size(22.dp).clickable(onClick = { onToggleLike() })
        )
    }
}

@Composable
private fun LibraryArtists(
    tracks: List<AudioTrack>,
    bottomPadding: Dp,
    listState: LazyListState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onBack: () -> Unit,
    onSelectArtist: (String) -> Unit
) {
    val artists = tracks.map { it.artist }.filter { it.isNotBlank() }.distinct()
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clickable(onClick = onBack).background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.ArrowBack, contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(text = "Artists", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
        if (artists.isEmpty()) {
            Text(text = "Belum ada artis", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(artists, key = { it }, contentType = { "artist_row" }) { artist ->
                    val artistTracks = tracks.filter { it.artist == artist }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = { onSelectArtist(artist) })
                            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(18.dp))
                            .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                            .padding(12.dp)
                        , verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).background(Color.White.copy(alpha = 0.10f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = PocketIcons.music, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = artist,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${artistTracks.size} lagu",
                                color = Color.White.copy(alpha = 0.55f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Icon(imageVector = PocketIcons.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryAlbums(
    tracks: List<AudioTrack>,
    bottomPadding: Dp,
    gridState: LazyGridState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onPlay: (List<AudioTrack>, AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onBack: () -> Unit,
    onSelectAlbum: (String) -> Unit
) {
    val albums = tracks.map { Pair(it.album, it) }
        .filter { it.first.isNotBlank() }
        .groupBy { it.first }
        .map { it.key to it.value.map { it.second }.distinctBy { it.id } }
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clickable(onClick = onBack).background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.ArrowBack, contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(text = "Albums", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
        if (albums.isEmpty()) {
            Text(text = "Belum ada album", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                gridItems(albums, key = { it.first }, contentType = { "album_item" }) { (albumName, albumTracks) ->
                    Box(
                        modifier = Modifier
                            .width(160.dp)
                            .height(200.dp)
                            .clickable(onClick = { onSelectAlbum(albumName) })
                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(18.dp))
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    ) {
                        val cover = albumTracks.firstOrNull()
                        cover?.let {
                            TrackArtwork(
                                uri = it.uri,
                                size = 132.dp,
                                corner = 14.dp,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                                isActive = false,
                                isPlaying = false
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp, 8.dp, 6.dp, 10.dp)
                                .width(144.dp)
                            , verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = albumName,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${albumTracks.size} lagu",
                                color = Color.White.copy(alpha = 0.55f),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaceholder(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clickable(onClick = onBack).background(Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = PocketIcons.ArrowBack, contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(text = title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(24.dp))
        Text(text = subtitle, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
    }
}
