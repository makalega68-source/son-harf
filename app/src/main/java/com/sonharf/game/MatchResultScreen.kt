package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** One side of the final score. */
internal data class ResultScore(val label: String, val score: String)

/**
 * The end-of-match screen every player sees: full screen (nothing of the game shows behind), the
 * victory or defeat clip with its backdrop removed in the centre, and underneath — symmetric and
 * centred — the title, a short line, the two scores side by side and two equal buttons.
 */
@Composable
internal fun MatchResultScreen(
    won: Boolean,
    title: String,
    subtitle: String?,
    mine: ResultScore,
    rival: ResultScore,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    details: @Composable () -> Unit = {},
    scoreExplanation: String? = null,
    lastLetter: Boolean = false,
) {
    val lightEffects = arenaLightEffects()
    val foreground = rememberAppForeground()
    var clipDone by remember(won) { mutableStateOf(false) }
    // A finished/erroring decoder, low-motion setting or backgrounded result must never
    // leave a blank character or keep a 1080p GL/video renderer alive behind the score.
    LaunchedEffect(foreground) { if (!foreground) clipDone = true }
    val reveal = remember { Animatable(if (lightEffects) 1f else 0f) }
    LaunchedEffect(lightEffects) {
        if (lightEffects) reveal.snapTo(1f) else reveal.animateTo(1f, tween(500))
    }
    val accent = if (won) Color(0xFFFFD36B) else Hf.Red
    val background = if (won) {
        listOf(Color(0xFF132119), Color(0xFF294333), Color(0xFF132119))
    } else {
        listOf(Color(0xFF10141F), Color(0xFF362522), Color(0xFF121826))
    }
    val mineNumeric = mine.score.toIntOrNull()
    val rivalNumeric = rival.score.toIntOrNull()
    val scoreOrderDiffersFromResult = mineNumeric != null && rivalNumeric != null && when {
        won -> mineNumeric <= rivalNumeric
        else -> mineNumeric >= rivalNumeric
    }

    Dialog(
        onDismissRequest = onSecondary,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // Portrait: clip above, details below. Landscape (tablets on their side): clip on the left,
        // details on the right, so neither is cut off; the details scroll if a screen is very short.
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .then(if (lastLetter) Modifier.duelStage(
                    if (won) Color(0xFF14605C) else Color(0xFF4F3037), Color(0xFF081822), accent, inset = false,
                ) else Modifier.background(Brush.verticalGradient(background)))
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            val landscape = maxWidth > maxHeight
            val clipSize = if (landscape) minOf(maxHeight, 360.dp) else minOf(maxWidth, 360.dp, maxHeight * .42f)
            val clipView: @Composable () -> Unit = {
                // The clip, centred, with a soft glow of the result's colour behind it.
                Box(
                    Modifier.size(clipSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.radialGradient(listOf(accent.copy(alpha = .30f), Color.Transparent))),
                    )
                    if (lastLetter) {
                        Box(Modifier.size(clipSize * .67f, clipSize * .12f).align(Alignment.BottomCenter)
                            .padding(bottom = clipSize * .035f)
                            .duelRelief(if (won) Color(0xFFB77D29) else Color(0xFF5B5965), 36.dp, 6.dp))
                    }
                    if (won && lastLetter && !lightEffects && foreground && !clipDone) VictoryHalo()
                    if (lightEffects || !foreground || clipDone) {
                        // Exact frames taken from the original result clips, with the key removed
                        // at build time; no new mascot identity or perpetual animation.
                        Image(rememberArtPainter(if (won) R.drawable.kt77_result_win else R.drawable.kt77_result_lose,720),
                            contentDescription=if (won) sh("Zafer maskotu","Victory mascot") else sh("Yenilgi maskotu","Defeat mascot"),
                            modifier=Modifier.fillMaxSize(.74f),contentScale=ContentScale.Fit)
                    } else {
                        ChromaKeyVideo(
                            raw = if (won) R.raw.mascot_victory else R.raw.mascot_defeat,
                            modifier = Modifier.fillMaxSize(),
                            // Keep both original animations, including the slow falling letters.
                            scale = .74f,
                            speed = if (won) 1f else .5f,
                            onFinished = { clipDone = true },
                        )
                    }
                }
            }
            val detailsView: @Composable (Modifier) -> Unit = { detailsModifier ->
                Column(
                    detailsModifier
                        .widthIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .graphicsLayer {
                            if (lastLetter) {
                                cameraDistance = 16f * density
                                rotationX = (1f - reveal.value) * 15f
                            }
                            alpha = reveal.value
                            translationY = (1f - reveal.value) * 36f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        title,
                        color = accent,
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (subtitle != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            subtitle,
                            color = Color.White.copy(alpha = .8f),
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    if (scoreOrderDiffersFromResult) {
                        Text(
                            sh("TOPLAM PUAN", "TOTAL SCORE"),
                            color = Color.White.copy(alpha = .62f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    // Two equal score columns around a thin divider.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .then(if (lastLetter) Modifier.duelRelief(Color(0xFF163341), 18.dp, 4.dp)
                                else Modifier.background(Color.White.copy(alpha = .07f), RoundedCornerShape(18.dp)))
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ResultScoreColumn(mine, if (won) accent else Color.White, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(44.dp).background(Color.White.copy(alpha = .18f)))
                        ResultScoreColumn(rival, if (won) Color.White else accent, Modifier.weight(1f))
                    }
                    if (scoreOrderDiffersFromResult) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            scoreExplanation ?: sh(
                                "Bunlar toplam puanlardır. Maç sonucu bitiş kuralına göre belirlenir; alan hâkimiyeti veya pes etme, puan sırasından farklı sonuç verebilir.",
                                "These are total points. The result follows the match-ending rule; territory control or a forfeit can differ from the point order.",
                            ),
                            color = Color.White.copy(alpha = .66f),
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    // Two equal buttons.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onSecondary,
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = .5f)),
                        ) {
                            Text(secondaryLabel, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                        if (lastLetter) {
                            DuelAction(onClick = onPrimary, color = if (won) accent else Color(0xFFFFA281),
                                modifier = Modifier.weight(1f).height(52.dp)) {
                                Text(primaryLabel, Modifier.padding(horizontal = 5.dp), color = Color(0xFF29200F),
                                    fontSize = 14.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        } else Button(
                            onClick = onPrimary,
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = if (won) Color(0xFF3A2400) else Color(0xFF132119),
                            ),
                        ) {
                            Text(primaryLabel, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                    }
                    details()
                    ShareScoreButton(
                        if(lastLetter) sh("Son Harf","Last Letter") else sh("Kelime Kuşatması","Word Siege"),
                        "${mine.score}  –  ${rival.score}", title)
                }
            }
            if (landscape) {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                ) {
                    clipView()
                    detailsView(Modifier.weight(1f, fill = false))
                }
            } else {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    clipView()
                    detailsView(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun ResultScoreColumn(score: ResultScore, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            score.label,
            color = Color.White.copy(alpha = .7f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Text(score.score, color = color, fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

@Composable
private fun VictoryHalo() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1700, easing = androidx.compose.animation.core.LinearEasing))
    }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val radius = size.minDimension
        for (i in 0 until 28) {
            val u = ((t - (i % 4)*.055f)/.82f).coerceIn(0f,1f)
            if (u <= 0f || u >= 1f) continue
            val angle = i * 2.39996f + u*.32f
            val direction = androidx.compose.ui.geometry.Offset(kotlin.math.cos(angle), kotlin.math.sin(angle))
            val point = center + direction * (radius * (.16f + .30f*u*(2f-u)))
            val gold = if (i%3 == 0) Color(0xFFFFF4D1) else Color(0xFFFFC451)
            drawLine(gold.copy(alpha = minOf(1f, u*6f, (1f-u)*2f)), point,
                point + direction*(radius*.048f*(1f-u)), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}
