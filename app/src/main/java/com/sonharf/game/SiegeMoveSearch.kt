package com.sonharf.game

import com.sonharf.game.data.WordSiegeCellDto

/** Immutable for a single board search. Exclude only windows that cannot possibly
 * connect. Actual adjacency, all cross words and the score are still checked by applyMove. */
internal class SiegeMoveSearch(private val board: List<WordSiegeCellDto>) {
    private val size = WordSiegeBoardSpec.Size
    private val occupied = BooleanArray(board.size) { board[it].letter != null }
    private val opening = occupied.none { it }
    private val contact = BooleanArray(board.size) { i ->
        if (opening) i == WordSiegeBoardSpec.CenterIndex
        else occupied[i] || i >= size && occupied[i-size] || i+size < board.size && occupied[i+size] ||
            i%size>0 && occupied[i-1] || i%size<size-1 && occupied[i+1]
    }
    private val cache = arrayOfNulls<IntArray>((size+1)*2)
    private val scratch = IntArray(size)
    fun starts(length: Int, horizontal: Boolean): IntArray {
        if (length !in 1..size) return IntArray(0)
        val key = length*2 + if(horizontal) 1 else 0
        cache[key]?.let { return it }
        val found = IntArray(board.size)
        val step = if(horizontal) 1 else size
        var n = 0
        for (i in board.indices) {
            if ((if (horizontal) i%size else i/size)+length>size) continue
            var connected=false
            var free=false
            for (j in 0 until length) {
                val cell = i+j*step
                connected = connected || contact[cell]
                free = free || !occupied[cell]
            }
            if (connected && free) found[n++]=i
        }
        return found.copyOf(n).also { cache[key]=it }
    }

    /** Avoid allocating a set and map on every rejected position. One slot per physical tile. */
    fun placements(rack:String,word:String,start:Int,horizontal:Boolean,requireOverlap:Boolean=false): Map<Int,Int>? {
        val step=if(horizontal) 1 else size
        var mask=0
        var overlap=false
        for (j in word.indices) {
            val existing=board[start+step*j].letter?.firstOrNull()
            if(existing!=null) {
                if(existing!=word[j]) return null
                scratch[j]=-1
                overlap=true
            } else {
                val slot=rack.indices.firstOrNull { rack[it]==word[j] && (mask and (1 shl it))==0 } ?: return null
                mask=mask or (1 shl slot)
                scratch[j]=slot
            }
        }
        if(mask==0 || requireOverlap && !opening && !overlap) return null
        val result=linkedMapOf<Int,Int>()
        for(j in word.indices) if(scratch[j]>=0) result[start+step*j]=scratch[j]
        return result
    }
}
