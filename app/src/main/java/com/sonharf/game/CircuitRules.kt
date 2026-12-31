package com.sonharf.game

import java.util.Locale
import kotlin.math.ceil

/** Deterministic presentation helpers. The server independently validates every real move. */
internal object CircuitRules {
    fun normalize(word: String, language: String): String = com.sonharf.game.data.SharedDictionaryService.normalize(word, language)
    fun fits(word: String, letters: String, language: String): Boolean {
        val available = normalize(letters, language).groupingBy { it }.eachCount()
        return normalize(word, language).groupingBy { it }.eachCount().all { (letter, count) -> count <= (available[letter] ?: 0) }
    }
    fun uniqueScore(mine: Collection<String>, theirs: Collection<String>, language: String): Int {
        val other = theirs.mapTo(mutableSetOf()) { normalize(it, language) }
        return mine.mapTo(mutableSetOf()) { normalize(it, language) }.filterNot { it in other }.sumOf { it.length * 10 }
    }
    fun secondsLeft(deadline: Long, serverNow: Long): Int = if (deadline <= 0 || serverNow <= 0) 0
        else ceil(((deadline - serverNow).coerceAtLeast(0)) / 1000.0).toInt()
    /** Inputs fail closed if a player or a valid server clock is missing. */
    fun inputOpen(status: String, starts: Long, deadline: Long, now: Long, busy: Boolean,
        myTurn: Boolean, activePlayer: Boolean): Boolean =
        status == "playing" && !busy && myTurn && activePlayer &&
            starts > 0 && deadline > starts && now >= starts && now < deadline

    fun attackDamage(length: Int): Int = length.coerceIn(3, 24) * 6
    fun defenseRepair(length: Int): Int = length.coerceIn(3, 24) * 4
    /** The target preview never counts overheal and never extrapolates an incomplete word. */
    fun previewStrength(health:Int, length:Int, defending:Boolean, power:Int):Int {
        if (length < 3) return 0
        return if (defending) minOf((100-health).coerceAtLeast(0), power*defenseRepair(length))
            else power*attackDamage(length)
    }
    fun displayScore(value: Int): String = if (value < 0) "?" else value.toString()
    fun nextStage(round: Int): String = when (round) { 1 -> "deathmatch"; 2 -> "castles"; else -> "mind" }
}

/** Immutable identity of one server-authoritative move; retries keep the same identity. */
internal data class CircuitMoveIntent(val roomId: String, val phaseNo: Int, val normalizedWord: String,
    val target: Int, val defense: Boolean)
