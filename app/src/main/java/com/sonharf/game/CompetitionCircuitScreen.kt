package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin

internal enum class CircuitMode(val key: String, val icon: ImageVector) {
    DEATHMATCH("deathmatch", Icons.Rounded.Bolt),
    MIND("mind", Icons.Rounded.Psychology),
    CASTLES("castles", Icons.Rounded.Castle),
    THRONE("throne", Icons.Rounded.WorkspacePremium),
    CLUBS("clubs", Icons.Rounded.Groups);
    val title get() = when(this) {
        DEATHMATCH -> sh("Ölüm Kalım", "Sudden Death")
        MIND -> sh("Akıl Savaşı", "Battle of Wits")
        CASTLES -> sh("Üç Kale", "Three Castles")
        THRONE -> sh("Üçlü Düello", "Triple Duel")
        CLUBS -> sh("Taht Savaşı · Kulüpler", "Throne War · Clubs")
    }
    val detail get() = when(this) {
        DEATHMATCH -> sh("İki raund kazan. 1–1’de aynı anda 10 saniyelik final.", "Win two rounds. At 1–1, play the same ten-second final.")
        MIND -> sh("Aynı 7 harf, 60 saniye. Ortak kelime: 0. Farklı kelime: harf başına 10.", "Same 7 letters, 60 seconds. Shared words: 0. Unique words: 10 per letter.")
        CASTLES -> sh("90 saniyede üç kaleyi ele geçir. Kelimenle saldır veya surlarını onar.", "Capture three castles in 90 seconds. Attack or repair with your words.")
        THRONE -> sh("Aynı rakiple üç oyun; ikisini kazan. Bireysel seri, kulüp tahtını etkilemez.", "Three games with one rival; win two. A personal series never claims the club throne.")
        CLUBS -> sh("5’e 5, 120 saniye. Galibiyetler ve bölgelerle kulübün tahtı kazansın.", "5 vs 5, 120 seconds. Win wars and territory for your club's crown.")
    }
}

@Composable internal fun CircuitEntryCard(onClick: () -> Unit) {
    Surface(onClick=onClick, shape=RoundedCornerShape(22.dp), color=CircuitBackground,
        border=BorderStroke(1.dp,CircuitGold.copy(.7f)), modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Rounded.WorkspacePremium,null,tint=CircuitHeading,modifier=Modifier.size(32.dp))
            Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                Text(sh("TAHT ARENASI","THRONE ARENA"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=15.sp,letterSpacing=1.sp)
                Text(sh("5’e 5 kulüp savaşı · Taht için fethet","5v5 club war · Conquer the throne"),color=CircuitText.copy(.8f),fontSize=11.sp)
            }
            Icon(Icons.Rounded.ChevronRight,null,tint=CircuitPlayer)
        }
    }
}

private fun circuitError(error: Throwable): String {
    val raw=error.toString()
    return when {
        "circuit_club_required" in raw -> sh("Önce bir kulübe katıl veya kulübünü kur.","Join or create a club first.")
        "circuit_wrong_club" in raw -> sh("Bu savaş iki farklı kulübün oyuncularına açık.","This war is reserved for its two clubs.")
        "circuit_team_full" in raw -> sh("Takımın beş kişilik kadrosu doldu.","Your team's five-player roster is full.")
        "circuit_room_missing" in raw || "circuit_room_closed" in raw -> sh("Oda bulunamadı veya maç başladı. Kodu kontrol et.","Room not found or the match has started. Check the code.")
        "circuit_rematch_unavailable" in raw -> sh("Bu kadroyla rövanş açılamıyor. Yeni bir oda kur.","This roster cannot rematch. Open a new room.")
        "circuit_already_playing" in raw -> sh("Önce devam eden arena maçını tamamla.","Finish your current arena match first.")
        "circuit_duplicate_word" in raw -> sh("Bu kelime zaten kullanıldı.","This word has already been used.")
        "circuit_letters_mismatch" in raw -> sh("Yalnızca raftaki harfleri, verildiği sayıda kullan.","Use only the rack letters, with their available counts.")
        "circuit_target_mismatch" in raw -> sh("Kelime hedef harfle başlamalı.","Your word must start with the target letter.")
        "circuit_word_length" in raw -> sh("En az 3 harfli bir kelime kur.","Build a word with at least 3 letters.")
        "circuit_invalid_word" in raw -> sh("Kelime oyun sözlüğünde bulunamadı.","Word not found in the game dictionary.")
        "circuit_not_your_turn" in raw -> sh("Hamle sırası rakibinde.","It is your rival's turn.")
        "circuit_defend_own_castle" in raw -> sh("Savunmak için kendi kaleni seç.","Choose your own castle to defend.")
        "circuit_attack_enemy_castle" in raw -> sh("Saldırmak için tarafsız veya rakip kaleyi seç.","Choose a neutral or rival castle to attack.")
        "circuit_castle_full" in raw -> sh("Bu kalenin surları tamamen sağlam.","This castle's walls are already fully repaired.")
        "circuit_too_fast" in raw -> sh("Bir an bekleyip tekrar gönder.","Wait a moment and submit again.")
        "circuit_not_participant" in raw -> sh("Bu maçın oyuncusu değilsin.","You are not a participant in this match.")
        else -> sh("Bağlantı kurulamadı. Hamlen korunuyor; yeniden deneyebilirsin.","Connection unavailable. Your word is kept; you can retry.")
    }
}

