package com.cyberplayer.audio

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tokens of the "DEUKRO Cyber" design system (theme "cyber"; "alarm" swaps the accent). */
object Dk {
    val Bg = Color(0xFF05060B)
    val Panel = Color(0xFF0B0D14)
    val PanelRaised = Color(0xFF10131C)
    val Field = Color(0xFF0B0E16)
    val Line = Color(0xFF2A2D12)
    val LineStrong = Color(0xFF3A3D18)
    val Yellow = Color(0xFFFCEE09)
    val Cyan = Color(0xFF00F0FF)
    val Green = Color(0xFF2DFFB3)
    val Red = Color(0xFFFF2A55)
    val Violet = Color(0xFFC06BFF)
    val Text = Color(0xFFE8F9FF)
    val Dim = Color(0xFF7A8A96)
    val OnAccent = Color(0xFF000000)
}

/** Current accent: yellow normally, red while a problem is open. */
val LocalAccent = compositionLocalOf { Dk.Yellow }
val LocalReduceMotion = compositionLocalOf { false }
val accent: Color @Composable get() = LocalAccent.current

val Orbitron = FontFamily(
    Font(R.font.orbitron_regular, FontWeight.Normal),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_black, FontWeight.Black),
)
val Rajdhani = FontFamily(Font(R.font.rajdhani_bold, FontWeight.Bold), Font(R.font.rajdhani_bold, FontWeight.ExtraBold))
val Mono = FontFamily(Font(R.font.share_tech_mono, FontWeight.Normal))

val CutButton = CutCornerShape(topStart = 7.dp, topEnd = 0.dp, bottomEnd = 7.dp, bottomStart = 0.dp)
val CutCard = CutCornerShape(topStart = 0.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 12.dp)
val CutToast = CutCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 10.dp, bottomStart = 0.dp)
val CutArt = CutCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 8.dp, bottomStart = 0.dp)

/** Parallelogram used by the logo block and the "today" tab (right edge slanted). */
class SlantShape(private val slant: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { slant.toPx() }
        return Outline.Generic(Path().apply {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - s, size.height); lineTo(0f, size.height); close()
        })
    }
}

@Composable
fun CyberTheme(alarm: Boolean = false, reduceMotion: Boolean = false, content: @Composable () -> Unit) {
    val acc = if (alarm) Dk.Red else Dk.Yellow
    val scheme = darkColorScheme(
        primary = acc, onPrimary = Dk.OnAccent, secondary = Dk.Cyan, tertiary = Dk.Green,
        background = Dk.Bg, onBackground = Dk.Text, surface = Dk.Panel, onSurface = Dk.Text,
        surfaceVariant = Dk.PanelRaised, onSurfaceVariant = Dk.Dim, error = Dk.Red,
    )
    val base = Typography()
    val typo = Typography(
        bodyLarge = base.bodyLarge.copy(fontFamily = Mono), bodyMedium = base.bodyMedium.copy(fontFamily = Mono),
        bodySmall = base.bodySmall.copy(fontFamily = Mono), labelLarge = base.labelLarge.copy(fontFamily = Rajdhani),
        labelMedium = base.labelMedium.copy(fontFamily = Rajdhani), labelSmall = base.labelSmall.copy(fontFamily = Rajdhani),
        titleLarge = base.titleLarge.copy(fontFamily = Rajdhani), titleMedium = base.titleMedium.copy(fontFamily = Rajdhani),
        titleSmall = base.titleSmall.copy(fontFamily = Rajdhani),
    )
    CompositionLocalProvider(LocalAccent provides acc, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}

fun Modifier.bottomHairline(color: Color = Dk.Line, startInset: Dp = 0.dp): Modifier = drawBehind {
    drawLine(color, Offset(startInset.toPx(), size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
}

fun Modifier.leftEdge(color: Color, width: Dp = 4.dp): Modifier =
    drawBehind { drawRect(color, size = Size(width.toPx(), size.height)) }

/** bg with faint cyan glow top-left, red glow bottom-right, 3px scanlines and a vignette. */
@Composable
fun DkPage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    Box(modifier.fillMaxSize().background(Dk.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Dk.Cyan.copy(alpha = 0.10f), Color.Transparent), Offset(size.width * 0.2f, -size.height * 0.05f), size.width * 1.1f))
            drawRect(Brush.radialGradient(listOf(Dk.Red.copy(alpha = 0.12f), Color.Transparent), Offset(size.width, size.height * 1.05f), size.width * 1.0f))
            if (!reduce) {
                val step = 3.dp.toPx()
                var y = 0f
                val c = Color.White.copy(alpha = 0.022f)
                while (y < size.height) { drawLine(c, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            }
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), Offset(size.width / 2, size.height / 2), size.height * 0.85f))
        }
        content()
    }
}

