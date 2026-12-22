package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class CircuitRulesTest {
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
    @Test fun earnedAttacksAndDefenseUseOnlyWordLength() {
        assertEquals(30, CircuitRules.attackDamage(5))
        assertEquals(20, CircuitRules.defenseRepair(5))
    }
}
