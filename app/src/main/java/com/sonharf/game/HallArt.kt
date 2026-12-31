package com.sonharf.game

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A single cached still, with contrast concentrated underneath the live glyphs.
 * The existing game controls continue to own every hit area. */
@Composable
internal fun HallArt(
    @DrawableRes art: Int, modifier: Modifier,
    centre: Color = Color(0xFF04141E), centreAlpha: Float = .66f, edgeAlpha: Float = .04f,
) {
    Box(modifier) {
        Image(rememberArtPainter(art, ArtCache.HERO_MAX_WIDTH_PX), null,
            Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to centre.copy(edgeAlpha), .34f to centre.copy(centreAlpha * .90f),
            .52f to centre.copy(centreAlpha), .68f to centre.copy(centreAlpha * .90f), 1f to centre.copy(edgeAlpha)
        )).background(Brush.verticalGradient(listOf(centre.copy(.32f), Color.Transparent, centre.copy(.52f)))))
    }
}

/** One short pulse per confirmed change. No perpetual clock or second source of match state. */
@Composable
internal fun HallStrike(event: Any?, left: Boolean, modifier: Modifier) {
    if (arenaLightEffects() || !rememberAppForeground()) return
    val pulse = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(event) }
    LaunchedEffect(event) {
        if (event == previous) return@LaunchedEffect
        previous = event
        if (event == null) return@LaunchedEffect
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(640))
    }
    Canvas(modifier) {
        val t = pulse.value
        if (t >= 1f) return@Canvas
        val x = size.width * (if (left) .15f else .85f)
        val origin = Offset(x, size.height * .63f)
        val bright = if(left) Color(0xFF78F8DE) else Color(0xFFFFBF62)
        val r = size.minDimension * .32f
        val fade = (1f - t) * (1f - t)
        drawCircle(bright.copy(.16f*fade), r*t, origin)
        drawCircle(bright.copy(.82f*fade), r*t, origin, style=Stroke(1.7.dp.toPx()))
        repeat(14) { i ->
            val a = (PI * 2 * i / 14).toFloat()
            val v = Offset(cos(a), sin(a)) * (r * (.50f + (i%4)*.19f))
            val pt = origin + v*t + Offset(0f, r*(1.17f*t*t - t))
            drawLine(bright.copy(fade), pt, pt + v*.13f, 1.4.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
internal fun Modifier.cipherReveal(mark: Char?, index: Int): Modifier {
    val progress = remember { Animatable(1f) }
    var last by remember { mutableStateOf(mark) }
    val reduce = arenaLightEffects()
    LaunchedEffect(mark) {
        val entered = last == null && mark != null
        last = mark
        if (entered && !reduce) {
            progress.snapTo(0f)
            progress.animateTo(1f,tween(285, delayMillis=index*57))
        } else progress.snapTo(1f)
    }
    return graphicsLayer {
        val t = progress.value
        rotationX = -76f*(1f-t)
        cameraDistance = density*16f
        translationY = -size.height*.28f*(1f-t)
        alpha = .2f+.8f*t
    }
}
