package com.sonharf.game

import com.sonharf.game.data.UnifiedMissionDto
import org.junit.Assert.*
import org.junit.Test

class JourneyRegressionTest {
    @Test fun streakOnlyCountsSuccessiveAcceptsInsideSixSeconds() {
        val run = WorkshopRun().accept(0).accept(6000).accept(12000)
        assertEquals(3,run.count)
        assertEquals(1,run.accept(18001).count)
        assertEquals(1,run.accept(9000).count)
        assertEquals(40,CircuitRules.uniqueScore(listOf("ELMA","TAŞ"), listOf("taş"),"tr"))
    }

    @Test fun hiddenOpponentScoreNeverNeededForThePaceMeter() {
        assertEquals(.5f,workshopPaceShare(0,0),.001f)
        assertEquals(.5f,workshopPaceShare(7,null),.001f)
        assertEquals(.75f,workshopPaceShare(6,2),.001f)
        assertEquals(0f,workshopPaceShare(0,1),.001f)
    }

    @Test fun rackMaskAndCanonicalValidationAgreeForDuplicatesAndTurkishCase() {
        for (rack in listOf("SALATIK","İKİLİĞİ","TAŞLAMA","ARRIVAL")) {
            val lang = if(rack=="ARRIVAL") "en" else "tr"
            for (word in listOf("TAŞ","SAL","SALATA","salatık","İKİ","İKİLİ","İKİİİİİ","arrival","rail","AAA","LASTİK")) {
                assertEquals(CircuitRules.fits(word,rack,lang),fitsWorkshopRack(CircuitRules.normalize(word,lang),CircuitRules.normalize(rack,lang)))
            }
        }
    }

    @Test fun arenaInviteValidatesOnlyAnEightDigitHexRoom() {
        assertEquals(PlayerTarget("arena","2ABC419D"),PlayerLinks.parse("kelimetahti://arena/2abc419d"))
        for(tail in listOf("01234","abcdejkl","1234abcd?join=1","1234abcd/x","1234abcd#","1234ABCDEF12")) {
            assertNull(PlayerLinks.parse("kelimetahti://arena/"+tail))
        }
    }

    @Test fun readyRewardWinsThenNearestUnclaimedGoal() {
        fun mission(id:String,n:Int,amount:Int,claimed:Boolean=false) =
            UnifiedMissionDto(id,"daily","2026-12-26",id,id,"all",amount,n,5,n>=amount,claimed,1)
        val goals=listOf(mission("old",1,1,true),mission("far",4,10),mission("near",2,3))
        assertEquals("near",nextJourneyMission(goals)?.missionId)
        assertEquals("ready",nextJourneyMission(goals+mission("ready",2,2))?.missionId)
        assertNull(nextJourneyMission(goals.take(1)))
    }

    @Test fun collectionsOnlyUseDistinctCosmeticProducts() {
        val ids=styleCollections.flatMap { it.ids }
        assertEquals(3,styleCollections.size)
        assertEquals(ids.size,ids.distinct().size)
        assertTrue(ids.all { it.substringBefore('_') in setOf("hat","victory","board","keyboard","theme","name") })
    }
}
