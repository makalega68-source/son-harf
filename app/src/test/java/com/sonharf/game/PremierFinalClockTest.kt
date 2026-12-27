package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class PremierFinalClockTest {
    @Test fun preparationAndPlayAreIndependentTenSecondWindows() {
        val clock=PremierFinalClock(10_000,10_000,1_000)
        assertEquals(10_000L to 10_000L, clock.at(1_000))
        assertEquals(1_000L to 10_000L, clock.at(10_000))
        assertEquals(0L to 10_000L, clock.at(11_000))
        assertEquals(0L to 1_000L, clock.at(20_000))
        assertEquals(0L to 0L, clock.at(21_000))
        assertEquals(0L to 0L, clock.at(25_000))
    }
    @Test fun serverAnchorCompensatesBoundedLatencyAndClampsInvalidValues() {
        val clock=PremierFinalClock.fromServer(2_000,10_000,100,900)
        assertEquals(1_600L to 10_000L,clock.at(900))
        assertEquals(0L to 10_000L,clock.at(2_500))
        assertEquals(0L to 9_000L,clock.at(3_500))
        val bounded=PremierFinalClock.fromServer(-1,12_000,0,5_000)
        assertEquals(0L to 9_250L,bounded.at(5_000))
    }
    @Test fun secondsNeverShowMoreThanTenOrNegative() {
        assertEquals(10,premierFinalSeconds(11_000))
        assertEquals(10,premierFinalSeconds(9_001))
        assertEquals(1,premierFinalSeconds(1))
        assertEquals(0,premierFinalSeconds(0))
        assertEquals(0,premierFinalSeconds(-50))
    }
}
