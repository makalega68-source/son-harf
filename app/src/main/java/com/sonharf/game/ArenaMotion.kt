package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

// Attach only to letters being played. Unoccupied cells have no animation or extra layer.
@Composable
internal fun Modifier.arenaLand(key: Any?): Modifier {
    val landing = remember(key) { Animatable(0f) }
    LaunchedEffect(landing) {
        landing.animateTo(1f, spring(dampingRatio = .69f, stiffness = 510f))
    }
    return graphicsLayer {
        val left = 1f - landing.value
        rotationX = -28f * left
        translationY = -size.height * .26f * left
        scaleX = 1f - .14f * left
        scaleY = scaleX
    }
}

@Composable
internal fun Modifier.arenaScore(score: Int): Modifier {
    val pulse = remember { Animatable(1f) }
    val first = remember { intArrayOf(score) }
    LaunchedEffect(score) {
        if (score > first[0]) pulse.snapTo(1.22f)
        first[0] = score
        pulse.animateTo(1f, spring(dampingRatio = .6f, stiffness = 370f))
    }
    return graphicsLayer { scaleX = pulse.value; scaleY = scaleX }
}

// Only confirmed new moves send a wave across the board. Reading a saved game stays quiet.
@Composable
internal fun Modifier.arenaSweep(move: Any?, mine: Boolean): Modifier {
    if (move == null) return this
    val progress = remember(move) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(510)) }
    return drawWithContent {
        drawContent()
        val t = progress.value
        if (t > 0f && t < 1f) {
            val x = size.width * ((if (mine) t else 1f - t) * 1.8f - .4f)
            val w = size.width * .21f
            val glow = if (mine) Color(0x4035FFCA) else Color(0x3CFFBD61)
            drawRect(Brush.linearGradient(listOf(Color.Transparent, glow, Color.Transparent),
                Offset(x - w, size.height * .45f), Offset(x + w, size.height * .55f)))
        }
    }
}

internal fun Modifier.arenaChain(streak: Int, accent: Color, mirrored: Boolean): Modifier =
    drawWithContent {
        drawContent()
        if (streak > 0) {
            val lit = (streak - 1) % 5 + 1
            val gap = 3.dp.toPx()
            val length = (size.width * .46f - gap * 4f) / 5f
            val h = 2.5.dp.toPx()
            repeat(5) { i ->
                val x = size.width * .12f + i * (length + gap)
                drawRoundRect(
                    if (i >= lit) accent.copy(alpha = .14f)
                    else if (lit == 5) Color(0xFFF2AD34) else accent.copy(alpha = .8f),
                    topLeft = Offset(if (mirrored) x else size.width - x - length, size.height - h - 4.dp.toPx()),
                    size = Size(length.coerceAtLeast(1f), h), cornerRadius = CornerRadius(h),
                )
            }
        }
    }
