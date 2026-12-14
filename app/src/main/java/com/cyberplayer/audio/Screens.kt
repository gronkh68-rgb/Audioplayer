package com.cyberplayer.audio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val monoDim = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 12.sp)

@Composable
fun TrackRow(
    vm: PlayerViewModel,
    track: Track,
    onClick: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    extraMenu: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val isCurrent = vm.current?.uri == track.uri
    val accent = if (isCurrent) Cy.Green else Cy.Cyan
    var menu by remember { mutableStateOf(false) }
    val fav = track.uri in vm.favorites
    CyberCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), accent = if (isCurrent) Cy.Green else Cy.Cyan.copy(alpha = 0.5f), onClick = onClick) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(track, 46.dp, accent = accent)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                NeonText(track.title, if (isCurrent) Cy.Green else Cy.Text, 13.sp, glow = isCurrent)
                Text(
                    "${track.artist}  ·  ${formatTime(track.durationMs)}", maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = monoDim
                )
            }
            Box(Modifier.size(36.dp).clickable { vm.toggleFavorite(track.uri) }, contentAlignment = Alignment.Center) {
                Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favorit", tint = if (fav) Cy.Orange else Cy.Dim)
            }
            Box {
                Box(Modifier.size(36.dp).clickable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MoreVert, "Menü", tint = Cy.Dim)
                }
                DropdownMenu(menu, { menu = false }, containerColor = Cy.Panel2) {
                    val items = listOf<Pair<String, () -> Unit>>(
                        "Als Nächstes spielen" to { vm.playNext(track) },
                        "Zur Warteschlange" to { vm.enqueue(track) },
                        "Zu Playlist hinzufügen" to { onAddToPlaylist(track) },
                    ) + extraMenu
                    items.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(label, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 13.sp)) },
                            onClick = { menu = false; action() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(vm: PlayerViewModel, onAddToPlaylist: (Track) -> Unit, requestPermission: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(0) }
    val all = vm.allTracks
    val list = remember(all, query, sort) {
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
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.importFiles(it) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::importFolder) }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        CyberTextField(query, { query = it }, "> SUCHE: Titel / Künstler / Album", Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            CyberChip("TITEL", sort == 0) { sort = 0 }
            CyberChip("KÜNSTLER", sort == 1) { sort = 1 }
            CyberChip("DAUER", sort == 2) { sort = 2 }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CyberButton("▶ ALLE", Modifier.weight(1f), Cy.Green, true) { vm.play(list, 0) }
            CyberButton("⤮ SHUFFLE", Modifier.weight(1f), Cy.Magenta, true) { vm.playShuffled(list) }
            CyberButton(if (vm.scanning) "SCAN…" else "⟳ SCAN", Modifier.weight(1f), Cy.Cyan) {
                if (vm.hasAudioPermission) vm.scan() else requestPermission()
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CyberButton("+ DATEIEN", Modifier.weight(1f), Cy.Orange) { pickFiles.launch(arrayOf("audio/*", "application/ogg")) }
            CyberButton("+ ORDNER", Modifier.weight(1f), Cy.Orange) { pickFolder.launch(null) }
        }
        Spacer(Modifier.height(8.dp))
        SectionLabel("${list.size} TRACKS" + if (vm.scanning) " · SCANNING…" else "", Cy.Cyan)
        if (!vm.hasAudioPermission && all.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            CyberCard(Modifier.fillMaxWidth(), Cy.Orange) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonText("ZUGRIFF VERWEIGERT", Cy.Orange, 13.sp)
                    Text(
                        "Ohne Medien-Berechtigung kann das Gerät nicht gescannt werden. Erteile den Zugriff oder füge Dateien/Ordner manuell hinzu.",
                        style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 13.sp)
                    )
                    CyberButton("BERECHTIGUNG ANFORDERN", Modifier.fillMaxWidth(), Cy.Orange, onClick = requestPermission)
                }
            }
        }
        if (list.isEmpty() && (vm.hasAudioPermission || all.isNotEmpty()) && !vm.scanning) {
            Spacer(Modifier.height(16.dp))
            Text("> KEINE TRACKS GEFUNDEN", style = monoDim)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp)) {
            itemsIndexed(list, key = { _, t -> t.uri }) { i, t ->
                TrackRow(
                    vm, t, { vm.play(list, i) }, onAddToPlaylist,
                    extraMenu = if (vm.isImported(t.uri)) listOf("Aus Bibliothek entfernen" to { vm.removeImported(t.uri) }) else emptyList()
                )
            }
        }
    }
}

