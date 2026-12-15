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

    LaunchedEffect(vm.pendingOpen, vm.current) {
        if (vm.pendingOpen && vm.current != null) { showNow = true; vm.pendingOpen = false }
    }
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(landscape, vm.current != null) { if (landscape && vm.current != null) showNow = true }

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
