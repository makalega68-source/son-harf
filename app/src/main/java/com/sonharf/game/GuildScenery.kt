package com.sonharf.game

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.*

internal val keepScenes = listOf(R.drawable.kt76_keep_watch,R.drawable.kt76_keep_walls,
    R.drawable.kt76_keep_twins,R.drawable.kt76_keep_royal,R.drawable.kt76_keep_crown)
internal val villageScenes = listOf(R.drawable.kt76_home_cottage,R.drawable.kt76_home_lodge,
    R.drawable.kt76_home_manor,R.drawable.kt76_home_villa)

internal fun homeName(house:Int) = when(house){
    0 -> sh("Başlangıç evi","Starter home")
    1 -> sh("Dağ evi","Lodge")
    2 -> sh("Konak","Manor")
    else -> sh("Sancaklı köşk","Banner villa")
}

/** Limit the roof dye to the upper region of each individual composition.
 * The masks stop above red flowers, wooden walls and illuminated windows. */
internal fun guildPixel(pixel:Int,roof:Int,roofArea:Boolean,night:Boolean):Int {
    var r=(pixel ushr 16 and 255).toFloat()
    var g=(pixel ushr 8 and 255).toFloat()
    var b=(pixel and 255).toFloat()
    if(roofArea && roof!=0) {
        val red=((r-max(g,b)-9f)*.034f).coerceIn(0f,1f)
        val tile=(1f-(g-b-9f)/42f).coerceIn(0f,1f)*red
        if(tile>0f) {
            val h=r-g
            val nr=if(roof==1) g+.018f*h else g+.59f*h
            val ng=if(roof==1) g+.57f*h else g+.19f*h
            val nb=if(roof==1) g+.62f*h else g+.84f*h
            r+=(nr-r)*tile
            g+=(ng-g)*tile
            b+=(nb-b)*tile
        }
    }
    if(night){
        // Keep lanterns bright while cooling roofs, stonework, water and sky.
        val warm=((r-166f)/75f).coerceIn(0f,1f)*((g-b-16f)/60f).coerceIn(0f,1f)
        val y=r*.24f+g*.61f+b*.15f
        r=r*(.23f+.77f*warm)+.024f*y
        g=g*(.35f+.62f*warm)+.05f*y
        b=b*(.43f+.38f*warm)+.22f*y+9f
    }
    return android.graphics.Color.rgb(r.roundToInt().coerceIn(0,255),
        g.roundToInt().coerceIn(0,255),b.roundToInt().coerceIn(0,255))
}

@Composable internal fun VillagePortrait(
    house:Int, roof:Int, flag:Int, night:Boolean, gold:Boolean, preview:Boolean,
) {
    val context=LocalContext.current.applicationContext
    val level=house.coerceIn(0,3)
    val scene=villageScenes[level]
    // Last completed frame stays on screen during edits. Never mutate the shared cached art.
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(level,roof,night) {
        val raw=ArtCache.load(context,scene,ArtCache.HERO_MAX_WIDTH_PX) ?: return@LaunchedEffect
        picture=if(roof==0 && !night) raw else withContext(Dispatchers.Default) {
            val w=raw.width
            val h=raw.height
            val pixels=IntArray(w*h)
            raw.asAndroidBitmap().getPixels(pixels,0,w,0,0,w,h)
            val lower=(h*listOf(.49f,.52f,.415f,.425f)[level]).toInt()
            for(y in 0 until h) {
                if(y%32==0) ensureActive()
                for(x in 0 until w) {
                    val i=w*y+x
                    val target=y<lower && x>w*.063f && x<w*.80f
                    pixels[i]=guildPixel(pixels[i],roof,target,night)
                }
            }
            Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    val emblem=when(flag){ 1->Color(0xff9d2036);2->Color(0xff673a94);else->Color(0xff075478) }
    val flagLabel = when(flag){1->sh("Bordo","Red");2->sh("Mor","Purple");else->sh("Mavi","Blue")}
    Box(Modifier.fillMaxWidth().aspectRatio(2.016f).background(Color(0xFF142032))) {
        val label=homeName(level) + if(night)sh(", gece",", night") else sh(", gündüz",", day")
        picture?.let {
            Image(it,label,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        } ?: Image(rememberArtPainter(scene,ArtCache.HERO_MAX_WIDTH_PX),label,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
        val title = if(gold)sh("Altın sancak","Gold banner") else flagLabel + sh(" sancak"," banner")
        // A separate satin pennant so changing the club colour is independent from the roof.
        Canvas(Modifier.align(Alignment.TopStart).padding(start=12.dp).width(38.dp).height(65.dp)
            .semantics {contentDescription=title}) {
            val w=size.width
            val h=size.height
            val goldInk=Color(0xffffda87)
            val middle=if(gold) Color(0xffe9a53c) else emblem
            val trim=if(gold) emblem else goldInk
            val cloth=Path().apply{
                moveTo(0f,0f);lineTo(w,0f);lineTo(w,h*.81f);lineTo(w*.5f,h);lineTo(0f,h*.81f);close()
            }
            drawPath(cloth,Brush.horizontalGradient(listOf(lerp(middle,Color.Black,.48f),middle,
                lerp(middle,Color.White,.18f),middle,lerp(middle,Color.Black,.52f))))
            drawPath(cloth,goldInk,style=Stroke(1.25.dp.toPx()))
            val pin=Path().apply{
                moveTo(w*.5f,h*.16f)
                lineTo(w*.59f,h*.37f);lineTo(w*.81f,h*.44f);lineTo(w*.59f,h*.51f)
                lineTo(w*.5f,h*.7f);lineTo(w*.41f,h*.51f);lineTo(w*.19f,h*.44f)
                lineTo(w*.41f,h*.37f);close()
            }
            drawPath(pin,trim)
            drawCircle(Color(0xff362104),w*.082f,Offset(w*.5f,h*.44f))
            drawCircle(goldInk,w*.048f,Offset(w*.5f,h*.44f))
            drawLine(goldInk,Offset(w*.13f,h*.75f),Offset(w*.5f,h*.89f),1.dp.toPx())
            drawLine(goldInk,Offset(w*.87f,h*.75f),Offset(w*.5f,h*.89f),1.dp.toPx())
        }
        val status=if(preview)sh("Ön izleme","Preview") + " · " else ""
        Text(status + homeName(level),Modifier.align(Alignment.BottomStart).padding(10.dp)
            .clip(RoundedCornerShape(8.dp)).background(Color(0xE30E1C21)).padding(horizontal=10.dp,vertical=5.dp),
            color=Color(0xFFFFE5B0),fontWeight=FontWeight.Bold,fontSize=13.sp)
    }
}
