package com.cyberplayer.audio

import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class Track(
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumId: Long = -1L,
)

data class Playlist(val id: String, val name: String, val tracks: List<Track>)

const val FAV_ID = "__favorites__"

fun formatTime(ms: Long): String {
    if (ms < 0) return "--:--"
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.ROOT, "%02d:%02d", m, sec)
}

fun Track.toMediaItem(): MediaItem {
    val extras = Bundle().apply {
        putLong("dur", durationMs)
        putLong("aid", albumId)
    }
    val uriParsed = android.net.Uri.parse(uri)
    return MediaItem.Builder()
        .setMediaId(uri)
        .setUri(uriParsed)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uriParsed).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(if (albumId > 0) android.net.Uri.parse("content://media/external/audio/albumart/$albumId") else null)
                .setExtras(extras)
                .build()
        )
        .build()
}

fun MediaItem.toTrack(): Track = Track(
    uri = mediaId,
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString().orEmpty(),
    album = mediaMetadata.albumTitle?.toString().orEmpty(),
    durationMs = mediaMetadata.extras?.getLong("dur") ?: 0L,
    albumId = mediaMetadata.extras?.getLong("aid", -1L) ?: -1L,
)

/** Simple JSON persistence in app-private storage. */
class Storage(private val ctx: Context) {
    private fun file(name: String) = File(ctx.filesDir, name)

    private fun write(name: String, text: String) {
        val tmp = File(ctx.filesDir, "$name.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file(name))) {
            file(name).writeText(text)
            tmp.delete()
        }
    }

    private fun trackToJson(t: Track) = JSONObject()
        .put("uri", t.uri).put("title", t.title).put("artist", t.artist)
        .put("album", t.album).put("dur", t.durationMs).put("aid", t.albumId)

    private fun trackFromJson(o: JSONObject) = Track(
        o.getString("uri"), o.optString("title"), o.optString("artist"),
        o.optString("album"), o.optLong("dur"), o.optLong("aid", -1L)
    )

    private fun readArray(name: String): JSONArray? = try {
        val f = file(name)
        if (f.exists()) JSONArray(f.readText()) else null
    } catch (e: Exception) {
        null
    }

    fun loadImported(): List<Track> {
        val arr = readArray("imported.json") ?: return emptyList()
        return (0 until arr.length()).map { trackFromJson(arr.getJSONObject(it)) }
    }

    fun saveImported(list: List<Track>) {
        write("imported.json", JSONArray(list.map { trackToJson(it) }).toString())
    }

    fun saveQueue(tracks: List<Track>, index: Int, positionMs: Long, shuffle: Boolean, repeat: Int) {
        val o = JSONObject().put("index", index).put("pos", positionMs).put("shuffle", shuffle).put("repeat", repeat)
            .put("tracks", JSONArray(tracks.map { trackToJson(it) }))
        write("queue.json", o.toString())
    }

    class SavedQueue(val tracks: List<Track>, val index: Int, val positionMs: Long, val shuffle: Boolean, val repeat: Int)

    fun loadQueue(): SavedQueue? = try {
        val f = file("queue.json")
        if (!f.exists()) null else {
            val o = JSONObject(f.readText())
            val ts = o.getJSONArray("tracks")
            val list = (0 until ts.length()).map { trackFromJson(ts.getJSONObject(it)) }
            if (list.isEmpty()) null else SavedQueue(list, o.optInt("index"), o.optLong("pos"), o.optBoolean("shuffle"), o.optInt("repeat"))
        }
    } catch (e: Exception) { null }

    fun loadFavorites(): Set<String> {
        val arr = readArray("favorites.json") ?: return emptySet()
        return (0 until arr.length()).map { arr.getString(it) }.toSet()
    }

    fun saveFavorites(set: Set<String>) {
        write("favorites.json", JSONArray(set.toList()).toString())
    }

    fun loadPlaylists(): List<Playlist> {
        val arr = readArray("playlists.json") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ts = o.getJSONArray("tracks")
            Playlist(
                o.getString("id"), o.getString("name"),
                (0 until ts.length()).map { trackFromJson(ts.getJSONObject(it)) }
            )
        }
    }

    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().put("id", p.id).put("name", p.name)
                    .put("tracks", JSONArray(p.tracks.map { trackToJson(it) }))
            )
        }
        write("playlists.json", arr.toString())
    }
}
