package com.sonharf.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
internal fun DuelReview(expert: Boolean) {
    val me = "qa-player"
    val roomId = "qa-duel"
    fun move(id: Long, text: String, bot: Boolean) = GameWordDto(
        id, roomId, if (bot) null else me, text, text.lowercase(Locale.forLanguageTag("tr-TR")),
        createdAt = "2026-10-02T09:34:00Z", isBot = bot)
    var input by remember { mutableStateOf(if (expert) "LEM" else "") }
    var history by remember { mutableStateOf(listOf(move(1L, "KALEM", true))) }
    var feedback by remember { mutableStateOf<PremierMoveFeedback?>(null) }
    val n = history.size
    val mine = n % 2 == 1
    val round = if (expert) 3 else 1
    val room = GameRoomDto(
        roomId, "PREVIEW", me, status="playing", roundNo=round, roundWordCount=n,
        validWordCount=n, hostScore=n/2*12, guestScore=(n+1)/2*10,
        hostRoundScore=n/2*12, guestRoundScore=(n+1)/2*10,
        hostRoundWords=n/2, guestRoundWords=(n+1)/2,
        currentPlayerId=if (mine) me else null, botTurn=!mine, isBot=true, botName="Selin",
        gameMode=if (expert) "expert" else "normal",
    )
    // Hold the opponent's turn long enough to test that the keyboard stays locked.
    LaunchedEffect(n) {
        if (n == 2 && !expert) {
            delay(10_000)
            history = history + move(3L, "ARI", true)
        }
    }
    CompositionLocalProvider(LocalInspectionMode provides true) {
        Box(Modifier.fillMaxSize().background(Color(0xFF103544)).navigationBarsPadding()) {
            PremierArena(
                language="tr", room=room, me=null, opponent=null, meId=me,
                words=history, input=input, notice="", busy=false, turnSeconds=if (expert) 3 else 12,
                unreadChat=0, floatingMessage=null, moveFeedback=feedback, botThinking=false, prepSeconds=0,
                onQuickMessage={}, onForfeit={}, onQuickChat={},
                onInput={ input=it; feedback=null },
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
