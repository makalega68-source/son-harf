package com.sonharf.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned

internal data class SiegeFlightRequest(val key: String, val sources: Map<Int, Offset>,
    val target: Offset, val accent: Color, val indices: List<Int>,
    val arrived: (Int) -> Unit, val finished: () -> Unit)
internal class SiegeEffectPortal {
    var flight by mutableStateOf<SiegeFlightRequest?>(null)
    var origin by mutableStateOf(Offset.Zero)
}
internal val LocalSiegeEffects = staticCompositionLocalOf<SiegeEffectPortal?> { null }

/** Passive in-app drawing above the board. It never creates a window or consumes input. */
@Composable internal fun SiegeGameTheme(content: @Composable () -> Unit) {
    WordSiegeGameTheme {
        val portal = remember { SiegeEffectPortal() }
        CompositionLocalProvider(LocalSiegeEffects provides portal) {
            Box(Modifier.fillMaxSize().onGloballyPositioned { portal.origin = it.localToWindow(Offset.Zero) }) {
                content()
                portal.flight?.let { SiegeCaptureCanvas(it, portal.origin) }
            }
        }
    }
}
