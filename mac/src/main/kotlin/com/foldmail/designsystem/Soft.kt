package com.foldmail.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** True when the "soft 3D" look (raised shapes with light and dark shadows) is switched on. */
val LocalSoft = compositionLocalOf { false }

/** Red of the unread badges in the soft style. */
val SoftRed = Color(0xFFE5384A)

private fun Modifier.shadowPair(radius: Dp, fill: Color, depth: Dp, dark: Color, light: Color?): Modifier = drawBehind {
    drawIntoCanvas { c ->
        val canvas = c.nativeCanvas
        val r = minOf(radius.toPx(), size.minDimension / 2f)
        val d = depth.toPx()
        fun shadow(dx: Float, dy: Float, color: Color) {
            val p = org.jetbrains.skia.Paint().apply {
                this.color = color.toArgb(); isAntiAlias = true
                maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(org.jetbrains.skia.FilterBlurMode.NORMAL, d * 0.9f)
            }
            canvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(dx, dy, size.width, size.height, r), p)
        }
        shadow(d, d, dark)
        if (light != null) shadow(-d, -d, light)
        val f = org.jetbrains.skia.Paint().apply { this.color = fill.copy(alpha = 1f).toArgb(); isAntiAlias = true }
        canvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(0f, 0f, size.width, size.height, r), f)
    }
}

/** Neumorphic "raised" look: a dark shadow bottom-right and a light one top-left. No-op in the normal style. */
@Composable
fun Modifier.softRaised(radius: Dp = 14.dp, color: Color = MaterialTheme.colorScheme.background, depth: Dp = 5.dp): Modifier {
    if (!LocalSoft.current) return this
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return shadowPair(
        radius, color, depth,
        dark = if (dark) Color(0xB3000000) else Color(0xFFA6B2C9).copy(alpha = 0.8f),
        light = if (dark) Color(0x1FFFFFFF) else Color.White.copy(alpha = 0.95f),
    )
}

/** Soft coloured glow under a coloured shape (blue message bubbles, red badges). */
@Composable
fun Modifier.softGlow(glow: Color, radius: Dp = 14.dp, depth: Dp = 4.dp): Modifier {
    if (!LocalSoft.current) return this
    return shadowPair(radius, glow, depth, dark = glow.copy(alpha = 0.55f), light = null)
}

/** Sunken ("pressed in") shape: dark inner shadow top-left, light inner shadow bottom-right. */
fun Modifier.softInset(radius: Dp, depth: Dp = 6.dp): Modifier = this
    .clip(androidx.compose.foundation.shape.RoundedCornerShape(radius))
    .drawWithContent {
        drawContent()
        val d = depth.toPx()
        val dark = Color(0x33000000); val light = Color(0x80FFFFFF); val none = Color.Transparent
        drawRect(Brush.verticalGradient(listOf(dark, none), 0f, d), size = Size(size.width, d))
        drawRect(Brush.horizontalGradient(listOf(dark, none), 0f, d), size = Size(d, size.height))
        drawRect(Brush.verticalGradient(listOf(none, light), size.height - d, size.height), topLeft = Offset(0f, size.height - d), size = Size(size.width, d))
        drawRect(Brush.horizontalGradient(listOf(none, light), size.width - d, size.width), topLeft = Offset(size.width - d, 0f), size = Size(d, size.height))
    }
