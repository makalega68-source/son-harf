package com.sonharf.game

import com.sonharf.game.data.CircuitCastle
import org.junit.Assert.*
import org.junit.Test

class CastleMotionTimelineTest {
    @Test fun initialSnapshotAndRepeatedPollRemainStable() {
        val t=CastleMotionTimeline();val initial=CircuitCastle(0,0,70)
        assertEquals(70f,t.sample(initial,1).wallHealth,0f)
        assertEquals(70f,t.sample(initial,500_000_001).wallHealth,0f)
        assertEquals(0f,t.sample(initial,1_000_000_001).impact,0f)
    }
    @Test fun damageAndRepairFollowAuthoritativeTargetsWithoutAReplay() {
        val t=CastleMotionTimeline();val initial=CircuitCastle(0,0,90)
        t.sample(initial,0)
        val hit=initial.copy(health=45)
        assertEquals(90f,t.sample(hit,1_000_000_000).wallHealth,0f)
        val midway=t.sample(hit,1_275_000_000)
        assertTrue(midway.wallHealth in 46f..89f && midway.impact>0)
        assertEquals(45f,t.sample(hit,1_600_000_000).wallHealth,0f)
        assertEquals(0f,t.sample(hit,2_000_000_000).impact,0f)
        val repaired=hit.copy(health=80)
        assertEquals(45f,t.sample(repaired,2_100_000_000).wallHealth,0f)
        assertTrue(t.sample(repaired,2_375_000_000).repair>0)
        assertEquals(80f,t.sample(repaired,2_700_000_000).wallHealth,0f)
    }
    @Test fun captureEvenAtFullHealthCollapsesAndRebuildsOnce() {
        val t=CastleMotionTimeline();val initial=CircuitCastle(1,-1,100)
        val capture=initial.copy(owner=0,captures=1)
        t.sample(initial,0)
        assertEquals(100f,t.sample(capture,1_000_000_000).wallHealth,0f)
        assertEquals(0f,t.sample(capture,1_360_000_000).wallHealth,.01f)
        assertTrue(t.sample(capture,1_680_000_000).wallHealth in 40f..60f)
        assertEquals(100f,t.sample(capture,2_100_000_000).wallHealth,0f)
        assertEquals(0f,t.sample(capture,3_000_000_000).repair,0f)
    }
    @Test fun newerDamageRebasesFromVisibleWallNotOldSnapshot() {
        val t=CastleMotionTimeline();val initial=CircuitCastle(2,1,100)
        t.sample(initial,0);val hit=initial.copy(health=60);t.sample(hit,1_000_000_000)
        val visible=t.sample(hit,1_200_000_000).wallHealth
        assertEquals(visible,t.sample(hit.copy(health=15),1_200_000_000).wallHealth,0f)
        assertEquals(15f,t.sample(hit.copy(health=15),2_000_000_000).wallHealth,0f)
    }
}
