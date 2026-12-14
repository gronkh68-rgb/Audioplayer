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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

@Composable
fun ArtImage(track: Track?, size: Dp, modifier: Modifier = Modifier, edge: Color = Dk.Cyan, bordered: Boolean = true, cut: Boolean = true) {
    val ctx = LocalContext.current.applicationContext
    val bmp by produceState(initialValue = track?.let { ArtLoader.cached(it.uri) }, track?.uri) {
        value = if (track == null) null else withContext(Dispatchers.IO) { ArtLoader.load(ctx, track) }
    }
    val shape = if (cut) CutArt else RectangleShape
    Box(
        modifier.size(size).clip(shape).background(Dk.PanelRaised)
            .let { if (bordered) it.border(1.dp, edge.copy(alpha = 0.6f), shape) else it },
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Canvas(Modifier.fillMaxSize()) {
            // generated placeholder: grid + equaliser glyph
            val step = this.size.width / 6
            for (i in 1..5) {
                drawLine(Dk.Cyan.copy(alpha = 0.10f), Offset(i * step, 0f), Offset(i * step, this.size.height), 1f)
                drawLine(Dk.Cyan.copy(alpha = 0.10f), Offset(0f, i * step), Offset(this.size.width, i * step), 1f)
            }
            val hs = listOf(0.35f, 0.6f, 0.45f, 0.75f)
            val bw = this.size.width * 0.09f
            hs.forEachIndexed { i, h ->
                val x = this.size.width * 0.28f + i * bw * 1.6f
                drawRect(if (i % 2 == 0) Dk.Cyan.copy(alpha = 0.8f) else Dk.Yellow.copy(alpha = 0.8f), Offset(x, this.size.height * (0.72f - h * 0.5f)), Size(bw, this.size.height * h * 0.5f))
            }
        }
    }
}

@Composable
fun Mosaic(tracks: List<Track>, size: Dp, edge: Color = Dk.Cyan) {
    val distinct = tracks.distinctBy { if (it.albumId > 0) it.albumId else it.uri }.take(4)
    if (distinct.size < 4) {
        ArtImage(distinct.firstOrNull(), size, edge = edge)
    } else {
        val half = size / 2
        Column(Modifier.size(size).clip(CutArt).border(1.dp, edge.copy(alpha = 0.6f), CutArt)) {
            Row { ArtImage(distinct[0], half, bordered = false, cut = false); ArtImage(distinct[1], half, bordered = false, cut = false) }
            Row { ArtImage(distinct[2], half, bordered = false, cut = false); ArtImage(distinct[3], half, bordered = false, cut = false) }
        }
    }
}

@Composable
fun PlayingIndicator(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "pi")
    val reduce = LocalReduceMotion.current
    val a = tr.animateFloat(0.2f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b = tr.animateFloat(1f, 0.25f, infiniteRepeatable(tween(410, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c = tr.animateFloat(0.4f, 0.9f, infiniteRepeatable(tween(630, easing = LinearEasing), RepeatMode.Reverse), label = "c")
    Canvas(modifier.size(14.dp)) {
        val w = size.width / 5
        listOf(a.value, b.value, c.value).forEachIndexed { i, v ->
            val h = size.height * (if (active && !reduce) v else 0.55f)
            drawRect(color, Offset(i * 2 * w, size.height - h), Size(w, h))
        }
    }
}

@Composable
fun DkInput(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier.background(Dk.Field).border(1.dp, if (focused) Dk.Cyan else Dk.LineStrong)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) DkText(hint, Dk.Dim, 14.sp)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(color = Dk.Text, fontSize = 15.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Dk.Cyan),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
        )
    }
}

/** dk-modal: eight accent corner marks around a black panel. */
@Composable
fun DkDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit = {},
    dismiss: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val acc = accent
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dk.Bg,
        shape = RectangleShape,
        modifier = Modifier.border(1.dp, Dk.Cyan.copy(alpha = 0.45f)).drawBehind {
            val l = 18.dp.toPx(); val t = 2.dp.toPx()
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawRect(acc, Offset(if (dx > 0) x else x - l, if (dy > 0) y else y), Size(l, t))
                drawRect(acc, Offset(if (dx > 0) x else x - t, if (dy > 0) y else y - l), Size(t, l))
            }
            corner(0f, 0f, 1f, 1f); corner(size.width, 0f, -1f, 1f)
            drawRect(acc, Offset(0f, size.height - t), Size(l, t)); drawRect(acc, Offset(0f, size.height - l), Size(t, l))
            drawRect(acc, Offset(size.width - l, size.height - t), Size(l, t)); drawRect(acc, Offset(size.width - t, size.height - l), Size(t, l))
        },
        title = { Heading(title, Dk.Text, 16.sp) },
        text = content,
        confirmButton = confirm,
        dismissButton = dismiss,
    )
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    DkDialog(
        title, onDismiss,
        confirm = { DkButton("OK", kind = Kind.Main) { if (text.isNotBlank()) onOk(text) } },
        dismiss = { DkButton("ABBRUCH", onClick = onDismiss) },
    ) { DkInput(text, { text = it }, "Name") }
}

