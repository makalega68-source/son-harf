package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Compact mechanical platen. Only an actual accepted word triggers a single cycle;
 * this layer never intercepts taps or alters the letter rack, timing or scoring. */
@Composable internal fun AtelierPressRail(acceptedEvent:Int) {
    val travel=remember { Animatable(0f) }
    val reduce = arenaLightEffects()
    var seen by remember { mutableIntStateOf(acceptedEvent) }
    LaunchedEffect(acceptedEvent) {
        if(!reduce && acceptedEvent>0 && acceptedEvent!=seen) {
            seen=acceptedEvent
            travel.snapTo(0f)
            travel.animateTo(1f,tween(115,easing=FastOutSlowInEasing))
            travel.animateTo(0f,tween(260,easing=FastOutSlowInEasing))
        }
    }
    Canvas(Modifier.fillMaxWidth().height(25.dp)) {
        val w=size.width;val h=size.height
        val p=travel.value;val y=h*.22f+p*h*.31f
        val dark=SonHarfTheme.IsDark
        val wood=if(dark)listOf(Color(0xFF35434A),Color(0xFF121E27))else listOf(Color(0xFFB98A4F),Color(0xFF6F452B))
        val brass=listOf(Color(0xFFFFE2A3),Color(0xFFC08A40),Color(0xFF805A31))
        drawRoundRect(Brush.verticalGradient(wood),topLeft=Offset(w*.035f,0f),size=Size(w*.93f,h*.42f),cornerRadius=CornerRadius(h*.12f))
        for(x in listOf(w*.09f,w*.87f)) {
            drawRoundRect(Brush.horizontalGradient(brass,x,x+w*.04f),topLeft=Offset(x,0f),size=Size(w*.04f,y+h*.22f),cornerRadius=CornerRadius(h*.06f))
        }
        drawRoundRect(Color(0x44000000),topLeft=Offset(w*.12f,y+h*.09f),size=Size(w*.76f,h*.34f),cornerRadius=CornerRadius(h*.12f))
        drawRoundRect(Brush.verticalGradient(brass,startY=y,endY=y+h*.35f),topLeft=Offset(w*.12f,y),size=Size(w*.76f,h*.35f),cornerRadius=CornerRadius(h*.12f))
        drawLine(Color.White.copy(alpha=.32f),Offset(w*.14f,y+h*.045f),Offset(w*.86f,y+h*.045f),1.dp.toPx())
        // Paired brass pinions rotate in opposite directions with the platen travel.
        for (side in listOf(-1,1)) {
            val c=Offset(w*(.5f+side*.39f),h*.51f)
            val r=h*.335f
            val metal=Brush.radialGradient(brass,c,r)
            drawCircle(Color(0xB0150F09),r*1.23f,c+Offset(0f,.07f*h))
            repeat(10) { tooth ->
                val angle=tooth*.6283185f+side*p*1.22f
                val dir=Offset(kotlin.math.cos(angle),kotlin.math.sin(angle))
                drawLine(Color(0xFFE7BA6A),c+dir*(r*.79f),c+dir*(r*1.16f),r*.32f)
                if(tooth%2==0) drawLine(Color(0xFFBD864B),c,c+dir*(r*.80f),r*.18f)
            }
            drawCircle(metal,r,c,style=androidx.compose.ui.graphics.drawscope.Stroke(r*.31f))
            drawCircle(metal,r*.38f,c)
            drawCircle(Color(0xFF443021),r*.12f,c)
        }
        if(p>.55f)drawRoundRect(Color(0xFFF7D383).copy(alpha=(p-.55f)*.38f),topLeft=Offset(w*.14f,y+h*.30f),size=Size(w*.72f,h*.06f),cornerRadius=CornerRadius(2.dp.toPx()))
    }
}
