package com.sonharf.game

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class WorkshopRackQualityTest {
    private fun dictionary(language: String): Set<String> =
        sequenceOf(File("src/main/assets/dictionary/$language.txt"), File("app/src/main/assets/dictionary/$language.txt"))
            .first { it.isFile }.readLines().toSet()

    @Test fun richDistinctRacksInBothLanguagesAcrossHundredsOfRounds() {
        for (language in listOf("tr", "en")) {
            val words = dictionary(language)
            val generator = WorkshopRackQuality(words, language)
            val random = Random(9107)
            var history = emptyList<String>()
            repeat(300) {
                val rack = checkNotNull(generator.next(history, random))
                val key = WorkshopRackQuality.signature(rack)
                assertFalse(key in history)
                val coverage = generator.coverage(rack)
                assertTrue("$language $rack $coverage", coverage.meetsFloor)
                // Independent brute force oracle including repeated-letter counts.
                val options = words.filter { it.length in 3..7 && fitsWorkshopRack(it, rack) }
                assertEquals(options.size, coverage.total)
                assertEquals(options.count { it.length in 3..4 }, coverage.short)
                assertEquals(options.count { it.length in 5..7 }, coverage.long)
                assertEquals(options.count { it.length == 7 }, coverage.seven)
                history = WorkshopRackQuality.remember(history, rack)
                assertTrue(history.size <= WorkshopRackQuality.HISTORY_LIMIT)
            }
        }
    }

    @Test fun practiceRefillsAndTaskSetsStayRichAndPlayable() {
        for (language in listOf("tr", "en")) {
            val words = dictionary(language)
            val engine = KelimeAtolyesiEngine(words, language, Random(731))
            val quality = WorkshopRackQuality(words, language)
            var history = emptyList<String>()
            repeat(4) {
                var state = engine.newPracticeRound(300, history)
                repeat(18) {
                    val letters = state.pool.map { it.letter }
                    val rack = letters.joinToString("")
                    val key = WorkshopRackQuality.signature(rack)
                    assertFalse("$language repeated rack: $rack", key in history)
                    assertTrue("$language unbalanced rack: $rack", quality.isBalanced(rack))
                    val options = engine.formable(letters, state.words.toSet())
                    assertTrue("$language $rack: only ${options.size} unplayed words", options.size >= 20)
                    assertTrue(options.count { it.length in 3..4 } >= 8)
                    assertTrue(options.count { it.length in 5..7 } >= 5)
                    assertTrue(options.any { it.length == 7 })
                    assertTrue(engine.solvable(letters, state.tasks, state.words.toSet()))
                    val open = state.tasks.filterNot { it.done }
                    val word = options.maxBy { candidate -> open.count { it.matches(candidate) } }
                    val remaining = state.pool.toMutableList()
                    for (letter in word) {
                        val tile = remaining.first { it.letter == letter }
                        state = state.pick(tile.id)
                        remaining.remove(tile)
                    }
                    val result = engine.submit(state)
                    assertNull(result.reject)
                    assertEquals(word, result.word)
                    assertTrue(result.gained > 0)
                    history = WorkshopRackQuality.remember(history, rack)
                    state = result.state
                }
                history = WorkshopRackQuality.remember(history, state.pool.joinToString("") { it.letter.toString() })
            }
        }
    }

    @Test fun sparseDictionaryFailsClosedAndAnagramsAreTheSameHistoryKey() {
        val tiny = WorkshopRackQuality(setOf("retails","rail","tea"), "en")
        assertNull(tiny.next(emptyList(), Random(1)))
        assertEquals(listOf("aeilrst"), WorkshopRackQuality.remember(listOf("retails"), "realist"))
        assertEquals(0, tiny.coverage("invalid!").total)
    }

    @Test fun localPracticeStartsWithRealSolvableTasksAndDoesNotChangeDailyReplay() {
        for (language in listOf("tr", "en")) {
            val words = dictionary(language)
            val engine = KelimeAtolyesiEngine(words, language, Random(31))
            val seed = KelimeAtolyesiEngine.dailySeed(language, "2027-01-02")
            engine.reseed(seed)
            val dailyBefore = engine.newRound()
            val quality = WorkshopRackQuality(words, language)
            val practice = engine.newPracticeRound(60, emptyList())
            val rack = practice.pool.joinToString("") { it.letter.toString() }
            assertTrue(quality.coverage(rack).meetsFloor)
            assertTrue(engine.solvable(practice.pool.map { it.letter }, practice.tasks, emptySet()))
            engine.reseed(seed)
            assertEquals(dailyBefore, engine.newRound())
        }
    }
}