@Composable internal fun CompetitionCircuitScreen(onBack: () -> Unit, initialMode: String = "clubs", initialCode: String = "") {
    var choosing by remember { mutableStateOf(false) }
    var enterCode by remember(initialCode) { mutableStateOf(initialCode.isNotBlank()) }
    var practice by remember { mutableStateOf<CircuitMode?>(null) }
    val selectedPractice=practice
    if(selectedPractice!=null) {
        PracticeWarScreen(selectedPractice) { practice=null }
        return
    }
    var aiPractice by remember { mutableStateOf(false) }
    if (aiPractice) {
        WorkshopAiScreen(onBack = { aiPractice = false })
        return
    }
    val context=LocalContext.current
    val backend=remember { OnlineGameBackend() }
    val user=backend.currentUserId()
    val prefs=remember { context.getSharedPreferences("competition_circuit",ContextMode) }
    val scope=rememberCoroutineScope()
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    val lock=remember { Mutex() }
    val foreground=rememberAppForeground()
    var room by remember { mutableStateOf<CircuitRoom?>(null) }
    var mode by remember { mutableStateOf(CircuitMode.entries.firstOrNull { it.key==initialMode } ?: CircuitMode.MIND) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var syncError by remember { mutableStateOf("") }
    var code by remember(initialCode) { mutableStateOf(initialCode) }
    var word by remember { mutableStateOf("") }
    var target by remember { mutableIntStateOf(1) }
    var defense by remember { mutableStateOf(false) }
    var region by remember { mutableIntStateOf(4) }
    var map by remember { mutableStateOf<CircuitWarMap?>(null) }
    var season by remember(user) { mutableStateOf<ClubSeasonState?>(null) }
    var seasonUnavailable by remember(user) { mutableStateOf(false) }
    var exit by remember { mutableStateOf(false) }
    var clubs by remember { mutableStateOf(false) }
    var lastAccepted by remember { mutableStateOf("") }
    var burst by remember { mutableLongStateOf(0L) }
    // A retry of the same word and phase reuses the request ID, including after an uncertain response.
    var requestKey by remember { mutableStateOf<CircuitMoveIntent?>(null) }
    var requestId by remember { mutableStateOf("") }
    fun accept(next: CircuitRoom) {
        if(room?.id!=next.id || room?.phaseNo!=next.phaseNo) { word=""; target=1; defense=false; requestKey=null; lastAccepted=""; burst=0L; keyboard?.hide();focus.clearFocus() }
        syncError=""
        room=next
        if(user!=null) prefs.edit().putString("room:$user",next.id).apply()
    }
    fun request(block: suspend () -> CircuitRoom) {
        if(busy) return
        busy=true;notice=""
        scope.launch {
            try {
                withTimeoutOrNull(12_000L) {
                    lock.withLock { accept(block()) }
                    true
                } ?: throw java.io.IOException("arena_request_timeout")
            }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { notice=circuitError(e) }
            finally { busy=false }
        }
    }
    fun forget() {
        if(user!=null) prefs.edit().remove("room:$user").apply()
        room=null;word="";notice="";syncError="";requestKey=null
    }
    LaunchedEffect(user) {
        val saved=user?.let { prefs.getString("room:$it",null) } ?: return@LaunchedEffect
        try {
            withTimeoutOrNull(8_000L) {
                lock.withLock { val next=CompetitionCircuit.state(saved);if(next.status=="cancelled")forget()else accept(next) }
                true
            } ?: throw java.io.IOException("arena_restore_timeout")
        }
        catch(e:CancellationException){throw e}
        catch(e:Exception){notice=circuitError(e)}
    }
    val rematchPending=room?.players?.firstOrNull { it.id==user }?.rematch==true
    LaunchedEffect(room?.id,foreground,rematchPending) {
        if(!foreground) return@LaunchedEffect
        val id=room?.id ?: return@LaunchedEffect
        while(true) {
            delay(if(room?.status=="waiting" || room?.status=="finished") 1800L else 900L)
            if(room?.status in listOf("finished","cancelled") && !rematchPending) break
            try { lock.withLock {
                if (room?.id != id) return@withLock
                val fresh = kotlinx.coroutines.withTimeoutOrNull(4500L) {
                    val next = CompetitionCircuit.state(id)
                    if (next.rematchId != null && rematchPending) CompetitionCircuit.state(next.rematchId) else next
                } ?: throw java.io.IOException("arena_sync_timeout")
                if (room?.id == id) accept(fresh)
            } }
            catch(e:CancellationException){throw e}
            catch(e:Exception){if(room?.id==id)syncError=circuitError(e);delay(1800)}
        }
    }
    LaunchedEffect(mode,foreground,room?.id) {
        if(mode!=CircuitMode.CLUBS || !foreground || room!=null) return@LaunchedEffect
        while(true) {
            try {
                map=withTimeoutOrNull(8_000L) { CompetitionCircuit.warMap() }
                    ?: throw java.io.IOException("arena_map_timeout")
            }
            catch(e:CancellationException){throw e}
            catch(e:Exception){notice=circuitError(e)}
            delay(20_000)
        }
    }
    LaunchedEffect(mode,foreground,room?.id,user) {
        if(mode!=CircuitMode.CLUBS || !foreground || room!=null || user==null) return@LaunchedEffect
        while(true) {
            try {
                season=withTimeoutOrNull(8_000L) { CompetitionCircuit.clubSeason() }
                    ?: throw java.io.IOException("club_season_timeout")
                seasonUnavailable=false
            } catch(e:CancellationException){throw e}
            catch(e:Exception){seasonUnavailable=true}
            delay(45_000)
        }
    }
    val current=room
    fun back() { when { clubs->clubs=false;current==null->onBack();current.status in listOf("finished","cancelled")->forget();else->exit=true } }
    BackHandler { back() }
    var chat by remember(clubs) { mutableStateOf<ConversationRoom?>(null) }
    val channel=chat
    if(clubs && channel!=null) {
        Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
            ConversationScreen(channel,onBack={chat=null})
        }
        return
    }
    if(choosing && current==null) AlertDialog(onDismissRequest={choosing=false},containerColor=CircuitBackground,
        title={Text(sh("Mod seç","Choose mode"),color=CircuitHeading)},
        text={LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                items(CircuitMode.entries.sortedBy { if(it==CircuitMode.CLUBS) 0 else 1 }) { item ->
                    ArenaBanner(item,item.detail,if(item==mode) sh("Seçili","Selected") else sh("Seç  ›","Select  ›")) {
                        mode=item; notice=""; choosing=false
                    }
                }
        }},
        confirmButton={TextButton(onClick={choosing=false}){Text(sh("Kapat","Close"),color=CircuitHeading)}})
    Column(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={back()}){Icon(Icons.Rounded.ArrowBack,sh("Geri","Back"),tint=CircuitHeading)}
            Column(Modifier.weight(1f)) {
                Text(if(clubs)sh("KULÜBÜM","MY CLUB")else sh("TAHT ARENASI","THRONE ARENA"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=15.sp,letterSpacing=1.5.sp)

            }
            Icon(Icons.Rounded.Shield,null,tint=CircuitPlayer,modifier=Modifier.padding(12.dp).size(23.dp))
        }
        if(clubs) {
            Box(Modifier.weight(1f)){ClubCompetitionTab(onChat={chat=it})}
        } else if(current==null) {
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                item { ArenaBanner(mode,mode.detail,sh("Mod seç  ▾","Choose mode  ▾")) { if(!busy)choosing=true } }
                if (initialCode.isNotBlank() && code.length == 8) item {
                    Button(onClick={ request { CompetitionCircuit.join(code) } }, enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Text(sh("Davetle katıl","Accept invitation")+"  ·  "+code)
                    }
                }
                if(notice.isNotBlank())item { CircuitNotice(notice) }

                if (!enterCode && initialCode.isBlank() && mode in listOf(CircuitMode.CASTLES, CircuitMode.CLUBS)) {
                    item(key = "meydan") { MeydanCard(enabled = !busy) }
                }
                if(mode==CircuitMode.CLUBS) item { CircuitWarMapCard(map,region){region=it} }
                item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={request{CompetitionCircuit.open(mode.key,SonHarfUiState.language,true,region)}},enabled=!busy,
                        colors=ButtonDefaults.buttonColors(containerColor=CircuitGold,contentColor=CircuitInk),modifier=Modifier.weight(1f)) {
                        Text(if(busy)sh("BAĞLANIYOR","CONNECTING")else sh("RAKİP BUL","FIND RIVAL"),fontWeight=FontWeight.Black)
                    }
                    OutlinedButton(onClick={request{CompetitionCircuit.open(mode.key,SonHarfUiState.language,false,region)}},enabled=!busy,modifier=Modifier.weight(1f)) {
                        Text(sh("ÖZEL ODA","PRIVATE ROOM"),color=CircuitHeading,fontWeight=FontWeight.Bold)
                    }
                } }
                if (mode == CircuitMode.MIND) item {
                    OutlinedButton(onClick = { aiPractice = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.SmartToy, null, tint = CircuitPlayer)
                        Spacer(Modifier.width(8.dp))
                        Text(sh("AI İLE OYNA · 60 SANİYE", "PLAY AI · 60 SECONDS"), color = CircuitHeading, fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                        TextButton(onClick={enterCode=!enterCode},enabled=!busy){
                            Text(if(enterCode)sh("Kodu gizle","Hide code") else sh("Kodla katıl","Join by code"),color=CircuitHeading)
                        }
                        if(BuildConfig.BUILD_TYPE=="releaseCheck" || BuildConfig.DEBUG)
                            TextButton(onClick={practice=mode},enabled=!busy){ Text(sh("AI ile dene","Try vs AI"),color=CircuitPlayer) }
                    }
                }
                if(enterCode) item { OutlinedTextField(value=code,onValueChange={code=it.filter(Char::isLetterOrDigit).take(8).uppercase(Locale.ROOT)},
                    label={Text(sh("8 haneli oda kodu","8-character room code"))},singleLine=true,enabled=!busy,
                    keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Characters),
                    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=CircuitText,unfocusedTextColor=CircuitText,focusedLabelColor=CircuitHeading,unfocusedLabelColor=CircuitPlayer),
                    trailingIcon={IconButton(onClick={request{CompetitionCircuit.join(code)}},enabled=!busy&&code.length==8){Icon(Icons.Rounded.Login,sh("Odaya katıl","Join room"),tint=CircuitHeading)}},modifier=Modifier.fillMaxWidth()) }
                
                if (mode == CircuitMode.CLUBS) {
                    item { Text(sh("Kupa ve bölge için her takımdaki 5 oyuncunun da en az bir geçerli kelime göndermesi gerekir.",
                        "For trophies and territory, each of the five members on both teams must submit a valid word."),
                        color=CircuitMuted,fontSize=12.sp,lineHeight=17.sp) }
                    item { OutlinedButton(onClick={clubs=true},modifier=Modifier.fillMaxWidth()) { Text(sh("Kulüp Merkezi","Club Centre"),color=CircuitPlayer) } }
                    item { CircuitClubSeasonCard(season,seasonUnavailable || user==null) }
                }
            }
        } else if(current.status=="waiting") {
            CircuitWaiting(current,syncError.ifBlank { notice },busy,{exit=true})
        } else if(current.status=="finished") {
            CircuitResult(current,user.orEmpty(),busy,notice,onRematch={request{CompetitionCircuit.rematch(current.id)}},onExit={forget()})
        } else if(current.status=="cancelled") {
            Column(Modifier.weight(1f).padding(24.dp),verticalArrangement=Arrangement.Center) {
                Text(sh("Oda kapandı.","Room closed."),color=CircuitText,fontSize=24.sp)
                Button(onClick={forget()}){Text(sh("Yeni mücadele","New challenge"))}
            }
        } else {
            val now=serverNow(current.serverTime,current.id)
            CircuitMatch(current,user.orEmpty(),now,word,target,defense,busy||!foreground,syncError.ifBlank { notice },lastAccepted,burst,
                onWord={word=it;notice=""},onTarget={target=it},onDefense={defense=it},onSubmit={
                    val typed=word
                    // Freeze every move parameter before the coroutine waits for a room poll.
                    // A delayed request must never attack a newly selected castle or reuse its ID.
                    val intent=CircuitMoveIntent(current.id,current.phaseNo,CircuitRules.normalize(typed,current.language),target,defense)
                    if(intent!=requestKey){requestKey=intent;requestId=UUID.randomUUID().toString()}
                    val submissionId=requestId
                    request {
                        val result=CompetitionCircuit.submit(current,typed,submissionId,intent.target,intent.defense)
                        if(result.accepted==true) {
                            lastAccepted=typed;burst++;word="";requestKey=null
                            when {
                                result.lastAction == "capture" -> SonHarfSoundFx.castleCapture()
                                result.lastAction == "critical" -> SonHarfSoundFx.streak()
                                current.phase == "mind" -> SonHarfSoundFx.pressStrike()
                                else -> SonHarfSoundFx.wordAccepted()
                            }
                        } else notice=sh("Süre doldu. Sonraki aşama bekleniyor.","Time is up. Waiting for the next stage.")
                        result
                    }
                })
        }
    }
    if(exit && current!=null) AlertDialog(onDismissRequest={exit=false},title={Text(sh("Maçtan ayrıl?","Leave the match?"))},
        text={Text(if(current.status=="waiting")sh("Bekleme odası kapanır. Yeni bir oda açabilirsin.","The waiting room will close. You can open another room.")else sh("Ayrılırsan bire bir maçta hükmen kaybedersin. Kulüp savaşında takımın devam eder.","Leaving forfeits a duel. In a club war, your team continues."))},
        confirmButton={TextButton(onClick={
            if(!busy){busy=true;scope.launch {
                try {
                    withTimeoutOrNull(12_000L) {
                        lock.withLock { CompetitionCircuit.leave(current.id);forget();exit=false }
                        true
                    } ?: throw java.io.IOException("arena_leave_timeout")
                } catch(e:CancellationException) { throw e }
                catch(e:Exception) { notice=circuitError(e);exit=false }
                finally { busy=false }
            }}
        }){Text(sh("Ayrıl","Leave"))}},dismissButton={TextButton(onClick={exit=false}){Text(sh("Devam et","Continue"))}})
}

