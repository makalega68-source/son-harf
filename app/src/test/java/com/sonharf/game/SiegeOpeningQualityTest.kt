package com.sonharf.game

import java.io.File
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SiegeOpeningQualityTest {
    private fun dictionary(language: String): Set<String> =
        sequenceOf(File("src/main/assets/dictionary/$language.txt"), File("app/src/main/assets/dictionary/$language.txt"))
            .first { it.isFile }.readLines().toSet()

    @Test fun richOpeningBothSeatsConservesEveryTileAndAvoidsRecentRacks() {
        for (language in listOf("tr", "en")) {
            val locale = if (language == "en") Locale.ENGLISH else Locale.forLanguageTag("tr-TR")
            val words = dictionary(language)
            val canonicalBag = WordSiegeBoardSpec.canonicalBag(language)
            val alphabet = canonicalBag.lowercase(locale).toSet()
            val upper = words.filter { it.length in 2..7 && it.all(alphabet::contains) }
                .map { it.uppercase(locale) }.toSet()
            val bag = canonicalBag.toList().sorted()
            val quality = SiegeOpeningQuality(words, language)
            var history = emptyList<String>()
            val random = Random(53295)
            repeat(150) {
                val deal = checkNotNull(quality.deal(history, random))
                assertEquals(bag, deal.toList().sorted())
                val racks = listOf(deal.take(7), deal.substring(7, 14))
                val coverages = racks.map { rack ->
                    assertTrue(quality.balanced(rack))
                    assertFalse(SiegeOpeningQuality.signature(rack) in history)
                    val options = upper.filter { fitsWorkshopRack(it, rack) }
                    val coverage = quality.coverage(rack)
                    assertEquals(options.size, coverage.total)
                    assertEquals(options.count { it.length >= 3 }, coverage.threePlus)
                    assertEquals(options.count { it.length >= 4 }, coverage.fourPlus)
                    assertTrue(coverage.playable)
                    coverage
                }
                assertNotEquals(SiegeOpeningQuality.signature(racks[0]), SiegeOpeningQuality.signature(racks[1]))
                assertTrue(coverages.maxOf { it.total } <= 3 * coverages.minOf { it.total })
                val state = WordSiegePracticeEngine.newGame(language, random, verifiedDeal = deal)
                assertEquals(racks[0], state.playerRack)
                assertEquals(racks[1], state.botRack)
                assertEquals(deal.drop(14), state.bag)
                history = WorkshopRackQuality.remember(history, racks[0])
            }
        }
    }

    @Test fun insufficientDictionaryOrCorruptDealCannotStartPractice() {
        assertNull(SiegeOpeningQuality(setOf("an", "at"), "en").deal(emptyList(), Random(4)))
        assertEquals(0, SiegeOpeningQuality(setOf("ßa"), "en").coverage("ASSBCDE").total)
        assertThrows(IllegalArgumentException::class.java) {
            WordSiegePracticeEngine.newGame("tr", verifiedDeal = "ABCD")
        }
    }
}
