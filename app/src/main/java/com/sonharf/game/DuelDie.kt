package com.sonharf.game

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas as NativeCanvas
import androidx.compose.ui.platform.LocalContext
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Share the same small, density-independent texture across every rack. */
private object WalnutTexture {
    private var image: Bitmap? = null
    @Synchronized fun read(resources: android.content.res.Resources): Bitmap =
        image ?: requireNotNull(BitmapFactory.decodeResource(resources, R.drawable.kt_walnut))
            .also { it.setHasMipMap(true); image = it }
}

@Composable
internal fun walnutTexture(): Bitmap {
    val resources = LocalContext.current.resources
    return remember(resources) { WalnutTexture.read(resources) }
}

/**
 * A rounded solid in object space. Project slices of the extrusion back to front,
 * then the inset face and the printed letter. Reuse matrices and paints between
 * frames. Rendering only happens on demand, on the same canvas as the board.
 */
private class DiePainter(walnut: Bitmap, text: String, ink: Int, face: Int, dark: Boolean, gold: Boolean, fontRatio: Float) {
    private val projection = DuelProjection()
    private val src = floatArrayOf(0f, 0f, 512f, 0f, 512f, 512f, 0f, 512f)
    private val dst = FloatArray(8)
    private val faceTransform = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(if (text.length == 1) "serif" else "sans-serif-black", Typeface.BOLD)
        textSize = 512f * fontRatio
        textAlign = Paint.Align.CENTER
        val width = measureText(text)
        if (width > 408f) textSize *= 408f / width
    }
    private val baseline = Rect().let {
        label.getTextBounds(text, 0, text.length, it)
        256f - it.exactCenterY()
    }
    private val grain = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(walnut, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            val shift = text.hashCode().and(127).toFloat()
            it.setLocalMatrix(Matrix().apply { setTranslate(shift * 2f, shift) })
        }
        alpha = if (dark) 18 else if (gold) 39 else 27
    }
    private val word = text
    private val lettering = ink
    private val lip = if (dark) 0xFF85601A.toInt() else 0x84FFFFFF.toInt()
    private fun enamel(x: Float, y: Float, vararg colors: Int) =
        LinearGradient(0f, 0f, x, y, colors, null, Shader.TileMode.CLAMP)

    private val edge = enamel(512f, 0f,
        0xFF764415.toInt(), 0xFFE5AA47.toInt(), 0xFFAE641C.toInt(),
        0xFF73421C.toInt(), 0xFFC68830.toInt(), 0xFF633811.toInt())
    private val bezel = enamel(280f, 490f,
        0xFFFFF6C4.toInt(), 0xFFFFD874.toInt(), 0xFF995B14.toInt(),
        0xFFF7C356.toInt(), 0xFFAE671D.toInt())
    private val material = when {
        dark -> enamel(140f, 486f, 0xFF4D5361.toInt(), face, 0xFF0F1117.toInt())
        gold -> enamel(110f, 480f, 0xFFFFF6DD.toInt(), 0xFFFFE9A9.toInt(), 0xFFF0B958.toInt())
        else -> enamel(105f, 482f, 0xFFFFFEF1.toInt(), face, 0xFFEEC87B.toInt())
    }
    private val gloss = enamel(155f, 305f, 0x65FFFFFF, 0x15FFFFFF, 0x00FFFFFF)

    private inline fun slice(canvas: NativeCanvas, depth: Float, draw: () -> Unit) {
        projection.plane(depth, dst)
        if (!faceTransform.setPolyToPoly(src, 0, dst, 0, 4)) return
        // Use the same instance for both operations. Canvas.getMatrix() returns a copy.
        val token = canvas.save()
        try {
            canvas.concat(faceTransform)
            draw()
        } finally {
            canvas.restoreToCount(token)
        }
    }

    fun render(c: NativeCanvas, side: Float, pitch: Float, yaw: Float, large: Boolean) {
        if (side < 2f) return
        projection.pose(side, pitch.coerceIn(-45f, 48f), yaw.coerceIn(-42f, 42f))
        paint.shader = null
        paint.color = 0x340A1421
        c.drawOval(.10f * side, .83f * side, .92f * side, .985f * side, paint)
        paint.color = 0xFF61340B.toInt()
        slice(c, -.165f) { c.drawRoundRect(2f, 2f, 510f, 510f, 105f, 105f, paint) }
        paint.shader = edge
        val steps = if (large) 9 else 3
        for (i in 0..steps) {
            slice(c, -.14f + .26f * i / steps) {
                c.drawRoundRect(0f, 0f, 512f, 512f, 104f, 104f, paint)
            }
        }
        slice(c, .15f) {
            paint.shader = bezel
            c.drawRoundRect(0f, 0f, 512f, 512f, 104f, 104f, paint)
            paint.shader = null
            paint.color = 0xFFFFEBAB.toInt()
            c.drawRoundRect(10f, 8f, 502f, 499f, 95f, 95f, paint)
            paint.shader = material
            c.drawRoundRect(16f, 16f, 496f, 496f, 89f, 89f, paint)
            c.drawRoundRect(16f, 16f, 496f, 496f, 89f, 89f, grain)
            paint.color = 0xFFFFFFFF.toInt()
            if (large) {
                paint.shader = gloss
                c.drawRoundRect(21f, 19f, 491f, 491f, 85f, 85f, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.color = 0x48986224
                c.drawRoundRect(34f, 34f, 478f, 478f, 71f, 71f, paint)
                paint.style = Paint.Style.FILL
                label.color = lip
                c.drawText(word, 256f, baseline + 6f, label)
            }
            label.color = lettering
            c.drawText(word, 256f, baseline, label)
        }
    }
}

/** The pose is read during draw, so changing a tile angle does not recompose the match. */
@Composable
internal fun DuelDie(
    text: String,
    face: Color,
    ink: Color,
    modifier: Modifier,
    gold: Boolean = false,
    large: Boolean = false,
    fontRatio: Float = .62f,
    description: String = text,
    pitch: () -> Float = { 14f },
    yaw: () -> Float = { -5f },
) {
    val dark = SonHarfCosmetics.darkArenaTheme && !gold
    val walnut = walnutTexture()
    val painter = remember(walnut, text, face, ink, dark, gold, fontRatio) {
        DiePainter(walnut, text, ink.toArgb(), face.toArgb(), dark, gold, fontRatio)
    }
    Canvas(modifier.semantics { contentDescription = description }) {
        val side = size.minDimension
        val c = drawContext.canvas.nativeCanvas
        val token = c.save()
        try {
            c.translate((size.width - side) * .5f, (size.height - side) * .5f)
            painter.render(c, side, pitch(), yaw(), large)
        } finally {
            c.restoreToCount(token)
        }
    }
}
