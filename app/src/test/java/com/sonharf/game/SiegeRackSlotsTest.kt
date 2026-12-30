package com.sonharf.game
import org.junit.Assert.assertEquals
import org.junit.Test
class SiegeRackSlotsTest {
    @Test fun duplicateTilesConsumeOnlyOneSlotEach() {
        assertEquals(listOf(0,1,2),siegeRackSlots("uuohmtc","UUO","tr"))
        assertEquals(listOf(0,2),siegeRackSlots("uuohmtc","UO","tr"))
        assertEquals(listOf(0,1,-1),siegeRackSlots("uuohmtc","UUU","tr"))
    }
    @Test fun turkishCaseAndEnglish() {
        assertEquals(listOf(1,0),siegeRackSlots("ıi","İI","tr"))
        assertEquals(listOf(0,1),siegeRackSlots("in","IN","en"))
    }
}
