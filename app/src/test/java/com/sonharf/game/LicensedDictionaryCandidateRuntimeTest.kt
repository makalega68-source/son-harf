package com.sonharf.game

import com.sonharf.game.data.SharedDictionaryService
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Runs only on the dated, separately attributed candidate supplied by the audit.
 * Never loads the legacy corpus or writes the active assets/database.
 */
class LicensedDictionaryCandidateRuntimeTest {
    @Test fun independentCandidateSupportsRealPracticeEngines() {
        val path=System.getenv("KELIME_CANDIDATE_WORDS")
        assumeTrue("Only the independent dictionary audit supplies this file",!path.isNullOrBlank())
        val file=File(requireNotNull(path))
        assertTrue(file.isFile)
        val words=file.readLines(Charsets.UTF_8).filter(String::isNotBlank).toSet()
        assertTrue(words.size>=50_000)
        assertTrue(words.all { SharedDictionaryService.hasValidShape(it,"tr") })
        val required=setOf("masa","kalem","kitap","ışık","deniz","nehir","çiçek","güneş","merak","orman","ağaç","yıldız","köprü")
        assertTrue(required.all { it in words })
        assertTrue(setOf("istanbul","ankara","izmir","mehmet","zeynep","ahmet","tbmm","tdk").none { it in words })
        SharedDictionaryService.installSnapshotForTests("tr",words)
        try {
            assertTrue(required.all { SharedDictionaryService.isValidWordBlocking(it,"tr") })
            assertFalse(SharedDictionaryService.isValidWordBlocking("zırpzzz","tr"))
            val racks=listOf("masakil","kalemir","ışıklaı","kitapçı","karaden","denizli","meraklı","sözleri","güzelim","ayrancı")
            for((index,rack) in racks.withIndex()) {
                for(level in WorkshopAiLevel.entries) {
                    val duel=WorkshopAiDuel(rack,"tr",words,level,seed=index.toLong()+71)
                    val hidden=duel.advance(30_000)
                    assertTrue(hidden.rival.isEmpty())
                    assertTrue(hidden.rivalWordCount>0)
                    val final=duel.advance(60_000)
                    assertTrue(final.finished)
                    assertTrue(final.rival.size>=5)
                    assertEquals(final.rival.size,final.rival.toSet().size)
                    assertTrue(final.rival.all { it in words && fitsWorkshopRack(it,rack) })
                    assertEquals(final.rival.sumOf { it.length*10 },final.rivalScore)
                }
            }
            for((index,rack) in listOf("MASAKİL","KALEMİR","KİTAPÇI").withIndex()) {
                val state=WordSiegePracticeEngine.newGame("tr",Random(index+45)).copy(botRack=rack,currentOwner=2)
                val move=requireNotNull(WordSiegePracticeEngine.bestBotMove(state))
                val (next,verified)=WordSiegePracticeEngine.applyMove(state,2,move.placements)
                assertTrue(next.moveCount>state.moveCount)
                assertTrue(verified.formedWords.all { SharedDictionaryService.isValidWordBlocking(it,"tr") })
            }
        } finally { SharedDictionaryService.clearForTests() }
    }
}
