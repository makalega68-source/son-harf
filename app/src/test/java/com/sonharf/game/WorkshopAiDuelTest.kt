package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class WorkshopAiDuelTest {
    private val words = setOf("air", "are", "ear", "era", "lie", "lies", "rail", "rise", "star",
        "tale", "tear", "rate", "stair", "trail", "stale", "slate", "least", "steal", "alerts",
        "retails", "realist", "tails", "late", "teal", "salt", "sail", "laser", "alter")
    private fun match(level: WorkshopAiLevel = WorkshopAiLevel.BALANCED, seed: Long = 71) =
        WorkshopAiDuel("AEILRST", "en", words, level, seed)

    @Test fun opponentsShareOneCanonicalSevenLetterRack() {
        val duel = match()
        assertEquals("aeilrst", duel.letters)
        assertNull(duel.submit(" REtails ", 0))
        assertEquals(listOf("retails"), duel.view().mine)
        assertEquals(70, duel.view().mineScore)
    }

    @Test fun computerUsesOnlyDictionaryWordsWithinTheLetterCounts() {
        val duel = WorkshopAiDuel("aaelrst", "en", words + setOf("tea", "aaa", "rarer", "unknown"), seed = 37)
        val result = duel.advance(60_000)
        assertTrue(result.rival.isNotEmpty())
        assertEquals(result.rival.size, result.rival.toSet().size)
        assertTrue(result.rival.all { it in words || it == "tea" })
        result.rival.forEach { word ->
            word.groupingBy { it }.eachCount().forEach { (letter, count) ->
                assertTrue("$word exceeds $letter count", count <= duel.letters.count { it == letter })
            }
        }
    }

    @Test fun computerVocabularyFilterDoesNotRejectPlayersCanonicalWord() {
        val duel = WorkshopAiDuel("aeilrst", "en", words, seed = 5L,
            botMayUse = { it == "rail" })
        assertNull(duel.submit("stair", 1))
        assertEquals(listOf("rail"), duel.advance(60_000).rival)
        assertEquals(50, duel.view().mineScore)
    }

    @Test fun typingCannotChangeTheComputersVocabularyOrSchedule() {
        val quiet = match()
        val typing = match()
        listOf("rail", "stair", "teal").forEachIndexed { i, word -> assertNull(typing.submit(word, i * 300L)) }
        for (at in listOf(3_000L, 10_000L, 25_000L, 60_000L)) {
            val a = quiet.advance(at)
            val b = typing.advance(at)
            assertEquals(a.rivalWordCount, b.rivalWordCount)
            assertEquals(a.rival, b.rival)
        }
    }

    @Test fun sharedWordsScoreZeroAndOnlyDifferentWordsEarnTenPerLetter() {
        val future = match().advance(60_000)
        val common = future.rival.first()
        val unique = words.first { it !in future.rival }
        val duel = match()
        assertNull(duel.submit(common, 1))
        assertNull(duel.submit(unique, 2))
        val result = duel.advance(60_000)
        assertEquals(unique.length * 10, result.mineScore)
        assertEquals(future.rival.filterNot { it == common }.sumOf { it.length * 10 }, result.rivalScore)
    }

    @Test fun rivalWordsAndScoreStayHiddenUntilTheRoundEnds() {
        val duel = match()
        val during = duel.advance(30_000)
        assertTrue(during.rivalWordCount > 0)
        assertTrue(during.rival.isEmpty())
        assertEquals(-1, during.rivalScore)
        val after = duel.advance(60_000)
        assertEquals(after.rivalWordCount, after.rival.size)
        assertTrue(after.rivalScore >= 0)
    }

    @Test fun countdownAndExactDeadlineCannotBeUsedToGainPoints() {
        val duel = match()
        assertEquals(WorkshopAiReject.NOT_STARTED, duel.submit("rail", -1))
        assertTrue(duel.view().mine.isEmpty())
        assertNull(duel.submit("rail", 59_999))
        assertEquals(WorkshopAiReject.ROUND_OVER, duel.submit("stair", 60_000))
        assertEquals(listOf("rail"), duel.view().mine)
    }

    @Test fun duplicateAndInvalidWordsDoNotCreateExtraScore() {
        val duel = match()
        assertEquals(WorkshopAiReject.TOO_SHORT, duel.submit("at", 0))
        assertEquals(WorkshopAiReject.LETTERS, duel.submit("stairs", 1))
        assertEquals(WorkshopAiReject.DICTIONARY, duel.submit("tia", 2))
        assertNull(duel.submit("rail", 3))
        assertEquals(WorkshopAiReject.DUPLICATE, duel.submit("RAIL", 4))
        assertEquals(40, duel.view().mineScore)
    }

    @Test fun turkishDottedLettersAndRepeatedLettersKeepTheirOwnCounts() {
        val duel = WorkshopAiDuel("IŞIKLAİ", "tr", setOf("IŞIK", "İLK", "KALIŞ", "IŞIKLI"), seed = 9)
        assertNull(duel.submit("IŞIK", 0))
        assertNull(duel.submit("İLK", 1))
        assertEquals(WorkshopAiReject.LETTERS, duel.submit("IŞIKLI", 2))
        assertEquals(listOf("ışık", "ilk"), duel.view().mine)
        val repeated = WorkshopAiDuel("aaelrst", "en", setOf("area", "rat"), seed = 9)
        assertNull(repeated.submit("area", 0))
        assertEquals(WorkshopAiReject.LETTERS, repeated.submit("rarer", 1))
    }

    @Test fun backgroundTimeAdvancesTheComputerAndFinishedResultsCannotRewind() {
        val paused = match()
        paused.advance(10_000)
        assertEquals(10_000L, paused.advance(5_000).elapsed)
        val finished = paused.advance(95_000)
        assertTrue(finished.finished)
        assertEquals(match().advance(60_000), finished)
        assertEquals(finished, paused.advance(0))
        assertEquals(WorkshopAiReject.ROUND_OVER, paused.submit("rail", 0))
    }

    @Test fun difficultyChangesHumanPacingWithoutChangingTheRules() {
        val relaxed = match(WorkshopAiLevel.RELAXED).advance(60_000)
        val expert = match(WorkshopAiLevel.EXPERT).advance(60_000)
        assertTrue(expert.rivalWordCount > relaxed.rivalWordCount)
        assertEquals(expert.rival.sumOf { it.length * 10 }, expert.rivalScore)
        assertEquals(relaxed.rival.sumOf { it.length * 10 }, relaxed.rivalScore)
    }

    @Test fun longerWordsAndSearchPausesTakeTime() {
        fun delay(length:Int,found:Int)=workshopFindDelay(WorkshopAiLevel.BALANCED,length,found,kotlin.random.Random(42))
        assertEquals(720L,delay(7,0)-delay(3,0))
        repeat(100) { seed ->
            val pause=workshopFindDelay(WorkshopAiLevel.EXPERT,3,4,kotlin.random.Random(seed))
            assertTrue(pause in 2850L..5250L)
        }
    }

    @Test fun difficultyProducesDistinctResultsAcrossManyPlans() {
        fun total(level:WorkshopAiLevel)= (1L..100L).sumOf { match(level,it).advance(60_000).rivalScore }
        val middle=total(WorkshopAiLevel.BALANCED)
        assertTrue(total(WorkshopAiLevel.RELAXED)<middle)
        assertTrue(middle<total(WorkshopAiLevel.EXPERT))
    }
}
