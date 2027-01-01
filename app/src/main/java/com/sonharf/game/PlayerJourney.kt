package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import kotlinx.coroutines.*

internal fun nextJourneyMission(all: List<UnifiedMissionDto>) =
    all.filterNot { it.claimed }.minWithOrNull(compareByDescending<UnifiedMissionDto> { it.completed }
        .thenByDescending { it.progress.toDouble() / it.target.coerceAtLeast(1) }.thenBy { it.routeOrder })

@Composable internal fun JourneyNext(backend: OnlineGameBackend, onProgress: () -> Unit, onClubs: () -> Unit,
    onCosmetics: () -> Unit, onPro: () -> Unit, isPro: Boolean) {
    val user = backend.currentUserId()
    var next by remember(user) { mutableStateOf<UnifiedMissionDto?>(null) }
    var shared by remember(user) { mutableStateOf<ClubWeeklyMissionDto?>(null) }
    var club by remember(user) { mutableStateOf<MyClubDto?>(null) }
    LaunchedEffect(user) {
        if (user != null) {
            launch { next = runCatching { nextJourneyMission(backend.getUnifiedMissions()) }.getOrNull() }
            launch {
                club = runCatching { backend.getMyClub() }.getOrNull()
                if (club != null) shared = runCatching { backend.getClubWeeklyMissions()
                    .filterNot { it.claimed }.minByOrNull { it.targetPoints } }.getOrNull()
            }
        }
    }
    Surface(onClick=onProgress, shape=RoundedCornerShape(18.dp), color=CircuitRaised,
        border=BorderStroke(1.dp,CircuitBlue.copy(.6f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text(sh("Görevler ve İlerleme","Missions & Progress"),color=CircuitPlayer,fontSize=17.sp,fontWeight=FontWeight.Black)
            next?.let { goal ->
                Text(sh(goal.titleTr,goal.titleEn),color=CircuitText,fontSize=14.sp)
                LinearProgressIndicator(progress={ (goal.progress.toFloat()/goal.target.coerceAtLeast(1)).coerceIn(0f,1f) },
                    modifier=Modifier.fillMaxWidth(),color=CircuitHeading,trackColor=CircuitInk)
                Text((if(goal.completed) sh("Ödülünü al","Claim reward") else "${goal.progress} / ${goal.target}")+
                    "   ·   +${goal.rewardCoins} "+goldUnit(),color=CircuitHeading,fontWeight=FontWeight.Bold)
            } ?: Text(sh("Hızlı eğitim  ·  Günlük hedefler  ·  Sezon","Quick training  ·  Daily goals  ·  Season"),color=CircuitText,fontSize=13.sp)
        }
    }
    HomeDiscoveryCard(if (club == null) sh("Kulüp bul","Find a club") else sh("Kulübüm","My club"), club?.let {
        it.name+"   ·   "+sh("${it.memberCount} üye  ·  ${it.weeklyPoints} haftalık puan","${it.memberCount} members  ·  ${it.weeklyPoints} weekly points")+
            shared?.let { mission -> "\n"+when {
                mission.eligible -> sh("Kulüp ödülün hazır","Club reward available")
                mission.clubPoints<mission.targetPoints -> sh("Takım hedefine ${mission.targetPoints-mission.clubPoints} puan kaldı",
                    "${mission.targetPoints-mission.clubPoints} points to the team goal")
                else -> sh("Kişisel katkın ${mission.myPoints} / ${mission.minContribution}",
                    "Your contribution ${mission.myPoints} / ${mission.minContribution}")
            }}.orEmpty()
    } ?: sh("Kulübünü kur · Takımını bul · 5’e 5 savaş","Start a club · Find your team · Battle 5v5"),onClubs)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) { HomeDiscoveryCard(sh("İmzanı oluştur","Make it yours"),sh("Stil koleksiyonları","Style collections"),onCosmetics) }
        Box(Modifier.weight(1f)) { HomeDiscoveryCard(if(isPro) sh("PRO üyeliğim","My PRO") else sh("PRO'yu keşfet","Explore PRO"),sh("Reklamsız oyun","Ad-free play"),onPro) }
    }
}

