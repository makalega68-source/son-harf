package com.sonharf.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** One finite orbit in the mascot's art space. +z points towards the viewer. */
internal class ObiOrbit {
    var x = 0f
        private set
    var y = 0f
        private set
    var z = 0f
        private set
    var scale = 1f
        private set

    fun project(turn: Float) {
        val a = turn * (2f * PI.toFloat())
        val dx = 484f * cos(a)
        val along = 484f * sin(a)
        z = along * .8f
        scale = 2200f / (2200f - z)
        x = 660f + dx * scale
        y = 726f + (along * .60f + .12f * dx) * scale
    }
}

internal fun obiPulse(elapsed: Long, duration: Long): Float {
    if (elapsed <= 0L || elapsed >= duration) return 0f
    val t = elapsed.toFloat() / duration
    val f = if (t < .22f) t / .22f else (1f - t) / .78f
    return f * f * (3f - 2f * f)
}

/** The hands approach the lens as they reach in front of the face, clearing the shell. */
internal fun obiReach(x: Float): Float = ((510f - abs(x - 660f)) / 350f).coerceIn(0f, 1f)

/** Project the optical axis from the same camera (distance four radii) as the glass shader. */
internal class ObiOpticalAxis {
    var x = 0f
        private set
    var y = 0f
        private set
    var depth = 1f
        private set

    fun aim(left: Boolean, gazeX: Float, gazeY: Float) {
        val u = (if (left) .167f else -.167f) + gazeX.coerceIn(-1f,1f) * .205f
        val v = .035f + gazeY.coerceIn(-1f,1f) * .17f
        depth = 1f / kotlin.math.sqrt(1f + u*u + v*v)
        val projection = 3.87298335f * depth / (4f - depth)
        x = 124f * projection * u
        y = 128f * projection * v
    }
}
