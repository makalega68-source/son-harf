package com.sonharf.game

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Kuşatma board viewport policy.
 * Close mode keeps a mobile overview: more cells are visible at once while
 * preserving readable letters and free 2D panning. Fit mode shows the complete 15x15 board.
 * A two-finger pinch switches between the two modes.
 */
internal enum class WordSiegeBoardViewportMode { CLOSE, FIT }

internal enum class WordSiegeBoardTapAction { PLACE, TOGGLE_VIEWPORT }

internal const val WORD_SIEGE_DESIRED_SCREEN_BORDER_DP = 1.3f
internal const val WORD_SIEGE_MIN_SCREEN_BORDER_DP = 1f
internal const val WORD_SIEGE_ONLINE_ZOOM_FACTOR = 2.00f
internal const val WORD_SIEGE_ONLINE_MAX_CLOSE_SCALE = 1.12f
internal const val WORD_SIEGE_PRACTICE_CLOSE_SCALE = 0.68f
internal const val WORD_SIEGE_PRACTICE_DOUBLE_TAP_SCALE = 1.0f
internal const val WORD_SIEGE_PRACTICE_MIN_SCALE = 0.62f
internal const val WORD_SIEGE_PRACTICE_MAX_SCALE = 1.24f
internal const val WORD_SIEGE_LAST_MOVE_ENTER_MS = 180
internal const val WORD_SIEGE_LAST_MOVE_HOLD_MS = 1_200
internal const val WORD_SIEGE_LAST_MOVE_EXIT_MS = 200
/** The last word stays clearly marked after its flash, until the next move. */
internal const val WORD_SIEGE_LAST_MOVE_REST_ALPHA = .8f

internal fun WordSiegeBoardViewportMode.toggle(): WordSiegeBoardViewportMode =
    if (this == WordSiegeBoardViewportMode.CLOSE) WordSiegeBoardViewportMode.FIT
    else WordSiegeBoardViewportMode.CLOSE

internal inline fun dispatchWordSiegeBoardTap(
    action: WordSiegeBoardTapAction,
    canPlace: Boolean,
    onPlace: () -> Unit,
    onToggleViewport: () -> Unit,
) {
    when (action) {
        WordSiegeBoardTapAction.PLACE -> if (canPlace) onPlace()
        WordSiegeBoardTapAction.TOGGLE_VIEWPORT -> onToggleViewport()
    }
}

internal fun wordSiegeFitScale(
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    boardWidthPx: Float,
    boardHeightPx: Float = boardWidthPx,
): Float {
    if (viewportWidthPx <= 0f || viewportHeightPx <= 0f || boardWidthPx <= 0f || boardHeightPx <= 0f) return 1f
    return minOf(viewportWidthPx / boardWidthPx, viewportHeightPx / boardHeightPx)
}

/**
 * Online CLOSE scale is derived from the current FIT scale rather than being hard-coded to 1x.
 * The board therefore grows by the requested two-step factor on every device while never
 * exceeding the authored 52dp cell size. This keeps the current stable viewport architecture,
 * but makes the double-tap enlargement consistent on narrow and tall screens.
 */
internal fun wordSiegeOnlineCloseScale(
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    boardWidthPx: Float,
    boardHeightPx: Float = boardWidthPx,
    zoomFactor: Float = WORD_SIEGE_ONLINE_ZOOM_FACTOR,
    maxScale: Float = WORD_SIEGE_ONLINE_MAX_CLOSE_SCALE,
): Float {
    val fit = wordSiegeFitScale(viewportWidthPx, viewportHeightPx, boardWidthPx, boardHeightPx)
    if (fit <= 0f || !fit.isFinite()) return maxScale.coerceAtLeast(0.01f)
    val safeMax = maxScale.coerceAtLeast(fit)
    return (fit * zoomFactor.coerceAtLeast(1f)).coerceIn(fit, safeMax)
}

internal fun wordSiegeFitPan(
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    boardWidthPx: Float,
    scale: Float,
    boardHeightPx: Float = boardWidthPx,
): Offset {
    if (
        viewportWidthPx <= 0f || viewportHeightPx <= 0f ||
        boardWidthPx <= 0f || boardHeightPx <= 0f || scale <= 0f
    ) return Offset.Zero
    val renderedWidthPx = boardWidthPx * scale
    val renderedHeightPx = boardHeightPx * scale
    return Offset(
        x = (viewportWidthPx - renderedWidthPx) / 2f,
        y = (viewportHeightPx - renderedHeightPx) / 2f,
    )
}

