package com.sonharf.game

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Geometry in tile units. Front and back have independent perspective transforms.
 * Positive z faces the player, x runs right, y down. No clock or network state lives here. */
internal class DuelProjection {
    private var cp = 1f
    private var sp = 0f
    private var cy = 1f
    private var sy = 0f
    private var side = 0f
    private var centre = 0f

    fun pose(pixels: Float, pitch: Float, yaw: Float) {
        val x = pitch * .017453293f
        val y = yaw * .017453293f
        cp = cos(x)
        sp = sin(x)
        cy = cos(y)
        sy = sin(y)
        centre = pixels * .5f
        side = pixels * .85f
    }

    /** Project the corners of a plane at [z] into a reusable 4-point matrix buffer. */
    fun plane(z: Float, dest: FloatArray) {
        for (i in 0..3) {
            val x = if (i == 0 || i == 3) -.5f else .5f
            val y = if (i < 2) -.5f else .5f
            val xp = x * cy + z * sy
            val zp = z * cy - x * sy
            val yp = y * cp - zp * sp
            val depth = y * sp + zp * cp
            val perspective = side * 4.8f / (4.8f - depth)
            dest[i * 2] = centre + xp * perspective
            dest[i * 2 + 1] = centre + yp * perspective
        }
    }
}

/** Fit a whole chain without dropping its linking suffix. A second row is used only when needed. */
internal data class DuelRack(val columns: Int, val rows: Int, val edge: Float, val gap: Float)

internal fun duelRackLayout(count: Int, widthDp: Float, heightDp: Float, preferredDp: Float): DuelRack {
    val n = count.coerceAtLeast(1)
    val w = widthDp.coerceAtLeast(0f)
    val h = heightDp.coerceAtLeast(0f)
    val two = n > 1 && w / n < 17f && h >= 27f
    val rows = if (two) 2 else 1
    val columns = (n + rows - 1) / rows
    val gap = min(if (two || w / n < 24f) 1f else 2f, w / columns * .08f)
    val edge = minOf(preferredDp, (w - (columns - 1) * gap) / columns, (h - (rows - 1) * gap) / rows)
    return DuelRack(columns, rows, edge.coerceAtLeast(0f), gap)
}

/** Both streams must refer to one and the same new move before a gain can label its word. */
internal data class DuelGain(val wordCount: Int, val mine: Boolean, val points: Int)

internal fun confirmedDuelGain(oldCount: Int, count: Int, mine: Int, theirs: Int): DuelGain? = when {
    count != oldCount + 1 -> null
    mine > 0 && theirs <= 0 -> DuelGain(count, true, mine)
    theirs > 0 && mine <= 0 -> DuelGain(count, false, theirs)
    else -> null
}

internal fun DuelGain?.pointsFor(count: Int, received: Int, mine: Boolean): Int =
    if (this != null && count == wordCount && received == count && this.mine == mine) points else 0
