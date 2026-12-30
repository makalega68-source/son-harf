package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val WORD_SIEGE_CAPTURE_FLIGHT_MS = 600
internal const val WORD_SIEGE_CAPTURE_STAGGER_MS = 50L

internal data class WordSiegeCaptureEffect(
    val batch: WordSiegeCaptureBatch,
    val targetInWindow: Offset,
    val accent: Color,
    val onCubeArrived: (Int) -> Unit,
    val onFinished: () -> Unit,
)

internal fun wordSiegeCaptureCellCenterInWindow(
    index: Int,
    transform: WordSiegeBoardTransform,
    cellSizePx: Float,
    viewportOriginInWindow: Offset,
): Offset {
    if (!wordSiegeCapturePositionReady(viewportOriginInWindow)) return Offset.Unspecified
    return viewportOriginInWindow + wordSiegeCellCenterInViewport(index, transform, cellSizePx)
}

internal fun wordSiegeCaptureArcPoint(start: Offset, end: Offset, progress: Float): Offset {
    val t = progress.coerceIn(0f, 1f)
    val oneMinus = 1f - t
    val lift = maxOf(
        42f,
        abs(end.y - start.y) * .10f + abs(end.x - start.x) * .055f,
    )
    val control = Offset(
        x = (start.x + end.x) / 2f,
        y = minOf(start.y, end.y) - lift,
    )
    return Offset(
        x = oneMinus * oneMinus * start.x + 2f * oneMinus * t * control.x + t * t * end.x,
        y = oneMinus * oneMinus * start.y + 2f * oneMinus * t * control.y + t * t * end.y,
    )
}

internal fun wordSiegeCaptureStaggerDelayMs(ordinal: Int): Long =
    ordinal.coerceAtLeast(0) * WORD_SIEGE_CAPTURE_STAGGER_MS

internal fun wordSiegeCapturePositionReady(position: Offset): Boolean =
    position.x.isFinite() && position.y.isFinite()

/** At most six visible couriers, regardless of the number of captured cells. */
internal fun siegeCaptureGroups(indices: List<Int>): List<List<Int>> {
    val cells = indices.distinct()
    if (cells.isEmpty()) return emptyList()
    return cells.chunked((cells.size + 5) / 6)
}

@Composable
internal fun WordSiegeCaptureFlightOverlay(effect: WordSiegeCaptureEffect,
    sourcePositionsInWindow: Map<Int, Offset>, anchorOriginInWindow: Offset) {
    val portal = LocalSiegeEffects.current
    val ready = effect.batch.indices.all { sourcePositionsInWindow[it]?.let(::wordSiegeCapturePositionReady) == true } &&
        wordSiegeCapturePositionReady(effect.targetInWindow)
    LaunchedEffect(effect.batch.updateKey, ready) {
        if (portal == null) {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                effect.batch.indices.distinct().forEach(effect.onCubeArrived)
                effect.onFinished()
            }
        } else if (ready && portal.flight?.key != effect.batch.updateKey) {
            portal.flight = SiegeFlightRequest(effect.batch.updateKey, sourcePositionsInWindow.toMap(),
                effect.targetInWindow, effect.accent, effect.batch.indices, effect.onCubeArrived, effect.onFinished)
        }
    }
    DisposableEffect(effect.batch.updateKey) {
        onDispose { if (portal?.flight?.key == effect.batch.updateKey) portal?.let { it.flight = null } }
    }
}

@Composable internal fun SiegeCaptureCanvas(flight: SiegeFlightRequest, origin: Offset) {
    val groups = remember(flight.key) { siegeCaptureGroups(flight.indices) }
    val light = arenaLightEffects()
    val labels = remember(groups) { groups.map { "+${it.size * WORD_SIEGE_CAPTURE_POINTS_PER_CUBE}" } }
    val rim = with(LocalDensity.current) { remember(density) { androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()) } }
    val time = remember(flight.key) { Animatable(0f) }
    LaunchedEffect(flight.key) {
        time.animateTo(1f, tween(760, easing = androidx.compose.animation.core.LinearEasing))
        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
            flight.indices.distinct().forEach(flight.arrived)
            flight.finished()
        }
    }
    val ink = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    } }
    val knight = if(light) null else ImageBitmap.imageResource(R.drawable.royal_guard)
    Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            groups.forEachIndexed { ordinal, cells ->
                val local = ((t - ordinal * .035f) / .80f).coerceIn(0f, 1f)
                if (local <= 0f || local >= 1f) return@forEachIndexed
                val eased = FastOutSlowInEasing.transform(local)
                val start = flight.sources.getValue(cells[cells.size / 2]) - origin
                if (!light && ordinal == 0 && local < .85f) {
                    val u = local / .85f
                    val opacity = minOf(1f, u*10f, (1f-u)*6f)
                    val unit = 1.dp.toPx()
                    val base = start + Offset(0f, -9f*unit)
                    val team = flight.accent.copy(alpha = opacity)
                    val metal = Color(0xFFFFDB87).copy(alpha = opacity)
                    val pole = base - Offset(0f, (10f + 22f*minOf(1f,u*2f))*unit)
                    drawLine(metal,base,pole,2f*unit)
                    for (i in 0..9) {
                        val wave = kotlin.math.sin(i*.5f-u*9f)*1.4f
                        val top = pole + Offset((i+1)*unit, wave*unit)
                        drawLine(team,top,top+Offset(0f,(10-i*.45f)*unit),1.5f*unit)
                    }
                    if(knight!=null) for (side in -1..1 step 2) {
                        val foot=base+Offset(side*(28f-13f*minOf(1f,2.4f*u))*unit,3f*unit)
                        val span=(26f*unit).toInt()
                        scale(-side.toFloat(),1f,foot){
                            drawImage(knight,dstOffset=IntOffset(foot.x.toInt()-span/2,foot.y.toInt()-span),
                                dstSize=IntSize(span,span),alpha=opacity)
                        }
                    }
                }
                val point = wordSiegeCaptureArcPoint(start, flight.target - origin, eased)
                val alpha = minOf(1f, local * 8f, (1f - local) * 9f)
                drawCircle(flight.accent.copy(alpha = .12f * alpha), 20.dp.toPx(), point)
                drawCircle(Color(0xFFFFF4DC).copy(alpha = alpha), 14.dp.toPx(), point)
                drawCircle(flight.accent.copy(alpha = .65f * alpha), 14.dp.toPx(), point,
                    style = rim)
                ink.color = Color(0xFF4C4436).copy(alpha = alpha).toArgb()
                ink.textSize = 11.dp.toPx()
                drawContext.canvas.nativeCanvas.drawText(labels[ordinal], point.x, point.y + ink.textSize * .35f, ink)
            }
    }
}
