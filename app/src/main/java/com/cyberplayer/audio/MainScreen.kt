package com.cyberplayer.audio

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = res[audioPerm] == true || ContextCompat.checkSelfPermission(ctx, audioPerm) == android.content.pm.PackageManager.PERMISSION_GRANTED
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
    LaunchedEffect(Unit) { requestPerm() }

    // transient message ("toast") handling
    val msg = vm.message
    LaunchedEffect(msg) { if (msg != null) { delay(2200); if (vm.message == msg) vm.message = null } }

    addTarget?.let { AddToPlaylistDialog(vm, it) { addTarget = null } }

    CyberBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Header(vm)
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.LIB -> LibraryScreen(vm, { addTarget = it }, requestPerm)
                    Tab.PL -> PlaylistsScreen(vm) { addTarget = it }
                    Tab.Q -> QueueScreen(vm)
                    Tab.SYS -> SystemScreen(vm)
                }
                if (msg != null) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
                        CyberCard(accent = Cy.Green) {
                            Text("> $msg", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = TextStyle(color = Cy.Green, fontFamily = Mono, fontSize = 13.sp))
                        }
                    }
                }
            }
            if (vm.current != null) MiniPlayer(vm) { showNow = true }
            BottomNav(tab) { tab = it }
        }
        AnimatedVisibility(
            showNow && vm.current != null,
            enter = slideInVertically { it }, exit = slideOutVertically { it }
        ) {
            BackHandler { showNow = false }
            NowPlayingScreen(vm, onClose = { showNow = false }, onAdd = { addTarget = it }, onQueue = { showNow = false; tab = Tab.Q })
        }
    }
}

@Composable
private fun Header(vm: PlayerViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        NeonText("CYBER", Cy.Cyan, 20.sp, weight = androidx.compose.ui.text.font.FontWeight.Black)
        NeonText("//", Cy.Magenta, 20.sp, weight = androidx.compose.ui.text.font.FontWeight.Black)
        NeonText("PLAYER", Cy.Green, 20.sp, weight = androidx.compose.ui.text.font.FontWeight.Black)
        Spacer(Modifier.weight(1f))
        val (txt, col) = when {
            vm.isPlaying -> "● PLAYING" to Cy.Green
            vm.current != null -> "❚❚ PAUSED" to Cy.Orange
            else -> "○ IDLE" to Cy.Dim
        }
        NeonText(txt, col, 11.sp, Mono, glow = vm.isPlaying)
    }
}

@Composable
private fun BottomNav(tab: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Cy.Panel).drawBehind {
            drawRect(Cy.Cyan.copy(alpha = 0.35f), size = Size(size.width, 1.dp.toPx()))
        }.navigationBarsPadding()
    ) {
        Tab.entries.forEach { t ->
            val sel = t == tab
            Box(
                Modifier.weight(1f).clickable { onSelect(t) }.padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                NeonText(t.label, if (sel) Cy.Cyan else Cy.Dim, 10.sp, glow = sel)
                if (sel) Box(
                    Modifier.align(Alignment.TopCenter).width(28.dp).height(2.dp).background(Cy.Cyan)
                        .padding(0.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val t = vm.current ?: return
    val progress = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    CyberCard(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), Cy.Green, onOpen) {
        Column {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtImage(t, 42.dp, accent = Cy.Green)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    NeonText(t.title, Cy.Text, 13.sp, glow = false)
                    Text(t.artist, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 12.sp))
                }
                IconBtn(Icons.Default.SkipPrevious, Cy.Cyan) { vm.previous() }
                IconBtn(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, Cy.Green, 40.dp) { vm.togglePlay() }
                IconBtn(Icons.Default.SkipNext, Cy.Cyan) { vm.next() }
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(Cy.Panel2)) {
                Box(Modifier.fillMaxWidth(progress).height(2.dp).background(Cy.Green))
            }
        }
    }
}

