package com.cyberplayer.audio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import kotlinx.coroutines.delay

private enum class Tab(val label: String) { LIB("BIBLIOTHEK"), PL("PLAYLISTS"), Q("QUEUE"), SYS("SYSTEM") }

@Composable
fun MainScreen(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.LIB) }
    var showNow by rememberSaveable { mutableStateOf(false) }
    var addTarget by remember { mutableStateOf<Track?>(null) }

    val audioPerm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val ok = ContextCompat.checkSelfPermission(ctx, audioPerm) == PackageManager.PERMISSION_GRANTED
        vm.hasAudioPermission = ok
        vm.permissionChecked = true
        if (ok) vm.scan()
    }
    val requestPerm = {
        val perms = buildList {
            add(audioPerm)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
        permLauncher.launch(perms)
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        SpectrumEngine.refreshPermission(ctx.applicationContext)
    }
    val requestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    LaunchedEffect(Unit) {
        SpectrumEngine.refreshPermission(ctx.applicationContext)
        requestPerm()
    }

    val msg = vm.message
    LaunchedEffect(msg) { if (msg != null) { delay(2600); if (vm.message == msg) vm.message = null } }
    addTarget?.let { AddToPlaylistDialog(vm, it) { addTarget = null } }

    val alarm = vm.permissionChecked && !vm.hasAudioPermission && vm.allTracks.isEmpty()

    DkPage {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (alarm) DkAlertBar("// ACHTUNG · KEIN ZUGRIFF AUF MEDIEN")
            Header(vm)
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.LIB -> LibraryScreen(vm, { addTarget = it }, requestPerm)
                    Tab.PL -> PlaylistsScreen(vm) { addTarget = it }
                    Tab.Q -> QueueScreen(vm)
                    Tab.SYS -> SettingsScreen(vm, requestMic)
                }
                if (msg != null) DkToast(msg, Modifier.align(Alignment.BottomStart).padding(12.dp))
            }
            if (vm.current != null) MiniPlayer(vm) { showNow = true }
            BottomNav(tab) { tab = it }
        }
        AnimatedVisibility(showNow && vm.current != null, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            BackHandler { showNow = false }
            NowPlayingScreen(vm, onClose = { showNow = false }, onAdd = { addTarget = it }, onQueue = { showNow = false; tab = Tab.Q }, requestMic = requestMic)
        }
    }
}

/** dk-head: slanted accent logo block, accent underline with dashed segment bar. */
@Composable
private fun Header(vm: PlayerViewModel) {
    val reduce = LocalReduceMotion.current
    val acc = accent
    val flick by rememberInfiniteTransition(label = "flick").animateFloat(
        1f, 1f, infiniteRepeatable(keyframes {
            durationMillis = 7000
            1f at 0; 1f at 6500; 0.55f at 6650; 1f at 6750; 0.7f at 6900; 1f at 7000
        }, RepeatMode.Restart), label = "f"
    )
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Dk.Panel, Dk.PanelRaised)))
                .padding(end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.alpha(if (reduce) 1f else flick).background(acc, SlantShape(14.dp)).padding(start = 18.dp, end = 30.dp, top = 6.dp, bottom = 6.dp)) {
                DkText("CYBER//PLAYER", Dk.OnAccent, 15.sp, Orbitron, FontWeight.Black, tracking = 1.8.sp)
            }
            Spacer(Modifier.weight(1f))
            val (txt, col) = when {
                vm.isPlaying -> "PLAYING" to Dk.Green
                vm.current != null -> "PAUSIERT" to acc
                else -> "IDLE" to Dk.Dim
            }
            DkText("// ", Dk.Cyan, 11.sp, tracking = 2.sp)
            DkText(txt, col, 11.sp, tracking = 2.sp, glow = vm.isPlaying)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(acc))
        Box(Modifier.fillMaxWidth().height(6.dp).drawBehind {
            var x = 0f
            val end = size.width * 0.38f
            while (x < end) { drawRect(acc, Offset(x, 0f), Size(14.dp.toPx(), 4.dp.toPx())); x += 20.dp.toPx() }
        })
    }
}

