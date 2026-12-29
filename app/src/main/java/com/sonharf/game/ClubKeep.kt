package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.CompetitionCircuit
import com.sonharf.game.data.ClubKeepStatus
import kotlinx.coroutines.delay
import kotlin.math.sin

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
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(sh("Kulüp kalesi","Club keep"),Modifier.weight(1f),color=LobbyPalette.Ink,fontSize=18.sp,fontWeight=FontWeight.Black)
                Text(sh("Seviye ","Level ")+(p.tier+1)+"/5",color=accent,fontWeight=FontWeight.Bold,fontSize=13.sp)
            }
            Box(Modifier.fillMaxWidth().aspectRatio(1.95f).clip(RoundedCornerShape(15.dp))) {
                KeepLandscape(tier,tone)
                ClubEmblemBadge(symbol,tone,38.dp,Modifier.align(Alignment.TopStart).padding(9.dp))
            }
            Text(if(tier==p.tier)selectedName else sh("Ön izleme · ","Preview · ")+selectedName,
                color=LobbyPalette.Ink,fontWeight=FontWeight.Bold,fontSize=16.sp)
            Row(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                keepThresholds.forEachIndexed { i,goal ->
                    val name=keepName(i)
                    val label=name+", "+goal+sh(" galibiyet"," wins")+
                        if(i>p.tier) sh(", kilitli",", locked") else sh(", açık",", unlocked")
                    Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if(tier==i)LobbyPalette.Soft else LobbyPalette.Ground)
                        .selectable(selected=tier==i,role=Role.Tab,onClick={tier=i})
                        .semantics {contentDescription=label},contentAlignment=Alignment.Center) {
                        Text(if(i<=p.tier)"✓ "+(i+1) else (i+1).toString(),
                            color=if(i<=p.tier)accent else LobbyPalette.Ink,fontWeight=FontWeight.Bold,fontSize=15.sp)
                    }
                }
            }
            LinearProgressIndicator(progress={p.fraction},modifier=Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(5.dp)),
                color=accent,trackColor=LobbyPalette.Line)
            val line=when {
                locked -> sh("Bu görünüm için ","This style needs ")+(keepThresholds[tier]-wins)+sh(" galibiyet daha."," more wins.")
                p.remaining==0 -> sh("En yüksek seviyedesiniz.","Maximum level reached.")
                else -> keepName(p.tier+1)+sh(" için "," in ")+p.remaining+sh(" galibiyet daha."," more wins.")
            }
            Text("$wins "+sh("zafer · ","wins · ")+line,color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
            Text(sh("Ödüllü 5’e 5 zaferleri sayılır. Kale sezon sonunda korunur ve savaş gücünü değiştirmez.",
                "Rewarded 5v5 wins count. The castle carries over between seasons and adds no combat power."),
                color=LobbyPalette.Muted,fontSize=12.sp,lineHeight=17.sp)
        }
    }
}

