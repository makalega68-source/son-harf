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
internal fun WordSiegeCaptureFlightOverlay(
    effect: WordSiegeCaptureEffect,
    sourcePositionsInWindow: Map<Int, Offset>,
    anchorOriginInWindow: Offset,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    val density = LocalDensity.current
    val ready = effect.batch.indices.all { sourcePositionsInWindow[it]?.let(::wordSiegeCapturePositionReady) == true } &&
        wordSiegeCapturePositionReady(effect.targetInWindow) && wordSiegeCapturePositionReady(anchorOriginInWindow)
    var frozen by remember(effect.batch.updateKey) { mutableStateOf<Pair<Map<Int, Offset>, Offset>?>(null) }
    LaunchedEffect(effect.batch.updateKey, ready) {
        if (ready && frozen == null) frozen = sourcePositionsInWindow.toMap() to effect.targetInWindow
    }
    val flight = frozen ?: return
    val groups = remember(effect.batch.updateKey) { siegeCaptureGroups(effect.batch.indices) }
    val time = remember(effect.batch.updateKey) { Animatable(0f) }
    val done = rememberUpdatedState(effect.onFinished)
    val arrival = rememberUpdatedState(effect.onCubeArrived)
    LaunchedEffect(effect.batch.updateKey) {
        time.animateTo(1f, tween(760, easing = androidx.compose.animation.core.LinearEasing))
        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
            effect.batch.indices.distinct().forEach { arrival.value(it) }
            done.value()
        }
    }
    val ink = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    } }
    // One fixed window, one timeline, draw-only progress: never one window per cube.
    Popup(alignment = Alignment.TopStart,
        offset = IntOffset(-anchorOriginInWindow.x.roundToInt(), -anchorOriginInWindow.y.roundToInt()),
        properties = PopupProperties(focusable = false, clippingEnabled = false)) {
        Canvas(androidx.compose.ui.Modifier.requiredSize(
            with(density) { view.rootView.width.toDp() }, with(density) { view.rootView.height.toDp() })) {
            val t = time.value
            groups.forEachIndexed { ordinal, cells ->
                val local = ((t - ordinal * .035f) / .80f).coerceIn(0f, 1f)
                if (local <= 0f || local >= 1f) return@forEachIndexed
                val eased = FastOutSlowInEasing.transform(local)
                val start = flight.first.getValue(cells[cells.size / 2])
                val point = wordSiegeCaptureArcPoint(start, flight.second, eased)
                val alpha = minOf(1f, local * 8f, (1f - local) * 9f)
                drawCircle(effect.accent.copy(alpha = .12f * alpha), 20.dp.toPx(), point)
                drawCircle(Color(0xFFFFF4DC).copy(alpha = alpha), 14.dp.toPx(), point)
                drawCircle(effect.accent.copy(alpha = .65f * alpha), 14.dp.toPx(), point,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                ink.color = Color(0xFF4C4436).copy(alpha = alpha).toArgb()
                ink.textSize = 11.dp.toPx()
                drawContext.canvas.nativeCanvas.drawText("+${cells.size * WORD_SIEGE_CAPTURE_POINTS_PER_CUBE}", point.x, point.y + ink.textSize * .35f, ink)
            }
        }
    }
}
