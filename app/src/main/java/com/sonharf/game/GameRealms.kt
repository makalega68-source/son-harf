package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Each setting uses its own wide artwork. The left shade follows text height. */
@Composable
internal fun RealmBanner(siege: Boolean, title: String, detail: String, compact: Boolean = false) {
    val atlas = rememberArtPainter(if(siege) R.drawable.hall_keep else R.drawable.hall_press, ArtCache.HERO_MAX_WIDTH_PX)
    val shade = if (siege) Color(0xFF092734) else Color(0xFF042F30)
    val trim = if (siege) Color(0xFF99CCFF) else Color(0xFF7BF2BF)
    val shape = RoundedCornerShape(if (compact) 17.dp else 21.dp)
    val gold = Color(0xFFFFDA8C)
    Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 83.dp else 119.dp)
        .clip(shape).background(shade)
        .border(1.dp, Brush.linearGradient(listOf(gold, trim.copy(.28f), trim.copy(.85f))), shape),
        contentAlignment = Alignment.CenterStart) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val edge = maxOf(w*.84f, h*1.79f)
            clipRect {
                translate(w - edge, (h - edge / 1.79f)*.5f) {
                    with(atlas) { draw(size = Size(edge, edge / 1.79f)) }
                }
                val seam = if (compact) .44f else .35f
                drawRect(Brush.horizontalGradient(0f to shade, seam to shade,
                    (seam + .11f) to shade.copy(.56f), maxOf(.73f, seam + .22f) to Color.Transparent))
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(.06f),Color.Transparent,
                    Color.Black.copy(.22f))))
            }
        }
        Column(Modifier.fillMaxWidth(if (compact) .69f else .57f)
            .padding(start=if (compact) 14.dp else 16.dp, end=4.dp, top=9.dp, bottom=9.dp),
            verticalArrangement=Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) {
            Text(title, color=Color.White, fontSize=if (compact) 17.sp else 21.sp,
                lineHeight=if (compact) 20.sp else 23.sp, fontWeight=FontWeight.Black)
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(17.dp), tint=gold)
                    Spacer(Modifier.width(3.dp))
                    Text(detail, color=gold, fontSize=12.sp, lineHeight=15.sp, fontWeight=FontWeight.Bold,
                        maxLines=2, overflow=TextOverflow.Ellipsis)
                }
            } else Text(detail, color=trim, fontSize=13.sp, lineHeight=17.sp, fontWeight=FontWeight.Medium)
        }
    }
}

/** Only a freshly placed stone gets a layer. The 225 empty targets remain stationary. */
@Composable
internal fun Modifier.siegeLanding(pending: Boolean, letter: String?): Modifier {
    if (!pending || letter.isNullOrEmpty()) return this
    val drop = remember(letter) { Animatable(0f) }
    LaunchedEffect(drop) { drop.animateTo(1f, spring(dampingRatio = .82f, stiffness = 650f)) }
    return graphicsLayer {
        val lift = 1f - drop.value
        scaleX = 1f + .08f * lift
        scaleY = scaleX
        translationY = -size.height * .18f * lift
        rotationX = -12f * lift
        rotationZ = -3f * lift
        cameraDistance = 15f * density
    }
}

internal fun Modifier.siegeEnamel(used: Boolean) = drawWithCache {
    val top = Brush.verticalGradient(listOf(Color.White.copy(.48f),Color.White.copy(.04f),Color.Transparent,
        Color.Black.copy(.085f)))
    val edge = Brush.horizontalGradient(listOf(Color(0xFF895015),Color(0xFFD8A350),Color(0xFF95591A)))
    val d = 3.6.dp.toPx()
    onDrawWithContent {
        if (!used) {
            drawRect(top)
            drawRect(edge, Offset(0f, size.height-d), Size(size.width,d))
            drawLine(Color.White.copy(.78f), Offset(0f,size.height-d), Offset(size.width,size.height-d), .75.dp.toPx())
        }
        drawContent()
    }
}
