package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class AudioCueGateTest {
    @Test fun musicChoiceIsIndependentAfterLegacyMigration() {
        assertTrue(independentMusicPreference(null, true))
        assertFalse(independentMusicPreference(null, false))
        assertTrue(independentMusicPreference(true, false))
        assertFalse(independentMusicPreference(false, true))
    }

    @Test fun silentModeDoesNotDisableVibrationAndViceVersa() {
        val gate = AudioCueGate()
        gate.soundEnabled = false
        assertFalse(gate.allowsSound())
        assertTrue(gate.allowsHaptic(true))
        gate.soundEnabled = true
        assertTrue(gate.allowsSound())
        assertFalse(gate.allowsHaptic(false))
    }

    @Test fun backgroundSuppressesBothAndRestoresUserPreferencesOnReturn() {
        val gate = AudioCueGate()
        gate.soundEnabled = false
        gate.foreground = false
        assertFalse(gate.allowsSound())
        assertFalse(gate.allowsHaptic(true))
        gate.foreground = true
        assertFalse(gate.allowsSound())
        assertTrue(gate.allowsHaptic(true))
    }
    @Test fun aBackgroundMusicPreferenceChangeCannotResumePlaybackInBackground() {
        val music = AudioCueGate().apply { foreground = false }
        music.soundEnabled = true
        assertFalse(music.allowsSound())
        music.foreground = true
        assertTrue(music.allowsSound())
        music.foreground = false
        assertFalse(music.allowsSound())
        music.soundEnabled = false
        music.foreground = true
        assertFalse(music.allowsSound())
    }
}
