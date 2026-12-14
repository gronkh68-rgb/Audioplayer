package com.cyberplayer.audio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val dim = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 13.sp)

// ---------------------------------------------------------------- shared pieces

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            NeonText(title, Cy.Text, 20.sp, weight = androidx.compose.ui.text.font.FontWeight.Black, glow = false, letterSpacing = 1.sp)
            if (subtitle != null) Text(subtitle, style = dim)
        }
        actions()
    }
}

@Composable
fun TrackRow(
    vm: PlayerViewModel,
    track: Track,
    onClick: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    extraMenu: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val isCurrent = vm.current?.uri == track.uri
    var menu by remember { mutableStateOf(false) }
    val fav = track.uri in vm.favorites
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .bottomHairline(startInset = 60.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtImage(track, 48.dp, accent = if (isCurrent) Cy.Green else Cy.Cyan, bordered = isCurrent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = if (isCurrent) Cy.Green else Cy.Text, fontFamily = Mono, fontSize = 16.sp)
            )
            Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = dim)
        }
        if (fav) Icon(Icons.Default.Star, null, tint = Cy.Orange, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        if (isCurrent) PlayingIndicator(Cy.Green, vm.isPlaying) else Text(formatTime(track.durationMs), style = dim)
        Box {
            IconBtn(Icons.Default.MoreVert, Cy.Dim) { menu = true }
            DropdownMenu(menu, { menu = false }, containerColor = Cy.Panel2) {
                val items = listOf<Pair<String, () -> Unit>>(
                    "Als Nächstes spielen" to { vm.playNext(track) },
                    "Zur Warteschlange" to { vm.enqueue(track) },
                    "Zu Playlist hinzufügen" to { onAddToPlaylist(track) },
                    (if (fav) "Favorit entfernen" else "Als Favorit markieren") to { vm.toggleFavorite(track.uri) },
                ) + extraMenu
                items.forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 14.sp)) },
                        onClick = { menu = false; action() }
                    )
                }
            }
        }
    }
}

/** Hero header + track list used for artists, albums and playlists. */
@Composable
fun TrackCollection(
    vm: PlayerViewModel,
    title: String,
    subtitle: String,
    tracks: List<Track>,
    accent: Color,
    onBack: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    headerActions: @Composable () -> Unit = {},
    menuFor: (Track) -> List<Pair<String, () -> Unit>> = { emptyList() },
    emptyText: String = "Keine Titel",
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.AutoMirrored.Filled.ArrowBack, Cy.Cyan, onClick = onBack)
            Spacer(Modifier.weight(1f))
            headerActions()
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Mosaic(tracks, 108.dp, accent)
            Spacer(Modifier.width(16.dp))
            Column {
                NeonText(title.uppercase(), accent, 17.sp, maxLines = 2)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = dim)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("PLAY", icon = Icons.Default.PlayArrow, color = accent, filled = true) { vm.play(tracks, 0) }
                    PillButton("MIX", icon = Icons.Default.Shuffle, color = Cy.Magenta) { vm.playShuffled(tracks) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tracks.isEmpty()) Text(emptyText, Modifier.padding(16.dp), style = dim)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
            itemsIndexed(tracks, key = { i, t -> "$i-${t.uri}" }) { i, t ->
                TrackRow(vm, t, { vm.play(tracks, i) }, onAddToPlaylist, menuFor(t))
            }
        }
    }
}

// ---------------------------------------------------------------- library

