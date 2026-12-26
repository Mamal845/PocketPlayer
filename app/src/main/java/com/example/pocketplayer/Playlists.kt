package com.example.pocketplayer

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Immutable
internal data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String>
)

internal fun AudioTrack.playlistKey(): String = uri.toString()

private const val PLAYLISTS_PREFS = "pocketplayer_playlists"
private const val KEY_PLAYLISTS = "user_playlists_json"

private val PlaylistSurface = Color(0xFF101015)
private val PlaylistSurfaceElevated = Color(0xFF171720)
private val PlaylistBorder = Color.White.copy(alpha = 0.14f)
private val PlaylistAccent = Color(0xFF7DD3FC)
private val PlaylistDanger = Color(0xFFFB7185)
private val PlaylistCardShape = RoundedCornerShape(18.dp)
private val PlaylistDialogShape = RoundedCornerShape(24.dp)

internal fun loadPlaylists(context: Context): List<UserPlaylist> {
    val prefs = context.getSharedPreferences(PLAYLISTS_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_PLAYLISTS, null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        val result = ArrayList<UserPlaylist>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim()
            if (id.isEmpty() || name.isEmpty()) continue
            val tracksJson = obj.optJSONArray("trackIds")
            val trackIds = ArrayList<String>(tracksJson?.length() ?: 0)
            if (tracksJson != null) {
                for (j in 0 until tracksJson.length()) {
                    val key = tracksJson.optString(j).trim()
                    if (key.isNotEmpty() && !trackIds.contains(key)) {
                        trackIds.add(key)
                    }
                }
            }
            result.add(UserPlaylist(id = id, name = name, trackIds = trackIds))
        }
        result
    } catch (_: Exception) {
        emptyList()
    }
}

internal fun savePlaylists(context: Context, playlists: List<UserPlaylist>) {
    val array = JSONArray()
    playlists.forEach { playlist ->
        val obj = JSONObject()
        obj.put("id", playlist.id)
        obj.put("name", playlist.name)
        val trackArray = JSONArray()
        playlist.trackIds.forEach { trackArray.put(it) }
        obj.put("trackIds", trackArray)
        array.put(obj)
    }
    context.getSharedPreferences(PLAYLISTS_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_PLAYLISTS, array.toString())
        .apply()
}

internal fun createPlaylist(
    playlists: List<UserPlaylist>,
    rawName: String
): List<UserPlaylist> = createPlaylistAndReturn(playlists, rawName).first

internal fun createPlaylistAndReturn(
    playlists: List<UserPlaylist>,
    rawName: String
): Pair<List<UserPlaylist>, UserPlaylist?> {
    val cleanName = rawName.trim()
    if (cleanName.isEmpty()) return playlists to null
    val created = UserPlaylist(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        trackIds = emptyList()
    )
    return (playlists + created) to created
}

internal fun renamePlaylist(
    playlists: List<UserPlaylist>,
    playlistId: String,
    rawName: String
): List<UserPlaylist> {
    val cleanName = rawName.trim()
    if (cleanName.isEmpty()) return playlists
    return playlists.map { playlist ->
        if (playlist.id == playlistId) playlist.copy(name = cleanName) else playlist
    }
}

internal fun deletePlaylist(
    playlists: List<UserPlaylist>,
    playlistId: String
): List<UserPlaylist> = playlists.filterNot { it.id == playlistId }

internal fun addTrackToPlaylist(
    playlists: List<UserPlaylist>,
    playlistId: String,
    trackKey: String
): List<UserPlaylist> {
    val cleanKey = trackKey.trim()
    if (cleanKey.isEmpty()) return playlists
    return playlists.map { playlist ->
        if (playlist.id == playlistId && !playlist.trackIds.contains(cleanKey)) {
            playlist.copy(trackIds = playlist.trackIds + cleanKey)
        } else {
            playlist
        }
    }
}

