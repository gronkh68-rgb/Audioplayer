package com.cyberplayer.audio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val dim = TextStyle(color = Dk.Dim, fontFamily = Mono, fontSize = 13.sp)

@Composable
private fun menuItemStyle(selected: Boolean = false) = TextStyle(color = if (selected) accent else Dk.Text, fontFamily = Mono, fontSize = 14.sp)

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
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .background(if (isCurrent) accent.copy(alpha = 0.06f) else Color.Transparent)
            .let { if (isCurrent) it.leftEdgeCompat(accent) else it }
            .padding(start = 16.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)
            .bottomHairline(startInset = 60.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtImage(track, 46.dp, edge = if (isCurrent) accent else Dk.Cyan, bordered = isCurrent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            DkText(track.title, if (isCurrent) accent else Dk.Text, 16.sp)
            DkText(track.artist, Dk.Dim, 12.sp)
        }
        if (fav) DkText("★", accent, 14.sp)
        Spacer(Modifier.width(8.dp))
        if (isCurrent) PlayingIndicator(accent, vm.isPlaying) else DkText(formatTime(track.durationMs), Dk.Dim, 12.sp)
        Box {
            Box(Modifier.width(44.dp).height(44.dp).clickable { menu = true }, contentAlignment = Alignment.Center) { DkText("⋮", Dk.Dim, 20.sp) }
            DropdownMenu(menu, { menu = false }, containerColor = Dk.PanelRaised) {
                val items = listOf<Pair<String, () -> Unit>>(
                    "Als Nächstes spielen" to { vm.playNext(track) },
                    "Zur Warteschlange" to { vm.enqueue(track) },
                    "Zu Playlist hinzufügen" to { onAddToPlaylist(track) },
                    (if (fav) "Favorit entfernen" else "Als Favorit markieren") to { vm.toggleFavorite(track.uri) },
                ) + extraMenu
                items.forEach { (label, action) ->
                    DropdownMenuItem(text = { Text(label, style = menuItemStyle()) }, onClick = { menu = false; action() })
                }
            }
        }
    }
}

private fun Modifier.leftEdgeCompat(c: Color) = this.leftEdge(c, 3.dp)

/** Hero card + track list used for artists, albums and playlists. */
@Composable
fun TrackCollection(
    vm: PlayerViewModel,
    title: String,
    subtitle: String,
    tracks: List<Track>,
    edge: Color,
    onBack: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    headerActions: @Composable () -> Unit = {},
    menuFor: (Track) -> List<Pair<String, () -> Unit>> = { emptyList() },
    emptyText: String = "Keine Titel",
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DkButton("ZURÜCK", onClick = onBack)
            Spacer(Modifier.weight(1f))
            headerActions()
        }
        DkCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), edge) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Mosaic(tracks, 96.dp, edge)
                Spacer(Modifier.width(14.dp))
                Column {
                    Heading(title, Dk.Text, 17.sp, maxLines = 2)
                    DkText(subtitle, Dk.Dim, 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DkButton("PLAY", kind = Kind.Main) { vm.play(tracks, 0) }
                        DkButton("MIX") { vm.playShuffled(tracks) }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tracks.isEmpty()) DkText(emptyText, Dk.Dim, 13.sp, modifier = Modifier.padding(16.dp), maxLines = 3)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
            itemsIndexed(tracks, key = { i, t -> "$i-${t.uri}" }) { i, t -> TrackRow(vm, t, { vm.play(tracks, i) }, onAddToPlaylist, menuFor(t)) }
        }
    }
}

@Composable
private fun Tabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEachIndexed { i, l ->
            if (i == selected) SlantBlock(l) else Box(Modifier.clickable { onSelect(i) }.padding(vertical = 3.dp)) { Label(l, Dk.Dim, 12.sp) }
        }
    }
}

