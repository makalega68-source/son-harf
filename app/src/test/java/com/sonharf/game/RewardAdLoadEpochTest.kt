package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class RewardAdLoadEpochTest {
    @Test fun invalidationRejectsLateAdResultEvenIfNewLoadStarted() {
        val epoch = RewardAdLoadEpoch()
        val first = epoch.begin()
        assertTrue(epoch.isCurrent(first))
        epoch.invalidate()
        assertFalse(epoch.isCurrent(first))
        val second = epoch.begin()
        assertTrue(epoch.isCurrent(second))
        assertFalse(epoch.isCurrent(first))
        epoch.invalidate()
        assertFalse(epoch.isCurrent(second))
    }
}
