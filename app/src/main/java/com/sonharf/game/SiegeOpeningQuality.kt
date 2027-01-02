package com.sonharf.game

import java.util.Locale
import kotlin.random.Random

/**
 * Practice-only opening conditioning. Draws both racks and the remainder from the actual
 * finite bag; neither scoring, exchanges, future draws nor online game plans are changed.
 */
internal class SiegeOpeningQuality(dictionary: Set<String>, private val language: String) {
    private val english = language == "en"
    private val locale = if (english) Locale.ENGLISH else Locale.forLanguageTag("tr-TR")
    private val vowels = if (english) "AEIOU" else "AEIİOÖUÜ"
    private val bag = WordSiegeBoardSpec.canonicalBag(language)
    private val alphabet = bag.toSet()
    private val lowerAlphabet = bag.lowercase(locale).toSet()
    private val index = dictionary.asSequence()
        .filter { it.length in 2..7 && it.all(lowerAlphabet::contains) }
        .map { it.uppercase(locale) }.distinct().groupingBy { signature(it) }.eachCount()

    data class Coverage(val total: Int, val threePlus: Int, val fourPlus: Int) {
        val playable get() = total >= 12 && threePlus >= 4 && fourPlus >= 1
    }

    fun coverage(rack: String): Coverage {
        if (rack.length != 7 || rack.any { it !in alphabet }) return Coverage(0, 0, 0)
        val sorted = signature(rack)
        val seen = HashSet<String>()
        val lengths = IntArray(8)
        for (mask in 1..127) {
            val count = Integer.bitCount(mask)
            if (count < 2) continue
            val key = buildString {
                for (i in sorted.indices) if (mask and (1 shl i) != 0) append(sorted[i])
            }
            if (seen.add(key)) lengths[count] += index[key] ?: 0
        }
        return Coverage(lengths.sum(), (3..7).sumOf { lengths[it] }, (4..7).sumOf { lengths[it] })
    }

    fun balanced(rack: String): Boolean =
        rack.length == 7 && rack.count { it in vowels } in 2..4 &&
            rack.toSet().size >= 5 && rack.groupingBy { it }.eachCount().values.all { it <= 2 }

    /** Both seats have identical acceptance rules, and a bounded attempt never returns a poor deal. */
    fun deal(recent: Collection<String>, random: Random = Random.Default): String? {
        val excluded = recent.mapTo(hashSetOf()) { signature(it) }
        repeat(128) {
            val shuffled = bag.toList().shuffled(random).joinToString("")
            val player = shuffled.take(7)
            val rival = shuffled.substring(7, 14)
            val first = signature(player)
            val second = signature(rival)
            if (first == second || first in excluded || second in excluded ||
                !balanced(player) || !balanced(rival)) return@repeat
            val a = coverage(player)
            val b = coverage(rival)
            // Avoid seating one side with dramatically fewer possible opening words.
            if (a.playable && b.playable && maxOf(a.total, b.total) <= 3 * minOf(a.total, b.total)) return shuffled
        }
        return null
    }

    companion object {
        fun signature(rack: String) = rack.toCharArray().sorted().joinToString("")
    }
}
