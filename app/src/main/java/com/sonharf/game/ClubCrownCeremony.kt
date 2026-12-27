package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sonharf.game.data.ClubThroneOwner
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** A finite, replayable coronation of the verified club owner, never an individual winner.
 * The scene is entirely cosmetic, no reward, score write or local ownership inference. */
@Composable internal fun ClubCrownCeremony(owner:ClubThroneOwner,ownClub:Boolean,onDismiss:()->Unit) {
    val progress=remember(owner.clubId,owner.warWeek){Animatable(0f)}
    LaunchedEffect(owner.clubId,owner.warWeek) {
        if(ownClub) { delay(250);SonHarfSoundFx.victory() }
        progress.animateTo(1f,tween(1900,easing=FastOutSlowInEasing))
    }
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxWidth().padding(16.dp).widthIn(max=440.dp),shape=RoundedCornerShape(28.dp),
            color=Color(0xFF122432),border=androidx.compose.foundation.BorderStroke(1.dp,EventGold.copy(alpha=.8f))) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(if(ownClub)sh("TAHT KULÜBÜNÜN!","YOUR CLUB HOLDS THE THRONE!")else sh("TAÇLANDIRMA TÖRENİ","CORONATION"),
                    fontWeight=FontWeight.Black,color=EventGold,fontSize=14.sp,textAlign=TextAlign.Center)
                Box(Modifier.fillMaxWidth().height(218.dp).clip(RoundedCornerShape(20.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF10202D),Color(0xFF253A42),Color(0xFF1A242D)))),
                    contentAlignment=Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val p=progress.value;val w=size.width;val h=size.height
                        val center=Offset(w*.5f,h*.48f)
                        drawCircle(Brush.radialGradient(listOf(EventGold.copy(alpha=.24f*p),Color.Transparent),center=center,radius=w*.58f),w*.58f,center)
                        // Original twin cloth banners, stage columns and warm pedestal.
                        for(x in listOf(w*.08f,w*.78f)) {
                            val banner=Path().apply {moveTo(x,0f);lineTo(x+w*.14f,0f);lineTo(x+w*.14f,h*.63f);lineTo(x+w*.07f,h*.57f);lineTo(x,h*.63f);close()}
                            drawPath(banner,Brush.verticalGradient(listOf(Color(0xFF6C2536),Color(0xFF321628)),0f,h*.7f))
                            drawLine(EventGold.copy(alpha=.6f),Offset(x,h*.02f),Offset(x+w*.14f,h*.02f),3.dp.toPx())
                        }
                        drawOval(Brush.radialGradient(listOf(Color(0xFFB48C4C),Color(0xFF30271E)),center=Offset(w*.5f,h*.83f),radius=w*.4f),topLeft=Offset(w*.19f,h*.79f),size=Size(w*.62f,h*.16f))
                        drawOval(EventGold.copy(alpha=.65f),topLeft=Offset(w*.23f,h*.79f),size=Size(w*.54f,h*.035f))
                        for(i in 0 until 24) {
                            val a=i*2.399963
                            val reach= (.08f+.33f*p)*w*(.62f+.38f*((i%5)/4f))
                            val point=center+Offset((cos(a)*reach).toFloat(),(sin(a)*reach*.67f).toFloat())
                            val alpha=(1f-p*.4f)*p
                            drawCircle(EventGold.copy(alpha=alpha),radius=(1.2f+(i%3)*.6f).dp.toPx(),center=point)
                        }
                    }
                    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(0.dp)) {
                        Icon(Icons.Rounded.WorkspacePremium,null,tint=EventGold,modifier=Modifier.size(78.dp).graphicsLayer {
                            val p=progress.value;translationY=-(1f-p)*46.dp.toPx();alpha=p;scaleX=.7f+.3f*p;scaleY=scaleX
                        })
                        ClubEmblemBadge(owner.symbol,owner.tone,92.dp,Modifier.graphicsLayer {
                            val p=progress.value;rotationY=(1f-p)*(-30f);scaleX=.78f+.22f*p;scaleY=scaleX;cameraDistance=12f*density
                        })
                    }
                }
                Text(owner.name,fontSize=25.sp,fontWeight=FontWeight.Black,color=Color.White,textAlign=TextAlign.Center,maxLines=2)
                Text("[${owner.tag}] · "+sh("${owner.wins} galibiyet · ${owner.regions} bölge","${owner.wins} wins · ${owner.regions} regions"),
                    color=EventGold,fontSize=13.sp,textAlign=TextAlign.Center)
                Text(sh("Şampiyonluk haftası: ","Championship week: ")+owner.warWeek,color=Color.White.copy(alpha=.72f),fontSize=11.sp)
                Button(onClick=onDismiss,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=EventGold,contentColor=EventInk)) {
                    Text(sh("DEVAM","CONTINUE"),fontWeight=FontWeight.Black)
                }
            }
        }
    }
}