private const val ContextMode=android.content.Context.MODE_PRIVATE
private fun circuitTime(value:String?):Long=com.sonharf.game.data.parseServerInstant(value)?.toEpochMilli() ?: 0L
internal fun circuitUpper(value:String,language:String)=value.uppercase(if(language=="en")Locale.ENGLISH else Locale.forLanguageTag("tr"))

@Composable private fun CircuitNotice(text:String) {
    Text(text,color=Color(0xFFFFD6A4),fontSize=12.sp,lineHeight=17.sp,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF422F2A)).padding(11.dp))
}

@Composable private fun CircuitWaiting(room:CircuitRoom,notice:String,busy:Boolean,onLeave:()->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
        CircuitStudio(emotion="Idle",modifier=Modifier.fillMaxWidth().height(165.dp).clip(RoundedCornerShape(24.dp)))
        Text(sh("RAKİBİN BEKLENİYOR","WAITING FOR YOUR RIVAL"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=17.sp)
        Text(room.code,color=CircuitText,fontWeight=FontWeight.Black,fontSize=34.sp,letterSpacing=5.sp,
            modifier=Modifier.semantics{contentDescription=sh("Oda kodu ","Room code ")+room.code})
        Text(sh("Arkadaşın Taht Arenası’nda bu kodla katılabilir.","Your friend can join with this code in Throne Arena."),color=CircuitMuted,fontSize=13.sp,textAlign=TextAlign.Center)
        ArenaInvitation(room.code)
        room.createdAt?.let { start ->
            val waited = runCatching { java.time.Duration.between(java.time.Instant.parse(start), java.time.Instant.parse(room.serverTime)).seconds }.getOrNull()
            if (waited != null && waited >= 5) Text(sh("Bekleme süresi  ·  $waited sn","Waiting  ·  $waited s"), color=CircuitHeading, fontSize=12.sp)
        }
        if(room.format=="clubs")Text(sh("Her kulüpten 5 oyuncu gelince savaş başlar.","The war starts when both clubs have five players."),color=CircuitPlayer,fontSize=13.sp)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            for(side in 0..1)Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(CircuitSurface).padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(if(side==0)room.hostName.ifBlank{sh("Birinci taraf","Side one")}else room.guestName.ifBlank{sh("İkinci taraf","Side two")},color=if(side==0)CircuitPlayer else CircuitOpponent,fontWeight=FontWeight.Bold)
                room.players.filter{it.side==side}.forEach{Text(it.name,color=CircuitText,fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)}
                Text("${room.players.count{it.side==side}} / ${room.capacity/2}",color=CircuitHeading,fontWeight=FontWeight.Black)
            }
        }
        CircularProgressIndicator(color=CircuitPlayer,modifier=Modifier.size(28.dp),strokeWidth=2.dp)
        if(notice.isNotBlank())CircuitNotice(notice)
        OutlinedButton(onClick=onLeave,enabled=!busy){Text(sh("Beklemeyi iptal et","Cancel waiting"),color=CircuitHeading)}
    }
}

