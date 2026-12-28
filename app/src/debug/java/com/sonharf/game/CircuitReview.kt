package com.sonharf.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sonharf.game.data.*
import java.time.Instant

/** Layout and GPU acceptance fixture only. It uses the production renderer and controls.
 * Live two-account rules are tested separately against the server; no fake match is published.
 */
@Composable internal fun CircuitReview(stage: String) {
    var word by remember { mutableStateOf("") }
    var target by remember { mutableIntStateOf(1) }
    var defense by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var burst by remember { mutableLongStateOf(0) }
    var accepted by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("Idle") }
    var forts by remember { mutableStateOf(listOf(CircuitCastle(0,0,80),CircuitCastle(1,-1,60),CircuitCastle(2,1,80))) }
    val now=remember { Instant.now() }
    val phase=when(stage){"circuit-castles"->"castles";"circuit-final"->"final";else->"mind"}
    val room=CircuitRoom(id="debug-circuit",code="ABCD1234",format=if(phase=="final")"deathmatch"else phase,
        language="tr",status=if(stage=="circuit-result")"finished"else"playing",phase=phase,
        roundNo=if(phase=="final")3 else 1,phaseNo=3,mySide=0,serverTime=now.toString(),
        startsAt=now.minusSeconds(1).toString(),endsAt=now.plusSeconds(if(phase=="final")10 else if(phase=="castles")90 else 60).toString(),
        letters="kalemir",target="k",score0=if(stage=="circuit-result")40 else 50,score1=if(stage=="circuit-result")0 else if(phase in listOf("mind","final"))-1 else 40,
        wins0=1,wins1=1,winner=if(stage=="circuit-result")0 else null,eventSeq=1,
        players=listOf(CircuitPlayer("qa-1","Ümit",0),CircuitPlayer("qa-2","Selin",1)),
        castles=forts,
        words=if(stage=="circuit-result")listOf(CircuitWord("qa-1","kalem",1,3,"mind",50),CircuitWord("qa-2","kalem",1,3,"mind",50),CircuitWord("qa-1","elma",1,3,"mind",40))else emptyList())
    Column(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding()) {
        if(stage=="circuit-obi") {
            CircuitStudio(emotion=mood,event=burst,modifier=Modifier.fillMaxWidth().weight(1f))
            Row(Modifier.fillMaxWidth()) {
                listOf("Win" to "Kutla","Lose" to "Üzül","Surprise" to "Şaşır","Excited" to "Heyecanlan").forEach{(clip,label)->
                    Button(onClick={mood=clip;burst++},modifier=Modifier.weight(1f)){Text(label)}
                }
            }
        } else if(stage=="circuit-result")CircuitResult(room,"qa-1",false,"",{},{})
        else CircuitMatch(room,"qa-1",now.toEpochMilli(),word,target,defense,false,notice,accepted,burst,
            onWord={word=it;notice=""},onTarget={target=it},onDefense={defense=it},onSubmit={
                if(word.length>=3 && (phase=="final" || CircuitRules.fits(word,room.letters,"tr"))) {
                    if(phase=="castles")forts=forts.map{f->if(f.slot!=target)f else if(defense)f.copy(health=(f.health+CircuitRules.defenseRepair(word.length)).coerceAtMost(100))else f.copy(health=(f.health-CircuitRules.attackDamage(word.length)).coerceAtLeast(0))}
                    accepted=word;word="";burst++;notice="Kelime kabul edildi"
                } else notice="Raftaki harfleri kullan"
            })
    }
}

/** Synthetic visual inputs only: actual capture and repair rules are verified by the server tests. */
@Composable internal fun CircuitCastleMotionReview() {
    var middle by remember { mutableStateOf(CircuitCastle(1,-1,60)) }
    var event by remember { mutableLongStateOf(0L) }
    Column(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding().padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Kale 2 · ${middle.health}",color=CircuitText)
        Text(if(middle.owner<0)"Tarafsız kale" else "Kale oyuncunun",color=CircuitText)
        CircuitStudio(asset="castles",event=event,castles=listOf(CircuitCastle(0,0,80),middle,CircuitCastle(2,1,80)),
            modifier=Modifier.fillMaxWidth().height(210.dp))
        Button(onClick={middle=middle.copy(health=15);event++}) { Text("SURLARA SALDIR") }
        Button(onClick={middle=middle.copy(health=75);event++}) { Text("SURLARI ONAR") }
        Button(onClick={middle=middle.copy(owner=0,health=100,captures=middle.captures+1);event++}) { Text("KALEYİ ELE GEÇİR") }
    }
}
