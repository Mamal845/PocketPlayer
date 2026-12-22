package com.example.pocketplayer

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale

private data class Track(val id: Long, val title: String, val artist: String, val uri: android.net.Uri, val format: String, var liked: Boolean = false)
private val Glass = RoundedCornerShape(22.dp)
private fun Modifier.glassSurface() = clip(Glass).background(Brush.linearGradient(listOf(Color.White.copy(.16f), Color.White.copy(.04f)))).border(1.dp, Color.White.copy(.14f), Glass)

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); player = ExoPlayer.Builder(this).build(); setContent { PocketApp(player) } }
    override fun onDestroy() { player.release(); super.onDestroy() }
}

@Composable private fun PocketApp(player: ExoPlayer) {
    val context = LocalContext.current
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var tab by remember { mutableIntStateOf(0) }; var selected by remember { mutableStateOf<Track?>(null) }; var query by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { tracks = tracks + Track(it.hashCode().toLong(), it.lastPathSegment ?: "Picked audio", "Local file", it, "audio") } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) tracks = scan(context) }
    fun scanNow() { if (android.os.Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.READ_MEDIA_AUDIO) else permission.launch(Manifest.permission.READ_EXTERNAL_STORAGE) }
    MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = Color(0xff171717), primary = Color(0xffb9f6ca))) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text("PocketPlayer", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(18.dp))
                when (tab) {
                    0 -> Home(tracks, ::scanNow, { picker.launch(arrayOf("audio/*")) }, { selected = it })
                    1 -> Library(tracks, { t -> tracks = tracks.map { if (it.id == t.id) it.copy(liked = !it.liked) else it } }, { selected = it })
                    else -> Search(query, { query = it }, tracks.filter { "${it.title} ${it.artist} ${it.format}".contains(query, true) }, { selected = it })
                }
            }
            selected?.let { FullPlayer(it, player) { selected = null } }
            NavigationBar(Modifier.align(Alignment.BottomCenter).padding(16.dp).glassSurface(), containerColor = Color.Transparent) { listOf("Home", "Library", "Search").forEachIndexed { i, label -> NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(if (i == 0) Icons.Default.Home else if (i == 1) Icons.Default.LibraryMusic else Icons.Default.Search, label) }, label = { Text(label) }) } }
        }
    }
}

@Composable private fun Home(tracks: List<Track>, scan: () -> Unit, pick: () -> Unit, play: (Track) -> Unit) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Button(onClick = scan) { Text("Scan") }; OutlinedButton(onClick = pick) { Text("Pick") } }; Spacer(Modifier.height(16.dp)); TrackList(tracks, play) }
@Composable private fun Library(tracks: List<Track>, toggle: (Track) -> Unit, play: (Track) -> Unit) { var liked by remember { mutableStateOf(false) }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(!liked, { liked = false }, label = { Text("All") }); FilterChip(liked, { liked = true }, label = { Text("Liked") }) }; Spacer(Modifier.height(12.dp)); TrackList(if (liked) tracks.filter { it.liked } else tracks, play, toggle) }
@Composable private fun Search(query: String, setQuery: (String) -> Unit, tracks: List<Track>, play: (Track) -> Unit) { OutlinedTextField(query, setQuery, Modifier.fillMaxWidth(), placeholder = { Text("Title, artist, format") }, singleLine = true); Spacer(Modifier.height(12.dp)); TrackList(tracks, play) }
@Composable private fun TrackList(tracks: List<Track>, play: (Track) -> Unit, toggle: ((Track) -> Unit)? = null) { if (tracks.isEmpty()) Text("No audio found", color = Color.Gray) else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) { items(tracks, key = { it.id }) { t -> Row(Modifier.fillMaxWidth().glassSurface().clickable { play(t) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(t.title, color = Color.White, fontWeight = FontWeight.SemiBold); Text("${t.artist} · ${t.format.uppercase(Locale.ROOT)}", color = Color.Gray) }; toggle?.let { IconButton({ it(t) }) { Icon(if (t.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Like", tint = if (t.liked) Color.Red else Color.White) } } } } } }

@Composable private fun FullPlayer(track: Track, player: ExoPlayer, close: () -> Unit) { var playing by remember { mutableStateOf(false) }; Column(Modifier.fillMaxSize().background(Color.Black).padding(24.dp), verticalArrangement = Arrangement.Bottom) { IconButton(close) { Icon(Icons.Default.KeyboardArrowDown, "Close", tint = Color.White) }; Spacer(Modifier.weight(1f)); Text(track.title, color = Color.White, style = MaterialTheme.typography.headlineSmall); Text(track.artist, color = Color.Gray); Slider(value = 0.35f, onValueChange = {}, modifier = Modifier.padding(top = 20.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) { IconButton({}) { Icon(Icons.Default.Shuffle, "Shuffle", tint = Color.White) }; IconButton({}) { Icon(Icons.Default.SkipPrevious, "Previous", tint = Color.White) }; IconButton({ if (playing) player.pause() else { player.setMediaItem(MediaItem.fromUri(track.uri)); player.prepare(); player.play() }; playing = !playing }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(48.dp)) }; IconButton({}) { Icon(Icons.Default.SkipNext, "Next", tint = Color.White) }; IconButton({}) { Icon(Icons.Default.RepeatOne, "Repeat", tint = Color.White) } } } }

private fun scan(context: android.content.Context): List<Track> { val out = mutableListOf<Track>(); val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.MIME_TYPE); context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} ASC")?.use { c -> while (c.moveToNext()) { val id = c.getLong(0); out += Track(id, c.getString(1) ?: "Unknown", c.getString(2) ?: "Unknown artist", ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id), c.getString(3)?.substringAfter('/') ?: "audio") } }; return out }
