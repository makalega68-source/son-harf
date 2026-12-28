package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class AtelierRankedProofTest {
    private val plan = listOf(AtelierRankedSet("kalemir",3,5,"k"),AtelierRankedSet("kitapçı",3,5,"k"))
    private val proof = AtelierRankedProof("tr",plan) { it in setOf("kalem","ela","kitap","kat","masa","kellik") }

    @Test fun sameFixtureAsSqlAndExactScore() {
        var result=AtelierRankedResult()
        for(word in listOf("kalem","ELA","kitap","kat")){
            val next=proof.add(result,word)
            assertNull(next.reject)
            result=next.result
        }
        assertEquals(460,result.score)
        assertEquals(6,result.tasks)
        assertEquals(1,result.stage)
        assertEquals(7,result.mask)
        assertEquals(4,result.words.size)
    }
    @Test fun rejectsInvalidRackRepeatedLettersDedupAndFutureStage() {
        val start=AtelierRankedResult()
        for(word in listOf("masa","kellik","kat")){
            val checked=proof.add(start,word)
            assertEquals(AtelierRankedReject.RACK_MISMATCH,checked.reject)
            assertEquals(start,checked.result)
        }
        assertEquals(AtelierRankedReject.INVALID_WORD,proof.add(start,"xyz").reject)
        val first=proof.add(start,"kalem").result
        assertEquals(150,first.score)
        assertEquals(2,first.tasks)
        assertEquals(AtelierRankedReject.DUPLICATE,proof.add(first,"KALEM").reject)
    }
    @Test(expected=IllegalArgumentException::class) fun rejectsMalformedPlan() {
        AtelierRankedProof("tr",listOf(AtelierRankedSet("kalemir",1,5,"k"))){true}
    }
}
