package com.sonharf.game

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Android 8–12 and software canvases. The base reflection is a 640px bake of the same
 * SHELL surface with its moving highlights removed. The eyes, highlights, gesture depth
 * and orbit are still computed per frame. No per-frame bitmap generation or readback.
 */
internal class ObiCompat private constructor(private val surface: Bitmap) : ObiGlass {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val body = RectF(241f,194f,1099f,1072f)
    private val aperturePath = Path().apply { addOval(-124f,-128f,124f,128f,Path.Direction.CW) }
    private val axis = ObiOpticalAxis()
    private val softbox = RadialGradient(0f,0f,59f, intArrayOf(
        0xFFFFFFFF.toInt(),0xCCA6F7FF.toInt(),0x003BAFFF),floatArrayOf(0f,.32f,1f),Shader.TileMode.CLAMP)
    private val white = RadialGradient(0f,29f,152f, intArrayOf(
        0xFFFFFFFF.toInt(),0xFFF1EFFF.toInt(),0xFFAAA1E1.toInt(),0xFF6157A0.toInt()),
        floatArrayOf(0f,.52f,.9f,1f),Shader.TileMode.CLAMP)
    private val iris = LinearGradient(0f,-1f,0f,1f,intArrayOf(
        0xFF2E167D.toInt(),0xFF6634DD.toInt(),0xFF259FF8.toInt(),0xFF7CFCFF.toInt()),
        floatArrayOf(0f,.38f,.75f,1f),Shader.TileMode.CLAMP)
    private val palm = RadialGradient(-.28f,-.42f,1.4f,intArrayOf(
        0xFFE2FFFF.toInt(),0xFF45D9FF.toInt(),0xFF273AAC.toInt(),0xFF987BFF.toInt()),
        floatArrayOf(0f,.28f,.8f,1f),Shader.TileMode.CLAMP)

    override fun shell(c: Canvas, lightX: Float, lightY: Float, charge: Float, pressure: Float) {
        fill.shader = null
        fill.alpha = 255
        c.drawBitmap(surface,null,body,fill)
        val x = 410f + lightX * 340f
        val y = 320f + lightY * 325f
        val saved = c.save()
        c.translate(x,y)
        c.rotate(-37f)
        c.scale(1.18f,.62f)
        fill.shader = softbox
        c.drawCircle(0f,0f,59f,fill)
        fill.shader = null
        fill.color = 0xEFFFFFFF.toInt()
        c.drawCircle(0f,0f,13f + charge * 5f,fill)
        c.drawCircle(-56f,8f,8f,fill)
        c.restoreToCount(saved)
        if (pressure > .02f || charge > .02f) {
            fill.color = if (pressure > charge) 0xFFFF8356.toInt() else 0xFF9FFFFD.toInt()
            fill.alpha = (155f * maxOf(pressure,charge)).toInt().coerceIn(0,255)
            fill.style = Paint.Style.STROKE
            fill.strokeWidth = 8f
            c.drawOval(body,fill)
            fill.style = Paint.Style.FILL
        }
    }

    override fun eye(c: Canvas, left: Boolean, gazeX: Float, gazeY: Float, aperture: Float) {
        val saved = c.save()
        c.translate(if (left) 510f else 890f,650f)
        c.clipPath(aperturePath)
        fill.alpha = 255
        fill.shader = white
        c.drawOval(-124f,-128f,124f,128f,fill)
        axis.aim(left,gazeX,gazeY)
        c.translate(axis.x,axis.y)
        c.scale(aperture * 79f * axis.depth,aperture * 94f * axis.depth)
        fill.shader = null
        fill.color = 0xFF100930.toInt()
        c.drawCircle(0f,0f,1f,fill)
        fill.shader = iris
        c.drawCircle(0f,0f,.91f,fill)
        fill.shader = null
        fill.color = 0xFF08051E.toInt()
        c.drawCircle(0f,-.055f,.60f,fill)
        fill.color = 0xFFFFFFFF.toInt()
        val glint = -.22f - axis.x / 245f
        c.drawCircle(glint,-.36f,.18f,fill)
        c.drawCircle(glint+.43f,-.46f,.085f,fill)
        fill.color = 0xBBDDFFFF.toInt()
        c.drawCircle(.32f,.59f,.12f,fill)
        c.restoreToCount(saved)
    }

    override fun mitten(c: Canvas, side: Float, reach: Float) {
        val saved = c.save()
        c.scale(side*58f,58f)
        fill.alpha = 255
        fill.shader = palm
        c.drawCircle(0f,0f,1f,fill)
        c.translate(-.7f*side,-.55f)
        c.scale(.44f,.44f)
        c.drawCircle(0f,0f,1f,fill)
        c.restoreToCount(saved)
    }

    companion object {
        private var shared: Bitmap? = null
        @Synchronized fun create(resources: Resources): ObiCompat? {
            val map = shared ?: BitmapFactory.decodeResource(resources,R.drawable.obi_shell_compat)
                ?.also { it.setHasMipMap(true); shared = it } ?: return null
            return ObiCompat(map)
        }
    }
}
