package com.cyberplayer.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun SeekSection(vm: PlayerViewModel) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = vm.durationMs.coerceAtLeast(1L)
    val frac = drag ?: (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f)
    SegSeek(frac, { drag = it }, { drag?.let { vm.seekTo((it * dur).toLong()) }; drag = null }, Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DkText(formatTime((frac * dur).toLong()), accent, 16.sp, Orbitron, FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        DkText(formatTime(vm.durationMs), Dk.Dim, 14.sp, Orbitron)
    }
}

@Composable
private fun Transport(vm: PlayerViewModel) {
    val acc = accent
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        DkChip("SHUFFLE", vm.shuffle, Dk.Violet) { vm.toggleShuffle() }
        GlyphButton(Glyph.Prev, Dk.Text, 56.dp) { vm.previous() }
        Box(Modifier.size(width = 76.dp, height = 56.dp).background(acc, CutButton).clickable { vm.togglePlay() }, contentAlignment = Alignment.Center) {
            GlyphButton(if (vm.isPlaying) Glyph.Pause else Glyph.Play, Dk.OnAccent, 56.dp) { vm.togglePlay() }
        }
        GlyphButton(Glyph.Next, Dk.Text, 56.dp) { vm.next() }
        DkChip(
            when (vm.repeat) { Player.REPEAT_MODE_ONE -> "REPEAT 1"; Player.REPEAT_MODE_ALL -> "REPEAT ALL"; else -> "REPEAT" },
            vm.repeat != Player.REPEAT_MODE_OFF, acc
        ) { vm.cycleRepeat() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(vm: PlayerViewModel, onClose: () -> Unit, onAdd: (Track) -> Unit, onQueue: () -> Unit, requestMic: () -> Unit) {
    val t = vm.current ?: return
    val ctx = LocalContext.current.applicationContext
    val view = LocalView.current
    DisposableEffect(vm.isPlaying) { view.keepScreenOn = vm.isPlaying; onDispose { view.keepScreenOn = false } }

    var vizStyle by rememberSaveable { mutableIntStateOf(Prefs.vizStyle(ctx)) }
    var vizForArt by rememberSaveable { mutableStateOf(Prefs.vizForArt(ctx)) }
    var sheet by remember { mutableStateOf(false) }
    val hasArt by produceState<Boolean?>(ArtLoader.cached(t.uri)?.let { true }, t.uri) {
        value = withContext(Dispatchers.IO) { ArtLoader.load(ctx, t) != null }
    }
    // no cover -> visualizer by default; with cover it can be switched on
    val vizOn = hasArt == false || (hasArt == true && vizForArt)
    val st = rememberSpectrumState(vm.isPlaying)
    val cycle = { vizStyle = (vizStyle + 1) % VIZ_STYLES.size; Prefs.setVizStyle(ctx, vizStyle) }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }, containerColor = Dk.Panel, shape = RectangleShape) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ColTitle("TEMPO")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s -> DkChip("${s}x", vm.speed == s, Dk.Green) { vm.changeSpeed(s) } }
                }
                ColTitle("SLEEP-TIMER (MIN)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 45, 60).forEach { m -> DkChip(if (m == 0) "AUS" else "$m", false, Dk.Violet) { vm.setSleepTimer(m) } }
                }
                DkText(if (vm.sleepRemainingMs > 0) "Stoppt in ${formatTime(vm.sleepRemainingMs)}" else "Timer inaktiv", if (vm.sleepRemainingMs > 0) Dk.Violet else Dk.Dim, 13.sp)
                ColTitle("VISUALIZER")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VIZ_STYLES.forEachIndexed { i, n -> DkChip(n, vizStyle == i, Dk.Cyan) { vizStyle = i; Prefs.setVizStyle(ctx, i) } }
                }
                ColTitle("AKTIONEN")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DkButton("ZU PLAYLIST") { sheet = false; onAdd(t) }
                    DkButton("QUEUE ÖFFNEN") { sheet = false; onQueue() }
                }
            }
        }
    }

    DkPage(Modifier.background(Dk.Bg)) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                // ---- sideways: full-screen visualizer, cover in the centre ring
                val m = minOf(maxWidth, maxHeight)
                val artSize = m * 0.27f * 2f * 0.80f
                VizFullScreen(st, vizStyle, 0.45f, 0.27f, Modifier.fillMaxSize())
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = maxHeight * 0.45f - artSize / 2).clickable(onClick = cycle)
                ) { ArtImage(t, artSize, edge = Dk.Cyan) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        DkText("// JETZT LÄUFT · ${VIZ_STYLES[vizStyle]}", Dk.Cyan, 10.sp, tracking = 2.sp)
                        Heading(t.title, Dk.Text, 20.sp)
                        DkText(t.artist, Dk.Cyan, 14.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DkButton("OPTIONEN") { sheet = true }
                        DkButton("ZURÜCK", onClick = onClose)
                    }
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
                    SeekSection(vm)
                    Transport(vm)
                }
            } else {
                // ---- portrait
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DkButton("ZURÜCK", onClick = onClose)
                        Spacer(Modifier.weight(1f))
                        DkText("// JETZT LÄUFT", Dk.Cyan, 11.sp, tracking = 2.4.sp)
                        Spacer(Modifier.weight(1f))
                        DkButton("OPTIONEN") { sheet = true }
                    }
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val s = minOf(maxWidth, maxHeight, 340.dp)
                        Box(Modifier.size(s).background(Dk.Cyan.copy(alpha = 0.07f), CutArt).border(1.dp, Dk.Cyan.copy(alpha = 0.25f), CutArt))
                        Box(Modifier.size(s - 14.dp).clickable(enabled = vizOn, onClick = cycle)) {
                            ArtImage(t, s - 14.dp, edge = Dk.Cyan)
                            if (vizOn) VizOverlay(st, vizStyle, Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.fillMaxWidth()) {
                        Heading(t.title, Dk.Text, 21.sp, Modifier.fillMaxWidth())
                        DkText(t.artist + if (t.album.isNotBlank()) " · ${t.album}" else "", Dk.Cyan, 15.sp, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(8.dp))
                    if (!vizOn) {
                        Box(Modifier.fillMaxWidth().height(60.dp).clickable { vizStyle = if (vizStyle == 1) 2 else 1; Prefs.setVizStyle(ctx, vizStyle) }) {
                            SpectrumView(vm.isPlaying, if (vizStyle == 1) 1 else 2, Modifier.fillMaxSize())
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasArt == true) DkChip("VISUALIZER", vizForArt, Dk.Cyan) { vizForArt = !vizForArt; Prefs.setVizForArt(ctx, vizForArt) }
                        if (vizOn) DkChip(VIZ_STYLES[vizStyle], false, Dk.Cyan, cycle)
                        Spacer(Modifier.weight(1f))
                        DkText("SPEKTRUM ${SpectrumEngine.sourceName}", Dk.Dim, 9.sp, tracking = 1.sp)
                        if (!SpectrumEngine.micGranted) DkText("LIVE", Dk.Green, 11.sp, tracking = 1.sp, modifier = Modifier.clickable(onClick = requestMic).padding(4.dp))
                    }
                    SeekSection(vm)
                    Spacer(Modifier.height(6.dp))
                    Transport(vm)
                    Spacer(Modifier.height(8.dp))
                    val fav = t.uri in vm.favorites
                    Row(Modifier.padding(bottom = 10.dp)) { DkChip(if (fav) "★ FAVORIT" else "FAVORIT", fav, accent) { vm.toggleFavorite(t.uri) } }
                }
            }
        }
    }
}
