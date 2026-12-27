package com.sonharf.game

import kotlin.random.Random

internal object WordSiegeBoardSpec {
    // Keep the 15x15 storage contract for existing online matches. The playable identity is
    // differentiated through a custom territory-battle topology instead of a classic word-board layout.
    const val Size = 15
    const val CellCount = Size * Size
    const val RackSize = 7
    const val LastIndex = CellCount - 1
    const val CenterRow = Size / 2
    const val CenterColumn = Size / 2
    const val CenterIndex = CenterRow * Size + CenterColumn
    const val HorizontalDelta = 1
    const val VerticalDelta = Size

    // These compact codes are persisted/server-compatible scoring identifiers only.
    // They are never shown to players as classic 2H/3H/2K/3K bonus-square labels.
    const val CenterBonus = "4K"
    const val StarBonus = "3Y"
    const val StarBonusPoints = 25

    fun isValidIndex(index: Int): Boolean = index in 0 until CellCount
    fun row(index: Int): Int = index / Size
    fun column(index: Int): Int = index % Size
    fun index(row: Int, column: Int): Int = row * Size + column

    fun bonusAt(index: Int): String? {
        if (!isValidIndex(index)) return null
        if (index == CenterIndex) return CenterBonus
        val row = row(index)
        val column = column(index)
        return when {
            row to column in SiegeMajorZones -> "3K"
            row to column in SiegeWatchZones -> "3H"
            row to column in SiegeFortZones -> "2K"
            row to column in SiegeTacticalZones -> "2H"
            else -> null
        }
    }

    /**
     * Returns the layout for a newly-created Kelime Tahtı arena. Existing matches remain safe
     * because their persisted cells continue to carry their own scoring identifiers.
     */
    fun newGameBonuses(random: Random = Random.Default): List<String?> {
        val bonuses = MutableList<String?>(CellCount) { index -> bonusAt(index) }
        val candidates = (0 until CellCount).filter { index ->
            index != CenterIndex && bonuses[index] == null
        }
        if (candidates.isNotEmpty()) {
            bonuses[candidates[random.nextInt(candidates.size)]] = StarBonus
        }
        return bonuses
    }

    /** Player-facing in-cell label: short bonus tags (HB² = letter bonus ×2, KB³ = word bonus ×3). */
    fun displayBonusLabel(bonus: String?, turkish: Boolean = true): String = when (bonus) {
        "2H" -> "HB²"
        "3H" -> "HB³"
        "2K" -> "KB²"
        "3K" -> "KB³"
        // The centre cell shows only its picture.
        CenterBonus -> ""
        StarBonus -> "+25"
        else -> ""
    }

    fun bonusLongName(bonus: String?, turkish: Boolean): String = when (bonus) {
        "2H" -> if (turkish) "Harf Bonus ×2" else "Letter Bonus ×2"
        "3H" -> if (turkish) "Harf Bonus ×3" else "Letter Bonus ×3"
        "2K" -> if (turkish) "Kelime Bonus ×2" else "Word Bonus ×2"
        "3K" -> if (turkish) "Kelime Bonus ×3" else "Word Bonus ×3"
        CenterBonus -> if (turkish) "Başlangıç ×4" else "Start ×4"
        StarBonus -> if (turkish) "Yıldız +25" else "Star +25"
        else -> ""
    }

    fun canonicalBag(language: String): String = if (language.lowercase() == "en") {
        buildString {
            append('E'.toString().repeat(12)); append('A'.toString().repeat(9)); append('I'.toString().repeat(9)); append('O'.toString().repeat(8))
            append('N'.toString().repeat(6)); append('R'.toString().repeat(6)); append('T'.toString().repeat(6)); append('L'.toString().repeat(4))
            append('S'.toString().repeat(4)); append('U'.toString().repeat(4)); append('D'.toString().repeat(4)); append('G'.toString().repeat(3))
            append('B'.toString().repeat(2)); append('C'.toString().repeat(2)); append('M'.toString().repeat(2)); append('P'.toString().repeat(2))
            append('F'.toString().repeat(2)); append('H'.toString().repeat(2)); append('V'.toString().repeat(2)); append('W'.toString().repeat(2))
            append('Y'.toString().repeat(2)); append("KJXQZ")
        }
    } else {
        buildString {
            append('A'.toString().repeat(12)); append('B'.toString().repeat(2)); append('C'.toString().repeat(2)); append('Ç'.toString().repeat(2))
            append('D'.toString().repeat(2)); append('E'.toString().repeat(8)); append("FGĞH"); append('I'.toString().repeat(4))
            append('İ'.toString().repeat(7)); append('J'); append('K'.toString().repeat(7)); append('L'.toString().repeat(7))
            append('M'.toString().repeat(4)); append('N'.toString().repeat(5)); append('O'.toString().repeat(3)); append("ÖP")
            append('R'.toString().repeat(6)); append('S'.toString().repeat(3)); append('Ş'.toString().repeat(2)); append('T'.toString().repeat(5))
            append('U'.toString().repeat(3)); append('Ü'.toString().repeat(2)); append('V'); append('Y'.toString().repeat(2)); append('Z'.toString().repeat(2))
        }
    }

