package com.sonharf.game

import com.sonharf.game.data.CircuitRegion
import com.sonharf.game.data.CircuitWarMap
import org.junit.Assert.*
import org.junit.Test

class ClubWarMapPresentationTest {
    private fun snapshot(week:String,vararg regions:CircuitRegion)=CircuitWarMap(week,"",regions.toList())
    @Test fun onlyRealOwnershipTransfersAnimate() {
        val initial=snapshot("week",CircuitRegion(0),CircuitRegion(1,"club-a","A"))
        val updated=snapshot("week",CircuitRegion(0,"club-b","B"),CircuitRegion(1,"club-a","Renamed","castle"),CircuitRegion(3,"club-c","C"))
        assertEquals(setOf(0),changedWarRegions(initial,updated))
        assertEquals(emptySet<Int>(),changedWarRegions(null,updated))
        assertEquals(emptySet<Int>(),changedWarRegions(updated,updated))
        assertEquals(emptySet<Int>(),changedWarRegions(initial,updated.copy(week="next")))
        assertEquals(setOf(1),changedWarRegions(initial,snapshot("week",CircuitRegion(0),CircuitRegion(1))))
    }
}
