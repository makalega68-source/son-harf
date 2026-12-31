package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class CircuitRulesTest {
    @Test fun previewRespectsRackThresholdAndDoubleDamage() {
        assertEquals(0,CircuitRules.previewStrength(90,2,false,2))
        assertEquals(18,CircuitRules.previewStrength(90,3,false,1))
        assertEquals(60,CircuitRules.previewStrength(60,5,false,2))
    }
    @Test fun previewNeverPromisesMoreRepairThanTheWallNeeds() {
        assertEquals(0,CircuitRules.previewStrength(100,6,true,2))
        assertEquals(5,CircuitRules.previewStrength(95,7,true,1))
        assertEquals(24,CircuitRules.previewStrength(40,3,true,2))
    }

    @Test fun duplicatesAndSharedWordsNeverAddScore() {
        assertEquals(40, CircuitRules.uniqueScore(listOf("KALEM", "ELMA", "elma"), listOf("kalem"), "tr"))
        assertEquals(0, CircuitRules.uniqueScore(listOf("KALEM"), listOf("KALEM"), "tr"))
    }
    @Test fun turkishIUsesTurkishRulesRegardlessOfDeviceLocale() {
        assertEquals("ışık", CircuitRules.normalize("IŞIK", "tr"))
        assertEquals("ikir", CircuitRules.normalize("İKİR", "tr"))
        assertTrue(CircuitRules.fits("KALEM", "kalemir", "tr"))
        assertFalse(CircuitRules.fits("KİMLİK", "kalemir", "tr"))
        assertFalse(CircuitRules.fits("KALEMLER", "kalemir", "tr"))
    }
    @Test fun countdownNeverShowsNegativeOrEndsASecondEarly() {
        assertEquals(10, CircuitRules.secondsLeft(11000, 1000))
        assertEquals(1, CircuitRules.secondsLeft(11000, 10999))
        assertEquals(0, CircuitRules.secondsLeft(11000, 11000))
        assertEquals(0, CircuitRules.secondsLeft(11000, 12000))
    }
    @Test fun hiddenOpponentScoreIsNeverTreatedAsARealLead() {
        assertEquals("?", CircuitRules.displayScore(-1))
        assertEquals("0", CircuitRules.displayScore(0))
    }
    @Test fun throneUsesThreeDistinctGames() {
        assertEquals(listOf("deathmatch", "castles", "mind"), (1..3).map(CircuitRules::nextStage))
    }
    @Test fun controlsRequireAnActiveParticipantAndValidServerTimes() {
        assertTrue(CircuitRules.inputOpen("playing", 1000, 11000, 1000, false, true, true))
        assertTrue(CircuitRules.inputOpen("playing", 1000, 11000, 10999, false, true, true))
        assertFalse(CircuitRules.inputOpen("playing", 1000, 11000, 11000, false, true, true))
        assertFalse(CircuitRules.inputOpen("playing", 1000, 11000, 999, false, true, true))
        assertFalse(CircuitRules.inputOpen("playing", 0, 11000, 1000, false, true, true))
        assertFalse(CircuitRules.inputOpen("playing", 1000, 0, 1000, false, true, true))
        assertFalse(CircuitRules.inputOpen("playing", 1000, 11000, 1000, true, true, true))
        assertFalse(CircuitRules.inputOpen("playing", 1000, 11000, 1000, false, false, true))
        assertFalse(CircuitRules.inputOpen("playing", 1000, 11000, 1000, false, true, false))
        assertFalse(CircuitRules.inputOpen("finished", 1000, 11000, 1000, false, true, true))
    }
    @Test fun retriesKeepOneMoveIdentityAndDifferentCastleOrPhaseRequiresANewIdentity() {
        val attack = CircuitMoveIntent("room", 3, CircuitRules.normalize("KALEM", "tr"), 1, false)
        assertEquals(attack, CircuitMoveIntent("room", 3, CircuitRules.normalize("kalem", "tr"), 1, false))
        assertNotEquals(attack, attack.copy(target = 2))
        assertNotEquals(attack, attack.copy(defense = true))
        assertNotEquals(attack, attack.copy(phaseNo = 4))
        assertNotEquals(attack, attack.copy(roomId = "other"))
    }
    @Test fun earnedAttacksAndDefenseUseOnlyWordLength() {
        assertEquals(30, CircuitRules.attackDamage(5))
        assertEquals(20, CircuitRules.defenseRepair(5))
    }
}
