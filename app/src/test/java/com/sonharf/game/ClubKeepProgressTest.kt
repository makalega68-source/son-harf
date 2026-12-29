package com.sonharf.game

import org.junit.Assert.assertEquals
import org.junit.Test

class ClubKeepProgressTest {
    @Test fun unlocksOnlyAtAwardedMilestones() {
        listOf(0,1,1,2,2,2,3,3,3,3,4,4).forEachIndexed { wins, expected ->
            assertEquals(expected,keepProgress(wins).tier)
        }
        assertEquals(keepProgress(0),keepProgress(Int.MIN_VALUE))
        assertEquals(KeepProgress(4,0,1f),keepProgress(Int.MAX_VALUE))
    }

    @Test fun tracksWinsWithinCurrentLevel() {
        assertEquals(KeepProgress(0,1,0f),keepProgress(0))
        assertEquals(KeepProgress(1,1,.5f),keepProgress(2))
        assertEquals(KeepProgress(2,3,0f),keepProgress(3))
        assertEquals(KeepProgress(3,1,.75f),keepProgress(9))
    }
}
