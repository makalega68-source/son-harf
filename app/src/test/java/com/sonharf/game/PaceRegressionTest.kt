package com.sonharf.game

import com.sonharf.game.data.LastLetterDailyRun
import com.sonharf.game.data.SharedDictionaryService
import com.sonharf.game.data.WordSiegeCellDto
import org.junit.Assert.*
import org.junit.Test

class PaceRegressionTest {
    @Test fun tenSecondBreakEndsWhereTheTurnBegins() {
        for (second in 0..10) {
            assertEquals(second, premierPreparationSeconds(15000L + second * 1000L, true))
        }
        assertEquals(1, premierPreparationSeconds(15001, true))
        assertEquals(0, premierPreparationSeconds(25000, false))
        assertEquals(0, premierPreparationSeconds(-5, true))
    }

    @Test fun wordAndRoomCanArriveInEitherOrder() {
        val first = listOf("KALEM")
        val next = first + "MASA"
        assertEquals(first, stableDuelWords(first, next, 1, 1))
        assertEquals(first, stableDuelWords(first, first, 2, 2))
        assertEquals(next, stableDuelWords(first, next, 2, 2))
        assertEquals(next, stableDuelWords(next, first, 2, 2))
        assertEquals(next, stableDuelWords(next, next, 2, 0))
    }

    @Test fun aDelayedDailyRefreshCannotUndoSubmissionOrFinish() {
        val run = LastLetterDailyRun(id="a", day="2026-12-26", language="tr", startWord="elma",
            serverNow="2026-12-26T11:00:00Z")
        val played = run.copy(words=listOf("arı"))
        assertTrue(dailyStateCanAdvance(run, played))
        assertFalse(dailyStateCanAdvance(played, run))
        assertFalse(dailyStateCanAdvance(played.copy(finished=true), played))
        assertTrue(dailyStateCanAdvance(played, run.copy(day="2026-12-27")))
    }

    @Test fun candidateSearchUsesTheSealAndDistinctPhysicalTiles() {
        val search = SiegeMoveSearch(List(225) { WordSiegeCellDto() })
        for (horizontal in listOf(true, false)) {
            val starts = search.starts(5, horizontal)
            assertEquals(5, starts.size)
            assertNull(search.placements("KALEM", "KALAN", starts.first(), horizontal))
            assertEquals(5, search.placements("KALAN", "KALAN", starts.first(), horizontal)!!.values.toSet().size)
        }
        assertTrue(SharedDictionaryService.matchesPracticeRack("kalan", "kaln"))
        assertFalse(SharedDictionaryService.matchesPracticeRack("kalan", "kal"))
    }

    @Test fun framePercentilesIgnoreIdleAndRequireEnoughSamples() {
        val window = FrameWindow()
        window.add(0, 0)
        repeat(28) { window.add(14_000_000L, 0) }
        assertNull(window.summary())
        repeat(2) { window.add(170_000_000L, 0) }
        assertTrue(window.summary()!!.contains("p50 14 ms"))
        assertTrue(window.summary()!!.contains("p95 170 ms"))
    }

    @Test fun batchSearchKeepsEachRacksOwnCandidates() {
        val dictionary = listOf("apple", "apply", "ale", "lamp", "lampoon", "plate", "tape")
        try {
            SharedDictionaryService.installSnapshotForTests("en", dictionary)
            val racks = listOf("aple","aplet","lmp", "zzzzz")
            val groups = SharedDictionaryService.practiceCandidates("en", racks, 180)
            racks.forEachIndexed { i, rack ->
                val expected = dictionary.filter { word ->
                    val left = rack.toMutableList()
                    word.count { !left.remove(it) } <= 1
                }.map { it.uppercase() }.sortedWith(compareByDescending<String> { it.length }.thenBy { it })
                assertEquals(expected, groups[i])
            }
        } finally {
            SharedDictionaryService.clearForTests()
        }
    }

    @Test fun closeoutStrengthDoesNotDependOnWhoIsAhead() {
        val game = WordSiegePracticeState(List(225) { WordSiegeCellDto() }, "E", "KALEM", "KİTAP", moveCount=28)
        fun strength(state: WordSiegePracticeState, won: Boolean) =
            WordSiegePracticeEngine.botTargetPercentile(state, 1100, 12, 12, won)
        val ahead = game.copy(botWordScore=36)
        val behind = game.copy(playerWordScore=36)
        for (won in listOf(true,false)) assertEquals(strength(ahead,won),strength(behind,won))
        assertTrue(strength(game,false) - strength(game,true) <= 6)
    }
}
