package com.sonharf.game

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.sonharf.game.data.CircuitCastle
import kotlin.math.*

@Composable internal fun ArenaEmbers(modifier:Modifier, hot:Boolean=false) {
    if(arenaLightEffects() || !rememberAppForeground()) return
    val cycle=rememberInfiniteTransition(label="embers")
    val beat=cycle.animateFloat(0f,1f,infiniteRepeatable(tween(4200,easing=LinearEasing)),label="flight")
    Canvas(modifier) {
        val p=beat.value
        repeat(if(hot) 34 else 18) { i ->
            val t=(i*.618f+p*(1+i%2))%1f
            val x=(i*.38197f%1f+.045f*sin(6.283f*t+i))*size.width
            val pt=Offset(x,size.height*(1-t))
            val c=if(x<center.x && !hot)Color(0xFF72E7FF) else Color(0xFFFFBB4F)
            val r=(.55f+i%4*.32f)*density
            val a=sin(t*3.14159f)
            drawCircle(c.copy(.17f*a),r*2.5f,pt)
            drawCircle(c.copy(.89f*a),r,pt)
        }
    }
}

@Composable internal fun ArenaBanner(mode:CircuitMode,detail:String,action:String,onTap:()->Unit) {
    val shape=RoundedCornerShape(18.dp)
    val castle=mode==CircuitMode.CASTLES || mode==CircuitMode.CLUBS
    val bg=when(mode){
        CircuitMode.THRONE -> PlayPath.SERIES.art
        CircuitMode.MIND -> PlayPath.MIND.art
        CircuitMode.DEATHMATCH -> PlayPath.SUDDEN.art
        CircuitMode.CASTLES -> PlayPath.CASTLES.art
        CircuitMode.CLUBS -> PlayPath.WAR.art
    }
    Box(Modifier.fillMaxWidth().heightIn(min=104.dp).clip(shape).background(Color(0xFF071220))
        .border(1.dp,Color(0xFFE6B468),shape).clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=onTap)) {
        Image(rememberArtPainter(bg, ArtCache.HERO_MAX_WIDTH_PX),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        if(castle) Image(painterResource(if(mode==CircuitMode.CLUBS)R.drawable.royal_guard else R.drawable.royal_keep),
            null,Modifier.align(Alignment.BottomEnd).size(114.dp).graphicsLayer{ if(mode==CircuitMode.CLUBS) scaleX=-1f })
        if(mode==CircuitMode.MIND) Box(Modifier.align(Alignment.CenterEnd).padding(end=10.dp)){
            PremiumLetterTiles("ABC",tile=24.dp)
        }
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color(0xFF081322),
            .48f to Color(0xED081322),.78f to Color(0x55081322),1f to Color.Transparent)))
        Column(Modifier.fillMaxWidth(.72f).padding(start=14.dp,end=4.dp,top=10.dp,bottom=10.dp),
            verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(mode.title,color=Color(0xFFFFDA88),fontSize=18.sp,lineHeight=20.sp,fontWeight=FontWeight.Black)
            Text(detail,color=Color.White,fontSize=12.sp,lineHeight=15.sp)
            Text(action,color=Color(0xFF8BFFE1),fontSize=13.sp,lineHeight=16.sp,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable internal fun LionStage(modifier:Modifier,urgent:Boolean=false,art:Int=PlayPath.LAST.art,content:@Composable BoxScope.()->Unit) {
    Box(modifier.clip(RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
        HallArt(art, Modifier.matchParentSize(), centreAlpha=.38f, edgeAlpha=0f)
        HallStrike(urgent, false, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color.Transparent,Color(0xA6000714),Color.Transparent))))
        ArenaEmbers(Modifier.matchParentSize(),urgent)
        content()
    }
}

private val azure=Color(0xFF35F3F1)
private val scarlet=Color(0xFFFF543D)
private val brass=Color(0xFFFFD379)
private fun flagColor(owner:Int)=when(owner){0->azure;1->scarlet;else->brass}

