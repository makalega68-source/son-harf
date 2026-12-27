package com.sonharf.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

private val Honey = Color(0xFFFFD778)
private val DeepSea = Color(0xFF071A2E)

private fun Modifier.obsidianStage() = drawWithCache {
    val w = size.width
    val h = size.height
    val cx = w * .5f
    val glow = Brush.radialGradient(listOf(Color(0xFF166582), Color(0xFF0C334C), DeepSea),
        center = Offset(cx, h * .45f), radius = w.coerceAtLeast(1f) * .60f)
    val band = Brush.horizontalGradient(listOf(Color(0xFF674414), Honey, Color(0xFFF39D32),
        Color(0xFF995A16), Color(0xFFFFE4A3), Color(0xFF8F5618)), startX = w * .15f, endX = w * .85f)
    val stage = Brush.verticalGradient(listOf(Color(0xFF31909A), Color(0xFF0B4862), DeepSea),
        startY = h * .75f, endY = h * .97f)
    val thin = Stroke(1.dp.toPx())
    val light = Color(0xFF79E9FF)
    onDrawBehind {
        drawRect(glow)
        for (i in 0..53) {
            val x = w * ((i * 37 + 9) % 101) / 101f
            val y = h * ((i*i * 11 + 8) % 103) / 112f
            val p = Offset(x, y)
            drawCircle(if (i%3==0) Honey.copy(.68f) else light.copy(.50f), (.6f+i%4*.17f).dp.toPx(), p)
            if (i%7 == 0) {
                val d = 3.4.dp.toPx()
                drawLine(Honey, p - Offset(0f,d), p + Offset(0f,d), 1.dp.toPx())
                drawLine(Honey, p - Offset(d,0f), p + Offset(d,0f), 1.dp.toPx())
            }
        }
        for (i in 1..3) {
            drawCircle(light.copy(.14f / i), (.31f + .07f*i) * w, Offset(cx,h*.44f), style = thin)
        }
        val deck = Size(w*.70f,h*.162f)
        drawOval(band, Offset(w*.15f,h*.81f), deck)
        drawOval(DeepSea, Offset(w*.15f,h*.797f), deck)
        drawOval(band, Offset(w*.15f,h*.778f), deck)
        drawOval(stage, Offset(w*.157f,h*.784f), Size(w*.686f,h*.146f))
        drawOval(light.copy(.78f), Offset(w*.206f,h*.803f), Size(w*.588f,h*.102f), style=thin)
        drawOval(Color.Black.copy(.24f), Offset(w*.284f,h*.82f), Size(w*.432f,h*.068f))
    }
}

/** Preview uses the exact same View as the match. It never writes to the player's collection. */
@Composable
internal fun ObiShowcase(language: String, dismiss: () -> Unit) {
    val tr = language != "en"
    var action by remember { mutableStateOf(WordSiegeMascotAction.WAVE) }
    var key by remember { mutableLongStateOf(1L) }
    var highlight by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        highlight = true
        delay(mascotActionMillis(action))
        highlight = false
    }
    fun perform(next: WordSiegeMascotAction) {
        action = next
        key++
    }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxWidth(.92f), contentAlignment = Alignment.Center) {
            val frame = RoundedCornerShape(30.dp)
            val panelWidth = minOf(maxWidth, 410.dp)
            val height = minOf(panelWidth * .86f, (maxHeight - 202.dp).coerceAtLeast(174.dp))
            Column(Modifier.width(panelWidth).clip(frame).background(DeepSea)
                .border(1.5.dp, Honey.copy(.82f), frame).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().padding(9.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SON HARF", color=Honey, fontSize=10.sp, letterSpacing=2.5.sp, fontWeight=FontWeight.Black)
                        Text(if (tr) "Obi ile tanış" else "Meet Obi", color=Color.White,
                            fontSize=23.sp, fontWeight=FontWeight.Black)
                    }
                    IconButton(onClick=dismiss, modifier=Modifier.align(Alignment.CenterEnd)
                        .background(Color.White.copy(.10f), CircleShape)) {
                        Icon(Icons.Rounded.Close, if (tr) "Kapat" else "Close", tint=Color.White)
                    }
                }
                Box(Modifier.fillMaxWidth().height(height).obsidianStage(), contentAlignment = Alignment.TopCenter) {
                    WordSiegeMascot(moveId=null, lastMoveMine=false, pendingCells=emptyList(), playerTurn=false,
                        skin=WordSiegeMascotSkin.ORB, hat=WordSiegeMascotHat.NONE,
                        modifier=Modifier.size(height).offset(x = -height * .03f),
                        actionKey=key, action=action, watching=true,
                        onTap={ perform(WordSiegeMascotAction.LOVE) })
                }
                Text(if (tr) "Obi’ye dokun veya bir hareket seç." else "Tap Obi or pick a move.",
                    color=Color(0xFFC8E2ED),fontSize=13.sp, modifier=Modifier.padding(top=8.dp))
                Row(Modifier.fillMaxWidth().padding(start=14.dp, end=14.dp, top=14.dp, bottom=20.dp),
                    horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    @Composable
                    fun Move(next: WordSiegeMascotAction, title: String, glyph: ImageVector) {
                        val active = action == next && highlight
                        val ink = if (active) DeepSea else Color.White
                        DuelAction(onClick={ perform(next) }, color=if (active) Honey else Color(0xFF16667A),
                            modifier=Modifier.weight(1f).height(68.dp)) {
                            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                Icon(glyph, null, modifier=Modifier.size(21.dp), tint=ink)
                                Text(title, color=ink, fontSize=13.sp, fontWeight=FontWeight.Bold,
                                    maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Move(WordSiegeMascotAction.WAVE, if (tr) "El salla" else "Wave", Icons.Rounded.WavingHand)
                    Move(WordSiegeMascotAction.HOP, if (tr) "Zıpla" else "Jump", Icons.Rounded.ArrowUpward)
                    Move(WordSiegeMascotAction.CHEER, if (tr) "Kutla" else "Cheer", Icons.Rounded.Celebration)
                }
            }
        }
    }
}
