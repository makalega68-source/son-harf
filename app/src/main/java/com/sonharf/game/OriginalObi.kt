package com.sonharf.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** One authentic Obi everywhere: original glass shell, tuft, blue hands and optical eyes. */
@Composable
internal fun OriginalObi(emotion: String = "Idle", event: Long = 0L, modifier: Modifier = Modifier) {
    val mood = when (emotion) {
        "Win" -> WordSiegeMascotEmotion.PROUD
        "Lose" -> WordSiegeMascotEmotion.SAD
        "Surprise" -> WordSiegeMascotEmotion.SURPRISED
        "Excited" -> WordSiegeMascotEmotion.EXCITED
        else -> WordSiegeMascotEmotion.CALM
    }
    val action = when (emotion) {
        "Win" -> WordSiegeMascotAction.CHEER
        "Lose" -> WordSiegeMascotAction.SHRUG
        "Surprise" -> WordSiegeMascotAction.FLINCH
        "Excited" -> WordSiegeMascotAction.WAVE
        else -> null
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        WordSiegeMascot(
            moveId = event, lastMoveMine = emotion != "Lose", pendingCells = emptyList(),
            playerTurn = true, requestedEmotion = mood, skin = WordSiegeMascotSkin.ORB,
            hat = if (emotion == "Win") WordSiegeMascotHat.CROWN else WordSiegeMascotHat.NONE,
            actionKey = event, action = action, modifier = Modifier.fillMaxSize(),
        )
    }
}
