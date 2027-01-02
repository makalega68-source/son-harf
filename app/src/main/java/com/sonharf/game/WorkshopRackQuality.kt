package com.sonharf.game

import kotlin.random.Random

/** Local practice only. Never changes server-issued ranked racks or daily replay seeds. */
internal class WorkshopRackQuality(dictionary: Set<String>, language: String) {
    private val alphabet = if (language == "en") "abcdefghijklmnopqrstuvwxyz" else "abcçdefgğhıijklmnoöprsştuüvyz"
    private val vowels = if (language == "en") "aeiou" else "aeıioöuü"
    // The caller supplies the canonical dictionary; use exactly its accepted spellings.
    private val counts = dictionary.asSequence()
        .filter { it.length in 3..7 && it.all { c -> c in alphabet } }
        .groupingBy { signature(it) }.eachCount()
    private val candidates = counts.keys.filter(::isBalanced).sorted()

    fun isBalanced(rack: String): Boolean =
        rack.length == 7 && rack.all { it in alphabet } && rack.count { it in vowels } in 2..4 &&
            rack.toSet().size >= 5 && rack.groupingBy { it }.eachCount().values.all { it <= 2 }

    internal data class Coverage(val total: Int, val short: Int, val long: Int, val seven: Int) {
        val meetsFloor: Boolean get() = total >= 20 && short >= 8 && long >= 5 && seven >= 1
    }

    fun coverage(rack: String): Coverage {
        if (rack.length != 7 || rack.any { it !in alphabet }) return Coverage(0, 0, 0, 0)
        val sorted = signature(rack)
        val subsets = HashSet<String>()
        val byLength = IntArray(8)
        for (mask in 1..127) {
            val length = Integer.bitCount(mask)
            if (length < 3) continue
            val key = buildString {
                for (i in sorted.indices) if ((mask and (1 shl i)) != 0) append(sorted[i])
            }
            if (subsets.add(key)) byLength[length] += counts[key] ?: 0
        }
        return Coverage(byLength.sum(), byLength[3] + byLength[4],
            byLength[5] + byLength[6] + byLength[7], byLength[7])
    }

    /** Distinct multisets, not merely a different display order. Fail closed if no rich rack exists. */
    fun next(recent: Collection<String>, random: Random = Random.Default,
        accept: (String) -> Boolean = { true }): String? {
        val blocked = recent.mapTo(HashSet<String>()) { signature(it) }
        for (candidate in candidates.shuffled(random)) {
            if (candidate !in blocked && coverage(candidate).meetsFloor && accept(candidate)) {
                return candidate.toList().shuffled(random).joinToString("")
            }
        }
        return null
    }

    companion object {
        const val HISTORY_LIMIT = 64
        fun signature(rack: String): String = rack.toCharArray().sorted().joinToString("")
        fun remember(recent: List<String>, rack: String): List<String> {
            val key = signature(rack)
            return (recent.filter { signature(it) != key } + key).takeLast(HISTORY_LIMIT)
        }
    }
}
