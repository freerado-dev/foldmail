package com.foldmail.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
        val r = minOf(radius.toPx(), size.minDimension / 2f)
        val d = depth.toPx()
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = fill.copy(alpha = 1f).toArgb() }
        p.setShadowLayer(d * 1.8f, d, d, dark.toArgb())
        c.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, p)
        if (light != null) {
            p.setShadowLayer(d * 1.8f, -d, -d, light.toArgb())
            c.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, p)
        }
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
