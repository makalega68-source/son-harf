package com.sonharf.game

import android.graphics.Canvas as NativeCanvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Surface-only treatments; territory face colours, letter values and hit targets stay identical. */
internal enum class SiegeTileMaterial { MAPLE, RIVER_STONE, FROST, OBSIDIAN, WALNUT, PORCELAIN, LAPIS }
internal val SiegeTileCollectionIds = setOf("tile_walnut", "tile_porcelain", "tile_lapis")
internal fun tileCollectionMaterial(id: String?): SiegeTileMaterial? = when(id) {
    "tile_walnut" -> SiegeTileMaterial.WALNUT
    "tile_porcelain" -> SiegeTileMaterial.PORCELAIN
    "tile_lapis" -> SiegeTileMaterial.LAPIS
    else -> null
}
internal data class SiegeTilePalette(val face:Color,val ink:Color)

/** Only neutral rack/pending stones adopt the collection's full material colour.
 * Committed player/rival territory remains green/red, independent of ownership. */
internal fun collectionTilePalette(material:SiegeTileMaterial,base:Color,ink:Color,neutral:Boolean):SiegeTilePalette {
    if(!neutral) return SiegeTilePalette(base,ink)
    return when(material) {
        SiegeTileMaterial.WALNUT -> SiegeTilePalette(Color(0xFF75451F),Color(0xFFFFF4D9))
        SiegeTileMaterial.PORCELAIN -> SiegeTilePalette(Color(0xFFF2EEE3),Color(0xFF332A23))
        SiegeTileMaterial.LAPIS -> SiegeTilePalette(Color(0xFF20385D),Color(0xFFFFE9AD))
        else -> SiegeTilePalette(base,ink)
    }
}
internal fun hasIndependentSiegeMaterial():Boolean = tileCollectionMaterial(SonHarfCosmetics.tileSkinId)!=null

internal fun selectedSiegeMaterial(board: WordSiegeBoardSkin?, itemId: String?): SiegeTileMaterial =
    tileCollectionMaterial(itemId) ?: tileMaterialForBoard(board)
internal fun tileMaterialForBoard(skin:WordSiegeBoardSkin?):SiegeTileMaterial=when(skin) {
    WordSiegeBoardSkin.RIVER_VALLEY->SiegeTileMaterial.RIVER_STONE
    WordSiegeBoardSkin.FROST_CITADEL->SiegeTileMaterial.FROST
    WordSiegeBoardSkin.OBSIDIAN->SiegeTileMaterial.OBSIDIAN
    else->SiegeTileMaterial.MAPLE
}

/** Alternate walnut/dark renderer keeps its existing bevel, ink and territory layout.
 * The same material family is applied beneath text, cached at the current cell size. */
internal fun visibleSiegeMaterial():SiegeTileMaterial=tileCollectionMaterial(SonHarfCosmetics.tileSkinId)
    ?: WordSiegeBoardSkins.active?.let(::tileMaterialForBoard)
    ?: if(SonHarfTheme.IsDark)SiegeTileMaterial.OBSIDIAN else SiegeTileMaterial.MAPLE
internal fun Modifier.siegeFlatMaterial(material:SiegeTileMaterial):Modifier=drawWithCache {
    val w=size.width;val h=size.height
    val lines=when(material) {
        SiegeTileMaterial.MAPLE->List(8){i->ComposePath().apply {
            val y=h*(i+1)/9f;moveTo(0f,y);cubicTo(w*.24f,y-h*.035f,w*.36f,y+h*.04f,w*.55f,y);cubicTo(w*.75f,y-h*.035f,w*.88f,y+h*.025f,w,y)
        }}
        SiegeTileMaterial.FROST->List(5){i->ComposePath().apply { val x=w*(i-1)*.28f;moveTo(x,0f);lineTo(x+w*.45f,h) }}
        SiegeTileMaterial.OBSIDIAN->List(4){i->ComposePath().apply { val y=h*(i+1)/5;moveTo(0f,y);lineTo(w*.22f,y-h*.07f);lineTo(w*.43f,y+h*.04f);lineTo(w*.72f,y-h*.09f);lineTo(w,y-h*.03f) }}
        SiegeTileMaterial.WALNUT->List(12){i->ComposePath().apply {
            val y=h*(i+1)/13f;moveTo(0f,y);cubicTo(w*.25f,y-h*.06f,w*.45f,y+h*.06f,w*.64f,y);lineTo(w,y+h*.02f)
        }}
        SiegeTileMaterial.PORCELAIN->List(3){i->ComposePath().apply {val x=w*(i+1)*.19f;moveTo(x,0f);cubicTo(x+w*.1f,h*.2f,x+w*.17f,h*.3f,x+w*.12f,h*.64f)}}
        SiegeTileMaterial.LAPIS->List(4){i->ComposePath().apply {val y=h*(i+1)/5f;moveTo(0f,y);lineTo(w*.3f,y-h*.13f);lineTo(w*.57f,y+h*.10f);lineTo(w,y-h*.04f)}}
        SiegeTileMaterial.RIVER_STONE->emptyList()
    }
    val width=(size.minDimension*.006f).coerceAtLeast(.5f)
    onDrawBehind {
        lines.forEachIndexed { i,line->drawPath(line,if(i%2==0)Color.White.copy(alpha=.085f)else Color.Black.copy(alpha=.075f),style=Stroke(width)) }
        if(material==SiegeTileMaterial.RIVER_STONE)repeat(24){i->drawCircle(if(i%2==0)Color.White.copy(alpha=.1f)else Color.Black.copy(alpha=.09f),size.minDimension*.006f,Offset(w*(i*73%100)/100f,h*(i*37%100)/100f))}
    }
}

