package com.example.pocketplayer

import android.Manifest
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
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
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.animate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import java.util.Locale

internal enum class TrackSource { LOCAL, YOUTUBE }

private enum class SearchMode { LOCAL, ONLINE }

private sealed interface OnlineSearchState {
    data object Idle : OnlineSearchState
    data object Loading : OnlineSearchState
    data object Empty : OnlineSearchState
    data class Success(val tracks: List<AudioTrack>) : OnlineSearchState
    data class Error(val message: String) : OnlineSearchState
}

private fun streamFormatLabel(track: AudioTrack, stream: ResolvedStream? = track.remoteVideoId?.let { OnlineMusicRepository.getCachedStreamShared(it) }): String {
    if (track.source != TrackSource.YOUTUBE) return track.format
    if (stream == null) return "STREAM"
    val mime = stream.mimeType?.lowercase().orEmpty()
    val base = when {
        mime.contains("webm") || mime.contains("opus") -> "OPUS"
        mime.contains("mp4") || mime.contains("mp4a") || mime.contains("aac") -> "M4A"
        else -> return "STREAM"
    }
    return stream.bitrateKbps?.takeIf { it > 0 }?.let { "$base · $it kbps" } ?: base
}

@Immutable
internal data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val uri: Uri,
    val format: String,
    val durationMs: Long,
    val liked: Boolean = false,
    val source: TrackSource = TrackSource.LOCAL,
    val remoteVideoId: String? = null,
    val artworkUrl: String? = null
)

private data class QueueEntry(
    val uid: Long,
    val track: AudioTrack
)

private val IosSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 300f)
private val IosSpringDp = spring<Dp>(dampingRatio = 0.86f, stiffness = 320f)
private val IosSpringOffset = spring<IntOffset>(dampingRatio = 0.88f, stiffness = 280f)

private val AccentSky = Color.White
private val CardShape = RoundedCornerShape(22.dp)
private val LiquidCardShape = RoundedCornerShape(28.dp)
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

private val KeepGoingScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
    startY = 60f
)

private val QuickPickFill = Color.White.copy(alpha = 0.06f)
private val QuickPickRim = Color.White.copy(alpha = 0.16f)
private val QuickPickActiveRim = Color.White.copy(alpha = 0.35f)
private val QuickPickScrim = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
    startY = 90f
)

internal enum class LiquidType {
    ICON, CARD, ROW, PILL
}

private class LiquidOutlineCache {
    var size: Size = Size.Unspecified
    var layoutDirection: LayoutDirection? = null
    var shape: Shape? = null
    var densityValue: Float = -1f
    var outline: Outline? = null
}

private val LiquidIconPressSpec = spring<Float>(
    dampingRatio = 0.85f,
    stiffness = 3500f
)
private val LiquidIconReleaseSpec = spring<Float>(
    dampingRatio = 0.70f,
    stiffness = 1200f
)
private val LiquidCardPressSpec = spring<Float>(
    dampingRatio = 0.88f,
    stiffness = 3500f
)
private val LiquidCardReleaseSpec = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = 1200f
)
private val LiquidPillPressSpec = spring<Float>(
    dampingRatio = 0.85f,
    stiffness = 3500f
)
private val LiquidPillReleaseSpec = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = 1200f
)

internal fun Modifier.liquidClickable(
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = CircleShape,
    type: LiquidType = LiquidType.ICON,
    enabled: Boolean = true,
    enableHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pressProgress = remember { Animatable(0f) }
    val outlineCache = remember { LiquidOutlineCache() }
    val rimStroke = remember(density) { Stroke(width = with(density) { 1.dp.toPx() }) }
    val dipPx = remember(density, type) {
        val dipDp = when (type) {
            LiquidType.ICON -> 1f
            LiquidType.CARD -> 0.75f
            LiquidType.PILL -> 0.75f
            LiquidType.ROW -> 0.5f
        }
        dipDp * density.density
    }

    val targetScale = when (type) {
        LiquidType.ICON -> 0.95f
        LiquidType.CARD -> 0.97f
        LiquidType.PILL -> 0.97f
        LiquidType.ROW -> 0.975f
    }
    val fillAlpha = when (type) {
        LiquidType.ICON -> 0.14f
        LiquidType.CARD -> 0.06f
        LiquidType.PILL -> 0.09f
        LiquidType.ROW -> 0.06f
    }
    val rimAlpha = when (type) {
        LiquidType.ICON -> 0.34f
        LiquidType.CARD -> 0.22f
        LiquidType.PILL -> 0.26f
        LiquidType.ROW -> 0.18f
    }
    val pressSpec = when (type) {
        LiquidType.ICON -> LiquidIconPressSpec
        LiquidType.CARD, LiquidType.ROW -> LiquidCardPressSpec
        LiquidType.PILL -> LiquidPillPressSpec
    }
    val releaseSpec = when (type) {
        LiquidType.ICON -> LiquidIconReleaseSpec
        LiquidType.CARD, LiquidType.ROW -> LiquidCardReleaseSpec
        LiquidType.PILL -> LiquidPillReleaseSpec
    }

    val currentEnableHaptic by rememberUpdatedState(enableHaptic)
    val currentPressSpec by rememberUpdatedState(pressSpec)
    val currentReleaseSpec by rememberUpdatedState(releaseSpec)

    LaunchedEffect(resolvedInteraction) {
        val minPressDurationMs = 80L
        var pressStartNanos = 0L
        var pressJob: Job? = null
        var releaseJob: Job? = null

        resolvedInteraction.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    releaseJob?.cancel()
                    pressJob?.cancel()
                    pressStartNanos = System.nanoTime()
                    if (currentEnableHaptic) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    pressJob = launch {
                        pressProgress.animateTo(1f, currentPressSpec)
                    }
                }
                is PressInteraction.Release -> {
                    releaseJob?.cancel()
                    releaseJob = launch {
                        val elapsedMs = (System.nanoTime() - pressStartNanos) / 1_000_000L
                        val remainingMs = minPressDurationMs - elapsedMs
                        if (remainingMs > 0L) {
                            delay(remainingMs)
                        }
                        pressJob?.cancel()
                        pressProgress.animateTo(0f, currentReleaseSpec)
                    }
                }
                is PressInteraction.Cancel -> {
                    releaseJob?.cancel()
                    pressJob?.cancel()
                    releaseJob = launch {
                        pressProgress.animateTo(0f, currentReleaseSpec)
                    }
                }
            }
        }
    }

    this
        .graphicsLayer {
            val p = pressProgress.value
            val s = 1f - (1f - targetScale) * p
            scaleX = s
            scaleY = s
            translationY = dipPx * p
        }
        .drawWithContent {
            drawContent()
            val p = pressProgress.value.coerceIn(0f, 1.25f)
            if (p > 0.002f) {
                val cachedOutline = if (
                    outlineCache.outline != null &&
                    outlineCache.size == size &&
                    outlineCache.layoutDirection == layoutDirection &&
                    outlineCache.shape == shape &&
                    outlineCache.densityValue == this.density
                ) {
                    outlineCache.outline!!
                } else {
                    shape.createOutline(size, layoutDirection, this).also { created ->
                        outlineCache.size = size
                        outlineCache.layoutDirection = layoutDirection
                        outlineCache.shape = shape
                        outlineCache.densityValue = this.density
                        outlineCache.outline = created
                    }
                }
                drawOutline(
                    outline = cachedOutline,
                    color = Color.White.copy(alpha = (fillAlpha * p).coerceIn(0f, 1f))
                )
                drawOutline(
                    outline = cachedOutline,
                    color = Color.White.copy(alpha = (rimAlpha * p).coerceIn(0f, 1f)),
                    style = rimStroke
                )
            }
        }
        .clickable(
            interactionSource = resolvedInteraction,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController by mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    mediaController = future.get()
                } catch (_: Exception) {
                }
            },
            ContextCompat.getMainExecutor(this)
        )
        setContent { PocketApp(player = mediaController) }
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        super.onDestroy()
    }
}

@Composable
private fun UpdateDialog(
    manifest: UpdateManifest,
    busy: Boolean,
    onUpdate: () -> Unit,
    onLater: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!manifest.mandatory && !busy) onLater() },
        title = { Text("PocketPlayer ${manifest.versionName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(manifest.changelog.ifBlank { "A new version is available." })
                if (busy) CircularProgressIndicator()
            }
        },
        confirmButton = { Button(onClick = onUpdate, enabled = !busy) { Text(if (busy) "Downloading…" else "Update") } },
        dismissButton = if (manifest.mandatory) null else ({ TextButton(onClick = onLater, enabled = !busy) { Text("Later") } })
    )
}

