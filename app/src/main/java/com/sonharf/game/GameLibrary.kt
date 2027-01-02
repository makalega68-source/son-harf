package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.UnifiedMissionDto
import com.sonharf.game.data.OnlineGameBackend
import com.sonharf.game.data.SupabaseProvider
import com.sonharf.game.data.getUnifiedMissions
import kotlinx.coroutines.delay

internal data class PuzzleStep(val path:PlayPath, val answered:Int)
@Composable internal fun rememberPuzzleStep(user:String):PuzzleStep {
    val context=LocalContext.current.applicationContext
    val en=SonHarfUiState.isEnglish
    val live=rememberAppForeground()
    var today by remember { mutableStateOf(dailyEventDay()) }
    LaunchedEffect(live) { while(live) { today=dailyEventDay(); delay(60000) } }
    return remember(user,today,en,live) {
        val prefs=context.getSharedPreferences("daily_word_events_v1",0)
        val pool=listOf(PlayPath.MISSING,PlayPath.MIX,PlayPath.MEMORY).map { p ->
            val key=eventProgressKey(user,today,en,requireNotNull(p.daily))
            PuzzleStep(p,prefs.getString(key,null).orEmpty().length.coerceAtMost(5))
        }
        pool.firstOrNull { it.answered in 1..4 } ?: pool.firstOrNull { it.answered==0 } ?: pool.first()
    }
}

@Composable internal fun GoalStrip(m:UnifiedMissionDto?, path:PlayPath?, puzzle:PuzzleStep, onClick:()->Unit) {
    val claim=m?.ready()==true
    val done=m==null && puzzle.answered==5
    val kind=when {
        claim->sh("Ödülün hazır","Reward ready")
        m?.scope=="weekly"->sh("Haftanın hedefi","Weekly goal")
        m!=null->sh("Günün hedefi","Daily goal")
        done->sh("Bugünün bulmacaları bitti","Today's puzzles complete")
        else->sh("Günün bulmacası","Daily puzzle")
    }
    val title=m?.localizedTitle()?.replace(": "," · ") ?: if(done)sh("Yarın yeni kelimeler seni bekliyor.","Fresh words arrive tomorrow.")
        else puzzle.path.title + " · " + sh("5 kelimeyi tamamla","Finish five words")
    val total=m?.target?.coerceAtLeast(1) ?: 5
    val current=(m?.progress ?: puzzle.answered).coerceIn(0,total)
    val action=when {
        claim -> sh("Ödülü gör","View reward")
        done -> sh("Sonucu gör","Results")
        m==null -> if(current>0)sh("Sürdür","Resume") else sh("Çöz","Solve")
        path==null -> sh("Görevler","Goals")
        else -> path.missionAction()
    }
    val edge=if(claim) LobbyBrand.Gold else Color(0xFF7EDACE)
    Surface(onClick=onClick,shape=RoundedCornerShape(18.dp),color=LobbyPalette.Paper,
        border=BorderStroke(1.dp,if(claim)edge else LobbyPalette.Line),modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal=13.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Icon(if(claim)Icons.Rounded.CardGiftcard else Icons.Rounded.Flag,null,
                        modifier=Modifier.size(17.dp),tint=LobbyPalette.Accent)
                    Spacer(Modifier.width(5.dp))
                    Text(kind,color=LobbyPalette.Accent,fontSize=12.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                    if(m!=null && m.rewardCoins>0) {
                        HfCoin(17.dp)
                        Text(" +${m.rewardCoins}",color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
                    }
                }
                Text(title,color=LobbyPalette.Ink,fontWeight=FontWeight.Bold,fontSize=14.sp,lineHeight=19.sp)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    LinearProgressIndicator(progress={current.toFloat()/total},
                        modifier=Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)),
                        color=LobbyPalette.Accent,trackColor=LobbyPalette.Line)
                    Text("  $current/$total",color=LobbyPalette.Ink,fontSize=12.sp,fontWeight=FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(Modifier.widthIn(max=115.dp).background(LobbyPalette.Soft,RoundedCornerShape(13.dp))
                .padding(start=11.dp,end=4.dp,top=9.dp,bottom=9.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(action,Modifier.weight(1f,fill=false),color=LobbyPalette.Ink,fontSize=12.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold)
                Icon(Icons.Rounded.ChevronRight,null,tint=LobbyPalette.Accent,modifier=Modifier.size(18.dp))
            }
        }
    }
}

