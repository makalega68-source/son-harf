package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/** UI-only threshold, matching the existing mascot's big-move reaction.
 * A late word list may catch up, but a replay or an old room snapshot cannot fire twice. */
internal class DuelImpactGate(initialCount:Int) {
    private var consumed=initialCount
    fun accept(count:Int, received:Int, gain:DuelGain?, mine:Boolean, active:Boolean):Boolean {
        if(count<=consumed) return false
        if(!active) { consumed=count; return false }
        if(received!=count || gain?.wordCount!=count) return false
        consumed=count
        return gain.mine==mine && gain.points>=12
    }
}

@Composable
internal fun rememberDuelImpact(roomId:String, count:Int, received:Int, gain:DuelGain?,
                               mine:Boolean, active:Boolean, gold:Color, rival:Color):Modifier {
    val gate=remember(roomId) { DuelImpactGate(count) }
    val phase=remember(roomId) { Animatable(1f) }
    var fromLeft by remember(roomId) { mutableStateOf(true) }
    LaunchedEffect(roomId,count,received,gain,mine,active) {
        phase.snapTo(1f)
        if(gate.accept(count,received,gain,mine,active)) {
            phase.snapTo(0f)
            fromLeft=mine
            phase.animateTo(1f,tween(520,easing=LinearEasing))
        }
    }
    val animating by remember(phase) { derivedStateOf { phase.value<1f } }
    if(!animating || !active) return Modifier
    return Modifier.duelEdgeImpact(fromLeft,if(fromLeft) gold else rival) { phase.value }
}

/** Draw only in the outer rails, leaving the required letter and turn clock clear. */
internal fun Modifier.duelEdgeImpact(fromLeft:Boolean,tint:Color,phase:()->Float):Modifier =
    graphicsLayer {
        val t=phase().coerceIn(0f,1f)
        val bump=sin(t*3.141593f)*(1f-t)
        scaleX=1f+.018f*bump
        scaleY=scaleX
    }.drawWithContent {
        drawContent()
        val t=phase().coerceIn(0f,1f)
        val light=sin(t*3.141593f).coerceIn(0f,1f)
        if(light<=0f || size.width<=0 || size.height<=0) return@drawWithContent
        val extent=minOf(size.width*.09f,26.dp.toPx())
        val edge=if(fromLeft) 0f else size.width
        val sign=if(fromLeft) 1f else -1f
        val end=edge+sign*extent
        drawRect(Brush.horizontalGradient(listOf(tint.copy(alpha=.62f*light),Color.Transparent),
            startX=edge,endX=end),Offset(minOf(edge,end),0f),Size(extent,size.height))
        val x=size.width*(if(fromLeft)t else 1f-t)
        val tail=x-sign*size.width*.36f
        val brush=Brush.horizontalGradient(listOf(Color.Transparent,tint,Color.White),startX=tail,endX=x)
        for(y in listOf(3.dp.toPx(),size.height-3.dp.toPx())) {
            drawLine(brush,Offset(tail,y),Offset(x,y),strokeWidth=3.dp.toPx(),alpha=light)
        }
        for(i in 0 until 7) {
            val u=((t-i*.025f)/.8f).coerceIn(0f,1f)
            val y=size.height*(.5f+(i-3)*(.045f+.1f*u))
            val px=edge+sign*(3.dp.toPx()+extent*u*(if(i%2==0).8f else .47f))
            drawCircle(if(i%2==0)tint else Color.White, (1f-u)*2.5.dp.toPx(),
                Offset(px,y),alpha=light)
        }
    }
