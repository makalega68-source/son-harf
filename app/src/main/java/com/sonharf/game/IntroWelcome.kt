package com.sonharf.game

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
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
    val glow = Brush.radialGradient(listOf(Color(0xFF284273), Color(0xFF10244B),
        Color(0xFF09162C), Color(0xFF060F20)), Offset(w*.5f, h*.29f), maxOf(1f,h*.73f,w*.65f))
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

@Composable
internal fun EntryArtwork(logo: Int, height: Dp, english: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        val scene = minOf(maxWidth / 1.5f, height * .70f)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
            Image(rememberArtPainter(logo), if (english) "Word Throne" else "Kelime Tahtı",
                modifier = Modifier.fillMaxWidth(.87f).height((height - scene - 20.dp).coerceIn(46.dp,152.dp)),
                contentScale = ContentScale.Fit)
            RoyalObi(scene, english)
        }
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
            Text(if (english) "Start with Last Letter. Win two rounds to take the match." else "Son Harf ile başla. İki raundu kazan, maçı al.",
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
