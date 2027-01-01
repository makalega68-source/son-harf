package com.sonharf.game

import kotlinx.coroutines.launch
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Four orthographic passes of press.glb, one per rigid assembly. The match can
 * scroll and change rack without waiting for a separate Android texture surface.
 * Coordinates are in the 1350 x 760 render. The ram stroke follows the GLB keys. */
@Composable internal fun WorkshopMachine(letters:String, event:Long, light:Boolean) {
    HallArt(R.drawable.hall_press, Modifier.fillMaxSize(), centreAlpha=.49f, edgeAlpha=.08f)
    val base = ImageBitmap.imageResource(R.drawable.kt_press_base)
    val ram = ImageBitmap.imageResource(R.drawable.kt_press_ram)
    val left = ImageBitmap.imageResource(R.drawable.kt_press_left)
    val right = ImageBitmap.imageResource(R.drawable.kt_press_right)
    val type = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textAlign=Paint.Align.CENTER
            color=0xff462716.toInt()
            typeface=Typeface.create("serif",Typeface.BOLD)
            textSize=42f
        }
    }
    val step = remember { Animatable(0f) }
    val phase = remember { Animatable(0f) }
    var consumed by remember { mutableLongStateOf(event) }
    val live = rememberAppForeground()
    LaunchedEffect(event,light,live) {
        val fire = consumed!=event && event>0L && !light && live
        consumed=event
        step.snapTo(0f)
        phase.snapTo(0f)
        if (fire) {
            kotlinx.coroutines.coroutineScope {
                launch { phase.animateTo(360f,tween(720,easing=LinearEasing)) }
                step.animateTo(0f,keyframes {
                    durationMillis=720
                    0f at 0
                    -11.7f at 80
                    96.8f at 190
                    96.8f at 280
                    -6.4f at 490
                    0f at 720
                })
            }
        }
    }
    val title=sh("Harf presi","Letter press")
    Canvas(Modifier.fillMaxSize().semantics { contentDescription=title }) {
        val ratio=minOf(size.width/1350f,size.height/775f)
        val anchor=Offset(center.x-675f*ratio,center.y-362f*ratio)
        withTransform({
            translate(anchor.x,anchor.y)
            scale(ratio,ratio,Offset.Zero)
        }) {
            val t=step.value
            val angle=phase.value
            drawOval(Color.Black.copy(.52f), Offset(92f,645f),Size(1166f,108f))
            drawImage(base,Offset(99f,33f))
            val native=drawContext.canvas.nativeCanvas
            for(i in 0 until minOf(7,letters.length)) {
                native.drawText(letters,i,i+1,675f+(i-3)*116.18f,493f,type)
            }
            drawImage(ram,Offset(279f,140f+t))
            rotate(angle,Offset(157f,344.5f)) { drawImage(left,Offset(62f,249f)) }
            rotate(-angle,Offset(1193f,344.5f)) { drawImage(right,Offset(1098f,249f)) }
            if(t>55f) {
                val intensity=((t-55f)/42f).coerceIn(0f,1f)
                drawLine(CircuitGold.copy(.49f*intensity),Offset(297f,365f+t),Offset(1053f,365f+t),15f)
            }
        }
    }
}

@Composable internal fun WorkshopHeader() {
    var inspect by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        RealmBanner(false,sh("Harf presi","Letter press"),
            sh("Yedi harften kelimeler üret, görevleri tamamla.", "Make words from seven letters and complete tasks."))
        TextButton(onClick={inspect=true},modifier=Modifier.align(Alignment.CenterEnd).padding(end=9.dp),
            colors=ButtonDefaults.textButtonColors(containerColor=Color(0xEC09232C),contentColor=CircuitGold),
            border=BorderStroke(1.dp,CircuitGold.copy(.8f))) {
            Text(sh("İncele","View"),fontSize=13.sp,fontWeight=FontWeight.Bold)
        }
    }
    if(inspect) PressModelPreview { inspect=false }
}

/** The full 3D model runs in its own fixed-size view outside the scrolling match. */
@Composable internal fun PressModelPreview(close:()->Unit) {
    var event by remember { mutableLongStateOf(0L) }
    val reduced=arenaLightEffects()
    Dialog(onDismissRequest=close) {
        Surface(color=CircuitInk,shape=RoundedCornerShape(20.dp),border=BorderStroke(1.dp,CircuitGold)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment=Alignment.CenterHorizontally) {
                Text(sh("Harf presi","Letter press"),Modifier.padding(14.dp),color=CircuitGold,
                    fontWeight=FontWeight.Bold,fontSize=19.sp)
                CircuitStudio("press",if(event>0L)"Press" else "Idle",event,
                    modifier=Modifier.fillMaxWidth().aspectRatio(1.55f))
                Row(Modifier.padding(10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick=close) { Text(sh("Kapat","Close"),color=Color.White) }
                    if (!reduced) {
                        Button(onClick={event++},colors=ButtonDefaults.buttonColors(containerColor=Color(0xff087367))) {
                            Text(sh("Presi çalıştır","Run press"),color=Color.White)
                        }
                    }
                }
            }
        }
    }
}