/** Stateless production scene, also rendered by the Android acceptance fixture. */
@Composable internal fun CircuitMatch(
    room:CircuitRoom,user:String,now:Long,word:String,target:Int,defense:Boolean,busy:Boolean,notice:String,
    acceptedWord:String="",burst:Long=0,assault:Boolean=false,onWord:(String)->Unit,onTarget:(Int)->Unit,onDefense:(Boolean)->Unit,onSubmit:()->Unit,
) {
    val starts=remember(room.startsAt){circuitTime(room.startsAt)}
    val countdown=CircuitRules.secondsLeft(starts,now)
    val deadline=remember(room.phase,room.endsAt,room.turnDeadline){if(room.phase=="deathmatch")minOf(circuitTime(room.endsAt),circuitTime(room.turnDeadline))else circuitTime(room.endsAt)}
    val seconds=CircuitRules.secondsLeft(deadline,now)
    val myTurn=room.phase!="deathmatch"||room.turnUser==user
    val activePlayer=room.players.any { it.id==user && !it.withdrawn }
    val enabled=CircuitRules.inputOpen(room.status,starts,deadline,now,busy,myTurn,activePlayer)
    val rack=room.phase in listOf("mind","castles")
    val validRack=!rack||CircuitRules.fits(word,room.letters,room.language)
    LaunchedEffect(seconds,room.phaseNo) {if(enabled&&seconds in 1..5)SonHarfSoundFx.heartbeat()}
    if (room.phase == "mind") {
        key(room.id, room.phaseNo) {
            WorkshopArena(room, user, countdown, seconds, enabled, word, notice, acceptedWord, burst, onWord, onSubmit)
        }
        return
    }
    val siege=room.phase=="castles"
    var model by remember(room.id){mutableStateOf(false)}
    val boosted=assault && siege && seconds in 1..20 && countdown==0
    val power=if(boosted)2 else 1
    val fort=room.castles.firstOrNull { it.slot==target }
    val defending=fort?.owner==room.mySide
    LaunchedEffect(siege,target,defending) {
        if(siege && defense!=defending) onDefense(defending)
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CircuitBackground,CircuitRaised,CircuitBackground)))) {
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            Text(when(room.phase){"mind"->sh("AKIL SAVAŞI","BATTLE OF WITS");"castles"->sh("ÜÇ KALE","THREE CASTLES");"final"->sh("SON 10 SANİYE","FINAL 10 SECONDS");else->sh("ÖLÜM KALIM","SUDDEN DEATH")},color=CircuitHeading,fontSize=15.sp,fontWeight=FontWeight.Black)
            if(siege) Text(if(model) "2D" else "3D",Modifier.clip(RoundedCornerShape(12.dp))
                .background(CircuitSurface).clickable { model=!model }.padding(horizontal=16.dp,vertical=7.dp),
                color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=13.sp)
            Text(when{countdown>0->"$countdown…";boosted->"×2  ${seconds}s";else->"${seconds}s"},
                color=if(seconds<=5 || boosted)CircuitOpponent else CircuitText,fontSize=23.sp,fontWeight=FontWeight.Black)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            for(side in 0..1) {
                val name=if(room.format=="clubs")if(side==0)room.hostName else room.guestName else room.players.firstOrNull{it.side==side}?.name.orEmpty()
                val score=if(side==0)room.score0 else room.score1
                Surface(shape=RoundedCornerShape(16.dp),color=CircuitSurface,border=BorderStroke(1.dp,if(side==room.mySide)CircuitBlue else CircuitRed),modifier=Modifier.weight(1f)) {
                    Row(Modifier.background(Brush.horizontalGradient(listOf((if(side==room.mySide)CircuitBlue else CircuitRed).copy(alpha=.13f),Color.Transparent))).padding(horizontal=9.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name,color=CircuitText,fontWeight=FontWeight.Bold,fontSize=14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(if(room.phase in listOf("mind","final"))sh("Geçici puan","Provisional score")else if(room.format in listOf("throne","deathmatch"))sh("Raund ","Rounds ")+(if(side==0)room.wins0 else room.wins1)else sh("Sancak ","Flags ")+(if(side==0)room.flags0 else room.flags1),color=CircuitHeading,fontSize=10.sp)
                        }
                        Text(CircuitRules.displayScore(score),color=if(side==room.mySide)CircuitPlayer else CircuitOpponent,fontWeight=FontWeight.Black,fontSize=22.sp)
                    }
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val extraRow = if(room.format=="throne") 24.dp else 0.dp
            val showTarget = siege && fort!=null && maxHeight >= 334.dp+extraRow
            val stageSize = if(siege) {
                val reserve = 96.dp + extraRow + if (showTarget) 100.dp else 0.dp
                (maxHeight-reserve).coerceIn(101.dp, maxOf(218.dp,maxWidth*.86f))
            } else (maxHeight-137.dp-extraRow).coerceIn(95.dp,maxOf(215.dp,maxWidth*.78f))
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=10.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth().height(stageSize).clip(RoundedCornerShape(18.dp)).border(1.dp,CircuitGold.copy(alpha=.6f),RoundedCornerShape(18.dp))) {
                if(siege) {
                    val castles=room.castles.map{if(it.owner<0)it else it.copy(owner=if(it.owner==room.mySide)0 else 1)}
                    if(model) CircuitStudio(asset="castles",event=room.eventSeq,castles=castles,modifier=Modifier.fillMaxSize())
                    else WarPanorama(castles,target,Modifier.fillMaxSize())
                }
                if(siege) Row(Modifier.fillMaxSize()) {
                    room.castles.forEach { castle ->
                        Box(Modifier.weight(1f).fillMaxHeight().clickable(enabled=enabled) {
                            onTarget(castle.slot)
                            onDefense(castle.owner==room.mySide)
                        }.semantics { contentDescription=sh("Kale seç ","Choose castle ")+(castle.slot+1) })
                    }
                } else {
                    LionStage(Modifier.fillMaxSize(),seconds<=5) {
                        val letter=circuitUpper(room.target,room.language)
                        Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(if(room.phase=="final") sh("FİNAL","FINAL") else sh("HEDEF","TARGET"),
                                color=Color(0xFFFFDB91),fontSize=12.sp,fontWeight=FontWeight.Black)
                            key(letter) {
                                DuelDie(letter.ifBlank{"?"},Color(0xFFFFF0C6),CircuitInk,Modifier.size((stageSize*.435f).coerceIn(54.dp,123.dp)).duelEntrance(),gold=true,large=true)
                            }
                        }
                        val total=when{room.phase=="final"->10f;room.lastAction=="critical"->12f;else->15f}
                        LinearProgressIndicator(progress={(seconds/total).coerceIn(0f,1f)},
                            modifier=Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(5.dp),
                            color=if(seconds<=5)CircuitRed else if(myTurn)CircuitBlue else CircuitGold,trackColor=CircuitInk)
                    }
                }
                if (!siege) HallStrike(room.eventSeq, !myTurn, Modifier.matchParentSize())
                if(!siege && !arenaLightEffects()) CircuitWordBurst(acceptedWord,burst)
            }
            if(room.format=="throne")Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                listOf(sh("Son Harf","Last Letter"),sh("Kuşatma","Siege"),sh("Atölye","Workshop")).forEachIndexed{i,label->Text("${i+1}. $label",color=if(room.roundNo==i+1)CircuitHeading else CircuitMuted,fontSize=11.sp,fontWeight=FontWeight.Bold)}
            }
            if(room.phase=="castles") {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    room.castles.forEach{castle->
                        val tint=when(castle.owner){room.mySide->CircuitPlayer;-1->CircuitHeading;else->CircuitOpponent}
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(CircuitSurface)
                            .border(if(target==castle.slot)2.dp else 1.dp,if(target==castle.slot)CircuitGold else tint.copy(.4f),RoundedCornerShape(12.dp))
                            .clickable(enabled=enabled){onTarget(castle.slot);onDefense(castle.owner==room.mySide)}.padding(5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(sh("KALE ","CASTLE ")+ (castle.slot+1) + if (target==castle.slot && word.length>=3)
                                ((if(defending) "  +" else "  −") + CircuitRules.previewStrength(castle.health,word.length,defending,power)) else "",color=tint,fontWeight=FontWeight.Black,fontSize=11.sp)
                            LinearProgressIndicator(progress={castle.health/100f},modifier=Modifier.fillMaxWidth().padding(top=6.dp,bottom=3.dp).height(4.dp),color=tint,trackColor=Color(0xFF284552))
                            Text("${castle.health} / 100",color=CircuitText,fontSize=11.sp,fontWeight=FontWeight.Bold)

                        }
                    }
                }
            }
            if (showTarget && fort!=null && seconds>0 && countdown==0) {
                SiegeTarget(fort,defending,word.length,power)
            }
            if (!siege) {
                if(room.lastAction=="critical")Text(sh("KRİTİK SALDIRI · 12 saniyelik hamle","CRITICAL ATTACK · 12-second turn"),color=CircuitOpponent,fontWeight=FontWeight.Black,fontSize=12.sp)
                if(room.lastWord.isNotBlank()) Text(circuitUpper(room.lastWord,room.language)+"   ›   "+circuitUpper(room.target,room.language),
                    Modifier.fillMaxWidth(),textAlign=TextAlign.Center,color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=17.sp)
            }
            val prompt=when {
                countdown>0->sh("İki taraf için ortak başlangıç…","The same countdown for both sides…")
                seconds==0->sh("Süre doldu · Sonuç doğrulanıyor","Time's up · Verifying the result")
                !myTurn->sh("HAMLE SIRASI RAKİPTE","RIVAL'S TURN")
                room.phase in listOf("mind","final")->sh("Kelimeler süre bitene kadar gizli.","Words stay hidden until time is up.")
                else->sh("HAMLE SIRASI SENDE","YOUR TURN")
            }
            if (!siege || countdown>0 || seconds==0) Text(prompt,Modifier.fillMaxWidth(),textAlign=TextAlign.Center,
                color=if(myTurn)CircuitHeading else CircuitOpponent,fontSize=13.sp,fontWeight=FontWeight.Bold)
            if(!siege && notice.isNotBlank())CircuitNotice(notice)
            if (word.length>=3 && notice.contains(sh("sözlüğ","dictionary"),ignoreCase=true)) WordReviewButton(word,room.language)
            if(!siege) {
                if(word.isEmpty()) Text(sh("KELİMENİ KUR","BUILD YOUR WORD"),color=CircuitMuted,
                    fontSize=17.sp,textAlign=TextAlign.Center,fontWeight=FontWeight.Bold,modifier=Modifier.fillMaxWidth().padding(10.dp))
                else DuelLetterRack(word,Modifier.fillMaxWidth().height(46.dp),preferred=40.dp,typing=true)
            }
        }
        }
        if(siege) key(room.id,room.phaseNo,room.letters) {
            SiegeTileDeck(room.letters,room.language,word,enabled,
                validRack && fort!=null && defending==defense && (!defending || fort.health<100),
                if(notice.isNotBlank()) notice else if(defending && fort?.health==100) sh("Kale sağlam. Başka bir kale seç.","Full health. Choose another castle.") else "",
                defending,onWord,onSubmit)
        } else EmbeddedWordKeyboard(word,room.language,enabled,submitEnabled=enabled&&word.length>=3&&validRack,maxLength=if(rack)7 else 24,onValueChange=onWord,onSubmit=onSubmit,modifier=Modifier.padding(top=6.dp))
    }
}

