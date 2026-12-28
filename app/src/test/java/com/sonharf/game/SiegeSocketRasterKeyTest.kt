package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test
import com.sonharf.game.data.WordSiegeCellDto

class SiegeSocketRasterKeyTest {
    @Test fun committedOwnershipIsNotARasterInvalidation() {
        val a=List(WordSiegeBoardSpec.CellCount){i->WordSiegeCellDto(bonus=WordSiegeBoardSpec.bonusAt(i))}.toMutableList()
        val idx=WordSiegeBoardSpec.CenterIndex
        a[idx]=a[idx].copy(letter="A",owner=1)
        val b=a.toMutableList().apply { this[idx]=this[idx].copy(owner=2,bonusUsed=true) }
        assertEquals(siegeSocketLayout(a),siegeSocketLayout(b))
        b[idx]=b[idx].copy(letter=null)
        assertNotEquals(siegeSocketLayout(a),siegeSocketLayout(b))
    }
    @Test fun consumedBonusAndLetterPlacementInvalidateOnlyRelevantSocket() {
        val a=List(WordSiegeBoardSpec.CellCount){i->WordSiegeCellDto(bonus=WordSiegeBoardSpec.bonusAt(i))}
        val i=WordSiegeBoardSpec.CenterIndex
        val b=a.toMutableList().apply { this[i]=this[i].copy(bonusUsed=true) }
        val before=siegeSocketLayout(a);val after=siegeSocketLayout(b)
        assertEquals(listOf(i),before.indices.filter{before[it]!=after[it]})
        assertEquals(SiegeSocketTile(false,null),after[i])
    }
}
