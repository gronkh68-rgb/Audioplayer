package com.cyberplayer.audio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

@Composable
fun ArtImage(
    track: Track?, size: Dp, modifier: Modifier = Modifier, accent: Color = Cy.Cyan,
    corner: Dp = 6.dp, bordered: Boolean = true,
) {
    val ctx = LocalContext.current.applicationContext
    val bmp by produceState(initialValue = track?.let { ArtLoader.cached(it.uri) }, track?.uri) {
        value = if (track == null) null else withContext(Dispatchers.IO) { ArtLoader.load(ctx, track) }
    }
    val shape = RoundedCornerShape(corner)
    Box(
        modifier.size(size).clip(shape).background(Cy.Panel2)
            .let { if (bordered) it.border(1.dp, accent.copy(alpha = 0.35f), shape) else it },
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(listOf(accent.copy(alpha = 0.22f), Cy.Magenta.copy(alpha = 0.14f))))
            }
            Icon(Icons.Default.MusicNote, null, tint = accent.copy(alpha = 0.9f), modifier = Modifier.size(size * 0.45f))
        }
    }
}

/** 2x2 cover mosaic from up to four distinct tracks. */
@Composable
fun Mosaic(tracks: List<Track>, size: Dp, accent: Color = Cy.Cyan, corner: Dp = 8.dp) {
    val distinct = tracks.distinctBy { if (it.albumId > 0) it.albumId else it.uri }.take(4)
    if (distinct.size < 4) {
        ArtImage(distinct.firstOrNull(), size, accent = accent, corner = corner)
    } else {
        val half = size / 2
        Column(Modifier.size(size).clip(RoundedCornerShape(corner)).border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(corner))) {
            Row { ArtImage(distinct[0], half, corner = 0.dp, bordered = false); ArtImage(distinct[1], half, corner = 0.dp, bordered = false) }
            Row { ArtImage(distinct[2], half, corner = 0.dp, bordered = false); ArtImage(distinct[3], half, corner = 0.dp, bordered = false) }
        }
    }
}

@Composable
fun PlayingIndicator(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "pi")
    val a = tr.animateFloat(0.2f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b = tr.animateFloat(1f, 0.25f, infiniteRepeatable(tween(410, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c = tr.animateFloat(0.4f, 0.9f, infiniteRepeatable(tween(630, easing = LinearEasing), RepeatMode.Reverse), label = "c")
    Canvas(modifier.size(14.dp)) {
        val w = size.width / 5
        listOf(a.value, b.value, c.value).forEachIndexed { i, v ->
            val h = size.height * (if (active) v else 0.3f)
            drawRect(color, Offset(i * 2 * w, size.height - h), Size(w, h))
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    Row(
        modifier.background(Cy.Panel, CutSmall).border(1.dp, Cy.Cyan.copy(alpha = 0.35f), CutSmall)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, null, tint = Cy.Cyan, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, style = TextStyle(color = Cy.Dim, fontSize = 14.sp, fontFamily = Mono))
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = Cy.Text, fontSize = 15.sp, fontFamily = Mono),
                cursorBrush = SolidColor(Cy.Cyan), modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) Icon(Icons.Default.Close, null, tint = Cy.Dim, modifier = Modifier.size(18.dp).clickable { onChange("") })
    }
}

@Composable
fun CyberTextField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    Box(modifier.background(Cy.Panel2, CutSmall).border(1.dp, Cy.Cyan.copy(alpha = 0.4f), CutSmall).padding(12.dp)) {
        if (value.isEmpty()) Text(hint, style = TextStyle(color = Cy.Dim, fontSize = 14.sp, fontFamily = Mono))
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(color = Cy.Text, fontSize = 15.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Cy.Cyan), modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Cy.Panel, shape = CutCard,
        title = { NeonText(title, Cy.Cyan, 15.sp) },
        text = { CyberTextField(text, { text = it }, "Name") },
        confirmButton = { PillButton("OK", color = Cy.Green, filled = true) { if (text.isNotBlank()) onOk(text) } },
        dismissButton = { PillButton("ABBRUCH", color = Cy.Dim, onClick = onDismiss) },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, onDismiss: () -> Unit, onOk: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Cy.Panel, shape = CutCard,
        title = { NeonText(title, Cy.Orange, 15.sp) },
        text = { Text(body, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 14.sp)) },
        confirmButton = { PillButton("BESTÄTIGEN", color = Cy.Orange, filled = true, onClick = onOk) },
        dismissButton = { PillButton("ABBRUCH", color = Cy.Dim, onClick = onDismiss) },
    )
}

