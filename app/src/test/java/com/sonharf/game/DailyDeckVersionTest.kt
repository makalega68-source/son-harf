package com.sonharf.game

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DailyDeckVersionTest {
    @Test fun historicalProgressAlwaysRetainsOriginalVersion() {
        assertEquals(1, dailyDeckVersion("2026-12-31", null, false))
        assertEquals(2, dailyDeckVersion(DAILY_DECK_V2_START, null, false))
        assertEquals(1, dailyDeckVersion(DAILY_DECK_V2_START, null, true))
        assertEquals(1, dailyDeckVersion(DAILY_DECK_V2_START, 1, false))
        assertEquals(2, dailyDeckVersion(DAILY_DECK_V2_START, 2, true))
        for (english in listOf(false, true)) for (mode in DailyWordEvent.entries) {
            val oldDay = "2026-12-27"
            assertEquals(dailyEventWords(oldDay, english, mode, 1), dailyEventWords(oldDay, english, mode))
        }
    }

    @Test fun newSixteenDayCycleHas240DistinctCluesPerLanguage() {
        for (english in listOf(false, true)) {
            val start = LocalDate.parse(DAILY_DECK_V2_START)
            val seen = mutableSetOf<String>()
            for (offset in 0L until 16L) {
                val day = start.plusDays(offset).toString()
                val today = DailyWordEvent.entries.flatMap { mode ->
                    val hand = dailyEventWords(day, english, mode)
                    assertEquals(5, hand.size)
                    assertEquals(hand, dailyEventWords(day, english, mode))
                    assertTrue(hand.zipWithNext().all { (a, b) -> a.word.length <= b.word.length })
                    hand
                }
                assertEquals(15, today.map { it.word }.distinct().size)
                for (entry in today) {
                    assertTrue("Repeated ${entry.word}", seen.add(entry.word))
                    assertTrue(entry.clue.isNotBlank())
                    assertTrue("Unsupported puzzle length: ${entry.word}", entry.word.length in 3..8)
                    assertTrue(entry.word.all { it in if (english) "ABCDEFGHIJKLMNOPQRSTUVWXYZ" else "ABCÇDEFGĞHIİJKLMNOÖPRSŞTUÜVYZ" })
                }
            }
            assertEquals(240, seen.size)
            val last = DailyWordEvent.entries.flatMap { dailyEventWords(start.plusDays(15).toString(), english, it) }.map { it.word }.toSet()
            val next = DailyWordEvent.entries.flatMap { dailyEventWords(start.plusDays(16).toString(), english, it) }.map { it.word }.toSet()
            assertTrue(last.intersect(next).isEmpty())
        }
    }
}
