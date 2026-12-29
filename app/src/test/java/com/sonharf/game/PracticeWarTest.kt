package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class PracticeWarTest {
    private fun game(mode:String)=PracticeWar(mode,"tr",setOf("kal","kale","al","ale","kel","sal","mal","akl","mala","sak","asm"),listOf("kalemas"),Random(42)).also { it.begin(0) }
    @Test fun clubMatch() {
        val g=game("clubs")
        assertEquals(5,g.room.players.count { it.side==0 })
        assertEquals(5,g.room.players.count { it.side==1 })
        assertNotNull(g.submit("kale",1,false,2999))
        assertNotNull(g.submit("kale",0,false,3000))
        assertNull(g.submit("kale",1,false,3000))
        assertEquals(36,g.room.castles[1].health)
        assertNotNull(g.submit("kale",1,false,3600))
        assertNull(g.submit("kal",0,true,3600))
        assertEquals(92,g.room.castles[0].health)
        for(t in 4000L..123000L step 250L) g.tick(t)
        assertEquals(10,g.room.words.map { it.userId }.distinct().size)
        assertEquals("finished",g.room.status)
        assertEquals("practice",g.room.rewardReason)
        assertNotNull(g.submit("ale",1,false,123001))
    }
    @Test fun seriesAndTimeouts() {
        val g=game("throne")
        g.tick(18000)
        assertEquals("castles",g.room.phase)
        assertEquals(1,g.room.wins1)
        val d=game("deathmatch")
        d.tick(18000)
        d.tick(36000)
        assertEquals("final",d.room.phase)
        d.tick(49000)
        assertEquals("finished",d.room.status)
        val c=game("castles")
        c.tick(93000)
        assertEquals(200,c.room.score0)
        assertEquals(-1,c.room.winner)
    }
}