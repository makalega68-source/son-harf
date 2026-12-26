package com.sonharf.game

import android.graphics.Canvas as NativeCanvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** A solid projected from object space. Letter and value stay on its front plane. */
private class SiegeSolidPainter(word: String, value: String, face: Int, ink: Int, private val detail: Int) {
    private val projection = DuelProjection()
    private val source = floatArrayOf(0f, 0f, 512f, 0f, 512f, 512f, 0f, 512f)
    private val target = FloatArray(8)
    private val matrix = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val title = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        textSize = 306f
        val width = measureText(word)
        if (width > 350f) textSize *= 350f / width
    }
    private val point = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textSize = 103f; textAlign = Paint.Align.RIGHT
    }
    private val baseline = Rect().let {
        title.getTextBounds(word, 0, word.length, it)
        242f - it.exactCenterY()
    }
    private val text = word
    private val points = value
    private val textColor = ink
    private fun mix(color: Int, other: Int, amount: Float): Int {
        fun c(shift: Int) = (((color shr shift) and 255) * (1f - amount) +
            ((other shr shift) and 255) * amount).toInt().coerceIn(0, 255)
        return (255 shl 24) or (c(16) shl 16) or (c(8) shl 8) or c(0)
    }
    private fun gradient(vararg colors: Int) =
        LinearGradient(40f, 0f, 405f, 512f, colors, null, Shader.TileMode.CLAMP)
    private val wall = gradient(mix(face, 0xFF000000.toInt(), .58f), mix(face, -1, .12f),
        mix(face, 0xFF000000.toInt(), .32f), mix(face, 0xFF000000.toInt(), .65f))
    private val rim = gradient(mix(face, -1, .82f), mix(face, -1, .26f),
        mix(face, 0xFF000000.toInt(), .36f), mix(face, -1, .34f))
    private val enamel = gradient(mix(face, -1, .48f), mix(face, -1, .16f), face,
        mix(face, 0xFF000000.toInt(), .17f))
    private val gloss = LinearGradient(0f, 8f, 120f, 335f,
        intArrayOf(0x75FFFFFF, 0x08FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
    private inline fun plane(canvas: NativeCanvas, depth: Float, draw: () -> Unit) {
        projection.plane(depth, target)
        if (!matrix.setPolyToPoly(source, 0, target, 0, 4)) return
        val token = canvas.save()
        try { canvas.concat(matrix); draw() } finally { canvas.restoreToCount(token) }
    }

    fun draw(canvas: NativeCanvas, side: Float) {
        if (side < 2f) return
        projection.pose(side, SiegeTilePose.Pitch, SiegeTilePose.Yaw)
        paint.shader = null; paint.color = 0x48030C12
        canvas.drawOval(side * .08f, side * .80f, side * .95f, side * .99f, paint)
        paint.alpha = 255 // The body's enamel is opaque; only its cast shadow is translucent.
        paint.shader = wall
        // More slices only on large rack tiles; a small board tile needs four.
        val steps = detail
        for (step in 0..steps) plane(canvas, SiegeTilePose.Back + .40f * step / steps) {
            canvas.drawRoundRect(0f, 0f, 512f, 512f, 74f, 74f, paint)
        }
        plane(canvas, SiegeTilePose.Front) {
            paint.shader = rim
            canvas.drawRoundRect(0f, 0f, 512f, 512f, 74f, 74f, paint)
            paint.shader = enamel
            canvas.drawRoundRect(17f, 15f, 495f, 494f, 61f, 61f, paint)
            paint.shader = gloss
            canvas.drawRoundRect(22f, 19f, 490f, 489f, 57f, 57f, paint)
            paint.shader = null; paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f; paint.color = 0x40FFFFFF
            canvas.drawRoundRect(29f, 26f, 483f, 482f, 51f, 51f, paint)
            paint.style = Paint.Style.FILL
            title.color = 0x50010B10
            canvas.drawText(text, 256f, baseline + 7f, title)
            title.color = textColor
            canvas.drawText(text, 256f, baseline, title)
            point.color = textColor
            canvas.drawText(points, 455f, 457f, point)
        }
    }
}

/** Shared, resolution-independent display lists. Repeated letters never rebuild their 3D planes. */
internal object SiegeTilePictures {
    private data class Key(val text: String, val value: String, val face: Int, val ink: Int, val detail: Int)
    private val cache = LruCache<Key, Picture>(96)
    var builds: Int = 0
        private set

    fun get(text: String, value: String, face: Int, ink: Int, detail: Int): Picture {
        val key = Key(text, value, face, ink, detail)
        cache.get(key)?.let { return it }
        val picture = Picture()
        val canvas = picture.beginRecording(512, 512)
        try { SiegeSolidPainter(text, value, face, ink, detail).draw(canvas, 512f) }
        finally { picture.endRecording() }
        builds++
        cache.put(key, picture)
        return picture
    }
}

/** Replay one cached display list; no projection, shader creation or renderer thread per frame. */
@Composable internal fun SiegeSolidTile(text: String, value: String, face: Color, ink: Color,
    modifier: Modifier, description: String, used: Boolean = false) {
    val target = remember { RectF() }
    val accessible = if (description.isBlank()) modifier else modifier.semantics { contentDescription = description }
    Canvas(accessible) {
        val side = size.minDimension
        val canvas = drawContext.canvas.nativeCanvas
        val token = canvas.save()
        try {
            if (side < 2f) return@Canvas
            if (used) canvas.saveLayerAlpha(0f, 0f, size.width, size.height, 75)
            target.set(0f, 0f, size.width, size.height)
            canvas.drawPicture(SiegeTilePictures.get(text, value, face.toArgb(), ink.toArgb(), if (side >= 90f) 6 else 2), target)
        } finally { canvas.restoreToCount(token) }
    }
}
