package com.sonharf.game

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Immutable server-selected rack and three tasks. Practice keeps its existing refill engine. */
@Serializable
internal data class AtelierRankedSet(
    val rack: String,
    @SerialName("short") val shortLength: Int,
    @SerialName("long") val longLength: Int,
    val letter: String,
)

internal data class AtelierRankedResult(
    val score: Int = 0,
    val words: List<String> = emptyList(),
    val tasks: Int = 0,
    val stage: Int = 0,
    val mask: Int = 0,
)

internal enum class AtelierRankedReject { DUPLICATE, INVALID_WORD, RACK_MISMATCH }

internal data class AtelierRankedStep(val result: AtelierRankedResult, val reject: AtelierRankedReject? = null)

/** Pure client replay counterpart of private.atelier_ranked_replay_v1.
 * Combos in ranked play may animate, but do not create unprovable score.
 * The server supplies the plan and computes final score from the words. */
internal class AtelierRankedProof(private val language: String, private val plan: List<AtelierRankedSet>,
    private val isWord: (String) -> Boolean) {
    init {
        val alphabet = if (language == "tr") "abcçdefgğhıijklmnoöprsştuüvyz" else "abcdefghijklmnopqrstuvwxyz"
        require(language in listOf("tr","en") && plan.size in 1..12)
        require(plan.all { it.rack.length == 7 && it.rack.all { c -> c in alphabet } &&
            it.letter.length == 1 && it.letter in it.rack && it.shortLength in 3..4 && it.longLength in 5..7 })
    }

    fun add(before: AtelierRankedResult, raw: String): AtelierRankedStep {
        val word = CircuitRules.normalize(raw, language)
        if (word in before.words) return AtelierRankedStep(before, AtelierRankedReject.DUPLICATE)
        if (word.length !in 3..7 || !isWord(word)) return AtelierRankedStep(before, AtelierRankedReject.INVALID_WORD)
        val set = plan[before.stage]
        if (!fitsWorkshopRack(word, set.rack)) return AtelierRankedStep(before, AtelierRankedReject.RACK_MISMATCH)
        var mask = before.mask
        var added = 0
        fun match(bit: Int, rule: Boolean) {
            if ((mask and bit) == 0 && rule) { mask = mask or bit; added++ }
        }
        match(1, word.length == set.shortLength)
        match(2, set.letter in word)
        match(4, word.length == set.longLength)
        val advance = mask == 7 && before.stage < plan.lastIndex
        return AtelierRankedStep(AtelierRankedResult(
            score = before.score + word.length * 10 + added * 50,
            words = before.words + word, tasks = before.tasks + added,
            stage = before.stage + (if (advance) 1 else 0), mask = if (advance) 0 else mask,
        ))
    }
}