@Composable
private fun PocketApp(player: Player?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onlineMusicRepository = remember { OnlineMusicRepository() }
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var tracks by remember { mutableStateOf(emptyList<AudioTrack>()) }
    var queue by remember { mutableStateOf(emptyList<QueueEntry>()) }
    var queueDragging by remember { mutableStateOf(false) }
    var currentQueueIndex by remember { mutableIntStateOf(-1) }
    var pinnedRepeatOneIndex by remember { mutableIntStateOf(-1) }
    var nextQueueUid by remember { mutableLongStateOf(1L) }

    var tab by remember { mutableIntStateOf(0) }
    var fullPlayerOpen by remember { mutableStateOf(false) }
    var fullPlayerMounted by remember { mutableStateOf(false) }
    var fullPlayerLyrics by remember { mutableStateOf(false) }
    val playerExpand = remember { Animatable(0f) }
    val miniPlayerBounds = remember { MiniPlayerBoundsHolder() }

    fun closeFullPlayer() {
        if (!fullPlayerOpen) return
        fullPlayerLyrics = false
        fullPlayerOpen = false
    }
    var queueSheetOpen by remember { mutableStateOf(false) }
    var glassSheetOpen by remember { mutableStateOf(false) }
    var glassStyle by remember { mutableStateOf(loadGlassStyle(context)) }
    val glassBackdropState = rememberGlassBackdropState()
    var query by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(SearchMode.LOCAL) }
    var onlineSearchState by remember { mutableStateOf<OnlineSearchState>(OnlineSearchState.Idle) }
    var onlineSearchRetry by remember { mutableIntStateOf(0) }
    var trendingTracks by remember { mutableStateOf(emptyList<AudioTrack>()) }

    fun openFullPlayer() {
        if (fullPlayerMounted) return
        tab = 0
        query = ""
        onlineSearchState = OnlineSearchState.Idle
        miniPlayerBounds.capture()
        fullPlayerMounted = true
        fullPlayerOpen = true
    }

    var isPlaying by remember { mutableStateOf(player?.isPlaying == true) }
    var shuffleEnabled by remember { mutableStateOf(player?.shuffleModeEnabled == true) }
    var repeatMode by remember { mutableIntStateOf(player?.repeatMode ?: Player.REPEAT_MODE_OFF) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    fun showFeedback(msg: String) { toastMessage = msg }
    var playbackRevision by remember { mutableIntStateOf(0) }
    var updateManifest by remember { mutableStateOf<UpdateManifest?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateDownloadId by remember { mutableLongStateOf(INVALID_DOWNLOAD_ID) }
    var updateCompletionCheck by remember { mutableIntStateOf(0) }
    var handledUpdateId by remember { mutableLongStateOf(INVALID_DOWNLOAD_ID) }
    val updateManager = remember { AppUpdateManager(context) }

    var playlists by remember { mutableStateOf(loadPlaylists(context)) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var createAndAddTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var renameTargetPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var deleteTargetPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }

    fun updatePlaylists(next: List<UserPlaylist>) {
        playlists = next
        savePlaylists(context, next)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(query, searchMode, onlineSearchRetry) {
        if (searchMode != SearchMode.ONLINE) {
            onlineSearchState = OnlineSearchState.Idle
            return@LaunchedEffect
        }
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            onlineSearchState = OnlineSearchState.Idle
            return@LaunchedEffect
        }
        delay(400L)
        onlineSearchState = OnlineSearchState.Loading
        val result = onlineMusicRepository.searchSongs(cleanQuery)
        onlineSearchState = result.fold(
            onSuccess = { found ->
                if (found.isEmpty()) OnlineSearchState.Empty else OnlineSearchState.Success(found)
            },
            onFailure = { error -> OnlineSearchState.Error(error.message ?: "Pencarian online gagal") }
        )
    }

    LaunchedEffect(trendingTracks) {
        trendingTracks.take(12).forEach { track ->
            val videoId = track.remoteVideoId ?: return@forEach
            if (OnlineMusicRepository.getCachedStreamShared(videoId) == null) {
                onlineMusicRepository.resolveStream(videoId)
            }
        }
    }

    fun handleUpdateDownload(id: Long) {
        if (id == INVALID_DOWNLOAD_ID || id == handledUpdateId) return
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { updateManager.handleDownload(id) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.w("AppUpdater", "APK validation failed (${error.javaClass.simpleName})")
                UpdateDownloadResult.FAILED
            }
            when (result) {
                UpdateDownloadResult.SUCCESS -> {
                    val file = updateManager.updateFile()
                    if (file != null && updateManager.install(file)) {
                        handledUpdateId = id
                        updateBusy = false
                        updateManifest = null
                    } else {
                        handledUpdateId = INVALID_DOWNLOAD_ID
                        updateBusy = false
                        showFeedback("Cannot open installer; check install permission in Settings")
                    }
                }
                UpdateDownloadResult.PENDING -> Unit
                else -> {
                    if (result != UpdateDownloadResult.CANCELLED) Log.w("AppUpdater", "APK download/validation result: $result")
                    handledUpdateId = id
                    updateBusy = false
                    showFeedback("Update download failed")
                }
            }
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, INVALID_DOWNLOAD_ID)
                if (id == updateManager.currentDownloadId()) handleUpdateDownload(id)
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) updateCompletionCheck++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(updateCompletionCheck) {
        handleUpdateDownload(updateManager.currentDownloadId())
    }

    LaunchedEffect(Unit) {
        updateDownloadId = updateManager.currentDownloadId()
        val manifest = AppUpdaterMetadata.fetchLatestUpdate().getOrElse { error ->
            if (error is CancellationException) throw error
            showFeedback("Update check failed")
            return@LaunchedEffect
        }
        if (manifest != null) {
            val installed = withContext(Dispatchers.IO) {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            }
            if (manifest.versionCode > installed) updateManifest = manifest
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun createMediaItem(track: AudioTrack): MediaItem {
        val uid = nextQueueUid++
        val artUri = ArtworkProvider.artworkUri(context, track.uri)
        val extras = Bundle().apply {
            putString("track_id", track.id)
            putString("track_source", track.source.name)
            putString("remote_video_id", track.remoteVideoId)
            putString("artwork_url", track.artworkUrl)
            putString("track_format", track.format)
            putLong("track_duration_ms", track.durationMs)
            putString("track_uri", track.uri.toString())
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album.ifBlank { if (track.source == TrackSource.YOUTUBE) "YouTube Music" else "" })
            .setExtras(extras)
        val remoteArtUri = track.artworkUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }?.let(Uri::parse)
        if (remoteArtUri != null) metadataBuilder.setArtworkUri(remoteArtUri)
        else if (artUri != null) metadataBuilder.setArtworkUri(artUri)
        if (track.album.isNotBlank()) {
            metadataBuilder.setAlbumTitle(track.album)
        }
        return MediaItem.Builder()
            .setUri(track.uri)
            .setMediaId("${track.id}:$uid")
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    fun syncQueueFromPlayer() {
        if (queueDragging) return
        val activePlayer = player ?: return
        val count = activePlayer.mediaItemCount
        if (count <= 0) {
            queue = emptyList()
            currentQueueIndex = -1
            pinnedRepeatOneIndex = -1
            closeFullPlayer()
            positionMs = 0L
            durationMs = 0L
            isPlaying = false
            return
        }
        val entries = (0 until count).mapNotNull { idx ->
            val item = activePlayer.getMediaItemAt(idx)
            val uri = item.localConfiguration?.uri
            val mediaId = item.mediaId
            val extras = item.mediaMetadata.extras
            val parsedUid = mediaId.substringAfterLast(':', "").toLongOrNull() ?: -(idx + 1L)
            val parsedTrackId = extras?.getString("track_id")
                ?: mediaId.substringBefore(':', "").takeIf { it.isNotBlank() }

            val matched = tracks.firstOrNull {
                (parsedTrackId != null && it.id == parsedTrackId) || (uri != null && it.uri == uri)
            }
            val metadataTrack = uri?.let { validUri ->
                AudioTrack(
                    id = parsedTrackId ?: validUri.toString(),
                    title = item.mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Title",
                    artist = item.mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                    album = item.mediaMetadata.albumTitle?.toString().orEmpty(),
                    uri = validUri,
                    format = extras?.getString("track_format") ?: "AUDIO",
                    durationMs = extras?.getLong("track_duration_ms", 0L) ?: 0L,
                    source = extras?.getString("track_source")?.let { runCatching { TrackSource.valueOf(it) }.getOrNull() } ?: TrackSource.LOCAL,
                    remoteVideoId = extras?.getString("remote_video_id"),
                    artworkUrl = extras?.getString("artwork_url")
                )
            }
            val resolvedTrack = matched ?: metadataTrack ?: uri?.let { validUri ->
                AudioTrack(
                    id = parsedTrackId ?: validUri.toString(),
                    title = item.mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Title",
                    artist = item.mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Local Audio",
                    album = item.mediaMetadata.albumTitle?.toString().orEmpty(),
                    uri = validUri,
                    format = extras?.getString("track_format") ?: "AUDIO",
                    durationMs = extras?.getLong("track_duration_ms", 0L) ?: 0L,
                    source = extras?.getString("track_source")?.let { runCatching { TrackSource.valueOf(it) }.getOrNull() } ?: TrackSource.LOCAL,
                    remoteVideoId = extras?.getString("remote_video_id"),
                    artworkUrl = extras?.getString("artwork_url")
                )
            }
            resolvedTrack?.let { QueueEntry(uid = parsedUid, track = it) }
        }
        queue = entries
        val rawIndex = activePlayer.currentMediaItemIndex
        currentQueueIndex = if (rawIndex in entries.indices) rawIndex else -1
        if (activePlayer.repeatMode == Player.REPEAT_MODE_ONE && currentQueueIndex >= 0) {
            if (pinnedRepeatOneIndex !in entries.indices) {
                pinnedRepeatOneIndex = currentQueueIndex
            }
        } else {
            pinnedRepeatOneIndex = currentQueueIndex
        }
        positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
        val d = activePlayer.duration
        if (d > 0L) durationMs = d
        isPlaying = activePlayer.isPlaying
        shuffleEnabled = activePlayer.shuffleModeEnabled
        repeatMode = activePlayer.repeatMode
    }

    val currentQueueEntry = queue.getOrNull(currentQueueIndex)
    val currentTrack = currentQueueEntry?.track?.let { qTrack ->
        tracks.firstOrNull { it.id == qTrack.id } ?: qTrack
    }
    val currentTrackId = currentTrack?.id
    var lastFullTrack by remember { mutableStateOf(currentTrack) }
    if (currentTrack != null) lastFullTrack = currentTrack

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(1800L)
            toastMessage = null
        }
    }

    fun playFromList(sourceList: List<AudioTrack>, startTrack: AudioTrack) {
        val activePlayer = player ?: return
        if (sourceList.isEmpty()) return
        val startIndex = sourceList.indexOfFirst { it.id == startTrack.id }.coerceAtLeast(0)
        if (currentTrack?.id == startTrack.id && queue.size == sourceList.size &&
            queue.map { it.track.id } == sourceList.map { it.id } &&
            currentQueueIndex == startIndex
        ) {
            if (activePlayer.isPlaying) {
                activePlayer.pause()
            } else {
                if (activePlayer.playbackState == Player.STATE_IDLE || activePlayer.playbackState == Player.STATE_ENDED) {
                    activePlayer.prepare()
                }
                activePlayer.play()
            }
            return
        }
        scope.launch {
            val mediaItems = sourceList.map { itemTrack -> createMediaItem(itemTrack) }
            positionMs = 0L
            durationMs = startTrack.durationMs
            pinnedRepeatOneIndex = startIndex
            activePlayer.setMediaItems(mediaItems, startIndex, 0L)
            activePlayer.prepare()
            activePlayer.play()
            syncQueueFromPlayer()
        }
    }

    fun togglePlayPause() {
        val activePlayer = player ?: return
        if (activePlayer.mediaItemCount == 0) return
        if (activePlayer.isPlaying) {
            activePlayer.pause()
        } else {
            if (activePlayer.playbackState == Player.STATE_IDLE) {
                activePlayer.prepare()
            } else if (activePlayer.playbackState == Player.STATE_ENDED) {
                val target = if (activePlayer.repeatMode == Player.REPEAT_MODE_ONE && currentQueueIndex >= 0) {
                    currentQueueIndex
                } else {
                    0
                }
                activePlayer.seekToDefaultPosition(target)
            }
            activePlayer.play()
        }
    }

    fun playNextFromQueue(track: AudioTrack) {
        val activePlayer = player ?: return
        if (activePlayer.mediaItemCount == 0) {
            playFromList(listOf(track), track)
            showFeedback("Playing ${track.title}")
            return
        }
        scope.launch {
            val insertIndex = (currentQueueIndex + 1).coerceIn(0, activePlayer.mediaItemCount)
            activePlayer.addMediaItem(insertIndex, createMediaItem(track))
            syncQueueFromPlayer()
            showFeedback("Playing next")
        }
    }

    fun addToQueueEnd(track: AudioTrack) {
        val activePlayer = player ?: return
        if (activePlayer.mediaItemCount == 0) {
            playFromList(listOf(track), track)
            showFeedback("Playing ${track.title}")
            return
        }
        scope.launch {
            activePlayer.addMediaItem(createMediaItem(track))
            syncQueueFromPlayer()
            showFeedback("Added to queue")
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val activePlayer = player ?: return
        if (index !in 0 until activePlayer.mediaItemCount) return
        pinnedRepeatOneIndex = index
        activePlayer.seekToDefaultPosition(index)
        if (activePlayer.playbackState == Player.STATE_IDLE) {
            activePlayer.prepare()
        }
        activePlayer.play()
        syncQueueFromPlayer()
    }

    fun finishQueueDrag(fromPlayerIdx: Int, toPlayerIdx: Int) {
        try {
            val active = player ?: return
            val current = active.currentMediaItemIndex
            val upcoming = (current + 1) until active.mediaItemCount
            if (active.shuffleModeEnabled || current != currentQueueIndex || current !in queue.indices ||
                fromPlayerIdx !in upcoming || toPlayerIdx !in upcoming || fromPlayerIdx == toPlayerIdx ||
                queue.size != active.mediaItemCount || queue.indices.any {
                    active.getMediaItemAt(it).mediaId != "${queue[it].track.id}:${queue[it].uid}"
                }
            ) return
            active.moveMediaItem(fromPlayerIdx, toPlayerIdx)
        } finally {
            queueDragging = false
            syncQueueFromPlayer()
        }
    }

    fun removeQueueItem(index: Int) {
        val activePlayer = player ?: return
        val count = activePlayer.mediaItemCount
        if (index !in 0 until count) return
        if (count == 1) {
            activePlayer.stop()
            activePlayer.clearMediaItems()
            syncQueueFromPlayer()
            queueSheetOpen = false
            return
        }
        val removingCurrent = index == currentQueueIndex
        activePlayer.removeMediaItem(index)
        if (removingCurrent && activePlayer.mediaItemCount > 0 && activePlayer.playbackState == Player.STATE_ENDED) {
            activePlayer.seekToDefaultPosition(0)
        }
        syncQueueFromPlayer()
        pinnedRepeatOneIndex = currentQueueIndex
    }

    fun clearUpNext() {
        val activePlayer = player ?: return
        val count = activePlayer.mediaItemCount
        if (currentQueueIndex in 0 until count - 1) {
            activePlayer.removeMediaItems(currentQueueIndex + 1, count)
            syncQueueFromPlayer()
            showFeedback("Cleared Up Next")
        }
    }

    fun toggleShuffle() {
        val activePlayer = player ?: return
        activePlayer.shuffleModeEnabled = !activePlayer.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val activePlayer = player ?: return
        val next = when (activePlayer.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        if (next == Player.REPEAT_MODE_ONE) {
            pinnedRepeatOneIndex = activePlayer.currentMediaItemIndex
        }
        activePlayer.repeatMode = next
    }

    fun skipNext() {
        val activePlayer = player ?: return
        val count = activePlayer.mediaItemCount
        if (count == 0) return
        if (activePlayer.repeatMode == Player.REPEAT_MODE_ONE) {
            if (count > 1) {
                val target = (currentQueueIndex + 1) % count
                pinnedRepeatOneIndex = target
                activePlayer.seekToDefaultPosition(target)
                activePlayer.play()
            } else {
                activePlayer.seekTo(0L)
                activePlayer.play()
            }
            return
        }
        if (activePlayer.hasNextMediaItem()) {
            activePlayer.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val activePlayer = player ?: return
        val count = activePlayer.mediaItemCount
        if (count == 0) return
        if (activePlayer.repeatMode == Player.REPEAT_MODE_ONE) {
            if (activePlayer.currentPosition > 3000L || count <= 1) {
                activePlayer.seekTo(0L)
                activePlayer.play()
            } else {
                val target = (currentQueueIndex - 1 + count) % count
                pinnedRepeatOneIndex = target
                activePlayer.seekToDefaultPosition(target)
                activePlayer.play()
            }
            return
        }
        if (activePlayer.hasPreviousMediaItem()) {
            activePlayer.seekToPreviousMediaItem()
        } else {
            activePlayer.seekTo(0L)
        }
    }

    fun toggleLike(track: AudioTrack) {
        tracks = tracks.map { if (it.id == track.id) it.copy(liked = !it.liked) else it }
    }

    DisposableEffect(player) {
        val activePlayer = player
        if (activePlayer == null) {
            return@DisposableEffect onDispose {}
        }
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val active = activePlayer.currentMediaItem
                val isOnline = active?.localConfiguration?.uri?.scheme == "yt" ||
                    active?.mediaId?.startsWith("yt_") == true
                toastMessage = if (isOnline) {
                    "Gagal memutar stream online, cek koneksi atau coba lagi"
                } else {
                    "Playback error: ${error.errorCodeName.takeIf { !it.isNullOrBlank() } ?: "Unknown"}"
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                shuffleEnabled = enabled
            }

            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
                if (mode == Player.REPEAT_MODE_ONE) {
                    pinnedRepeatOneIndex = activePlayer.currentMediaItemIndex
                }
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                syncQueueFromPlayer()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                playbackRevision++
                if (activePlayer.repeatMode == Player.REPEAT_MODE_ONE &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    pinnedRepeatOneIndex in 0 until activePlayer.mediaItemCount &&
                    activePlayer.currentMediaItemIndex != pinnedRepeatOneIndex
                ) {
                    activePlayer.seekTo(pinnedRepeatOneIndex, 0L)
                    activePlayer.play()
                    return
                }
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    pinnedRepeatOneIndex = activePlayer.currentMediaItemIndex
                }
                syncQueueFromPlayer()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                playbackRevision++
                if (playbackState == Player.STATE_READY) {
                    val d = activePlayer.duration
                    if (d > 0L) durationMs = d
                } else if (playbackState == Player.STATE_ENDED &&
                    activePlayer.repeatMode == Player.REPEAT_MODE_ONE
                ) {
                    val target = if (pinnedRepeatOneIndex in 0 until activePlayer.mediaItemCount) {
                        pinnedRepeatOneIndex
                    } else {
                        activePlayer.currentMediaItemIndex.coerceIn(0, (activePlayer.mediaItemCount - 1).coerceAtLeast(0))
                    }
                    if (activePlayer.mediaItemCount > 0) {
                        activePlayer.seekTo(target, 0L)
                        activePlayer.play()
                    }
                }
            }
        }
        activePlayer.addListener(listener)
        syncQueueFromPlayer()
        onDispose { activePlayer.removeListener(listener) }
    }

    LaunchedEffect(player, currentQueueIndex, queue.size, isPlaying) {
        val activePlayer = player ?: return@LaunchedEffect
        while (currentQueueIndex >= 0 && queue.isNotEmpty()) {
            positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
            val d = activePlayer.duration
            if (d > 0L) durationMs = d
            delay(if (isPlaying) 250L else 600L)
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
                val scanned = scanMediaStore(context)
                withContext(Dispatchers.Main) {
                    tracks = scanned
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { pickedUri ->
            scope.launch(Dispatchers.IO) {
                val picked = readPickedTrack(context, pickedUri)
                withContext(Dispatchers.Main) {
                    val updatedList = if (tracks.none { it.uri == pickedUri }) {
                        listOf(picked) + tracks
                    } else {
                        tracks
                    }
                    tracks = updatedList
                    playFromList(updatedList, picked)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch(Dispatchers.IO) {
                val scanned = scanMediaStore(context)
                withContext(Dispatchers.Main) {
                    tracks = scanned
                }
            }
        }
    }

    fun scanNow() {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            scope.launch(Dispatchers.IO) {
                val scanned = scanMediaStore(context)
                withContext(Dispatchers.Main) {
                    tracks = scanned
                }
            }
        } else {
            permissionLauncher.launch(audioPermission)
        }
    }

    val homeListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    val activeScrollState = when (tab) {
        0 -> homeListState
        1 -> searchListState
        else -> libraryListState
    }

    var isScrollingDown by remember { mutableStateOf(false) }

    val deadzonePx = with(LocalDensity.current) { 8.dp.roundToPx() }.coerceAtLeast(1)
    LaunchedEffect(activeScrollState, deadzonePx) {
        var previous = activeScrollState.layoutInfo.visibleItemsInfo
        var directionOffset = 0
        var direction = 0
        snapshotFlow { activeScrollState.layoutInfo.visibleItemsInfo }.collect { next ->
            val first = previous.firstOrNull()
            val match = first?.let { item -> next.firstOrNull { it.index == item.index } }
            val nextFirst = next.firstOrNull()
            val previousMatch = nextFirst?.let { item -> previous.firstOrNull { it.index == item.index } }
            val delta = when {
                first == null || nextFirst == null -> 0
                match != null -> first.offset - match.offset
                previousMatch != null -> previousMatch.offset - nextFirst.offset
                else -> nextFirst.index.compareTo(first.index) * deadzonePx
            }
            previous = next
            val nextDirection = delta.compareTo(0)
            if (nextDirection == 0) return@collect
            if (nextDirection != direction) {
                direction = nextDirection
                directionOffset = 0
            }
            directionOffset += kotlin.math.abs(delta)
            if (directionOffset >= deadzonePx) {
                isScrollingDown = direction > 0
                directionOffset = 0
            }
        }
    }

    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = navInsetBottom + if (currentTrack != null) 192.dp else 112.dp

    BackHandler(
        enabled = deleteTargetPlaylist != null ||
            renameTargetPlaylist != null ||
            showCreatePlaylistDialog ||
            addToPlaylistTrack != null ||
            glassSheetOpen ||
            queueSheetOpen ||
            fullPlayerLyrics ||
            fullPlayerMounted ||
            selectedPlaylistId != null
    ) {
        when {
            deleteTargetPlaylist != null -> deleteTargetPlaylist = null
            renameTargetPlaylist != null -> renameTargetPlaylist = null
            showCreatePlaylistDialog -> {
                showCreatePlaylistDialog = false
                createAndAddTrack = null
            }
            addToPlaylistTrack != null -> addToPlaylistTrack = null
            glassSheetOpen -> glassSheetOpen = false
            queueSheetOpen -> queueSheetOpen = false
            fullPlayerLyrics -> fullPlayerLyrics = false
            fullPlayerMounted -> closeFullPlayer()
            selectedPlaylistId != null -> selectedPlaylistId = null
        }
    }

    LaunchedEffect(Unit) {
        val result = onlineMusicRepository.searchSongs("top music Indonesia")
        trendingTracks = result.getOrDefault(emptyList()).take(12)
    }

    val onHomePlay = remember(tracks) { { track: AudioTrack -> playFromList(tracks, track) } }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Color.Black,
            surface = Color(0xFF101015),
            primary = AccentSky,
            onPrimary = Color.Black
        ),
        typography = PocketTypography
    ) {
        CompositionLocalProvider(
            LocalGlassStyle provides glassStyle,
            LocalGlassBackdropState provides glassBackdropState
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onGloballyPositioned { coords ->
                    val rootPosition = coords.positionInRoot()
                    miniPlayerBounds.rootX = rootPosition.x
                    miniPlayerBounds.rootY = rootPosition.y
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .glassBackdropSource(glassBackdropState)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp)
            ) {
                TopHeader(trackCount = tracks.size)

                Spacer(Modifier.height(14.dp))

                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(220, easing = FastOutSlowInEasing))
                    },
                    modifier = Modifier.weight(1f),
                    label = "mainTabCrossfade"
                ) { currentTab ->
                    when (currentTab) {
                        0 -> HomeTab(
                            tracks = tracks,
                            trendingTracks = trendingTracks,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            bottomPadding = listBottomPadding,
                            listState = homeListState,
                            onOpenSettings = { glassSheetOpen = true },
                            onPlayTrending = { track -> playFromList(trendingTracks, track) },
                            onPlay = onHomePlay,
                            onToggleLike = ::toggleLike,
                            onPlayNext = ::playNextFromQueue,
                            onAddToQueue = ::addToQueueEnd
                        )

                        1 -> {
                            val filtered = tracks.filter {
                                "${it.title} ${it.artist} ${it.album} ${it.format}".contains(query, ignoreCase = true)
                            }
                            val onlineTracks = (onlineSearchState as? OnlineSearchState.Success)?.tracks.orEmpty()
                            val visibleTracks = if (searchMode == SearchMode.LOCAL) filtered else onlineTracks
                            SearchTab(
                                query = query,
                                setQuery = { query = it },
                                searchMode = searchMode,
                                onSearchModeChange = { searchMode = it },
                                onlineSearchState = onlineSearchState,
                                onRetryOnline = { onlineSearchRetry++ },
                                tracks = visibleTracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                bottomPadding = listBottomPadding,
                                listState = searchListState,
                                onPlay = { track -> playFromList(visibleTracks, track) },
                                onToggleLike = ::toggleLike,
                                onPlayNext = ::playNextFromQueue,
                                onAddToQueue = ::addToQueueEnd
                            )
                        }

                        else -> LibraryScreen(
                            tracks = tracks,
                            playlists = playlists,
                            selectedPlaylistId = selectedPlaylistId,
                            onSelectPlaylist = { selectedPlaylistId = it },
                            onCreatePlaylistClick = {
                                createAndAddTrack = null
                                showCreatePlaylistDialog = true
                            },
                            onOpenSettings = { glassSheetOpen = true },
                            onRenamePlaylistClick = { renameTargetPlaylist = it },
                            onDeletePlaylistClick = { deleteTargetPlaylist = it },
                            onRemoveTrackFromPlaylist = { playlistId, track ->
                                updatePlaylists(removeTrackFromPlaylist(playlists, playlistId, track.playlistKey()))
                                showFeedback("Removed from playlist")
                            },
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            bottomPadding = listBottomPadding,
                            listState = libraryListState,
                            onPlay = { visibleList, track -> playFromList(visibleList, track) },
                            onToggleLike = ::toggleLike,
                            onPlayNext = ::playNextFromQueue,
                            onAddToQueue = ::addToQueueEnd
                        )
                    }
                }
            }

            val selectTab: (Int) -> Unit = { tab = it }
            val hasTrack = currentTrack != null
            val miniTrack = currentTrack
            val dockCollapsed = isScrollingDown && hasTrack
            val dockMorph by animateFloatAsState(
                targetValue = if (dockCollapsed) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 260f),
                label = "dockMorphProgress"
            )
            val miniSlideProgress = { ((dockMorph - 0.25f) / 0.75f).coerceIn(0f, 1f) }
            val compact by remember { derivedStateOf { dockMorph > 0.5f } }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                miniTrack?.let { track ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val homeInteraction = remember { MutableInteractionSource() }
                        val homeGlassStyle = LocalGlassStyle.current
                        Box(
                            modifier = Modifier
                                .layout { measurable, constraints ->
                                    val button = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                                    val reserved = ((56.dp + 8.dp).toPx() * miniSlideProgress()).toInt()
                                    val height = (button.height * miniSlideProgress()).toInt()
                                    layout(reserved, height) {
                                        if (height > 0) button.placeRelative(0, (height - button.height) / 2)
                                    }
                                }
                                .size(56.dp)
                                .graphicsLayer {
                                    alpha = miniSlideProgress()
                                    scaleX = alpha.coerceAtLeast(0.01f)
                                    scaleY = scaleX
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                }
                                .glassOuterShadow(style = homeGlassStyle, shape = CircleShape)
                                .liquidClickable(
                                    interactionSource = homeInteraction,
                                    shape = CircleShape,
                                    type = LiquidType.ICON,
                                    enabled = compact && !fullPlayerMounted,
                                    enableHaptic = true,
                                    onClick = { selectTab(HomeTabId) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(CircleShape)
                                    .experimentalGlassBackdrop(
                                        style = homeGlassStyle,
                                        shape = CircleShape,
                                        cornerRadius = 999.dp
                                    )
                            )
                            Icon(
                                imageVector = PocketIcons.Home,
                                contentDescription = "Home",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .size(24.dp)
                                    .clearGlassIconScrim(homeGlassStyle, CircleShape)
                            )
                        }

                        val effectiveDuration = durationMs.takeIf { it > 0L } ?: track.durationMs.coerceAtLeast(1L)
                        MiniPlayerCard(
                            track = track,
                            formatRevision = playbackRevision,
                            isPlaying = isPlaying,
                            progress = (positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f),
                            compact = compact,
                            modifier = Modifier.weight(1f)
                                .onGloballyPositioned { coords ->
                                    if (coords.size.width > 0 && coords.size.height > 0) {
                                        val position = coords.positionInRoot()
                                        miniPlayerBounds.left = position.x - miniPlayerBounds.rootX
                                        miniPlayerBounds.top = position.y - miniPlayerBounds.rootY
                                        miniPlayerBounds.width = coords.size.width.toFloat()
                                        miniPlayerBounds.height = coords.size.height.toFloat()
                                        miniPlayerBounds.hasBounds = true
                                    }
                                }
                                .graphicsLayer {
                                    val p = playerExpand.value.coerceIn(0f, 1f)
                                    val handoff = ((p - 0.30f) / 0.18f).coerceIn(0f, 1f)
                                    alpha = 1f - handoff
                                    scaleX = 1f - 0.04f * handoff
                                    scaleY = scaleX
                                },
                            enabled = !fullPlayerMounted,
                            onOpen = ::openFullPlayer,
                            onOpenQueue = { queueSheetOpen = true },
                            onTogglePlay = ::togglePlayPause,
                            onNext = ::skipNext
                        )
                    }
                }

                val dockInteractive by remember { derivedStateOf { dockMorph < 0.25f } }
                val navBarAlpha = { 1f - (dockMorph / (if (dockCollapsed) 0.40f else 0.85f)).coerceIn(0f, 1f) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val dock = measurable.measure(constraints.copy(minHeight = 0))
                            val height = ((dock.height + if (hasTrack) MINI_TO_DOCK_GAP.roundToPx() else 0) *
                                (1f - miniSlideProgress())).toInt()
                            layout(dock.width, height) {
                                if (height > 0) dock.placeRelative(0, height - dock.height)
                            }
                        }
                        .height(56.dp)
                        .graphicsLayer {
                            alpha = navBarAlpha()
                            scaleX = 0.95f + 0.05f * alpha
                            scaleY = scaleX
                            translationY = 12.dp.toPx() * (1f - alpha)
                        }
                ) {
                    LiquidGlassNavBar(
                        selectedTab = tab,
                        onSelectTab = selectTab,
                        isInteractive = dockInteractive && !fullPlayerMounted
                    )
                }
            }

            val glassControlsBottomOffset = when {
                dockCollapsed -> 90.dp
                miniTrack != null -> 164.dp
                else -> 84.dp
            }

            GlassStylePickerOverlay(
                visible = glassSheetOpen && !fullPlayerOpen && !queueSheetOpen,
                selectedStyle = glassStyle,
                bottomOffset = glassControlsBottomOffset + 4.dp,
                onSelect = { nextStyle ->
                    glassStyle = nextStyle
                    saveGlassStyle(context, nextStyle)
                },
                onScan = ::scanNow,
                onPick = { picker.launch(arrayOf("audio/*")) },
                onDismiss = { glassSheetOpen = false }
            )

            if (fullPlayerMounted) FullPlayerPresentation(
                visible = fullPlayerOpen,
                expandProgress = playerExpand,
                miniPlayerBounds = miniPlayerBounds,
                onDismiss = ::closeFullPlayer,
                onClosed = { fullPlayerMounted = false }
            ) { dragHandleModifier ->
                (currentTrack ?: lastFullTrack)?.let { track ->
                    FullPlayerOverlay(
                        track = track,
                        formatRevision = playbackRevision,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs.takeIf { it > 0L } ?: track.durationMs,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        showLyrics = fullPlayerLyrics,
                        onToggleLyrics = { fullPlayerLyrics = !fullPlayerLyrics },
                        expandProgress = playerExpand,
                        dragHandleModifier = dragHandleModifier,
                        onClose = ::closeFullPlayer,
                        onOpenQueue = { queueSheetOpen = true },
                        onTogglePlay = ::togglePlayPause,
                        onPrevious = ::skipPrevious,
                        onNext = ::skipNext,
                        onSeek = { targetMs ->
                            player?.seekTo(targetMs)
                            positionMs = targetMs
                        },
                        onToggleShuffle = ::toggleShuffle,
                        onToggleRepeat = ::cycleRepeatMode,
                        onToggleLike = { toggleLike(track) },
                        onAddToPlaylist = { addToPlaylistTrack = track },
                        onlineMusicRepository = onlineMusicRepository
                    )
                }
            }

            QueueSheetOverlay(
                visible = queueSheetOpen,
                queue = queue,
                currentQueueIndex = currentQueueIndex,
                isPlaying = isPlaying,
                tracks = tracks,
                shuffleEnabled = shuffleEnabled,
                onClose = { queueSheetOpen = false },
                onSelectIndex = ::jumpToQueueIndex,
                onDragStart = { queueDragging = true },
                onDragFinish = ::finishQueueDrag,
                onRemoveItem = ::removeQueueItem,
                onClearUpNext = ::clearUpNext
            )

            addToPlaylistTrack?.let { targetTrack ->
                AddToPlaylistDialog(
                    track = targetTrack,
                    playlists = playlists,
                    onCreateNew = {
                        createAndAddTrack = targetTrack
                        addToPlaylistTrack = null
                        showCreatePlaylistDialog = true
                    },
                    onSelectPlaylist = { playlist ->
                        val key = targetTrack.playlistKey()
                        val alreadyIn = playlist.trackIds.contains(key)
                        if (!alreadyIn) {
                            updatePlaylists(addTrackToPlaylist(playlists, playlist.id, key))
                            showFeedback("Added to ${playlist.name}")
                        } else {
                            showFeedback("Already in ${playlist.name}")
                        }
                        addToPlaylistTrack = null
                    },
                    onDismiss = { addToPlaylistTrack = null }
                )
            }

            if (showCreatePlaylistDialog) {
                PlaylistNameDialog(
                    title = "Create Playlist",
                    confirmLabel = "Create",
                    onConfirm = { name ->
                        val (nextList, created) = createPlaylistAndReturn(playlists, name)
                        val pendingTrack = createAndAddTrack
                        if (created != null && pendingTrack != null) {
                            updatePlaylists(addTrackToPlaylist(nextList, created.id, pendingTrack.playlistKey()))
                            showFeedback("Added to ${created.name}")
                        } else {
                            updatePlaylists(nextList)
                            if (created != null) showFeedback("Playlist created")
                        }
                        createAndAddTrack = null
                        showCreatePlaylistDialog = false
                    },
                    onDismiss = {
                        createAndAddTrack = null
                        showCreatePlaylistDialog = false
                    }
                )
            }

            renameTargetPlaylist?.let { target ->
                PlaylistNameDialog(
                    title = "Rename Playlist",
                    confirmLabel = "Save",
                    initialName = target.name,
                    onConfirm = { newName ->
                        updatePlaylists(renamePlaylist(playlists, target.id, newName))
                        showFeedback("Playlist renamed")
                        renameTargetPlaylist = null
                    },
                    onDismiss = { renameTargetPlaylist = null }
                )
            }

            deleteTargetPlaylist?.let { target ->
                DeletePlaylistConfirmDialog(
                    playlistName = target.name,
                    onConfirm = {
                        updatePlaylists(deletePlaylist(playlists, target.id))
                        if (selectedPlaylistId == target.id) {
                            selectedPlaylistId = null
                        }
                        showFeedback("Playlist deleted")
                        deleteTargetPlaylist = null
                    },
                    onDismiss = { deleteTargetPlaylist = null }
                )
            }

            updateManifest?.let { manifest ->
                UpdateDialog(
                    manifest = manifest,
                    busy = updateBusy,
                    onUpdate = {
                        updateBusy = true
                        scope.launch {
                            try {
                                updateDownloadId = withContext(Dispatchers.IO) { updateManager.enqueue(manifest) }
                            } catch (error: Exception) {
                                updateBusy = false
                                if (error is CancellationException) throw error
                                showFeedback("Update download failed")
                            }
                        }
                    },
                    onLater = { updateManifest = null }
                )
            }

            AnimatedVisibility(
                visible = toastMessage != null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp),
                enter = slideInVertically(IosSpringOffset) { -it } + fadeIn(tween(180)),
                exit = slideOutVertically(IosSpringOffset) { -it } + fadeOut(tween(150))
            ) {
                toastMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .liquidGlassPill(PillShape, false)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = msg,
                            color = AccentSky,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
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

private class MiniPlayerBoundsHolder {
    var rootX: Float = 0f
    var rootY: Float = 0f
    var left: Float = 0f
    var top: Float = 0f
    var width: Float = 0f
    var height: Float = 0f
    var startLeft: Float = 0f
    var startTop: Float = 0f
    var startWidth: Float = 0f
    var startHeight: Float = 0f
    var hasBounds: Boolean = false

    fun capture() {
        startLeft = left
        startTop = top
        startWidth = if (hasBounds) width else 0f
        startHeight = height
    }
}

private val MINI_TO_DOCK_GAP = 10.dp
private val FullPlayerShell = Color(0xFF0A0A0D)

private fun lerpF(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

@Composable
private fun FullPlayerPresentation(
    visible: Boolean,
    expandProgress: Animatable<Float, AnimationVector1D>,
    miniPlayerBounds: MiniPlayerBoundsHolder,
    onDismiss: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable (dragHandleModifier: Modifier) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 120.dp.toPx() } }
    val defaultCapsuleHeight = remember(density) { with(density) { 64.dp.toPx() } }
    val defaultCapsuleMargin = remember(density) { with(density) { 16.dp.toPx() } }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val morphPath = remember { Path() }
    val rimStroke = remember(density) { Stroke(with(density) { 1.dp.toPx() }) }
    var isDismissing by remember { mutableStateOf(false) }
    var dragJob by remember { mutableStateOf<Job?>(null) }
    val dismiss by rememberUpdatedState(onDismiss)
    val stillVisible by rememberUpdatedState(visible)

    LaunchedEffect(visible) {
        dragJob?.cancel()
        dragJob = null
        if (visible) {
            isDismissing = false
            dragOffsetY = 0f
            expandProgress.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = 225f))
        } else {
            try {
                expandProgress.animateTo(0f, spring(dampingRatio = 0.90f, stiffness = 250f))
            } finally {
                dragOffsetY = 0f
                isDismissing = false
                onClosed()
            }
        }
    }

    run {
        val dragModifier = Modifier.pointerInput(visible) {
            if (!visible) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val tracker = VelocityTracker()
                var pointerPosition = down.position
                tracker.addPosition(down.uptimeMillis, pointerPosition)
                dragJob?.cancel()
                var distance = 0f
                var dragging = false
                var released = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.id != down.id && it.pressed }) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed || isDismissing) break
                        val movement = change.position - change.previousPosition
                        pointerPosition += movement
                        tracker.addPosition(change.uptimeMillis, pointerPosition)
                        if (!change.pressed) {
                            released = true
                            break
                        }
                        val delta = movement.y
                        distance += delta
                        if (!dragging && distance > viewConfiguration.touchSlop) dragging = true
                        if (dragging && delta > 0f) {
                            dragOffsetY += delta * 0.92f
                            change.consume()
                        }
                    }
                    if (released && dragging && !isDismissing &&
                        (dragOffsetY > dismissThresholdPx || tracker.calculateVelocity().y > 900f)) {
                        isDismissing = true
                        dismiss()
                    }
                } finally {
                    if (stillVisible && !isDismissing && dragOffsetY > 0f) {
                        dragJob = scope.launch {
                            animate(dragOffsetY, 0f, animationSpec = IosSpring) { value, _ -> dragOffsetY = value }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(visible) {
                    // Block taps on invisible controls and on the screen below the morph.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            if (!visible || expandProgress.value < 0.55f) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .drawWithContent {
                    if (size.width <= 0f || size.height <= 0f) return@drawWithContent
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val drag = dragOffsetY * if (visible) 1f else p
                    val scrimP = ((p - 0.10f) / 0.90f).coerceIn(0f, 1f)
                    val scrimAlpha = scrimP * scrimP * 0.68f * (1f - (drag / dismissThresholdPx).coerceIn(0f, 1f) * 0.75f)
                    if (scrimAlpha > 0f) drawRect(Color.Black, alpha = scrimAlpha)
                    val shellAlpha = (p / 0.22f).coerceIn(0f, 1f)
                    val startW = if (miniPlayerBounds.startWidth > 0f) miniPlayerBounds.startWidth else size.width - defaultCapsuleMargin * 2f
                    val startH = if (miniPlayerBounds.startHeight > 0f) miniPlayerBounds.startHeight else defaultCapsuleHeight
                    val startLeft = if (miniPlayerBounds.startWidth > 0f) miniPlayerBounds.startLeft else defaultCapsuleMargin
                    val startTop = if (miniPlayerBounds.startWidth > 0f) miniPlayerBounds.startTop else size.height - startH - defaultCapsuleMargin
                    val curLeft = lerpF(startLeft, 0f, p)
                    val curTop = (lerpF(startTop, 0f, p) + drag).coerceIn(0f, size.height)
                    val curH = size.height - curTop
                    val curW = lerpF(startW, size.width, p)
                    val startCorner = minOf(startW, startH) * 0.5f
                    val curCorner = lerpF(startCorner, 0f, p).coerceAtLeast(0f)
                    morphPath.reset()
                    morphPath.addRoundRect(
                        RoundRect(
                            curLeft, curTop, curLeft + curW, curTop + curH,
                            CornerRadius(curCorner, curCorner)
                        )
                    )
                    clipPath(morphPath) {
                        drawRect(FullPlayerShell, alpha = shellAlpha)
                        this@drawWithContent.drawContent()
                        if (p < 0.96f) drawRoundRect(
                            color = Color.White.copy(alpha = (0.42f * shellAlpha * (1f - p)).coerceIn(0f, 1f)),
                            topLeft = Offset(curLeft, curTop),
                            size = Size(curW, curH),
                            cornerRadius = CornerRadius(curCorner, curCorner),
                            style = rimStroke
                        )
                    }
                }
                .graphicsLayer {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val offset = dragOffsetY * if (visible) 1f else p
                    val drag = (offset / dismissThresholdPx).coerceIn(0f, 1f)
                    translationY = offset
                    alpha = if (!visible && p < 0.001f) 0f else 1f - drag * 0.18f
                    val dragScale = 1f - drag * 0.025f
                    scaleX = dragScale
                    scaleY = dragScale
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expandProgress.value.coerceIn(0f, 1f)
                        alpha = ((p - 0.28f) / 0.30f).coerceIn(0f, 1f)
                        val contentScale = lerpF(0.94f, 1f, p)
                        scaleX = contentScale
                        scaleY = contentScale
                        translationY = lerpF(with(density) { 24.dp.toPx() }, 0f, p)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    }
            ) {
                content(dragModifier)
            }
        }
    }
}

