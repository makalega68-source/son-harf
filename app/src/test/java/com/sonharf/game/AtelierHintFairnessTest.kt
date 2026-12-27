package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AtelierHintFairnessTest {
    @Test fun competitiveRoundAllowanceIsIndependentOfOwnership() {
        assertEquals(3,atelierRoundHintAllowance(true,0))
        assertEquals(3,atelierRoundHintAllowance(true,3))
        assertEquals(3,atelierRoundHintAllowance(true,100))
        assertEquals(0,atelierRoundHintAllowance(false,0))
        assertEquals(3,atelierRoundHintAllowance(false,3))
        assertFalse(atelierAllowsPurchasedHints(false))
        assertTrue(atelierAllowsPurchasedHints(true))
    }
    @Test fun purchasedAndBankedHintPathsHavePracticeOnlyGuard() {
        val source=File("src/main/java/com/sonharf/game/KelimeAtolyesiScreen.kt").readText()
        assertTrue(source.contains("if (!atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE) || buyingHint || hintBought"))
        assertTrue(source.contains("if (!atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE) || buyingHint || state?.over"))
        assertTrue(source.contains("val bankedHints = if (atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE))"))
        assertTrue(source.contains("canBuyHint = atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE)"))
    }
}
