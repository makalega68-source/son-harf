package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class ConversationRoom(val clubId:String?=null,val name:String="")
internal fun newConversationLines(before:List<String>,after:List<String>):Int {
    if(before.isEmpty()) return 0
    val seen=before.toHashSet()
    return after.takeWhile { it !in seen }.distinct().size
}

@Composable
internal fun ConversationScreen(room:ConversationRoom,onBack:()->Unit) {
    BackHandler(onBack=onBack)
    val b=remember { if(SupabaseProvider.configured) OnlineGameBackend() else null }
    val user=b?.currentUserId()
    if(b==null || user==null) {
        MainScreenHeader(title=sh("Sohbet","Chat"),subtitle=sh("Oturum gerekli","Please sign in"),onBack=onBack)
        return
    }
    key(room,user) {
        val club=room.clubId
        var names by remember { mutableStateOf<Map<String,String>>(emptyMap()) }
        var nextRoster by remember { mutableLongStateOf(0L) }
        ConversationPage(room,user,onBack,
            fetch={
                check(b.currentUserId()==user)
                if(club==null) b.worldFeed() else {
                    val now=android.os.SystemClock.elapsedRealtime()
                    if(now>=nextRoster) {
                        val roster=b.getClubMembers(club)
                        check(roster.any { it.userId==user }) { "club_membership_required" }
                        names=roster.associate { it.userId to it.displayName }
                        nextRoster=now+60_000
                    }
                    b.getClubMessages(club).asReversed().map {
                        ConversationLine(it.id,it.senderId,names[it.senderId] ?: sh("Üye","Member"),it.body,it.createdAt)
                    }
                }
            },
            send={body,request->
                check(b.currentUserId()==user)
                if(club==null) b.sendWorld(body,request) else b.sendClubMessage(club,body)
            },
            moderate={line,block->
                check(b.currentUserId()==user)
                if(block) b.blockClubMember(line.senderId)
                else if(club==null) b.reportWorld(line) else b.reportClubMember(line.senderId)
            })
    }
}

private fun conversationError(message:String)=when {
    "world_membership_required" in message -> sh("Dünya sohbeti için üye girişi gerekli.","Sign in with a member account for world chat.")
    "club_membership_required" in message -> sh("Kulüp üyeliği gerekli.","Club membership required.")
    "chat_suspended" in message -> sh("Sohbet yetkin geçici olarak durduruldu.","Chat is temporarily suspended.")
    "chat_disabled" in message -> sh("Sohbet geçici olarak kapalı.","Chat temporarily unavailable.")
    "rate_limited" in message || "duplicate_message" in message -> sh("Biraz bekleyip tekrar dene.","Please wait before sending again.")
    "chat_invalid_text" in message -> sh("Mesajdaki geçersiz karakterleri kaldır.","Remove unsupported characters.")
    else -> sh("Bağlantı kurulamadı. Tekrar dene.","Connection failed. Try again.")
}

