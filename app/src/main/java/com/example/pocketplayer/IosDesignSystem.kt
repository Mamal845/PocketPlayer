package com.example.pocketplayer

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// SF Pro is not bundled; system sans preserves the requested iOS-like readability without an unlicensed asset.
internal val PocketFontFamily: FontFamily = FontFamily.SansSerif

internal val PocketTypography = Typography(
    displayLarge = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
    displayMedium = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.7).sp),
    displaySmall = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp),
    titleSmall = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = PocketFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

internal object PocketIcons {
    val album: ImageVector = Icons.Outlined.Album
    val back: ImageVector = Icons.Outlined.ArrowBack
    val chevron: ImageVector = Icons.Outlined.ChevronRight
    val heart: ImageVector = Icons.Filled.Favorite
    val heartOutline: ImageVector = Icons.Outlined.FavoriteBorder
    val music: ImageVector = Icons.Outlined.MusicNote
    val pause: ImageVector = Icons.Filled.Pause
    val play: ImageVector = Icons.Filled.PlayArrow
    val playlist: ImageVector = Icons.Outlined.PlaylistPlay
    val shuffle: ImageVector = Icons.Outlined.Shuffle
    val settings: ImageVector = Icons.Outlined.Settings
    val home: ImageVector = Icons.Outlined.Home
    val search: ImageVector = Icons.Outlined.Search
    val library: ImageVector = Icons.Outlined.LibraryMusic
    val queue: ImageVector = Icons.Outlined.QueueMusic
    val refresh: ImageVector = Icons.Outlined.Refresh
    val folder: ImageVector = Icons.Outlined.FolderOpen
    val add: ImageVector = Icons.Outlined.Add
    val delete: ImageVector = Icons.Outlined.DeleteOutline
    val edit: ImageVector = Icons.Outlined.Edit
    val remove: ImageVector = Icons.Outlined.RemoveCircleOutline
    val close: ImageVector = Icons.Outlined.Close
    val more: ImageVector = Icons.Outlined.MoreVert
    val quote: ImageVector = Icons.Outlined.FormatQuote
    val down: ImageVector = Icons.Outlined.KeyboardArrowDown
    val drag: ImageVector = Icons.Outlined.DragHandle
    val rewind: ImageVector = Icons.Outlined.FastRewind
    val forward: ImageVector = Icons.Outlined.FastForward
    val repeat: ImageVector = Icons.Outlined.Repeat
    val repeatOne: ImageVector = Icons.Outlined.RepeatOne
    val next: ImageVector = Icons.Outlined.SkipNext
    val equalizer: ImageVector = Icons.Outlined.GraphicEq
    val check: ImageVector = Icons.Outlined.Check

    // Compatibility aliases keep call sites readable while routing every glyph through this iOS-style set.
    val Album get() = album
    val ArrowBack get() = back
    val ChevronRight get() = chevron
    val Favorite get() = heart
    val FavoriteBorder get() = heartOutline
    val MusicNote get() = music
    val Pause get() = pause
    val PlayArrow get() = play
    val PlaylistPlay get() = playlist
    val Shuffle get() = shuffle
    val Settings get() = settings
    val Home get() = home
    val Search get() = search
    val LibraryMusic get() = library
    val QueueMusic get() = queue
    val Refresh get() = refresh
    val FolderOpen get() = folder
    val Add get() = add
    val DeleteOutline get() = delete
    val Edit get() = edit
    val RemoveCircleOutline get() = remove
    val Close get() = close
    val MoreVert get() = more
    val FormatQuote get() = quote
    val KeyboardArrowDown get() = down
    val DragHandle get() = drag
    val FastRewind get() = rewind
    val FastForward get() = forward
    val Repeat get() = repeat
    val RepeatOne get() = repeatOne
    val SkipNext get() = next
    val GraphicEq get() = equalizer
    val Check get() = check
    val PlaylistAdd get() = Icons.Outlined.PlaylistAdd
}
