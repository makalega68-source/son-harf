package com.sonharf.game

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SonHarfHintQualityTest {
    @Test fun familiarHintMustBeCanonicalAndUnused() {
        assertNull(MascotHints.pickWord("k", setOf("kalem"), emptySet(), emptySet(), Random(1)))
        assertEquals("kale", MascotHints.pickWord("k", setOf("kalem", "kule"),
            setOf("kale", "kule"), setOf("kule"), Random(2)))
        assertNull(MascotHints.pickWord("ğ", setOf("ğöl"), setOf("göl"), emptySet(), Random(3)))
        assertEquals("ışık", MascotHints.pickWord("ı", setOf("ışık"), setOf("ışık", "isim"), emptySet(), Random(4)))
        assertEquals("apple", MascotHints.pickWord("a", emptySet(), setOf("apple", "angle"),
            setOf("angle"), Random(5)))
    }

    @Test fun presentationFilterDoesNotReturnExcludedWord() {
        assertNull(MascotHints.pickWord("a", setOf("arm"), setOf("arm"), emptySet(), Random(4)) { false })
        assertEquals("ale", MascotHints.pickWord("a", setOf("arm"), setOf("arm", "ale"), emptySet(), Random(4)) { it != "arm" })
    }

    @Test fun onlineHintIsVerifiedBeforeAnyEntitlementIsConsumed() {
        val source = sequenceOf(File("src/main/java/com/sonharf/game/PremierWordDuelScreen.kt"),
            File("app/src/main/java/com/sonharf/game/PremierWordDuelScreen.kt")).first { it.isFile }.readText()
        val preparation = source.substringAfter("suspend fun safeHintText(): String?").substringBefore("fun hintNotAvailable()")
        assertTrue(preparation.contains("validateAuthoritative(candidate, matchLanguage)"))
        assertTrue(preparation.contains("turn != hintTurnKey"))
        assertTrue(preparation.contains("verified?.valid != true"))
        val free = source.substringAfter("fun askFreeHint()").substringBefore("var hintBought")
        val paid = source.substringAfter("fun buyHint()").substringBefore("val bankedHints")
        val banked = source.substringAfter("fun useBankedHint()").substringBefore("// Without a mascot")
        for ((section, consume) in listOf(free to "freeHintsUsed += 1",
                free to "claimLastLetterFairHint", paid to "GameHintBackend.buyHint", banked to "RewardPassState.useHint")) {
            val guard = section.indexOf("if (answer == null)")
            assertTrue(guard >= 0 && section.indexOf(consume) > guard)
            assertTrue(section.contains("return@launch"))
        }
    }
}