@Composable
fun LibraryScreen(vm: PlayerViewModel, onAddToPlaylist: (Track) -> Unit, requestPermission: () -> Unit) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.importFiles(it) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::importFolder) }

    val all = vm.allTracks
    val unknownAlbum = "Unbekanntes Album"
    val filtered = remember(all, query, sort) {
        val q = query.trim().lowercase()
        val f = if (q.isEmpty()) all else all.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
        when (sort) {
            1 -> f.sortedBy { it.artist.lowercase() }
            2 -> f.sortedByDescending { it.durationMs }
            else -> f.sortedBy { it.title.lowercase() }
        }
    }
    val artists = remember(filtered) { filtered.groupBy { it.artist }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    val albums = remember(filtered) { filtered.groupBy { it.album.ifBlank { unknownAlbum } }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }

    // ---- detail views
    val d = detail
    if (d != null) {
        val (kind, name) = d.split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val list = (if (kind == "artist") all.filter { it.artist == name } else all.filter { it.album.ifBlank { unknownAlbum } == name })
            .let { l -> if (kind == "album") l.sortedBy { it.title.lowercase() } else l.sortedBy { it.album.lowercase() + it.title.lowercase() } }
        TrackCollection(
            vm, name, "${list.size} Titel · ${formatTime(list.sumOf { it.durationMs })}", list, Cy.Cyan,
            onBack = { detail = null }, onAddToPlaylist = onAddToPlaylist,
            menuFor = { t -> if (vm.isImported(t.uri)) listOf("Aus Bibliothek entfernen" to { vm.removeImported(t.uri) }) else emptyList() }
        )
        return
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("BIBLIOTHEK", "${all.size} Titel" + if (vm.scanning) " · scanne…" else "") {
            IconBtn(if (searching) Icons.Default.Close else Icons.Default.Search, Cy.Cyan) { searching = !searching; if (!searching) query = "" }
            Box {
                IconBtn(Icons.AutoMirrored.Filled.Sort, Cy.Cyan) { sortMenu = true }
                DropdownMenu(sortMenu, { sortMenu = false }, containerColor = Cy.Panel2) {
                    listOf("Titel A–Z", "Künstler A–Z", "Längste zuerst").forEachIndexed { i, l ->
                        DropdownMenuItem(
                            text = { Text((if (sort == i) "● " else "○ ") + l, style = TextStyle(color = if (sort == i) Cy.Cyan else Cy.Text, fontFamily = Mono, fontSize = 14.sp)) },
                            onClick = { sort = i; sortMenu = false }
                        )
                    }
                }
            }
            Box {
                IconBtn(Icons.Default.Add, Cy.Green) { addMenu = true }
                DropdownMenu(addMenu, { addMenu = false }, containerColor = Cy.Panel2) {
                    val entries = listOf<Triple<String, ImageVector, () -> Unit>>(
                        Triple("Dateien hinzufügen", Icons.Default.FileOpen) { pickFiles.launch(arrayOf("audio/*", "application/ogg")) },
                        Triple("Ordner hinzufügen", Icons.Default.CreateNewFolder) { pickFolder.launch(null) },
                        Triple("Gerät neu scannen", Icons.Default.Refresh) { if (vm.hasAudioPermission) vm.scan() else requestPermission() },
                    )
                    entries.forEach { (l, ic, act) ->
                        DropdownMenuItem(
                            leadingIcon = { Icon(ic, null, tint = Cy.Cyan) },
                            text = { Text(l, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 14.sp)) },
                            onClick = { addMenu = false; act() }
                        )
                    }
                }
            }
        }
        if (searching) SearchField(query, { query = it }, "Titel, Künstler, Album", Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        Segmented(listOf("TITEL", "KÜNSTLER", "ALBEN"), section) { section = it }

        if (!vm.hasAudioPermission && all.isEmpty()) {
            CyberCard(Modifier.fillMaxWidth().padding(16.dp), Cy.Orange) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeonText("KEIN ZUGRIFF AUF MEDIEN", Cy.Orange, 13.sp)
                    Text("Erteile den Zugriff, damit Musik auf dem Gerät gefunden wird – oder füge Dateien/Ordner über + hinzu.", style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 14.sp))
                    PillButton("ZUGRIFF ERTEILEN", color = Cy.Orange, filled = true, onClick = requestPermission)
                }
            }
        } else if (filtered.isEmpty() && !vm.scanning) {
            Text(if (query.isNotBlank()) "Keine Treffer für „$query“" else "Keine Titel gefunden. Über + Dateien oder Ordner hinzufügen.", Modifier.padding(16.dp), style = dim)
        }

        when (section) {
            0 -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                if (filtered.isNotEmpty()) item {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("ALLE SPIELEN", icon = Icons.Default.PlayArrow, color = Cy.Green, filled = true) { vm.play(filtered, 0) }
                        PillButton("MIX", icon = Icons.Default.Shuffle, color = Cy.Magenta) { vm.playShuffled(filtered) }
                    }
                }
                itemsIndexed(filtered, key = { _, t -> t.uri }) { i, t ->
                    TrackRow(
                        vm, t, { vm.play(filtered, i) }, onAddToPlaylist,
                        if (vm.isImported(t.uri)) listOf("Aus Bibliothek entfernen" to { vm.removeImported(t.uri) }) else emptyList()
                    )
                }
            }
            1 -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                artists.entries.forEach { (name, tracks) ->
                    item(key = "a-$name") { GroupRow(name, "${tracks.size} Titel", tracks) { detail = "artist:$name" } }
                }
            }
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                albums.entries.forEach { (name, tracks) ->
                    item(key = "b-$name") { GroupRow(name, "${tracks.first().artist} · ${tracks.size} Titel", tracks) { detail = "album:$name" } }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(name: String, info: String, tracks: List<Track>, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp).bottomHairline(startInset = 60.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtImage(tracks.firstOrNull(), 48.dp, bordered = false)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 16.sp))
            Text(info, maxLines = 1, overflow = TextOverflow.Ellipsis, style = dim)
        }
        NeonText("›", Cy.Dim, 20.sp, Mono, glow = false)
    }
}

