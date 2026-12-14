package com.cyberplayer.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text

object Cy {
    val Bg = Color(0xFF080C12)
    val Panel = Color(0xFF0C131C)
    val Panel2 = Color(0xFF121C29)
    val Line = Color(0xFF16222F)
    val Cyan = Color(0xFF00CFFF)
    val Green = Color(0xFF39FF14)
    val Orange = Color(0xFFFF8C00)
    val Magenta = Color(0xFFFF2BD6)
    val Red = Color(0xFFFF3B5C)
    val Text = Color(0xFFD6EEF8)
    val Dim = Color(0xFF6B8799)
}

val Orbitron = FontFamily(
    Font(R.font.orbitron_regular, FontWeight.Normal),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_black, FontWeight.Black),
)
val Mono = FontFamily(Font(R.font.share_tech_mono, FontWeight.Normal))

val CutSmall = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
val CutCard = CutCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 16.dp, bottomStart = 0.dp)

@Composable
fun CyberTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Cy.Cyan, onPrimary = Cy.Bg,
        secondary = Cy.Green, onSecondary = Cy.Bg,
        tertiary = Cy.Orange,
        background = Cy.Bg, onBackground = Cy.Text,
        surface = Cy.Panel, onSurface = Cy.Text,
        surfaceVariant = Cy.Panel2, onSurfaceVariant = Cy.Dim,
        error = Cy.Red,
    )
    val base = Typography()
    val typo = Typography(
        bodyLarge = base.bodyLarge.copy(fontFamily = Mono),
        bodyMedium = base.bodyMedium.copy(fontFamily = Mono),
        bodySmall = base.bodySmall.copy(fontFamily = Mono),
        labelLarge = base.labelLarge.copy(fontFamily = Mono),
        labelMedium = base.labelMedium.copy(fontFamily = Mono),
        labelSmall = base.labelSmall.copy(fontFamily = Mono),
        titleLarge = base.titleLarge.copy(fontFamily = Orbitron),
        titleMedium = base.titleMedium.copy(fontFamily = Orbitron),
        titleSmall = base.titleSmall.copy(fontFamily = Orbitron),
    )
    MaterialTheme(colorScheme = scheme, typography = typo, content = content)
}

fun Modifier.topBorder(color: Color, width: Dp = 2.dp): Modifier =
    drawBehind { drawRect(color, size = Size(size.width, width.toPx())) }

fun Modifier.bottomHairline(color: Color = Cy.Line, startInset: Dp = 0.dp): Modifier = drawBehind {
    drawLine(color, Offset(startInset.toPx(), size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
}

@Composable
fun CyberBackground(modifier: Modifier = Modifier, glow: Color = Cy.Cyan, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().background(Cy.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 40.dp.toPx()
            val line = Cy.Cyan.copy(alpha = 0.035f)
            var x = 0f
            while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f
            while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            drawRect(Brush.radialGradient(listOf(glow.copy(alpha = 0.16f), Color.Transparent), Offset(size.width * 0.9f, -40f), size.width * 1.0f))
            drawRect(Brush.radialGradient(listOf(Cy.Magenta.copy(alpha = 0.08f), Color.Transparent), Offset(0f, size.height), size.width * 0.9f))
        }
        content()
    }
}

@Composable
fun NeonText(
    text: String,
    color: Color = Cy.Cyan,
    size: TextUnit = 14.sp,
    family: FontFamily = Orbitron,
    weight: FontWeight = FontWeight.Bold,
    glow: Boolean = true,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) {
    Text(
        text, modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = color, fontSize = size, fontFamily = family, fontWeight = weight, letterSpacing = letterSpacing,
            shadow = if (glow) Shadow(color.copy(alpha = 0.7f), blurRadius = 12f) else null
        )
    )
}

/** Card with a coloured top border and a cut corner. */
@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    accent: Color = Cy.Cyan,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .background(Cy.Panel.copy(alpha = 0.94f), CutCard)
            .border(1.dp, accent.copy(alpha = 0.16f), CutCard)
            .topBorder(accent)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) { content() }
}

@Composable
fun PillButton(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = Cy.Cyan,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val fg = if (filled) Cy.Bg else color
    Row(
        modifier
            .background(if (filled) color else color.copy(alpha = 0.08f), CutSmall)
            .border(1.dp, if (filled) color else color.copy(alpha = 0.55f), CutSmall)
            .clickable(onClick = onClick)
            .height(40.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        NeonText(label, fg, 11.sp, glow = false, letterSpacing = 1.2.sp)
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, accent: Color = Cy.Cyan, onSelect: (Int) -> Unit) {
    Row(Modifier.bottomHairline()) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                NeonText(label, if (sel) accent else Cy.Dim, 11.sp, glow = sel, letterSpacing = 1.5.sp)
                if (sel) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidthFraction().height(2.dp).background(accent))
            }
        }
    }
}

private fun Modifier.fillMaxWidthFraction() = this.then(Modifier.width(36.dp))

@Composable
fun Chip(label: String, selected: Boolean, color: Color = Cy.Cyan, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (selected) color.copy(alpha = 0.2f) else Color.Transparent, CutSmall)
            .border(1.dp, if (selected) color else Cy.Dim.copy(alpha = 0.4f), CutSmall)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { NeonText(label, if (selected) color else Cy.Dim, 12.sp, Mono, FontWeight.Normal, glow = false) }
}

@Composable
fun IconBtn(icon: ImageVector, tint: Color, size: Dp = 40.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(size).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.58f))
    }
}