@Composable
fun DkText(
    text: String,
    color: Color = Dk.Text,
    size: TextUnit = 13.sp,
    family: FontFamily = Mono,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    tracking: TextUnit = TextUnit.Unspecified,
    glow: Boolean = false,
    upper: Boolean = false,
) {
    Text(
        if (upper) text.uppercase() else text, modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = color, fontSize = size, fontFamily = family, fontWeight = weight, letterSpacing = tracking,
            shadow = if (glow) Shadow(color.copy(alpha = 0.7f), blurRadius = 14f) else null
        )
    )
}

/** UI label: Rajdhani, uppercase, tracked. */
@Composable
fun Label(text: String, color: Color = Dk.Text, size: TextUnit = 11.sp, modifier: Modifier = Modifier, glow: Boolean = false) =
    DkText(text, color, size, Rajdhani, FontWeight.Bold, modifier, tracking = (size.value * 0.1f).sp, glow = glow, upper = true)

@Composable
fun Heading(text: String, color: Color = Dk.Text, size: TextUnit = 15.sp, modifier: Modifier = Modifier, maxLines: Int = 1) =
    DkText(text, color, size, Rajdhani, FontWeight.ExtraBold, modifier, maxLines, (size.value * 0.12f).sp, upper = true)

/** "// TITLE" column title: cyan, accent slashes, hairline underneath. */
@Composable
fun ColTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp).bottomHairline(Dk.Cyan.copy(alpha = 0.35f)).padding(bottom = 4.dp)) {
        DkText("// ", accent, 12.sp, Rajdhani, FontWeight.ExtraBold, tracking = 1.4.sp)
        Label(text, Dk.Cyan, 12.sp)
    }
}

enum class Kind { Default, Main, Ok, Warn }

@Composable
fun DkButton(label: String, modifier: Modifier = Modifier, kind: Kind = Kind.Default, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val acc = accent
    val (bg, fg, bd) = when (kind) {
        Kind.Main -> Triple(acc, Dk.OnAccent, acc)
        Kind.Ok -> Triple(Dk.Green, Color(0xFF00110A), Dk.Green)
        Kind.Warn -> Triple(Dk.Field, Dk.Red, Dk.Red)
        else -> Triple(Dk.Field, Dk.Text, Dk.LineStrong)
    }
    Box(
        modifier.scale(if (pressed) 0.97f else 1f)
            .background(bg, CutButton).border(1.dp, bd, CutButton)
            .clickable(src, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) { Label(label, if (enabled) fg else fg.copy(alpha = 0.4f), 12.sp) }
}

@Composable
fun DkCard(
    modifier: Modifier = Modifier,
    edge: Color = accent,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .background(Brush.linearGradient(listOf(Dk.PanelRaised, Dk.Panel)), CutCard)
            .border(1.dp, Dk.Line, CutCard)
            .leftEdge(edge)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) { Box(Modifier.padding(start = 4.dp)) { content() } }
}

@Composable
fun DkChip(label: String, selected: Boolean = false, color: Color = accent, onClick: (() -> Unit)? = null) {
    val c = if (selected) color else Dk.Dim
    Box(
        Modifier.background(if (selected) color.copy(alpha = 0.10f) else Color.Transparent)
            .border(1.dp, if (selected) color else Dk.LineStrong)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) { DkText(label, c, 13.sp) }
}

/** Skewed segment bar (dk-segs). */
@Composable
fun SegBar(fraction: Float, modifier: Modifier = Modifier, segments: Int = 24, color: Color = accent) {
    Canvas(modifier.height(12.dp)) {
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (segments - 1)) / segments
        val skew = 3.dp.toPx()
        val on = (fraction.coerceIn(0f, 1f) * segments).toInt()
        for (i in 0 until segments) {
            val x = i * (w + gap)
            val p = Path().apply {
                moveTo(x + skew, 0f); lineTo(x + w + skew, 0f); lineTo(x + w, size.height); lineTo(x, size.height); close()
            }
            if (i < on) {
                drawPath(p, color.copy(alpha = 0.25f), style = androidx.compose.ui.graphics.drawscope.Stroke(5f))
                drawPath(p, color)
            } else {
                drawPath(p, Dk.PanelRaised)
                drawPath(p, Dk.Line, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
            }
        }
    }
}

object Prefs {
    fun reduceMotion(ctx: Context) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("reduce", false)
    fun setReduceMotion(ctx: Context, v: Boolean) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("reduce", v).apply()
    fun vizStyle(ctx: Context) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getInt("viz_style", 0)
    fun setVizStyle(ctx: Context, v: Int) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putInt("viz_style", v).apply()
    fun vizForArt(ctx: Context) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("viz_art", false)
    fun setVizForArt(ctx: Context, v: Boolean) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("viz_art", v).apply()
}
