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
    @Test fun rankedEnginePreservesRackUntilAllTasksAndMatchesProof() {
        val engine=KelimeAtolyesiEngine(setOf("kalem","ela","kitap","kat","masa"),"tr")
        var state=engine.newRankedRound(60,plan)
        val rack=state.pool
        fun play(word:String):AtelierSubmit {
            var picked=state
            for(c in word) {
                val tile=picked.pool.first{it.letter==c && it.id !in picked.picked}
                picked=picked.pick(tile.id)
            }
            return engine.submit(picked).also{assertNull(it.reject);state=it.state}
        }
        val first=play("kalem")
        assertEquals(rack,state.pool)
        assertTrue(first.freshTiles.isEmpty())
        assertEquals(150,state.score)
        val second=play("ela")
        assertEquals(7,second.freshTiles.size)
        assertEquals("kitapçı",state.pool.joinToString(""){it.letter.toString()})
        assertEquals(2,state.taskSet)
        play("kitap");play("kat")
        assertEquals(460,state.score)
        assertEquals(6,state.completedTasks)
        assertTrue(state.everySetDone)
    }
}