@Composable
fun AddToPlaylistDialog(vm: PlayerViewModel, track: Track, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NameDialog("NEUE PLAYLIST", "", { creating = false }) {
            vm.createPlaylist(it, track); vm.message = "Playlist erstellt"; onDismiss()
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Cy.Panel, shape = CutCard,
        title = { NeonText("ZU PLAYLIST", Cy.Cyan, 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track.title, maxLines = 1, style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 13.sp))
                PillButton("NEUE PLAYLIST", Modifier.fillMaxWidth(), color = Cy.Green, filled = true) { creating = true }
                vm.playlists.forEach { p ->
                    PillButton(p.name.uppercase(), Modifier.fillMaxWidth()) { vm.addToPlaylist(p.id, track); onDismiss() }
                }
            }
        },
        confirmButton = {},
        dismissButton = { PillButton("SCHLIESSEN", color = Cy.Dim, onClick = onDismiss) },
    )
}

@Composable
fun SectionLabel(text: String, color: Color = Cy.Cyan, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        NeonText(text, color, 10.sp, glow = false, letterSpacing = 2.sp)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(color.copy(alpha = 0.22f)))
    }
}

/** Average of the more saturated pixels of the cover, brightened for use on a dark UI. */
fun dominantColor(b: android.graphics.Bitmap): Color {
    val s = android.graphics.Bitmap.createScaledBitmap(b, 16, 16, true)
    var r = 0.0; var g = 0.0; var bl = 0.0; var wSum = 0.0
    val hsv = FloatArray(3)
    for (x in 0 until 16) for (y in 0 until 16) {
        val p = s.getPixel(x, y)
        android.graphics.Color.colorToHSV(p, hsv)
        val w = (hsv[1] * hsv[2]).toDouble() + 0.02
        r += android.graphics.Color.red(p) * w; g += android.graphics.Color.green(p) * w; bl += android.graphics.Color.blue(p) * w
        wSum += w
    }
    val out = floatArrayOf(0f, 0f, 0f)
    android.graphics.Color.colorToHSV(android.graphics.Color.rgb((r / wSum).toInt(), (g / wSum).toInt(), (bl / wSum).toInt()), out)
    out[1] = max(out[1], 0.55f); out[2] = max(out[2], 0.85f)
    return Color(android.graphics.Color.HSVToColor(out))
}

/** Real FFT spectrum. style 0 = bars with peak caps, style 1 = mirrored curve. */
@Composable
fun SpectrumView(playing: Boolean, style: Int, accent: Color, modifier: Modifier = Modifier) {
    val n = SpectrumEngine.BANDS
    val disp = remember { FloatArray(n) }
    val peak = remember { FloatArray(n) }
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playing) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                SpectrumEngine.tick(playing)
                var energy = 0f
                for (i in 0 until n) {
                    val t = SpectrumEngine.levels[i]
                    disp[i] = if (t > disp[i]) disp[i] + (t - disp[i]) * 0.75f else max(t, disp[i] - dt * 1.9f)
                    peak[i] = if (disp[i] >= peak[i]) disp[i] else max(0f, peak[i] - dt * 0.55f)
                    energy += disp[i] + peak[i]
                }
                if (playing || energy > 0.01f) tick = now
            }
        }
    }
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") tick
        val h = size.height
        val grad = Brush.verticalGradient(listOf(Cy.Magenta, accent), startY = 0f, endY = h)
        if (style == 0) {
            val gap = 2.5.dp.toPx()
            val w = (size.width - gap * (n - 1)) / n
            for (i in 0 until n) {
                val bh = max(2.dp.toPx(), disp[i] * h)
                val x = i * (w + gap)
                drawRoundRect(accent.copy(alpha = 0.18f), Offset(x - 2f, h - bh - 2f), Size(w + 4f, bh + 4f), CornerRadius(3f))
                drawRoundRect(grad, Offset(x, h - bh), Size(w, bh), CornerRadius(2f))
                val py = h - max(bh, peak[i] * h) - 4.dp.toPx()
                drawRect(Color.White.copy(alpha = 0.85f), Offset(x, py.coerceAtLeast(0f)), Size(w, 2.dp.toPx()))
            }
        } else {
            val mid = h / 2
            val step = size.width / (n - 1)
            fun curve(sign: Float, path: Path, startFresh: Boolean) {
                for (i in 0 until n) {
                    val x = i * step
                    val y = mid - sign * (2f + disp[i] * (mid - 2f))
                    if (i == 0) { if (startFresh) path.moveTo(x, y) else path.lineTo(x, y) }
                    else {
                        val px = (i - 1) * step
                        val py = mid - sign * (2f + disp[i - 1] * (mid - 2f))
                        path.quadraticTo(px, py, (px + x) / 2, (py + y) / 2)
                    }
                }
            }
            val top = Path(); curve(1f, top, true)
            val bot = Path(); curve(-1f, bot, true)
            val fill = Path().apply {
                curve(1f, this, true)
                for (i in n - 1 downTo 0) lineTo(i * step, mid + (2f + disp[i] * (mid - 2f)))
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.55f), Cy.Magenta.copy(alpha = 0.25f), accent.copy(alpha = 0.55f))))
            drawPath(top, accent, style = Stroke(2.dp.toPx()))
            drawPath(bot, Cy.Magenta, style = Stroke(1.5.dp.toPx()))
        }
    }
}
