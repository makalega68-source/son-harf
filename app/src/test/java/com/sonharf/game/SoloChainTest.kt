package com.sonharf.game

import com.sonharf.game.data.SharedDictionaryService
import org.junit.Assert.*
import org.junit.Test

class SoloChainTest {
    private val dictionary = setOf("balık", "kalem", "masa", "ak", "incir", "ılık", "dağ", "koş", "çay", "çek")
    private fun reject(word: String, last: String = "balık") =
        SoloChain.check(word, listOf(last), "tr", dictionary, 60_000L, 1_000L)

    @Test fun followsTheLastLetterAndUsesTheDictionary() {
        assertNull(reject("kalem"))
        assertEquals(SoloChain.Error.SHAPE, reject("k"))
        assertEquals(SoloChain.Error.START, reject("masa"))
        assertEquals(SoloChain.Error.UNKNOWN, reject("ksss"))
        assertEquals(SoloChain.Error.ENDING, reject("dağ", "ad"))
        assertEquals(SoloChain.Error.REPEAT,
            SoloChain.check("kalem", listOf("kalem","masa","ak"), "tr", dictionary, 60_000, 3_000))
    }

    @Test fun turkishDottedAndDotlessLettersRemainDistinct() {
        assertNull(reject(SharedDictionaryService.normalize("İNCİR","tr"), "kedi"))
        assertNull(reject(SharedDictionaryService.normalize("ILIK","tr"), "sarı"))
        assertEquals(SoloChain.Error.START, reject("incir", "sarı"))
        assertNull(SoloChain.check("crown", listOf("music"), "en", setOf("crown"), 60_000, 2_000))
    }

    @Test fun expiresBeforeAcceptanceEvenIfAFrameWasSkipped() {
        assertEquals(60, SoloChain.remaining(80_000,20_000))
        assertEquals(1, SoloChain.remaining(80_000,79_999))
        assertEquals(0, SoloChain.remaining(80_000,80_000))
        assertEquals(0, SoloChain.remaining(80_000,130_000))
        assertNull(SoloChain.check("kalem", listOf("balık"), "tr", dictionary, 60_000, 59_999))
        assertEquals(SoloChain.Error.EXPIRED,
            SoloChain.check("kalem", listOf("balık"), "tr", dictionary, 60_000, 60_000))
    }
}