@Composable private fun CircuitWordBurst(word:String,event:Long) {
    val progress=remember{Animatable(1f)}
    LaunchedEffect(event){if(event>0){progress.snapTo(0f);progress.animateTo(1f,tween(850))}}
    if(event==0L||progress.value>=1f)return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val p=progress.value
        val glyphs=word.take(8)
        glyphs.forEachIndexed{i,ch->
            DuelDie(ch.toString(),CircuitGold,CircuitInk,Modifier.align(Alignment.Center).size(31.dp).graphicsLayer {
                val arc=sin(PI*p).toFloat()
                translationX=(i-(glyphs.length-1)/2f)*34.dp.toPx()*(.4f+p)
                translationY=-arc*65.dp.toPx()+p*p*22.dp.toPx()
                rotationZ=(i%2*2-1)*p*36f
                alpha=(1-p)*1.2f;scaleX=.7f+arc*.6f;scaleY=scaleX
            },gold=true,large=false)
        }
    }
}

@Composable internal fun CircuitResult(room:CircuitRoom,user:String,busy:Boolean,notice:String,onRematch:()->Unit,onExit:()->Unit,
    exitLabel:String? = null, rematchLabel:String? = null) {
    val won=room.winner==room.mySide
    val draw=room.winner==-1
    val voted=room.players.firstOrNull{it.id==user}?.rematch==true
    LaunchedEffect(room.id){if(won)SonHarfSoundFx.victory()else if(!draw)SonHarfSoundFx.defeat()}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
        item{Box(Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(24.dp))) {
            CircuitStudio(emotion=if(won)"Win"else if(draw)"Surprise"else"Lose",event=room.eventSeq,modifier=Modifier.fillMaxSize())
            if(won && !arenaLightEffects()) CircuitChampionRays()
            if(won && room.format=="throne") {
                val reduced = arenaLightEffects()
                val seal = remember(room.id) { Animatable(if(reduced) 1f else 0f) }
                LaunchedEffect(room.id, reduced) {
                    if (reduced) seal.snapTo(1f) else seal.animateTo(1f,tween(880))
                }
                Box(Modifier.align(Alignment.TopCenter).padding(top=6.dp).graphicsLayer {
                    val t = seal.value
                    translationY = -(1f-t)*40.dp.toPx()
                    rotationZ = (1f-t)*(-14f)
                    scaleX = .8f+.2f*t
                    scaleY = scaleX
                    alpha = t
                }) { ThroneCrown() }
                Box(Modifier.align(Alignment.CenterEnd).padding(end=17.dp).graphicsLayer {
                    translationY = (1f-seal.value)*(-64f.dp.toPx())
                    alpha = seal.value
                }.clip(RoundedCornerShape(15.dp)).background(CircuitSurface).padding(10.dp)) {
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.EmojiEvents,null,tint=CircuitHeading,modifier=Modifier.size(34.dp))
                        Text(sh("ŞAMPİYON","CHAMPION"),fontSize=9.sp,fontWeight=FontWeight.Black,color=CircuitHeading)
                    }
                }
            }
        }}
        item{Text(if(draw)sh("BERABERE","DRAW")else if(won&&room.format=="throne")sh("ÜÇLÜ DÜELLO ZAFERİ!","TRIPLE DUEL VICTORY!")else if(won)sh("ZAFER!","VICTORY!")else sh("RÖVANŞ ZAMANI","TIME FOR A REMATCH"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=30.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())}
        item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            for(side in 0..1)Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.weight(1f)) {
                Text(room.players.filter{it.side==side}.joinToString(" · "){it.name},color=CircuitText,fontSize=14.sp,maxLines=2,textAlign=TextAlign.Center)
                Text(if(side==0)room.score0.toString()else room.score1.toString(),color=if(side==room.mySide)CircuitPlayer else CircuitOpponent,fontSize=34.sp,fontWeight=FontWeight.Black)
                if(room.format in listOf("deathmatch","throne"))Text(sh("Kazanılan: ","Won: ")+if(side==0)room.wins0 else room.wins1,color=CircuitHeading,fontSize=13.sp)
            }
        }}
        if(room.streak>1)item{Text(sh("${room.streak} GALİBİYETLİK SERİ","${room.streak}-WIN STREAK"),color=CircuitPlayer,fontWeight=FontWeight.Black,modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center)}
        if(room.format=="clubs")item{Text(when(room.rewardReason){
            "practice"->"AI testi · Kupa ve kale ilerlemesi kaydedilmez."
            "awarded"->if(won)sh("Kulübüne +3 kupa!","+3 trophies for your club!")else sh("Kulübüne +1 kupa.","+1 trophy for your club.")
            "weekly_limit"->sh("Bu rakiple haftalık savaş ödülü daha önce alındı.","The weekly war reward for this rival has already been earned.")
            else->sh("Kupa için iki takımda da 5 ayrı oyuncu en az bir geçerli kelime üretmeli.","All five players on each team must submit a valid word to qualify for trophies.")
        },color=CircuitPlayer,fontSize=12.sp)}
        items(room.history){r->Text("${r.round}. ${when(r.phase){"mind"->sh("Akıl Savaşı","Battle of Wits");"castles"->sh("Üç Kale","Three Castles");"final"->sh("Eşzamanlı final","Simultaneous final");else->sh("Ölüm Kalım","Sudden Death")}}  ·  ${r.score0} – ${r.score1}",color=CircuitMuted,fontSize=13.sp)}
        item{Button(onClick=onRematch,enabled=!busy&&!voted,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=CircuitGold,contentColor=CircuitInk)){
            Text(if(voted)sh("RAKİBİN ONAYI BEKLENİYOR","WAITING FOR YOUR RIVAL")else rematchLabel ?: if(won)sh("RÖVANŞ VER","OFFER REMATCH")else sh("İNTİKAM MAÇI","REVENGE MATCH"),fontWeight=FontWeight.Black)
        }}
        item{OutlinedButton(onClick=onExit,modifier=Modifier.fillMaxWidth()){Text(exitLabel ?: sh("Arena merkezine dön","Back to arena"),color=CircuitPlayer)}}
        if(notice.isNotBlank())item{CircuitNotice(notice)}
        val personal = room.words.filter { it.userId == user }
        val unmatched = personal.filterNot { own -> own.shared ||
            (own.phase in listOf("mind","final") && room.words.any { other ->
                other.phaseNo == own.phaseNo && other.word == own.word &&
                room.players.any { it.id == other.userId && it.side != room.mySide }
            })
        }
        val series = room.format in listOf("throne", "deathmatch")
        val left = if (series) room.wins0 else room.score0
        val right = if (series) room.wins1 else room.score1
        val result = if (room.mySide==0) "$left  –  $right" else "$right  –  $left"
        if (personal.isNotEmpty() && room.format == "mind") item {
            val best = unmatched.maxByOrNull { it.points }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CircuitSurface).padding(14.dp)) {
                Text(sh("${unmatched.size} farklı  ·  ${personal.size-unmatched.size} ortak", "${unmatched.size} unique  ·  ${personal.size-unmatched.size} shared"),color=CircuitPlayer,fontWeight=FontWeight.Bold)
                if (best != null) Text(sh("En iyi kelimen  ·  ","Your best word  ·  ")+circuitUpper(best.word,room.language)+"  +"+best.points, color=CircuitHeading)
                else Text(sh("Ortak kelimeler sıfır puan. Bir sonraki turda daha az bilinen kelimeleri dene.","Shared words score zero. Try less common words next round."),color=CircuitText)
            }
        }
        item { ShareScoreButton(CircuitMode.entries.firstOrNull { it.key == room.format }?.title ?: sh("Taht Arenası","Throne Arena"),
            result, if (draw) sh("Beraberlik","Draw") else if (won) sh("Zafer","Victory") else sh("Rövanş zamanı","Rematch time")) }
        if(room.words.isNotEmpty())item{Text(sh("SON KELİMELER","RECENT WORDS"),color=CircuitHeading,fontWeight=FontWeight.Bold,fontSize=13.sp)}
        items(room.words.take(80)){w->
            val side=room.players.firstOrNull{it.id==w.userId}?.side
            val common=w.shared || (w.phase in listOf("mind","final")&&room.words.any{it.word==w.word&&it.phaseNo==w.phaseNo&&room.players.firstOrNull{p->p.id==it.userId}?.side!=side})
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CircuitSurface).padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(circuitUpper(w.word,room.language),color=if(side==room.mySide)CircuitPlayer else CircuitOpponent,fontWeight=FontWeight.Bold)
                Text(if(common)sh("ORTAK · 0","SHARED · 0")else "+${w.points}",color=if(common)CircuitMuted else CircuitHeading,fontWeight=FontWeight.Bold)
            }
        }
    }
}

