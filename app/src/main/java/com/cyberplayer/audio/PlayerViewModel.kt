package com.cyberplayer.audio

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.random.Random

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)
    private var controller: MediaController? = null

    // library
    var deviceTracks by mutableStateOf<List<Track>>(emptyList()); private set
    var importedTracks by mutableStateOf<List<Track>>(emptyList()); private set
    var playlists by mutableStateOf<List<Playlist>>(emptyList()); private set
    var favorites by mutableStateOf<Set<String>>(emptySet()); private set
    var scanning by mutableStateOf(false); private set
    var hasAudioPermission by mutableStateOf(false)
    var permissionChecked by mutableStateOf(false)
    var reduceMotion by mutableStateOf(Prefs.reduceMotion(app))
        private set
    fun setReduce(v: Boolean) { reduceMotion = v; Prefs.setReduceMotion(getApplication(), v) }
    var message by mutableStateOf<String?>(null)

    val allTracks: List<Track>
        get() = (deviceTracks + importedTracks).distinctBy { it.uri }

    // player state
    var current by mutableStateOf<Track?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    var positionMs by mutableStateOf(0L); private set
    var durationMs by mutableStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableStateOf(Player.REPEAT_MODE_OFF); private set
    var speed by mutableStateOf(1f); private set
    var queue by mutableStateOf<List<Track>>(emptyList()); private set
    var currentIndex by mutableStateOf(-1); private set

    var pendingOpen by mutableStateOf(false)
    fun requestOpenPlayer() {
        pendingOpen = true
        viewModelScope.launch { delay(4000); pendingOpen = false }
    }
    private var restoring = true
    private var lastSig = 0

    var sleepRemainingMs by mutableStateOf(0L); private set
    private var sleepJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val imp = storage.loadImported()
            val pl = storage.loadPlaylists()
            val fav = storage.loadFavorites()
            withContext(Dispatchers.Main) {
                importedTracks = imp; playlists = pl; favorites = fav
            }
        }
        connect()
        viewModelScope.launch {
            while (true) {
                delay(250)
                controller?.let { if (it.isPlaying) positionMs = it.currentPosition }
            }
        }
    }

    private fun connect() {
        val ctx = getApplication<Application>()
        // make sure the service exists as a started service so it survives UI unbinding
        val token = SessionToken(ctx, ComponentName(ctx, PlayerService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = sync()
                })
                restoreQueue(c)
            } catch (e: Exception) {
                message = "Player-Dienst nicht erreichbar"
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    /** Re-load the last queue (paused) after the app/service was killed. */
    private fun restoreQueue(c: MediaController) {
        if (c.mediaItemCount > 0) { restoring = false; sync(); return }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { storage.loadQueue() }
            if (saved != null && c.mediaItemCount == 0) {
                c.shuffleModeEnabled = saved.shuffle
                c.repeatMode = saved.repeat
                c.setMediaItems(saved.tracks.map { it.toMediaItem() }, saved.index.coerceIn(saved.tracks.indices), saved.positionMs)
                c.prepare()
            }
            restoring = false
            sync()
        }
    }

    private fun persistQueue(force: Boolean) {
        val c = controller ?: return
        if (restoring) return
        val sig = queue.hashCode() * 31 + currentIndex
        if (!force && sig == lastSig) return
        lastSig = sig
        val items = queue; val idx = currentIndex; val pos = c.currentPosition.coerceAtLeast(0)
        val sh = shuffle; val rp = repeat
        viewModelScope.launch(Dispatchers.IO) { storage.saveQueue(items, idx, pos, sh, rp) }
    }

    private fun sync() {
        val c = controller ?: return
        current = c.currentMediaItem?.toTrack()
        isPlaying = c.isPlaying
        positionMs = c.currentPosition.coerceAtLeast(0)
        durationMs = if (c.duration > 0) c.duration else current?.durationMs ?: 0L
        shuffle = c.shuffleModeEnabled
        repeat = c.repeatMode
        speed = c.playbackParameters.speed
        currentIndex = c.currentMediaItemIndex
        val wasPlaying = wasPlayingFlag
        queue = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).toTrack() }
        wasPlayingFlag = isPlaying
        persistQueue(force = wasPlaying && !isPlaying)
    }
    private var wasPlayingFlag = false

    // ---------- library ----------
    fun scan() {
        if (scanning) return
        scanning = true
        viewModelScope.launch(Dispatchers.IO) {
            val list = MediaScanner.scanDevice(getApplication())
            withContext(Dispatchers.Main) {
                deviceTracks = list
                scanning = false
            }
        }
    }

    fun importFiles(uris: List<Uri>) {
        val ctx = getApplication<Application>()
        scanning = true
        viewModelScope.launch(Dispatchers.IO) {
            val found = uris.mapNotNull { u ->
                try {
                    ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                MediaScanner.readTrack(ctx, u, MediaScanner.displayName(ctx, u))
            }
            addImported(found)
        }
    }

    fun importFolder(tree: Uri) {
        val ctx = getApplication<Application>()
        scanning = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            val docs = MediaScanner.walkTree(ctx, tree)
            val found = docs.mapNotNull { (u, name) -> MediaScanner.readTrack(ctx, u, name) }
            addImported(found)
        }
    }

    private suspend fun addImported(found: List<Track>) {
        val known = importedTracks.map { it.uri }.toSet()
        val fresh = found.filter { it.uri !in known }
        val merged = (importedTracks + fresh).sortedBy { it.title.lowercase() }
        storage.saveImported(merged)
        withContext(Dispatchers.Main) {
            importedTracks = merged
            scanning = false
            message = "${fresh.size} Titel importiert"
        }
    }

    fun removeImported(uri: String) {
        importedTracks = importedTracks.filter { it.uri != uri }
        viewModelScope.launch(Dispatchers.IO) { storage.saveImported(importedTracks) }
    }

    fun isImported(uri: String) = importedTracks.any { it.uri == uri }

    // ---------- favorites & playlists ----------
    fun toggleFavorite(uri: String) {
        favorites = if (uri in favorites) favorites - uri else favorites + uri
        val snapshot = favorites
        viewModelScope.launch(Dispatchers.IO) { storage.saveFavorites(snapshot) }
    }

    fun favoriteTracks(): List<Track> {
        val byUri = (allTracks + playlists.flatMap { it.tracks }).associateBy { it.uri }
        return favorites.mapNotNull { byUri[it] }.sortedBy { it.title.lowercase() }
    }

    private fun savePlaylists() {
        val snap = playlists
        viewModelScope.launch(Dispatchers.IO) { storage.savePlaylists(snap) }
    }

    fun createPlaylist(name: String, first: Track? = null): String {
        val id = UUID.randomUUID().toString()
        playlists = playlists + Playlist(id, name.trim().ifBlank { "Neue Playlist" }, listOfNotNull(first))
        savePlaylists()
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        playlists = playlists.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it }
        savePlaylists()
    }

    fun deletePlaylist(id: String) {
        playlists = playlists.filter { it.id != id }
        savePlaylists()
    }

    fun addToPlaylist(id: String, track: Track) {
        playlists = playlists.map {
            if (it.id == id && it.tracks.none { t -> t.uri == track.uri }) it.copy(tracks = it.tracks + track) else it
        }
        savePlaylists()
        message = "Zur Playlist hinzugefügt"
    }

    fun removeFromPlaylist(id: String, uri: String) {
        playlists = playlists.map { if (it.id == id) it.copy(tracks = it.tracks.filter { t -> t.uri != uri }) else it }
        savePlaylists()
    }

    // ---------- playback ----------
    fun play(list: List<Track>, index: Int, shuffleOn: Boolean = false) {
        val c = controller ?: return
        if (list.isEmpty()) return
        c.shuffleModeEnabled = shuffleOn
        c.setMediaItems(list.map { it.toMediaItem() }, index.coerceIn(list.indices), 0L)
        c.prepare()
        c.play()
    }

    fun playShuffled(list: List<Track>) {
        if (list.isNotEmpty()) play(list, Random.nextInt(list.size), true)
    }

    fun playNext(t: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(listOf(t), 0)
        else {
            c.addMediaItem(c.currentMediaItemIndex + 1, t.toMediaItem())
            message = "Als Nächstes"
        }
    }

    fun enqueue(t: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) play(listOf(t), 0)
        else {
            c.addMediaItem(t.toMediaItem())
            message = "Zur Warteschlange hinzugefügt"
        }
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() { controller?.seekToNextMediaItem() }
    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem()
    }
    fun seekTo(ms: Long) { controller?.seekTo(ms); positionMs = ms }
    fun seekToIndex(i: Int) { controller?.seekTo(i, 0L); controller?.play() }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
    fun changeSpeed(s: Float) { controller?.setPlaybackSpeed(s) }
    fun removeFromQueue(i: Int) { controller?.removeMediaItem(i) }
    fun clearQueue() { controller?.run { stop(); clearMediaItems() } }

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        sleepRemainingMs = 0
        if (minutes <= 0) return
        sleepJob = viewModelScope.launch {
            var rem = minutes * 60_000L
            while (rem > 0) {
                sleepRemainingMs = rem
                delay(1000)
                rem -= 1000
            }
            sleepRemainingMs = 0
            controller?.pause()
        }
    }

    override fun onCleared() {
        persistQueue(force = true)
        controller?.release()
        super.onCleared()
    }
}