@Composable
fun IconBtn(icon: ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp = 36.dp, onClick: () -> Unit) {
    Box(Modifier.size(size).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.7f))
    }
}

@Composable
private fun NowPlayingScreen(vm: PlayerViewModel, onClose: () -> Unit, onAdd: (Track) -> Unit, onQueue: () -> Unit) {
    val t = vm.current ?: return
    CyberBackground(Modifier.background(Cy.Bg)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Default.KeyboardArrowDown, Cy.Cyan, 44.dp, onClose)
                Spacer(Modifier.weight(1f))
                NeonText("NOW PLAYING", Cy.Cyan, 12.sp, letterSpacing = 3.sp)
                Spacer(Modifier.weight(1f))
                IconBtn(Icons.Default.PlaylistAdd, Cy.Cyan, 44.dp) { onAdd(t) }
                IconBtn(Icons.Default.QueueMusic, Cy.Cyan, 44.dp, onQueue)
            }
            Spacer(Modifier.height(10.dp))
            BoxWithArt(t)
            Spacer(Modifier.height(16.dp))
            NeonText(t.title, Cy.Text, 20.sp, glow = true, modifier = Modifier.fillMaxWidth())
            Text(t.artist, maxLines = 1, style = TextStyle(color = Cy.Cyan, fontFamily = Mono, fontSize = 15.sp), modifier = Modifier.fillMaxWidth())
            if (t.album.isNotBlank()) Text(t.album, maxLines = 1, style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 13.sp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            SpectrumBars(vm.isPlaying, Modifier.fillMaxWidth().height(48.dp))
            Spacer(Modifier.height(8.dp))

            var drag by remember { mutableStateOf<Float?>(null) }
            val dur = vm.durationMs.coerceAtLeast(1L).toFloat()
            val pos = (drag ?: vm.positionMs.toFloat()).coerceIn(0f, dur)
            Slider(
                pos, { drag = it },
                onValueChangeFinished = { drag?.let { vm.seekTo(it.toLong()) }; drag = null },
                valueRange = 0f..dur,
                colors = SliderDefaults.colors(thumbColor = Cy.Green, activeTrackColor = Cy.Green, inactiveTrackColor = Cy.Panel2)
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(pos.toLong()), style = TextStyle(color = Cy.Green, fontFamily = Mono, fontSize = 13.sp))
                Spacer(Modifier.weight(1f))
                Text(formatTime(vm.durationMs), style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 13.sp))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Default.Shuffle, if (vm.shuffle) Cy.Magenta else Cy.Dim, 44.dp) { vm.toggleShuffle() }
                IconBtn(Icons.Default.SkipPrevious, Cy.Cyan, 52.dp) { vm.previous() }
                Box(
                    Modifier.size(72.dp).background(Cy.Green.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape)
                        .clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (vm.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Cy.Green, modifier = Modifier.size(44.dp))
                }
                IconBtn(Icons.Default.SkipNext, Cy.Cyan, 52.dp) { vm.next() }
                IconBtn(
                    if (vm.repeat == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    if (vm.repeat == Player.REPEAT_MODE_OFF) Cy.Dim else Cy.Orange, 44.dp
                ) { vm.cycleRepeat() }
            }
            Spacer(Modifier.height(10.dp))
            val fav = t.uri in vm.favorites
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { vm.toggleFavorite(t.uri) }.padding(8.dp)) {
                Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, null, tint = if (fav) Cy.Orange else Cy.Dim)
                Spacer(Modifier.width(6.dp))
                NeonText(if (fav) "FAVORIT" else "ALS FAVORIT", if (fav) Cy.Orange else Cy.Dim, 11.sp, Mono, glow = false)
            }
        }
    }
}

@Composable
private fun BoxWithArt(t: Track) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val s = minOf(maxWidth, 300.dp)
        ArtImage(t, s, accent = Cy.Cyan)
    }
}