@Composable
private fun TitleRow(title: String, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { ColTitle(title) }
        actions()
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

    val d = detail
    if (d != null) {
        val (kind, name) = d.split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val list = (if (kind == "artist") all.filter { it.artist == name } else all.filter { it.album.ifBlank { unknownAlbum } == name })
            .sortedBy { it.album.lowercase() + it.title.lowercase() }
        TrackCollection(
            vm, name, "${list.size} Titel · ${formatTime(list.sumOf { it.durationMs })}", list, Dk.Cyan,
            onBack = { detail = null }, onAddToPlaylist = onAddToPlaylist,
            menuFor = { t -> if (vm.isImported(t.uri)) listOf("Aus Bibliothek entfernen" to { vm.removeImported(t.uri) }) else emptyList() }
        )
        return
    }

    Column(Modifier.fillMaxSize()) {
        TitleRow("BIBLIOTHEK · ${all.size} TITEL" + if (vm.scanning) " · SCAN…" else "")
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DkButton(if (searching) "SUCHE ✕" else "SUCHE", Modifier.weight(1f)) { searching = !searching; if (!searching) query = "" }
            Box(Modifier.weight(1f)) {
                DkButton("SORT", Modifier.fillMaxWidth()) { sortMenu = true }
                DropdownMenu(sortMenu, { sortMenu = false }, containerColor = Dk.PanelRaised) {
                    listOf("Titel A–Z", "Künstler A–Z", "Längste zuerst").forEachIndexed { i, l ->
                        DropdownMenuItem(text = { Text((if (sort == i) "▪ " else "  ") + l, style = menuItemStyle(sort == i)) }, onClick = { sort = i; sortMenu = false })
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                DkButton("+ IMPORT", Modifier.fillMaxWidth(), Kind.Main) { addMenu = true }
                DropdownMenu(addMenu, { addMenu = false }, containerColor = Dk.PanelRaised) {
                    listOf<Pair<String, () -> Unit>>(
                        "Dateien hinzufügen" to { pickFiles.launch(arrayOf("audio/*", "application/ogg")) },
                        "Ordner hinzufügen" to { pickFolder.launch(null) },
                        "Gerät neu scannen" to { if (vm.hasAudioPermission) vm.scan() else requestPermission() },
                    ).forEach { (l, act) -> DropdownMenuItem(text = { Text(l, style = menuItemStyle()) }, onClick = { addMenu = false; act() }) }
                }
            }
        }
        if (searching) DkInput(query, { query = it }, "// Titel, Künstler, Album", Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth())
        Tabs(listOf("TITEL", "KÜNSTLER", "ALBEN"), section) { section = it }

        if (!vm.hasAudioPermission && all.isEmpty() && vm.permissionChecked) {
            DkCard(Modifier.fillMaxWidth().padding(16.dp), Dk.Red) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading("KEIN ZUGRIFF AUF MEDIEN", Dk.Red, 14.sp)
                    DkText("Erteile den Zugriff, damit Musik auf dem Gerät gefunden wird – oder füge Dateien/Ordner über + IMPORT hinzu.", Dk.Text, 14.sp, maxLines = 5)
                    DkButton("ZUGRIFF ERTEILEN", kind = Kind.Warn, onClick = requestPermission)
                }
            }
        } else if (filtered.isEmpty() && !vm.scanning) {
            DkText(if (query.isNotBlank()) "Keine Treffer für „$query“" else "Keine Titel gefunden. Über + IMPORT Dateien oder Ordner hinzufügen.", Dk.Dim, 13.sp, modifier = Modifier.padding(16.dp), maxLines = 3)
        }

        when (section) {
            0 -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                if (filtered.isNotEmpty()) item {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DkButton("ALLE SPIELEN", kind = Kind.Ok) { vm.play(filtered, 0) }
                        DkButton("MIX") { vm.playShuffled(filtered) }
                    }
                }
                itemsIndexed(filtered, key = { _, t -> t.uri }) { i, t ->
                    TrackRow(vm, t, { vm.play(filtered, i) }, onAddToPlaylist,
                        if (vm.isImported(t.uri)) listOf("Aus Bibliothek entfernen" to { vm.removeImported(t.uri) }) else emptyList())
                }
            }
            1 -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                artists.entries.forEach { (name, tracks) -> item(key = "a-$name") { GroupRow(name, "${tracks.size} Titel", tracks) { detail = "artist:$name" } } }
            }
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                albums.entries.forEach { (name, tracks) -> item(key = "b-$name") { GroupRow(name, "${tracks.first().artist} · ${tracks.size} Titel", tracks) { detail = "album:$name" } } }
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
        ArtImage(tracks.firstOrNull(), 46.dp, bordered = false)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            DkText(name, Dk.Text, 16.sp)
            DkText(info, Dk.Dim, 12.sp)
        }
        DkText("›", Dk.Cyan, 22.sp)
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
            if (isFav) accent else Dk.Cyan, { openId = null }, onAddToPlaylist,
            headerActions = {
                if (!isFav) {
                    DkButton("UMBENENNEN") { rename = true }
                    DkButton("LÖSCHEN", kind = Kind.Warn) { delete = true }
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
        TitleRow("PLAYLISTS · ${vm.playlists.size + 1}") { DkButton("+ NEU", kind = Kind.Main) { creating = true } }
        data class Entry(val id: String, val name: String, val tracks: List<Track>, val edge: Color)
        val entries = listOf(Entry(FAV_ID, "Favoriten", vm.favoriteTracks(), accent)) + vm.playlists.map { Entry(it.id, it.name, it.tracks, Dk.Cyan) }
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(entries, key = { it.id }) { e ->
                DkCard(Modifier.fillMaxWidth(), e.edge, { openId = e.id }) {
                    Column(Modifier.padding(10.dp)) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) { Mosaic(e.tracks, maxWidth, e.edge) }
                        Spacer(Modifier.height(8.dp))
                        Heading(e.name, Dk.Text, 14.sp)
                        DkText("${e.tracks.size} Titel", Dk.Dim, 12.sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- queue

@Composable
fun QueueScreen(vm: PlayerViewModel) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) ConfirmDialog("QUEUE LEEREN", "Wiedergabe stoppen und Warteschlange löschen?", { confirm = false }) { confirm = false; vm.clearQueue() }
    val state = rememberLazyListState()
    LaunchedEffect(vm.currentIndex, vm.queue.size) { if (vm.currentIndex in vm.queue.indices) state.animateScrollToItem(vm.currentIndex) }
    Column(Modifier.fillMaxSize()) {
        TitleRow("WARTESCHLANGE · ${vm.queue.size}") { if (vm.queue.isNotEmpty()) DkButton("LEEREN", kind = Kind.Warn) { confirm = true } }
        if (vm.queue.isEmpty()) DkText("Nichts in der Warteschlange. Tippe in der Bibliothek auf einen Titel.", Dk.Dim, 13.sp, modifier = Modifier.padding(16.dp), maxLines = 3)
        LazyColumn(Modifier.weight(1f), state = state, contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)) {
            itemsIndexed(vm.queue, key = { i, t -> "$i-${t.uri}" }) { i, t ->
                val cur = i == vm.currentIndex
                val past = i < vm.currentIndex
                Row(
                    Modifier.fillMaxWidth().background(if (cur) accent.copy(alpha = 0.06f) else Color.Transparent)
                        .let { if (cur) it.leftEdge(accent, 3.dp) else it }
                        .clickable { vm.seekToIndex(i) }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
                        .bottomHairline(startInset = 60.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DkText("%02d".format(i + 1), if (cur) accent else Dk.Dim, 12.sp, Orbitron, modifier = Modifier.width(26.dp))
                    ArtImage(t, 42.dp, edge = accent, bordered = cur)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        DkText(t.title, if (cur) accent else if (past) Dk.Dim else Dk.Text, 16.sp)
                        if (cur) DkChip("LÄUFT JETZT", true, Dk.Green) else DkText(t.artist, Dk.Dim, 12.sp)
                    }
                    if (cur) PlayingIndicator(accent, vm.isPlaying)
                    Box(Modifier.width(44.dp).height(44.dp).clickable { vm.removeFromQueue(i) }, contentAlignment = Alignment.Center) { DkText("✕", Dk.Dim, 15.sp) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen(vm: PlayerViewModel, requestMic: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TitleRow("SYSTEM")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            EqualizerCard()
            DkCard(Modifier.fillMaxWidth(), Dk.Cyan) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("SPEKTRUM-ANALYSE", Dk.Cyan, 14.sp)
                    val live = SpectrumEngine.sourceName == "LIVE"
                    DkChip(if (live) "LIVE" else "PCM", true, if (live) Dk.Green else accent)
                    DkText(
                        if (live) "Messung direkt am Audio-Ausgang. FFT, 48 Bänder, 40 Hz – 16 kHz."
                        else "FFT über den dekodierten Audiostrom, 48 Bänder, 40 Hz – 16 kHz. Ca. 170 ms Vorlauf ausgeglichen.",
                        Dk.Text, 13.sp, maxLines = 4
                    )
                    if (!SpectrumEngine.micGranted) {
                        DkText("LIVE-Modus: Android verlangt dafür die Mikrofon-Berechtigung. Es wird nichts aufgenommen.", Dk.Dim, 12.sp, maxLines = 4)
                        DkButton("LIVE AKTIVIEREN", kind = Kind.Ok, onClick = requestMic)
                    }
                }
            }
            DkCard(Modifier.fillMaxWidth(), accent) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Heading("WENIGER EFFEKTE", Dk.Text, 14.sp)
                        DkText("Schaltet Scanlines, Logo-Flackern und Animationen ab.", Dk.Dim, 12.sp, maxLines = 3)
                    }
                    DkChip(if (vm.reduceMotion) "AN" else "AUS", vm.reduceMotion, Dk.Green) { vm.setReduce(!vm.reduceMotion) }
                }
            }
            DkCard(Modifier.fillMaxWidth(), Dk.Dim) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Heading("INFO", Dk.Dim, 14.sp)
                    DkText("Titel: ${vm.allTracks.size} (importiert: ${vm.importedTracks.size})", Dk.Dim, 13.sp)
                    DkText("Playlists: ${vm.playlists.size} · Favoriten: ${vm.favorites.size}", Dk.Dim, 13.sp)
                    DkText("CYBER//PLAYER v1.0 · Design: DEUKRO Cyber", Dk.Dim, 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EqualizerCard() {
    DkCard(Modifier.fillMaxWidth(), accent) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading("EQUALIZER", accent, 14.sp) }
                if (EqController.available) DkChip(if (EqController.enabled) "AN" else "AUS", EqController.enabled, Dk.Green) { EqController.enable(!EqController.enabled) }
            }
            if (!EqController.available) {
                DkText("Wird aktiv, sobald ein Titel abgespielt wird.", Dk.Dim, 13.sp, maxLines = 2)
            } else {
                val colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Dk.PanelRaised)
                EqController.levels.forEachIndexed { i, lvl ->
                    val hz = EqController.freqsHz[i]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz", Modifier.width(56.dp), style = dim)
                        Slider(lvl.toFloat(), { EqController.setBand(i, it.toInt()) },
                            valueRange = EqController.minLevel.toFloat()..EqController.maxLevel.toFloat(), colors = colors, modifier = Modifier.weight(1f))
                        Text("${lvl / 100}dB", Modifier.width(44.dp), style = dim)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("BASS", Modifier.width(56.dp), style = dim)
                    Slider(EqController.bassStrength.toFloat(), { EqController.setBass(it.toInt()) }, valueRange = 0f..1000f, colors = colors, modifier = Modifier.weight(1f))
                    Text("${EqController.bassStrength / 10}%", Modifier.width(44.dp), style = dim)
                }
                DkButton("ZURÜCKSETZEN", Modifier.fillMaxWidth()) { EqController.reset() }
            }
        }
    }
}
