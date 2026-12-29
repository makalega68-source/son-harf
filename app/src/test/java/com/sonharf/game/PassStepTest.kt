package com.sonharf.game
import org.junit.Assert.*
import com.sonharf.game.data.SeasonRewardDto
import org.junit.Test

class PassStepTest {
    private val step = SeasonRewardDto(level=3,track="free",amount=50,rewardType="son_coin",unlocked=true,premiumAccess=true)
    @Test fun freeDoesNotRequirePass() = assertTrue(step.available(false))
    @Test fun passAndServerAccessRequired() {
        val paid = step.copy(track="premium")
        assertFalse(paid.available(false))
        assertFalse(paid.copy(premiumAccess=false).available(true))
        assertTrue(paid.available(true))
    }
    @Test fun noRepeatOrLockedClaim() {
        assertFalse(step.copy(claimed=true).available(true))
        assertFalse(step.copy(unlocked=false).available(true))
    }
    @Test fun rejectUnknownRewards() {
        assertFalse(step.copy(track="test").available(true))
        assertFalse(step.copy(rewardType="hat").available(true))
        assertFalse(step.copy(amount=0).available(true))
    }
}