// ---------------------------------------------------------------- playlists

@Composable
fun PlaylistsScreen(vm: PlayerViewModel, onAddToPlaylist: (Track) -> Unit) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }

    val open = openId
    val playlist = vm.playlists.find { it.id == open }
    if (open != null && (open == FAV_ID || playlist != null)) {
        val isFav = open == FAV_ID
        val tracks = if (isFav) vm.favoriteTracks() else playlist!!.tracks
        val name = if (isFav) "Favoriten" else playlist!!.name
        if (rename) NameDialog("UMBENENNEN", name, { rename = false }) { vm.renamePlaylist(open, it); rename = false }
        if (delete) ConfirmDialog("PLAYLIST LÖSCHEN", "„$name“ wird endgültig gelöscht.", { delete = false }) {
            delete = false; vm.deletePlaylist(open); openId = null
        }
        TrackCollection(
            vm, name, "${tracks.size} Titel · ${formatTime(tracks.sumOf { it.durationMs })}", tracks,
            if (isFav) Cy.Orange else Cy.Cyan, { openId = null }, onAddToPlaylist,
            headerActions = {
                if (!isFav) {
                    IconBtn(Icons.Default.Edit, Cy.Dim) { rename = true }
                    IconBtn(Icons.Default.Close, Cy.Red) { delete = true }
                }
            },
            menuFor = { t ->
                if (isFav) listOf("Aus Favoriten entfernen" to { vm.toggleFavorite(t.uri) })
                else listOf("Aus Playlist entfernen" to { vm.removeFromPlaylist(open, t.uri) })
            },
            emptyText = if (isFav) "Noch keine Favoriten. Im ⋮-Menü eines Titels markieren." else "Leer. Titel über das ⋮-Menü hinzufügen.",
        )
        return
    }
    if (open != null) openId = null

    if (creating) NameDialog("NEUE PLAYLIST", "", { creating = false }) { vm.createPlaylist(it); creating = false }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("PLAYLISTS", "${vm.playlists.size + 1} Sammlungen") {
            IconBtn(Icons.Default.Add, Cy.Green) { creating = true }
        }
        data class Entry(val id: String, val name: String, val tracks: List<Track>, val accent: Color)
        val entries = listOf(Entry(FAV_ID, "Favoriten", vm.favoriteTracks(), Cy.Orange)) +
            vm.playlists.map { Entry(it.id, it.name, it.tracks, Cy.Cyan) }
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(entries, key = { it.id }) { e ->
                CyberCard(Modifier.fillMaxWidth(), e.accent, { openId = e.id }) {
                    Column(Modifier.padding(10.dp)) {
                        BoxWithSquare { Mosaic(e.tracks, it, e.accent) }
                        Spacer(Modifier.height(8.dp))
                        NeonText(e.name.uppercase(), e.accent, 12.sp, glow = false)
                        Text("${e.tracks.size} Titel", style = dim)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxWithSquare(content: @Composable (androidx.compose.ui.unit.Dp) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) { content(maxWidth) }
}

// ---------------------------------------------------------------- queue

@Composable
fun QueueScreen(vm: PlayerViewModel) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) ConfirmDialog("QUEUE LEEREN", "Wiedergabe stoppen und Warteschlange löschen?", { confirm = false }) {
        confirm = false; vm.clearQueue()
    }
    val state: LazyListState = rememberLazyListState()
    LaunchedEffect(vm.currentIndex, vm.queue.size) { if (vm.currentIndex in vm.queue.indices) state.animateScrollToItem(vm.currentIndex) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("WARTESCHLANGE", "${vm.queue.size} Titel") {
            if (vm.queue.isNotEmpty()) IconBtn(Icons.Default.Close, Cy.Red) { confirm = true }
        }
        if (vm.queue.isEmpty()) Text("Nichts in der Warteschlange. Tippe in der Bibliothek auf einen Titel.", Modifier.padding(16.dp), style = dim)
        LazyColumn(Modifier.weight(1f), state = state, contentPadding = PaddingValues(bottom = 12.dp)) {
            itemsIndexed(vm.queue, key = { i, t -> "$i-${t.uri}" }) { i, t ->
                val cur = i == vm.currentIndex
                val past = i < vm.currentIndex
                Row(
                    Modifier.fillMaxWidth().background(if (cur) Cy.Green.copy(alpha = 0.07f) else Color.Transparent)
                        .clickable { vm.seekToIndex(i) }.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                        .bottomHairline(startInset = 60.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtImage(t, 44.dp, accent = Cy.Green, bordered = cur)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(color = if (cur) Cy.Green else if (past) Cy.Dim else Cy.Text, fontFamily = Mono, fontSize = 16.sp))
                        Text(if (cur) "LÄUFT JETZT" else t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(color = if (cur) Cy.Green else Cy.Dim, fontFamily = Mono, fontSize = 13.sp))
                    }
                    if (cur) PlayingIndicator(Cy.Green, vm.isPlaying)
                    IconBtn(Icons.Default.Close, Cy.Dim) { vm.removeFromQueue(i) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen(vm: PlayerViewModel, requestMic: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("SYSTEM", "Klang & Analyse")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EqualizerCard()
            CyberCard(Modifier.fillMaxWidth(), Cy.Green) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonText("SPEKTRUM-ANALYSE", Cy.Green, 13.sp)
                    val live = SpectrumEngine.sourceName == "LIVE"
                    Text(
                        if (live) "LIVE: Messung direkt am Audio-Ausgang (FFT, 48 Bänder, 40 Hz – 16 kHz)."
                        else "PCM: FFT über den dekodierten Audiostrom (48 Bänder, 40 Hz – 16 kHz), ca. 170 ms Vorlauf ausgeglichen.",
                        style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 14.sp)
                    )
                    if (!SpectrumEngine.micGranted) {
                        Text("Für den LIVE-Modus verlangt Android die Mikrofon-Berechtigung. Es wird nichts aufgenommen.", style = dim)
                        PillButton("LIVE-MODUS AKTIVIEREN", color = Cy.Green, filled = true, onClick = requestMic)
                    }
                }
            }
            CyberCard(Modifier.fillMaxWidth(), Cy.Cyan) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NeonText("INFO", Cy.Cyan, 13.sp)
                    Text("Titel: ${vm.allTracks.size} (importiert: ${vm.importedTracks.size})", style = dim)
                    Text("Playlists: ${vm.playlists.size} · Favoriten: ${vm.favorites.size}", style = dim)
                    Text("CYBER//PLAYER v1.0", style = dim)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EqualizerCard() {
    CyberCard(Modifier.fillMaxWidth(), Cy.Orange) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeonText("EQUALIZER", Cy.Orange, 13.sp, modifier = Modifier.weight(1f))
                Switch(
                    EqController.enabled, { EqController.enable(it) }, enabled = EqController.available,
                    colors = SwitchDefaults.colors(checkedTrackColor = Cy.Orange, checkedThumbColor = Cy.Bg, uncheckedTrackColor = Cy.Panel2)
                )
            }
            if (!EqController.available) {
                Text("Wird aktiv, sobald ein Titel abgespielt wird.", style = dim)
            } else {
                val colors = SliderDefaults.colors(thumbColor = Cy.Orange, activeTrackColor = Cy.Orange, inactiveTrackColor = Cy.Panel2)
                EqController.levels.forEachIndexed { i, lvl ->
                    val hz = EqController.freqsHz[i]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz", Modifier.width(56.dp), style = dim)
                        Slider(
                            lvl.toFloat(), { EqController.setBand(i, it.toInt()) },
                            valueRange = EqController.minLevel.toFloat()..EqController.maxLevel.toFloat(),
                            colors = colors, modifier = Modifier.weight(1f)
                        )
                        Text("${lvl / 100}dB", Modifier.width(44.dp), style = dim)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("BASS", Modifier.width(56.dp), style = dim)
                    Slider(EqController.bassStrength.toFloat(), { EqController.setBass(it.toInt()) }, valueRange = 0f..1000f, colors = colors, modifier = Modifier.weight(1f))
                    Text("${EqController.bassStrength / 10}%", Modifier.width(44.dp), style = dim)
                }
                PillButton("ZURÜCKSETZEN", Modifier.fillMaxWidth(), color = Cy.Orange) { EqController.reset() }
            }
        }
    }
}
