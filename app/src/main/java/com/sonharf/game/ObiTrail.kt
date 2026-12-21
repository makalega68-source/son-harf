package com.sonharf.game

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Split front and rear passes so light cannot shine straight through Obi's head. */
internal class ObiTrail {
    private val point = ObiOrbit()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flare = Path().apply {
        moveTo(0f, -1.3f)
        quadTo(.12f, -.15f, 1f, 0f)
        quadTo(.12f, .15f, 0f, 1.3f)
        quadTo(-.12f, .15f, -1f, 0f)
        quadTo(-.12f, -.15f, 0f, -1.3f)
    }
    private var start = -2000L
    private var gold = false

    fun launch(now: Long, earned: Boolean) {
        start = now
        gold = earned
    }

    fun intensity(now: Long): Float = obiPulse(now - start, 1250L)

    fun draw(canvas: Canvas, now: Long, front: Boolean) {
        val light = intensity(now)
        if (light <= 0f) return
        val t = (now - start) / 1250f
        val hue = if (gold) 0xFFFFCC63.toInt() else 0xFF63E6FF.toInt()
        for (i in 0..2) {
            for (j in 8 downTo 0) {
                point.project(t * 1.08f - .08f * t * t + i / 3f - j * .011f)
                if ((point.z >= 0f) != front) continue
                val d = point.scale * (1f - j * .1f)
                val radius = (if (j == 0) 23f else 11f) * d
                paint.color = hue
                paint.alpha = (light * d * 48f).toInt()
                canvas.drawCircle(point.x, point.y, radius * 1.5f, paint)
                paint.alpha = (light * d * 200f).toInt().coerceIn(0,255)
                if (j != 0) {
                    canvas.drawCircle(point.x, point.y, radius * .64f, paint)
                } else {
                    val save = canvas.save()
                    canvas.translate(point.x, point.y)
                    canvas.scale(radius, radius)
                    canvas.drawPath(flare, paint)
                    paint.color = 0xFFFFFFFF.toInt()
                    paint.alpha = (light * 250f).toInt()
                    canvas.scale(.62f, .66f)
                    canvas.drawPath(flare, paint)
                    canvas.restoreToCount(save)
                }
            }
        }
    }
}