@Composable private fun CircuitChampionRays() {
    val time=remember{Animatable(0f)}
    LaunchedEffect(Unit){time.animateTo(1f,tween(2200))}
    Canvas(Modifier.fillMaxSize()) {
        val p=time.value
        for(i in 0 until 36) {
            val start=(i*137%360)*PI/180
            val distance=(.13f+p*.65f)*size.minDimension
            val x=size.width*.5f+kotlin.math.cos(start).toFloat()*distance
            val y=size.height*.52f+sin(start).toFloat()*distance+p*p*20f
            drawCircle((if(i%3==0)CircuitBlue else CircuitGold).copy((1-p).coerceIn(0f,1f)),(2+i%3).dp.toPx(),Offset(x,y))
        }
    }
}

/** Only animate a real ownership transfer from two complete snapshots of the same week. */
internal fun changedWarRegions(before: CircuitWarMap?, after: CircuitWarMap?): Set<Int> {
    if (before == null || after == null || before.week != after.week) return emptySet()
    val prior = before.regions.associateBy { it.region }
    return after.regions.filter { current ->
        current.region in 0..8 && prior.containsKey(current.region) &&
            prior[current.region]?.owner != current.owner
    }.map { it.region }.toSet()
}

private fun warRegionName(region: Int): String = when(region) {
    0 -> sh("Kuzey Geçidi","North Pass")
    1 -> sh("Kar Hisarı","Snow Keep")
    2 -> sh("Şafak Burcu","Dawn Bastion")
    3 -> sh("Yeşil Vadi","Green Valley")
    4 -> sh("Taht Kalesi","Throne Citadel")
    5 -> sh("Gümüş Liman","Silver Harbor")
    6 -> sh("Ceviz Ormanı","Walnut Forest")
    7 -> sh("Güneş Ovası","Sun Plain")
    8 -> sh("Gece Burnu","Night Cape")
    else -> sh("Bölge","Region")
}

