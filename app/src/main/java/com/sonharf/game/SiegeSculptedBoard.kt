package com.sonharf.game

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonharf.game.data.WordSiegeCellDto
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

private fun siegeSocketColor(bonus:String?):Color = when (bonus) {
        "2H" -> Color(0xFFAAE3DF)
        "3H" -> Color(0xFF69C2CD)
        "2K" -> Color(0xFFFFDB91)
        "3K" -> Color(0xFFFFBD5F)
        WordSiegeBoardSpec.CenterBonus -> Color(0xFFF5DA7B)
        WordSiegeBoardSpec.StarBonus -> Color(0xFFFFE5A3)
        else -> Color(0xFFF0F1EE)
    }

/** An inset socket for standalone previews and the fallback renderer. */
internal fun Modifier.siegeSculptedSocket(bonus: String?): Modifier = drawWithCache {
    val texture = SiegeSocketBitmaps.get(siegeSocketColor(bonus))
    val target = android.graphics.RectF(0f,0f,size.width,size.height)
    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    onDrawBehind { drawContext.canvas.nativeCanvas.drawBitmap(texture,null,target,paint) }
}

/** Immutable visual palette for the unskinned walnut/dark/petrol material.
 * The actual theme colors are captured outside the drawing callback. */
internal data class SiegeMaterialFieldPalette(
    val colors: Map<String?,Color>, val edge: Color, val bonusEdge: Color, val sealEdge: Color,
)
internal fun currentSiegeMaterialFieldPalette():SiegeMaterialFieldPalette = SiegeMaterialFieldPalette(
    mapOf(null to WordSiegeWalnutIvory.empty,"2H" to WordSiegeWalnutIvory.bonus2H,
        "3H" to WordSiegeWalnutIvory.bonus3H,"2K" to WordSiegeWalnutIvory.bonus2K,
        "3K" to WordSiegeWalnutIvory.bonus3K,WordSiegeBoardSpec.CenterBonus to WordSiegeWalnutIvory.bonus4K,
        WordSiegeBoardSpec.StarBonus to WordSiegeWalnutIvory.bonusStar),
    WordSiegeWalnutIvory.emptyEdge,WordSiegeWalnutIvory.bonusBorder,WordSiegeWalnutIvory.selection)

internal fun hasCachedSiegeField(skin:WordSiegeBoardSkin?):Boolean =
    skin==WordSiegeBoardSkin.STONE_KEEP || (skin==null && WordSiegeWalnutIvory.enabled)

private fun drawSiegeMaterialSocket(canvas:android.graphics.Canvas,bounds:android.graphics.RectF,
    paint:android.graphics.Paint, palette:SiegeMaterialFieldPalette, bonus:String?) {
    val color=palette.colors[bonus] ?:palette.colors.getValue(null)
    val corner=bounds.width()*.13f
    paint.isAntiAlias=true
    paint.style=android.graphics.Paint.Style.FILL
    paint.shader=android.graphics.LinearGradient(bounds.left,bounds.top,bounds.right,bounds.bottom,
        intArrayOf(androidx.compose.ui.graphics.lerp(color,Color.Black,.12f).toArgb(),color.toArgb(),
            androidx.compose.ui.graphics.lerp(color,Color.White,.035f).toArgb()),null,android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRoundRect(bounds,corner,corner,paint)
    paint.shader=null
    paint.style=android.graphics.Paint.Style.STROKE
    paint.strokeWidth=maxOf(.65f,bounds.width()*.018f)
    paint.color=(when(bonus){
        WordSiegeBoardSpec.CenterBonus,WordSiegeBoardSpec.StarBonus->palette.sealEdge
        null->palette.edge
        else->palette.bonusEdge
    }).toArgb()
    val inset=paint.strokeWidth*.5f
    val inner=android.graphics.RectF(bounds.left+inset,bounds.top+inset,bounds.right-inset,bounds.bottom-inset)
    canvas.drawRoundRect(inner,corner,corner,paint)
    paint.style=android.graphics.Paint.Style.FILL
}

/** Only the actual recessed sockets invalidate the raster; ownership/score updates do not. */
internal data class SiegeSocketTile(val occupied:Boolean,val bonus:String?)
internal fun siegeSocketLayout(board:List<WordSiegeCellDto>):List<SiegeSocketTile> =
    List(WordSiegeBoardSpec.CellCount) { index ->
        val cell=board.getOrElse(index){WordSiegeCellDto(bonus=WordSiegeBoardSpec.bonusAt(index))}
        val occupied=cell.letter!=null
        SiegeSocketTile(occupied,cell.bonus.takeUnless { occupied || cell.bonusUsed })
    }

/** One raster of the committed empty field, instead of a separate clip, gradient and draw call
 * for every square. Text, taps, drag targets, pending stones and highlights remain live. */
internal fun Modifier.siegeSocketGrid(sockets: List<SiegeSocketTile>, lowMemory:Boolean, palette:SiegeMaterialFieldPalette?=null): Modifier = drawWithCache {
    val count=WordSiegeBoardSpec.Size
    // Limit the static RGBA field to ~8 MiB (low-memory devices ~3.5 MiB).
    val cellSide=minOf(if(lowMemory)64 else 96,(size.minDimension/count).toInt().coerceAtLeast(1))
    val side=cellSide*count
    val field=android.graphics.Bitmap.createBitmap(side,side,android.graphics.Bitmap.Config.ARGB_8888)
    val canvas=android.graphics.Canvas(field)
    val paint=android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)
    val bounds=android.graphics.RectF()
    val inset=cellSide*(1.25f/52f)
    repeat(count){row->repeat(count){column->
        val index=WordSiegeBoardSpec.index(row,column)
        val socket=sockets[index]
        if(!socket.occupied) {
            val bonus=socket.bonus
            val left=column*cellSide+inset;val top=row*cellSide+inset
            bounds.set(left,top,(column+1)*cellSide-inset,(row+1)*cellSide-inset)
            if(palette==null) {
                val texture=SiegeSocketBitmaps.get(siegeSocketColor(bonus))
                canvas.drawBitmap(texture,null,bounds,paint)
            } else drawSiegeMaterialSocket(canvas,bounds,paint,palette,bonus)
        }
    }}
    val target=android.graphics.RectF(0f,0f,size.width,size.height)
    val fieldPaint=android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    onDrawBehind { drawContext.canvas.nativeCanvas.drawBitmap(field,null,target,fieldPaint) }
}

