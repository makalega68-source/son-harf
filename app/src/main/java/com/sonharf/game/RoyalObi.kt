package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The articulated royal mascot and its magic book. Low-RAM devices keep the authored artwork. */
@Composable
internal fun RoyalObi(height: Dp, english: Boolean) {
    var cast by remember { mutableIntStateOf(0) }
    val elapsed = remember { Animatable(0f) }
    val label = if (english) "Obi's magic book" else "Obi’nin sihirli kitabı"
    val shape = RoundedCornerShape(24.dp)
    val context = androidx.compose.ui.platform.LocalContext.current
    val useModel = remember { context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice != true }
    val glint = Color(0xFFFFD37F)
    val ink = Color(0xFF3D1C0D)
    val word = if (english) "OBI" else "OBİ"
    LaunchedEffect(cast) {
        elapsed.snapTo(0f)
        elapsed.animateTo(1f, tween(if (cast == 0) 2300 else 1720, easing = LinearEasing))
    }
    BoxWithConstraints(Modifier.widthIn(max = height * 1.53f).fillMaxWidth().height(height).clip(shape)
        .border(1.dp, Brush.linearGradient(listOf(glint, Color(0xFF726497), glint, Color(0xFF644129))), shape)
        .semantics { contentDescription = label }
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
            role = Role.Button, onClickLabel = if (english) "Cast letters" else "Harfleri uçur") { cast++ }) {
        if (useModel) CircuitStudio(emotion=if(cast>0)"Excited"else"Idle",event=cast.toLong(),modifier=Modifier.matchParentSize())
        else Image(rememberArtPainter(R.drawable.obi_royal_library, ArtCache.HERO_MAX_WIDTH_PX),
            null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment=Alignment.TopCenter)
        Canvas(Modifier.matchParentSize()) {
            val t = elapsed.value
            if (t == 1f) return@Canvas
            val w = size.width
            val h = size.height
            for (i in 0 until 32) {
                val p = ((t - (i % 7) * .055f) * 1.52f).coerceIn(0f,1f)
                val fade = sin(p*PI).toFloat().coerceIn(0f,1f)
                if (fade < .02f) continue
                val dir = if (i%2 == 0) 1 else -1
                val x = .5f + dir*(.19f + .045f*(i%7))*sin(p*2.2f)
                val y = .84f - p*(.42f + .05f*(i%9)) + .04f*cos(8f*p+i)
                val pos = Offset(w*x,h*y)
                val r = (.65f + .45f*(i%4)).dp.toPx() * fade
                drawCircle(glint.copy(.18f * fade), r*2.65f, pos)
                drawCircle(Color(0xFFFFF3CA).copy(fade), r, pos)
                if (i%4 == 0) {
                    val line = Offset(0f, r*3.5f)
                    drawLine(glint.copy(fade),pos-line,pos+line,r*.6f)
                    drawLine(Color.White.copy(fade),pos+Offset(-r*2,0f),pos+Offset(r*2,0f),r*.5f)
                }
            }
        }
        if (cast > 0) {
            val edge = minOf(maxWidth*.14f,height*.22f)
            val w = maxWidth
            word.forEachIndexed { index, letter ->
                fun progress() = ((elapsed.value - index*.058f)*1.14f).coerceIn(0f,1f)
                DuelDie(letter.toString(), glint, ink, Modifier.align(Alignment.Center)
                    .size(edge).clearAndSetSemantics { }.graphicsLayer {
                        val t = progress()
                        val arc = sin(PI*t).toFloat().coerceAtLeast(0f)
                        val depth = .65f + .55f*arc
                        translationX = (index-1) * w.toPx() * .31f * arc
                        translationY = height.toPx() * (.33f - (if (index == 1) .17f else .47f)*arc)
                        scaleX = depth
                        scaleY = depth
                        rotationZ = (index-1)*arc*14f
                        alpha = (arc*4f).coerceIn(0f,1f)
                    }, gold = true, large = true, pitch = { 42f - progress()*63f },
                    yaw = { (index-1) * 36f * cos(PI*progress()).toFloat() })
            }
        }
    }
}
