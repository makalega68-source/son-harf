package com.sonharf.game

/** A common server clock mapped to the local monotonic clock, not the phone wall clock. */
internal data class PremierFinalClock(val prepMs: Long, val playMs: Long, val receivedAt: Long) {
    fun at(now: Long): Pair<Long, Long> {
        val elapsed = (now - receivedAt).coerceAtLeast(0L)
        val preparation = (prepMs - elapsed).coerceAtLeast(0L)
        val play = (playMs - (elapsed - prepMs).coerceAtLeast(0L)).coerceAtLeast(0L)
        return preparation to play
    }
    fun isOpenAt(now: Long): Boolean {
        val (prep, play) = at(now)
        return now >= receivedAt && prep == 0L && play > 0L
    }
    companion object {
        fun fromServer(prepMs: Long, playMs: Long, requestAt: Long, responseAt: Long): PremierFinalClock =
            PremierFinalClock(prepMs.coerceIn(0L, 10_000L), playMs.coerceIn(0L, 10_000L),
                responseAt - ((responseAt - requestAt) / 2).coerceIn(0L, 750L))
    }
}
internal fun premierFinalSeconds(milliseconds: Long): Int =
    ((milliseconds.coerceIn(0L, 10_000L) + 999L) / 1000L).toInt()
