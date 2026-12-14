package com.cyberplayer.audio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Tab(val label: String, val icon: ImageVector) {
    LIB("BIBLIOTHEK", Icons.Default.LibraryMusic),
    PL("PLAYLISTS", Icons.Default.PlaylistPlay),
    Q("QUEUE", Icons.AutoMirrored.Filled.QueueMusic),
    SYS("SYSTEM", Icons.Default.Tune),
}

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
    LaunchedEffect(msg) { if (msg != null) { delay(2200); if (vm.message == msg) vm.message = null } }

    addTarget?.let { AddToPlaylistDialog(vm, it) { addTarget = null } }

    CyberBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.LIB -> LibraryScreen(vm, { addTarget = it }, requestPerm)
                    Tab.PL -> PlaylistsScreen(vm) { addTarget = it }
                    Tab.Q -> QueueScreen(vm)
                    Tab.SYS -> SettingsScreen(vm, requestMic)
                }
                if (msg != null) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(12.dp).background(Cy.Panel2, CutSmall)
                        .border(1.dp, Cy.Green.copy(alpha = 0.6f), CutSmall)) {
                        Text(msg, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = TextStyle(color = Cy.Green, fontFamily = Mono, fontSize = 14.sp))
                    }
                }
            }
            if (vm.current != null) MiniPlayer(vm) { showNow = true }
            BottomNav(tab) { tab = it }
        }
        AnimatedVisibility(showNow && vm.current != null, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            BackHandler { showNow = false }
            NowPlayingScreen(
                vm, onClose = { showNow = false }, onAdd = { addTarget = it },
                onQueue = { showNow = false; tab = Tab.Q }, requestMic = requestMic
            )
        }
    }
}

