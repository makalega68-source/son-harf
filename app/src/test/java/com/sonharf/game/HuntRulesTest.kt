package com.sonharf.game

import com.sonharf.game.data.DailyCipherStatusDto
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class HuntRulesTest {
    @Test fun repeatedLettersConsumeOnlyRemainingCopies() {
        assertEquals("GGXXX", HuntRules.mark("KALEM", "KAKAO"))
        assertEquals("XGXXX", HuntRules.mark("KALEM", "AAAAA"))
        assertEquals("YGGGX", HuntRules.mark("LABCA", "AABCB"))
        assertEquals("GGGGG", HuntRules.mark("İNCİR", "İNCİR"))
        assertEquals("IİIİ", HuntRules.upper("ıiIİ", "tr"))
    }
    @Test fun exactKeySurvivesSubsequentMisses() {
        val marks = HuntRules.keyMarks(listOf("KAKAO", "KALEM"), listOf("GGXXX", "GXXXX"), "tr")
        assertEquals('G', marks['A'])
        assertEquals('X', marks['O'])
    }
    @Test fun everyLocalAnswerIsPlayableOnBothKeyboards() {
        for (lang in listOf("tr", "en")) {
            val prompts = HuntRules.pool(lang)
            val words = File("src/main/assets/dictionary/$lang.txt").readLines()
                .map { HuntRules.upper(it, lang) }.toSet()
            assertTrue(prompts.size >= 60)
            assertEquals(prompts.size, prompts.distinct().size)
            assertTrue(prompts.all { it.length == 5 && it in words && HuntRules.mark(it, it) == "GGGGG" })
        }
    }
    @Test fun sharesOnlyMarks() {
        val text = cipherShareText(DailyCipherStatusDto("2026-12-21","tr",1,
            guesses = listOf("KALEM"), feedbacks = listOf("GGGGG"), answer = "KALEM", won = true, finished = true))
        assertFalse(text.contains("KALEM"))
        assertTrue(text.contains("🟩🟩🟩🟩🟩") && text.contains("1/6"))
    }
}