internal fun clampWordSiegeBoardPan(
    candidate: Offset,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    boardWidthPx: Float,
    scale: Float,
    boardHeightPx: Float = boardWidthPx,
): Offset {
    if (
        viewportWidthPx <= 0f || viewportHeightPx <= 0f ||
        boardWidthPx <= 0f || boardHeightPx <= 0f || scale <= 0f
    ) return Offset.Zero
    val renderedWidthPx = boardWidthPx * scale
    val renderedHeightPx = boardHeightPx * scale

    fun clampAxis(value: Float, viewportPx: Float, renderedPx: Float): Float =
        if (renderedPx <= viewportPx) {
            (viewportPx - renderedPx) / 2f
        } else {
            value.coerceIn(viewportPx - renderedPx, 0f)
        }

    return Offset(
        x = clampAxis(candidate.x, viewportWidthPx, renderedWidthPx),
        y = clampAxis(candidate.y, viewportHeightPx, renderedHeightPx),
    )
}

internal data class WordSiegeBoardTransform(
    val scale: Float,
    val pan: Offset,
    val renderedWidthPx: Float,
    val renderedHeightPx: Float,
)

/**
 * Single source of truth for rendering and hit-test geometry. FIT never reuses mutable CLOSE pan.
 */
internal fun wordSiegeBoardTransform(
    mode: WordSiegeBoardViewportMode,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    boardWidthPx: Float,
    boardHeightPx: Float = boardWidthPx,
    closeScale: Float = 1f,
    closePan: Offset = Offset.Zero,
): WordSiegeBoardTransform {
    val scale = if (mode == WordSiegeBoardViewportMode.FIT) {
        wordSiegeFitScale(viewportWidthPx, viewportHeightPx, boardWidthPx, boardHeightPx)
    } else {
        closeScale
    }
    val pan = if (mode == WordSiegeBoardViewportMode.FIT) {
        wordSiegeFitPan(viewportWidthPx, viewportHeightPx, boardWidthPx, scale, boardHeightPx)
    } else {
        clampWordSiegeBoardPan(
            closePan,
            viewportWidthPx,
            viewportHeightPx,
            boardWidthPx,
            scale,
            boardHeightPx,
        )
    }
    return WordSiegeBoardTransform(
        scale = scale,
        pan = pan,
        renderedWidthPx = boardWidthPx * scale,
        renderedHeightPx = boardHeightPx * scale,
    )
}

internal fun wordSiegeCenteredClosePan(
    index: Int,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    boardWidthPx: Float,
    cellSizePx: Float,
    scale: Float = 1f,
): Offset {
    if (cellSizePx <= 0f || scale <= 0f) return Offset.Zero
    val safeIndex = index.coerceIn(0, WordSiegeBoardSpec.LastIndex)
    val candidate = Offset(
        x = viewportWidthPx / 2f - (WordSiegeBoardSpec.column(safeIndex) + .5f) * cellSizePx * scale,
        y = viewportHeightPx / 2f - (WordSiegeBoardSpec.row(safeIndex) + .5f) * cellSizePx * scale,
    )
    return clampWordSiegeBoardPan(
        candidate = candidate,
        viewportWidthPx = viewportWidthPx,
        viewportHeightPx = viewportHeightPx,
        boardWidthPx = boardWidthPx,
        scale = scale,
    )
}

/** Screen-space cell center used by viewport overlays. */
internal fun wordSiegeCellCenterInViewport(
    index: Int,
    transform: WordSiegeBoardTransform,
    cellSizePx: Float,
): Offset {
    if (cellSizePx <= 0f || transform.scale <= 0f) return Offset.Zero
    val safeIndex = index.coerceIn(0, WordSiegeBoardSpec.LastIndex)
    val column = WordSiegeBoardSpec.column(safeIndex)
    val row = WordSiegeBoardSpec.row(safeIndex)
    return Offset(
        x = transform.pan.x + (column + .5f) * cellSizePx * transform.scale,
        y = transform.pan.y + (row + .5f) * cellSizePx * transform.scale,
    )
}

/**
 * Border is authored in board dp but must remain visually stable after board scaling.
 * The returned board-space width renders at the requested screen-space width.
 */
