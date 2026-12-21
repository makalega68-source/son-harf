package com.sonharf.game

import com.sonharf.game.data.GameRoomDto
import com.sonharf.game.data.GameWordDto
import org.junit.Assert.*
import org.junit.Test

class ObiMotionTest {
    @Test fun orbitPassesInFrontBelowTheEyesAndClosesWithoutAJerk() {
        val p = ObiOrbit()
        p.project(0f)
        val start = p.x
        val startY = p.y
        var front = 0
        for (i in 0..1000) {
            p.project(i / 1000f)
            assertTrue(p.x in 80f..1190f && p.y in 80f..1180f)
            assertTrue(p.scale in .8f..1.24f)
            if (p.z > 0f) {
                front++
                if (p.x in 380f..1020f) assertTrue(p.y > 902f)
            }
        }
        assertTrue(front in 498..502)
        assertEquals(start, p.x, .001f)
        // The orbit is tilted (the .12 dx term), so it closes on its own start height, not the centre line.
        assertEquals(startY, p.y, .001f)
    }

    @Test fun opticalAxesAreMirroredAndAlwaysReachable() {
        val a = ObiOpticalAxis()
        val b = ObiOpticalAxis()
        for (x in -12..12) for (y in -12..12) {
            a.aim(true,x/10f,y/10f)
            b.aim(false,-x/10f,y/10f)
            assertEquals(a.x,-b.x,.0001f)
            assertEquals(a.y,b.y,.0001f)
            assertTrue(a.x in -61f..61f && a.y in -35f..35f && a.depth in .9f..1f)
        }
    }

    @Test fun projectionAndLightStayBoundedOnPauseTapAndResume() {
        for (i in -1000..2400) {
            val reach = obiReach(i.toFloat())
            assertTrue(reach in 0f..1f)
            assertEquals(reach, obiReach(1320f-i), .00001f)
            assertTrue(obiPulse(i.toLong(),1250L) in 0f..1f)
        }
        assertEquals(0f, obiPulse(0L,1250L),0f)
        assertEquals(1f, obiPulse(275L,1250L),.001f)
        assertEquals(0f, obiPulse(1250L,1250L),0f)
        assertEquals(0f, obiPulse(90_000L,1250L),0f)
    }

    @Test fun liveTargetsRespectTurkishCapitalisationExpertSuffixAndFreshRounds() {
        val room = GameRoomDto("r","QA","p",status="playing",roundWordCount=1)
        fun moves(word: String) = listOf(GameWordDto(1L,"r",null,word,word,"",true))
        assertEquals("I",premierRequiredToken(room,moves("arı")))
        assertEquals("İ",premierRequiredToken(room,moves("kedi")))
        assertEquals("★",premierRequiredToken(room.copy(roundWordCount=0),moves("arı")))
        val hard = room.copy(roundNo=3,gameMode="expert")
        assertEquals("LEM", premierRequiredToken(hard,moves("kalem")))
        assertEquals("ÜT", premierRequiredToken(hard,moves("üt")))
        assertNull(premierLocalRejection("LEMUR","LEM",listOf("kalem"),"tr"))
        assertEquals("wrong_start_letter", premierLocalRejection("MERAK","LEM",listOf("kalem"),"tr"))
        assertEquals("word_already_used", premierLocalRejection("IŞIK","I",listOf("ışık"),"tr"))
    }
}
