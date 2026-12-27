package com.sonharf.game

/** A legacy install used one switch for both. Capture that value once, then retain it independently. */
internal fun independentMusicPreference(savedMusic: Boolean?, legacySound: Boolean): Boolean =
    savedMusic ?: legacySound

/** Game feedback is independent of other audio channels and suppressed offscreen. */
internal class AudioCueGate {
    @Volatile var soundEnabled = true
    @Volatile var foreground = true

    fun allowsSound(): Boolean = foreground && soundEnabled
    fun allowsHaptic(vibrationEnabled: Boolean): Boolean = foreground && vibrationEnabled
}
