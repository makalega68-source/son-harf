package com.sonharf.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/** Use measured pixel centres so the word, not a screen percentage, is the launch point. */
internal class DuelTransfer {
    private var launch by mutableStateOf(Offset.Unspecified)
    private var landing by mutableStateOf(Offset.Unspecified)
    private var sourceEdge by mutableFloatStateOf(0f)
    private val pose = DuelFlightPose()

    fun source(linkLength: Int, gap: Int) = Modifier.onGloballyPositioned { slot ->
        sourceEdge = slot.size.width.toFloat()
        launch = slot.positionInRoot() + Offset((linkLength * sourceEdge + (linkLength-1)*gap) / 2f,
            slot.size.height * .5f)
    }

    fun destination() = Modifier.onGloballyPositioned { slot ->
        landing = slot.positionInRoot() + Offset(slot.size.width * .5f,slot.size.height * .5f)
    }

    fun position(t: Float, side: Float): DuelFlightPose? {
        if (t >= 1f || launch == Offset.Unspecified || landing == Offset.Unspecified) return null
        val delta = launch - landing
        pose.sample(t, delta.x, delta.y, sourceEdge, side)
        return pose
    }
}

/** Wait for both backend streams. Initial snapshots and bulk catch-up never replay old moves. */
@Composable
internal fun rememberDuelTransfer(
    room: String, round: Int, accepted: Int, received: Int, roundCount: Int, move: Long?,
): DuelTransfer? {
    val previous = remember(room, round) { intArrayOf(accepted) }
    val transfer = remember(room, round, accepted, received, move) {
        if (move != null && canTransferLetters(previous[0], accepted, received, roundCount)) DuelTransfer() else null
    }
    SideEffect { if (accepted == received && accepted > previous[0]) previous[0] = accepted }
    return transfer
}

/** The pedestal is drawn once per size or turn change. Its rim follows the turn colour. */
internal fun Modifier.duelPedestal(accent: Color) = drawWithCache {
    val d = size.minDimension.coerceAtLeast(1f)
    val halo = Brush.radialGradient(listOf(accent.copy(.38f), Color.Transparent),
        center = Offset(size.width * .5f, size.height * .5f), radius = d * .74f)
    val gold = Brush.horizontalGradient(listOf(Color(0xFF805014),Color(0xFFFFD466),
        Color(0xFFFFEFBD),Color(0xFFC3811D),Color(0xFFFFD568),Color(0xFF77441C)))
    val base = Brush.verticalGradient(listOf(Color(0xFF43777A),Color(0xFF133044),Color(0xFF081F2E)),
        startY=d*.765f,endY=d*.99f)
    val glow = lerp(accent,Color.White,.3f)
    val ring = Stroke(d*.012f)
    onDrawBehind {
        drawCircle(halo,radius=d*.74f)
        drawOval(Color.Black.copy(.18f),Offset(-.026f*d,.84f*d),Size(1.052f*d,.16f*d))
        drawOval(gold,Offset(.002f*d,.802f*d),Size(.996f*d,.18f*d))
        drawOval(base,Offset(.002f*d,.778f*d),Size(.996f*d,.18f*d))
        drawOval(gold,Offset(.002f*d,.755f*d),Size(.996f*d,.174f*d))
        drawOval(base,Offset(.017f*d,.764f*d),Size(.966f*d,.15f*d))
        drawOval(glow,Offset(.066f*d,.78f*d),Size(.868f*d,.118f*d),style=ring)
        drawOval(Color.Black.copy(.42f),Offset(.156f*d,.795f*d),Size(.688f*d,.096f*d))
        for (i in 0..4) {
            val u = (i - 2) * .16f
            drawCircle(glow,d*.007f,Offset((.5f+u)*d,(.944f-u*u*.21f)*d))
        }
    }
}