@Composable internal fun rememberSiegeSocketGrid(board:List<WordSiegeCellDto>,skin:WordSiegeBoardSkin?):Modifier {
    val context=LocalContext.current
    val cached=hasCachedSiegeField(skin)
    val palette=if(cached && skin==null)currentSiegeMaterialFieldPalette()else null
    val sockets=remember(board,cached){if(cached) siegeSocketLayout(board) else emptyList()}
    return remember(context,sockets,skin,cached,palette) {
        if(!cached) Modifier else {
            val memory=context.getSystemService(ActivityManager::class.java)
            Modifier.siegeSocketGrid(sockets, memory==null || memory.isLowRamDevice || memory.memoryClass<192,palette)
        }
    }
}

/** A lightweight hit target over the cached field. No nested Surface, clip or material shader. */
@Composable internal fun SiegeFlatSocketHitTarget(
    size:Dp, bonus:String?, overview:Boolean, bonusInk:Color, canPlace:Boolean,
    onClick:()->Unit, modifier:Modifier=Modifier, dropTarget:Boolean=false,
    hintGlow:(()->Float)?=null, lastMoveHighlight:()->Float={0f}, glowColor:Color=Color(0xFFE0A82E),
) {
    val interaction=remember{MutableInteractionSource()}
    Box(modifier.size(size).combinedClickable(interactionSource=interaction,indication=null,
        onClick={dispatchWordSiegeBoardTap(WordSiegeBoardTapAction.PLACE,canPlace,onClick,{})})
        .padding(1.25.dp).drawBehind {
            val hint=hintGlow?.invoke()?:0f
            val glow=lastMoveHighlight()
            val radius=CornerRadius(8.dp.toPx())
            if(hint>0f)drawRoundRect(Color(0xFFFFD54F).copy(alpha=.55f*hint),cornerRadius=radius)
            val outline=when{
                dropTarget->Color(0xFF2FB36A)
                hint>0f->Color(0xFFFFE082)
                glow>0f->glowColor.copy(alpha=.6f+.4f*glow)
                else->null
            }
            if(outline!=null)drawRoundRect(outline,cornerRadius=radius,style=Stroke((if(dropTarget)3.dp else 2.2.dp).toPx()))
        },contentAlignment=Alignment.Center){
        if(bonus!=null)WordSiegeBonusMark(bonus,WordSiegeBoardSpec.displayBonusLabel(bonus,!SonHarfUiState.isEnglish),
            overview,bonusInk,WordSiegeBoardAccessibility.BoardBonus)
    }
}
