package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class PracticeRushTest {
    private fun game(rush:Boolean)=PracticeWar("castles","tr",setOf("kal","kale"),listOf("kaleauu"),rush=rush).also{it.begin(0)}
    @Test fun doubleStrengthOnlyInClosingWindow(){
        val early=game(true)
        assertNull(early.submit("kale",1,false,72999L))
        assertEquals(36,early.room.castles[1].health)
        val late=game(true)
        assertNull(late.submit("kale",1,false,73000L))
        assertEquals(12,late.room.castles[1].health)
        assertNull(late.submit("kal",1,false,74000L))
        assertEquals(0,late.room.castles[1].owner)
        assertEquals(1,late.room.flags0)
        assertNotNull(late.submit("kal",1,true,93000L))
    }
    @Test fun standardDamageAndRepairCap(){
        val standard=game(false)
        assertNull(standard.submit("kale",1,false,91000L))
        assertEquals(36,standard.room.castles[1].health)
        val late=game(true)
        assertNull(late.submit("kale",0,true,91000L))
        assertEquals(100,late.room.castles[0].health)
        assertEquals(40,late.room.score0)
    }
}