@Composable
private fun BottomNav(tab: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Cy.Panel).drawBehind {
            drawRect(Cy.Cyan.copy(alpha = 0.25f), size = Size(size.width, 1.dp.toPx()))
        }.navigationBarsPadding()
    ) {
        Tab.entries.forEach { t ->
            val sel = t == tab
            Column(
                Modifier.weight(1f).clickable { onSelect(t) }.padding(top = 8.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(t.icon, null, tint = if (sel) Cy.Cyan else Cy.Dim, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(2.dp))
                NeonText(t.label, if (sel) Cy.Cyan else Cy.Dim, 9.sp, glow = sel, letterSpacing = 0.8.sp)
            }
        }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val t = vm.current ?: return
    val progress = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            .background(Cy.Panel2, CutSmall).border(1.dp, Cy.Green.copy(alpha = 0.35f), CutSmall)
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(t, 42.dp, accent = Cy.Green, corner = 4.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 15.sp))
                Text(t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 12.sp))
            }
            IconBtn(Icons.Default.SkipPrevious, Cy.Text) { vm.previous() }
            IconBtn(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, Cy.Green, 46.dp) { vm.togglePlay() }
            IconBtn(Icons.Default.SkipNext, Cy.Text) { vm.next() }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Cy.Line)) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(Cy.Green))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NowPlayingScreen(vm: PlayerViewModel, onClose: () -> Unit, onAdd: (Track) -> Unit, onQueue: () -> Unit, requestMic: () -> Unit) {
    val t = vm.current ?: return
    val ctx = LocalContext.current.applicationContext
    val accent by produceState(Cy.Cyan, t.uri) {
        value = withContext(Dispatchers.IO) { ArtLoader.load(ctx, t)?.let { dominantColor(it) } } ?: Cy.Cyan
    }
    var vizStyle by rememberSaveable { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(false) }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }, containerColor = Cy.Panel, shape = CutCard) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionLabel("TEMPO", Cy.Green)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s -> Chip("${s}x", vm.speed == s, Cy.Green) { vm.changeSpeed(s) } }
                }
                SectionLabel("SLEEP-TIMER", Cy.Magenta)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 45, 60).forEach { m -> Chip(if (m == 0) "AUS" else "$m", false, Cy.Magenta) { vm.setSleepTimer(m) } }
                }
                Text(
                    if (vm.sleepRemainingMs > 0) "Stoppt in ${formatTime(vm.sleepRemainingMs)}" else "Timer inaktiv (Minuten)",
                    style = TextStyle(color = if (vm.sleepRemainingMs > 0) Cy.Magenta else Cy.Dim, fontFamily = Mono, fontSize = 13.sp)
                )
                SectionLabel("AKTIONEN", Cy.Cyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("ZU PLAYLIST") { sheet = false; onAdd(t) }
                    PillButton("QUEUE", color = Cy.Cyan) { sheet = false; onQueue() }
                }
            }
        }
    }

    CyberBackground(Modifier.background(Cy.Bg), glow = accent) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Default.KeyboardArrowDown, Cy.Text, 44.dp, onClick = onClose)
                Spacer(Modifier.weight(1f))
                NeonText("JETZT LÄUFT", accent, 11.sp, letterSpacing = 3.sp)
                Spacer(Modifier.weight(1f))
                IconBtn(Icons.Default.MoreHoriz, Cy.Text, 44.dp) { sheet = true }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val s = minOf(maxWidth, maxHeight, 340.dp)
                Box(Modifier.size(s).background(accent.copy(alpha = 0.10f), CutCard))
                ArtImage(t, s - 12.dp, accent = accent, corner = 10.dp)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = Cy.Text, fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 19.sp))
                    Text(t.artist + if (t.album.isNotBlank()) " · ${t.album}" else "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = accent, fontFamily = Mono, fontSize = 15.sp))
                }
                val fav = t.uri in vm.favorites
                IconBtn(if (fav) Icons.Default.Star else Icons.Default.StarBorder, if (fav) Cy.Orange else Cy.Dim, 44.dp) { vm.toggleFavorite(t.uri) }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(72.dp).clickable { vizStyle = (vizStyle + 1) % 2 }) {
                SpectrumView(vm.isPlaying, vizStyle, accent, Modifier.fillMaxSize())
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GraphicEq, null, tint = Cy.Dim, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    "SPEKTRUM ${SpectrumEngine.sourceName} · 48 Bänder · Tippen = Stil",
                    style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 10.sp)
                )
                Spacer(Modifier.weight(1f))
                if (!SpectrumEngine.micGranted) Text(
                    "LIVE aktivieren", Modifier.clickable(onClick = requestMic),
                    style = TextStyle(color = Cy.Green, fontFamily = Mono, fontSize = 11.sp)
                )
            }
            Spacer(Modifier.height(6.dp))

            var drag by remember { mutableStateOf<Float?>(null) }
            val dur = vm.durationMs.coerceAtLeast(1L).toFloat()
            val pos = (drag ?: vm.positionMs.toFloat()).coerceIn(0f, dur)
            Slider(
                pos, { drag = it },
                onValueChangeFinished = { drag?.let { vm.seekTo(it.toLong()) }; drag = null },
                valueRange = 0f..dur,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Cy.Panel2)
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(pos.toLong()), style = TextStyle(color = accent, fontFamily = Mono, fontSize = 13.sp))
                Spacer(Modifier.weight(1f))
                Text(formatTime(vm.durationMs), style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 13.sp))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Default.Shuffle, if (vm.shuffle) Cy.Magenta else Cy.Dim, 48.dp) { vm.toggleShuffle() }
                IconBtn(Icons.Default.SkipPrevious, Cy.Text, 56.dp) { vm.previous() }
                Box(
                    Modifier.size(72.dp).background(accent, CircleShape).clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Cy.Bg, modifier = Modifier.size(42.dp))
                }
                IconBtn(Icons.Default.SkipNext, Cy.Text, 56.dp) { vm.next() }
                IconBtn(
                    if (vm.repeat == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    if (vm.repeat == Player.REPEAT_MODE_OFF) Cy.Dim else Cy.Orange, 48.dp
                ) { vm.cycleRepeat() }
            }
        }
    }
}
