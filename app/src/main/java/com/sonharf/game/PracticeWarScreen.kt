package com.sonharf.game

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.CircuitRoom
import com.sonharf.game.data.CircuitWord
import com.sonharf.game.data.SharedDictionaryService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant


@Composable internal fun PracticeWarScreen(initial:CircuitMode,exit:()->Unit) {
    var mode by remember { mutableStateOf<CircuitMode?>(null) }
    val selected=mode
    BackHandler { if(selected==null) exit() else mode=null }
    if(selected==CircuitMode.MIND) { WorkshopAiScreen({mode=null});return }
    Column(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={if(selected==null) exit() else mode=null}) {
                Icon(Icons.Rounded.ArrowBack,"Geri",tint=CircuitHeading)
            }
            Text((if(selected==null) "Antrenman" else if(selected==CircuitMode.CLUBS) "Kulüp Savaşı · 5×5" else selected.title),color=CircuitHeading,fontWeight=FontWeight.Bold)
        }
        if(selected==null) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(sh("Ödülsüz antrenman","Unranked practice"),color=CircuitHeading,fontWeight=FontWeight.Bold)
                MeydanCard()
                for(m in CircuitMode.entries.sortedBy { if(it==initial)0 else 1 }) {
                    val rush=m==CircuitMode.CLUBS || m==CircuitMode.CASTLES
                    val desc=if(rush) (if(m==CircuitMode.CLUBS)"5 × 5 · 120 sn" else "1 × 1 · 90 sn")+
                        sh(" · Son 20 saniye saldırı ve onarım ×2"," · Double damage and repair in the last 20 seconds")
                        else m.detail
                    ArenaBanner(m,desc,sh("Oyna  ›","Play  ›")){mode=m}
                }
            }
            return@Column
        }
        var run by remember { mutableIntStateOf(0) }
        key(selected,run) { PracticeMatch(selected,{run++},{mode=null}) }
    }
}

@Composable private fun PracticeMatch(mode:CircuitMode,retry:()->Unit,exit:()->Unit) {
    val context=LocalContext.current
    val lang=SharedDictionaryService.canonicalLanguage(SonHarfUiState.language)
    val foreground=rememberAppForeground()
    var engine by remember { mutableStateOf<PracticeWar?>(null) }
    var error by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(0L) }
    var view by remember { mutableStateOf<CircuitRoom?>(null) }
    fun clock()=SystemClock.elapsedRealtime()+1700000000000L
    LaunchedEffect(lang) {
        try {
            val words=SharedDictionaryService.preloadCanonical(context,lang)
            val game=withContext(Dispatchers.Default) {
                val source=KelimeAtolyesiEngine(words,lang)
                val racks=List(if(mode==CircuitMode.THRONE)2 else 1) {
                    CircuitRules.normalize(source.newRound(60).pool.joinToString("") { it.letter.toString() },lang)
                }
                PracticeWar(mode.key,lang,words,racks,rush=mode==CircuitMode.CLUBS || mode==CircuitMode.CASTLES)
            }
            now=clock()
            game.begin(now)
            engine=game
            view=game.view()
        } catch(e:CancellationException) { throw e } catch(e:Exception) { error=true }
    }
    val game=engine
    val room=view
    if(game==null || room==null) {
        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
            if(error) Button(onClick=retry){ Text("Sözlüğü yeniden yükle") } else CircularProgressIndicator()
        }
        return
    }
    LaunchedEffect(game,foreground) {
        while(foreground && game.room.status=="playing") {
            now=clock()
            game.tick(now)
            view=game.view()
            delay(150)
        }
    }
    if(room.status=="finished") {
        CircuitResult(room,"cpu0",false,"Antrenman · Ödülsüz",retry,exit,"Antrenmana dön","Tekrar oyna")
        return
    }
    key(room.phaseNo) {
        var word by remember { mutableStateOf("") }
        var target by remember { mutableIntStateOf(1) }
        var defense by remember { mutableStateOf(false) }
        var notice by remember { mutableStateOf("") }
        var accepted by remember { mutableStateOf("") }
        var burst by remember { mutableLongStateOf(0L) }
        CircuitMatch(room,"cpu0",now,word,target,defense,!foreground,notice,accepted,burst,assault=game.rush,
            onWord={word=it;notice=""},onTarget={target=it;notice=""},onDefense={defense=it;notice=""},onSubmit={
                if(game.room.phaseNo==room.phaseNo && foreground) {
                    val reason=game.submit(word,target,defense,clock())
                    if(reason==null) {
                        accepted=word;word="";burst++;notice="Kelime kabul edildi"
                        view=game.view()
                    } else notice=reason
                }
            })
    }
}
