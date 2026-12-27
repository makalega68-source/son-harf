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

/** An inset socket, with an upper wall, a lowered floor and a polished lower bevel. */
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
    val rim = size.minDimension * .035f
    val corner = size.minDimension * .13f
    val floor = Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(color, Color.Black, .06f),
        color.copy(alpha = .96f), androidx.compose.ui.graphics.lerp(color, Color.White, .22f).copy(alpha = .80f)))
    val wall = Brush.verticalGradient(listOf(Color(0xFFADB6B5), Color(0xFFDCE1DD)))
    onDrawBehind {
        drawRoundRect(wall, cornerRadius = CornerRadius(corner))
        drawRoundRect(floor, Offset(rim, rim * 1.9f), Size(size.width - rim * 2, size.height - rim * 2.6f),
            CornerRadius(corner * .75f))
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(.035f), Color.Transparent)),
            Offset(rim, rim * 1.9f), Size(size.width - rim * 2, size.height * .27f), CornerRadius(corner * .75f))
        drawLine(Color.White.copy(.35f), Offset(corner, size.height - rim * .6f),
            Offset(size.width - corner, size.height - rim * .6f), maxOf(.6f, rim * .5f))
    }
}