@Composable
fun ConfirmDialog(title: String, body: String, onDismiss: () -> Unit, onOk: () -> Unit) {
    DkDialog(
        title, onDismiss,
        confirm = { DkButton("BESTÄTIGEN", kind = Kind.Warn, onClick = onOk) },
        dismiss = { DkButton("ABBRUCH", onClick = onDismiss) },
    ) { Text(body, style = TextStyle(color = Dk.Text, fontFamily = Mono, fontSize = 14.sp)) }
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
    DkDialog(
        "ZU PLAYLIST", onDismiss,
        dismiss = { DkButton("SCHLIESSEN", onClick = onDismiss) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DkText(track.title, Dk.Dim, 13.sp)
            DkButton("+ NEUE PLAYLIST", Modifier.fillMaxWidth(), Kind.Main) { creating = true }
            vm.playlists.forEach { p -> DkButton(p.name, Modifier.fillMaxWidth()) { vm.addToPlaylist(p.id, track); onDismiss() } }
        }
    }
}

/** dk-toast: "// EINGEHENDE MELDUNG" header, accent left edge, typed text. */
@Composable
fun DkToast(message: String, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    var shown by remember(message) { mutableStateOf(if (reduce) message.length else 0) }
    LaunchedEffect(message) {
        if (!reduce) while (shown < message.length) { kotlinx.coroutines.delay(18); shown++ }
    }
    Column(
        modifier.background(Color(0xF0061218), CutToast).leftEdge(accent).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)
    ) {
        DkText("// EINGEHENDE MELDUNG", Dk.Cyan, 9.sp, tracking = 2.4.sp)
        Spacer(Modifier.height(3.dp))
        DkText(message.take(shown) + if (shown < message.length) "█" else "", Dk.Text, 14.sp)
    }
}

@Composable
fun DkAlertBar(text: String) {
    val reduce = LocalReduceMotion.current
    val a by rememberInfiniteTransition(label = "al").animateFloat(0.75f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "a")
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val stripe = 14.dp.toPx()
            drawRect(Color(0xFF8A0F2A))
            var x = -size.height
            while (x < size.width) {
                val p = Path().apply { moveTo(x, size.height); lineTo(x + size.height, 0f); lineTo(x + size.height + stripe, 0f); lineTo(x + stripe, size.height); close() }
                drawPath(p, Dk.Red); x += stripe * 2
            }
        }.padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) { DkText(text, Color.White, 12.sp, Orbitron, FontWeight.Black, tracking = 3.sp, modifier = if (reduce) Modifier else Modifier.alpha(a)) }
}

/** Skewed segment seek bar: tap or drag. */
@Composable
fun SegSeek(fraction: Float, onSeek: (Float) -> Unit, onSeekEnd: () -> Unit, modifier: Modifier = Modifier) {
    var width by remember { mutableStateOf(1) }
    Box(
        modifier.onSizeChanged { width = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { onSeek((it.x / width).coerceIn(0f, 1f)); onSeekEnd() } }
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = onSeekEnd, onDragCancel = onSeekEnd) { change, _ ->
                    change.consume(); onSeek((change.position.x / width).coerceIn(0f, 1f))
                }
            }.padding(vertical = 10.dp)
    ) { SegBar(fraction, Modifier.fillMaxWidth(), segments = 40) }
}

@Composable
fun SlantBlock(text: String, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.TextUnit = 12.sp, onClick: (() -> Unit)? = null) {
    Box(
        modifier.background(accent, SlantShape(8.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(start = 8.dp, end = 16.dp, top = 3.dp, bottom = 3.dp)
    ) { DkText(text, Dk.OnAccent, size, Rajdhani, FontWeight.ExtraBold, tracking = 1.4.sp, upper = true) }
}

/** Real FFT spectrum. style 0 = bars with peak caps, style 1 = mirrored curve. */
@Composable
fun SpectrumView(playing: Boolean, style: Int, modifier: Modifier = Modifier) {
    val acc = accent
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
        val grad = Brush.verticalGradient(listOf(acc, Dk.Cyan), startY = 0f, endY = h)
        if (style == 0) {
            val gap = 2.5.dp.toPx()
            val w = (size.width - gap * (n - 1)) / n
            for (i in 0 until n) {
                val bh = max(2.dp.toPx(), disp[i] * h)
                val x = i * (w + gap)
                drawRect(Dk.Cyan.copy(alpha = 0.16f), Offset(x - 2f, h - bh - 2f), Size(w + 4f, bh + 4f))
                drawRect(grad, Offset(x, h - bh), Size(w, bh))
                val py = h - max(bh, peak[i] * h) - 4.dp.toPx()
                drawRect(Color.White.copy(alpha = 0.9f), Offset(x, py.coerceAtLeast(0f)), Size(w, 2.dp.toPx()))
            }
        } else {
            val mid = h / 2
            val step = size.width / (n - 1)
            fun curve(sign: Float, path: Path) {
                for (i in 0 until n) {
                    val x = i * step
                    val y = mid - sign * (2f + disp[i] * (mid - 2f))
                    if (i == 0) path.moveTo(x, y)
                    else {
                        val px = (i - 1) * step
                        val py = mid - sign * (2f + disp[i - 1] * (mid - 2f))
                        path.quadraticTo(px, py, (px + x) / 2, (py + y) / 2)
                    }
                }
            }
            val top = Path(); curve(1f, top)
            val bot = Path(); curve(-1f, bot)
            val fill = Path().apply {
                curve(1f, this)
                for (i in n - 1 downTo 0) lineTo(i * step, mid + (2f + disp[i] * (mid - 2f)))
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(Dk.Cyan.copy(alpha = 0.45f), acc.copy(alpha = 0.18f), Dk.Cyan.copy(alpha = 0.45f))))
            drawPath(top, Dk.Cyan, style = Stroke(2.dp.toPx()))
            drawPath(bot, acc, style = Stroke(1.5.dp.toPx()))
        }
    }
}
