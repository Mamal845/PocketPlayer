package com.example.pocketplayer

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

private data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val uri: Uri,
    val format: String,
    val durationMs: Long,
    val liked: Boolean = false
)

private val AccentSky = Color(0xFF7DD3FC)
private val GlowBlue = Color(0xFF38BDF8)
private val GlowViolet = Color(0xFFA78BFA)
private val FrostedSurface = Color(0xE0111116)
private val GlassCardShape = RoundedCornerShape(22.dp)
private val PillShape = CircleShape

private val NonMusicKeywords = listOf(
    "Recordings",
    "SoundRecorder",
    "Voice",
    "Call",
    "WhatsApp",
    "Telegram"
)
private val TimestampNameRegex = Regex("""^\d{8}_\d{6}$""")

private val ArtworkPalettes = listOf(
    listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)),
    listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)),
    listOf(Color(0xFF14B8A6), Color(0xFF38BDF8)),
    listOf(Color(0xFF6366F1), Color(0xFF38BDF8)),
    listOf(Color(0xFFA855F7), Color(0xFF3B82F6)),
    listOf(Color(0xFF06B6D4), Color(0xFF8B5CF6))
)

private fun artworkColorsFor(id: Long): List<Color> {
    val idx = (abs(id) % ArtworkPalettes.size).toInt()
    return ArtworkPalettes[idx]
}

private fun Modifier.glassCard(
    shape: Shape = GlassCardShape,
    active: Boolean = false
): Modifier = clip(shape)
    .background(
        Brush.linearGradient(
            if (active) {
                listOf(
                    AccentSky.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.05f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.11f),
                    Color.White.copy(alpha = 0.03f)
                )
            }
        )
    )
    .border(
        width = 1.dp,
        color = if (active) AccentSky.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
        shape = shape
    )

private fun Modifier.frostedGlass(shape: Shape = GlassCardShape): Modifier = clip(shape)
    .background(FrostedSurface)
    .background(
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.02f)
            )
        )
    )
    .border(1.dp, Color.White.copy(alpha = 0.15f), shape)

private fun Modifier.pressScale(targetScale: Float = 0.94f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val allUp = event.changes.all { !it.pressed }
                    val scrollIntercepted = event.changes.any { it.isConsumed && it.positionChanged() }
                } while (!allUp && !scrollIntercepted)
                pressed = false
            }
        }
}

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        player = ExoPlayer.Builder(this).build()
        setContent { PocketApp(player) }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
