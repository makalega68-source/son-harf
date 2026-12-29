package com.sonharf.game
import org.junit.Assert.*
import org.junit.Test

class PassStepTest {
    private val step = PassStep(3,"free",50,"son_coin",unlocked=true,accessible=true)
    @Test fun freeDoesNotRequirePass() = assertTrue(step.available(false))
    @Test fun passAndServerAccessRequired() {
        val paid = step.copy(track="premium")
        assertFalse(paid.available(false))
        assertFalse(paid.copy(accessible=false).available(true))
        assertTrue(paid.available(true))
    }
    @Test fun noRepeatOrLockedClaim() {
        assertFalse(step.copy(claimed=true).available(true))
        assertFalse(step.copy(unlocked=false).available(true))
    }
    @Test fun rejectUnknownRewards() {
        assertFalse(step.copy(track="test").available(true))
        assertFalse(step.copy(type="hat").available(true))
        assertFalse(step.copy(amount=0).available(true))
    }
}
