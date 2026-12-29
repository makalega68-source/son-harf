package com.sonharf.game

import org.junit.Assert.assertEquals
import org.junit.Test

class WeeklyFortressTest {
    @Test fun permanentVictoryThresholds() {
        listOf(1L,5L,15L,30L,60L).forEachIndexed { index, wins ->
            assertEquals(index, keepLevel(wins-1).cleared)
            assertEquals(index+1, keepLevel(wins).cleared)
        }
    }
    @Test fun maxLevelHasNoNextTarget() = assertEquals(FortressProgress(5,null,5), keepLevel(Long.MAX_VALUE))
    @Test fun missingGoalsDoNotGrantPrestige() = assertEquals(FortressProgress(0,null,0), fortressProgress(400,listOf(0L,-1L)))
    @Test fun duplicateGoalsDoNotDoubleCount() = assertEquals(FortressProgress(1,90L,2), fortressProgress(40,listOf(90L,40L,40L)))
    @Test fun finalGoalUnlocksBanner() = assertEquals(FortressProgress(2,null,2), fortressProgress(90,listOf(40L,90L)))
    @Test fun newWeekResetsLevel() = assertEquals(FortressProgress(0,40L,2), fortressProgress(0,listOf(40L,90L)))
}