@Composable
private fun TopHeader(trackCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .liquidGlassPill(RoundedCornerShape(13.dp), true),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PocketIcons.GraphicEq,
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
                    text = if (trackCount > 0) "$trackCount songs" else "Local audio",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.55f),
                    maxLines = 1
                )
            }
        }

    }
}

@Composable
private fun GlassPillButton(
    label: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .liquidClickable(interactionSource = interactionSource, shape = PillShape, type = LiquidType.PILL, onClick = onClick)
            .liquidGlassPill(PillShape, accent)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = if (accent) 1f else 0.9f),
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HomeTab(
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    listState: LazyListState,
    trendingTracks: List<AudioTrack>,
    onOpenSettings: () -> Unit,
    onPlayTrending: (AudioTrack) -> Unit,
    onPlay: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    fun currentGreeting(): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..20 -> "Good evening"
            else -> "Good night"
        }
    }

    var greeting by remember { mutableStateOf(currentGreeting()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = currentGreeting()
                if (updated != greeting) greeting = updated
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            val updated = currentGreeting()
            if (updated != greeting) greeting = updated
        }
    }

    val homeTracks = remember(tracks) {
        val filtered = tracks.filter { track ->
            track.source == TrackSource.YOUTUBE && !track.artworkUrl.isNullOrBlank()
        }
        if (filtered.isNotEmpty()) filtered else tracks
    }
    val homeTrendingTracks = remember(trendingTracks) {
        val filtered = trendingTracks.filter { track ->
            track.source == TrackSource.YOUTUBE && !track.artworkUrl.isNullOrBlank()
        }
        if (filtered.isNotEmpty()) filtered else trendingTracks
    }
    val quickPicks = remember(homeTracks, homeTrendingTracks) {
        if (homeTrendingTracks.isNotEmpty()) homeTrendingTracks else homeTracks.take(12)
    }
    val keepGoingList = remember(homeTracks) { homeTracks.take(5) }
    val pickedForYou = remember(homeTracks) { homeTracks.shuffled().take(6) }
    val goTos = remember(homeTracks) { homeTracks.drop(1).take(6) }
    var selectedMood by remember { mutableStateOf("All") }
    val moods = remember { listOf("All", "Focus", "Chill", "Workout", "Energy", "Deep Sleep") }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        // Greeting & Streak
        item(key = "home_header", contentType = "home_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Ready for your sound journey",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .liquidGlassPill(PillShape, true)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "🔥", fontSize = 14.sp)
                            Text(
                                text = "5 day streak",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    GlassStyleSettingsButton(onClick = onOpenSettings)
                }
            }
        }

        // Mood Chips
        item(key = "mood_chips", contentType = "mood_chips") {
            LazyRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(
                    items = moods,
                    key = { "mood_$it" },
                    contentType = { "mood_chip" }
                ) { mood ->
                    val selected = selectedMood == mood
                    val moodInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .liquidClickable(interactionSource = moodInteraction, shape = PillShape, type = LiquidType.PILL, onClick = { selectedMood = mood })
                            .liquidGlassPill(PillShape, selected)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = mood,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Quick Picks â€” horizontal scrollable 1:1 cards ala Spotify
        item(key = "quick_pick_header", contentType = "section_header") {
            Text(
                text = "Sedang Banyak Didengar di Indonesia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
            )
        }
        item(key = "quick_picks_row", contentType = "quick_picks_row") {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 18.dp)
            ) {
                items(
                    items = quickPicks,
                    key = { it.id },
                    contentType = { "quick_pick_card" }
                ) { track ->
                    val isActive = track.id == currentTrackId
                    QuickPickGlassCard(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        onClick = { if (homeTrendingTracks.isNotEmpty()) onPlayTrending(track) else onPlay(track) }
                    )
                }
            }
        }

        // Portrait "Keep going" cards with bottom tinted scrim + Play button
        item(key = "keep_going_section", contentType = "keep_going_section") {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Keep Going",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = keepGoingList,
                        key = { "keep_${it.id}" },
                        contentType = { "keep_going_card" }
                    ) { track ->
                        KeepGoingCard(
                            track = track,
                            isActive = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            onClick = { onPlay(track) }
                        )
                    }
                }
            }
        }

        // Ranked "Picked for you" list
        item(key = "picked_for_you_header", contentType = "section_header") {
            Text(
                text = "Picked For You",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
            )
        }
        itemsIndexed(
            items = pickedForYou,
            key = { _, track -> "picked_${track.id}" },
            contentType = { _, _ -> "ranked_track_row" }
        ) { index, track ->
            val isActive = track.id == currentTrackId
            RankedTrackRow(
                rank = index + 1,
                track = track,
                isActive = isActive,
                isPlaying = isActive && isPlaying,
                onPlay = { onPlay(track) },
                onToggleLike = { onToggleLike(track) }
            )
        }

        // "Your go-tos" horizontal row
        item(key = "go_tos_section", contentType = "go_tos_section") {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Your Go-Tos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = goTos,
                        key = { "goto_${it.id}" },
                        contentType = { "go_to_tile" }
                    ) { track ->
                        GoToTile(
                            track = track,
                            isActive = track.id == currentTrackId,
                            isPlaying = track.id == currentTrackId && isPlaying,
                            onClick = { onPlay(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPickTileFlush(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .liquidClickable(interactionSource = interactionSource, shape = RoundedCornerShape(16.dp), type = LiquidType.CARD, onClick = onClick)
            .liquidGlassCard(RoundedCornerShape(16.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TrackArtwork(
            uri = track.uri,
            artworkUrl = track.artworkUrl,
            size = 46.dp,
            corner = 12.dp,
            isActive = isActive,
            isPlaying = isPlaying,
            showEqualizerOverlay = isActive
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                color = if (isActive) AccentSky else Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = Color.White.copy(alpha = 0.52f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickPickGlassCard(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val rim = if (isActive) QuickPickActiveRim else QuickPickRim
    val rimWidth = if (isActive) 1.0.dp else 0.75.dp
    Box(
        modifier = Modifier
            .size(160.dp)
            .aspectRatio(1f)
            .clickable(onClick = onClick)
            .background(QuickPickFill, RoundedCornerShape(22.dp))
            .border(rimWidth, rim, RoundedCornerShape(22.dp))
    ) {
        TrackArtwork(
            uri = track.uri,
            artworkUrl = track.artworkUrl,
            size = 160.dp,
            corner = 22.dp,
            modifier = Modifier.fillMaxSize(),
            isActive = isActive,
            isPlaying = isPlaying
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(QuickPickScrim)
                .clip(RoundedCornerShape(22.dp))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .width(140.dp)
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
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clickable(onClick = onClick)
                .background(if (isActive) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.10f), CircleShape)
                .border(0.75.dp, if (isActive) Color.White else Color.White.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) PocketIcons.pause else PocketIcons.play,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun KeepGoingCard(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .width(130.dp)
            .height(180.dp)
            .liquidClickable(interactionSource = interactionSource, shape = RoundedCornerShape(20.dp), type = LiquidType.CARD, onClick = onClick)
            .liquidGlassCard(RoundedCornerShape(20.dp))
    ) {
        TrackArtwork(
            uri = track.uri,
            artworkUrl = track.artworkUrl,
            size = 130.dp,
            corner = 20.dp,
            isActive = isActive,
            isPlaying = isPlaying,
            showEqualizerOverlay = isActive
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KeepGoingScrimBrush)
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = track.title,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PocketIcons.play,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun RankedTrackRow(
    rank: Int,
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidClickable(interactionSource = interactionSource, shape = CircleShape, type = LiquidType.ROW, onClick = onPlay)
            .liquidGlassRow(CircleShape, isActive)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "0$rank",
            color = if (isActive) AccentSky else Color.White.copy(alpha = 0.45f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(26.dp)
        )
        TrackArtwork(
            uri = track.uri,
            artworkUrl = track.artworkUrl,
            size = 40.dp,
            corner = 20.dp,
            isActive = isActive,
            isPlaying = isPlaying,
            showEqualizerOverlay = isActive
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                color = if (isActive) AccentSky else Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onToggleLike) {
            Icon(
                imageVector = if (track.liked) PocketIcons.Favorite else PocketIcons.FavoriteBorder,
                contentDescription = "Like",
                tint = if (track.liked) Color.White else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GoToTile(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .width(110.dp)
            .liquidClickable(interactionSource = interactionSource, shape = RoundedCornerShape(16.dp), type = LiquidType.CARD, onClick = onClick)
            .liquidGlassCard(RoundedCornerShape(16.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TrackArtwork(
            uri = track.uri,
            artworkUrl = track.artworkUrl,
            size = 94.dp,
            corner = 12.dp,
            isActive = isActive,
            isPlaying = isPlaying,
            showEqualizerOverlay = isActive
        )
        Text(
            text = track.title,
            color = if (isActive) AccentSky else Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryTab(
    tracks: List<AudioTrack>,
    playlists: List<UserPlaylist>,
    selectedPlaylistId: String?,
    onSelectPlaylist: (String?) -> Unit,
    onCreatePlaylistClick: () -> Unit,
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
    // 0 = All, 1 = Liked, 2 = Playlists
    var filterMode by remember { mutableIntStateOf(0) }
    val selectedPlaylist = selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    if (selectedPlaylist != null) {
        PlaylistDetailView(
            playlist = selectedPlaylist,
            allTracks = tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            bottomPadding = bottomPadding,
            onBack = { onSelectPlaylist(null) },
            onPlayAll = { list ->
                list.firstOrNull()?.let { first -> onPlay(list, first) }
            },
            onPlayTrack = { list, track -> onPlay(list, track) },
            onRemoveTrack = { track -> onRemoveTrackFromPlaylist(selectedPlaylist.id, track) },
            onRename = { onRenamePlaylistClick(selectedPlaylist) },
            onDelete = { onDeletePlaylistClick(selectedPlaylist) }
        )
        return
    }

    val displayed = when (filterMode) {
        1 -> tracks.filter { it.liked }
        else -> tracks
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassFilterPill(
                label = "All (${tracks.size})",
                selected = filterMode == 0,
                onClick = { filterMode = 0 }
            )
            GlassFilterPill(
                label = "Liked (${tracks.count { it.liked }})",
                selected = filterMode == 1,
                onClick = { filterMode = 1 }
            )
            GlassFilterPill(
                label = "Playlists (${playlists.size})",
                selected = filterMode == 2,
                onClick = { filterMode = 2 }
            )
        }

        Spacer(Modifier.height(14.dp))

        if (filterMode == 2) {
            PlaylistsSectionContent(
                playlists = playlists,
                bottomPadding = bottomPadding,
                onCreateClick = onCreatePlaylistClick,
                onOpenPlaylist = { onSelectPlaylist(it.id) },
                onRenamePlaylist = onRenamePlaylistClick,
                onDeletePlaylist = onDeletePlaylistClick
            )
        } else if (displayed.isEmpty()) {
            EmptyStateCard(
                title = if (filterMode == 1) "No liked songs" else "Library is empty",
                subtitle = if (filterMode == 1) "Tap the heart on any song to keep favorites here." else "Tap Scan in the top bar to load music from your device."
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().background(Color.Black),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(displayed, key = { it.id }) { track ->
                    val isActive = track.id == currentTrackId
                    TrackRowCard(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        onPlay = { onPlay(displayed, track) },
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
private fun GlassFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .liquidClickable(interactionSource = interactionSource, shape = PillShape, type = LiquidType.PILL, onClick = onClick)
            .liquidGlassPill(PillShape, selected)
            .padding(horizontal = 15.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SearchTab(
    query: String,
    setQuery: (String) -> Unit,
    searchMode: SearchMode,
    onSearchModeChange: (SearchMode) -> Unit,
    onlineSearchState: OnlineSearchState,
    onRetryOnline: () -> Unit,
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    listState: LazyListState,
    onPlay: (AudioTrack) -> Unit,
    onToggleLike: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = setQuery,
            modifier = Modifier.fillMaxWidth().liquidGlassInput(PillShape),
            placeholder = {
                Text("Songs, artists, or format", color = Color.White.copy(alpha = 0.42f))
            },
            leadingIcon = {
                Icon(PocketIcons.Search, contentDescription = null, tint = AccentSky)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    val clearInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .liquidClickable(interactionSource = clearInteraction, shape = CircleShape, type = LiquidType.ICON, onClick = { setQuery("") }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(PocketIcons.Close, contentDescription = "Clear", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = PillShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentSky.copy(alpha = 0.65f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedContainerColor = Color.White.copy(alpha = 0.055f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.035f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AccentSky
            )
        )

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchMode.entries.forEach { mode ->
                GlassFilterPill(
                    label = if (mode == SearchMode.LOCAL) "Lokal" else "Online",
                    selected = searchMode == mode,
                    onClick = { onSearchModeChange(mode) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (searchMode == SearchMode.ONLINE) {
            when (onlineSearchState) {
                OnlineSearchState.Idle -> EmptyStateCard(
                    title = "Cari musik online",
                    subtitle = "Ketik minimal 2 karakter untuk mulai mencari."
                )
                OnlineSearchState.Loading -> EmptyStateCard(
                    title = "Mencari musik online",
                    subtitle = "Tunggu sebentar..."
                )
                OnlineSearchState.Empty -> EmptyStateCard(
                    title = "Tidak ada hasil online",
                    subtitle = "Coba judul atau nama artis lain."
                )
                is OnlineSearchState.Error -> {
                    EmptyStateCard(
                        title = "Pencarian online gagal",
                        subtitle = onlineSearchState.message
                    )
                    GlassFilterPill(label = "Coba Lagi", selected = false, onClick = onRetryOnline)
                }
                is OnlineSearchState.Success -> if (tracks.isEmpty()) {
                    EmptyStateCard(title = "Tidak ada hasil online", subtitle = "Coba judul atau nama artis lain.")
                }
            }
        } else if (tracks.isEmpty()) {
            EmptyStateCard(
                title = "No matching songs",
                subtitle = if (query.isBlank()) "Scan your library first to search songs." else "Try a different title, artist, or format."
            )
        }
        if (tracks.isNotEmpty()) {
            val rowBrush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.08f)))
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().background(rowBrush),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding)
            ) {
                items(tracks, key = { it.id }, contentType = { "online_track" }) { track ->
                    val isActive = track.id == currentTrackId
                    TrackRowCard(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        onPlay = { onPlay(track) },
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
private fun TrackRowCard(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit
) {
    val titleColor by animateColorAsState(
        targetValue = if (isActive) AccentSky else Color.White,
        animationSpec = tween(220),
        label = "trackTitleColor"
    )
    var menuExpanded by remember { mutableStateOf(false) }
    val rowInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidClickable(interactionSource = rowInteraction, shape = CircleShape, type = LiquidType.ROW, onClick = onPlay)
            .liquidGlassRow(CircleShape, isActive)
            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TrackArtwork(
            uri = track.uri,
            artworkUrl = track.artworkUrl,
            size = 46.dp,
            corner = 23.dp,
            isActive = isActive,
            isPlaying = isPlaying,
            showEqualizerOverlay = isActive
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                FormatTag(format = track.format, active = isActive)
                Text(
                    text = formatDuration(track.durationMs),
                    color = AccentSky.copy(alpha = if (isActive) 0.92f else 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "· ${track.artist}",
                    color = Color.White.copy(alpha = 0.54f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            val likeInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .liquidClickable(interactionSource = likeInteraction, shape = CircleShape, type = LiquidType.ICON, onClick = onToggleLike),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (track.liked) PocketIcons.Favorite else PocketIcons.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (track.liked) Color.White else Color.White.copy(alpha = 0.48f),
                    modifier = Modifier.size(19.dp)
                )
            }

            Box {
                val menuInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .liquidClickable(interactionSource = menuInteraction, shape = CircleShape, type = LiquidType.ICON, onClick = { menuExpanded = true }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PocketIcons.MoreVert,
                        contentDescription = "Queue options",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.liquidGlassPanel(RoundedCornerShape(16.dp), elevated = true),
                    containerColor = Color.Transparent,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next", color = Color.White) },
                        leadingIcon = {
                            Icon(PocketIcons.PlaylistPlay, contentDescription = null, tint = AccentSky)
                        },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue", color = Color.White) },
                        leadingIcon = {
                            Icon(PocketIcons.PlaylistAdd, contentDescription = null, tint = AccentSky)
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun TrackArtwork(
    uri: Uri,
    size: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    showEqualizerOverlay: Boolean = false,
    artworkUrl: String? = null
) {
    val context = LocalContext.current
    val targetMaxDimPx = if (size <= 140.dp) 256 else 1536
    val includePalette = false
    val remoteArtworkUrl = artworkUrl?.trim()?.takeIf { it.isNotEmpty() }
    val cachedArtwork = remember(uri, remoteArtworkUrl, targetMaxDimPx, includePalette) {
        if (remoteArtworkUrl == null) MetadataLoader.getCachedArtwork(uri, targetMaxDimPx, includePalette) else null
    }
    var artwork by remember(uri, remoteArtworkUrl, targetMaxDimPx, includePalette) {
        mutableStateOf(cachedArtwork)
    }
    LaunchedEffect(uri, remoteArtworkUrl, targetMaxDimPx, includePalette) {
        artwork = if (remoteArtworkUrl != null) {
            MetadataLoader.loadArtworkUrl(remoteArtworkUrl, targetMaxDimPx)
        } else if (artwork == null) {
            MetadataLoader.loadArtwork(
                context = context,
                uri = uri,
                maxDimPx = targetMaxDimPx,
                includePalette = includePalette
            )
        } else {
            artwork
        }
    }
    val bitmap = artwork?.bitmap
    val imageBitmap = remember(uri, targetMaxDimPx, includePalette, bitmap) {
        bitmap?.asImageBitmap()
    }

    Box(
        modifier = modifier
            .size(size)
            .liquidGlassRow(RoundedCornerShape(corner), isActive),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (showEqualizerOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.44f)),
                    contentAlignment = Alignment.Center
                ) {
                    EqualizerBars(isPlaying = isPlaying, color = AccentSky)
                }
            }
        } else if (showEqualizerOverlay) {
            EqualizerBars(isPlaying = isPlaying, color = AccentSky)
        } else {
            Icon(
                imageVector = PocketIcons.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size((size * 0.46f).coerceAtMost(76.dp))
            )
        }
    }
}

@Composable
private fun EqualizerBars(
    isPlaying: Boolean,
    color: Color
) {
    val transition = if (isPlaying) rememberInfiniteTransition(label = "eqBars") else null
    val anim1 = transition?.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.96f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq1"
    )
    val anim2 = transition?.animateFloat(
        initialValue = 0.92f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(
            animation = tween(560, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq2"
    )
    val anim3 = transition?.animateFloat(
        initialValue = 0.42f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(490, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq3"
    )

    Canvas(Modifier.width(14.dp).height(16.dp)) {
        val barWidth = 3.dp.toPx()
        val radius = CornerRadius(barWidth / 2f)
        repeat(3) { index ->
            val fraction = when (index) {
                0 -> anim1?.value ?: 0.24f
                1 -> anim2?.value ?: 0.34f
                else -> anim3?.value ?: 0.24f
            }
            val height = size.height * fraction
            drawRoundRect(color, Offset(index * (size.width - barWidth) / 2f, size.height - height),
                Size(barWidth, height), radius)
        }
    }
}

@Composable
private fun FormatTag(format: String, active: Boolean) {
    Box(
        modifier = Modifier
            .liquidGlassPill(PillShape, active)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = format,
            color = if (active) Color.White else Color.White.copy(alpha = 0.80f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PlayPauseMorphIcon(
    isPlaying: Boolean,
    tint: Color,
    size: Dp
) {
    AnimatedContent(
        targetState = isPlaying,
        transitionSpec = {
            (scaleIn(initialScale = 0.72f, animationSpec = tween(180)) + fadeIn(tween(150)))
                .togetherWith(scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(110)))
        },
        label = "playPauseMorph"
    ) { playing ->
        Icon(
            imageVector = if (playing) PocketIcons.pause else PocketIcons.play,
            contentDescription = if (playing) "Pause" else "Play",
            tint = tint,
            modifier = Modifier.size(size)
        )
    }
}

@Composable
private fun MiniPlayerCard(
    track: AudioTrack,
    formatRevision: Int,
    isPlaying: Boolean,
    progress: Float,
    compact: Boolean,
    modifier: Modifier,
    enabled: Boolean = true,
    onOpen: () -> Unit,
    onOpenQueue: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    val miniInteraction = remember { MutableInteractionSource() }
    val cardShape = CircleShape
    val glassStyle = LocalGlassStyle.current
    val clearTextShadow = rememberClearTextShadow(glassStyle)
    val isLensGlass = glassStyle == GlassStyle.LIQUID || glassStyle == GlassStyle.CLEAR
    val artworkSize = if (compact) 36.dp else 44.dp
    val sideButtonSize = if (compact) 30.dp else 34.dp
    val playButtonSize = if (compact) 34.dp else 38.dp
    val horizontalPadding = if (compact) 6.dp else 10.dp
    val rowSpacing = if (compact) 4.dp else 10.dp
    val controlSpacing = if (compact) 4.dp else 6.dp

    Box(
        modifier = modifier
            .glassOuterShadow(style = glassStyle, shape = cardShape)
            .liquidClickable(interactionSource = miniInteraction, shape = cardShape, type = LiquidType.CARD, enabled = enabled, onClick = onOpen)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .experimentalGlassBackdrop(
                    style = glassStyle,
                    shape = cardShape,
                    cornerRadius = 999.dp
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding)
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rowSpacing)
        ) {
            TrackArtwork(
                uri = track.uri,
                artworkUrl = track.artworkUrl,
                size = artworkSize,
                corner = artworkSize / 2
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = Color.White,
                    style = if (clearTextShadow != null) {
                        MaterialTheme.typography.bodyMedium.copy(shadow = clearTextShadow)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${remember(track, formatRevision) { streamFormatLabel(track) }}",

                    color = Color.White.copy(alpha = 0.72f),
                    style = if (clearTextShadow != null) {
                        MaterialTheme.typography.labelSmall.copy(shadow = clearTextShadow)
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(controlSpacing), verticalAlignment = Alignment.CenterVertically) {
                val queueInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(sideButtonSize)
                        .liquidClickable(interactionSource = queueInteraction, shape = CircleShape, type = LiquidType.ICON, enabled = enabled, onClick = onOpenQueue)
                        .then(
                            if (isLensGlass) {
                                Modifier
                                    .clearGlassIconScrim(glassStyle, CircleShape)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            } else {
                                Modifier.liquidGlassPill(CircleShape, false)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PocketIcons.QueueMusic,
                        contentDescription = "Queue",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                val playInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .liquidClickable(interactionSource = playInteraction, shape = CircleShape, type = LiquidType.ICON, enabled = enabled, enableHaptic = true, onClick = onTogglePlay)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isLensGlass) 0.12f else 0.16f))
                        .clearGlassIconScrim(glassStyle, CircleShape)
                        .border(0.9.dp, Color.White.copy(alpha = if (isLensGlass) 0.55f else 0.70f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    PlayPauseMorphIcon(
                        isPlaying = isPlaying,
                        tint = Color.White,
                        size = 21.dp
                    )
                }

                val nextInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(sideButtonSize)
                        .liquidClickable(interactionSource = nextInteraction, shape = CircleShape, type = LiquidType.ICON, enabled = enabled, enableHaptic = true, onClick = onNext)
                        .then(
                            if (isLensGlass) {
                                Modifier
                                    .clearGlassIconScrim(glassStyle, CircleShape)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            } else {
                                Modifier.liquidGlassPill(CircleShape, false)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PocketIcons.SkipNext,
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 7.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.30f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
        }
    }
}

private const val HomeTabId = 0
private data class NavItem(val tabId: Int, val label: String, val icon: ImageVector)

@Composable
private fun LiquidGlassNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isInteractive: Boolean = true
) {
    val glassStyle = LocalGlassStyle.current
    val clearTextShadow = rememberClearTextShadow(glassStyle)
    val navItems = remember {
        listOf(
            NavItem(HomeTabId, "Home", PocketIcons.Home),
            NavItem(1, "Search", PocketIcons.Search),
            NavItem(2, "Library", PocketIcons.LibraryMusic)
        )
    }
    val activeSlot = navItems.indexOfFirst { it.tabId == selectedTab }.coerceAtLeast(0)
    val currentNavItems by rememberUpdatedState(navItems)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val bubbleExpand = remember { Animatable(0f) }
    val gestureScope = rememberCoroutineScope()
    var scrubSlot by remember { mutableStateOf<Float?>(null) }
    var pendingSlot by remember { mutableIntStateOf(-1) }
    var previousBubbleCenter by remember { mutableFloatStateOf(activeSlot + 0.5f) }
    var movingRight by remember { mutableStateOf(true) }
    val hoveredSlot by remember(activeSlot) {
        derivedStateOf { scrubSlot?.toInt()?.coerceIn(navItems.indices) ?: pendingSlot.takeIf { it >= 0 } ?: activeSlot }
    }
    var bubbleJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(activeSlot) {
        pendingSlot = -1
    }

    fun animateBubble(expand: Boolean, tap: Boolean = false) {
        bubbleJob?.cancel()
        bubbleJob = gestureScope.launch {
            if (tap) {
                bubbleExpand.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 320f))
                bubbleExpand.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 280f))
            } else {
                bubbleExpand.animateTo(
                    if (expand) 1f else 0f,
                    spring(dampingRatio = 0.85f, stiffness = 290f)
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .glassOuterShadow(style = glassStyle, shape = PillShape)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .experimentalGlassBackdrop(
                    style = glassStyle,
                    shape = PillShape,
                    cornerRadius = 999.dp
                )
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val targetCenter = hoveredSlot + 0.5f
            LaunchedEffect(targetCenter) {
                movingRight = targetCenter >= previousBubbleCenter
                previousBubbleCenter = targetCenter
            }
            val bubbleCenter = targetCenter
            val isScrubbing by remember { derivedStateOf { scrubSlot != null } }
            val tabWidth = maxWidth / navItems.size
            LaunchedEffect(activeSlot, tabWidth, isInteractive) {
                if (!isInteractive) {
                    bubbleJob?.cancel()
                    scrubSlot = null
                    pendingSlot = -1
                    bubbleExpand.snapTo(0f)
                } else if (pendingSlot == activeSlot) {
                    pendingSlot = -1
                }
            }
            val startStiffness = when {
                isScrubbing -> 320f
                movingRight -> 260f
                else -> 320f
            }
            val endStiffness = when {
                isScrubbing -> 320f
                movingRight -> 320f
                else -> 260f
            }
            val edgeDamping = 0.85f
            val pillStart = animateDpAsState(
                targetValue = tabWidth * (bubbleCenter - 0.5f),
                animationSpec = spring(dampingRatio = edgeDamping, stiffness = startStiffness),
                label = "navPillLeadingEdge"
            )
            val pillEnd = animateDpAsState(
                targetValue = tabWidth * (bubbleCenter + 0.5f),
                animationSpec = spring(dampingRatio = edgeDamping, stiffness = endStiffness),
                label = "navPillTrailingEdge"
            )
            Box(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val left = pillStart.value.roundToPx()
                        val width = (pillEnd.value.roundToPx() - left).coerceIn(0, constraints.maxWidth)
                        val pill = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                        layout(constraints.maxWidth, pill.height) { pill.placeRelative(left, 0) }
                    }
                    .fillMaxHeight()
                    .graphicsLayer {
                        val scrub = scrubSlot?.coerceIn(0.5f, navItems.size - 0.5f)
                        translationX = if (scrub == null) 0f else
                            scrub * tabWidth.toPx() - (pillStart.value.toPx() + pillEnd.value.toPx()) * 0.5f
                        scaleX = 1f + 0.035f * bubbleExpand.value
                        scaleY = 1f + 0.05f * bubbleExpand.value
                    }
                    .liquidGlassPill(PillShape, true)
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isInteractive) {
                        if (!isInteractive) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val slotWidthPx = size.width.toFloat() / currentNavItems.size
                            var slot = (down.position.x / slotWidthPx).toInt()
                                .coerceIn(0, currentNavItems.lastIndex)
                            var dragging = false
                            var canceled = false
                            var released = false
                            var distance = 0f
                            var x = down.position.x
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.any { it.id != down.id && it.pressed }) {
                                        canceled = true
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || change.isConsumed) {
                                        canceled = true
                                        break
                                    }
                                    x = change.position.x
                                    distance += (change.position - change.previousPosition).getDistance()
                                    if (!change.pressed) {
                                        released = true
                                        break
                                    }
                                    if (distance >= viewConfiguration.touchSlop) dragging = true
                                    if (dragging) {
                                        slot = (x / slotWidthPx).toInt()
                                            .coerceIn(0, currentNavItems.lastIndex)
                                        scrubSlot = x / slotWidthPx
                                        if (bubbleJob?.isActive != true) animateBubble(expand = true)
                                        change.consume()
                                    }
                                }
                            } finally {
                                if (canceled || !released) {
                                    scrubSlot = null
                                    pendingSlot = -1
                                    animateBubble(expand = false)
                                } else {
                                    if (!dragging) {
                                        slot = (down.position.x / slotWidthPx).toInt()
                                            .coerceIn(0, currentNavItems.lastIndex)
                                        animateBubble(expand = true, tap = true)
                                    } else {
                                        slot = scrubSlot?.toInt()?.coerceIn(0, currentNavItems.lastIndex) ?: slot
                                    }
                                    val targetTab = currentNavItems[slot].tabId
                                    pendingSlot = slot
                                    scrubSlot = null
                                    currentOnSelectTab(targetTab)
                                    if (dragging) animateBubble(expand = false)
                                }
                            }
                        }
                    }
            ) {
                navItems.forEachIndexed { index, item ->
                    val selected = index == hoveredSlot
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                        animationSpec = tween(200),
                        label = "navTint_$index"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(PillShape),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = contentColor,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = item.label,
                            color = contentColor,
                            style = if (clearTextShadow != null) {
                                MaterialTheme.typography.labelLarge.copy(shadow = clearTextShadow)
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullPlayerOverlay(
    track: AudioTrack,
    formatRevision: Int,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    expandProgress: Animatable<Float, AnimationVector1D>,
    dragHandleModifier: Modifier,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onlineMusicRepository: OnlineMusicRepository
) {
    val context = LocalContext.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val sliderFraction = draggingFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val lyricsData by produceState<LyricsData>(initialValue = LyricsData.None, key1 = track.uri) {
        value = if (track.source == TrackSource.YOUTUBE) {
            onlineMusicRepository.loadLyrics(track).getOrElse { LyricsData.None }
        } else {
            MetadataLoader.loadLyrics(context, track.uri)
        }
    }

    val artBreathScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.93f,
        animationSpec = IosSpring,
        label = "artBreathScale"
    )

    val fullBackgroundBrush = remember { Brush.linearGradient(listOf(Color(0xFF141414), Color(0xFF080808), Color.Black)) }

    val subtitleText = if (track.album.isNotBlank()) {
        "${track.artist} - ${track.album}"
    } else {
        track.artist
    }

    val glassStyle = LocalGlassStyle.current
    val clearTextShadow = rememberClearTextShadow(glassStyle)

    Box(Modifier.fillMaxSize().background(fullBackgroundBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(dragHandleModifier)
                    .graphicsLayer {
                        val p = expandProgress.value.coerceIn(0f, 1f)
                        alpha = ((p - 0.45f) / 0.25f).coerceIn(0f, 1f)
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(Modifier.width(42.dp).height(4.dp).background(Color.White.copy(alpha = 0.34f), CircleShape))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val closeInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidClickable(interactionSource = closeInteraction, shape = CircleShape, type = LiquidType.ICON, onClick = onClose)
                            .liquidGlassPill(CircleShape, false)
                            .clearGlassIconScrim(glassStyle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PocketIcons.KeyboardArrowDown,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val lyricsInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidClickable(
                                    interactionSource = lyricsInteraction,
                                    shape = CircleShape,
                                    type = LiquidType.ICON,
                                    onClick = onToggleLyrics
                                )
                                .liquidGlassPill(CircleShape, false)
                                .background(if (showLyrics) AccentSky.copy(alpha = 0.18f) else Color.Transparent, CircleShape)
                                .clearGlassIconScrim(glassStyle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PocketIcons.FormatQuote,
                                contentDescription = "Lyrics",
                                tint = if (showLyrics) AccentSky else Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        val queueInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidClickable(interactionSource = queueInteraction, shape = CircleShape, type = LiquidType.ICON, onClick = onOpenQueue)
                                .liquidGlassPill(CircleShape, false)
                                .clearGlassIconScrim(glassStyle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PocketIcons.QueueMusic,
                                contentDescription = "Queue",
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Box {
                            var moreMenuExpanded by remember { mutableStateOf(false) }
                            val moreInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .liquidClickable(
                                        interactionSource = moreInteraction,
                                        shape = CircleShape,
                                        type = LiquidType.ICON,
                                        onClick = { moreMenuExpanded = true }
                                    )
                                    .liquidGlassPill(CircleShape, false)
                                    .clearGlassIconScrim(glassStyle, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = PocketIcons.MoreVert,
                                    contentDescription = "More",
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false },
                                offset = DpOffset(x = 0.dp, y = 6.dp),
                                modifier = Modifier.liquidGlassPanel(RoundedCornerShape(16.dp), elevated = true),
                                containerColor = Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Add to playlist", color = Color.White) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = PocketIcons.PlaylistAdd,
                                            contentDescription = null,
                                            tint = AccentSky
                                        )
                                    },
                                    onClick = {
                                        moreMenuExpanded = false
                                        onAddToPlaylist()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = showLyrics,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                transitionSpec = {
                    fadeIn(tween(260)).togetherWith(fadeOut(tween(180)))
                },
                label = "artworkLyricsCrossfade"
            ) { lyricsVisible ->
                if (!lyricsVisible) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackArtwork(
                            uri = track.uri,
                            artworkUrl = track.artworkUrl,
                            size = 248.dp,
                            corner = 24.dp,
                            isActive = isPlaying,
                            isPlaying = isPlaying,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = artBreathScale
                                    scaleY = artBreathScale
                                    shadowElevation = 18.dp.toPx()
                                    shape = RoundedCornerShape(24.dp)
                                    clip = true
                                }
                                .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(24.dp))
                        )
                    }
                } else {
                    FullPlayerLyricsView(
                        lyrics = lyricsData,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        onSeek = onSeek
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = ((expandProgress.value - 0.48f) / 0.24f).coerceIn(0f, 1f)
                    }
                    .liquidGlassPanel(LiquidCardShape)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Now Playing",
                            color = Color.White.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = track.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleText,
                            color = Color.White.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    val heartInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidClickable(interactionSource = heartInteraction, shape = CircleShape, type = LiquidType.ICON, enableHaptic = true, onClick = onToggleLike)
                            .liquidGlassPill(CircleShape, false)
                            .clearGlassIconScrim(glassStyle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (track.liked) PocketIcons.Favorite else PocketIcons.FavoriteBorder,
                            contentDescription = "Like",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (!showLyrics) {
                    val preview = (lyricsData as? LyricsData.Synced)?.lines?.lastOrNull { it.timeMs <= positionMs }
                    if (preview != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = preview.text,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .liquidGlassPill(PillShape, false)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = remember(track, formatRevision) { streamFormatLabel(track) }.uppercase(Locale.ROOT),
                            color = Color.White.copy(alpha = 0.92f),
                            style = if (clearTextShadow != null) {
                                MaterialTheme.typography.labelSmall.copy(shadow = clearTextShadow)
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                LiquidGlassSeekBar(
                    fraction = sliderFraction,
                    onScrub = { draggingFraction = it },
                    onScrubFinished = { finalFraction ->
                        onSeek((finalFraction * safeDuration).toLong())
                        draggingFraction = null
                    }
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val shownMs = draggingFraction?.let { (it * safeDuration).toLong() } ?: positionMs
                    Text(
                        text = formatDuration(shownMs),
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = formatDuration(durationMs),
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeToggleButton(
                        icon = PocketIcons.Shuffle,
                        contentDescription = "Shuffle",
                        active = shuffleEnabled,
                        onClick = onToggleShuffle
                    )

                    val prevInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .liquidClickable(interactionSource = prevInteraction, shape = CircleShape, type = LiquidType.ICON, enableHaptic = true, onClick = onPrevious)
                            .liquidGlassPill(CircleShape, false)
                            .clearGlassIconScrim(glassStyle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PocketIcons.FastRewind,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    val playInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .liquidClickable(interactionSource = playInteraction, shape = CircleShape, type = LiquidType.ICON, enableHaptic = true, onClick = onTogglePlay)
                            .graphicsLayer { translationY = 1.5.dp.toPx() }
                            .liquidGlassPill(CircleShape, false)
                            .background(Color.White.copy(alpha = if (glassStyle == GlassStyle.LIQUID || glassStyle == GlassStyle.CLEAR) 0.10f else 0.16f), CircleShape)
                            .clearGlassIconScrim(glassStyle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayPauseMorphIcon(
                            isPlaying = isPlaying,
                            tint = Color.White,
                            size = 34.dp
                        )
                    }

                    val nextInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .liquidClickable(interactionSource = nextInteraction, shape = CircleShape, type = LiquidType.ICON, enableHaptic = true, onClick = onNext)
                            .liquidGlassPill(CircleShape, false)
                            .clearGlassIconScrim(glassStyle, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PocketIcons.FastForward,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                    val repeatIcon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                        PocketIcons.RepeatOne
                    } else {
                        PocketIcons.Repeat
                    }
                    ModeToggleButton(
                        icon = repeatIcon,
                        contentDescription = when (repeatMode) {
                            Player.REPEAT_MODE_ALL -> "Repeat All"
                            Player.REPEAT_MODE_ONE -> "Repeat One"
                            else -> "Repeat Off"
                        },
                        active = repeatActive,
                        onClick = onToggleRepeat
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun LiquidGlassSeekBar(
    fraction: Float,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val currentOnScrub by rememberUpdatedState(onScrub)
    val currentOnScrubFinished by rememberUpdatedState(onScrubFinished)
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isDragging = true
                    val thumbRadiusPx = 15.dp.toPx()
                    val usableWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                    fun fractionFor(x: Float): Float =
                        ((x - thumbRadiusPx) / usableWidth).coerceIn(0f, 1f)

                    var lastFraction = fractionFor(down.position.x)
                    currentOnScrub(lastFraction)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            change.consume()
                            isDragging = false
                            currentOnScrubFinished(lastFraction)
                            break
                        }
                        lastFraction = fractionFor(change.position.x)
                        currentOnScrub(lastFraction)
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val animatedTrackHeight by animateDpAsState(
            targetValue = if (isDragging) 10.dp else 6.dp,
            animationSpec = IosSpringDp,
            label = "trackHeightAnim"
        )
        val animatedThumbRadius by animateDpAsState(
            targetValue = if (isDragging) 15.dp else 11.dp,
            animationSpec = IosSpringDp,
            label = "thumbRadiusAnim"
        )

        val rimStroke = with(LocalDensity.current) { remember(this) { Stroke(width = 1.2.dp.toPx()) } }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackHeightPx = animatedTrackHeight.toPx()
            val thumbRadiusPx = animatedThumbRadius.toPx()
            val usableWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val trackTop = (size.height - trackHeightPx) / 2f
            val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(thumbRadiusPx, trackTop),
                size = Size(usableWidth, trackHeightPx),
                cornerRadius = corner
            )

            val filledWidth = usableWidth * clamped
            if (filledWidth > 0.5f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.90f),
                    topLeft = Offset(thumbRadiusPx, trackTop),
                    size = Size(filledWidth, trackHeightPx),
                    cornerRadius = corner
                )
            }

            val thumbCenter = Offset(thumbRadiusPx + filledWidth, size.height / 2f)
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = thumbRadiusPx,
                center = thumbCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = thumbRadiusPx - rimStroke.width / 2f,
                center = thumbCenter,
                style = rimStroke
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullPlayerLyricsView(
    lyrics: LyricsData,
    isPlaying: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit
) {
    when (lyrics) {
        LyricsData.None -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassPanel(LiquidCardShape),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = PocketIcons.FormatQuote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.48f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "No embedded lyrics found in this file",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        is LyricsData.Plain -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassPanel(LiquidCardShape),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(lyrics.lines) { line ->
                    Text(
                        text = line.ifBlank { " " },
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 18.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        is LyricsData.Synced -> {
            val listState = rememberLazyListState()
            val activeIndex = remember(lyrics.lines, positionMs) {
                lyrics.lines.indexOfLast { it.timeMs <= positionMs }
            }

                    var lastAutoScrolledIndex by remember { mutableIntStateOf(-1) }
            LaunchedEffect(activeIndex, isPlaying) {
                if (isPlaying && activeIndex >= 0 && activeIndex != lastAutoScrolledIndex) {
                    lastAutoScrolledIndex = activeIndex
                    listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassPanel(LiquidCardShape),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                itemsIndexed(lyrics.lines) { index, line ->
                    val isCurrent = index == activeIndex
                    val lineAlpha by animateFloatAsState(
                        targetValue = if (isCurrent) 1f else 0.38f,
                        animationSpec = tween(220),
                        label = "lyricAlpha_$index"
                    )
                    val lineScale by animateFloatAsState(
                        targetValue = if (isCurrent) 1.03f else 0.97f,
                        animationSpec = IosSpring,
                        label = "lyricScale_$index"
                    )
                    val lineElevation by animateFloatAsState(
                        targetValue = if (isCurrent) -3f else 0f,
                        animationSpec = IosSpring,
                        label = "lyricElevation_$index"
                    )
                    val lyricInteraction = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = lineScale
                                scaleY = lineScale
                                translationY = lineElevation
                                alpha = lineAlpha
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .liquidClickable(interactionSource = lyricInteraction, shape = RoundedCornerShape(14.dp), type = LiquidType.ROW, onClick = { onSeek(line.timeMs) })
                            .padding(vertical = 6.dp, horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val displayWords = line.words.ifEmpty {
                            line.text.split(Regex("\\s+")).filter { it.isNotBlank() }.map {
                                LyricWord(line.timeMs, line.timeMs + 3000L, it)
                            }
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            displayWords.forEach { word ->
                                val wordActive = positionMs in word.startMs..word.endMs
                                val wordColor by animateColorAsState(
                                    targetValue = if (wordActive) Color.White else Color.White.copy(alpha = if (isCurrent) 0.85f else 0.45f),
                                    animationSpec = tween(120),
                                    label = "wordColor"
                                )
                                val wordScale by animateFloatAsState(
                                    targetValue = if (wordActive) 1.08f else 1f,
                                    animationSpec = IosSpring,
                                    label = "wordScale"
                                )
                                Text(
                                    text = word.text,
                                    color = wordColor,
                                    style = LocalTextStyle.current.copy(
                                        shadow = if (wordActive) Shadow(
                                            color = AccentSky.copy(alpha = 0.9f),
                                            blurRadius = 18f
                                        ) else null
                                    ),
                                    fontSize = 19.sp,
                                    fontWeight = if (wordActive) FontWeight.Bold else if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                    softWrap = false,
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = wordScale
                                        scaleY = wordScale
                                        translationY = if (wordActive) -2.dp.toPx() else 0f
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        targetValue = if (active) Color.White else Color.White.copy(alpha = 0.56f),
        animationSpec = tween(200),
        label = "modeTint"
    )
    val dotScale by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = IosSpring,
        label = "modeDotScale"
    )
    val modeInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .liquidClickable(interactionSource = modeInteraction, shape = CircleShape, type = LiquidType.ICON, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(30.dp)
        )
        Box(
            modifier = Modifier
                .size(4.dp)
                .graphicsLayer {
                    scaleX = dotScale
                    scaleY = dotScale
                    alpha = dotScale
                }
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheetOverlay(
    visible: Boolean,
    queue: List<QueueEntry>,
    currentQueueIndex: Int,
    isPlaying: Boolean,
    tracks: List<AudioTrack>,
    shuffleEnabled: Boolean,
    onClose: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDragFinish: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearUpNext: () -> Unit
) {
    val backdropAlpha = animateFloatAsState(
        targetValue = if (visible) 0.70f else 0f,
        animationSpec = IosSpring,
        label = "queueBackdrop"
    )

    val showBackdrop by remember { derivedStateOf { backdropAlpha.value > 0.01f } }
    if (visible || showBackdrop) {
        val dismissInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawRect(Color.Black, alpha = backdropAlpha.value.coerceIn(0f, 1f))
                    drawContent()
                }
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = dismissInteraction,
                            indication = null,
                            onClick = onClose
                        )
                    } else {
                        Modifier
                    }
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = IosSpringOffset,
            initialOffsetY = { it }
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            animationSpec = IosSpringOffset,
            targetOffsetY = { it }
        ) + fadeOut(tween(160))
    ) {
        val nowPlaying = queue.getOrNull(currentQueueIndex)
        val upNextIndexed = if (currentQueueIndex >= 0 && currentQueueIndex < queue.lastIndex) {
            queue.mapIndexed { index, entry -> index to entry }.drop(currentQueueIndex + 1)
        } else {
            emptyList()
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val sheetInteraction = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .liquidGlassPanel(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), elevated = true)
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .animateContentSize(spring(dampingRatio = 0.88f, stiffness = 300f))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f))
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Playback Queue",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${queue.size} in queue",
                            color = Color.White.copy(alpha = 0.54f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (upNextIndexed.isNotEmpty()) {
                            val clearInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .liquidClickable(interactionSource = clearInteraction, shape = PillShape, type = LiquidType.PILL, onClick = onClearUpNext)
                                    .liquidGlassPill(PillShape, false)
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = PocketIcons.DeleteOutline,
                                    contentDescription = "Clear Up Next",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Clear Up Next",
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        val closeSheetInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .liquidClickable(interactionSource = closeSheetInteraction, shape = PillShape, type = LiquidType.ICON, onClick = onClose)
                                .liquidGlassPill(PillShape, false),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PocketIcons.Close,
                                contentDescription = "Close queue",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                nowPlaying?.let { entry ->
                    val synced = tracks.firstOrNull { it.id == entry.track.id } ?: entry.track
                    Text(
                        text = "Now Playing",
                        color = AccentSky,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassRow(CircleShape, true)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TrackArtwork(
                            uri = synced.uri,
                            artworkUrl = synced.artworkUrl,
                            size = 40.dp,
                            corner = 11.dp,
                            isActive = true,
                            isPlaying = isPlaying,
                            showEqualizerOverlay = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = synced.title,
                                color = AccentSky,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${synced.artist} · ${formatDuration(synced.durationMs)}",
                                color = Color.White.copy(alpha = 0.62f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FormatTag(format = synced.format, active = true)
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Text(
                    text = if (shuffleEnabled) "Up Next (${upNextIndexed.size}) · Matikan shuffle untuk atur urutan" else "Up Next (${upNextIndexed.size})",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))

                if (upNextIndexed.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassCard(RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No upcoming tracks. Use ⋮ on any track to Play Next or Add to Queue.",
                            color = Color.White.copy(alpha = 0.56f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    var preview by remember { mutableStateOf<List<Pair<Int, QueueEntry>>?>(null) }
                    val latest by rememberUpdatedState(upNextIndexed)
                    val startDrag by rememberUpdatedState(onDragStart)
                    val finishDrag by rememberUpdatedState(onDragFinish)
                    var draggingUid by remember { mutableStateOf<Long?>(null) }
                    var pointerYInListPx by remember { mutableFloatStateOf(0f) }
                    var grabOffsetInItemPx by remember { mutableFloatStateOf(0f) }
                    val listState = rememberLazyListState()
                    val handleRects = remember { mutableMapOf<Long, Rect>() }
                    val origin = remember { mutableStateOf(Offset.Zero) }
                    val haptics = LocalHapticFeedback.current
                    var activeSwipeUid by remember { mutableStateOf<Long?>(null) }
                    val queueRef by rememberUpdatedState(queue)
                    val currentQueueIndexRef by rememberUpdatedState(currentQueueIndex)

                    LaunchedEffect(visible, draggingUid) {
                        if (!visible || draggingUid != null) {
                            activeSwipeUid = null
                        }
                    }

                    fun swapSlot() {
                        val uid = draggingUid ?: return
                        val rows = preview ?: return
                        val visibleItems = listState.layoutInfo.visibleItemsInfo
                        val item = visibleItems.firstOrNull { it.key == uid } ?: return
                        val i = item.index
                        if (rows.getOrNull(i)?.second?.uid != uid) return
                        val center = pointerYInListPx - grabOffsetInItemPx + item.size / 2f
                        val neighbor = visibleItems.firstOrNull {
                            (it.index == i + 1 && center > it.offset + it.size / 2f) ||
                                (it.index == i - 1 && center < it.offset + it.size / 2f)
                        } ?: return
                        if (rows.getOrNull(neighbor.index)?.second?.uid != neighbor.key) return
                        preview = rows.toMutableList().apply { add(neighbor.index, removeAt(i)) }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val swap by rememberUpdatedState(::swapSlot)
                    val density = LocalDensity.current
                    val edgePx = with(density) { 56.dp.toPx() }
                    val maxScrollSpeedPxPerSec = with(density) { 360.dp.toPx() }

                    LaunchedEffect(draggingUid) {
                        if (draggingUid == null) return@LaunchedEffect
                        var lastFrameNanos = 0L
                        var smoothedVelocityPxPerSec = 0f
                        while (draggingUid != null) {
                            val frameNanos = withFrameNanos { it }
                            if (lastFrameNanos == 0L) {
                                lastFrameNanos = frameNanos
                                continue
                            }
                            val dtSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.032f)
                            lastFrameNanos = frameNanos

                            val layout = listState.layoutInfo
                            val viewTop = 0f
                            val viewBottom = layout.viewportSize.height.toFloat()
                            val clampedY = pointerYInListPx.coerceIn(viewTop, viewBottom)

                            val topRatio = ((viewTop + edgePx - clampedY) / edgePx).coerceIn(0f, 1f)
                            val bottomRatio = ((clampedY - (viewBottom - edgePx)) / edgePx).coerceIn(0f, 1f)

                            val targetVelocityPxPerSec = when {
                                topRatio > 0f && listState.canScrollBackward ->
                                    -(topRatio * topRatio) * maxScrollSpeedPxPerSec
                                bottomRatio > 0f && listState.canScrollForward ->
                                    (bottomRatio * bottomRatio) * maxScrollSpeedPxPerSec
                                else -> 0f
                            }

                            val blend = (dtSec * 14f).coerceIn(0f, 1f)
                            smoothedVelocityPxPerSec += (targetVelocityPxPerSec - smoothedVelocityPxPerSec) * blend

                            if (kotlin.math.abs(smoothedVelocityPxPerSec) > 1f && targetVelocityPxPerSec != 0f) {
                                val scrolled = listState.scrollBy(smoothedVelocityPxPerSec * dtSec)
                                if (scrolled != 0f) swap()
                            } else if (targetVelocityPxPerSec == 0f) {
                                smoothedVelocityPxPerSec = 0f
                            }
                        }
                    }

                    Box(Modifier.fillMaxWidth()
                        .onGloballyPositioned { origin.value = it.positionInRoot() }
                        .pointerInput(visible, shuffleEnabled) {
                            if (!visible || shuffleEnabled) return@pointerInput
                            awaitEachGesture {
                                val pass = PointerEventPass.Initial
                                val down = awaitFirstDown(pass = pass)
                                val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                    handleRects[it.key as? Long ?: return@firstOrNull false]?.contains(down.position) == true
                                } ?: return@awaitEachGesture
                                val original = latest
                                val source = original.getOrNull(item.index) ?: return@awaitEachGesture
                                if (source.second.uid != item.key) return@awaitEachGesture
                                down.consume()
                                preview = original
                                draggingUid = source.second.uid
                                grabOffsetInItemPx = down.position.y - item.offset
                                pointerYInListPx = down.position.y
                                var destination = -1
                                try {
                                    startDrag()
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    while (true) {
                                        val change = awaitPointerEvent(pass).changes.singleOrNull() ?: break
                                        if (change.id != down.id || change.isConsumed) break
                                        change.consume()
                                        pointerYInListPx = change.position.y
                                        swap()
                                        if (!change.pressed) {
                                            val target = preview?.indexOfFirst { it.second.uid == source.second.uid } ?: -1
                                            destination = original.getOrNull(target)?.first ?: -1
                                            break
                                        }
                                    }
                                } finally {
                                    draggingUid = null
                                    preview = null
                                    finishDrag(source.first, destination)
                                }
                            }
                        }) {
                        val localUpNext = preview ?: upNextIndexed
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth(),
                            userScrollEnabled = draggingUid == null,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            itemsIndexed(
                                items = localUpNext,
                                key = { _, (_, entry) -> entry.uid }
                            ) { listIndex, (actualIndex, entry) ->
                                val synced = tracks.firstOrNull { it.id == entry.track.id } ?: entry.track
                                DisposableEffect(entry.uid) { onDispose { handleRects.remove(entry.uid) } }
                                val isBeingDragged = draggingUid == entry.uid
                                val isBeingDraggedRef by rememberUpdatedState(isBeingDragged)
                                val draggingUidRef by rememberUpdatedState(draggingUid)
                                val offsetX = remember(entry.uid) { Animatable(0f) }
                                val scope = rememberCoroutineScope()
                                val itemDensity = LocalDensity.current
                                val thresholdPx = with(itemDensity) { 110.dp.toPx() }
                                val flickVelocityPxPerSec = with(itemDensity) { 650.dp.toPx() }
                                val swipeDirection by remember(thresholdPx) {
                                    derivedStateOf { if (kotlin.math.abs(offsetX.value) <= 1f) 0 else offsetX.value.compareTo(0f) }
                                }
                                val swipeAnimJob = remember(entry.uid) { mutableStateOf<Job?>(null) }
                                var isRemoving by remember(entry.uid) { mutableStateOf(false) }
                                val rowPosInContainer = remember(entry.uid) { mutableStateOf(Offset.Zero) }
                                val actualIndexRef by rememberUpdatedState(actualIndex)
                                val onRemoveItemRef by rememberUpdatedState(onRemoveItem)
                                val dragScale by animateFloatAsState(
                                    targetValue = if (isBeingDragged) 1.02f else 1f,
                                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 450f),
                                    label = "queueItemDragScale"
                                )
                                val dragHighlightAlpha by animateFloatAsState(
                                    targetValue = if (isBeingDragged) 1f else 0f,
                                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 450f),
                                    label = "queueItemDragHighlight"
                                )

                                fun cancelSwipeAnim() {
                                    swipeAnimJob.value?.cancel()
                                    swipeAnimJob.value = null
                                }

                                fun swipeTo(value: Float, spec: AnimationSpec<Float>) {
                                    cancelSwipeAnim()
                                    swipeAnimJob.value = scope.launch {
                                        offsetX.animateTo(value, spec)
                                    }
                                }

                                // Reset swipe when sheet closes, drag starts, list scrolls, or index shifts without active swipe
                                LaunchedEffect(visible, draggingUid, actualIndex, listState.isScrollInProgress) {
                                    if (!visible) {
                                        cancelSwipeAnim()
                                        isRemoving = false
                                        offsetX.snapTo(0f)
                                    } else if (
                                        (draggingUid != null || listState.isScrollInProgress || (activeSwipeUid != entry.uid && !isRemoving)) &&
                                        kotlin.math.abs(offsetX.value) > 0.5f
                                    ) {
                                        swipeTo(0f, spring(dampingRatio = 0.82f, stiffness = 420f))
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (isBeingDragged) Modifier else Modifier.animateItem())
                                        .zIndex(if (isBeingDragged) 10f else if (swipeDirection != 0) 2f else 1f)
                                ) {
                                    if (swipeDirection != 0) {
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color.Transparent)
                                                .padding(horizontal = 16.dp),
                                            contentAlignment = if (swipeDirection > 0) Alignment.CenterStart else Alignment.CenterEnd
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        val swipeProgress = (kotlin.math.abs(offsetX.value) / thresholdPx).coerceIn(0f, 1f)
                                                        scaleX = 0.7f + 0.3f * swipeProgress
                                                        scaleY = (0.7f + 0.3f * swipeProgress).coerceIn(0.7f, 1f)
                                                        alpha = swipeProgress.coerceIn(0f, 1f)
                                                    }
                                                    .liquidGlassRow(CircleShape, true)
                                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = PocketIcons.DeleteOutline,
                                                    contentDescription = "Remove",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Remove",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    val queueRowInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coords ->
                                                rowPosInContainer.value = coords.positionInRoot() - origin.value
                                            }
                                            .pointerInput(entry.uid) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    if (isBeingDraggedRef || draggingUidRef != null || isRemoving) return@awaitEachGesture
                                                    val downInContainer = rowPosInContainer.value + down.position
                                                    if (handleRects[entry.uid]?.contains(downInContainer) == true) return@awaitEachGesture
                                                    val slop = viewConfiguration.touchSlop
                                                    val tracker = VelocityTracker()
                                                    tracker.addPosition(down.uptimeMillis, down.position)
                                                    var totalDx = 0f
                                                    var totalDy = 0f
                                                    var dragStarted = false
                                                    var completedNormally = false
                                                    try {
                                                        while (true) {
                                                            val event = awaitPointerEvent()
                                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                            if (change.isConsumed || draggingUidRef != null) break
                                                            val step = change.position - change.previousPosition
                                                            if (!dragStarted) {
                                                                totalDx += step.x
                                                                totalDy += step.y
                                                                if (kotlin.math.abs(totalDx) > slop && kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy) * 1.2f) {
                                                                    if (activeSwipeUid != null && activeSwipeUid != entry.uid) break
                                                                    activeSwipeUid = entry.uid
                                                                    dragStarted = true
                                                                    cancelSwipeAnim()
                                                                    change.consume()
                                                                } else if (kotlin.math.abs(totalDy) > slop) {
                                                                    break
                                                                }
                                                            }
                                                            if (dragStarted) {
                                                                change.consume()
                                                                tracker.addPosition(change.uptimeMillis, change.position)
                                                                val rawDx = change.position.x - down.position.x
                                                                val absRaw = kotlin.math.abs(rawDx)
                                                                val dampedDx = if (absRaw <= thresholdPx) {
                                                                    rawDx
                                                                } else {
                                                                    kotlin.math.sign(rawDx) * (thresholdPx + (absRaw - thresholdPx) * 0.35f)
                                                                        .coerceAtMost(thresholdPx * 1.85f)
                                                                }
                                                                cancelSwipeAnim()
                                                                swipeAnimJob.value = scope.launch {
                                                                    offsetX.snapTo(dampedDx)
                                                                }
                                                            }
                                                            if (!change.pressed) {
                                                                completedNormally = true
                                                                break
                                                            }
                                                        }
                                                    } catch (e: CancellationException) {
                                                        completedNormally = false
                                                        throw e
                                                    } finally {
                                                        if (dragStarted && activeSwipeUid == entry.uid) {
                                                            activeSwipeUid = null
                                                        }
                                                        if (dragStarted) {
                                                            val vx = if (completedNormally) tracker.calculateVelocity().x else 0f
                                                            val curX = offsetX.value
                                                            val passedThreshold = kotlin.math.abs(curX) > thresholdPx
                                                            val fastFlick = kotlin.math.abs(vx) > flickVelocityPxPerSec &&
                                                                kotlin.math.sign(vx) == kotlin.math.sign(curX) &&
                                                                kotlin.math.abs(curX) > thresholdPx * 0.35f
                                                            if (completedNormally && (passedThreshold || fastFlick)) {
                                                                isRemoving = true
                                                                val removeOutPx = kotlin.math.max(size.width.toFloat(), 1000f)
                                                                val targetOffset = if (curX >= 0f) removeOutPx else -removeOutPx
                                                                cancelSwipeAnim()
                                                                swipeAnimJob.value = scope.launch {
                                                                    offsetX.animateTo(targetOffset, tween(180, easing = FastOutSlowInEasing))
                                                                    val idx = actualIndexRef
                                                                    val curIdx = currentQueueIndexRef
                                                                    val valid = idx != curIdx &&
                                                                        idx in queueRef.indices &&
                                                                        queueRef[idx].uid == entry.uid
                                                                    if (valid) {
                                                                        onRemoveItemRef(idx)
                                                                        delay(120)
                                                                    }
                                                                    val stillExists = queueRef.any { it.uid == entry.uid }
                                                                    if (!valid || stillExists) {
                                                                        isRemoving = false
                                                                        offsetX.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 420f))
                                                                    }
                                                                }
                                                            } else {
                                                                cancelSwipeAnim()
                                                                swipeAnimJob.value = scope.launch {
                                                                    withContext(NonCancellable) {
                                                                        offsetX.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 420f))
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            .graphicsLayer {
                                                val info = if (isBeingDragged) listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == entry.uid } else null
                                                val swipeProgress = (kotlin.math.abs(offsetX.value) / thresholdPx).coerceIn(0f, 1f)
                                                val swipeScale = 1f - 0.015f * swipeProgress
                                                translationX = offsetX.value
                                                translationY = if (isBeingDragged && info != null) {
                                                    (pointerYInListPx - grabOffsetInItemPx) - info.offset.toFloat()
                                                } else 0f
                                                scaleX = dragScale * swipeScale
                                                scaleY = dragScale * swipeScale
                                                alpha = (1f - 0.25f * swipeProgress).coerceIn(0.75f, 1f)
                                                shadowElevation = if (isBeingDragged) 12.dp.toPx() else 0f
                                            }
                                            .liquidClickable(interactionSource = queueRowInteraction, shape = RoundedCornerShape(16.dp), type = LiquidType.ROW, onClick = { onSelectIndex(actualIndex) })
                                            .liquidGlassRow(CircleShape, isBeingDragged)
                                            .border(
                                                width = 1.dp,
                                                color = Color.White.copy(alpha = dragHighlightAlpha * 0.28f),
                                                shape = CircleShape
                                            )
                                            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TrackArtwork(
                                            uri = synced.uri,
                                            artworkUrl = synced.artworkUrl,
                                            size = 36.dp,
                                            corner = 10.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = synced.title,
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${synced.artist} · ${formatDuration(synced.durationMs)}",
                                                color = Color.White.copy(alpha = 0.54f),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .onGloballyPositioned { coords ->
                                                    val p = coords.positionInRoot() - origin.value
                                                    handleRects[entry.uid] = Rect(p, p + Offset(coords.size.width.toFloat(), coords.size.height.toFloat()))
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = PocketIcons.DragHandle,
                                                contentDescription = "Reorder",
                                                tint = Color.White.copy(alpha = if (shuffleEnabled) 0.22f else 0.65f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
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
            .liquidGlassCard(CardShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = PocketIcons.MusicNote,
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
            color = Color.White.copy(alpha = 0.58f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(
                    label = actionLabel,
                    icon = PocketIcons.Refresh,
                    accent = false,
                    onClick = onAction
                )
                if (secondaryLabel != null && onSecondary != null) {
                    GlassPillButton(
                        label = secondaryLabel,
                        icon = PocketIcons.FolderOpen,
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
    return String.format(Locale.ROOT, "%d:%02d", mins, secs)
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

private fun cleanAlbumName(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (
        trimmed.isEmpty() ||
        trimmed.equals("<unknown>", ignoreCase = true) ||
        trimmed.equals("unknown", ignoreCase = true)
    ) {
        ""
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
private fun scanMediaStore(context: Context): List<AudioTrack> {
    val out = mutableListOf<AudioTrack>()
    val projection = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.ALBUM)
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
        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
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
            val id = cursor.getLong(idCol)
            val trackId = id.toString()
            val title = cursor.getString(titleCol)?.trim().orEmpty()
            val artist = cleanArtistName(cursor.getString(artistCol))
            val album = cleanAlbumName(if (albumCol != -1) cursor.getString(albumCol) else null)
            val mime = cursor.getString(mimeCol)
            val duration = cursor.getLong(durationCol)
            val displayName = if (displayCol != -1) cursor.getString(displayCol).orEmpty() else ""
            val dataPath = if (dataCol != -1) cursor.getString(dataCol).orEmpty() else ""
            val relPath = if (relPathCol != -1) cursor.getString(relPathCol).orEmpty() else ""
            val fullInspectionPath = "$relPath/$dataPath"

            if (isNonMusicRecording(fullInspectionPath, displayName, title)) {
                continue
            }

            val resolvedTitle = if (title.isBlank()) {
                displayName.substringBeforeLast('.').ifBlank { "Unknown Title" }
            } else {
                title
            }

            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            val format = formatAudioCodec(mime)

            out.add(
                AudioTrack(
                    id = trackId,
                    title = resolvedTitle,
                    artist = artist,
                    album = album,
                    uri = uri,
                    format = format,
                    durationMs = duration
                )
            )
        }
    }
    return out
}

private fun readPickedTrack(context: Context, uri: Uri): AudioTrack {
    var title = "Picked Audio"
    var durationMs = 0L
    var mime: String? = null

    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameCol = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeCol = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
            if (nameCol != -1) {
                cursor.getString(nameCol)?.let {
                    title = it.substringBeforeLast('.').ifBlank { it }
                }
            }
        }
    }

    try {
        val mmr = MediaMetadataRetriever()
        mmr.setDataSource(context, uri)
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let {
            if (it.isNotBlank()) title = it
        }
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
            if (it > 0L) durationMs = it
        }
        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let {
            mime = it
        }
        mmr.release()
    } catch (_: Exception) {
    }

    return AudioTrack(
        id = uri.toString(),
        title = title,
        artist = "Picked File",
        uri = uri,
        format = formatAudioCodec(mime),
        durationMs = durationMs
    )
}
