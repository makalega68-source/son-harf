package com.sonharf.game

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
        val short = maxHeight < 530.dp
        val compact = maxHeight < 640.dp || maxWidth > 440.dp
        val tiny = maxHeight < 485.dp
        val gap = if (compact) 4.dp else 8.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val visibleHeight = maxHeight
                if (!compact && visibleHeight > 246.dp) {
                    Image(rememberArtPainter(R.drawable.hall_press, ArtCache.HERO_MAX_WIDTH_PX), null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        alignment = Alignment.Center)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        0f to CircuitBackground,
                        .35f to CircuitBackground.copy(alpha=.98f),
                        .55f to CircuitBackground.copy(alpha=.84f),
                        .76f to CircuitBackground.copy(alpha=.16f),
                        1f to CircuitBackground.copy(alpha=.40f)
                    )))
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).verticalScroll(rememberScrollState())
                    .heightIn(min = visibleHeight), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, null, tint = accent, modifier = Modifier.size(19.dp))
                        Text(sh("AKIL SAVAŞI","BATTLE OF WITS"), color = accent, fontWeight = FontWeight.Black,
                            fontSize = 14.sp, letterSpacing = 1.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(when {
                            room.format == "throne" -> sh("ÜÇLÜ DÜELLO","TRIPLE DUEL") + "   ${room.wins0} – ${room.wins1}"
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
                    val receipt = mine.firstOrNull { event > 0L && accepted.isNotBlank() &&
                        CircuitRules.normalize(it.word,room.language)==CircuitRules.normalize(accepted,room.language) }
                    val issue = notice.isNotBlank()
                    val message = when {
                        issue -> notice
                        countdown > 0 -> sh("Aynı 7 harf. Farklı kelimeler bul.","Same 7 tiles. Find different words.")
                        seconds == 0 -> sh("Süre doldu · Sonuç doğrulanıyor","Time's up · Checking scores")
                        else -> sh("Harf başına 10 puan. Ortak kelimeler 0 puan.",
                            "10 points per letter. Shared words score zero.")
                    }
                    if (!short || issue) Text(message, color = if (issue) CircuitOpponent else CircuitMuted,
                        fontWeight=FontWeight.SemiBold,fontSize=12.sp,lineHeight=16.sp,
                        textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
                    if (!compact) Spacer(Modifier.weight(1f))
                    if (mine.isNotEmpty()) {
                        Column(Modifier.fillMaxWidth().padding(bottom=if(compact)0.dp else 7.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(CircuitBackground.copy(alpha=.90f))
                            .padding(horizontal=if(compact)0.dp else 10.dp,vertical=if(compact)0.dp else 7.dp),
                            verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            val ordered = if(receipt==null) mine else listOf(receipt) + mine.filterNot { it == receipt }
                            val list = rememberLazyListState()
                            LaunchedEffect(mine.size) { list.scrollToItem(0) }
                            if (!compact) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                Text(sh("Bastığın kelimeler","Your printed words"),Modifier.weight(1f),color=CircuitText,
                                    fontWeight=FontWeight.Bold,fontSize=13.sp)
                                if(run.count>=2) Text(sh("${run.count} kelimelik seri","${run.count} in a row"),color=CircuitHeading,
                                    fontSize=12.sp,fontWeight=FontWeight.Black)
                            }
                            LazyRow(Modifier.fillMaxWidth(),state=list,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                items(ordered.size) { i ->
                                    val move = ordered[i]
                                    val hit = move == receipt
                                    Row(Modifier.clip(RoundedCornerShape(11.dp))
                                        .background(if(hit) CircuitGold else CircuitRaised)
                                        .padding(horizontal=10.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                                        if(hit) Icon(Icons.Rounded.Check,null,Modifier.size(17.dp),tint=CircuitInk)
                                        Text(circuitUpper(move.word,room.language) + if(move.points >= 0) "  +${move.points}" else "",
                                            color=if(hit) CircuitInk else CircuitPlayer,fontWeight=FontWeight.Black,fontSize=13.sp)
                                    }
                                }
                            }
                        }
                    } else if (!compact && !issue) {
                        val guide = when {
                            word.isEmpty() -> sh("Taşları prese diz. Geçerli kelimelerin burada birikir.",
                                "Place tiles in the press. Accepted words collect here.")
                            word.length < 3 -> sh("Yanlış seçtiğin taşı presten geri alabilirsin.",
                                "Tap the wrong tile in the press to return it.")
                            else -> sh("Kelimen hazırsa bas. Geçici puanın burada görünür.",
                                "Tap Print word to check your word.")
                        }
                        Text(guide, Modifier.fillMaxWidth().padding(bottom=8.dp)
                            .clip(RoundedCornerShape(12.dp)).background(CircuitBackground.copy(alpha=.91f))
                            .padding(horizontal=12.dp,vertical=9.dp),color=CircuitHeading,
                            textAlign=TextAlign.Center,lineHeight=18.sp,fontSize=13.sp,fontWeight=FontWeight.Bold)
                    }
                    if (word.length >= 3 && notice.contains(sh("sözlüğ","dictionary"), ignoreCase = true))
                        WordReviewButton(word,room.language)
                }
            }
            val stamped = if (event>0 && accepted.isNotBlank()) circuitUpper(accepted,room.language) else ""
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                Box(Modifier.widthIn(max=if(short) 330.dp else 452.dp)) {
                    WorkshopLetterComposer(room.letters,word,room.language,enabled,onWord,onSubmit,compact,
                        press=PressReceipt(stamped,event))
                }
            }
        }
    }
}
