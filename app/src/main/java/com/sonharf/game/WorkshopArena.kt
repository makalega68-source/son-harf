package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import kotlin.math.cos
import kotlin.math.sin

internal data class WorkshopRun(val count: Int = 0, val at: Long = -1L) {
    fun accept(now: Long) = WorkshopRun(if (at >= 0 && now - at in 0L..6_000L) count + 1 else 1, now)
}

internal fun workshopPaceShare(mine: Int, rival: Int?): Float {
    if (rival == null || rival < 0) return .5f
    val own = mine.coerceAtLeast(0).toLong()
    val total = own + rival.toLong()
    return if (total == 0L) .5f else (own.toDouble() / total).toFloat()
}

@Composable internal fun WorkshopArena(
    room: CircuitRoom, user: String, countdown: Int, seconds: Int, enabled: Boolean,
    word: String, notice: String, accepted: String, event: Long,
    onWord: (String) -> Unit, onSubmit: () -> Unit,
) {
    val mine = remember(room.words, user, room.phaseNo) {
        room.words.filter { it.userId == user && it.phaseNo == room.phaseNo && it.phase == "mind" }
    }
    val rival = room.rivalCount
    var run by remember { mutableStateOf(WorkshopRun()) }
    val light = arenaLightEffects()
    val last = seconds in 1..10 && countdown == 0
    var previousRival by remember { mutableStateOf(rival) }
    LaunchedEffect(rival) {
        if (rival != null && rival > (previousRival ?: rival) && enabled) SonHarfSoundFx.rivalMove()
        previousRival = rival
    }
    LaunchedEffect(event) {
        if (event > 0) {
            run = run.accept(android.os.SystemClock.elapsedRealtime())
            if (run.count == 3) SonHarfSoundFx.streak()
            kotlinx.coroutines.delay(6001L)
            run = WorkshopRun()
        }
    }
    val accent = if (last) CircuitOpponent else CircuitHeading
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CircuitBackground, CircuitRaised, CircuitBackground)))) {
        val space = maxHeight
        val compact = maxHeight < 605.dp
        val tiny = maxHeight < 485.dp
        val gap = if (compact) 4.dp else 8.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, null, tint = accent, modifier = Modifier.size(19.dp))
                    Text(sh("AKIL SAVAŞI","BATTLE OF WITS"), color = accent, fontWeight = FontWeight.Black,
                        fontSize = 14.sp, letterSpacing = 1.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(when {
                        room.format == "throne" -> sh("TAHT","THRONE") + "   ${room.wins0} – ${room.wins1}"
                        countdown > 0 -> sh("HAZIRLAN", "GET READY")
                        last -> sh("SON 10 SANİYE", "FINAL 10 SECONDS")
                        else -> sh("7 HARF  /  60 sn", "7 TILES  /  60 s")
                    }, color = if (last) CircuitOpponent else CircuitMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val left = room.mySide
                    for (side in listOf(left, 1-left)) {
                        val own = side == left
                        val tint = if (own) CircuitPlayer else CircuitOpponent
                        val name = room.players.firstOrNull { it.side == side }?.name.orEmpty()
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(tint.copy(.12f), CircuitSurface)))
                            .border(1.dp, tint.copy(.54f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp)) {
                            Text(name, color = CircuitText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (own) CircuitRules.displayScore(if (side == 0) room.score0 else room.score1) else "?",
                                    color = tint, fontSize = if (compact) 21.sp else 26.sp, fontWeight = FontWeight.Black)
                                if (!own) Icon(Icons.Rounded.Lock, null, tint = tint, modifier = Modifier.padding(start = 5.dp).size(14.dp))
                            }
                            if (!tiny) Text(if (own) sh("Geçici puan","Provisional") else sh("Finalde açılır","At the finish"),
                                color = CircuitMuted, fontSize = 10.sp, maxLines = 1)
                        }
                        if (own) {
                            Box(Modifier.size(if (compact) 62.dp else 76.dp).background(CircuitSurface, CircleShape),
                                contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                                    val ring = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                                    drawCircle(CircuitBorder, style = ring)
                                    drawArc(accent, -90f, 360f * (if (countdown > 0) 1f else (seconds/60f).coerceIn(0f,1f)),
                                        false, style = ring)
                                }
                                Text((if (countdown > 0) countdown else seconds).toString(), fontWeight = FontWeight.Black,
                                    color = if (last || countdown > 0) accent else CircuitText, fontSize = if (compact) 23.sp else 29.sp,
                                    maxLines = 1)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(sh("${mine.size} kelime", "${mine.size} words"), color = CircuitPlayer, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(sh("KELİME YARIŞI","WORD RACE"), color = CircuitMuted, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text(if (rival == null || rival < 0) "—" else sh("$rival kelime","$rival words"), color = CircuitOpponent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                val balance = workshopPaceShare(mine.size, rival)
                Canvas(Modifier.fillMaxWidth().height(7.dp)) {
                    val x = size.width * balance
                    drawLine(CircuitBlue, Offset(0f,center.y), Offset(x,center.y), size.height*.72f)
                    drawLine(CircuitRed, Offset(x,center.y), Offset(size.width,center.y), size.height*.72f)
                    drawCircle(CircuitText, size.height*.5f, Offset(x.coerceIn(size.height/2,size.width-size.height/2),center.y))
                }
                if (!tiny) {
                    ForgeStage(accepted, event, run.count, light, Modifier.fillMaxWidth()
                        .height((space * (if (compact) .216f else .32f)).coerceIn(94.dp,270.dp)))
                }
                Text(when {
                    notice.isNotBlank() -> notice
                    countdown > 0 -> sh("Aynı 7 harf. Ortak kelimeler sıfır puan.", "Same 7 letters. Shared words score zero.")
                    seconds == 0 -> sh("Süre doldu · Sonuç doğrulanıyor","Time's up · Verifying the result")
                    else -> sh("Kelimeler süre bitene kadar gizli.","Words stay hidden until time is up.")
                }, color = if (notice.isNotEmpty() && word.isNotEmpty()) CircuitOpponent else CircuitMuted,
                    fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 15.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (mine.isNotEmpty()) {
                    val wordList = rememberLazyListState()
                    LaunchedEffect(mine.size) {
                        if (mine.isNotEmpty()) {
                            if (light) wordList.scrollToItem(mine.lastIndex)
                            else wordList.animateScrollToItem(mine.lastIndex)
                        }
                    }
                    LazyRow(Modifier.fillMaxWidth(), state = wordList,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(mine.size) { index ->
                            val move = mine[index]
                            Text(circuitUpper(move.word, room.language) + "  +${move.points}", color = CircuitPlayer,
                                fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(CircuitRaised).padding(horizontal=11.dp,vertical=7.dp))
                        }
                    }
                } else if (!compact) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CircuitSurface)
                        .padding(10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = CircuitHeading, modifier = Modifier.size(16.dp))
                        Text(sh("  Harf başına 10  ·  Ortak kelime 0","  Unique words +10 per letter  ·  Shared 0"),
                            color = CircuitHeading, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (word.length >= 3 && notice.contains(sh("sözlüğ","dictionary"), ignoreCase = true))
                    WordReviewButton(word,room.language)
            }
            WorkshopLetterComposer(room.letters, word, room.language, enabled, onWord, onSubmit, compact)
        }
    }
}

@Composable private fun ForgeStage(accepted: String, event: Long, combo: Int, light: Boolean, modifier: Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(event, light) {
        progress.snapTo(1f)
        if (event > 0 && !light) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(940, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Box(modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, CircuitBorder,RoundedCornerShape(20.dp))) {
        CircuitStudio("press", if (event > 0) "Press" else "Idle", event, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val cx = center.x
            val cy = size.height*.68f
            for (sign in listOf(-1,1)) {
                val c = if (sign < 0) CircuitBlue else CircuitRed
                val edge = cx + sign*size.width*.42f
                for (n in -2..2) {
                    val y = center.y + n * size.height*.095f
                    drawLine(c.copy(.16f), Offset(edge-sign*6.dp.toPx(), y-4.dp.toPx()),Offset(edge,y),2.dp.toPx())
                    drawLine(c.copy(.16f), Offset(edge, y), Offset(edge-sign*6.dp.toPx(),y+4.dp.toPx()),2.dp.toPx())
                }
            }
            // Twin brass pistons travel down, hold at impact, then rebound.
            if (p < 1f) {
                val travel = when {
                    p < .26f -> (p / .26f) * (p / .26f)
                    p < .31f -> 1f
                    else -> (1f - (p - .31f) / .45f).coerceIn(0f, 1f).let { it * it }
                }
                for (side in -1..1 step 2) {
                    val x = cx + side * size.width * .315f
                    val top = size.height * .18f
                    val bottom = size.height * (.36f + travel * .32f)
                    val fade = minOf(1f, p * 18f, (1f-p)*5f)
                    drawLine(Color(0xFF513523).copy(alpha = fade), Offset(x,top), Offset(x,bottom), 7.dp.toPx(), StrokeCap.Round)
                    drawLine(CircuitGold.copy(alpha = fade), Offset(x,top), Offset(x,bottom), 4.dp.toPx(), StrokeCap.Round)
                    drawCircle(Color.White.copy(alpha = .82f*fade), 2.dp.toPx(), Offset(x,bottom))
                }
            }
            if (p > .26f && p < 1f) {
                val t = (p-.26f)/.74f
                drawCircle(Brush.radialGradient(listOf(CircuitGold.copy((1f-t)*.66f), Color.Transparent),Offset(cx,cy), size.height*.6f),
                    size.height*.6f,Offset(cx,cy))
                for (i in 0 until 18) {
                    val a = i*2.4f
                    val v = Offset(cos(a)*size.width*.38f, sin(a)*size.height*.46f)
                    val tip = Offset(cx,cy)+v*t+Offset(0f, size.height*(.29f*t*t-.26f*t))
                    drawLine((if(i%3==0) CircuitBlue else CircuitGold).copy(1f-t), tip, tip+v*.044f, 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        if (event > 0 && accepted.isNotEmpty() && combo > 0) {
            Text(if (combo >= 2) sh("SERİ · $combo","STREAK · $combo") else "+${accepted.length * 10}",
                color = CircuitInk, fontWeight = FontWeight.Black, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).graphicsLayer {
                    val scale = 1f + .18f*sin(progress.value*Math.PI).toFloat()
                    scaleX = scale; scaleY = scale
                }.clip(RoundedCornerShape(10.dp)).background(CircuitGold).padding(horizontal=9.dp,vertical=4.dp))
        }
    }
}