@Composable internal fun GameLibrary(
    filter:PlayFilter,query:String,list:LazyListState,setFilter:(PlayFilter)->Unit,setQuery:(String)->Unit,
    onChoose:(PlayPath)->Unit,onMatches:()->Unit,onEvents:()->Unit,onTraining:()->Unit,onClubs:()->Unit,
    onBack:()->Unit,
    backend: OnlineGameBackend,
) {
    val field=rememberFieldStart()
    val matches=remember(filter,query) { gameChoices(filter,query) }
    val firstInSection=remember(matches) { matches.groupBy { it.section }.mapValues { it.value.first() } }
    val showSections=filter==PlayFilter.ALL && query.isBlank()
    val me=backend.currentUserId()
    val foreground=rememberAppForeground()
    var missions by remember(me) { mutableStateOf<List<UnifiedMissionDto>>(emptyList()) }
    var rewardUnavailable by remember(me) { mutableStateOf(false) }
    var reloadRewards by remember(me) { mutableIntStateOf(0) }
    LaunchedEffect(me, foreground, reloadRewards) {
        if (me.isNullOrBlank() || !foreground || !SupabaseProvider.configured) return@LaunchedEffect
        missions=emptyList()
        rewardUnavailable=false
        gameRequestResult { backend.getUnifiedMissions() }.onSuccess { missions=it }
            .onFailure { rewardUnavailable=true }
    }
    var editing by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    fun closeSearch() { setQuery("");editing=false }
    BackHandler(enabled=editing || filter!=PlayFilter.ALL) {
        if(editing) closeSearch() else setFilter(PlayFilter.ALL)
    }
    val filters=listOf(sh("Tümü","All"),sh("Tek kişi","Solo"),sh("Düello","Duel"),sh("Takım","Team"),sh("Hızlı","Quick"))
    Column(Modifier.fillMaxSize().background(LobbyPalette.Ground).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={ if(editing) closeSearch() else if(filter!=PlayFilter.ALL) setFilter(PlayFilter.ALL) else onBack() }){ Icon(Icons.Rounded.ArrowBack,sh("Geri","Back"),tint=LobbyPalette.Ink) }
            Text(sh("Oyunlar","Games"),Modifier.weight(1f),fontSize=22.sp,color=LobbyPalette.Ink,fontWeight=FontWeight.Black)
            TextButton(onClick=onMatches) { Text(sh("Maçlarım","Matches"),color=LobbyPalette.Accent,fontWeight=FontWeight.Bold) }
            IconButton(onClick={if(editing)closeSearch() else editing=true}) {
                Icon(if(editing)Icons.Rounded.Close else Icons.Rounded.Search,
                    if(editing)sh("Aramayı kapat","Close search") else sh("Oyun ara","Search games"),tint=LobbyPalette.Ink)
            }
        }
        if(editing) {
            OutlinedTextField(value=query,onValueChange={setQuery(it.take(50))},singleLine=true,
                modifier=Modifier.fillMaxWidth().padding(horizontal=14.dp).padding(bottom=6.dp),
                shape=RoundedCornerShape(16.dp),placeholder={Text(sh("Oyun adı veya konu ara","Game name or topic"))},
                trailingIcon={ if(query.isNotEmpty()) IconButton(onClick={setQuery("")}){ Icon(Icons.Rounded.Clear,sh("Temizle","Clear")) } })
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            PlayFilter.entries.forEachIndexed { i,f ->
                val focus=filter==f
                Box(Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(13.dp))
                    .background(if(focus) LobbyBrand.Gold else LobbyPalette.Paper)
                    .semantics { selected=focus }
                    .clickable(role=Role.Tab) {setFilter(f)}.padding(horizontal=10.dp,vertical=10.dp),
                    contentAlignment=Alignment.Center) {
                    Text(filters[i],color=if(focus) Color(0xff352408) else LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
                }
            }
        }
        val cue=when(filter) {
            PlayFilter.ALL->sh("İlk kez oynuyorsan Son Harf ile başla.","New here? Start with Last Letter.")
            PlayFilter.FAST->sh("Oyun süresi en fazla 2 dakika.","Rounds take up to 2 minutes.")
            PlayFilter.SOLO->sh("Rakip beklemeden kendi hızında oyna.","No opponent needed.")
            PlayFilter.DUEL->sh("Bir rakiple yarış. Süreler kartlarda yazıyor.","Compete with a rival. Check the time on each card.")
            PlayFilter.TEAM->sh("Bir kulübe katıl ve takımınla savaş.","Join a club to fight alongside your team.")
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f),state=list,contentPadding=PaddingValues(12.dp),
            verticalArrangement=Arrangement.spacedBy(9.dp)) {
            if(query.isEmpty()) item { Text(cue,color=LobbyPalette.Muted,fontSize=13.sp,lineHeight=18.sp,
                modifier=Modifier.padding(horizontal=4.dp)) }
            if(rewardUnavailable && query.isEmpty()) item {
                Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(sh("Görev ödülleri alınamadı. Oyunları açabilirsin.",
                        "Mission rewards unavailable. You can still open games."),
                        Modifier.weight(1f),color=LobbyPalette.Muted,fontSize=12.sp)
                    TextButton(onClick={reloadRewards+=1}) { Text(sh("Yenile","Refresh")) }
                }
            }
            if(matches.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(sh("Bu seçimde oyun bulunamadı.","No games match these filters."),color=LobbyPalette.Ink)
                    Button(onClick={closeSearch();setFilter(PlayFilter.ALL)}) {Text(sh("Tüm oyunları göster","Show all games"))}
                }
            }
            items(matches,key={it.name}) { game ->
                if(showSections && firstInSection[game.section]==game) {
                    Text(game.section.title, color=LobbyPalette.Ink, fontSize=15.sp,
                        fontWeight=FontWeight.Black, modifier=Modifier.padding(start=4.dp,top=6.dp,bottom=5.dp)
                            .semantics { heading() })
                }
                val mission=nextGameMission(game,missions)
                val group=when(game.kind) {
                    PlayKind.SOLO->sh("Tek kişi","Solo")
                    PlayKind.DUEL->sh("Düello","Duel")
                    PlayKind.TEAM->sh("Takım","Team")
                }
                val loading=game==PlayPath.FIELD && field.loading
                Surface(onClick={ if(game==PlayPath.FIELD)field.open() else onChoose(game) },
                    enabled=!loading,shape=RoundedCornerShape(17.dp),color=LobbyPalette.Paper,
                    border=BorderStroke(1.dp,LobbyPalette.Line),modifier=Modifier.fillMaxWidth()) {
                    Column {
                        // Art is the identity of the game, not a generic thumbnail. Text is always
                        // on a dark/opaque side of the banner. Image decode remains async and cached.
                        val shadow=Color(0xFF102422)
                        Box(Modifier.fillMaxWidth().heightIn(min=96.dp).background(shadow)) {
                            Box(Modifier.matchParentSize()) {
                                Image(rememberArtPainter(game.art,480),null,
                                    Modifier.align(Alignment.CenterEnd).fillMaxWidth(.70f).fillMaxHeight(),
                                    contentScale=ContentScale.Crop,alignment=Alignment.Center)
                                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                                    0f to shadow, .31f to shadow, .55f to shadow.copy(alpha=.88f),
                                    .74f to shadow.copy(alpha=.15f), 1f to shadow.copy(alpha=.03f))))
                                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Transparent, shadow.copy(alpha=.48f)))))
                            }
                            Row(Modifier.fillMaxWidth().heightIn(min=96.dp).padding(horizontal=14.dp,vertical=12.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end=42.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                    Text(group,color=Color(0xFFB7D6CE),fontSize=11.sp,lineHeight=14.sp,fontWeight=FontWeight.SemiBold)
                                    Text(if(loading)sh("Hazırlanıyor…","Loading…") else game.title,
                                        fontSize=20.sp,lineHeight=23.sp,fontWeight=FontWeight.Black,color=Color(0xFFFFE3AA))
                                }
                                Box(Modifier.size(34.dp).background(shadow.copy(alpha=.88f),RoundedCornerShape(10.dp))
                                    .border(1.dp,Color(0xFFD6B575),RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center) {
                                    Icon(Icons.Rounded.ChevronRight,null,Modifier.size(22.dp),tint=Color(0xFFFFD98D))
                                }
                            }
                        }
                        Column(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text(game.goal,fontSize=13.sp,lineHeight=18.sp,color=LobbyPalette.Ink)
                            Text(game.pace,color=LobbyPalette.Accent,fontWeight=FontWeight.SemiBold,fontSize=12.sp,lineHeight=16.sp)
                            if(mission!=null) {
                                HorizontalDivider(color=LobbyPalette.Line)
                                Text(mission.localizedTitle(),color=LobbyPalette.Ink,fontSize=12.sp,lineHeight=16.sp)
                                Text(sh("Görev ödülü","Mission reward")+" · ${mission.progress}/${mission.target} · +${mission.rewardCoins} Son Coin",
                                    color=LobbyPalette.Accent,fontWeight=FontWeight.Bold,fontSize=12.sp,lineHeight=16.sp)
                            }
                        }
                    }
                }
            }
            if(query.isEmpty() && filter==PlayFilter.TEAM) item { HomeDiscoveryCard(sh("Kulübüm","My club"),
                sh("Kulüp bul, kaleni ve evini gör.","Find a club and view your castle and home."),onClubs) }
            if(query.isEmpty() && filter in listOf(PlayFilter.SOLO,PlayFilter.ALL)) {
                item { HomeDiscoveryCard(sh("Hızlı eğitim","Training"),sh("Son Harf ve Atölye’yi puan kaybetmeden dene.","Practise the chain and the press without losing points."),onTraining) }
                item { HomeDiscoveryCard(sh("Etkinlikler ve kelime defteri","Events and journal"),sh("Turnuva saatlerini gör, kelimelerini tekrar et.","Check events and review saved words."),onEvents) }
            }
        }
    }
}
