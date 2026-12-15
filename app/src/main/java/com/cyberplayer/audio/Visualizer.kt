package com.cyberplayer.audio

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

val VIZ_STYLES = listOf("RADIAL", "BALKEN", "WELLE")

/** Smoothed display values of the real spectrum, advanced once per frame. */
class SpectrumState {
    val n = SpectrumEngine.BANDS
    val disp = FloatArray(n)
    val peak = FloatArray(n)
    var tick by mutableLongStateOf(0L)
    var time = 0f
    var bass = 0f
}

@Composable
fun rememberSpectrumState(playing: Boolean): SpectrumState {
    val st = remember { SpectrumState() }
    LaunchedEffect(playing) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                SpectrumEngine.tick(playing)
                var energy = 0f
                for (i in 0 until st.n) {
                    val t = SpectrumEngine.levels[i]
                    st.disp[i] = if (t > st.disp[i]) st.disp[i] + (t - st.disp[i]) * 0.75f else max(t, st.disp[i] - dt * 1.9f)
                    st.peak[i] = if (st.disp[i] >= st.peak[i]) st.disp[i] else max(0f, st.peak[i] - dt * 0.55f)
                    energy += st.disp[i] + st.peak[i]
                }
                st.time += dt
                var b = 0f
                for (i in 0 until 6) b += st.disp[i]
                st.bass = b / 6f
                if (playing || energy > 0.01f) st.tick = now
            }
        }
    }
    return st
}

/** Bars growing from the bottom; [heightFrac] limits how much of the area they may use. */
fun DrawScope.vizBars(st: SpectrumState, acc: Color, heightFrac: Float = 1f) {
    val n = st.n
    val h = size.height * heightFrac
    val grad = Brush.verticalGradient(listOf(acc, Dk.Cyan), startY = size.height - h, endY = size.height)
    val gap = 2.5.dp.toPx()
    val w = (size.width - gap * (n - 1)) / n
    for (i in 0 until n) {
        val bh = max(2.dp.toPx(), st.disp[i] * h)
        val x = i * (w + gap)
        drawRect(Dk.Cyan.copy(alpha = 0.16f), Offset(x - 2f, size.height - bh - 2f), Size(w + 4f, bh + 4f))
        drawRect(grad, Offset(x, size.height - bh), Size(w, bh))
        val py = size.height - max(bh, st.peak[i] * h) - 4.dp.toPx()
        drawRect(Color.White.copy(alpha = 0.9f), Offset(x, py.coerceAtLeast(0f)), Size(w, 2.dp.toPx()))
    }
}

/** Smooth mirrored curve around the horizontal centre line. */
fun DrawScope.vizCurve(st: SpectrumState, acc: Color) {
    val n = st.n
    val mid = size.height / 2
    val step = size.width / (n - 1)
    fun curve(sign: Float, path: Path) {
        for (i in 0 until n) {
            val x = i * step
            val y = mid - sign * (2f + st.disp[i] * (mid - 2f))
            if (i == 0) path.moveTo(x, y)
            else {
                val px = (i - 1) * step
                val py = mid - sign * (2f + st.disp[i - 1] * (mid - 2f))
                path.quadraticTo(px, py, (px + x) / 2, (py + y) / 2)
            }
        }
    }
    val top = Path().also { curve(1f, it) }
    val bot = Path().also { curve(-1f, it) }
    val fill = Path().apply {
        curve(1f, this)
        for (i in n - 1 downTo 0) lineTo(i * step, mid + (2f + st.disp[i] * (mid - 2f)))
        close()
    }
    drawPath(fill, Brush.verticalGradient(listOf(Dk.Cyan.copy(alpha = 0.45f), acc.copy(alpha = 0.18f), Dk.Cyan.copy(alpha = 0.45f))))
    drawPath(top, Dk.Cyan, style = Stroke(2.dp.toPx()))
    drawPath(bot, acc, style = Stroke(1.5.dp.toPx()))
}

/** 96 bars around a circle (bass at the top, mirrored left/right), pulsing halo and rings. */
fun DrawScope.vizRadial(st: SpectrumState, acc: Color, cx: Float, cy: Float, r0: Float, len: Float) {
    val bars = 96
    val rot = st.time * 5f
    val center = Offset(cx, cy)
    drawCircle(
        Brush.radialGradient(listOf(acc.copy(alpha = 0.10f + 0.28f * st.bass), Color.Transparent), center, r0 + len),
        radius = r0 + len, center = center
    )
    drawCircle(Dk.Cyan.copy(alpha = 0.55f), radius = r0 - 4.dp.toPx(), center = center, style = Stroke(1.5.dp.toPx()))
    drawCircle(Dk.Violet.copy(alpha = 0.30f + 0.4f * st.bass), radius = (r0 - 11.dp.toPx()) * (1f + st.bass * 0.05f), center = center, style = Stroke(1.dp.toPx()))
    for (i in 0 until bars) {
        val band = if (i < bars / 2) i else bars - 1 - i
        val lv = st.disp[band]
        val a = ((-90.0 + i * 360.0 / bars + rot) * PI / 180.0).toFloat()
        val c = cos(a); val s = sin(a)
        val l = 3.dp.toPx() + lv * len
        val p0 = Offset(cx + c * r0, cy + s * r0)
        val p1 = Offset(cx + c * (r0 + l), cy + s * (r0 + l))
        val col = lerp(Dk.Cyan, acc, lv.coerceIn(0f, 1f))
        drawLine(col.copy(alpha = 0.22f), p0, p1, strokeWidth = 7.dp.toPx())
        drawLine(col, p0, p1, strokeWidth = 3.dp.toPx())
        val pl = 3.dp.toPx() + st.peak[band] * len + 6.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.9f), 1.4.dp.toPx(), Offset(cx + c * (r0 + pl), cy + s * (r0 + pl)))
    }
}

/** Small bar/curve strip used under the cover while the big visualizer is off. */
@Composable
fun SpectrumView(playing: Boolean, style: Int, modifier: Modifier = Modifier) {
    val acc = accent
    val st = rememberSpectrumState(playing)
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") st.tick
        if (style == 1) vizBars(st, acc) else vizCurve(st, acc)
    }
}

/** Visualizer drawn on top of the cover (or the generated placeholder cover). */
@Composable
fun VizOverlay(st: SpectrumState, style: Int, modifier: Modifier = Modifier) {
    val acc = accent
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") st.tick
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.55f))))
        val m = size.minDimension
        when (style) {
            0 -> vizRadial(st, acc, size.width / 2, size.height / 2, m * 0.16f, m * 0.30f)
            1 -> vizBars(st, acc, 0.62f)
            else -> vizCurve(st, acc)
        }
    }
}

/** Full-screen visualizer for the landscape display; the cover sits in the centre ring. */
@Composable
fun VizFullScreen(st: SpectrumState, style: Int, centerY: Float, r0Frac: Float, modifier: Modifier = Modifier) {
    val acc = accent
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") st.tick
        val m = size.minDimension
        drawRect(Brush.radialGradient(listOf(acc.copy(alpha = 0.05f + 0.16f * st.bass), Color.Transparent), Offset(size.width / 2, size.height * centerY), size.width * 0.6f))
        when (style) {
            0 -> vizRadial(st, acc, size.width / 2, size.height * centerY, m * r0Frac, m * 0.20f)
            1 -> vizBars(st, acc, 0.72f)
            else -> vizCurve(st, acc)
        }
    }
}
