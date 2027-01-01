package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class GuildPressTest {
    @Test fun receiptOnlyAppearsOnConfirmation() {
        val r = PressReceipt("KALEM",1)
        assertEquals("",pressGlyphs("",r,false))
        assertEquals("",pressGlyphs("",r.copy(sequence=0),true))
        assertEquals("KALEM",pressGlyphs("",r,true))
        assertEquals("Kİ",pressGlyphs("Kİ",r,true))
    }

    @Test fun newArtRetainsClubThresholds() {
        assertEquals(listOf(0,1,3,6,10), keepThresholds)
        assertEquals(5,keepScenes.distinct().size)
        assertEquals(4,villageScenes.distinct().size)
        keepThresholds.forEachIndexed { i,wins -> assertEquals(i,keepProgress(wins).tier) }
    }
}