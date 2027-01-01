package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.CompetitionCircuit
import com.sonharf.game.data.ClubKeepStatus
import kotlinx.coroutines.delay

internal val keepThresholds=listOf(0,1,3,6,10)
internal data class KeepProgress(val tier:Int,val remaining:Int,val fraction:Float)
internal fun keepProgress(wins:Int):KeepProgress {
    val total=wins.coerceAtLeast(0)
    val tier=keepThresholds.indexOfLast { total>=it }
    val next=keepThresholds.getOrNull(tier+1) ?: return KeepProgress(tier,0,1f)
    val base=keepThresholds[tier]
    return KeepProgress(tier,next-total,(total-base).toFloat()/(next-base))
}

private fun keepName(tier:Int)=when(tier) {
    0->sh("Gözcü Kulesi","Watchtower")
    1->sh("Taş Surlar","Stone Walls")
    2->sh("İkiz Kuleler","Twin Towers")
    3->sh("Sancak Hisarı","Banner Citadel")
    else->sh("Taç Kalesi","Crown Keep")
}

@Composable internal fun ClubKeepPanel(clubId:String,symbol:String,tone:String) {
    var status by remember(clubId){mutableStateOf<ClubKeepStatus?>(null)}
    var failed by remember(clubId){mutableStateOf(false)}
    var attempt by remember(clubId){mutableIntStateOf(0)}
    val foreground=rememberAppForeground()
    LaunchedEffect(clubId,foreground,attempt) {
        if(!foreground) return@LaunchedEffect
        while(true) {
            val result=gameRequestResult { CompetitionCircuit.clubKeep() }
            val data=result.getOrNull()
            failed=data==null || data.clubId!=clubId
            if(data!=null) status=data.takeIf { it.clubId==clubId }
            if(result.exceptionOrNull()?.message?.contains("club_membership_required")==true) status=null
            delay(60_000)
        }
    }
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        status?.let { ClubKeepCard(it.wins,symbol,tone) }
        if(failed) TextButton(onClick={failed=false;attempt++}) {
            Text(sh("Kale güncellenemedi · Yenile","Could not update castle · Retry"),color=LobbyPalette.ErrorText)
        } else if(status==null) LinearProgressIndicator(Modifier.fillMaxWidth(),color=LobbyPalette.Accent)
    }
}

@Composable internal fun ClubKeepCard(wins:Int,symbol:String,tone:String) {
    val p=keepProgress(wins)
    var tier by remember(p.tier) { mutableIntStateOf(p.tier) }
    val locked=tier>p.tier
    val selectedName=keepName(tier)
    val accent=LobbyPalette.Accent
    Surface(shape=RoundedCornerShape(22.dp),color=LobbyPalette.Paper,border=BorderStroke(1.dp,LobbyPalette.Line)) {
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(Modifier.padding(start=14.dp,end=14.dp,top=12.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(sh("Kulüp kalesi","Club keep"),Modifier.weight(1f),color=LobbyPalette.Ink,fontSize=18.sp,fontWeight=FontWeight.Black)
                Text(sh("Seviye ","Level ")+(p.tier+1)+"/5",color=accent,fontWeight=FontWeight.Bold,fontSize=13.sp)
            }
            Box(Modifier.fillMaxWidth().aspectRatio(2.016f)) {
                Image(rememberArtPainter(keepScenes[tier],ArtCache.HERO_MAX_WIDTH_PX),selectedName,
                    Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                ClubEmblemBadge(symbol,tone,38.dp,Modifier.align(Alignment.TopStart).padding(9.dp))
            }
            Column(Modifier.padding(start=12.dp,end=12.dp,bottom=12.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Text(if(tier==p.tier)selectedName else sh("Ön izleme · ","Preview · ")+selectedName,
                color=LobbyPalette.Ink,fontWeight=FontWeight.Bold,fontSize=16.sp)
            Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                keepThresholds.forEachIndexed { i,goal ->
                    val name=keepName(i)
                    val label=name+", "+goal+sh(" galibiyet"," wins")+
                        if(i>p.tier) sh(", kilitli",", locked") else sh(", açık",", unlocked")
                    Box(Modifier.weight(1f).height(51.dp).clip(RoundedCornerShape(10.dp))
                        .border(if(tier==i)2.dp else 1.dp,if(tier==i)Color(0xFFFFCE69) else LobbyPalette.Line,RoundedCornerShape(10.dp))
                        .background(if(tier==i)LobbyPalette.Soft else LobbyPalette.Ground)
                        .selectable(selected=tier==i,role=Role.Tab,onClick={if(tier!=i) SonHarfSoundFx.tileLand(); tier=i})
                        .semantics {contentDescription=label},contentAlignment=Alignment.Center) {
                        Image(rememberArtPainter(keepScenes[i],196),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                            Color.Black.copy(if(tier==i) .04f else .2f),Color.Black.copy(.85f)))))
                        Text(if(i<=p.tier)"✓ "+(i+1) else (i+1).toString(),
                            modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=4.dp),
                            color=if(tier==i)Color(0xFFFFD66E) else Color.White,fontWeight=FontWeight.Black,fontSize=14.sp)
                    }
                }
            }
            LinearProgressIndicator(progress={if(locked) (wins.toFloat()/keepThresholds[tier]).coerceIn(0f,1f) else if(tier<p.tier) 1f else p.fraction},modifier=Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(5.dp)),
                color=accent,trackColor=LobbyPalette.Line)
            val line=when {
                locked -> sh("Bu görünüm için ","This style needs ")+(keepThresholds[tier]-wins)+sh(" galibiyet daha."," more wins.")
                tier<p.tier -> sh("Bu kaleyi açtınız.","You have unlocked this castle.")
                p.remaining==0 -> sh("En yüksek seviyedesiniz.","Maximum level reached.")
                else -> keepName(p.tier+1)+sh(" için "," in ")+p.remaining+sh(" galibiyet daha."," more wins.")
            }
            Text("$wins "+sh("zafer · ","wins · ")+line,color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
            Text(sh("Ödüllü 5’e 5 zaferleriyle gelişir. Kalıcıdır ve ek güç vermez.",
                "Rewarded 5v5 wins count. The castle carries over between seasons and adds no combat power."),
                color=LobbyPalette.Muted,fontSize=12.sp,lineHeight=17.sp)
            }
        }
    }
}
