package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Fixed lighting and fine concentric grooves behind the play field. Cached per size / theme. */
internal fun Modifier.duelStage(light: Color, base: Color, rim: Color, inset: Boolean = true) = drawWithCache {
    val w = size.width
    val h = size.height
    val r = (minOf(w, h) * .2f).coerceAtMost(25.dp.toPx())
    val centre = Offset(w * .5f, h * .60f)
    val field = Brush.radialGradient(
        listOf(lerp(light, Color.White, .09f), light, base, lerp(base, Color.Black, .18f)),
        center = Offset(w * .46f, h * .39f), radius = maxOf(1f, maxOf(w, h) * .74f))
    val rimLight = Brush.linearGradient(listOf(rim, rim.copy(alpha = .25f), rim.copy(alpha = .7f)))
    val thin = Stroke(.85.dp.toPx())
    val etching = Stroke(.65.dp.toPx())
    val bevel = Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.Transparent,
        Color.Transparent, Color.Black.copy(alpha = .12f)))
    val lines = Path().apply {
        for (i in -6..6) {
            moveTo(centre.x + w * i * .055f, h * .69f)
            lineTo(centre.x + w * i * .164f, h)
        }
    }
    onDrawBehind {
        drawRect(field)
        drawPath(lines, rim.copy(alpha = .075f), style = etching)
        for (i in 0..3) {
            val radius = w * (.21f + i * .125f)
            drawOval(rim.copy(alpha = .12f - i * .016f),
                Offset(centre.x - radius, centre.y + h * .08f - radius * .34f),
                Size(radius * 2f, radius * .68f), style = etching)
        }
        drawRect(bevel)
        if (inset && w > 20.dp.toPx() && h > 20.dp.toPx()) {
            val d = 4.dp.toPx()
            drawRoundRect(rimLight, Offset(d,d), Size(w - 2*d,h - 2*d),
                CornerRadius((r - d).coerceAtLeast(0f)), style = thin)
            for (x in listOf(w * .12f, w * .88f)) {
                drawLine(rimLight, Offset(x - 10.dp.toPx(), d), Offset(x + 10.dp.toPx(), d), 2.dp.toPx())
            }
        }
    }
}

/** A chamfer, highlight and lower edge that do not resize their child or its hit area. */
internal fun Modifier.duelRelief(tint: Color, radius: Dp, depth: Dp = 3.dp) = drawWithCache {
    val cr = CornerRadius(radius.toPx())
    val lip = depth.toPx().coerceAtMost(size.height * .22f)
    val light = Brush.verticalGradient(listOf(Color.White.copy(alpha = .18f),
        Color.White.copy(alpha = .025f), Color.Transparent, Color.Black.copy(alpha = .10f)))
    val metal = Brush.linearGradient(listOf(Color.White.copy(alpha = .60f),
        tint.copy(alpha = .14f), Color.White.copy(alpha = .28f)))
    val hairline = Stroke(1.dp.toPx())
    onDrawBehind {
        drawRoundRect(Color.Black.copy(alpha = .25f), cornerRadius = cr)
        val top = Size(size.width, size.height - lip)
        drawRoundRect(tint, size = top, cornerRadius = cr)
        drawRoundRect(light, size = top, cornerRadius = cr)
        drawRoundRect(metal, size = top, cornerRadius = cr, style = hairline)
    }
}

@Composable
internal fun DuelAction(
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier,
    enabled: Boolean = true,
    edge: Color = lerp(color, Color.Black, .45f),
    label: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 1f else 0f,
        if (pressed) tween(55) else spring(dampingRatio = .72f, stiffness = 590f), label = "button depth")
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.clip(shape).clickable(interactionSource = source, indication = null,
        enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
        .duelRelief(edge, 18.dp, 0.dp)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationY = press.value * 3.5.dp.toPx()
            rotationX = press.value * 3f
            cameraDistance = 14f * density
            alpha = if (enabled) 1f else .66f
        }.padding(bottom = 4.dp).clip(shape).duelRelief(color, 18.dp, 1.dp),
            contentAlignment = Alignment.Center, content = content)
    }
}

/** The medallions are lit, transparent renders of the same crown and two enamel letter blocks. */
@Composable
internal fun DuelCrest(versus: Boolean, modifier: Modifier, description: String? = null) {
    val arrival = remember(versus) { Animatable(0f) }
    LaunchedEffect(versus) { arrival.animateTo(1f, spring(dampingRatio = .72f, stiffness = 210f)) }
    Image(painterResource(if (versus) R.drawable.duel_vs_crest else R.drawable.duel_sh_crest),
        contentDescription = description, modifier = modifier.graphicsLayer {
            val t = arrival.value
            translationY = (1f - t) * -13.dp.toPx()
            cameraDistance = 14f * density
            rotationX = (1f - t) * -28f
            scaleX = .81f + .19f * t
            scaleY = scaleX
        })
}

/** A short, ballistic spray outside the target glyph. A new match and resumed turns start still. */
@Composable
internal fun DuelSparks(event: Long?, accent: Color, modifier: Modifier, landing: Boolean = false) {
    val time = remember { Animatable(1f) }
    var last by remember { mutableStateOf(event) }
    LaunchedEffect(event) {
        if (event != null && event != last) {
            last = event
            time.snapTo(1f)
            if (landing) kotlinx.coroutines.delay(250L)
            time.snapTo(0f)
            time.animateTo(1f, tween(620, easing = androidx.compose.animation.core.LinearEasing))
        } else time.snapTo(1f)
    }
    Canvas(modifier) {
        val t = time.value
        if (t >= 1f) return@Canvas
        val s = size.minDimension
        for (i in 0..11) {
            val a = (i * PI / 6.0 + .22).toFloat()
            val dist = s * (.41f + (.31f + .065f * (i % 3)) * t)
            val pos = center + Offset(cos(a) * dist, sin(a) * dist - s * .17f * t + s * .33f * t * t)
            val d = s * (.027f - .018f * t)
            val c = if (i % 3 == 0) Color(0xFFFFE693) else accent
            drawLine(c.copy(alpha = (1f - t) * .9f), pos - Offset(0f,d), pos + Offset(0f,d), d * .6f)
            drawLine(c.copy(alpha = 1f - t), pos - Offset(d,0f), pos + Offset(d,0f), d * .55f)
        }
    }
}

@Composable
internal fun Modifier.duelEntrance(): Modifier {
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, spring(dampingRatio = .82f, stiffness = 240f)) }
    return graphicsLayer {
        val distance = 1f - arrival.value
        rotationX = -18f * distance
        translationY = distance * 16.dp.toPx()
        cameraDistance = 16f * density
    }
}
