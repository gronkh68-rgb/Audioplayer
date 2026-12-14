package com.cyberplayer.audio

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.LruCache

object MediaScanner {
    private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "flac", "ogg", "oga", "opus", "wav", "wma", "mka", "amr")

    fun scanDevice(ctx: Context): List<Track> {
        val out = ArrayList<Track>()
        val proj = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID,
        )
        val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        try {
            ctx.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, sel, null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    out.add(
                        Track(
                            uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString(),
                            title = c.getString(1) ?: "Unbekannt",
                            artist = cleanUnknown(c.getString(2)),
                            album = c.getString(3) ?: "",
                            durationMs = c.getLong(4),
                            albumId = c.getLong(5),
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        }
        return out
    }

    private fun cleanUnknown(s: String?) =
        if (s.isNullOrBlank() || s == "<unknown>") "Unbekannter Künstler" else s

    fun readTrack(ctx: Context, uri: Uri, fallbackName: String?): Track? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val name = fallbackName?.substringBeforeLast('.') ?: "Unbekannt"
            Track(
                uri = uri.toString(),
                title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: name,
                artist = cleanUnknown(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)),
                album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "",
                durationMs = dur,
            )
        } catch (e: Exception) {
            null
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }

    fun displayName(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: Exception) { null }

    /** Recursively collect audio documents below a SAF tree. */
    fun walkTree(ctx: Context, tree: Uri): List<Pair<Uri, String>> {
        val out = ArrayList<Pair<Uri, String>>()
        fun rec(docId: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            try {
                ctx.contentResolver.query(
                    children,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                    ), null, null, null
                )?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0)
                        val name = c.getString(1) ?: ""
                        val mime = c.getString(2) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) rec(id)
                        else if (mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in AUDIO_EXT)
                            out.add(DocumentsContract.buildDocumentUriUsingTree(tree, id) to name)
                    }
                }
            } catch (_: Exception) {
            }
        }
        rec(DocumentsContract.getTreeDocumentId(tree))
        return out
    }
}

object ArtLoader {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val misses = HashSet<String>()

    fun cached(key: String): Bitmap? = cache.get(key)

    fun load(ctx: Context, track: Track): Bitmap? {
        cache.get(track.uri)?.let { return it }
        if (synchronized(misses) { track.uri in misses }) return null
        var bmp: Bitmap? = null
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, Uri.parse(track.uri))
            r.embeddedPicture?.let { bytes ->
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var sample = 1
                while (o.outWidth / sample > 800) sample *= 2
                bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } catch (_: Exception) {
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
        if (bmp == null && track.albumId > 0) {
            try {
                val u = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), track.albumId)
                ctx.contentResolver.openInputStream(u)?.use { bmp = BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
            }
        }
        val b = bmp
        if (b != null) cache.put(track.uri, b) else synchronized(misses) { misses.add(track.uri) }
        return b
    }
}
