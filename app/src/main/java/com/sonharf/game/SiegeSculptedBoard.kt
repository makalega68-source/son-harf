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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlin.math.sin

internal val LocalSiegeBoardLight = staticCompositionLocalOf<State<Float>?> { null }

/** One light for the complete board; never an animator for each of its 225 cells. */
@Composable internal fun rememberSiegeBoardLight(skin: WordSiegeBoardSkin?): State<Float> {
    val context = LocalContext.current
    val foreground = rememberAppForeground()
    val time = remember { mutableFloatStateOf(0f) }
    val permitted = remember(context, foreground) {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        manager?.isLowRamDevice != true && ValueAnimator.areAnimatorsEnabled() &&
            !(BuildConfig.DEBUG && !TickerMotion.enabled)
    }
    LaunchedEffect(foreground, skin, permitted) {
        if (!foreground || !permitted || skin != WordSiegeBoardSkin.STONE_KEEP) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        while (true) {
            time.floatValue = (SystemClock.elapsedRealtime() - start) / 1000f
            delay(50) // 20 Hz is ample for slow reflections; gameplay has its own clock.
        }
    }
    return time
}

/** Lacquered upper deck above a thick, shaded chassis; same extent and grid origin as before. */
internal fun DrawScope.drawSiegeSculptedFrame(skin: WordSiegeBoardSkin) {
    val e = skin.extent(size.width)
    val band = e.left
    val origin = Offset(-e.left, -e.top)
    val slab = Size(e.width, e.height)
    val radius = CornerRadius(band * .55f)
    val depth = band * .34f
    for (layer in 6 downTo 1) {
        val grow = band * .035f * layer
        drawRoundRect(Color.Black.copy(.07f), origin + Offset(-grow, grow * 1.6f),
            Size(slab.width + grow * 2, slab.height + grow * 1.2f), CornerRadius(radius.x + grow))
    }
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1D5357), Color(0xFF041016))),
        origin, slab, radius)
    // Three distinct front-edge layers show the slab's physical thickness.
    for (step in 0..2) {
        val y = origin.y + slab.height - depth + depth * step / 3f
        drawLine(if (step == 1) Color(0xFF43777A) else Color(0xFF071A23),
            Offset(origin.x + radius.x, y), Offset(origin.x + slab.width - radius.x, y),
            maxOf(1f, band * .035f))
    }
    val deck = Size(slab.width, slab.height - depth)
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFF579A8D), Color(0xFF205D5D),
        Color(0xFF10363F), Color(0xFF24575D)), origin, origin + Offset(deck.width, deck.height)),
        origin, deck, radius)
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFFF0B4), Color(0xFFBA8531),
        Color(0xFF604817), Color(0xFFFFDF8A)), origin, origin + Offset(deck.width, deck.height)),
        origin + Offset(band * .06f, band * .06f),
        Size(deck.width - band * .12f, deck.height - band * .12f), radius,
        style = Stroke(maxOf(1.8f, band * .095f)))
    val inset = band * .36f
    drawRoundRect(Color(0xFFD8B86E), origin + Offset(inset, inset),
        Size(deck.width - inset * 2, deck.height - inset * 2), CornerRadius(band * .25f),
        style = Stroke(maxOf(1f, band * .035f)))
    // Recessed playing well: upper wall casts a deeper shadow than the lower lip.
    val lip = band * .16f
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFF778A82), Color(0xFF8E9F96),
        Color(0xFFC4CEC5))), Offset(-lip, -lip),
        Size(size.width + lip * 2, size.height + lip * 2), CornerRadius(lip))
    drawRect(Brush.radialGradient(listOf(Color(0xFFADB9B1), Color(0xFF95A39A)),
        center = Offset(size.width * .36f, size.height * .22f), radius = size.width * .95f))
    val fall = band * .28f
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(.12f), Color.Transparent), 0f, fall),
        size = Size(size.width, fall))
    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(.08f), Color.Transparent), 0f, fall),
        size = Size(fall, size.height))
    for (corner in listOf(Offset(origin.x + inset, origin.y + inset),
        Offset(origin.x + slab.width - inset, origin.y + inset),
        Offset(origin.x + inset, origin.y + deck.height - inset),
        Offset(origin.x + slab.width - inset, origin.y + deck.height - inset))) {
        val r = band * .13f
        drawCircle(Color.Black.copy(.6f), r * 1.2f, corner + Offset(r * .15f, r * .35f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFDD), Color(0xFFE5BC61),
            Color(0xFF765021)), center = corner - Offset(r * .25f, r * .3f), radius = r * 1.25f), r, corner)
    }
}

/** An inset socket, with an upper wall, a lowered floor and a polished lower bevel. */
internal fun Modifier.siegeSculptedSocket(bonus: String?): Modifier = drawWithCache {
    val color = when (bonus) {
        "2H" -> Color(0xFFAAE3DF)
        "3H" -> Color(0xFF69C2CD)
        "2K" -> Color(0xFFFFDB91)
        "3K" -> Color(0xFFFFBD5F)
        WordSiegeBoardSpec.CenterBonus -> Color(0xFFF5DA7B)
        WordSiegeBoardSpec.StarBonus -> Color(0xFFFFE5A3)
        else -> Color(0xFFD5E1DB)
    }
    val rim = size.minDimension * .06f
    val corner = size.minDimension * .13f
    val floor = Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(color, Color.Black, .18f),
        color, androidx.compose.ui.graphics.lerp(color, Color.White, .22f)))
    val wall = Brush.verticalGradient(listOf(Color(0xFF7A8B84), Color(0xFFB0BDB5)))
    onDrawBehind {
        drawRoundRect(wall, cornerRadius = CornerRadius(corner))
        drawRoundRect(floor, Offset(rim, rim * 1.9f), Size(size.width - rim * 2, size.height - rim * 2.6f),
            CornerRadius(corner * .75f))
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(.09f), Color.Transparent)),
            Offset(rim, rim * 1.9f), Size(size.width - rim * 2, size.height * .27f), CornerRadius(corner * .75f))
        drawLine(Color.White.copy(.35f), Offset(corner, size.height - rim * .6f),
            Offset(size.width - corner, size.height - rim * .6f), maxOf(.6f, rim * .5f))
    }
}

/** One broad, quiet studio reflection above the board's cached cell layers. */
internal fun Modifier.siegeBoardReflection(light: State<Float>?, active: Boolean): Modifier =
    if (!active || light == null) this else drawWithContent {
        drawContent()
        val t = light.value
        val x = size.width * (.5f + .42f * sin(t * .16f))
        val y = size.height * (.38f + .30f * sin(t * .113f + 1.1f))
        val e = WordSiegeBoardSkin.STONE_KEEP.extent(size.width)
        drawRect(Brush.radialGradient(listOf(Color(0xFFFFF5CF).copy(.09f), Color.Transparent),
            Offset(x, y), size.width * .52f), Offset(-e.left, -e.top), Size(e.width, e.height))
    }
