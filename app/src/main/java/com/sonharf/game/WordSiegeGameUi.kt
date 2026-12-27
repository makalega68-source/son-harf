package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Match-only presentation. Never changes the selected cosmetic theme or game state; with the
 * Black Theme the whole siege screen (page, cards, buttons, bars) turns graphite to match its board.
 */
internal object WordSiegeGameUi {
    val Background: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.Background else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF101419) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEFE3CC) else Color(0xFFF1EADF)
    val Surface: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.Surface else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1C222A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFCF5)
    val SurfaceSoft: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.SurfaceSecondary else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF232A33) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF3E8D2) else Color(0xFFF4ECDE)
    val Text: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.TextPrimary else if (SonHarfCosmetics.darkArenaTheme) Color(0xFFEEF2F6) else if (SonHarfCosmetics.walnutTheme) Color(0xFF3A2417) else Color(0xFF263A38)
    val Muted: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.TextSecondary else if (SonHarfCosmetics.darkArenaTheme) Color(0xFFA3AFBD) else if (SonHarfCosmetics.walnutTheme) Color(0xFF7A6650) else Color(0xFF72756A)
    val Border: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.Border else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF313A46) else if (SonHarfCosmetics.walnutTheme) Color(0xFFCDB58E) else Color(0xFFD4BD93)
    val Blue = Color(0xFF3E9F4D)
    val Red = Color(0xFFD0514A)
    val Gold = Color(0xFFE0A82E)
    val Navy: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.TextPrimary else if (SonHarfCosmetics.darkArenaTheme) Color(0xFFB8C9DE) else if (SonHarfCosmetics.walnutTheme) Color(0xFF4A2E1C) else Color(0xFF173F43)
    val NavySoft: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.TextSecondary else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF8FA3BD) else if (SonHarfCosmetics.walnutTheme) Color(0xFF6B4630) else Color(0xFF3B6060)
    val PremiumSurface: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.SurfaceElevated else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A3020) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5E3BD) else Color(0xFFF7E8C6)
    val PremiumBorder = Color(0xFFE0A82E)
    val DisabledBackground: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.DisabledBackground else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF262C35) else if (SonHarfCosmetics.walnutTheme) Color(0xFFE6D9C1) else Color(0xFFE8E1D4)
    val DisabledContent: Color get() = if (SonHarfTheme.archived != null || SonHarfCosmetics.petrolMenus) SonHarfTheme.DisabledContent else if (SonHarfCosmetics.darkArenaTheme) Color(0xFF6B7684) else if (SonHarfCosmetics.walnutTheme) Color(0xFFA89378) else Color(0xFFA5A191)
}

@Composable
internal fun WordSiegeGameTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = WordSiegeGameUi.Blue, onPrimary = Color(0xFFFFFFFF),
            secondary = WordSiegeGameUi.Gold, onSecondary = Color(0xFF243142),
            background = WordSiegeGameUi.Background, onBackground = WordSiegeGameUi.Text,
            surface = WordSiegeGameUi.Surface, onSurface = WordSiegeGameUi.Text,
            surfaceVariant = WordSiegeGameUi.SurfaceSoft, onSurfaceVariant = WordSiegeGameUi.Muted,
            outline = WordSiegeGameUi.Border, error = WordSiegeGameUi.Red,
        ),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