@Composable private fun KeepLandscape(tier:Int,tone:String) {
    val dark=SonHarfTheme.IsDark
    val banner=emblemColors(tone).first
    val progress=remember(tier){Animatable(0f)}
    LaunchedEffect(tier){progress.animateTo(1f,tween(1250))}
    Canvas(Modifier.fillMaxSize()) {
        val w=size.width
        val h=size.height
        scale(w/360f,h/185f,pivot=Offset.Zero) {
            val sky=if(dark) listOf(Color(0xff0b1835),Color(0xff345273),Color(0xffe8a374))
                else listOf(Color(0xff6198b7),Color(0xffffdb9b),Color(0xfff4ad6b))
            drawRect(Brush.verticalGradient(sky,0f,185f),size=Size(360f,185f))
            drawCircle(Color(0x32fff5cb),32f,Offset(283f,38f))
            drawCircle(Color(0xffffefc3),19f,Offset(283f,38f))
            if(dark) repeat(32){ i->drawCircle(Color(0xaffff6db),.65f,Offset((i*137%357).toFloat(),(i*i*7%70).toFloat())) }
            repeat(3){layer->
                val ridge=Path().apply {
                    moveTo(0f,185f)
                    for(i in 0..20) lineTo(i*18f,104f+layer*23-((i*17+layer*13)%31))
                    lineTo(360f,185f);close()
                }
                drawPath(ridge,listOf(Color(0x7757697e),Color(0xb5365063),Color(0xff213b49))[layer])
            }
            drawOval(Color(0xff263d43),Offset(-14f,135f),Size(388f,104f))
            drawOval(Color(0xff162733),Offset(34f,136f),Size(292f,38f))
            val wind=sin(progress.value*12.56637f)*(1f-progress.value)
            val stone=if(dark)Color(0xff758ca7) else Color(0xffc79266)
            fun block(x:Float,y:Float,width:Float,height:Float,c:Color) {
                drawRect(Brush.horizontalGradient(listOf(lerp(c,Color.Black,.26f),c,lerp(c,Color.White,.17f)),
                    x,x+width),Offset(x,y),Size(width,height))
                drawRect(Color(0x66ffffff),Offset(x,y),Size(width,1f))
            }
            fun flag(x:Float,y:Float) {
                drawLine(Color(0xffeec077),Offset(x,y),Offset(x,y-24f),1.6f)
                val top=y-23f
                val wave=wind*3f
                val cloth=Path().apply {
                    moveTo(x,top);cubicTo(x+8,top-3,x+14,top+4+wave,x+24,top+wave)
                    lineTo(x+19,top+6+wave);lineTo(x+24,top+12+wave)
                    cubicTo(x+16,top+15+wave,x+7,top+9,x,top+12);close()
                }
                drawPath(cloth,banner)
                drawCircle(Color(0xffffd580),2.6f,Offset(x+8f,top+5f))
            }
            fun tower(x:Float,bottom:Float,width:Float,height:Float,roof:Boolean,pennant:Boolean) {
                val top=bottom-height
                val left=x-width/2
                block(left,top,width,height,stone)
                for(row in 1 until (height/9).toInt()) {
                    val y=top+row*9
                    drawLine(Color(0x39301d23),Offset(left,y),Offset(left+width,y),.8f)
                    val joint=left+width*(if(row%2==0).32f else .68f)
                    drawLine(Color(0x39301d23),Offset(joint,y),Offset(joint,y-9),.8f)
                }
                for(i in -1..1) {
                    val cx=x+width*.25f*i
                    drawRect(Color(0xff142537),Offset(cx-2.6f,top+11),Size(5.2f,12f))
                    drawRect(Color(0xffffce74),Offset(cx-1.5f,top+13),Size(3f,9f))
                }
                block(left-3,top,width+6,5f,lerp(stone,Color.Black,.22f))
                if(roof) {
                    val tip=top-width*.52f
                    drawPath(Path().apply { moveTo(left-4,top);lineTo(x,tip);lineTo(left+width+4,top);close() },
                        Brush.horizontalGradient(listOf(Color(0xff102c48),Color(0xff366481),Color(0xff81afbd)),left,left+width))
                    drawLine(Color(0xffffd88a),Offset(x,tip),Offset(left+width+4,top),1.6f)
                    if(pennant) flag(x,tip)
                } else {
                    repeat(4){i->block(left-2+i*(width+4)/4f,top-6,width*.16f,7f,stone)}
                    if(pennant) flag(x,top)
                }
            }
            if(tier>=3) for(x in listOf(121f,239f)) tower(x,145f,32f,82f,true,true)
            if(tier>=1) {
                block(69f,111f,222f,41f,stone)
                repeat(16){block(69f+it*14,104f,9f,8f,stone)}
                repeat(8){block(72f+it*30,119f,5f,32f,stone)}
            }
            if(tier>=2) for(x in listOf(73f,287f)) tower(x,155f,38f,70f,tier>=3,tier>=3)
            tower(180f,158f,68f,if(tier==4)108f else 92f,tier in 2..3,tier!=4)
            drawArc(Color(0xff152333),180f,180f,true,Offset(163f,111f),Size(34f,34f))
            drawRect(Color(0xff152333),Offset(163f,128f),Size(34f,30f))
            repeat(5){i->drawLine(Color(0xff976744),Offset(168f+i*6,127f),Offset(168f+i*6,157f),2f)}
            block(158f,157f,44f,3f,stone)
            block(151f,161f,58f,3f,stone)
            if(tier==4) {
                val crown=Path().apply {
                    moveTo(161f,42f);lineTo(154f,19f);lineTo(171f,29f);lineTo(180f,10f)
                    lineTo(189f,29f);lineTo(206f,19f);lineTo(199f,42f);close()
                }
                drawPath(crown,Brush.verticalGradient(listOf(Color(0xfffff4ab),Color(0xffdd8c19)),10f,42f))
                drawCircle(banner,4f,Offset(180f,33f))
            }
        }
    }
}
