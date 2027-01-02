package com.sonharf.game

import com.sonharf.game.data.UnifiedMissionDto
import org.junit.Assert.*
import org.junit.Test

class PlayGuideTest {
    private fun mission(key:String) = UnifiedMissionDto(key,"daily","2027-01-02",key,key,key,1,0,3,false,false,10)

    @Test fun allCurrentGoalsOfferTheGameThatActuallyCounts() {
        mapOf("duel" to PlayPath.LAST,"word_siege" to PlayPath.SIEGE,"atelier" to PlayPath.ATELIER,
            "daily_cipher" to PlayPath.HUNT).forEach { (key,p) ->
            val m=mission(key)
            assertEquals(p,missionPath(m,emptyList()))
            assertNull(missionPath(m.copy(progress=1),emptyList()))
            assertNull(missionPath(m.copy(completed=true),emptyList()))
            assertNull(missionPath(m.copy(claimed=true),emptyList()))
        }
        assertNull(homeGoal(listOf(mission("future_mode"))))
    }
    @Test fun routeNeverCrossesPeriodsOrRepeatsCompletedChildren() {
        val route=mission("route").copy(target=2,progress=1)
        val rows=listOf(route,mission("duel").copy(progress=1),mission("word_siege").copy(scope="weekly"),
            mission("duel").copy(periodStart="2027-01-01"))
        assertNull(missionPath(route,rows))
        assertEquals(PlayPath.ATELIER,missionPath(route,rows+mission("atelier")))
        assertNull(missionPath(route.copy(progress=2),rows+mission("atelier")))
    }
    @Test fun homePrioritizesRealRewardsThenActionableProgress() {
        val reward=mission("word_siege").copy(scope="weekly",completed=true)
        val today=mission("duel")
        val close=mission("atelier").copy(progress=3,target=4)
        assertEquals(reward,homeGoal(listOf(today,close,reward)))
        assertEquals(close,homeGoal(listOf(today,close,reward.copy(claimed=true))))
        assertEquals(today,homeGoal(listOf(today,close.copy(scope="weekly"))))
        assertNull(homeGoal(listOf(reward.copy(claimed=true))))
    }
    @Test fun turkishKeyboardAndPlayerTermsFindGames() {
        for((q,p) in mapOf("KUSATMA" to PlayPath.SIEGE,"ATÖLYE" to PlayPath.ATELIER,"makina" to PlayPath.ATELIER,
            "asker kale" to PlayPath.FIELD,"KELİME AVI" to PlayPath.HUNT,"Last Letter" to PlayPath.LAST)) {
            assertTrue(q,gameChoices(PlayFilter.ALL,q).contains(p))
        }
        assertTrue(gameChoices(PlayFilter.TEAM,"son harf").isEmpty())
        assertTrue(gameChoices(PlayFilter.SOLO,"zztzx").isEmpty())
    }
    @Test fun catalogueSeparatesAudienceAndPace() {
        val all=gameChoices(PlayFilter.ALL,"")
        assertEquals(14,all.size)
        assertEquals("Every mode has its own visual identity",14,all.map { it.art }.toSet().size)
        assertEquals(PlayPath.LAST,all.first())
        assertEquals(3,all.mapNotNull { it.daily }.toSet().size)
        assertEquals(setOf("mind","castles","deathmatch","throne","clubs"),all.mapNotNull { it.circuit }.toSet())
        assertEquals(listOf(PlayPath.WAR),gameChoices(PlayFilter.TEAM,""))
        assertEquals(all.filter{it.quick},gameChoices(PlayFilter.FAST,""))
        all.forEach {
            assertTrue(it.tr.isNotBlank() && it.goalTr.isNotBlank() && it.paceTr.isNotBlank())
            assertTrue(it.en.isNotBlank() && it.goalEn.isNotBlank() && it.paceEn.isNotBlank())
            assertTrue(gameChoices(PlayFilter.valueOf(it.kind.name),"").contains(it))
        }
    }
    @Test fun catalogueSectionsAndRewardLabelsNeverInventProgress() {
        val all=gameChoices(PlayFilter.ALL,"")
        assertEquals(listOf(5,5,4),PlaySection.entries.map { section -> all.count { it.section==section } })
        assertEquals(PlaySection.CORE,PlayPath.HUNT.section)
        assertEquals(PlaySection.ARENA,PlayPath.WAR.section)
        assertEquals(PlaySection.DAILY,PlayPath.CHAIN.section)
        val direct=mission("atelier").copy(target=4,progress=2,rewardCoins=12)
        val other=mission("duel").copy(rewardCoins=90)
        val route=mission("route").copy(rewardCoins=100)
        assertEquals(direct,nextGameMission(PlayPath.ATELIER,listOf(route,other,direct)))
        assertNull(nextGameMission(PlayPath.ATELIER,listOf(route,other,direct.copy(claimed=true))))
        assertNull(nextGameMission(PlayPath.ATELIER,listOf(direct.copy(completed=true))))
        assertNull(nextGameMission(PlayPath.ATELIER,listOf(direct.copy(rewardCoins=0))))
        assertNull(nextGameMission(PlayPath.MIND,listOf(direct)))
        assertNull(nextGameMission(PlayPath.LAST,emptyList()))
    }
    @Test fun pendingMatchesKeepModeAndRoom() {
        val turns=HomeQueue(listOf(TurnTarget("son_harf","a"),TurnTarget("series","b"),TurnTarget("siege","c")),1)
        assertEquals(listOf(PlayPath.LAST, PlayPath.SIEGE, PlayPath.SIEGE),turns.turns.map{it.path()})
        assertEquals("b",turns.turns[1].id)
    }
}
