package com.cyberplayer.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Glyph { Play, Pause, Next, Prev }

/** Transport glyphs drawn as angular shapes (the design system uses no icon set). */
@Composable
fun GlyphButton(glyph: Glyph, tint: Color, size: Dp = 44.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(size).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 0.46f)) {
            val w = this.size.width; val h = this.size.height
            fun tri(x0: Float, x1: Float) = Path().apply {
                moveTo(x0, 0f); lineTo(x1, h / 2); lineTo(x0, h); close()
            }
            when (glyph) {
                Glyph.Play -> drawPath(tri(w * 0.12f, w), tint)
                Glyph.Pause -> {
                    drawRect(tint, Offset(w * 0.12f, 0f), Size(w * 0.27f, h))
                    drawRect(tint, Offset(w * 0.61f, 0f), Size(w * 0.27f, h))
                }
                Glyph.Next -> {
                    val p = Path().apply { moveTo(0f, 0f); lineTo(w * 0.78f, h / 2); lineTo(0f, h); close() }
                    drawPath(p, tint); drawRect(tint, Offset(w * 0.84f, 0f), Size(w * 0.16f, h))
                }
                Glyph.Prev -> {
                    val p = Path().apply { moveTo(w, 0f); lineTo(w * 0.22f, h / 2); lineTo(w, h); close() }
                    drawPath(p, tint); drawRect(tint, Offset(0f, 0f), Size(w * 0.16f, h))
                }
            }
        }
    }
}