internal fun removeTrackFromPlaylist(
    playlists: List<UserPlaylist>,
    playlistId: String,
    trackKey: String
): List<UserPlaylist> = playlists.map { playlist ->
    if (playlist.id == playlistId) {
        playlist.copy(trackIds = playlist.trackIds.filterNot { it == trackKey })
    } else {
        playlist
    }
}

@Composable
internal fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = name.trim()
    val canSave = trimmed.isNotEmpty()

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PlaylistDialogShape)
                .background(PlaylistSurface)
                .border(0.9.dp, PlaylistBorder, PlaylistDialogShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Playlist name",
                        color = Color.White.copy(alpha = 0.42f)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PlaylistAccent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = PlaylistAccent,
                    focusedContainerColor = Color.White.copy(alpha = 0.04f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.03f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.70f))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(trimmed) },
                    enabled = canSave,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlaylistAccent,
                        contentColor = Color.Black,
                        disabledContainerColor = Color.White.copy(alpha = 0.12f),
                        disabledContentColor = Color.White.copy(alpha = 0.35f)
                    )
                ) {
                    Text(confirmLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun DeletePlaylistConfirmDialog(
    playlistName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PlaylistDialogShape)
                .background(PlaylistSurface)
                .border(0.9.dp, PlaylistBorder, PlaylistDialogShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Delete playlist?",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "\"$playlistName\" will be removed from your playlists. Your audio files will not be deleted.",
                color = Color.White.copy(alpha = 0.70f),
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.70f))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlaylistDanger,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun AddToPlaylistDialog(
    track: AudioTrack,
    playlists: List<UserPlaylist>,
    onCreateNew: () -> Unit,
    onSelectPlaylist: (UserPlaylist) -> Unit,
    onDismiss: () -> Unit
) {
    val trackKey = track.playlistKey()

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PlaylistDialogShape)
                .background(PlaylistSurface)
                .border(0.9.dp, PlaylistBorder, PlaylistDialogShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Add to playlist",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${track.title} · ${track.artist}",
                    color = Color.White.copy(alpha = 0.58f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidClickable(
                        shape = PlaylistCardShape,
                        type = LiquidType.PILL,
                        onClick = onCreateNew
                    )
                    .clip(PlaylistCardShape)
                    .background(PlaylistAccent.copy(alpha = 0.14f))
                    .border(0.8.dp, PlaylistAccent.copy(alpha = 0.35f), PlaylistCardShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = PlaylistAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "New playlist",
                    color = PlaylistAccent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (playlists.isEmpty()) {
                Text(
                    text = "No playlists yet. Create one above to save this song.",
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        val alreadyAdded = playlist.trackIds.contains(trackKey)
                        val countLabel = if (playlist.trackIds.size == 1) "1 song" else "${playlist.trackIds.size} songs"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidClickable(
                                    shape = PlaylistCardShape,
                                    type = LiquidType.CARD,
                                    onClick = { onSelectPlaylist(playlist) }
                                )
                                .clip(PlaylistCardShape)
                                .background(PlaylistSurfaceElevated)
                                .border(
                                    0.7.dp,
                                    if (alreadyAdded) PlaylistAccent.copy(alpha = 0.35f) else PlaylistBorder,
                                    PlaylistCardShape
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlaylistPlay,
                                    contentDescription = null,
                                    tint = if (alreadyAdded) PlaylistAccent else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = countLabel,
                                    color = Color.White.copy(alpha = 0.55f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (alreadyAdded) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Already added",
                                    tint = PlaylistAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = Color.White.copy(alpha = 0.72f))
                }
            }
        }
    }
}

@Composable
internal fun PlaylistsSectionContent(
    playlists: List<UserPlaylist>,
    bottomPadding: Dp,
    onCreateClick: () -> Unit,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onRenamePlaylist: (UserPlaylist) -> Unit,
    onDeletePlaylist: (UserPlaylist) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidClickable(
                    shape = PlaylistCardShape,
                    type = LiquidType.PILL,
                    onClick = onCreateClick
                )
                .clip(PlaylistCardShape)
                .background(PlaylistAccent.copy(alpha = 0.14f))
                .border(0.8.dp, PlaylistAccent.copy(alpha = 0.35f), PlaylistCardShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = PlaylistAccent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Create Playlist",
                color = PlaylistAccent,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(12.dp))

        if (playlists.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PlaylistCardShape)
                    .background(PlaylistSurface)
                    .border(0.8.dp, PlaylistBorder, PlaylistCardShape)
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "No playlists yet",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tap Create Playlist above or use the menu in Now Playing to add songs.",
                        color = Color.White.copy(alpha = 0.60f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    val countLabel = if (playlist.trackIds.size == 1) "1 song" else "${playlist.trackIds.size} songs"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidClickable(
                                shape = PlaylistCardShape,
                                type = LiquidType.CARD,
                                onClick = { onOpenPlaylist(playlist) }
                            )
                            .clip(PlaylistCardShape)
                            .background(PlaylistSurface)
                            .border(0.8.dp, PlaylistBorder, PlaylistCardShape)
                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = PlaylistAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = countLabel,
                                color = Color.White.copy(alpha = 0.56f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        IconButton(
                            onClick = { onRenamePlaylist(playlist) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Rename playlist",
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeletePlaylist(playlist) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete playlist",
                                tint = PlaylistDanger.copy(alpha = 0.82f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaylistDetailView(
    playlist: UserPlaylist,
    allTracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayAll: (List<AudioTrack>) -> Unit,
    onPlayTrack: (List<AudioTrack>, AudioTrack) -> Unit,
    onRemoveTrack: (AudioTrack) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val tracksByKey = remember(allTracks) {
        allTracks.associateBy { it.playlistKey() }
    }
    val resolvedTracks = remember(playlist.trackIds, tracksByKey) {
        playlist.trackIds.mapNotNull { tracksByKey[it] }
    }
    val countLabel = if (resolvedTracks.size == 1) "1 song" else "${resolvedTracks.size} songs"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .liquidClickable(
                        shape = CircleShape,
                        type = LiquidType.ICON,
                        onClick = onBack
                    )
                    .clip(CircleShape)
                    .background(PlaylistSurface)
                    .border(0.8.dp, PlaylistBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to playlists",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = countLabel,
                    color = Color.White.copy(alpha = 0.58f),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Rename playlist",
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete playlist",
                    tint = PlaylistDanger.copy(alpha = 0.90f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (resolvedTracks.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .liquidClickable(
                        shape = RoundedCornerShape(999.dp),
                        type = LiquidType.PILL,
                        onClick = { onPlayAll(resolvedTracks) }
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(PlaylistAccent)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Play All",
                    color = Color.Black,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (resolvedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PlaylistCardShape)
                    .background(PlaylistSurface)
                    .border(0.8.dp, PlaylistBorder, PlaylistCardShape)
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "This playlist is empty",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Open Now Playing and tap ⋮ → Add to playlist to save songs here.",
                        color = Color.White.copy(alpha = 0.60f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(resolvedTracks, key = { it.playlistKey() }) { track ->
                    val isActive = track.id == currentTrackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidClickable(
                                shape = PlaylistCardShape,
                                type = LiquidType.ROW,
                                onClick = { onPlayTrack(resolvedTracks, track) }
                            )
                            .clip(PlaylistCardShape)
                            .background(
                                if (isActive) PlaylistAccent.copy(alpha = 0.14f) else PlaylistSurface
                            )
                            .border(
                                0.8.dp,
                                if (isActive) PlaylistAccent.copy(alpha = 0.42f) else PlaylistBorder,
                                PlaylistCardShape
                            )
                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isActive && isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isActive) PlaylistAccent else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (isActive) PlaylistAccent else Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} · ${track.format}",
                                color = Color.White.copy(alpha = 0.56f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onRemoveTrack(track) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RemoveCircleOutline,
                                contentDescription = "Remove from playlist",
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