@Composable internal fun PlayerJourney(backend: OnlineGameBackend, onBack: () -> Unit, onPlay: () -> Unit,
    onEvents: () -> Unit, onChoose:(PlayPath)->Unit, onGames:()->Unit,
    tab:Int, selectTab:(Int)->Unit) {
    BackHandler(onBack=onBack)
    Column(Modifier.fillMaxSize().background(if (tab == 0) LobbyPalette.Paper else CircuitInk)) {
        Row(Modifier.fillMaxWidth().background(CircuitBackground).horizontalScroll(rememberScrollState()).padding(horizontal=8.dp),
            horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick=onBack) { Text(sh("Geri","Back"),color=CircuitText) }
            listOf(sh("Görevler","Goals"),sh("Hızlı eğitim","Training"),sh("Sezon","Season")).forEachIndexed { index, label ->
                TextButton(onClick={selectTab(index)},contentPadding=PaddingValues(5.dp)) {
                    Text(label,color=if(tab==index) CircuitHeading else CircuitPlayer,fontWeight=FontWeight.Bold)
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when(tab) {
                0 -> MainRetentionScreen(backend,onBack,onPlay,onEvents,onChoose,onGames,embedded=true)
                1 -> QuickTraining { onChoose(PlayPath.LAST) }
                else -> MetaProgressV2Screen()
            }
        }
    }
}

@Composable internal fun QuickTraining(onPlay: () -> Unit) {
    val en = SonHarfUiState.isEnglish
    var step by remember(en) { mutableIntStateOf(0) }
    var word by remember(en) { mutableStateOf("") }
    var retry by remember(en) { mutableStateOf(false) }
    LaunchedEffect(step) { ArenaMetrics.record("training",step.toString()) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(sh("İlk düellon","Your first duel"),color=CircuitHeading,fontSize=24.sp,fontWeight=FontWeight.Black)
        LinearProgressIndicator(progress={step/2f},modifier=Modifier.fillMaxWidth(),color=CircuitPlayer)
        when(step) {
            0 -> {
                Text(sh("SON HARF   ·   KALEM","LAST LETTER   ·   TEAM"),color=CircuitText,fontWeight=FontWeight.Bold,fontSize=22.sp)
                Text(sh("Zinciri M ile başlayan bir kelimeyle sürdür.","Continue the chain with a word starting with M."),color=CircuitPlayer)
                listOf(sh("ELMA","APPLE"),sh("MASA","MINT"),sh("KUŞ","BIRD")).forEachIndexed { i, choice ->
                    OutlinedButton(onClick={ retry=i!=1; if(!retry) { step=1; SonHarfSoundFx.tap() } },modifier=Modifier.fillMaxWidth()) {
                        Text(choice,color=CircuitText)
                    }
                }
            }
            1 -> {
                Text(sh("ATÖLYE   ·   ELMA","WORKSHOP   ·   TEAM"),color=CircuitText,fontWeight=FontWeight.Bold,fontSize=22.sp)
                Text(sh("Taşlara sırayla dokunarak ELMA yaz. Ardından KELİMEYİ BAS’a dokun.",
                    "Tap the tiles to spell TEAM. Then tap PRINT WORD."),color=CircuitPlayer)
                WorkshopLetterComposer(if(en) "maetird" else "alemktr",word,if(en)"en" else "tr",true,
                    onWord={word=it;retry=false},onSubmit={
                        retry=word!=sh("ELMA","TEAM")
                        if(!retry){ step=2; SonHarfSoundFx.streak() }
                    },press=PressReceipt(),practice=true)
            }
            else -> {
                Text(sh("Hazırsın!","You’re ready!"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=28.sp)
                Text(sh("İki denemeyi de tamamladın. Şimdi Son Harf’te bir rakiple oyna.",
                    "You finished both exercises. Play Last Letter against an opponent."),color=CircuitText)
                Button(onClick=onPlay,modifier=Modifier.fillMaxWidth()) { Text(sh("Son Harf oyna","Play Last Letter")) }
                TextButton(onClick={step=0;word=""}) { Text(sh("Yeniden dene","Try again"),color=CircuitPlayer) }
            }
        }
        if(retry) Text(sh("Tekrar dene. Yukarıdaki örneğe bak.","Try again. Look at the example above."),color=CircuitOpponent)
    }
}

/** Coarse events only. No keystrokes, player names, room IDs or purchase tokens. */
internal object ArenaMetrics {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    fun record(event: String, value: String = "") {
        if (!SupabaseProvider.configured) return
        scope.launch {
            runCatching {
                withTimeout(4000) {
                    val backend = OnlineGameBackend()
                    if (backend.currentUserId() != null) backend.logUnifiedEvent("kt_"+event, BuildConfig.VERSION_CODE.toString()+"|"+value)
                }
            }
        }
    }
}
