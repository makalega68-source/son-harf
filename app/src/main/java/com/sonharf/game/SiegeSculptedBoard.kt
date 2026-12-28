package com.sonharf.game

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlin.math.sin

/** A quiet maple surface. No perpetual animation invalidates the 225-cell board. */
internal fun DrawScope.drawSiegeSculptedFrame(skin: WordSiegeBoardSkin, plate: androidx.compose.ui.graphics.ImageBitmap?) {
    val e = skin.extent(size.width)
    val o = Offset(-e.left, -e.top)
    val slab = Size(e.width, e.height)
    val r = CornerRadius(e.left * .7f)
    drawRoundRect(Color(0xFFC7AD88), o + Offset(0f, e.left * .2f), slab, r)
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFF5E9D6), Color(0xFFE6CEAA))), o, slab, r)
    if (plate != null) drawRoundRect(androidx.compose.ui.graphics.ShaderBrush(
        androidx.compose.ui.graphics.ImageShader(plate, androidx.compose.ui.graphics.TileMode.Mirror,
            androidx.compose.ui.graphics.TileMode.Mirror)), o, slab, r, alpha = .8f)
    drawRoundRect(Color.White.copy(.5f), o, slab, r, style = Stroke(1.2f))
    drawRect(Color(0xFFB8A58A).copy(.16f))
}

/** Seven shared raster surfaces replace hundreds of gradient/clip draws each frame.
 * The 256 px source is larger than a board cell even when zoomed on most phones.
 * Cache keys are semantic bonus codes; arbitrary input cannot expand the cache. */
private object SiegeSocketBitmaps {
    private val cache = android.util.LruCache<Int, android.graphics.Bitmap>(7)
    fun get(color: Color): android.graphics.Bitmap {
        val key = color.toArgb()
        cache.get(key)?.let { return it }
        val side = 256
        val bitmap = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val w = side.toFloat()
        val rim = w * .035f
        val corner = w * .13f
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun gradient(x1:Float,y1:Float, x2:Float,y2:Float, colors:List<Color>) =
            android.graphics.LinearGradient(x1,y1,x2,y2,colors.map { it.toArgb() }.toIntArray(),null,android.graphics.Shader.TileMode.CLAMP)
        paint.shader = gradient(0f,0f,0f,w,listOf(Color(0xFFADB6B5),Color(0xFFDCE1DD)))
        canvas.drawRoundRect(0f,0f,w,w,corner,corner,paint)
        paint.shader = gradient(0f,0f,w,w,listOf(
            androidx.compose.ui.graphics.lerp(color,Color.Black,.06f),color.copy(alpha=.96f),
            androidx.compose.ui.graphics.lerp(color,Color.White,.22f).copy(alpha=.80f)))
        canvas.drawRoundRect(rim,rim*1.9f,w-rim,w-rim*.7f,corner*.75f,corner*.75f,paint)
        paint.shader = gradient(0f,0f,0f,w,listOf(Color.Black.copy(.035f),Color.Transparent))
        canvas.drawRoundRect(rim,rim*1.9f,w-rim,rim*1.9f+w*.27f,corner*.75f,corner*.75f,paint)
        paint.shader = null
        paint.color = Color.White.copy(.35f).toArgb()
        paint.strokeWidth = maxOf(.6f,rim*.5f)
        canvas.drawLine(corner,w-rim*.6f,w-corner,w-rim*.6f,paint)
        cache.put(key,bitmap)
        return bitmap
    }
}

/** An inset socket; identical material and bonus palette for practice and live boards. */
internal fun Modifier.siegeSculptedSocket(bonus: String?): Modifier = drawWithCache {
    val color = when (bonus) {
        "2H" -> Color(0xFFAAE3DF)
        "3H" -> Color(0xFF69C2CD)
        "2K" -> Color(0xFFFFDB91)
        "3K" -> Color(0xFFFFBD5F)
        WordSiegeBoardSpec.CenterBonus -> Color(0xFFF5DA7B)
        WordSiegeBoardSpec.StarBonus -> Color(0xFFFFE5A3)
        else -> Color(0xFFF0F1EE)
    }
    val texture = SiegeSocketBitmaps.get(color)
    val target = android.graphics.RectF(0f,0f,size.width,size.height)
    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    onDrawBehind { drawContext.canvas.nativeCanvas.drawBitmap(texture,null,target,paint) }
}
