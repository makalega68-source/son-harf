package com.sonharf.game

import org.junit.Test
import org.junit.Assert.assertEquals

class CastleFallTest {
    private val original = mapOf(0 to (0 to 10), 1 to (1 to 50))
    @Test fun firstSnapshotIsQuiet() = assertEquals(emptyList<Int>(), fallingCastleSlots(emptyMap(),original))
    @Test fun damageIsNotDestruction() = assertEquals(emptyList<Int>(),fallingCastleSlots(original,mapOf(0 to (0 to 2))))
    @Test fun ownershipAndZeroHealthCountOnce() = assertEquals(listOf(0,1),fallingCastleSlots(original,mapOf(0 to (1 to 100),1 to (0 to 0))))
    @Test fun restorationDoesNotReplay() = assertEquals(emptyList<Int>(),fallingCastleSlots(mapOf(0 to (0 to 0)),mapOf(0 to (1 to 100))))
}