private fun PocketApp(player: ExoPlayer) {
    val context = LocalContext.current
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var tab by remember { mutableIntStateOf(0) }
    var currentTrackId by remember { mutableStateOf<Long?>(null) }
    var fullPlayerOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    val currentTrack = remember(tracks, currentTrackId) {
        tracks.firstOrNull { it.id == currentTrackId }
    }

    fun playTrack(track: Track) {
        if (currentTrackId == track.id) {
            if (player.isPlaying) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                    player.setMediaItem(MediaItem.fromUri(track.uri))
                    player.prepare()
                }
                player.play()
            }
            return
        }
        currentTrackId = track.id
        positionMs = 0L
        durationMs = track.durationMs
        player.setMediaItem(MediaItem.fromUri(track.uri))
        player.prepare()
        player.play()
    }

    fun stepTrack(delta: Int) {
        if (tracks.isEmpty()) return
        val curIdx = tracks.indexOfFirst { it.id == currentTrackId }
        val nextTrack = if (shuffleEnabled && tracks.size > 1) {
            tracks.filter { it.id != currentTrackId }.random()
        } else if (curIdx == -1) {
            tracks.first()
        } else {
            val nextIdx = (curIdx + delta + tracks.size) % tracks.size
            tracks[nextIdx]
        }
        playTrack(nextTrack)
    }

    fun toggleLike(track: Track) {
        tracks = tracks.map { if (it.id == track.id) it.copy(liked = !it.liked) else it }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val d = player.duration
                    if (d > 0L) durationMs = d
                } else if (playbackState == Player.STATE_ENDED) {
                    if (repeatOne) {
                        player.seekTo(0L)
                        player.play()
                    } else {
                        stepTrack(1)
                    }
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(currentTrackId, isPlaying) {
        while (currentTrackId != null) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            if (d > 0L) durationMs = d
            delay(if (isPlaying) 250L else 600L)
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            tracks = scanMediaStore(context)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { pickedUri ->
            val picked = readPickedTrack(context, pickedUri)
            if (tracks.none { it.uri == pickedUri }) {
                tracks = listOf(picked) + tracks
            }
            playTrack(picked)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            tracks = scanMediaStore(context)
        }
    }

    fun scanNow() {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            tracks = scanMediaStore(context)
        } else {
            permissionLauncher.launch(audioPermission)
        }
    }

    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = navInsetBottom + if (currentTrack != null) 192.dp else 112.dp

    BackHandler(enabled = fullPlayerOpen) {
        fullPlayerOpen = false
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Color.Black,
            surface = Color(0xFF111116),
            primary = AccentSky,
            onPrimary = Color.Black
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(
                                GlowBlue.copy(alpha = 0.18f),
                                GlowViolet.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.22f, size.height * 0.06f),
                            radius = size.width * 0.95f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(
                                GlowViolet.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.14f),
                            radius = size.width * 0.7f
                        )
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp)
            ) {
                TopHeader(
                    trackCount = tracks.size,
                    onScan = ::scanNow,
                    onPick = { picker.launch(arrayOf("audio/*")) }
                )

                Spacer(Modifier.height(14.dp))

                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 16 })
                            .togetherWith(fadeOut(tween(140)))
                    },
                    label = "tabTransition"
                ) { currentTab ->
                    when (currentTab) {
                        0 -> HomeTab(
                            tracks = tracks,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            bottomPadding = listBottomPadding,
                            onScan = ::scanNow,
                            onPick = { picker.launch(arrayOf("audio/*")) },
                            onPlay = ::playTrack,
                            onToggleLike = ::toggleLike
                        )

                        1 -> LibraryTab(
                            tracks = tracks,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            bottomPadding = listBottomPadding,
                            onPlay = ::playTrack,
                            onToggleLike = ::toggleLike
                        )

                        else -> SearchTab(
                            query = query,
                            setQuery = { query = it },
                            tracks = tracks.filter {
                                "${it.title} ${it.artist} ${it.format}".contains(query, ignoreCase = true)
                            },
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            bottomPadding = listBottomPadding,
                            onPlay = ::playTrack,
                            onToggleLike = ::toggleLike
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = currentTrack != null && !fullPlayerOpen,
                    enter = slideInVertically(
                        animationSpec = spring<IntOffset>(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { it }
                    ) + fadeIn(tween(200)),
                    exit = slideOutVertically(
                        animationSpec = spring<IntOffset>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        targetOffsetY = { it }
                    ) + fadeOut(tween(150))
                ) {
                    currentTrack?.let { track ->
                        val effectiveDuration = durationMs.takeIf { it > 0L } ?: track.durationMs.coerceAtLeast(1L)
                        val progress = (positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
                        MiniPlayerCard(
                            track = track,
                            isPlaying = isPlaying,
                            progress = progress,
                            onOpen = { fullPlayerOpen = true },
                            onTogglePlay = { playTrack(track) },
                            onNext = { stepTrack(1) }
                        )
                    }
                }

                LiquidGlassNavBar(
                    selectedTab = tab,
                    onSelectTab = { tab = it }
                )
            }

            AnimatedVisibility(
                visible = fullPlayerOpen && currentTrack != null,
                enter = slideInVertically(
                    animationSpec = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialOffsetY = { it }
                ) + fadeIn(tween(220)),
                exit = slideOutVertically(
                    animationSpec = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    targetOffsetY = { it }
                ) + fadeOut(tween(180))
            ) {
                currentTrack?.let { track ->
                    FullPlayerOverlay(
                        track = track,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs.takeIf { it > 0L } ?: track.durationMs,
                        shuffleEnabled = shuffleEnabled,
                        repeatOne = repeatOne,
                        onClose = { fullPlayerOpen = false },
                        onTogglePlay = { playTrack(track) },
                        onPrevious = { stepTrack(-1) },
                        onNext = { stepTrack(1) },
                        onSeek = { targetMs ->
                            player.seekTo(targetMs)
                            positionMs = targetMs
                        },
                        onToggleShuffle = { shuffleEnabled = !shuffleEnabled },
                        onToggleRepeat = { repeatOne = !repeatOne },
                        onToggleLike = { toggleLike(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TopHeader(
    trackCount: Int,
    onScan: () -> Unit,
    onPick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(AccentSky.copy(alpha = 0.28f), GlowViolet.copy(alpha = 0.24f))
                        )
                    )
                    .border(1.dp, AccentSky.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "PocketPlayer",
                    tint = AccentSky,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "PocketPlayer",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = if (trackCount > 0) "$trackCount music tracks" else "Local lossless & audio",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.58f),
                    maxLines = 1
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPillButton(
                label = "Scan",
                icon = Icons.Rounded.Refresh,
                accent = true,
                onClick = onScan
            )
            GlassPillButton(
                label = "Pick",
                icon = Icons.Rounded.FolderOpen,
                accent = false,
                onClick = onPick
            )
        }
    }
}

@Composable
private fun GlassPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .pressScale(0.94f)
            .clip(PillShape)
            .background(
                if (accent) AccentSky.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = 1.dp,
                color = if (accent) AccentSky.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.16f),
                shape = PillShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (accent) AccentSky else Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = if (accent) AccentSky else Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HomeTab(
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onPlay: (Track) -> Unit,
    onToggleLike: (Track) -> Unit
) {
    if (tracks.isEmpty()) {
        EmptyStateCard(
            title = "No music loaded yet",
            subtitle = "Scan your device music library or pick an audio file directly.",
            actionLabel = "Scan Library",
            secondaryLabel = "Pick File",
            onAction = onScan,
            onSecondary = onPick
        )
        return
    }

    val quickPicks = tracks.take(6)
    val quickRows = quickPicks.chunked(3)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        item(key = "quick_pick_header") {
            Text(
                text = "Quick Pick",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
            )
        }

        items(quickRows.size, key = { "quick_row_$it" }) { rowIdx ->
            val rowTracks = quickRows[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowTracks.forEach { track ->
                    val isActive = track.id == currentTrackId
                    QuickPickTile(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        modifier = Modifier.weight(1f),
                        onClick = { onPlay(track) }
                    )
                }
                repeat(3 - rowTracks.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        item(key = "all_tracks_header") {
            Text(
                text = "All Tracks",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
            )
        }

        items(tracks, key = { it.id }) { track ->
            val isActive = track.id == currentTrackId
            TrackRowCard(
                track = track,
                isActive = isActive,
                isPlaying = isActive && isPlaying,
                onPlay = { onPlay(track) },
                onToggleLike = { onToggleLike(track) }
            )
        }
    }
}

@Composable
private fun QuickPickTile(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .pressScale(0.94f)
            .glassCard(shape = RoundedCornerShape(18.dp), active = isActive)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkThumb(
                trackId = track.id,
                isActive = isActive,
                isPlaying = isPlaying,
                size = 34.dp,
                corner = 10.dp
            )
            FormatBadge(format = track.format, active = isActive)
        }
        Column {
            Text(
                text = track.title,
                color = if (isActive) AccentSky else Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = Color.White.copy(alpha = 0.56f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LibraryTab(
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onPlay: (Track) -> Unit,
    onToggleLike: (Track) -> Unit
) {
    var likedOnly by remember { mutableStateOf(false) }
    val displayed = if (likedOnly) tracks.filter { it.liked } else tracks

    Column(modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassFilterPill(
                label = "All (${tracks.size})",
                selected = !likedOnly,
                onClick = { likedOnly = false }
            )
            GlassFilterPill(
                label = "Liked (${tracks.count { it.liked }})",
                selected = likedOnly,
                onClick = { likedOnly = true }
            )
        }

        Spacer(Modifier.height(12.dp))

        if (displayed.isEmpty()) {
            EmptyStateCard(
                title = if (likedOnly) "No liked tracks" else "Library is empty",
                subtitle = if (likedOnly) "Tap the heart on any track to keep favorites here." else "Tap Scan in the top bar to load music from your device."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(displayed, key = { it.id }) { track ->
                    val isActive = track.id == currentTrackId
                    TrackRowCard(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        onPlay = { onPlay(track) },
                        onToggleLike = { onToggleLike(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .pressScale(0.94f)
            .clip(PillShape)
            .background(if (selected) AccentSky.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f))
            .border(
                1.dp,
                if (selected) AccentSky.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                PillShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) AccentSky else Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SearchTab(
    query: String,
    setQuery: (String) -> Unit,
    tracks: List<Track>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onPlay: (Track) -> Unit,
    onToggleLike: (Track) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = setQuery,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Search title, artist, or format", color = Color.White.copy(alpha = 0.45f))
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = AccentSky)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { setQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.65f))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentSky.copy(alpha = 0.7f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedContainerColor = Color.White.copy(alpha = 0.06f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AccentSky
            )
        )

        Spacer(Modifier.height(12.dp))

        if (tracks.isEmpty()) {
            EmptyStateCard(
                title = "No matching tracks",
                subtitle = if (query.isBlank()) "Scan your library first to search songs." else "Try a different title, artist, or format."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(tracks, key = { it.id }) { track ->
                    val isActive = track.id == currentTrackId
                    TrackRowCard(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        onPlay = { onPlay(track) },
                        onToggleLike = { onToggleLike(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRowCard(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit
) {
    val titleColor by animateColorAsState(
        targetValue = if (isActive) AccentSky else Color.White,
        animationSpec = tween(220),
        label = "trackTitleColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(0.94f)
            .glassCard(shape = RoundedCornerShape(20.dp), active = isActive)
            .clickable(onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ArtworkThumb(
            trackId = track.id,
            isActive = isActive,
            isPlaying = isPlaying,
            size = 44.dp,
            corner = 13.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = track.title,
                color = titleColor,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FormatBadge(format = track.format, active = isActive)
                Text(
                    text = formatDuration(track.durationMs),
                    color = AccentSky.copy(alpha = if (isActive) 0.9f else 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "· ${track.artist}",
                    color = Color.White.copy(alpha = 0.58f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        IconButton(
            onClick = onToggleLike,
            modifier = Modifier.pressScale(0.94f)
        ) {
            Icon(
                imageVector = if (track.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Like",
                tint = if (track.liked) Color(0xFFFB7185) else Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ArtworkThumb(
    trackId: Long,
    isActive: Boolean,
    isPlaying: Boolean,
    size: Dp,
    corner: Dp
) {
    val palette = remember(trackId) { artworkColorsFor(trackId) }
    val infinite = rememberInfiniteTransition(label = "playingGlow")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                if (isPlaying) {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
            }
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(
                        palette[0].copy(alpha = if (isActive) 0.48f else 0.30f),
                        palette[1].copy(alpha = if (isActive) 0.38f else 0.18f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (isActive) AccentSky.copy(alpha = if (isPlaying) glowAlpha else 0.55f) else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(corner)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isActive) {
            EqualizerBars(isPlaying = isPlaying, color = AccentSky)
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}

@Composable
private fun EqualizerBars(
    isPlaying: Boolean,
    color: Color
) {
    val transition = rememberInfiniteTransition(label = "eqBars")
    val bar1 by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(560, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(490, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )

    val heights = if (isPlaying) listOf(bar1, bar2, bar3) else listOf(0.32f, 0.52f, 0.38f)

    Row(
        modifier = Modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun FormatBadge(format: String, active: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) AccentSky.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.09f))
            .border(
                width = 0.75.dp,
                color = if (active) AccentSky.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = format,
            color = if (active) AccentSky else Color.White.copy(alpha = 0.85f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun MiniPlayerCard(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(0.96f)
            .frostedGlass(GlassCardShape)
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArtworkThumb(
                trackId = track.id,
                isActive = true,
                isPlaying = isPlaying,
                size = 42.dp,
                corner = 12.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = AccentSky,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.format}",
                    color = Color.White.copy(alpha = 0.62f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .pressScale(0.94f)
                        .clip(CircleShape)
                        .background(AccentSky)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .pressScale(0.94f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 8.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(AccentSky, GlowViolet)))
            )
        }
    }
}

@Composable
private fun LiquidGlassNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val items = listOf(
        "Home" to Icons.Rounded.Home,
        "Library" to Icons.Rounded.LibraryMusic,
        "Search" to Icons.Rounded.Search
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .frostedGlass(PillShape)
            .padding(4.dp)
    ) {
        val tabWidth = maxWidth / items.size
        val pillOffset by animateDpAsState(
            targetValue = tabWidth * selectedTab,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "navPillOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(PillShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            AccentSky.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(1.dp, AccentSky.copy(alpha = 0.42f), PillShape)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { index, (label, icon) ->
                val selected = index == selectedTab
                val contentColor by animateColorAsState(
                    targetValue = if (selected) AccentSky else Color.White.copy(alpha = 0.65f),
                    animationSpec = tween(200),
                    label = "navTint_$index"
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(PillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(index) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPlayerOverlay(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatOne: Boolean,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit
) {
    val palette = remember(track.id) { artworkColorsFor(track.id) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val sliderFraction = draggingFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            palette[0].copy(alpha = 0.28f),
                            palette[1].copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.width * 0.95f
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .pressScale(0.94f)
                        .glassCard(CircleShape)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White)
                }

                FormatBadge(format = track.format, active = true)

                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier
                        .pressScale(0.94f)
                        .glassCard(CircleShape)
                ) {
                    Icon(
                        imageVector = if (track.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (track.liked) Color(0xFFFB7185) else Color.White
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(230.dp)
                    .glassCard(RoundedCornerShape(36.dp), active = true),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(palette[0].copy(alpha = 0.32f), palette[1].copy(alpha = 0.22f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = AccentSky,
                        modifier = Modifier.size(86.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = track.title,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(16.dp))

            Slider(
                value = sliderFraction,
                onValueChange = { draggingFraction = it },
                onValueChangeFinished = {
                    draggingFraction?.let { fraction ->
                        onSeek((fraction * safeDuration).toLong())
                    }
                    draggingFraction = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = AccentSky,
                    activeTrackColor = AccentSky,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownMs = draggingFraction?.let { (it * safeDuration).toLong() } ?: positionMs
                Text(
                    text = formatDuration(shownMs),
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = formatDuration(durationMs),
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.pressScale(0.94f)) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) AccentSky else Color.White.copy(alpha = 0.6f)
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.pressScale(0.94f)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .pressScale(0.94f)
                        .clip(CircleShape)
                        .background(AccentSky)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.pressScale(0.94f)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onToggleRepeat, modifier = Modifier.pressScale(0.94f)) {
                    Icon(
                        imageVector = if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatOne) AccentSky else Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    secondaryLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onSecondary: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = AccentSky,
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(
                    label = actionLabel,
                    icon = Icons.Rounded.Refresh,
                    accent = true,
                    onClick = onAction
                )
                if (secondaryLabel != null && onSecondary != null) {
                    GlassPillButton(
                        label = secondaryLabel,
                        icon = Icons.Rounded.FolderOpen,
                        accent = false,
                        onClick = onSecondary
                    )
                }
            }
        }
    }
}

private fun formatAudioCodec(raw: String?): String {
    val sub = raw?.substringAfter('/')?.lowercase(Locale.ROOT)?.trim().orEmpty()
    return when {
        sub == "x-wav" || sub == "wav" -> "WAV"
        sub == "mp4" || sub == "m4a" || sub == "x-m4a" || sub == "mp4a-latm" -> "M4A"
        sub == "flac" || sub == "x-flac" -> "FLAC"
        sub == "mpeg" || sub == "mp3" -> "MP3"
        sub.isBlank() -> "AUDIO"
        else -> sub.uppercase(Locale.ROOT).take(6)
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.ROOT, "%02d:%02d", mins, secs)
}

private fun cleanArtistName(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (
        trimmed.isEmpty() ||
        trimmed.equals("<unknown>", ignoreCase = true) ||
        trimmed.equals("unknown", ignoreCase = true)
    ) {
        "Local Audio"
    } else {
        trimmed
    }
}

private fun isNonMusicRecording(path: String, displayName: String, title: String): Boolean {
    val baseName = displayName.substringBeforeLast('.').trim()
    if (TimestampNameRegex.matches(baseName) || TimestampNameRegex.matches(title.trim())) {
        return true
    }
    val haystack = "$path $displayName $title"
    return NonMusicKeywords.any { keyword -> haystack.contains(keyword, ignoreCase = true) }
}

@Suppress("DEPRECATION")
private fun scanMediaStore(context: Context): List<Track> {
    val out = mutableListOf<Track>()
    val projection = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.MIME_TYPE)
        add(MediaStore.Audio.Media.DURATION)
        add(MediaStore.Audio.Media.DISPLAY_NAME)
        add(MediaStore.Audio.Media.DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
    }.toTypedArray()

    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
    val selectionArgs = arrayOf("15000")

    context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        selection,
        selectionArgs,
        "${MediaStore.Audio.Media.TITLE} ASC"
    )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val displayCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
        val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
        val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            -1
        }

        while (cursor.moveToNext()) {
            val duration = cursor.getLong(durationCol)
            if (duration < 15_000L) continue

            val title = cursor.getString(titleCol)?.trim().orEmpty().ifEmpty { "Unknown Title" }
            val displayName = if (displayCol >= 0) cursor.getString(displayCol).orEmpty() else ""
            val dataPath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
            val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
            val fullPath = "$relPath $dataPath"

            if (isNonMusicRecording(fullPath, displayName, title)) continue

            val id = cursor.getLong(idCol)
            val mime = cursor.getString(mimeCol)?.takeIf { it.isNotBlank() }
            val extFallback = displayName.substringAfterLast('.', "")
            val format = formatAudioCodec(mime ?: extFallback)

            out += Track(
                id = id,
                title = title,
                artist = cleanArtistName(cursor.getString(artistCol)),
                uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                format = format,
                durationMs = duration
            )
        }
    }
    return out
}

private fun readPickedTrack(context: Context, uri: Uri): Track {
    var displayName = uri.lastPathSegment ?: "Picked Audio"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) displayName = c.getString(idx) ?: displayName
        }
    }

    var title = displayName.substringBeforeLast('.').ifBlank { displayName }
    var artist: String? = null
    var durationMs = 0L

    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let {
            title = it
        }
        artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }

    val mime = context.contentResolver.getType(uri) ?: displayName.substringAfterLast('.', "")
    return Track(
        id = uri.toString().hashCode().toLong(),
        title = title,
        artist = cleanArtistName(artist),
        uri = uri,
        format = formatAudioCodec(mime),
        durationMs = durationMs
    )
}
