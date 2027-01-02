package com.sonharf.game

import kotlin.random.Random

internal enum class WorkshopAiLevel(val minDelay: Long, val maxDelay: Long) {
    RELAXED(5_500, 8_500), BALANCED(3_500, 6_000), EXPERT(2_200, 4_000),
}

internal enum class WorkshopAiReject { NOT_STARTED, ROUND_OVER, TOO_SHORT, LETTERS, DICTIONARY, DUPLICATE }
internal data class WorkshopAiView(
    val mine: List<String>, val rival: List<String>, val rivalWordCount: Int,
    val mineScore: Int, val rivalScore: Int, val finished: Boolean, val elapsed: Long,
)

/** A computer opponent whose vocabulary and timing are fixed before the player types anything. */
internal class WorkshopAiDuel(
    letters: String,
    val language: String,
    dictionary: Set<String>,
    val level: WorkshopAiLevel = WorkshopAiLevel.BALANCED,
    seed: Long = Random.nextLong(),
    val durationMillis: Long = 60_000L,
    botMayUse: (String) -> Boolean = { true },
) {
    val letters = CircuitRules.normalize(letters, language)
    private val allowed = buildSet<String> {
        // Stream the lexicon once. Seven slots fit in a bit mask, including duplicate letters.
        for (raw in dictionary) {
            if (raw.length !in 3..7 && raw.all { it.isLetter() }) continue
            val value = CircuitRules.normalize(raw, language)
            if (value.length in 3..7 && fitsWorkshopRack(value, this@WorkshopAiDuel.letters)) add(value)
        }
    }
    private val mine = linkedSetOf<String>()
    private val rival = linkedSetOf<String>()
    private var elapsed = 0L
    private var next = 0
    private val plan: List<Pair<Long, String>>

    init {
        require(letters.length == 7 && durationMillis > 0)
        require(allowed.isNotEmpty())
        val random = Random(seed)
        // Rank once before play. A short, familiar-looking word can occur between
        // long finds, even on Expert. No response to or inspection of the player's picks.
        // Bot presentation restrictions do not remove any player's valid dictionary word.
        val candidates = allowed.filter(botMayUse).sorted().map { word ->
            val preference = when (level) {
                WorkshopAiLevel.RELAXED -> -word.length * 3
                WorkshopAiLevel.BALANCED -> -kotlin.math.abs(5 - word.length)
                WorkshopAiLevel.EXPERT -> word.length * 2
            }
            word to (preference + random.nextInt(12))
        }.sortedByDescending { it.second }.map { it.first }
        var at = 0L
        plan = buildList {
            for (word in candidates) {
                at += workshopFindDelay(level,word.length,size,random)
                if (at >= durationMillis) break
                add(at to word)
            }
        }
    }

    /** Uses elapsed time, so backgrounding cannot stop the opponent or buy extra seconds. */
    fun advance(toMillis: Long): WorkshopAiView {
        elapsed = maxOf(elapsed, toMillis.coerceIn(0L, durationMillis))
        while (next < plan.size && plan[next].first <= elapsed) rival.add(plan[next++].second)
        return view()
    }

    fun submit(raw: String, atMillis: Long): WorkshopAiReject? {
        if (atMillis < 0) return WorkshopAiReject.NOT_STARTED
        advance(atMillis)
        if (elapsed >= durationMillis) return WorkshopAiReject.ROUND_OVER
        val word = CircuitRules.normalize(raw, language)
        if (word.length < 3) return WorkshopAiReject.TOO_SHORT
        if (word.length > 7 || !CircuitRules.fits(word, letters, language)) return WorkshopAiReject.LETTERS
        if (word !in allowed) return WorkshopAiReject.DICTIONARY
        if (!mine.add(word)) return WorkshopAiReject.DUPLICATE
        return null
    }

    fun view(): WorkshopAiView {
        val finished = elapsed >= durationMillis
        return WorkshopAiView(
            mine.toList(), if (finished) rival.toList() else emptyList(), rival.size,
            if (finished) CircuitRules.uniqueScore(mine, rival, language) else mine.sumOf { it.length * 10 },
            if (finished) CircuitRules.uniqueScore(rival, mine, language) else -1,
            finished, elapsed,
        )
    }
}

internal fun fitsWorkshopRack(normalizedWord: String, rack: String): Boolean {
    if (rack.length != 7 || normalizedWord.length > 7) return false
    var used = 0
    for (ch in normalizedWord) {
        val at = rack.indices.firstOrNull { rack[it] == ch && used and (1 shl it) == 0 } ?: return false
        used = used or (1 shl at)
    }
    return true
}

/** Extra search time for longer words and one short pause every four finds. */
internal fun workshopFindDelay(level:WorkshopAiLevel,length:Int,found:Int,random:Random):Long {
    val typing=(length.coerceIn(3,7)-3)*180L
    val pause=if(found>0 && found%4==0) random.nextLong(650L,1251L) else 0L
    return random.nextLong(level.minDelay,level.maxDelay+1)+typing+pause
}