@Composable internal fun CircuitClubSeasonCard(season:ClubSeasonState?,unavailable:Boolean) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CircuitSurface).padding(14.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.EmojiEvents,null,tint=CircuitGold,modifier=Modifier.size(24.dp))
            Text(sh("KULÜP LİGİ","CLUB LEAGUE"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=14.sp,modifier=Modifier.weight(1f))
            if(season!=null) Text(sh("Hafta","Week")+" "+season.week+"/4",color=CircuitMuted,fontSize=12.sp)
        }
        if(unavailable) Text(sh("Sezon verisi şu anda güncellenemedi.","Season data could not refresh."),color=CircuitMuted,fontSize=12.sp)
        if(season==null) {
            if(!unavailable) Text(sh("Lig sıralaması yükleniyor…","Loading league standings…"),color=CircuitMuted,fontSize=12.sp)
        } else {
            val top=season.standings.take(3)
            if(top.isEmpty()) Text(sh("İlk galibiyeti kulübün kazansın!","Win the first battle for your club!"),color=CircuitText,fontSize=12.sp)
            (top+listOfNotNull(season.own?.takeIf { own->top.none { it.clubId==own.clubId } })).forEach { standing->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(CircuitRaised).padding(8.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text("#"+standing.rank,color=CircuitGold,fontWeight=FontWeight.Bold,fontSize=13.sp)
                    ClubEmblemBadge(standing.symbol,standing.tone,26.dp)
                    Text(standing.name,color=CircuitHeading,fontWeight=if(standing.clubId==season.myClubId)FontWeight.Bold else FontWeight.Normal,
                        fontSize=13.sp,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(sh("G","W")+" "+standing.wins+" · "+sh("B","T")+" "+standing.regions,color=CircuitText,fontSize=12.sp)
                }
            }
            if(season.myClubId!=null && season.own==null) Text(sh("Kulübünün henüz derecesi yok.","Your club is not ranked yet."),color=CircuitMuted,fontSize=12.sp)
            season.history.firstOrNull()?.let { previous->
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    if(previous.outcome=="crowned") ClubEmblemBadge(previous.symbol,previous.tone,24.dp)
                    Text(sh("Önceki sezon: ","Previous season: ")+when(previous.outcome){
                        "crowned"->previous.clubName
                        "contested"->sh("Berabere","Tied")
                        else->sh("Savaş yapılmadı","No wars")
                    },color=CircuitText,fontSize=12.sp)
                }
            }
            val older=season.history.drop(1)
            if(older.isNotEmpty()){
                var showHistory by remember { mutableStateOf(false) }
                TextButton(onClick={showHistory=!showHistory}){Text(if(showHistory)sh("Geçmişi gizle","Hide history")else sh("Sezon geçmişi","Season history"),color=CircuitPlayer)}
                if(showHistory) older.forEach { champion->
                    Text(champion.seasonStart+" · "+when(champion.outcome){
                        "crowned"->champion.clubName
                        "contested"->sh("Berabere","Tied")
                        else->sh("Savaş yapılmadı","No wars")
                    },color=CircuitText,fontSize=12.sp)
                }
            }
            Text(sh("G: galibiyet · B: bölge. Dört haftada bir yeni sezon. Eşitlikte ortak sıra; şampiyonluk yalnızca tek lider varsa verilir.",
                "W: wins · T: territories. New season every four weeks. Ties share rank; only a sole leader earns the title."),
                color=CircuitMuted,fontSize=11.sp)
        }
    }
}

@Composable internal fun CircuitWarMapCard(map:CircuitWarMap?,selected:Int,onSelect:(Int)->Unit) {
    var previous by remember { mutableStateOf<CircuitWarMap?>(null) }
    var changed by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val pulse=remember { Animatable(0f) }
    LaunchedEffect(map) {
        changed=changedWarRegions(previous,map)
        previous=map ?: previous
        if(changed.isNotEmpty()) {
            pulse.snapTo(1f)
            pulse.animateTo(0f,tween(1000))
            changed=emptySet()
        } else pulse.snapTo(0f)
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CircuitSurface).padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Text(sh("HAFTALIK SAVAŞ HARİTASI","WEEKLY WAR MAP"),color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=14.sp)
        val selectedParcel=map?.regions?.firstOrNull { it.region==selected }
        if(map==null) Text(sh("Harita yükleniyor…","Loading map…"),color=CircuitMuted,fontSize=12.sp)
        else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text(warRegionName(selected),color=CircuitHeading,fontWeight=FontWeight.Bold,fontSize=13.sp,modifier=Modifier.weight(1f))
            Text(selectedParcel?.name?.ifBlank{sh("Tarafsız","Neutral")}?:sh("Tarafsız","Neutral"),
                color=CircuitMuted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f),textAlign=TextAlign.End)
        }
        for(row in 0..2)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for(col in 0..2) {
                val index=row*3+col
                val parcel=map?.regions?.firstOrNull{it.region==index}
                val owner=parcel?.name?.ifBlank{sh("Tarafsız","Neutral")} ?: if(map==null)"…" else sh("Tarafsız","Neutral")
                val shape=RoundedCornerShape(12.dp)
                val flash=if(index in changed)pulse.value else 0f
                val selectedColor=if(selected==index)CircuitGold else CircuitRaised
                Box(Modifier.weight(1f).aspectRatio(1.28f).clip(shape).background(CircuitRaised)
                    .border(if(selected==index || flash>0f)2.dp else 1.dp,if(flash>0f)CircuitGold.copy(.45f+.55f*flash)else selectedColor,shape)
                    .clickable{onSelect(index)}
                    .semantics { contentDescription=warRegionName(index)+", "+owner },
                    contentAlignment=Alignment.Center) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.citadel_valley),
                        null,Modifier.matchParentSize(),alignment=when(col){0->Alignment.CenterStart;1->Alignment.Center;else->Alignment.CenterEnd},
                        contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x5005111C),Color(0xF2061121)))))
                    Canvas(Modifier.matchParentSize()) {
                        val tint=if(index==4)CircuitGold else if(index<3)CircuitPlayer else CircuitBlue
                        drawRect(Brush.verticalGradient(listOf(tint.copy(alpha=.16f),Color.Transparent)))

                        if(flash>0f)drawRect(CircuitGold.copy(alpha=flash*.20f))
                    }
                    Column(Modifier.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.graphicsLayer { scaleX=1f+.12f*flash;scaleY=scaleX }) {
                            if(parcel?.owner!=null) ClubEmblemBadge(parcel.symbol,parcel.tone,30.dp)
                            else androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.royal_keep),null,Modifier.size(37.dp))
                        }
                        Text(warRegionName(index),color=CircuitHeading,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Bold)
                        Text(owner,color=CircuitText,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if(changed.isNotEmpty()) Text(sh("Bölge sancağı değişti!","A territory changed hands!"),color=CircuitGold,fontWeight=FontWeight.Bold,fontSize=11.sp)
        map?.standings?.take(3)?.forEachIndexed{i,c->
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                ClubEmblemBadge(c.symbol,c.tone,24.dp)
                Text("${i+1}. ${c.name}  ·  ${c.trophies} 🏆",color=CircuitText,fontSize=12.sp)
            }
        }
        Text(sh("Galibiyet 3 kupa · Diğer sonuçlar 1 kupa. Aynı rakiple haftada bir ödüllü savaş. Her takımdan 5 farklı oyuncu geçerli kelime göndermeli. Taht için galibiyet, sonra bölge sayısı belirleyici.","Win: 3 trophies · Other results: 1. One rewarded war per rival each week. Five distinct players per side must submit valid words. The crown uses wins, then territories."),color=CircuitMuted,fontSize=10.sp,lineHeight=15.sp)
    }
}

