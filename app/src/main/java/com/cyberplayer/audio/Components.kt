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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun ArtImage(track: Track?, size: Dp, modifier: Modifier = Modifier, accent: Color = Cy.Cyan) {
    val ctx = LocalContext.current.applicationContext
    val bmp by produceState(initialValue = track?.let { ArtLoader.cached(it.uri) }, track?.uri) {
        value = if (track == null) null else withContext(Dispatchers.IO) { ArtLoader.load(ctx, track) }
    }
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier.size(size).clip(shape).background(Cy.Panel2).border(1.dp, accent.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(listOf(accent.copy(alpha = 0.18f), Cy.Magenta.copy(alpha = 0.12f))))
            }
            Icon(Icons.Default.MusicNote, null, tint = accent, modifier = Modifier.size(size * 0.5f))
        }
    }
}

@Composable
fun SpectrumBars(active: Boolean, modifier: Modifier = Modifier, bars: Int = 36) {
    val tr = rememberInfiniteTransition(label = "spec")
    val t = tr.animateFloat(
        0f, 6283f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing), RepeatMode.Restart), label = "t"
    )
    Canvas(modifier) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (bars - 1)) / bars
        val tv = t.value
        for (i in 0 until bars) {
            val a = sin(tv * (1.3f + (i % 5) * 0.41f) + i * 0.9f) * 0.5f + 0.5f
            val b = abs(sin(tv * 0.8f + i * 0.35f))
            val level = if (active) (0.12f + 0.88f * a * (0.45f + 0.55f * b)) else 0.06f
            val h = size.height * level
            val col = when {
                level > 0.8f -> Cy.Orange
                level > 0.5f -> Cy.Green
                else -> Cy.Cyan
            }
            drawRect(col.copy(alpha = if (active) 0.9f else 0.35f), Offset(i * (w + gap), size.height - h), Size(w, h))
        }
    }
}

@Composable
fun CyberTextField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, singleLine: Boolean = true) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier.background(Cy.Panel, shape).border(1.dp, Cy.Cyan.copy(alpha = 0.4f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) Text(hint, style = TextStyle(color = Cy.Dim, fontSize = 14.sp, fontFamily = Mono))
        BasicTextField(
            value, onChange, singleLine = singleLine,
            textStyle = TextStyle(color = Cy.Text, fontSize = 14.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Cy.Cyan),
            keyboardOptions = KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cy.Panel,
        title = { NeonText(title, Cy.Cyan, 15.sp) },
        text = { CyberTextField(text, { text = it }, "Name") },
        confirmButton = { CyberButton("OK", color = Cy.Green, onClick = { if (text.isNotBlank()) onOk(text) }) },
        dismissButton = { CyberButton("ABBRUCH", color = Cy.Dim, onClick = onDismiss) },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, onDismiss: () -> Unit, onOk: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Cy.Panel,
        title = { NeonText(title, Cy.Orange, 15.sp) },
        text = { Text(body, style = TextStyle(color = Cy.Text, fontFamily = Mono, fontSize = 14.sp)) },
        confirmButton = { CyberButton("BESTÄTIGEN", color = Cy.Orange, onClick = onOk) },
        dismissButton = { CyberButton("ABBRUCH", color = Cy.Dim, onClick = onDismiss) },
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
        onDismissRequest = onDismiss,
        containerColor = Cy.Panel,
        title = { NeonText("ZU PLAYLIST", Cy.Cyan, 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(track.title, maxLines = 1, style = TextStyle(color = Cy.Dim, fontFamily = Mono, fontSize = 12.sp))
                CyberButton("+ NEUE PLAYLIST", Modifier.fillMaxWidth(), Cy.Green) { creating = true }
                vm.playlists.forEach { p ->
                    CyberButton(p.name.uppercase(), Modifier.fillMaxWidth(), Cy.Cyan) {
                        vm.addToPlaylist(p.id, track); onDismiss()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { CyberButton("SCHLIESSEN", color = Cy.Dim, onClick = onDismiss) },
    )
}

@Composable
fun SectionLabel(text: String, color: Color = Cy.Cyan, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NeonText("// $text", color, 11.sp, Mono, glow = false, letterSpacing = 2.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(1.dp).background(color.copy(alpha = 0.25f)))
    }
}

@Composable
fun ClickText(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clickable(onClick = onClick).padding(6.dp)) { NeonText(text, color, 12.sp, Mono, glow = false) }
}
