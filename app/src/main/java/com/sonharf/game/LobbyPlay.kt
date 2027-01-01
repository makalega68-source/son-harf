package com.sonharf.game

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun PlayHero(queue:HomeQueue, onPlay:()->Unit, onResume:(TurnTarget)->Unit,
    onMatches:()->Unit, onInvites:()->Unit, companion:@Composable BoxScope.()->Unit) {
    val count=queue.turns.size
    val first=queue.turns.firstOrNull()
    val invite=count==0 && queue.invites>0
    val normal=count==0 && !invite
    var demo by remember { mutableStateOf(false) }
    val top=when {
        invite -> sh("YENİ DAVET","INVITATION")
        count>0 -> sh("SIRA SENDE","YOUR TURN")
        else -> sh("İLK DURAK   •   1’E 1","START HERE   •   1 V 1")
    }
    val title=when {
        invite -> sh("Maç davetin var","Game invitation")
        count>1 -> sh("$count maç bekliyor","$count turns waiting")
        else -> first?.path()?.title ?: PlayPath.LAST.title
    }
    val detail=when {
        invite -> sh("Daveti incele ve oynamak istiyorsan kabul et.","Review your invitations and choose who to play.")
        count>1 -> sh("Devam eden maçlarından birini seç.","Choose a match to continue.")
        count==1 -> sh("Maçına dön ve sıradaki hamleni yap.","Resume your match and take your turn.")
        else -> sh("Son harfle yeni bir kelime bul. İki raundu kazan!","Start with the last letter. Win two rounds!")
    }
    val label=when {
        invite -> sh("Davetleri gör","View invites")
        count>1 -> sh("Maçları aç","View matches")
        count==1 -> sh("Maça dön","Resume")
        else -> sh("Son Harf oyna","Play Last Letter")
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
        .background(Color(0xFF0D2025)).border(1.dp,Color(0xFFC39853),RoundedCornerShape(22.dp))) {
        Image(rememberArtPainter(first?.path()?.art ?: R.drawable.hall_duel,ArtCache.HERO_MAX_WIDTH_PX),
            null,Modifier.matchParentSize(),contentScale=ContentScale.Crop,alignment=Alignment.CenterEnd)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color(0xFD051A22),
            .46f to Color(0xEC0B2228),.77f to Color(0x52051822),1f to Color(0x18031820))))
        Box(Modifier.matchParentSize().padding(start=171.dp,bottom=4.dp),content=companion)
        Column(Modifier.fillMaxWidth().padding(start=17.dp,top=14.dp,end=10.dp,bottom=12.dp)) {
            Text(top,color=Color(0xFFFFD486),fontWeight=FontWeight.Black,fontSize=11.sp,letterSpacing=1.sp)
            Text(title,Modifier.padding(top=3.dp),fontFamily=FontFamily.Serif,color=Color(0xFFFFEACA),
                fontSize=29.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold)
            Text(detail,Modifier.fillMaxWidth(.73f).padding(top=4.dp,bottom=9.dp),color=Color.White,
                fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Button(onClick={
                    when {
                        invite -> onInvites()
                        count>1 -> onMatches()
                        first!=null -> onResume(first)
                        else -> onPlay()
                    }
                },shape=RoundedCornerShape(14.dp),modifier=Modifier.heightIn(min=48.dp).weight(1f,fill=false),
                    colors=ButtonDefaults.buttonColors(containerColor=LobbyBrand.Gold,contentColor=Color(0xFF2E2108)),
                    contentPadding=PaddingValues(horizontal=14.dp,vertical=9.dp)) {
                    Icon(Icons.Rounded.PlayArrow,null,Modifier.size(23.dp))
                    Text(label,fontWeight=FontWeight.Black,fontSize=16.sp,lineHeight=19.sp)
                }
                if(normal) {
                    Spacer(Modifier.width(7.dp))
                    TextButton(onClick={demo=true},modifier=Modifier.heightIn(min=46.dp),
                        colors=ButtonDefaults.textButtonColors(containerColor=Color(0xCB061D26)),
                        contentPadding=PaddingValues(horizontal=10.dp)) {
                        Text(sh("Nasıl oynanır?","How to play"),fontWeight=FontWeight.Bold,color=Color.White,fontSize=12.sp)
                    }
                }
            }
        }
    }
    if(demo) FirstMoveDialog(null,{demo=false},{demo=false;onPlay()})
}

@Composable internal fun RowScope.QuickPlayTile(art:Int,title:String,detail:String,enabled:Boolean=true,action:()->Unit) {
    val shape=RoundedCornerShape(15.dp)
    Box(Modifier.weight(1f).heightIn(min=105.dp).clip(shape).background(Color(0xFF0E2225))
        .border(1.dp,Color(0xAAE0BC75),shape)
        .clickable(enabled=enabled, role=Role.Button, onClick=action)) {
        Image(rememberArtPainter(art,390),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.Transparent,.28f to Color(0x22081416),.64f to Color(0xDD031219),1f to Color(0xFF04151C))))
        Column(Modifier.align(Alignment.BottomStart).padding(start=9.dp,end=4.dp,top=42.dp,bottom=8.dp)) {
            Text(title,fontWeight=FontWeight.Black,fontSize=14.sp,lineHeight=16.sp,color=Color.White)
            Text(detail,fontSize=11.sp,fontWeight=FontWeight.Bold,lineHeight=14.sp,color=Color(0xFFFFDE9B))
        }
    }
}
@Composable internal fun RowScope.HomeLink(icon:ImageVector,title:String,badge:Int=0,action:()->Unit) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role=Role.Button,onClick=action)
        .padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Box {
            Icon(icon,null,Modifier.size(25.dp),tint=Color(0xFFFDE0A7))
            CornerNotificationBadge(badge,small=true)
        }
        Text(title,fontWeight=FontWeight.SemiBold,color=Color.White,fontSize=12.sp,lineHeight=14.sp,textAlign=TextAlign.Center)
    }
}
