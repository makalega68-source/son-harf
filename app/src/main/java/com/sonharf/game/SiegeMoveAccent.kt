package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A short word seal: only its own layer animates, with no screen flash or camera shake. */
@Composable internal fun SiegeMoveAccent(eventKey: String?, label: String, accent: Color,
    modifier: Modifier = Modifier, bannerTop: Dp = 60.dp) {
    var previous by remember { mutableStateOf(eventKey) }
    var visible by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf(label) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(eventKey) {
        if (eventKey == previous) return@LaunchedEffect
        previous = eventKey
        if (eventKey == null) { visible = false; return@LaunchedEffect }
        caption = label
        progress.snapTo(0f)
        visible = true
        progress.animateTo(1f, tween(850))
        visible = false
    }
    if (!visible) return
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val t = progress.value
            val opacity = ((1f - t) * 1.5f).coerceIn(0f, 1f)
            val centre = Offset(size.width * .5f, bannerTop.toPx() + 20.dp.toPx())
            repeat(8) { i ->
                val angle = i * kotlin.math.PI.toFloat() / 4f
                val radius = (18f + t * 58f).dp.toPx()
                val end = centre + Offset(kotlin.math.cos(angle) * radius, kotlin.math.sin(angle) * radius * .55f)
                drawCircle(accent.copy(alpha = opacity * .8f), (2f + (1f - t) * 2f).dp.toPx(), end)
            }
        }
        Text(caption, color = Color(0xFF433B2F), fontSize = 12.sp, fontWeight = FontWeight.Black,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = bannerTop)
                .widthIn(max = 260.dp).graphicsLayer {
                    val t = progress.value
                    alpha = minOf(1f, t * 7f, (1f - t) * 6f)
                    translationY = (1f - t).let { it * it } * 10.dp.toPx()
                    scaleX = .96f + .04f * minOf(1f, t * 6f); scaleY = scaleX
                }.background(Color(0xFFFDF5E6), RoundedCornerShape(18.dp))
                .border(1.dp, accent.copy(alpha = .6f), RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp))
    }
}