@Composable
fun PlaylistsScreen(vm: PlayerViewModel, onAddToPlaylist: (Track) -> Unit) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    BackHandler(openId != null) { openId = null }

    val open = openId
    val playlist = vm.playlists.find { it.id == open }
    if (open != null && (open == FAV_ID || playlist != null)) {
        PlaylistDetail(vm, open, playlist, onBack = { openId = null }, onAddToPlaylist)
        return
    }
    if (open != null) openId = null

    if (creating) NameDialog("NEUE PLAYLIST", "", { creating = false }) { vm.createPlaylist(it); creating = false }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        CyberButton("+ NEUE PLAYLIST", Modifier.fillMaxWidth(), Cy.Green, true) { creating = true }
        Spacer(Modifier.height(10.dp))
        SectionLabel("PLAYLISTS", Cy.Cyan)
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.weight(1f)) {
            item {
                val favs = vm.favoriteTracks()
                PlaylistCard("FAVORITEN", "${favs.size} Titel", Cy.Orange) { openId = FAV_ID }
            }
            items(vm.playlists, key = { it.id }) { p ->
                val dur = p.tracks.sumOf { it.durationMs }
                PlaylistCard(p.name.uppercase(), "${p.tracks.size} Titel · ${formatTime(dur)}", Cy.Cyan) { openId = p.id }
            }
        }
    }
}

@Composable
private fun PlaylistCard(name: String, info: String, accent: Color, onClick: () -> Unit) {
    CyberCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), accent, onClick) {
        Column(Modifier.padding(14.dp)) {
            NeonText(name, accent, 14.sp)
            Spacer(Modifier.height(2.dp))
            Text(info, style = monoDim)
        }
    }
}

@Composable
private fun PlaylistDetail(vm: PlayerViewModel, id: String, playlist: Playlist?, onBack: () -> Unit, onAddToPlaylist: (Track) -> Unit) {
    val isFav = id == FAV_ID
    val tracks = if (isFav) vm.favoriteTracks() else playlist!!.tracks
    val name = if (isFav) "FAVORITEN" else playlist!!.name
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    if (rename) NameDialog("UMBENENNEN", name, { rename = false }) { vm.renamePlaylist(id, it); rename = false }
    if (delete) ConfirmDialog("PLAYLIST LÖSCHEN", "„$name“ wird endgültig gelöscht.", { delete = false }) {
        delete = false; vm.deletePlaylist(id); onBack()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClickText("◀ ZURÜCK", Cy.Cyan, onClick = onBack)
        }
        CyberCard(Modifier.fillMaxWidth(), if (isFav) Cy.Orange else Cy.Cyan) {
            Column(Modifier.padding(12.dp)) {
                NeonText(name.uppercase(), if (isFav) Cy.Orange else Cy.Cyan, 16.sp)
                Text("${tracks.size} Titel · ${formatTime(tracks.sumOf { it.durationMs })}", style = monoDim)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CyberButton("▶ PLAY", Modifier.weight(1f), Cy.Green, true) { vm.play(tracks, 0) }
                    CyberButton("⤮ SHUFFLE", Modifier.weight(1f), Cy.Magenta, true) { vm.playShuffled(tracks) }
                }
                if (!isFav) {
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CyberButton("UMBENENNEN", Modifier.weight(1f), Cy.Cyan) { rename = true }
                        CyberButton("LÖSCHEN", Modifier.weight(1f), Cy.Red) { delete = true }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tracks.isEmpty()) Text(
            if (isFav) "> Noch keine Favoriten (Stern am Titel)" else "> Leer – Titel über das ⋮-Menü hinzufügen",
            style = monoDim
        )
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(tracks, key = { _, t -> t.uri }) { i, t ->
                TrackRow(
                    vm, t, { vm.play(tracks, i) }, onAddToPlaylist,
                    extraMenu = if (isFav) listOf("Aus Favoriten entfernen" to { vm.toggleFavorite(t.uri) })
                    else listOf("Aus Playlist entfernen" to { vm.removeFromPlaylist(id, t.uri) })
                )
            }
        }
    }
}

