package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Gilt = Color(0xFFFFD57D)
private val Pearl = Color(0xFFFFF8E6)
private val Lagoon = Color(0xFF0A2230)

/** One uninterrupted, quiet backdrop. Decorative light and stars need no per-frame allocations. */
internal fun Modifier.entrySky() = drawWithCache {
    val w = size.width
    val h = size.height
    val glow = Brush.radialGradient(listOf(Color(0xFF1A7080), Color(0xFF0D4253),
        Color(0xFF082639), Color(0xFF061725)), Offset(w*.5f, h*.29f), maxOf(1f,h*.73f,w*.65f))
    val thread = Stroke(.75.dp.toPx())
    val bright = Brush.verticalGradient(listOf(Gilt.copy(.02f), Gilt.copy(.38f), Gilt.copy(.03f)))
    onDrawBehind {
        drawRect(glow)
        for (i in 1..65) {
            val point = Offset(w * ((i*41)%101)/101f, h * ((i*67)%103)/103f)
            drawCircle(if (i%4 == 0) Gilt.copy(.74f) else Color.White.copy(.25f),
                (.45f + i%3 * .23f).dp.toPx(), point)
            if (i%12 == 0) {
                val dx = Offset(3.dp.toPx(), 0f)
                val dy = Offset(0f, 4.dp.toPx())
                drawLine(Gilt, point-dx, point+dx, .7.dp.toPx())
                drawLine(Gilt, point-dy, point+dy, .7.dp.toPx())
            }
        }
        for (i in 0..2) {
            val r = w * (.39f + .085f * i)
            drawCircle(bright, r, Offset(w*.5f, h*.31f), style = thread)
        }
    }
}

private fun Modifier.turntable() = drawWithCache {
    val w = size.width
    val h = size.height
    val metal = Brush.horizontalGradient(listOf(Color(0xFFA26731), Gilt, Color(0xFFFFF6D2), Gilt, Color(0xFFA26731)))
    val plate = Brush.verticalGradient(listOf(Color(0xFF1E7384), Lagoon), h*.78f, h*.99f)
    val ring = Stroke(1.dp.toPx())
    val halo = Brush.radialGradient(listOf(Color(0x6E67F8EF), Color.Transparent),
        Offset(w*.5f, h*.57f), maxOf(1f,h*.52f))
    onDrawBehind {
        drawRect(halo)
        drawOval(metal, Offset(w*.175f,h*.794f), Size(w*.65f,h*.165f))
        drawOval(Lagoon, Offset(w*.175f,h*.782f), Size(w*.65f,h*.16f))
        drawOval(plate, Offset(w*.175f,h*.735f), Size(w*.65f,h*.17f))
        drawOval(metal, Offset(w*.175f,h*.735f), Size(w*.65f,h*.17f), style=ring)
        drawOval(Color(0x9971F1F2), Offset(w*.223f,h*.755f), Size(w*.554f,h*.13f), style=ring)
        drawOval(Color.Black.copy(.35f), Offset(w*.32f,h*.783f), Size(w*.36f,h*.075f))
    }
}

/** Actual orb and die meshes from the duel, including a tap reaction and finite entrance. */
@Composable
internal fun EntryArtwork(logo: Int, height: Dp, english: Boolean) {
    var key by remember { mutableLongStateOf(1L) }
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(key) {
        arrival.snapTo(0f)
        arrival.animateTo(1f, spring(dampingRatio = .62f, stiffness = 115f))
    }
    val stage = height * .62f
    Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.align(Alignment.BottomCenter).widthIn(max = 380.dp).fillMaxWidth()
            .height(stage).turntable(), contentAlignment = Alignment.TopCenter) {
            for (left in listOf(true, false)) {
                val side = if (left) -1f else 1f
                DuelDie(if (left) "K" else "T", if (left) Color(0xFF138355) else Color(0xFFBB312D), Pearl,
                    Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                        .size(stage*.218f).clearAndSetSemantics { }.graphicsLayer {
                            val t = arrival.value
                            translationX = -side * size.width * (.22f + .36f * (1f-t))
                            translationY = size.height * (if (left) .40f else -.36f) - (1f-t)*size.height*.60f
                            rotationZ = side * (13f + (1f-t)*18f)
                        }, large=true, pitch={ 16f + (1f-arrival.value)*22f }, yaw={ -side*22f })
            }
            WordSiegeMascot(moveId=null, lastMoveMine=false, pendingCells=emptyList(), playerTurn=false,
                skin=WordSiegeMascotSkin.ORB, hat=WordSiegeMascotHat.NONE,
                modifier=Modifier.size(stage * .96f).offset(x = -stage * .024f),
                actionKey=key, action=if (key == 1L) WordSiegeMascotAction.WAVE else WordSiegeMascotAction.LOVE,
                watching=true, onTap={ key++ })
        }
        Image(rememberArtPainter(logo), if (english) "Word Throne" else "Kelime Tahtı",
            modifier = Modifier.fillMaxWidth(.92f).height(height*.423f), contentScale = ContentScale.Fit)
    }
}

@Composable
internal fun IntroWelcomeScreen(onContinue: (String) -> Unit) {
    EntryBarContrast()
    var selected by rememberSaveable { mutableStateOf(if (SonHarfUiState.isEnglish) "en" else "tr") }
    val english = selected == "en"
    BoxWithConstraints(Modifier.fillMaxSize().entrySky().statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.Center) {
        val artHeight = (maxHeight - 296.dp).coerceIn(247.dp, minOf(510.dp, maxWidth * 1.19f).coerceAtLeast(247.dp))
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            EntryArtwork(R.drawable.kelime_tahti_brand_logo, artHeight, english)
            Text(if (english) "The throne awaits" else "Taht seni bekliyor",
                color = Pearl, fontWeight = FontWeight.Black, fontSize = 26.sp, lineHeight = 32.sp,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(if (english) "Word Siege  ·  Last Letter  ·  Word Workshop" else "Kelime Kuşatması  ·  Son Harf  ·  Kelime Atölyesi",
                color = Color(0xFFC0DCE2), textAlign = TextAlign.Center, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(24.dp))
            Text(if (english) "CHOOSE YOUR LANGUAGE" else "DİLİNİ SEÇ", color = Gilt, fontSize = 11.sp,
                letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("tr" to "TÜRKÇE", "en" to "ENGLISH").forEach { (language, label) ->
                    val chosen = selected == language
                    Surface(onClick = { selected = language }, modifier = Modifier.weight(1f)
                        .heightIn(min = 53.dp).semantics { this.selected = chosen },
                        shape = RoundedCornerShape(16.dp),
                        color = if (chosen) Color(0xFF155968) else Lagoon.copy(.85f),
                        border = BorderStroke(if (chosen) 1.5.dp else 1.dp, if (chosen) Gilt else Color(0xFF3C6674))) {
                        Row(Modifier.padding(vertical=12.dp, horizontal=4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            if (chosen) {
                                Icon(Icons.Rounded.Check, null, Modifier.size(17.dp), tint = Gilt)
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(label, color = if (chosen) Pearl else Color(0xFFBAD4DA),
                                fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            DuelAction(onClick = { onContinue(selected) }, color = Color(0xFFF7C257),
                edge = Color(0xFF92602C), modifier = Modifier.fillMaxWidth().height(62.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (english) "LET'S PLAY" else "BAŞLA", color = Color(0xFF332310), fontSize = 18.sp,
                        fontWeight = FontWeight.Black, letterSpacing=1.sp)
                    Icon(Icons.Rounded.ChevronRight, null, tint=Color(0xFF412C16))
                }
            }
        }
    }
}