@Composable
internal fun WordSiegeScoreCard(
    name: String,
    score: Int,
    wordPoints: Int,
    territoryPoints: Int,
    area: Int,
    accent: Color,
    active: Boolean,
    leading: Boolean,
    avatarPath: String?,
    gender: String?,
    avatarVisible: Boolean,
    isBot: Boolean,
    modifier: Modifier = Modifier,
    scoreArrivalTick: Int = 0,
    scoreLossTick: Int = 0,
    onScoreCenterChanged: (Offset) -> Unit = {},
    frameId: String? = null,
    rating: Int? = null,
    isPro: Boolean = false,
    nameStyleId: String? = null,
    userId: String? = null,
) {
    val scoreScale = remember { Animatable(1f) }
    val scoreGlow = remember { Animatable(0f) }
    val lossScale = remember { Animatable(1f) }
    val lossGlow = remember { Animatable(0f) }

    LaunchedEffect(scoreArrivalTick) {
        if (scoreArrivalTick <= 0) return@LaunchedEffect
        scoreScale.snapTo(1f)
        scoreGlow.snapTo(0f)
        coroutineScope {
            launch {
                scoreScale.animateTo(1.14f, tween(90))
                scoreScale.animateTo(1f, tween(170))
            }
            launch {
                scoreGlow.animateTo(1f, tween(70))
                scoreGlow.animateTo(0f, tween(260))
            }
        }
    }
    LaunchedEffect(scoreLossTick) {
        if (scoreLossTick <= 0) return@LaunchedEffect
        lossScale.snapTo(1f)
        lossGlow.snapTo(0f)
        coroutineScope {
            launch {
                lossScale.animateTo(.91f, tween(70))
                lossScale.animateTo(1f, tween(130))
            }
            launch {
                lossGlow.animateTo(1f, tween(55))
                lossGlow.animateTo(0f, tween(210))
            }
        }
    }
    val turnSweep = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active) { turnSweep.snapTo(0f); turnSweep.animateTo(1f, tween(850)) }
    }
    val control = (area.coerceIn(0, WordSiegeBoardSpec.CellCount) * 100) / WordSiegeBoardSpec.CellCount
    // Premium player card: a large framed portrait, the name in its signature style, a status pill,
    // and three equal score columns (total, word, territory) that never cut their labels short.
    Surface(
        modifier = modifier.height(WORD_SIEGE_PLAYER_CARD_HEIGHT),
        color = WordSiegeGameUi.Surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(if (active) 2.dp else 1.dp,
            if (active) Brush.linearGradient(listOf(WordSiegeGameUi.Gold, accent, WordSiegeGameUi.Gold))
            else Brush.linearGradient(listOf(WordSiegeGameUi.Gold.copy(alpha = .45f), WordSiegeGameUi.Gold.copy(alpha = .18f)))),
        shadowElevation = if (active) 8.dp else 3.dp,
    ) {
        Column(Modifier.background(Brush.verticalGradient(listOf(
            accent.copy(alpha = if (active) .18f else .07f), WordSiegeGameUi.Surface,
            WordSiegeGameUi.Gold.copy(alpha = .08f))))
            .padding(horizontal = 8.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(WORD_SIEGE_PLAYER_AVATAR), contentAlignment = Alignment.Center) {
                    if (leading) WordSiegeLeaderHalo(Modifier.matchParentSize())
                    ProfilePhotoAvatarWithGender(avatarPath = avatarPath, gender = gender, name = name,
                        size = WORD_SIEGE_PLAYER_AVATAR, accent = accent, visible = avatarVisible, frameId = frameId)
                    if (leading) WordSiegeLeaderBadge(Modifier.align(Alignment.TopCenter).offset(y = (-7).dp))
                }
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    // An equipped signature changes the typeface; the board's text colour keeps contrast.
                    Text(name, color = WordSiegeGameUi.Text, fontSize = 15.sp, lineHeight = 17.sp,
                        style = premiumNameStyle(nameStyleId),
                        fontWeight = if (nameStyleId == null) FontWeight.Black else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AdminBadge(userId, 13.dp)
                        if (isPro) Text("PRO", color = WordSiegeGameUi.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text(if (rating != null) "${ratingLeagueProgress(rating).leagueName} · $rating" else if (isBot) sh("Kuşatma • AI", "Siege • AI") else sh("Kuşatma", "Siege"),
                            modifier = Modifier.weight(1f), color = WordSiegeGameUi.Muted, fontSize = 10.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // Status pill: whose move it is, or who leads.
                    Row(
                        Modifier
                            .background(if (active) accent else WordSiegeGameUi.SurfaceSoft, RoundedCornerShape(99.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.size(5.dp).background(if (active) Color.White else if (leading) WordSiegeGameUi.Gold else WordSiegeGameUi.Muted.copy(alpha = .5f), CircleShape))
                        Text(if (active) sh("HAMLE SIRASI", "ON THE MOVE") else if (leading) sh("LİDER", "LEADING") else sh("HAZIR", "READY"),
                            color = if (active) Color.White else if (leading) WordSiegeGameUi.Gold else WordSiegeGameUi.Muted,
                            fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val totalDescription = sh("Toplam $score", "Total $score")
                Box(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val combinedScale = scoreScale.value * lossScale.value
                            scaleX = combinedScale
                            scaleY = combinedScale
                        }
                        .drawBehind {
                            if (scoreGlow.value > 0f) {
                                drawCircle(
                                    color = accent.copy(alpha = .55f * scoreGlow.value),
                                    radius = size.maxDimension * (.58f + .10f * scoreGlow.value),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                            if (lossGlow.value > 0f) {
                                drawCircle(
                                    color = Color(0xFFB94B4B).copy(alpha = .62f * lossGlow.value),
                                    radius = size.maxDimension * (.58f + .08f * lossGlow.value),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }
                        .onGloballyPositioned { coordinates ->
                            onScoreCenterChanged(
                                coordinates.localToWindow(
                                    Offset(coordinates.size.width / 2f, coordinates.size.height / 2f),
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val scoreFontSize = when {
                        score >= 10_000 -> 14.sp
                        score >= 1_000 -> 17.sp
                        else -> 21.sp
                    }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                    ) {
                        Column(
                            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(accent.copy(alpha = .95f), accent.copy(alpha = .75f)))),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(sh("TOPLAM", "TOTAL"), color = Color.White.copy(alpha = .85f), fontSize = 7.sp, lineHeight = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
                            Text(
                                "$score",
                                Modifier.semantics { contentDescription = totalDescription },
                                color = if (lossGlow.value > 0f) lerp(Color.White, Color(0xFFFFD0D0), lossGlow.value) else Color.White,
                                fontSize = scoreFontSize,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                            )
                        }
                    }
                }
                WordSiegeScoreMetric(sh("KELİME", "WORD"), wordPoints, accent, Modifier.weight(1f).fillMaxHeight(), sh("Kelime Puanı", "Word Points"))
                WordSiegeScoreMetric(sh("KÜP", "CUBES"), territoryPoints, accent, Modifier.weight(1f).fillMaxHeight(), sh("Küp Puanı", "Cube Points"))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(sh("$area küp", "$area cubes"), color = WordSiegeGameUi.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(sh("%$control kontrol", "$control% control"), color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                drawRoundRect(accent.copy(alpha = .12f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                drawRoundRect(accent.copy(alpha = .85f), size = androidx.compose.ui.geometry.Size(size.width * control / 100f, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
                if (active && turnSweep.value < 1f) drawCircle(Color.White.copy(alpha = .8f), 3.dp.toPx(),
                    Offset(size.width * turnSweep.value, size.height / 2f))
            }
        }
    }
}

/** Fixed sizes of the in-game Kuşatma player card; tests pin these so a refactor cannot shrink it. */
internal val WORD_SIEGE_PLAYER_AVATAR = 72.dp
internal val WORD_SIEGE_PLAYER_CARD_HEIGHT = 152.dp

@Composable
private fun WordSiegeScoreMetric(label: String, value: Int, accent: Color, modifier: Modifier = Modifier, description: String = label) {
    Surface(
        modifier = modifier.semantics { contentDescription = "$description $value" },
        shape = RoundedCornerShape(9.dp),
        color = WordSiegeGameUi.SurfaceSoft.copy(alpha = .78f),
        border = BorderStroke(1.dp, accent.copy(alpha = .10f)),
    ) {
        // Label above the value, both centred: half a player card is too narrow to hold them side by side.
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                label,
                color = WordSiegeGameUi.Muted,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text("$value", color = WordSiegeGameUi.Text, fontSize = 16.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}

@Composable
internal fun WordSiegeCompactAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp).padding(horizontal = 1.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(1.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = WordSiegeGameUi.Gold,
            disabledContentColor = WordSiegeGameUi.DisabledContent,
        ),
        border = BorderStroke(1.dp, if (enabled) WordSiegeGameUi.Border else WordSiegeGameUi.Border.copy(alpha = .45f)),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, null, Modifier.size(19.dp))
            Text(label, fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
internal fun WordSiegeOwnershipLegend() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = WordSiegeGameUi.Surface.copy(alpha = .94f),
        border = BorderStroke(1.dp, WordSiegeGameUi.Border.copy(alpha = .75f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(sh("● Sen", "● You"), Modifier.weight(1f), color = Color(0xFF3E9F4D), fontSize = 10.sp, fontWeight = FontWeight.Black)
            Text(
                sh("1 küp = 2 puan", "1 cube = 2 points"),
                Modifier.weight(1f),
                color = WordSiegeGameUi.Muted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(sh("Rakip ●", "Rival ●"), Modifier.weight(1f), color = Color(0xFFD0514A), fontSize = 10.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.End)
        }
    }
}

/** The leader's photo gets a slowly shimmering gold halo instead of a drawn crown. */
@Composable
private fun WordSiegeLeaderHalo(modifier: Modifier) {
    val description = sh("Lider", "Leader")
    val shimmer by rememberInfiniteTransition(label = "leader-halo")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(3_600, easing = LinearEasing)), label = "leader-shimmer")
    Canvas(modifier.semantics { contentDescription = description }) {
        val stroke = 3.dp.toPx()
        val ring = Brush.sweepGradient(
            listOf(Color(0xFFB07F1E), Color(0xFFF2C14E), Color(0xFFFFF4C4), Color(0xFFF2C14E), Color(0xFFB07F1E)),
        )
        rotate(shimmer) {
            drawCircle(ring, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(width = stroke))
        }
        drawCircle(Color(0x33F2C14E), radius = size.minDimension / 2f, style = Stroke(width = 1.dp.toPx()))
    }
}

/** A small gold medal with a star in the photo's corner. */
@Composable
private fun WordSiegeLeaderBadge(modifier: Modifier) {
    // The leader wears the Kelime Tahtı leader crown.
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(R.drawable.word_siege_leader_crown),
        contentDescription = null,
        modifier = modifier.size(30.dp),
    )
}