/** A solid projected from object space. Letter and value stay on its front plane. */
private class SiegeSolidPainter(word: String, value: String, face: Int, ink: Int, private val detail: Int, private val material:SiegeTileMaterial) {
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
    private val enamel = when(material) {
        SiegeTileMaterial.WALNUT -> gradient(mix(face,-1,.34f),mix(face,-1,.10f),face,mix(face,0xFF38221A.toInt(),.18f))
        SiegeTileMaterial.PORCELAIN -> gradient(mix(face,-1,.65f),mix(face,-1,.23f),face,mix(face,0xFF000000.toInt(),.10f))
        SiegeTileMaterial.LAPIS -> gradient(mix(face,-1,.55f),mix(face,-1,.12f),face,mix(face,0xFF172E54.toInt(),.15f))
        else -> gradient(mix(face, -1, .48f), mix(face, -1, .16f), face, mix(face, 0xFF000000.toInt(), .17f))
    }
    private val gloss = LinearGradient(0f, 8f, 120f, 335f,
        intArrayOf(0x75FFFFFF, 0x08FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
    private inline fun plane(canvas: NativeCanvas, depth: Float, draw: () -> Unit) {
        projection.plane(depth, target)
        if (!matrix.setPolyToPoly(source, 0, target, 0, 4)) return
        val token = canvas.save()
        try { canvas.concat(matrix); draw() } finally { canvas.restoreToCount(token) }
    }

    // All grain is recorded once in the cached Picture. No dynamic noise, bitmap
    // allocation or shader changes on the 225-cell board during ordinary frames.
    private fun texture(canvas:NativeCanvas) {
        val token=canvas.save()
        val bounds=Path().apply { addRoundRect(RectF(20f,18f,492f,491f),58f,58f,Path.Direction.CW) }
        canvas.clipPath(bounds)
        paint.shader=null;paint.strokeWidth=2f;paint.style=Paint.Style.STROKE
        when(material) {
            SiegeTileMaterial.MAPLE -> repeat(12) { i->
                val y=30f+i*42f
                paint.color=if(i%3==0)0x1C6E3D18 else 0x15FFFFFF
                val grain=Path().apply { moveTo(5f,y);cubicTo(128f,y-14f,164f,y+17f,252f,y-2f);cubicTo(348f,y-22f,402f,y+11f,510f,y) }
                canvas.drawPath(grain,paint)
            }
            SiegeTileMaterial.RIVER_STONE -> {
                paint.style=Paint.Style.FILL
                repeat(34){i->paint.color=if(i%2==0)0x14515C54 else 0x18FFFFFF
                    canvas.drawOval((i*73%492).toFloat(),(i*137%490).toFloat(),(i*73%492+5+i%4).toFloat(),(i*137%490+3+i%3).toFloat(),paint)}
            }
            SiegeTileMaterial.FROST -> repeat(7){i->
                paint.color=0x26FFFFFF;val x=i*93f-95f
                canvas.drawLine(x,0f,x+220f,512f,paint)
                paint.color=0x100E385C;canvas.drawLine(x+3f,0f,x+224f,512f,paint)
            }
            SiegeTileMaterial.WALNUT -> repeat(19){i->
                paint.color=if(i%3==0)0x25765130 else 0x16FFFFFF
                val y=18f+i*27f; val grain=Path().apply {moveTo(0f,y);cubicTo(110f,y-25f,220f,y+25f,330f,y-5f);lineTo(512f,y+7f)}
                canvas.drawPath(grain,paint)
            }
            SiegeTileMaterial.PORCELAIN -> {
                paint.color=0x38FFFFFF;paint.strokeWidth=4f
                canvas.drawArc(RectF(37f,30f,475f,450f),205f,85f,false,paint)
                paint.color=0x16FFFFFF;paint.strokeWidth=2f
                canvas.drawArc(RectF(48f,40f,464f,439f),210f,67f,false,paint)
            }
            SiegeTileMaterial.LAPIS -> {
                repeat(6){i->
                    paint.color=if(i%2==0)0x23E8D3A3 else 0x14FFFFFF
                    val y=65f+i*80f
                    val vein=Path().apply{moveTo(0f,y);lineTo(140f,y-58f);lineTo(300f,y+23f);lineTo(512f,y-12f)}
                    canvas.drawPath(vein,paint)
                }
                paint.style=Paint.Style.FILL
                repeat(21){i->paint.color=0x27F4D486;canvas.drawCircle((i*89%490+10).toFloat(),(i*137%490+10).toFloat(),(i%3+1).toFloat(),paint)}
            }
            SiegeTileMaterial.OBSIDIAN -> repeat(5){i->
                paint.color=if(i%2==0)0x25F5DAA0 else 0x13FFFFFF
                val y=80f+i*100f;val vein=Path().apply { moveTo(0f,y);lineTo(100f,y-39f);lineTo(185f,y+5f);lineTo(312f,y-60f);lineTo(512f,y-20f) }
                canvas.drawPath(vein,paint)
            }
        }
        paint.style=Paint.Style.FILL;paint.alpha=255
        canvas.restoreToCount(token)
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
            texture(canvas)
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
    private data class Key(val text: String, val value: String, val face: Int, val ink: Int, val detail: Int,val material:SiegeTileMaterial)
    private val cache = LruCache<Key, Picture>(96)
    var builds: Int = 0
        private set

    fun get(text: String, value: String, face: Int, ink: Int, detail: Int,material:SiegeTileMaterial=SiegeTileMaterial.MAPLE): Picture {
        val key = Key(text, value, face, ink, detail,material)
        cache.get(key)?.let { return it }
        val picture = Picture()
        val canvas = picture.beginRecording(512, 512)
        try { SiegeSolidPainter(text, value, face, ink, detail,material).draw(canvas, 512f) }
        finally { picture.endRecording() }
        builds++
        cache.put(key, picture)
        return picture
    }
}

/** Bounded raster cache for board/rack sprites. A Perspective Picture is still the source
 * of truth, but expensive path, shader and text playback happens only on cache miss.
 * 8 MiB includes both size tiers; eviction never recycles a bitmap still held by a draw. */
private object SiegeTileBitmaps {
    private data class Key(val text:String,val value:String,val face:Int,val ink:Int,val detail:Int,val material:SiegeTileMaterial,val side:Int)
    private val cache = object : LruCache<Key,android.graphics.Bitmap>(8*1024*1024) {
        override fun sizeOf(key:Key,value:android.graphics.Bitmap):Int = value.allocationByteCount
    }
    fun get(text:String,value:String,face:Int,ink:Int,detail:Int,material:SiegeTileMaterial,side:Int):android.graphics.Bitmap {
        val key=Key(text,value,face,ink,detail,material,side)
        cache.get(key)?.let { return it }
        val bitmap=android.graphics.Bitmap.createBitmap(side,side,android.graphics.Bitmap.Config.ARGB_8888)
        val canvas=NativeCanvas(bitmap)
        canvas.drawPicture(SiegeTilePictures.get(text,value,face,ink,detail,material),RectF(0f,0f,side.toFloat(),side.toFloat()))
        cache.put(key,bitmap)
        return bitmap
    }
}

/** Cached sprites keep the bevel, material, glyph and territory colours intact while moving. */
@Composable internal fun SiegeSolidTile(text: String, value: String, face: Color, ink: Color,
    modifier: Modifier, description: String, used: Boolean = false,material:SiegeTileMaterial=selectedSiegeMaterial(WordSiegeBoardSkins.active, SonHarfCosmetics.tileSkinId),neutralCollectionFace:Boolean=false) {
    val style=collectionTilePalette(material,face,ink,neutralCollectionFace)
    val accessible = if (description.isBlank()) modifier else modifier.semantics { contentDescription = description }
    Canvas(accessible.drawWithCache {
        val side=size.minDimension
        val detail=if(side>=90f) 6 else 2
        val texture=if(side>=2f && side<=320f) SiegeTileBitmaps.get(text,value,style.face.toArgb(),style.ink.toArgb(),detail,material,
            if(side>=90f) 256 else 128) else null
        val target=RectF(0f,0f,size.width,size.height)
        val paint=Paint(Paint.FILTER_BITMAP_FLAG).apply{alpha=if(used)75 else 255}
        onDrawBehind {
            val canvas=drawContext.canvas.nativeCanvas
            if(side>=2f) {
                if(texture!=null)canvas.drawBitmap(texture,null,target,paint)
                else {
                    // Large store previews remain resolution independent.
                    val token=canvas.save()
                    try {
                        if(used)canvas.saveLayerAlpha(0f,0f,size.width,size.height,75)
                        canvas.drawPicture(SiegeTilePictures.get(text,value,style.face.toArgb(),style.ink.toArgb(),detail,material),target)
                    }finally{canvas.restoreToCount(token)}
                }
            }
        }
    }) { }
}
