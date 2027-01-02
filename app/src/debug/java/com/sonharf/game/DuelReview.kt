package com.sonharf.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import com.sonharf.game.data.GameRoomDto
import com.sonharf.game.data.GameWordDto
import java.util.Locale
import kotlinx.coroutines.delay

/** A deterministic, disconnected opponent. The production arena, keyboard, turn gate,
 * local validation, score deltas and tile animations all run unchanged on the device.
 * Neither real identities nor a signed-in account are needed. */
@Composable
internal fun DuelReview(expert: Boolean, compact: Boolean = false, critical: Boolean = false, clock: Boolean = false) {
    val me = "qa-player"
    val roomId = "qa-duel"
    fun move(id: Long, text: String, bot: Boolean) = GameWordDto(
        id, roomId, if (bot) null else me, text, text.lowercase(Locale.forLanguageTag("tr-TR")),
        createdAt = "2026-10-02T09:34:00Z", isBot = bot)
    var input by remember { mutableStateOf(if (compact) "MUVAFFAKİYETSİZLEŞTİRİCİLERDEN" else "") }
    var history by remember { mutableStateOf(if (clock) emptyList() else listOf(move(1L, "KALEM", true))) }
    var feedback by remember { mutableStateOf<PremierMoveFeedback?>(null) }
    val n = history.size
    val mine = clock || n % 2 == 1
    val round = if (expert || clock) 3 else 1
    // Only the initial server time sample is seeded. Use elapsed device time, never a sped-up timer.
    var left by remember { mutableLongStateOf(25_000L) }
    if (clock) {
        LaunchedEffect(Unit) {
            val deadline = android.os.SystemClock.elapsedRealtime() + left
            while (left > 11_000L) {
                delay(100)
                left = deadline - android.os.SystemClock.elapsedRealtime()
            }
        }
    }
    val prep = premierPreparationSeconds(left, clock)
    val turn = if (clock) premierRemainingTurnSecondsFromMillis(left) else if (critical) 3 else 12
    if (clock) LaunchedEffect(prep,turn) { android.util.Log.i("RoundClockQA", "prep=$prep turn=$turn") }
    val room = GameRoomDto(
        roomId, "PREVIEW", me, status="playing", roundNo=round, roundWordCount=n,
        hostRounds=if (clock) 1 else 0, guestRounds=if (clock) 1 else 0,
        validWordCount=n, hostScore=n/2*12, guestScore=(n+1)/2*10,
        hostRoundScore=n/2*12, guestRoundScore=(n+1)/2*10,
        hostRoundWords=n/2, guestRoundWords=(n+1)/2,
        currentPlayerId=if (mine) me else null, botTurn=!mine, isBot=true, botName="Selin",
        gameMode=if (expert) "expert" else "normal",
    )
    // Only synthetic debug data. A software-rendered mascot can prevent the Android
    // accessibility service from returning an idle hierarchy. Record the fixture's
    // actual input and result so physical taps still have strict assertions.
    LaunchedEffect(input, n, mine, feedback) {
        android.util.Log.i("DuelReviewQA",
            "count=$n input=$input required=${premierRequiredToken(room, history)} mine=$mine score=${room.hostScore}")
    }
    // Hold the opponent's turn long enough to test that the keyboard stays locked.
    LaunchedEffect(n) {
        if (n == 2 && !expert) {
            delay(10_000)
            history = history + move(3L, "ARI", true)
        }
    }
    val measuredKeyBounds = remember { mutableMapOf<String, android.graphics.Rect>() }
    val keyBounds: (String, android.graphics.Rect) -> Unit = { id, rect ->
        if (measuredKeyBounds[id] != rect && rect.width() > 0 && rect.height() > 0) {
            measuredKeyBounds[id] = android.graphics.Rect(rect)
            android.util.Log.i("DuelKeyBoundsQA",
                "key=$id box=${rect.left},${rect.top},${rect.right},${rect.bottom}")
        }
    }
    CompositionLocalProvider(LocalInspectionMode provides true) {
        Box(Modifier.fillMaxSize().background(Color(0xFF103544)).navigationBarsPadding()) {
            PremierArena(
                language="tr", room=room, me=null, opponent=null, meId=me,
                words=history, input=input, notice="", busy=false, turnSeconds=turn,
                unreadChat=0, floatingMessage=null, moveFeedback=feedback, botThinking=false, prepSeconds=prep,
                onQuickMessage={}, onForfeit={}, onQuickChat={},
                onInput={ input=it; feedback=null },
                onKeyBounds=keyBounds,
                onSubmit={
                    val problem = premierLocalRejection(input, premierRequiredToken(room, history),
                        history.map { it.normalizedWord }, "tr")
                    if (problem != null) {
                        feedback = PremierMoveFeedback(false, validationMessage("tr", problem))
                    } else if (mine && ((!expert && ((n==1 && input=="MASA") || (n==3 && input=="IŞIK"))) ||
                            (expert && input=="LEMUR"))) {
                        history = history + move(n.toLong()+1, input, false)
                        input = ""
                        feedback = null
                    }
                },
            )
        }
    }
}

/** The lower View deliberately receives a software canvas, even on modern emulators. */
@Composable
internal fun ObiMaterialsReview() {
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxSize().background(Color(0xFF102D40)),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        for (software in listOf(false,true)) {
            androidx.compose.material3.Text(if (software) "Uyumlu çizim" else "GPU", color=Color.White)
            androidx.compose.ui.viewinterop.AndroidView(
                modifier=Modifier.size(230.dp),
                factory={ context ->
                    WordSiegeMascotView(context).apply {
                        if (software) setLayerType(android.view.View.LAYER_TYPE_SOFTWARE,null)
                        contentDescription = if (software) "Uyumlu Obi" else "Obi"
                        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES
                        updateContext(0f,0f,0f,0f,0)
                        updateGame(null,false,0,0,0,null,emptyList(),false,WordSiegeMascotEmotion.HAPPY)
                    }
                }
            )
        }
    }
}
