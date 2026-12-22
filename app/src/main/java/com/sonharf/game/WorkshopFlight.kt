package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.min

/** Centres belong to the current layout. No screen-size or density assumptions. */
internal class WorkshopFlight {
    private class Tile(val center: Offset, val edge: Float)
    private class Cast(val id: Long, val letter: String, val from: Tile, val to: Tile)
    private val sources = arrayOfNulls<Tile>(KelimeAtolyesiEngine.POOL_SIZE)
    private val slots = arrayOfNulls<Tile>(KelimeAtolyesiEngine.POOL_SIZE)
    private val flying = mutableStateListOf<Cast>()
    private var origin = Offset.Zero

    fun anchor() = Modifier.onGloballyPositioned { origin = it.positionInRoot() }
    fun target(index: Int, source: Boolean) = Modifier.onGloballyPositioned {
        val edge = min(it.size.width,it.size.height).toFloat()
        val value = Tile(it.positionInRoot() + Offset(it.size.width*.5f, it.size.height*.5f),edge)
        if (source) sources[index] = value else slots[index] = value
    }

    fun send(id: Long, letter: String, index: Int, slot: Int) {
        val from = sources.getOrNull(index) ?: return
        val to = slots.getOrNull(slot) ?: return
        if (to.edge <= 0f || from.edge <= 0f) return
        flying.add(Cast(id,letter,from,to))
    }
    fun cancel() = flying.clear()
    fun moving(id: Long) = flying.any { it.id == id }

    @Composable
    fun Draw(modifier: Modifier) {
        Box(modifier) {
            for (tile in flying) key(tile) {
                val t = remember { Animatable(0f) }
                val edge = with(LocalDensity.current) { tile.to.edge.toDp() }
                LaunchedEffect(tile) {
                    t.animateTo(1f, tween(265, easing = FastOutSlowInEasing))
                    flying.remove(tile)
                }
                DuelDie(tile.letter, Color(0xFFFFCF62), Color(0xFF39200C), Modifier.size(edge)
                    .clearAndSetSemantics { }.graphicsLayer {
                        val p = t.value
                        val arc = 4f * p * (1f-p)
                        val delta = tile.to.center - tile.from.center
                        val at = tile.from.center + delta * p - origin
                        translationX = at.x - size.width*.5f
                        translationY = at.y - size.height*(.5f + .72f*arc)
                        scaleX = ((1f-p)*tile.from.edge/tile.to.edge + p) / (1f - .19f*arc)
                        scaleY = scaleX
                        rotationZ = if (delta.x > 0f) 9f*arc else -9f*arc
                    }, gold = true, large = true,
                    pitch = { 10f + 104f*t.value*(1f-t.value) }, yaw = { -18f * (1f-t.value) })
            }
        }
    }
}