    fun shuffledBag(language: String, random: Random = Random.Default): String =
        canonicalBag(language).toMutableList().apply { shuffle(random) }.joinToString("")

    private fun openingVowels(language: String) = if (language.equals("en", true)) "AEIOU" else "AEIİOÖUÜ"
    private fun openingWords(language: String) = if (language.equals("en", true))
        listOf("AN","AT","IN","ON","TO","IS","IT","AS","BE","BY","DO","GO","HE","IF","ME","MY","NO","OF","OR","SO","UP","US","WE")
    else listOf("AD","AK","AL","AN","AR","AS","AT","AV","AY","AZ","EL","EV","İL","İP","İŞ","İZ","OK","OT","SU","UN","ÜN")

    private fun containsOpeningWord(rack: String, language: String): Boolean =
        openingWords(language).any { word ->
            val first = rack.indexOf(word[0])
            first >= 0 && (if (word[0] == word[1]) rack.indexOf(word[1], first + 1) >= 0 else word[1] in rack)
        }

    internal fun healthyOpeningRack(rack: String, language: String): Boolean =
        rack.length == RackSize && rack.count { it in openingVowels(language) } in 2..5 &&
            containsOpeningWord(rack, language)

    /** Only new games. Both opening racks are conditioned equally; no tile is created or lost.
     * The rest of the bag, subsequent draws, exchanges and existing matches stay unchanged. */
    fun openingDeal(language: String, random: Random = Random.Default): String {
        repeat(64) {
            val shuffled = shuffledBag(language, random)
            if (healthyOpeningRack(shuffled.take(RackSize), language) &&
                healthyOpeningRack(shuffled.drop(RackSize).take(RackSize), language)) return shuffled
        }
        // Bounded fallback for exceptionally unlucky shuffles. Seed an ordinary two-letter
        // opening in each rack and fill the rest from the very same finite bag.
        val pool = canonicalBag(language).toMutableList().apply { shuffle(random) }
        val vowels = openingVowels(language)
        fun deal(): String {
            val word = openingWords(language).shuffled(random).first { candidate ->
                val remaining = pool.toMutableList()
                candidate.all { remaining.remove(it) }
            }
            val rack = word.toMutableList()
            word.forEach { check(pool.remove(it)) }
            while (rack.count { it in vowels } < 2) rack.add(pool.removeAt(pool.indexOfFirst { it in vowels }))
            while (rack.count { it !in vowels } < 2) rack.add(pool.removeAt(pool.indexOfFirst { it !in vowels }))
            while (rack.size < RackSize) rack.add(pool.removeAt(0))
            return rack.shuffled(random).joinToString("")
        }
        val racks = listOf(deal(), deal()).shuffled(random)
        return racks.joinToString("") + pool.joinToString("")
    }

    /** High-value siege lanes: deliberately avoid the classic corner and mid-edge pattern. */
    private val SiegeMajorZones = setOf(
        1 to 7, 7 to 1, 7 to 13, 13 to 7,
    )

    /** Watch points on a wider outer ring so ×3 letters create contested approach lanes. */
    private val SiegeWatchZones = setOf(
        2 to 3, 2 to 11, 3 to 2, 3 to 12,
        11 to 2, 11 to 12, 12 to 3, 12 to 11,
    )

    /** Fort positions split between the crown ring and four diagonal staging points. */
    private val SiegeFortZones = setOf(
        4 to 4, 4 to 10, 10 to 4, 10 to 10,
        6 to 6, 6 to 8, 8 to 6, 8 to 8,
    )

    /** Tactical ×2 letters spread across edge approaches and central attack lanes. */
    private val SiegeTacticalZones = setOf(
        1 to 4, 1 to 10, 4 to 1, 4 to 13,
        10 to 1, 10 to 13, 13 to 4, 13 to 10,
        3 to 7, 7 to 3, 7 to 11, 11 to 7,
    )
}