@Composable
internal fun ConversationPage(
    room:ConversationRoom,user:String,onBack:()->Unit,
    fetch:suspend ()->List<ConversationLine>,
    send:suspend (String,String)->Unit,
    moderate:suspend (ConversationLine,Boolean)->Unit,
) {
    val scope=rememberCoroutineScope()
    val list=rememberLazyListState()
    val foreground=rememberAppForeground()
    var rows by remember { mutableStateOf<List<ConversationLine>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var problem by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var request by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var sending by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var unread by remember { mutableIntStateOf(0) }
    var followSend by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ConversationLine?>(null) }
    var blocked by remember { mutableStateOf(emptySet<String>()) }
    var acting by remember { mutableStateOf(false) }
    val readFeed by rememberUpdatedState(fetch)
    val atBottom by remember { derivedStateOf { list.firstVisibleItemIndex==0 && list.firstVisibleItemScrollOffset==0 } }
    LaunchedEffect(atBottom) { if(atBottom) unread=0 }
    LaunchedEffect(foreground,refresh) {
        if(!foreground) return@LaunchedEffect
        var waitMs=4000L
        while(true) {
            val result=gameRequestResult { readFeed() }
            loading=false
            result.onSuccess { incoming->
                val fresh=incoming.filterNot { it.senderId in blocked }.distinctBy { it.id }
                if(rows!=fresh) {
                    val follow=followSend || (atBottom && !list.isScrollInProgress)
                    if(!follow) unread=(unread+newConversationLines(rows.map{it.id},fresh.map{it.id})).coerceAtMost(fresh.size)
                    rows=fresh
                    if(follow && rows.isNotEmpty()) { list.scrollToItem(0); unread=0 }
                }
                followSend=false
                problem=""
                waitMs=4000L
            }.onFailure {
                val raw=it.message.orEmpty()
                problem=conversationError(raw)
                if("membership_required" in raw || "chat_disabled" in raw) {
                    rows=emptyList()
                    unread=0
                    return@LaunchedEffect
                }
                waitMs=(waitMs*2).coerceAtMost(32000L)
            }
            delay(waitMs)
        }
    }
    val world=room.clubId==null
    val time=remember { DateTimeFormatter.ofPattern("dd.MM · HH:mm").withZone(ZoneId.systemDefault()) }
    Column(Modifier.fillMaxSize().background(LobbyPalette.Ground).imePadding()) {
        MainScreenHeader(title=if(world) sh("Dünya sohbeti","World chat") else sh("Kulüp sohbeti","Club chat"),
            subtitle=if(world) sh("Tüm üyeler görebilir","Visible to all members") else room.name,onBack=onBack)
        if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(problem.isNotEmpty()) TextButton(onClick={refresh++}) { Text(problem,color=LobbyPalette.ErrorText) }
        if(notice.isNotEmpty()) TextButton(onClick={notice=""}) { Text(notice,color=LobbyPalette.Ink) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(),state=list,reverseLayout=true,
                contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp,Alignment.Bottom)) {
                items(rows,key={it.id}) { line ->
                    val mine=line.senderId==user
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(mine) Arrangement.End else Arrangement.Start) {
                        Surface(shape=RoundedCornerShape(16.dp),color=if(mine)LobbyPalette.Soft else LobbyPalette.Paper,
                            modifier=Modifier.fillMaxWidth(.91f)) {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(12.dp)) {
                                    Text(if(mine) sh("Sen","You") else line.displayName,color=LobbyPalette.Accent,
                                        fontSize=13.sp,fontWeight=FontWeight.Bold)
                                    Text(line.body,color=LobbyPalette.Ink,fontSize=15.sp)
                                    Text(remember(line.createdAt){runCatching{time.format(Instant.parse(line.createdAt))}.getOrDefault("")},
                                        color=LobbyPalette.Muted,fontSize=11.sp)
                                }
                                if(!mine) IconButton(onClick={selected=line}) {
                                    Icon(Icons.Rounded.MoreVert,sh("Mesaj seçenekleri","Message options"),tint=LobbyPalette.Ink)
                                }
                            }
                        }
                    }
                }
            }
            if(!loading && problem.isBlank() && rows.isEmpty()) Text(sh("İlk mesajı sen gönder.","Send the first message."),
                Modifier.align(Alignment.Center),color=LobbyPalette.Muted)
            if(!atBottom) Button(onClick={scope.launch { list.scrollToItem(0) }},modifier=Modifier.align(Alignment.BottomCenter)) {
                Text(if(unread>0) sh("$unread yeni mesaj","$unread new messages") else sh("En yeniye git","Go to latest"))
            }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(value=draft,onValueChange={ if(it.length<=300 && it!=draft) {
                draft=it; request=UUID.randomUUID().toString(); notice=""
            } },maxLines=3,modifier=Modifier.weight(1f),
                label={Text(if(world)sh("Dünyaya yaz","Write to world") else sh("Kulübe yaz","Message club"))},
                colors=OutlinedTextFieldDefaults.colors(focusedTextColor=LobbyPalette.Ink,unfocusedTextColor=LobbyPalette.Ink,
                    focusedLabelColor=LobbyPalette.Accent,unfocusedLabelColor=LobbyPalette.Muted,cursorColor=LobbyPalette.Accent,
                    focusedBorderColor=LobbyPalette.Accent,unfocusedBorderColor=LobbyPalette.Muted))
            IconButton(enabled=draft.isNotBlank() && !sending && !loading,onClick={
                val body=draft.trim()
                val token=request
                sending=true
                scope.launch {
                    try {
                        gameRequestResult { send(body,token) }.onSuccess {
                            if(request==token) { draft=""; request=UUID.randomUUID().toString() }
                            notice=""
                            followSend=true
                            refresh++
                        }.onFailure { notice=conversationError(it.message.orEmpty()) }
                    } finally { sending=false }
                }
            }) { Icon(Icons.Rounded.Send,sh("Gönder","Send"),tint=if(draft.isBlank() || sending)LobbyPalette.Muted else LobbyPalette.Accent) }
        }
    }
    selected?.let { line ->
        fun act(block:Boolean) {
            acting=true
            scope.launch {
                try {
                    gameRequestResult { moderate(line,block) }.onSuccess {
                        if(block) {
                            blocked=blocked+line.senderId
                            rows=rows.filterNot { it.senderId in blocked }
                            notice=sh("Oyuncu engellendi.","Player blocked.")
                        } else notice=sh("Bildirimin alındı.","Report submitted.")
                    }.onFailure { notice=conversationError(it.message.orEmpty()) }
                } finally { acting=false; selected=null }
            }
        }
        AlertDialog(onDismissRequest={if(!acting)selected=null},title={Text(line.displayName)},
            text={Text(line.body,maxLines=4)},confirmButton={TextButton(enabled=!acting,onClick={act(true)}){Text(sh("Engelle","Block"))}},
            dismissButton={Row {
                TextButton(enabled=!acting,onClick={selected=null}){Text(sh("Vazgeç","Cancel"))}
                TextButton(enabled=!acting,onClick={act(false)}){Text(sh("Bildir","Report"))}
            }})
    }
}
