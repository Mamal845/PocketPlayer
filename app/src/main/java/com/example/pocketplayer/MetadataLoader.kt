package com.example.pocketplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.SequenceInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.util.Collections
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlin.math.min

data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList()
)

sealed interface LyricsData {
    data object None : LyricsData
    data class Plain(val lines: List<String>) : LyricsData
    data class Synced(val lines: List<LyricLine>) : LyricsData
}

data class ArtworkData(
    val bitmap: Bitmap?,
    val dominantColor: Color,
    val palette: List<Color> = emptyList()
)

internal fun InputStream.readArtworkBytesUpTo(limit: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, limit - output.size() + 1))
        if (count < 0) return output.toByteArray()
        if (count > limit - output.size()) return null
        output.write(buffer, 0, count)
    }
}

object MetadataLoader {
    private val DefaultAmbient = Color(0xFF38BDF8)
    private const val TAG = "MetadataLoader"

    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
        .toInt()
        .coerceIn(4096, 20480)

    private val bitmapCache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = max(1, value.byteCount / 1024)
    }

    private val artworkBytesCache = object : LruCache<String, ByteArray>(2048) {
        override fun sizeOf(key: String, value: ByteArray): Int = max(1, value.size / 1024)
    }

    private val noArtworkUris: MutableSet<String> =
        Collections.synchronizedSet(HashSet())

    private val dominantColorCache = LruCache<String, Int>(256)
    private val paletteCache = LruCache<String, List<Color>>(256)
    private val lyricsCache = LruCache<String, LyricsData>(96)

    private const val MAX_ARTWORK_BYTES = 40 * 1024
    private const val MAX_REMOTE_ARTWORK_BYTES = 8 * 1024 * 1024

    fun getCachedArtworkBytes(uri: Uri): ByteArray? {
        val uriKey = uri.toString()
        return artworkBytesCache.get(uriKey)
    }

    fun loadArtworkSyncForProvider(context: Context, uri: Uri): Bitmap? {
        return decodeEmbeddedBitmap(context, uri, maxDimPx = 256)
    }

    fun compressArtworkJpegSync(bitmap: Bitmap, maxDimPx: Int, quality: Int): ByteArray? {
        return compressThumbnailBytes(bitmap, maxDimPx, quality)
    }

    suspend fun loadArtworkUrl(url: String, maxDimPx: Int = 1024): ArtworkData = withContext(Dispatchers.IO) {
        val scheme = Uri.parse(url).scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return@withContext ArtworkData(null, DefaultAmbient)
        val key = "$url#$maxDimPx"
        bitmapCache.get(key)?.let { bitmap ->
            return@withContext ArtworkData(bitmap, Color(extractDominantColor(bitmap)))
        }
        val connection = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                doInput = true
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            Log.w(TAG, "Remote artwork download failed (${error.javaClass.simpleName})")
            return@withContext ArtworkData(null, DefaultAmbient)
        }
        var stage = "download"
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                Log.w(TAG, "Remote artwork download failed (HTTP $status)")
                return@withContext ArtworkData(null, DefaultAmbient)
            }
            val contentLength = connection.contentLengthLong
            if (contentLength > MAX_REMOTE_ARTWORK_BYTES) {
                Log.w(TAG, "Remote artwork rejected: response too large")
                return@withContext ArtworkData(null, DefaultAmbient)
            }
            val bytes = connection.inputStream.use { it.readArtworkBytesUpTo(MAX_REMOTE_ARTWORK_BYTES) }
                ?: run {
                    Log.w(TAG, "Remote artwork rejected: stream too large")
                    return@withContext ArtworkData(null, DefaultAmbient)
                }
            stage = "decode"
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                Log.w(TAG, "Remote artwork decode failed (invalid bounds)")
                return@withContext ArtworkData(null, DefaultAmbient)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) sample *= 2
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }) ?: run {
                Log.w(TAG, "Remote artwork decode failed (no bitmap)")
                return@withContext ArtworkData(null, DefaultAmbient)
            }
            bitmapCache.put(key, bitmap)
            ArtworkData(bitmap, Color(extractDominantColor(bitmap)))
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            Log.w(TAG, "Remote artwork $stage failed (${error.javaClass.simpleName})")
            ArtworkData(null, DefaultAmbient)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun loadArtworkBytes(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        val uriKey = uri.toString()
        artworkBytesCache.get(uriKey)?.let { return@withContext it }
        if (noArtworkUris.contains(uriKey)) return@withContext null

        val bitmap = bitmapCache.get("$uriKey#512")
            ?: bitmapCache.get("$uriKey#256")
            ?: decodeEmbeddedBitmap(context, uri, maxDimPx = 256)?.also { decoded ->
                val dominant = extractDominantColor(decoded)
                bitmapCache.put("$uriKey#256", decoded)
                dominantColorCache.put(uriKey, dominant)
            }
        if (bitmap == null) {
            if (noArtworkUris.size > 512) noArtworkUris.clear()
            noArtworkUris.add(uriKey)
            return@withContext null
        }

        val bytes = compressThumbnailBytes(bitmap, maxDimPx = 256, quality = 70) ?: return@withContext null
        artworkBytesCache.put(uriKey, bytes)
        bytes
    }

    fun getCachedArtwork(
        uri: Uri,
        maxDimPx: Int = 512,
        includePalette: Boolean = false
    ): ArtworkData? {
        val uriKey = uri.toString()
        val sizeKey = "$uriKey#$maxDimPx"
        val cached = bitmapCache.get(sizeKey)
            ?: (if (maxDimPx <= 256) bitmapCache.get("$uriKey#512") else null)
        if (cached != null) {
            val colorInt = dominantColorCache.get(uriKey)
            val color = if (colorInt != null) Color(colorInt) else Color(0xFF14141C)
            val palette = if (includePalette) {
                paletteCache.get(uriKey) ?: return null
            } else {
                emptyList()
            }
            return ArtworkData(cached, color, palette)
        }
        if (noArtworkUris.contains(uriKey)) {
            val palette = if (includePalette) {
                listOf(Color(0xFF0B0B10), Color(0xFF14141C), Color(0xFF0B0B10))
            } else {
                emptyList()
            }
            return ArtworkData(null, Color(0xFF0B0B10), palette)
        }
        return null
    }

    suspend fun loadArtwork(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 512,
        includePalette: Boolean = true
    ): ArtworkData = withContext(Dispatchers.IO) {
        val uriKey = uri.toString()
        val sizeKey = "$uriKey#$maxDimPx"
        val cached = bitmapCache.get(sizeKey)
            ?: (if (maxDimPx <= 256) bitmapCache.get("$uriKey#512") else null)
        cached?.let { hit ->
            val colorInt = dominantColorCache.get(uriKey)
            val color = if (colorInt != null) Color(colorInt) else Color(0xFF14141C)
            val palette = if (includePalette) {
                paletteCache.get(uriKey) ?: extractArtworkPalette(hit, colorInt ?: 0xFF14141C.toInt()).also {
                    paletteCache.put(uriKey, it)
                }
            } else {
                emptyList()
            }
            return@withContext ArtworkData(hit, color, palette)
        }
        if (noArtworkUris.contains(uriKey)) {
            return@withContext ArtworkData(null, Color(0xFF0B0B10), listOf(Color(0xFF0B0B10), Color(0xFF14141C), Color(0xFF0B0B10)))
        }

        val decoded = decodeEmbeddedBitmap(context, uri, maxDimPx = maxDimPx)
        if (decoded != null) {
            val dominant = dominantColorCache.get(uriKey) ?: extractDominantColor(decoded).also {
                dominantColorCache.put(uriKey, it)
            }
            bitmapCache.put(sizeKey, decoded)
            val palette = if (includePalette) {
                paletteCache.get(uriKey) ?: extractArtworkPalette(decoded, dominant).also {
                    paletteCache.put(uriKey, it)
                }
            } else {
                emptyList()
            }
            ArtworkData(decoded, Color(dominant), palette)
        } else {
            if (noArtworkUris.size > 512) noArtworkUris.clear()
            noArtworkUris.add(uriKey)
            ArtworkData(null, DefaultAmbient)
        }
    }

    private fun compressThumbnailBytes(source: Bitmap, maxDimPx: Int, quality: Int): ByteArray? {
        return try {
            val w = source.width
            val h = source.height
            if (w <= 0 || h <= 0) return null
            val scaled = if (w > maxDimPx || h > maxDimPx) {
                val scale = min(maxDimPx.toFloat() / w.toFloat(), maxDimPx.toFloat() / h.toFloat())
                val nw = max(1, (w * scale).toInt())
                val nh = max(1, (h * scale).toInt())
                Bitmap.createScaledBitmap(source, nw, nh, true)
            } else {
                source
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (scaled !== source) {
                scaled.recycle()
            }
            val bytes = out.toByteArray()
            if (bytes.size > MAX_ARTWORK_BYTES) null else bytes
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseLyricsPayload(raw: String?): LyricsData = parseLyricsText(raw)

    suspend fun loadLyrics(context: Context, uri: Uri): LyricsData = withContext(Dispatchers.IO) {
        val key = uri.toString()
        lyricsCache.get(key)?.let { return@withContext it }

        val rawText = extractEmbeddedLyricsText(context, uri)
        val parsed = parseLyricsText(rawText)
        lyricsCache.put(key, parsed)
        parsed
    }

    private fun decodeEmbeddedBitmap(context: Context, uri: Uri, maxDimPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun extractArtworkPalette(bitmap: Bitmap, dominantRgba: Int): List<Color> {
        var scaled: Bitmap? = null
        return try {
            val sourceWidth = bitmap.width
            val sourceHeight = bitmap.height
            if (sourceWidth <= 0 || sourceHeight <= 0) {
                return listOf(Color(0xFF14141C), Color(0xFF101015), Color(0xFF0B0B10))
            }
            val sample = if (sourceWidth > 32 || sourceHeight > 32) {
                Bitmap.createScaledBitmap(bitmap, 32, 32, true).also { scaled = it }
            } else bitmap
            val width = sample.width
            val height = sample.height
            val allBuckets = Array(12) { LongArray(4) }
            val topBuckets = Array(12) { LongArray(4) }
            val bottomBuckets = Array(12) { LongArray(4) }
            var grayTop = 0L; var grayTopCount = 0
            var grayBottom = 0L; var grayBottomCount = 0
            val hsv = FloatArray(3)

            for (y in 0 until height) for (x in 0 until width) {
                val pixel = sample.getPixel(x, y)
                if (((pixel ushr 24) and 0xFF) < 128) continue
                android.graphics.Color.colorToHSV(pixel, hsv)
                val value = hsv[2]
                if (value <= 0.06f) continue
                val top = y < height / 2
                if (hsv[1] < 0.18f) {
                    if (value < 0.98f) {
                        if (top) { grayTop += (value * 255f).toInt(); grayTopCount++ }
                        else { grayBottom += (value * 255f).toInt(); grayBottomCount++ }
                    }
                    continue
                }
                if (value > 0.98f) continue
                val bucket = ((hsv[0] / 360f) * 12).toInt().coerceIn(0, 11)
                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                for (target in arrayOf(allBuckets[bucket], if (top) topBuckets[bucket] else bottomBuckets[bucket])) {
                    target[0] += r; target[1] += g; target[2] += b; target[3]++
                }
            }

            fun bucketColor(buckets: Array<LongArray>): Color? {
                val winner = buckets.maxByOrNull { it[3] } ?: return null
                if (winner[3] == 0L) return null
                val rgb = intArrayOf((winner[0] / winner[3]).toInt(), (winner[1] / winner[3]).toInt(), (winner[2] / winner[3]).toInt())
                val colorHsv = FloatArray(3)
                android.graphics.Color.RGBToHSV(rgb[0], rgb[1], rgb[2], colorHsv)
                colorHsv[2] = colorHsv[2].coerceIn(0.16f, 0.58f)
                return Color(android.graphics.Color.HSVToColor(colorHsv))
            }

            val globalColor = bucketColor(allBuckets)
            if (globalColor != null) {
                listOf(globalColor, bucketColor(topBuckets) ?: globalColor, bucketColor(bottomBuckets) ?: globalColor)
            } else {
                fun neutralTone(sum: Long, count: Int, fallback: Int): Color {
                    val value = if (count > 0) (sum / count / 255f).coerceIn(0.14f, 0.58f) else fallback / 255f
                    return Color(android.graphics.Color.rgb((value * 255).toInt(), (value * 255).toInt(), (value * 255).toInt()))
                }
                listOf(
                    neutralTone(grayTop + grayBottom, grayTopCount + grayBottomCount, 48),
                    neutralTone(grayTop, grayTopCount, 36),
                    neutralTone(grayBottom, grayBottomCount, 24)
                )
            }
        } catch (_: Throwable) {
            val neutral = Color(0xFF14141C)
            listOf(neutral, Color(0xFF101015), Color(0xFF0B0B10))
        } finally {
            scaled?.takeIf { it !== bitmap }?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun extractDominantColor(bitmap: Bitmap): Int {
        return try {
            val color = extractArtworkPalette(bitmap, 0xFF14141C.toInt()).first()
            android.graphics.Color.rgb(
                (color.red * 255f).toInt().coerceIn(0, 255),
                (color.green * 255f).toInt().coerceIn(0, 255),
                (color.blue * 255f).toInt().coerceIn(0, 255)
            )
        } catch (_: Throwable) {
            0xFF14141C.toInt()
        }
    }

    private val LrcTimestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val EnhancedWordRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]+)""")

    private fun parseLyricsText(raw: String?): LyricsData {
        val normalized = raw
            ?.replace("\u0000", "")
            ?.replace("\r\n", "\n")
            ?.replace('\r', '\n')
            ?.trim()
            .orEmpty()
        if (normalized.isEmpty()) return LyricsData.None

        val parsedRows = mutableListOf<Pair<Long, Pair<String, List<LyricWord>?>>>()
        val rawLines = normalized.lines()

        for (line in rawLines) {
            val matches = LrcTimestampRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val cleanText = LrcTimestampRegex.replace(line, "").trim()
            if (cleanText.isEmpty()) continue

            for (m in matches) {
                val minVal = m.groupValues[1].toLongOrNull() ?: continue
                val secVal = m.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = m.groupValues[3]
                val msVal = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = minVal * 60_000L + secVal * 1_000L + msVal

                // Parse enhanced word tags if present
                val wordMatches = EnhancedWordRegex.findAll(cleanText).toList()
                val words = if (wordMatches.isNotEmpty()) {
                    wordMatches.mapIndexed { wIdx, wm ->
                        val wMin = wm.groupValues[1].toLongOrNull() ?: 0L
                        val wSec = wm.groupValues[2].toLongOrNull() ?: 0L
                        val wFrac = wm.groupValues[3]
                        val wMs = when (wFrac.length) {
                            0 -> 0L
                            1 -> (wFrac.toLongOrNull() ?: 0L) * 100L
                            2 -> (wFrac.toLongOrNull() ?: 0L) * 10L
                            else -> wFrac.take(3).toLongOrNull() ?: 0L
                        }
                        val wStart = wMin * 60_000L + wSec * 1_000L + wMs
                        val wText = wm.groupValues[4]
                        val wEnd = if (wIdx + 1 < wordMatches.size) {
                            val nextWm = wordMatches[wIdx + 1]
                            val nMin = nextWm.groupValues[1].toLongOrNull() ?: wMin
                            val nSec = nextWm.groupValues[2].toLongOrNull() ?: wSec
                            val nFrac = nextWm.groupValues[3]
                            val nMs = when (nFrac.length) {
                                0 -> 0L
                                1 -> (nFrac.toLongOrNull() ?: 0L) * 100L
                                2 -> (nFrac.toLongOrNull() ?: 0L) * 10L
                                else -> nFrac.take(3).toLongOrNull() ?: 0L
                            }
                            nMin * 60_000L + nSec * 1_000L + nMs
                        } else {
                            wStart + 800L
                        }
                        LyricWord(startMs = wStart, endMs = wEnd, text = wText)
                    }
                } else null

                val displayLineText = if (wordMatches.isNotEmpty()) {
                    wordMatches.joinToString("") { it.groupValues[4] }.trim()
                } else {
                    cleanText
                }
                parsedRows += totalMs to (displayLineText to words)
            }
        }

        if (parsedRows.isNotEmpty()) {
            val sortedRows = parsedRows.sortedBy { it.first }
            val syncedLines = sortedRows.mapIndexed { idx, (startMs, row) ->
                val (text, explicitWords) = row
                val lineEnd = sortedRows.getOrNull(idx + 1)?.first ?: (startMs + 4_000L)
                val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
                val distributed = if (explicitWords == null && tokens.isNotEmpty()) {
                    val interval = (lineEnd - startMs).coerceAtLeast(tokens.size.toLong())
                    val step = interval.toDouble() / tokens.size
                    tokens.mapIndexed { wordIndex, token ->
                        val wordStart = startMs + (step * wordIndex).toLong()
                        val wordEnd = if (wordIndex == tokens.lastIndex) lineEnd else startMs + (step * (wordIndex + 1)).toLong()
                        LyricWord(wordStart, wordEnd.coerceAtLeast(wordStart + 1L), token)
                    }
                } else explicitWords.orEmpty()
                LyricLine(startMs, text, distributed)
            }
            return LyricsData.Synced(syncedLines)
        }

        val plainLines = rawLines
            .map { it.trim() }
            .dropWhile { it.isEmpty() }
            .dropLastWhile { it.isEmpty() }
        return if (plainLines.isEmpty()) LyricsData.None else LyricsData.Plain(plainLines)
    }

    private fun extractEmbeddedLyricsText(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { rawStream ->
                val stream = BufferedInputStream(rawStream, 16 * 1024)
                stream.mark(16)
                val head = readUpTo(stream, 12)
                stream.reset()
                if (head.size < 4) return null

                when {
                    head[0] == 0x49.toByte() && head[1] == 0x44.toByte() && head[2] == 0x33.toByte() ->
                        parseId3v2Lyrics(stream)

                    head[0] == 0x66.toByte() && head[1] == 0x4C.toByte() && head[2] == 0x61.toByte() && head[3] == 0x43.toByte() ->
                        parseFlacLyrics(stream)

                    head.size >= 8 && head[4] == 0x66.toByte() && head[5] == 0x74.toByte() &&
                        head[6] == 0x79.toByte() && head[7] == 0x70.toByte() ->
                        parseMp4Lyrics(stream)

                    else -> null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseId3v2Lyrics(stream: InputStream): String? {
        val header = readExactOrNull(stream, 10) ?: return null
        val version = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = synchsafeInt(header, 6)
        if (tagSize <= 0 || tagSize > 32 * 1024 * 1024) return null

        var remaining = tagSize
        if ((flags and 0x40) != 0 && version >= 3) {
            val extHeader = readExactOrNull(stream, 4) ?: return null
            remaining -= 4
            val extSize = if (version == 4) {
                (synchsafeInt(extHeader, 0) - 4).coerceAtLeast(0)
            } else {
                bigEndianInt(extHeader, 0).coerceAtLeast(0)
            }
            if (extSize > remaining) return null
            skipFully(stream, extSize.toLong())
            remaining -= extSize
        }

        val frameHeaderSize = if (version == 2) 6 else 10
        while (remaining >= frameHeaderSize) {
            val fh = readExactOrNull(stream, frameHeaderSize) ?: break
            remaining -= frameHeaderSize
            if (fh[0] == 0.toByte()) break

            val frameId: String
            val frameSize: Int
            val hasDataLenIndicator: Boolean
            if (version == 2) {
                frameId = String(fh, 0, 3, Charsets.ISO_8859_1)
                frameSize = ((fh[3].toInt() and 0xFF) shl 16) or
                    ((fh[4].toInt() and 0xFF) shl 8) or
                    (fh[5].toInt() and 0xFF)
                hasDataLenIndicator = false
            } else {
                frameId = String(fh, 0, 4, Charsets.ISO_8859_1)
                frameSize = if (version == 4) synchsafeInt(fh, 4) else bigEndianInt(fh, 4)
                hasDataLenIndicator = version == 4 && ((fh[9].toInt() and 0x01) != 0)
            }

            if (frameSize <= 0 || frameSize > remaining) break

            if ((frameId == "USLT" || frameId == "ULT") && frameSize <= 512 * 1024) {
                val payload = readExactOrNull(stream, frameSize) ?: break
                remaining -= frameSize
                val offset = if (hasDataLenIndicator && payload.size >= 4) 4 else 0
                val text = decodeUsltPayload(payload, offset)
                if (!text.isNullOrBlank()) return text
            } else {
                skipFully(stream, frameSize.toLong())
                remaining -= frameSize
            }
        }
        return null
    }

    private fun decodeUsltPayload(data: ByteArray, startOffset: Int): String? {
        if (data.size <= startOffset + 4) return null
        val encoding = data[startOffset].toInt() and 0xFF
        val descStart = startOffset + 4 // skip encoding(1) + language(3)
        val isUtf16 = encoding == 1 || encoding == 2
        val lyricsStart = findNullTerminatorEnd(data, descStart, isUtf16)
        if (lyricsStart >= data.size) return null

        val charset: Charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.UTF_8
        }
        return String(data, lyricsStart, data.size - lyricsStart, charset)
            .trim('\u0000', ' ', '\n', '\r')
            .takeIf { it.isNotBlank() }
    }

    private fun findNullTerminatorEnd(data: ByteArray, start: Int, twoByte: Boolean): Int {
        if (twoByte) {
            var i = start
            while (i + 1 < data.size) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i + 2
                i += 2
            }
            return data.size
        } else {
            var i = start
            while (i < data.size) {
                if (data[i] == 0.toByte()) return i + 1
                i++
            }
            return data.size
        }
    }

    private fun parseFlacLyrics(stream: InputStream): String? {
        val magic = readExactOrNull(stream, 4) ?: return null
        if (String(magic, Charsets.ISO_8859_1) != "fLaC") return null

        var isLast = false
        var blocksSeen = 0
        while (!isLast && blocksSeen < 64) {
            blocksSeen++
            val hdr = readExactOrNull(stream, 4) ?: break
            val b0 = hdr[0].toInt() and 0xFF
            isLast = (b0 and 0x80) != 0
            val blockType = b0 and 0x7F
            val blockSize = ((hdr[1].toInt() and 0xFF) shl 16) or
                ((hdr[2].toInt() and 0xFF) shl 8) or
                (hdr[3].toInt() and 0xFF)
            if (blockSize < 0) break

            if (blockType == 4 && blockSize in 8..2 * 1024 * 1024) {
                val block = readExactOrNull(stream, blockSize) ?: break
                val found = parseVorbisCommentBlock(block)
                if (!found.isNullOrBlank()) return found
            } else {
                skipFully(stream, blockSize.toLong())
            }
        }
        return null
    }

    private fun parseVorbisCommentBlock(block: ByteArray): String? {
        if (block.size < 8) return null
        var pos = 0
        val vendorLen = littleEndianInt(block, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > block.size) return null
        pos += vendorLen

        val count = littleEndianInt(block, pos).coerceIn(0, 10_000)
        pos += 4

        var fallbackUnsynced: String? = null
        for (i in 0 until count) {
            if (pos + 4 > block.size) break
            val len = littleEndianInt(block, pos)
            pos += 4
            if (len < 0 || pos + len > block.size) break
            val entry = String(block, pos, len, Charsets.UTF_8)
            pos += len

            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).trim()
                val value = entry.substring(eq + 1)
                if (key.equals("LYRICS", ignoreCase = true) ||
                    key.equals("SYNCEDLYRICS", ignoreCase = true)
                ) {
                    if (value.isNotBlank()) return value
                } else if (key.equals("UNSYNCEDLYRICS", ignoreCase = true) && value.isNotBlank()) {
                    fallbackUnsynced = value
                }
            }
        }
        return fallbackUnsynced
    }

    private fun parseMp4Lyrics(stream: InputStream): String? {
        return scanMp4BoxList(stream, Long.MAX_VALUE, depth = 0)
    }

    private fun scanMp4BoxList(stream: InputStream, maxBytes: Long, depth: Int): String? {
        if (depth > 8) {
            if (maxBytes != Long.MAX_VALUE && maxBytes > 0) skipFully(stream, maxBytes)
            return null
        }

        var remaining = maxBytes
        val header = ByteArray(8)
        while (remaining >= 8) {
            val read = readFullOrEof(stream, header, 8)
            if (read < 8) break

            val size32 = bigEndianUInt(header, 0)
            val typeBytes = header.copyOfRange(4, 8)
            val typeAscii = String(typeBytes, Charsets.ISO_8859_1)

            var headerLen = 8L
            val boxSize: Long = when (size32) {
                0L -> if (remaining == Long.MAX_VALUE) Long.MAX_VALUE else remaining
                1L -> {
                    val ext = readExactOrNull(stream, 8) ?: break
                    headerLen = 16L
                    bigEndianLong(ext, 0)
                }
                else -> size32
            }

            if (boxSize < headerLen) break
            val payloadSize = if (boxSize == Long.MAX_VALUE) Long.MAX_VALUE else boxSize - headerLen
            if (remaining != Long.MAX_VALUE) {
                if (boxSize > remaining) break
                remaining -= boxSize
            }

            val isLyrAtom = (typeBytes[0] == 0xA9.toByte() || typeBytes[0] == 0x2D.toByte()) &&
                typeBytes[1] == 'l'.code.toByte() &&
                typeBytes[2] == 'y'.code.toByte() &&
                typeBytes[3] == 'r'.code.toByte()

            when {
                isLyrAtom && payloadSize in 16..512 * 1024 -> {
                    val payload = readExactOrNull(stream, payloadSize.toInt()) ?: return null
                    val extracted = parseMp4LyrPayload(payload)
                    if (!extracted.isNullOrBlank()) return extracted
                }

                typeAscii == "moov" || typeAscii == "udta" || typeAscii == "ilst" -> {
                    val found = scanMp4BoxList(stream, payloadSize, depth + 1)
                    if (!found.isNullOrBlank()) return found
                }

                typeAscii == "meta" -> {
                    if (payloadSize >= 12) {
                        val probe = readExactOrNull(stream, 4) ?: break
                        val subPayload = if (payloadSize == Long.MAX_VALUE) Long.MAX_VALUE else payloadSize - 4L
                        val looksLikeFullBox = probe[0] == 0.toByte() && probe[1] == 0.toByte() &&
                            probe[2] == 0.toByte()
                        val found = if (looksLikeFullBox) {
                            scanMp4BoxList(stream, subPayload, depth + 1)
                        } else {
                            val combined = SequenceInputStream(ByteArrayInputStream(probe), stream)
                            scanMp4BoxList(combined, payloadSize, depth + 1)
                        }
                        if (!found.isNullOrBlank()) return found
                    } else if (payloadSize != Long.MAX_VALUE && payloadSize > 0) {
                        skipFully(stream, payloadSize)
                    }
                }

                else -> {
                    if (payloadSize == Long.MAX_VALUE) break
                    if (payloadSize > 0) skipFully(stream, payloadSize)
                }
            }
        }
        return null
    }

    private fun parseMp4LyrPayload(payload: ByteArray): String? {
        var pos = 0
        while (pos + 8 <= payload.size) {
            val size = bigEndianUInt(payload, pos).toInt()
            if (size < 8 || pos + size > payload.size) break
            val type = String(payload, pos + 4, 4, Charsets.ISO_8859_1)
            if (type == "data" && size > 16) {
                val typeIndicator = bigEndianInt(payload, pos + 8)
                val charset = if (typeIndicator == 2) Charsets.UTF_16BE else Charsets.UTF_8
                val textStart = pos + 16
                val textLen = size - 16
                val text = String(payload, textStart, textLen, charset).trim()
                if (text.isNotBlank()) return text
            }
            pos += size
        }
        return null
    }

    private fun synchsafeInt(b: ByteArray, offset: Int): Int {
        return ((b[offset].toInt() and 0x7F) shl 21) or
            ((b[offset + 1].toInt() and 0x7F) shl 14) or
            ((b[offset + 2].toInt() and 0x7F) shl 7) or
            (b[offset + 3].toInt() and 0x7F)
    }

    private fun bigEndianInt(b: ByteArray, offset: Int): Int {
        return ((b[offset].toInt() and 0xFF) shl 24) or
            ((b[offset + 1].toInt() and 0xFF) shl 16) or
            ((b[offset + 2].toInt() and 0xFF) shl 8) or
            (b[offset + 3].toInt() and 0xFF)
    }

    private fun bigEndianUInt(b: ByteArray, offset: Int): Long {
        return ((b[offset].toLong() and 0xFF) shl 24) or
            ((b[offset + 1].toLong() and 0xFF) shl 16) or
            ((b[offset + 2].toLong() and 0xFF) shl 8) or
            (b[offset + 3].toLong() and 0xFF)
    }

    private fun bigEndianLong(b: ByteArray, offset: Int): Long {
        var v = 0L
        for (i in 0 until 8) {
            v = (v shl 8) or (b[offset + i].toLong() and 0xFF)
        }
        return v
    }

    private fun littleEndianInt(b: ByteArray, offset: Int): Int {
        return (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readUpTo(stream: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var total = 0
        while (total < count) {
            val n = stream.read(buf, total, count - total)
            if (n <= 0) break
            total += n
        }
        return if (total == count) buf else buf.copyOf(total)
    }

    private fun readExactOrNull(stream: InputStream, count: Int): ByteArray? {
        val buf = ByteArray(count)
        var total = 0
        while (total < count) {
            val n = stream.read(buf, total, count - total)
            if (n < 0) return null
            total += n
        }
        return buf
    }

    private fun readFullOrEof(stream: InputStream, buf: ByteArray, count: Int): Int {
        var total = 0
        while (total < count) {
            val n = stream.read(buf, total, count - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun skipFully(stream: InputStream, count: Long) {
        var remaining = min(count, 64L * 1024L * 1024L)
        val scratch = ByteArray(4096)
        while (remaining > 0) {
            val skipped = stream.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val n = stream.read(scratch, 0, min(remaining, scratch.size.toLong()).toInt())
                if (n < 0) throw EOFException()
                remaining -= n
            }
        }
    }
}
