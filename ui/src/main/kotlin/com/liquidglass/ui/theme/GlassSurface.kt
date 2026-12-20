package com.liquidglass.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalIsDark.current
    val fill = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.16f else 0.75f),
            Color.White.copy(alpha = if (dark) 0.05f else 0.38f),
        ),
    )
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.70f else 0.95f),
            Color.White.copy(alpha = if (dark) 0.06f else 0.25f),
            Color.White.copy(alpha = if (dark) 0.28f else 0.65f),
        ),
    )
    val gloss = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = if (dark) 0.16f else 0.45f), Color.Transparent),
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (dark) Color.Transparent else Color(0x141B2A4A))
            .background(fill)
            .drawBehind {
                drawRect(
                    brush = gloss,
                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.55f),
                )
            }
            .border(1.dp, rim, shape),
        content = content,
    )
}

@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val dark = LocalIsDark.current
    Canvas(modifier.fillMaxSize()) {
        val strength = if (dark) 0.30f else 0.22f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF3B6BFF).copy(alpha = strength), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.06f),
                radius = size.minDimension * 0.95f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFB04BFF).copy(alpha = strength * 0.8f), Color.Transparent),
                center = Offset(size.width * 0.95f, size.height * 0.88f),
                radius = size.minDimension,
            ),
        )
    }
}