@Composable internal fun WarPanorama(forts:List<CircuitCastle>,selected:Int,modifier:Modifier) {
    val light=arenaLightEffects()
    val live=rememberAppForeground()
    Box(modifier.background(Color(0xFF0B1418))) {
        Image(rememberArtPainter(R.drawable.citadel_valley, ArtCache.HERO_MAX_WIDTH_PX),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color(0x33071326),Color(0xD9071315)))))
        if(!live)return@Box
        val phase=if(light) remember{mutableStateOf(0f)} else rememberInfiniteTransition(label="wind")
            .animateFloat(0f,6.283185f,infiniteRepeatable(tween(2700,easing=LinearEasing)),label="banner")
        val keep=ImageBitmap.imageResource(R.drawable.royal_keep)
        val guard=ImageBitmap.imageResource(R.drawable.royal_guard)
        val redFilter=remember { ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            1.4f,-.38f,-.02f,0f,0f,
            .55f,.45f,0f,0f,0f,
            .9f,.1f,0f,0f,0f,
            0f,0f,0f,1f,0f))) }
        Canvas(Modifier.matchParentSize()){
            val w=size.width; val h=size.height
            forts.forEach { fort ->
                val cx=w*(fort.slot+.5f)/3f
                val base=h*(if(fort.slot==1).71f else .78f)
                val s=min(w*.364f,h*.62f)
                val tint=flagColor(fort.owner)
                if(fort.slot==selected)drawCircle(Brush.radialGradient(listOf(brass.copy(.68f),Color.Transparent),Offset(cx,base-s*.5f),s*.68f),s*.68f,Offset(cx,base-s*.5f))
                drawOval(Color.Black.copy(.64f),Offset(cx-s*.48f,base-s*.12f),Size(s*.96f,s*.16f))
                drawImage(keep,dstOffset=IntOffset((cx-s*.5f).toInt(),(base-s).toInt()),dstSize=IntSize(s.toInt(),s.toInt()))
                val pole=Offset(cx-s*.22f,base-s*.96f)
                drawLine(Color(0xFF38200B),pole,pole+Offset(0f,s*.34f),2.dp.toPx())
                drawLine(brass,pole,pole+Offset(0f,s*.34f),.75.dp.toPx())
                val path=Path()
                for(i in 0..16) {
                    val v=i/16f
                    val y=pole.y+sin(7f*v-phase.value*2+fort.slot)*s*.026f*v
                    val pt=Offset(pole.x+s*.39f*v,y)
                    if(i==0)path.moveTo(pt.x,pt.y) else path.lineTo(pt.x,pt.y)
                }
                for(i in 16 downTo 0) {
                    val v=i/16f
                    path.lineTo(pole.x+s*.39f*v,pole.y+s*.14f+sin(7f*v-phase.value*2+fort.slot)*s*.026f*v)
                }
                path.close()
                drawPath(path,Brush.horizontalGradient(listOf(tint,tint.copy(.7f),tint),pole.x,pole.x+s*.39f))
                drawPath(path,Color(0xFF412B21),style=Stroke(.8.dp.toPx()))
                if(fort.health<=35) repeat(if(light)1 else 6){ i->
                    val u=(phase.value/6.283185f+i/6f)%1f
                    drawCircle(Color(0xFF302721).copy(.65f*(1-u)),s*(.045f+.08f*u),Offset(cx+s*(.23f+u*.15f),base-s*(.47f+u*.54f)))
                }
                if(fort.slot==selected) {
                    val p=Offset(cx,base+s*.03f)
                    drawOval(brass,Offset(p.x-s*.30f,p.y-s*.048f),Size(.6f*s,.096f*s),style=Stroke(1.4.dp.toPx()))
                }
            }
            for(side in 0..1) for(i in 2 downTo 0) {
                val s=min(h*.4f,w*.23f)*(1-i*.19f)
                val x=w*(if(side==0) .115f+i*.115f else .885f-i*.115f)
                val y=h*(.99f-i*.032f)
                val pivot=Offset(x,y)
                drawOval(Color.Black.copy(.6f),Offset(x-s*.4f,y-s*.07f),Size(s*.8f,s*.09f))
                scale(if(side==1)-1f else 1f,1f,pivot) {
                    drawImage(guard,dstOffset=IntOffset((x-s*.5f).toInt(),(y-s).toInt()),dstSize=IntSize(s.toInt(),s.toInt()),
                        colorFilter=if(side==1)redFilter else null)
                }
            }
        }
        ArenaEmbers(Modifier.matchParentSize(),true)
        forts.forEach { fort -> key(fort.slot){ SiegeImpact(fort) } }
    }
}