internal fun wordSiegeBoardBorderWidthDp(
    scale: Float,
    desiredScreenWidthDp: Float = WORD_SIEGE_DESIRED_SCREEN_BORDER_DP,
    minScreenWidthDp: Float = WORD_SIEGE_MIN_SCREEN_BORDER_DP,
): Float {
    val safeScreenWidth = maxOf(desiredScreenWidthDp, minScreenWidthDp)
    return if (scale > 0f) safeScreenWidth / scale else safeScreenWidth
}

internal fun wordSiegeBoardIndexAt(
    viewportPoint: Offset,
    transform: WordSiegeBoardTransform,
    cellSizePx: Float,
): Int? {
    if (cellSizePx <= 0f || transform.scale <= 0f) return null
    val boardX = (viewportPoint.x - transform.pan.x) / transform.scale
    val boardY = (viewportPoint.y - transform.pan.y) / transform.scale
    if (boardX < 0f || boardY < 0f || boardX >= cellSizePx * WordSiegeBoardSpec.Size || boardY >= cellSizePx * WordSiegeBoardSpec.Size) {
        return null
    }
    val column = floor(boardX / cellSizePx).toInt()
    val row = floor(boardY / cellSizePx).toInt()
    return WordSiegeBoardSpec.index(row, column)
}

/**
 * Board gestures: one finger pans (after the touch slop, so taps and tile drags still reach the
 * cells), two fingers pinch-zoom and pan. The pinch is read before the cells see the touch, because
 * a cell takes the second finger's press for itself, which used to cancel the pinch mid-way and
 * left the board stuck zoomed in.
 */
internal suspend fun PointerInputScope.detectWordSiegeBoardGestures(
    onEnd: () -> Unit = {},
    onTransform: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
) = awaitEachGesture {
    // Enter the event scope synchronously on the very first DOWN. A child launch
    // may start after that dispatch and then miss the whole opening pinch.
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    var pinched = false
    var panning = false
    var distance = Offset.Zero
    val slop = viewConfiguration.touchSlop
    try {
        while (true) {
            val initial = awaitPointerEvent(PointerEventPass.Initial)
            val fingers = initial.changes.count { it.pressed }
            if (fingers >= 2) {
                pinched = true
                val zoom = initial.calculateZoom()
                val pan = initial.calculatePan()
                if (zoom.isFinite() && zoom > 0f && (zoom != 1f || pan != Offset.Zero)) {
                    val center = initial.calculateCentroid(useCurrent = false)
                    if (center != Offset.Unspecified) onTransform(center, pan, zoom)
                }
                initial.changes.forEach { it.consume() }
            } else if (pinched) {
                // Suppress a stray tap as the second finger lifts. Keep the
                // remaining finger in control until both leave the glass.
                if (fingers == 1) {
                    val finger = initial.changes.first { it.pressed }
                    val delta = finger.positionChange()
                    if (delta != Offset.Zero) onTransform(finger.previousPosition, delta, 1f)
                }
                initial.changes.forEach { it.consume() }
            } else if (fingers == 1) {
                // Give a placed tile first refusal on a one-finger drag.
                val main = awaitPointerEvent(PointerEventPass.Main)
                val finger = main.changes.firstOrNull { it.pressed } ?: break
                if (finger.isConsumed) break
                val delta = finger.positionChange()
                distance += delta
                if (!panning && distance.getDistance() > slop) panning = true
                if (panning && delta != Offset.Zero) {
                    onTransform(finger.previousPosition, delta, 1f)
                    finger.consume()
                }
            }
            if (fingers == 0) break
        }
    } finally {
        if (pinched || panning) onEnd()
    }
}

/** During a drag cache only the grid, inside the non-clipped outer frame.
 * Bound the extra RGBA layer to 16 MiB and skip it on memory-constrained devices. */
@androidx.compose.runtime.Composable
internal fun rememberSiegeGridCacheAllowed(boardPx: Float): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(context, boardPx) {
        val memory = context.getSystemService(android.app.ActivityManager::class.java)
        boardPx > 0f && boardPx <= 2048f && memory != null && !memory.isLowRamDevice &&
            memory.memoryClass >= 192
    }
}

/** The integer pixel pitch used by each Compose size modifier. */
internal fun siegeCellPixels(raw:Float):Float = raw.roundToInt().coerceAtLeast(1).toFloat()

internal fun siegeCanFollowMove(
    mode:WordSiegeBoardViewportMode, movingGrid:Boolean, rackIndex:Int?, fromCell:Int?,
):Boolean = mode==WordSiegeBoardViewportMode.CLOSE && !movingGrid && rackIndex==null && fromCell==null
