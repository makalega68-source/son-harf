package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class DuelTransferTest {
    @Test fun prefixAdvancesOneLetterAtATimeAndNeverSuggestsAnAnswer() {
        assertNull(nextLinkKey("★",""))
        assertNull(nextLinkKey("İ","İ"))
        assertNull(nextLinkKey("İ","I"))
        assertNull(nextLinkKey("İZ","I"))
        assertNull(nextLinkKey("İZ","İZCİ"))
        assertEquals('İ', nextLinkKey("İZ",""))
        assertEquals('Z', nextLinkKey("İZ","İ"))
        assertEquals('L', nextLinkKey("LEM",""))
        assertEquals('E', nextLinkKey("LEM","L"))
        assertEquals('M', nextLinkKey("LEM","LE"))
        assertNull(nextLinkKey("LEM","LEX"))
        assertEquals(0,matchingLink("★","BAŞLA"))
        assertEquals(2,matchingLink("LEM","LE"))
        assertEquals(2,matchingLink("LEM","LEVHA"))
        assertEquals(3,matchingLink("LEM","LEMUR"))
    }

    @Test fun typingPopOnlyFollowsAnAppendedLetterEvenWhenTheRackWraps() {
        assertEquals(0, duelTypedAppendIndex("", "M"))
        assertEquals(1, duelTypedAppendIndex("M", "MA"))
        assertEquals(2, duelTypedAppendIndex("MA", "MAA"))
        assertEquals(15, duelTypedAppendIndex("A".repeat(15), "A".repeat(16)))
        assertNull(duelTypedAppendIndex("MAA", "MA"))
        assertNull(duelTypedAppendIndex("MASA", "MASA"))
        assertNull(duelTypedAppendIndex("MASA", "MAYA"))
        assertNull(duelTypedAppendIndex("MA", "MASA"))
        assertNull(duelTypedAppendIndex("MASA", ""))
    }

    @Test fun aHandoffNeedsExactlyOneNewWordAndTwoMatchingStreams() {
        assertFalse(canTransferLetters(0,0,0,0))
        assertFalse(canTransferLetters(3,3,3,3))
        assertFalse(canTransferLetters(3,4,3,4))
        assertFalse(canTransferLetters(3,3,4,3))
        assertFalse(canTransferLetters(3,5,5,5))
        assertFalse(canTransferLetters(3,4,4,0))
        assertTrue(canTransferLetters(3,4,4,1))
    }

    @Test fun aFlightBeginsAtTheLinkAndEndsExactlyOnThePedestal() {
        val f = DuelFlightPose()
        for (edge in listOf(12f,32f,88f,125f,344f)) for (dx in listOf(-512f,-10f,0f,15f,200f)) {
            val dy = -.8f * edge
            f.sample(0f,dx,dy,edge*.3f,edge)
            assertEquals(dx,f.x,.001f)
            assertEquals(dy,f.y,.001f)
            assertEquals(.3f,f.scale,.001f)
            for (i in 0..500) {
                f.sample(i / 500f,dx,dy,edge*.3f,edge)
                assertTrue(f.x in minOf(dx,0f)..maxOf(dx,0f))
                assertTrue(f.y in dy..0f)
                assertTrue(f.scale in .29f..1.18f)
            }
            f.sample(1.1f,dx,dy,edge*.3f,edge)
            assertEquals(0f,f.x,.001f)
            assertEquals(0f,f.y,.001f)
            assertEquals(1f,f.scale,.001f)
        }
    }
}