@Composable internal fun BoxScope.SiegeImpact(fort:CircuitCastle, onModel:Boolean = false) {
    var previous by remember { mutableStateOf(fort) }
    var delta by remember { mutableIntStateOf(0) }
    var captured by remember { mutableStateOf(false) }
    var fromLeft by remember { mutableStateOf(false) }
    val motion=remember { Animatable(1f) }
    val light=arenaLightEffects()
    LaunchedEffect(fort.health,fort.owner,fort.captures) {
        if(previous==fort)return@LaunchedEffect
        captured=previous.owner!=fort.owner || previous.captures!=fort.captures
        delta=fort.health-previous.health
        fromLeft=if(captured)fort.owner==0 else previous.owner==1 || (previous.owner<0 && fort.slot>0)
        previous=fort
        motion.snapTo(0f)
        motion.animateTo(1f,tween(1150,easing=LinearEasing))
    }
    val visible by remember { derivedStateOf { motion.value<1f } }
    if(!visible)return
    val heal=delta>0 && !captured
    val tint=if(heal)Color(0xFF88FFD2) else if(captured)brass else Color(0xFFFF9C38)
    if(!light) Canvas(Modifier.matchParentSize()) {
        val p=motion.value
        val w=size.width; val h=size.height
        val unit = minOf(w/6.25f, h/2.25f)
        val end = if (onModel) Offset(center.x+(fort.slot-1)*1.90f*unit, center.y+.33f*unit)
            else Offset((fort.slot+.5f)*w/3f,h*(if(fort.slot==1).51f else .58f))
        val start=Offset(if(fromLeft).12f*w else .88f*w,.87f*h)
        fun arc(t:Float)=start+(end-start)*t-Offset(0f,h*1.36f*t*(1-t))
        if(!heal && p<.35f){
            val k=p/.35f
            val tip=arc(k)
            val radius = (if (captured) 6.2f else 4.4f).dp.toPx()
            for (i in 15 downTo 1) {
                val age = i/16f
                val trail = arc((k - age*.34f).coerceAtLeast(0f))
                drawCircle(Color(0xFFFF711F).copy((1f-age)*.55f), radius*(1.3f-age), trail)
                drawCircle(Color(0xFFFFEA99).copy((1f-age)*.93f), radius*(1f-age)*.66f, trail)
            }
            drawCircle(Color(0xFFFFCC73), radius*1.12f, tip)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC66B), Color(0xFFA43B12), Color(0xFF291516)),
                tip-Offset(radius*.34f,radius*.45f),radius*1.3f), radius, tip)
        }
        val t=if(heal)p else ((p-.35f)/.65f).coerceAtLeast(0f)
        if(t>0){
            val r=(if(captured).42f else .27f)*h
            drawCircle(Brush.radialGradient(listOf(tint.copy(.9f*(1-t)),Color.Transparent),end,r),r,end)
            drawCircle(tint.copy(1-t),r*sqrt(t),end,style=Stroke((1-t)*3.dp.toPx()))
            if (!heal) repeat(if (captured) 12 else 6) { n ->
                val speed=(.48f+(n%5)*.21f)*r
                val pebble=end+Offset(cos(n*2.4f)*speed*t, (sin(n*2.4f)-1.8f)*speed*t+3.3f*r*t*t)
                val d=(1.2f+n%3).dp.toPx()
                rotate(n*52f+180f*t, pebble) {
                    drawRect(Color(0xFFD6AC81).copy(1f-t),pebble-Offset(d,d),Size(d*2f,d*1.4f))
                    drawLine(Color(0xFF613F2C).copy(1f-t),pebble-Offset(d,0f),pebble+Offset(d,0f),d*.6f)
                }
            }
            repeat(if(captured)44 else 24){i->
                val a=2.4f*i
                val v=r*(.8f+i%6*.28f)
                val pt=if(heal) end+Offset(cos(a)*r*.61f,r*(.55f-2f*t+i%4*.1f))
                    else end+Offset(cos(a)*v*t,(sin(a)-.85f)*v*t+2.2f*r*t*t)
                drawLine(if(i%2==0) Color.White.copy(1-t) else tint.copy(1-t),pt,
                    pt+Offset(if(heal)0f else 3f*density*cos(a),-4f*density),2f*density)
            }
        }
    }
    val label=when {
        captured -> if(fort.owner==0)sh("FETİH","CAPTURED") else sh("KAYIP","LOST")
        heal -> "+$delta"
        else -> "−${-delta}"
    }
    Box(Modifier.align(when(fort.slot){0->Alignment.TopStart;1->Alignment.TopCenter;else->Alignment.TopEnd})
        .padding(8.dp).graphicsLayer {
            val p=motion.value
            alpha=if(!light && !heal && p<.33f)0f else minOf(1f,(1f-p)*5)
            if(!light)translationY=(1f-p)*24.dp.toPx()
        }.background(Color(0xE6081020),RoundedCornerShape(12.dp)).padding(horizontal=10.dp,vertical=4.dp)){
        Text(label,color=tint,fontWeight=FontWeight.Black,fontSize=16.sp)
    }
}