@Composable private fun ThroneCrown() {
    val body = remember { androidx.compose.ui.graphics.Path() }
    Canvas(Modifier.size(52.dp,30.dp)) {
        val w=size.width
        val h=size.height
        body.reset()
        body.moveTo(0f,h*.2f)
        body.lineTo(w*.26f,h*.53f)
        body.lineTo(w*.5f,h*.04f)
        body.lineTo(w*.74f,h*.53f)
        body.lineTo(w,h*.2f)
        body.lineTo(w*.88f,h*.94f)
        body.lineTo(w*.12f,h*.94f)
        body.close()
        drawPath(body,Brush.linearGradient(listOf(Color(0xFFA45F16),Color(0xFFFFEAA1),Color(0xFFD49328))))
        drawLine(Color(0xFF824216),Offset(w*.12f,h*.88f),Offset(w*.88f,h*.88f),h*.06f)
        drawCircle(Color(0xFF017464),h*.13f,Offset(w*.5f,h*.6f))
        drawCircle(Color.White,h*.035f,Offset(w*.48f,h*.55f))
    }
}

/** Physical tile indices keep duplicate letters independent, including dotted/dotless I. */
internal fun siegeRackSlots(letters:String, word:String, language:String):List<Int> {
    val free=letters.indices.toMutableList()
    return word.map { c ->
        val slot=free.firstOrNull { circuitUpper(letters[it].toString(),language)==circuitUpper(c.toString(),language) } ?: -1
        free.remove(slot)
        slot
    }
}

/** Predictions use the same damage and repair functions as the existing local match. */
@Composable private fun SiegeTarget(fort:CircuitCastle,defend:Boolean,length:Int,power:Int) {
    val full = defend && fort.health>=100
    val tone = if(defend)Color(0xFF88F2DF) else Color(0xFFFFD385)
    val effect = CircuitRules.previewStrength(fort.health,length,defend,power)
    val perLetter = power*(if(defend)CircuitRules.defenseRepair(3) else CircuitRules.attackDamage(3))/3
    val title = sh("Kale","Castle") + " " + (fort.slot+1) + "  ·  " +
        if (defend) sh("Savun","Defend") else sh("Saldır","Attack")
    val detail = when {
        full -> sh("Kalen sağlam. Başka bir hedef seç.","Full health. Select another target.")
        length<3 -> if (defend) sh("Her harf +$perLetter onarım","+$perLetter repair per letter")
            else sh("Her harf $perLetter hasar","$perLetter damage per letter")
        defend -> sh("Geçerli kelimeyle +$effect onarım","Valid word repairs $effect HP")
        effect>=fort.health -> sh("Geçerli kelimeyle kale senin","Valid word captures this castle")
        else -> sh("Geçerli kelimeyle $effect hasar","Valid word deals $effect damage")
    }
    val shape = RoundedCornerShape(15.dp)
    Box(Modifier.fillMaxWidth().heightIn(min=88.dp).clip(shape).background(CircuitInk)
        .border(1.dp, CircuitGold.copy(alpha=.62f), shape)) {
        androidx.compose.foundation.Image(rememberArtPainter(if (defend) R.drawable.hall_keep else R.drawable.hall_bridge,
            ArtCache.HERO_MAX_WIDTH_PX),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color(0xFC061822),.52f to Color(0xEC07161E),1f to Color(0x180A1823))))
        androidx.compose.foundation.Image(rememberArtPainter(if(defend)R.drawable.royal_keep else R.drawable.royal_guard),
            null,Modifier.align(Alignment.BottomEnd).size(88.dp))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.76f).padding(horizontal=14.dp,vertical=8.dp)) {
            Text(title,color=tone,fontWeight=FontWeight.Bold,fontFamily=FontFamily.Serif,lineHeight=23.sp,fontSize=19.sp)
            Text(detail,color=Color.White,fontSize=12.sp,lineHeight=16.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable private fun SiegeTileDeck(letters:String,language:String,word:String,enabled:Boolean,valid:Boolean,
    notice:String,defense:Boolean,onWord:(String)->Unit,onSubmit:()->Unit) {
    var selected by remember { mutableStateOf(emptyList<Int>()) }
    fun spelling(slots:List<Int>)=slots.joinToString("") { circuitUpper(letters.getOrNull(it)?.toString().orEmpty(),language) }
    val slots=if(spelling(selected)==word) selected else siegeRackSlots(letters,word,language)
    SideEffect { if(selected!=slots) selected=slots }
    fun change(next:List<Int>) {
        selected=next
        onWord(spelling(next))
        SonHarfSoundFx.tileLand()
    }
    val tray = RoundedCornerShape(topStart=18.dp,topEnd=18.dp)
    Box(Modifier.fillMaxWidth().clip(tray).border(1.dp,CircuitGold.copy(.74f),tray)) {
        androidx.compose.foundation.Image(walnutTexture().asImageBitmap(),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0x7A1D0D09),Color(0xC8130C09))))
            .padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            if(notice.isNotBlank()) Text(notice,color=Color.White,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            val description=if(word.isBlank())sh("Kelime boş","Word empty") else sh("Kelime ","Word ")+word
            Row(Modifier.fillMaxWidth().semantics { contentDescription=description }
                .clip(RoundedCornerShape(14.dp)).background(Color(0xBB150B06)).border(1.dp, CircuitGold.copy(.42f), RoundedCornerShape(14.dp)).padding(4.dp),
                horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                repeat(maxOf(letters.length,word.length,1)) { i ->
                    val ch=word.getOrNull(i)
                    val remove=if(ch==null) "" else sh("Çıkar ","Remove ")+ch
                    Box(Modifier.weight(1f).height(39.dp).semantics { if(ch!=null) contentDescription=remove }.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(.09f))
                        .clickable(enabled=enabled&&ch!=null) { if(i in slots.indices) change(slots.filterIndexed { j,_->j!=i }) },
                        contentAlignment=Alignment.Center) {
                        if(ch!=null) Text(ch.toString(),color=Color(0xFFFFE4AC),fontFamily=FontFamily.Serif,fontSize=23.sp,fontWeight=FontWeight.Black)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                letters.forEachIndexed { i,ch ->
                    val used=i in slots
                    val label=circuitUpper(ch.toString(),language)
                    val rackDescription=sh("Raftaki ","Rack ")+label
                    Box(Modifier.weight(1f).heightIn(max=56.dp).aspectRatio(1f).semantics { contentDescription=rackDescription }.clickable(enabled=enabled&&!used) {
                        if(i !in selected) change(selected+i)
                    }) {
                        DuelDie(label,if(used)Color(0xFF385567)else Color(0xFFFFF0C6),
                            if(used)Color(0xFF8CA6B3)else CircuitInk,Modifier.fillMaxSize(),gold=!used,large=false)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                OutlinedButton(onClick={change(emptyList())},enabled=enabled&&word.isNotEmpty(),
                    colors=ButtonDefaults.outlinedButtonColors(contentColor=Color.White,disabledContentColor=Color(0xFFC4AF98)),
                    border=BorderStroke(1.dp,CircuitGold.copy(.52f))) { Text(sh("Temizle","Clear")) }
                IconButton(onClick={change(slots.dropLast(1))},enabled=enabled&&word.isNotEmpty()) {
                    Icon(Icons.Rounded.Backspace,sh("Geri al","Undo"),tint=Color.White)
                }
                Button(onClick=onSubmit,enabled=enabled&&valid&&word.length>=3,modifier=Modifier.weight(1f),
                    border=BorderStroke(1.dp,CircuitGold.copy(.82f)),
                    colors=ButtonDefaults.buttonColors(containerColor=if(defense)Color(0xFF215D85)else Color(0xFF00675D),
                        contentColor=Color.White,disabledContainerColor=Color(0xDD13292B),disabledContentColor=Color(0xFFD4C9B5))) {
                    Text(if(defense)sh("Savun","Defend") else sh("Saldır","Attack"),fontWeight=FontWeight.Black)
                }
            }
        }
    }
}