@Composable
private fun BottomNav(tab: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Dk.Panel).drawBehind { drawRect(Dk.Cyan.copy(alpha = 0.25f), size = Size(size.width, 1.dp.toPx())) }
            .navigationBarsPadding().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        Tab.entries.forEach { t ->
            Box(Modifier.clickable { onSelect(t) }.padding(horizontal = 4.dp, vertical = 2.dp)) {
                if (t == tab) SlantBlock(t.label, size = 11.sp) else Box(Modifier.padding(start = 8.dp, end = 16.dp, top = 3.dp, bottom = 3.dp)) { Label(t.label, Dk.Dim, 11.sp) }
            }
        }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val t = vm.current ?: return
    val progress = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    DkCard(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), if (vm.isPlaying) Dk.Green else accent, onOpen) {
        Column {
            Row(Modifier.padding(start = 8.dp, end = 2.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtImage(t, 42.dp, edge = accent)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    DkText(t.title, Dk.Text, 15.sp)
                    DkText(t.artist, Dk.Dim, 12.sp)
                }
                GlyphButton(Glyph.Prev, Dk.Text, 44.dp) { vm.previous() }
                GlyphButton(if (vm.isPlaying) Glyph.Pause else Glyph.Play, accent, 48.dp) { vm.togglePlay() }
                GlyphButton(Glyph.Next, Dk.Text, 44.dp) { vm.next() }
            }
            SegBar(progress, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), segments = 36, color = if (vm.isPlaying) Dk.Green else accent)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NowPlayingScreen(vm: PlayerViewModel, onClose: () -> Unit, onAdd: (Track) -> Unit, onQueue: () -> Unit, requestMic: () -> Unit) {
    val t = vm.current ?: return
    val acc = accent
    var vizStyle by rememberSaveable { mutableStateOf(0) }
    var sheet by remember { mutableStateOf(false) }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }, containerColor = Dk.Panel, shape = androidx.compose.ui.graphics.RectangleShape) {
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
                ColTitle("AKTIONEN")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DkButton("ZU PLAYLIST") { sheet = false; onAdd(t) }
                    DkButton("QUEUE ÖFFNEN") { sheet = false; onQueue() }
                }
            }
        }
    }

    DkPage(Modifier.background(Dk.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
                ArtImage(t, s - 14.dp, edge = Dk.Cyan)
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth()) {
                Heading(t.title, Dk.Text, 21.sp, Modifier.fillMaxWidth())
                DkText(t.artist + if (t.album.isNotBlank()) " · ${t.album}" else "", Dk.Cyan, 15.sp, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(72.dp).clickable { vizStyle = (vizStyle + 1) % 2 }) { SpectrumView(vm.isPlaying, vizStyle, Modifier.fillMaxSize()) }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                DkText("SPEKTRUM · ${SpectrumEngine.sourceName} · 48 BÄNDER · TIPPEN = STIL", Dk.Dim, 9.sp, tracking = 1.sp)
                Spacer(Modifier.weight(1f))
                if (!SpectrumEngine.micGranted) DkText("LIVE AKTIVIEREN", Dk.Green, 10.sp, tracking = 1.sp, modifier = Modifier.clickable(onClick = requestMic).padding(4.dp))
            }

            var drag by remember { mutableStateOf<Float?>(null) }
            val dur = vm.durationMs.coerceAtLeast(1L)
            val frac = drag ?: (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f)
            SegSeek(frac, { drag = it }, { drag?.let { vm.seekTo((it * dur).toLong()) }; drag = null }, Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DkText(formatTime((frac * dur).toLong()), acc, 16.sp, Orbitron, FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                DkText(formatTime(vm.durationMs), Dk.Dim, 14.sp, Orbitron)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                DkChip("SHUFFLE", vm.shuffle, Dk.Violet) { vm.toggleShuffle() }
                GlyphButton(Glyph.Prev, Dk.Text, 56.dp) { vm.previous() }
                Box(
                    Modifier.size(width = 76.dp, height = 56.dp).background(acc, CutButton).clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) { GlyphButton(if (vm.isPlaying) Glyph.Pause else Glyph.Play, Dk.OnAccent, 56.dp) { vm.togglePlay() } }
                GlyphButton(Glyph.Next, Dk.Text, 56.dp) { vm.next() }
                DkChip(
                    when (vm.repeat) { Player.REPEAT_MODE_ONE -> "REPEAT 1"; Player.REPEAT_MODE_ALL -> "REPEAT ALL"; else -> "REPEAT" },
                    vm.repeat != Player.REPEAT_MODE_OFF, acc
                ) { vm.cycleRepeat() }
            }
            Spacer(Modifier.height(10.dp))
            val fav = t.uri in vm.favorites
            Row(Modifier.padding(bottom = 12.dp)) { DkChip(if (fav) "★ FAVORIT" else "FAVORIT", fav, acc) { vm.toggleFavorite(t.uri) } }
        }
    }
}
