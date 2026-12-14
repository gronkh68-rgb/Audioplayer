package com.cyberplayer.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Cy {
    val Bg = Color(0xFF080C12)
    val Panel = Color(0xFF0D141D)
    val Panel2 = Color(0xFF121C29)
    val Cyan = Color(0xFF00CFFF)
    val Green = Color(0xFF39FF14)
    val Orange = Color(0xFFFF8C00)
    val Magenta = Color(0xFFFF2BD6)
    val Red = Color(0xFFFF3B5C)
    val Text = Color(0xFFCDE9F5)
    val Dim = Color(0xFF5E7A8C)
}

val Orbitron = FontFamily(
    Font(R.font.orbitron_regular, FontWeight.Normal),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_black, FontWeight.Black),
)
val Mono = FontFamily(Font(R.font.share_tech_mono, FontWeight.Normal))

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

/** Dark background with cyan grid and soft glows. */
@Composable
fun CyberBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().background(Cy.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 36.dp.toPx()
            val line = Cy.Cyan.copy(alpha = 0.055f)
            var x = 0f
            while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f
            while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            drawRect(
                Brush.radialGradient(
                    listOf(Cy.Cyan.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.85f, 0f), radius = size.width * 0.9f
                )
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Cy.Magenta.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(0f, size.height), radius = size.width * 0.9f
                )
            )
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
        text, modifier = modifier, maxLines = maxLines,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = TextStyle(
            color = color, fontSize = size, fontFamily = family, fontWeight = weight,
            letterSpacing = letterSpacing,
            shadow = if (glow) Shadow(color.copy(alpha = 0.8f), blurRadius = 14f) else null
        )
    )
}

@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    accent: Color = Cy.Cyan,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier
            .background(Cy.Panel.copy(alpha = 0.92f), shape)
            .border(1.dp, accent.copy(alpha = 0.28f), shape)
            .topBorder(accent)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) { content() }
}

@Composable
fun CyberButton(
    label: String,
    modifier: Modifier = Modifier,
    color: Color = Cy.Cyan,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier
            .background(if (filled) color.copy(alpha = 0.22f) else color.copy(alpha = 0.07f), shape)
            .border(1.dp, color.copy(alpha = 0.8f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { NeonText(label, color, 11.sp, glow = false, letterSpacing = 1.sp) }
}

@Composable
fun CyberChip(label: String, selected: Boolean, color: Color = Cy.Cyan, onClick: () -> Unit) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        Modifier
            .background(if (selected) color.copy(alpha = 0.25f) else Color.Transparent, shape)
            .border(1.dp, if (selected) color else Cy.Dim.copy(alpha = 0.5f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) { NeonText(label, if (selected) color else Cy.Dim, 11.sp, Mono, FontWeight.Normal, glow = selected) }
}