@Composable
fun QueueScreen(vm: PlayerViewModel) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) ConfirmDialog("QUEUE LEEREN", "Wiedergabe stoppen und Warteschlange löschen?", { confirm = false }) {
        confirm = false; vm.clearQueue()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionLabel("WARTESCHLANGE · ${vm.queue.size}", Cy.Cyan) }
            if (vm.queue.isNotEmpty()) ClickText("LEEREN", Cy.Red) { confirm = true }
        }
        if (vm.queue.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("> Warteschlange leer. Titel in der Bibliothek antippen.", style = monoDim)
        }
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(vm.queue, key = { i, t -> "$i-${t.uri}" }) { i, t ->
                val cur = i == vm.currentIndex
                CyberCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), if (cur) Cy.Green else Cy.Cyan.copy(alpha = 0.5f), { vm.seekToIndex(i) }) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NeonText("%02d".format(i + 1), if (cur) Cy.Green else Cy.Dim, 12.sp, Mono, glow = cur)
                        Spacer(Modifier.width(10.dp))
                        ArtImage(t, 40.dp, accent = if (cur) Cy.Green else Cy.Cyan)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            NeonText(t.title, if (cur) Cy.Green else Cy.Text, 13.sp, glow = cur)
                            Text(t.artist, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = monoDim)
                        }
                        Box(Modifier.size(36.dp).clickable { vm.removeFromQueue(i) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, "Entfernen", tint = Cy.Dim)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SystemScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CyberCard(Modifier.fillMaxWidth(), Cy.Magenta) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonText("SLEEP TIMER", Cy.Magenta, 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 45, 60).forEach { m ->
                        CyberChip(if (m == 0) "AUS" else "$m MIN", false, Cy.Magenta) { vm.setSleepTimer(m) }
                    }
                }
                Text(
                    if (vm.sleepRemainingMs > 0) "> STOPP IN ${formatTime(vm.sleepRemainingMs)}" else "> inaktiv",
                    style = TextStyle(color = if (vm.sleepRemainingMs > 0) Cy.Green else Cy.Dim, fontFamily = Mono, fontSize = 13.sp)
                )
            }
        }
        CyberCard(Modifier.fillMaxWidth(), Cy.Green) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonText("WIEDERGABE-TEMPO", Cy.Green, 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                        CyberChip("${s}x", vm.speed == s, Cy.Green) { vm.changeSpeed(s) }
                    }
                }
            }
        }
        EqualizerCard()
        CyberCard(Modifier.fillMaxWidth(), Cy.Cyan) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NeonText("SYSTEM", Cy.Cyan, 13.sp)
                Text("Tracks gesamt: ${vm.allTracks.size}", style = monoDim)
                Text("Importiert: ${vm.importedTracks.size}", style = monoDim)
                Text("Playlists: ${vm.playlists.size}  ·  Favoriten: ${vm.favorites.size}", style = monoDim)
                Text("CYBER//PLAYER v1.0", style = monoDim)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EqualizerCard() {
    CyberCard(Modifier.fillMaxWidth(), Cy.Orange) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeonText("EQUALIZER", Cy.Orange, 13.sp, modifier = Modifier.weight(1f))
                Switch(
                    EqController.enabled, { EqController.enable(it) },
                    enabled = EqController.available,
                    colors = SwitchDefaults.colors(checkedTrackColor = Cy.Orange, checkedThumbColor = Cy.Bg, uncheckedTrackColor = Cy.Panel2)
                )
            }
            if (!EqController.available) {
                Text("> Startet sobald ein Titel abgespielt wird.", style = monoDim)
            } else {
                val colors = SliderDefaults.colors(
                    thumbColor = Cy.Orange, activeTrackColor = Cy.Orange, inactiveTrackColor = Cy.Panel2
                )
                EqController.levels.forEachIndexed { i, lvl ->
                    val hz = EqController.freqsHz[i]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz", Modifier.width(56.dp), style = monoDim)
                        Slider(
                            lvl.toFloat(), { EqController.setBand(i, it.toInt()) },
                            valueRange = EqController.minLevel.toFloat()..EqController.maxLevel.toFloat(),
                            colors = colors, modifier = Modifier.weight(1f)
                        )
                        Text("${lvl / 100}dB", Modifier.width(44.dp), style = monoDim)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("BASS", Modifier.width(56.dp), style = monoDim)
                    Slider(
                        EqController.bassStrength.toFloat(), { EqController.setBass(it.toInt()) },
                        valueRange = 0f..1000f, colors = colors, modifier = Modifier.weight(1f)
                    )
                    Text("${EqController.bassStrength / 10}%", Modifier.width(44.dp), style = monoDim)
                }
                CyberButton("RESET", Modifier.fillMaxWidth(), Cy.Orange) { EqController.reset() }
            }
        }
    }
}
