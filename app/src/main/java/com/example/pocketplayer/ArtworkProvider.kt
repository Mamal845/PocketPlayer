package com.example.pocketplayer

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream

class ArtworkProvider : ContentProvider() {
    companion object {
        private const val AUTHORITY = "com.example.pocketplayer.artwork"
        private const val PATH_ITEM = "item"
        private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, PATH_ITEM, 1)
        }

        fun artworkUri(context: Context, audioUri: Uri?): Uri? {
            if (audioUri == null) return null
            return Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .path(PATH_ITEM)
                .appendQueryParameter("mediaUri", audioUri.toString())
                .build()
        }
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? {
        return if (uriMatcher.match(uri) == 1) "image/jpeg" else null
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (uriMatcher.match(uri) != 1) return null
        val ctx = context ?: return null
        val mediaUriStr = uri.getQueryParameter("mediaUri") ?: return null
        val mediaUri = Uri.parse(mediaUriStr)

        val cachedBytes = MetadataLoader.getCachedArtworkBytes(mediaUri)
        val artBytes = cachedBytes ?: run {
            // Synchronous decode fallback on provider thread if not cached
            val bitmap = MetadataLoader.loadArtworkSyncForProvider(ctx, mediaUri) ?: return null
            MetadataLoader.compressArtworkJpegSync(bitmap, maxDimPx = 256, quality = 70)
        } ?: return null

        val cacheDir = File(ctx.cacheDir, "pocketplayerArt")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val hash = Math.abs(mediaUriStr.hashCode()).toString()
        val cacheFile = File(cacheDir, "art_$hash.jpg")

        try {
            FileOutputStream(cacheFile).use { fos ->
                fos.write(artBytes)
            }
            return ParcelFileDescriptor.open(cacheFile, ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (_: Throwable) {
            return null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
