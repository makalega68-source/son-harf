package com.sonharf.game
import org.junit.Assert.*
import org.junit.Test

class FinalWindowBoundaryTest {
    @Test fun exactEdges() {
        val clock = PremierFinalClock(3000L, 10000L, 200L)
        assertFalse(clock.isOpenAt(3199L))
        assertTrue(clock.isOpenAt(3200L))
        assertTrue(clock.isOpenAt(13199L))
        assertFalse(clock.isOpenAt(13200L))
        assertFalse(clock.isOpenAt(99999L))
    }
    @Test fun networkAndEmptyWindow() {
        val clock = PremierFinalClock.fromServer(0, 1000, 200, 600)
        assertTrue(clock.isOpenAt(1399))
        assertFalse(clock.isOpenAt(1400))
        assertFalse(PremierFinalClock(100,0,10).isOpenAt(110))
    }
}
