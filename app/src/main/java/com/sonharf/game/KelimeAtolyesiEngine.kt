package com.sonharf.game

import java.util.Locale
import kotlin.random.Random

/*
 * Kelime Atölyesi (Word Workshop): a 1-, 2-, 3- or 5-minute round with a 7-letter pool. Tasks come in
 * sets of three; when a set is done the next one appears (2 sets in 1 minute, 5 in 2 minutes).
 * The round always runs until the clock stops, and the highest score wins.
 * The engine is plain Kotlin so every rule is unit-tested without a device.
 *
 * Rules the engine guarantees:
 *  - A pool and its tasks are generated from real dictionary words: every open task always has
 *    at least one unplayed word that can be built from the current pool.
 *  - One accepted word completes every open task it satisfies at once (e.g. a 4-letter word
 *    containing "A" can finish both "4 harfli kelime kur" and "A harfini kullan").
 *  - A word scores only once per round; invalid or repeated words change nothing.
 *  - Letters used by an accepted word are replaced in place, and the refill keeps every
 *    remaining task solvable.
 */

internal enum class AtelierTaskKind { LENGTH, LETTER, ENDING }

internal data class AtelierTask(
    val kind: AtelierTaskKind,
    val length: Int = 0,
    val letter: Char = ' ',
    val done: Boolean = false,
) {
    fun matches(word: String): Boolean = when (kind) {
        AtelierTaskKind.LENGTH -> word.length == length
        AtelierTaskKind.LETTER -> letter in word
        AtelierTaskKind.ENDING -> word.endsWith(letter)
    }
}

internal data class AtelierTile(val id: Long, val letter: Char)

internal enum class AtelierReject { TOO_SHORT, ALREADY_USED, NOT_IN_DICTIONARY, ROUND_OVER }

internal data class AtelierState(
    val pool: List<AtelierTile>,
    val tasks: List<AtelierTask>,
    val picked: List<Long> = emptyList(),
    val score: Int = 0,
    val words: List<String> = emptyList(),
    val nextTileId: Long,
    val over: Boolean = false,
    /** Current task set (1-based) and how many sets this round has. */
    val taskSet: Int = 1,
    val taskSets: Int = 1,
    /** Tasks finished in earlier sets. */
    val earlierTasksDone: Int = 0,
    val roundSeconds: Int = 60,
    /** Tournament stage difficulty: 0 warm-up, 1 semi-final (harder tasks), 2 final (hardest). */
    val difficulty: Int = 0,
    /** Non-empty only for a server-issued ranked tournament cohort. */
    val rankedPlan: List<AtelierRankedSet> = emptyList(),
    /** Non-null only in local practice; the other modes retain their exact seeded generation. */
    val practiceRackHistory: List<String>? = null,
) {
    /** The word currently laid in the slot, in the order the tiles were picked. */
    val word: String get() = picked.mapNotNull { id -> pool.firstOrNull { it.id == id }?.letter }.joinToString("")
    /** True when the current set is finished. */
    val allTasksDone: Boolean get() = tasks.all { it.done }
    /** Every set of the round is finished. */
    val everySetDone: Boolean get() = allTasksDone && taskSet >= taskSets
    /** Tasks finished in the whole round, across every set. */
    val completedTasks: Int get() = earlierTasksDone + tasks.count { it.done }
    val totalTasks: Int get() = taskSets * KelimeAtolyesiEngine.TASKS_PER_SET

    fun pick(tileId: Long): AtelierState =
        if (over || tileId in picked || pool.none { it.id == tileId }) this else copy(picked = picked + tileId)

    fun unpickAt(slotIndex: Int): AtelierState =
        if (over || slotIndex !in picked.indices) this else copy(picked = picked.filterIndexed { i, _ -> i != slotIndex })

    fun clearPicks(): AtelierState = if (picked.isEmpty()) this else copy(picked = emptyList())
}

internal data class AtelierSubmit(
    val state: AtelierState,
    val reject: AtelierReject? = null,
    val word: String = "",
    val wordPoints: Int = 0,
    val taskPoints: Int = 0,
    val completed: List<Int> = emptyList(),
    /** Tile ids that were replaced by fresh letters (for the refill animation). */
    val freshTiles: Set<Long> = emptySet(),
) {
    val gained: Int get() = wordPoints + taskPoints
}

internal class KelimeAtolyesiEngine(
    dictionary: Set<String>,
    language: String,
    private var random: Random = Random.Default,
) {
    val language: String = if (language.lowercase(Locale.ROOT) == "en") "en" else "tr"
    private val alphabet = if (this.language == "en") EN_ALPHABET else TR_ALPHABET
    private val words: Set<String> =
        dictionary.filterTo(hashSetOf()) { it.length in MIN_WORD..POOL_SIZE && it.all { c -> c in alphabet } }
    // Sorted so a seeded round picks the same letters on every device (hash-set order is not a contract).
    private val index: List<Pair<String, IntArray>> = words.sorted().map { it to counts(it) }
    // A seven-tile rack has at most 128 subsets. Index by sorted letters so normal
    // gameplay does not rescan tens of thousands of dictionary entries on every refill.
    private val bySignature: Map<String, List<String>> = words.groupBy { it.toCharArray().sorted().joinToString("") }
    private val seeds: List<String> = index.map { it.first }.filter { it.length == POOL_SIZE }
        .ifEmpty { index.map { it.first }.filter { it.length >= POOL_SIZE - 2 } }
    private val variedSeeds = seeds.filter { it.toSet().size >= POOL_SIZE - 1 }
    private val weights: List<Pair<Char, Double>> =
        (if (this.language == "en") EN_FREQUENCY else TR_FREQUENCY).filter { it.first in alphabet }

    private val practiceQuality by lazy { WorkshopRackQuality(words, this.language) }

    val playable: Boolean get() = seeds.isNotEmpty()

    /**
     * Günlük Yarış: seeding with the same value (language + day) gives every player the same
     * starting letters and tasks; practice rounds reseed from the clock.
     */
    fun reseed(seed: Long) {
        random = Random(seed)
        // A seeded round must not depend on what this device played before.
        recentSeeds.clear()
    }

    /** Seed words used lately, so a new set never lays the same letters again soon. */
    private val recentSeeds = ArrayDeque<String>()

    fun isWord(word: String): Boolean = word in words

    /** A fresh round of [seconds] (60, 120, 180 or 300): pool and first task set built from real words. */
    fun newRound(seconds: Int = ROUND_SECONDS, difficulty: Int = 0): AtelierState =
        freshRound(difficulty).copy(taskSets = setsFor(seconds), roundSeconds = seconds, difficulty = difficulty.coerceIn(0, 2))

    /** Local practice starts with a richer rack. Daily and ranked generation remain unchanged. */
    fun newPracticeRound(seconds: Int, recent: Collection<String>): AtelierState {
        val rack = practiceQuality.next(recent, random)
            ?: error("workshop_rich_rack_unavailable")
        val letters = rack.toList()
        val tasks = pickTasks(letters, formable(letters, emptySet()))
            ?: error("workshop_rich_rack_tasks_unavailable")
        val pool = letters.mapIndexed { i, c -> AtelierTile(i.toLong() + 1, c) }
        return AtelierState(pool, tasks, nextTileId = pool.size.toLong() + 1,
            taskSets = setsFor(seconds), roundSeconds = seconds,
            practiceRackHistory = WorkshopRackQuality.remember(recent.toList(), rack))
    }

    /** Ranked sets are immutable server-issued racks; no random refill or local combo scoring. */
    fun newRankedRound(seconds: Int, plan: List<AtelierRankedSet>): AtelierState {
        require(plan.size == setsFor(seconds))
        AtelierRankedProof(language, plan, ::isWord) // validate the entire issued plan
        val first = plan.first()
        val pool = first.rack.mapIndexed { i, c -> AtelierTile(i.toLong() + 1, c) }
        return AtelierState(pool=pool,tasks=rankedTasks(first),nextTileId=pool.size.toLong()+1,
            taskSets=plan.size,roundSeconds=seconds,rankedPlan=plan)
    }

    private fun rankedTasks(set: AtelierRankedSet) = listOf(
        AtelierTask(AtelierTaskKind.LENGTH,length=set.shortLength),
        AtelierTask(AtelierTaskKind.LETTER,letter=set.letter.single()),
        AtelierTask(AtelierTaskKind.LENGTH,length=set.longLength),
    )

    private fun submitRanked(state: AtelierState, word: String): AtelierSubmit {
        val mask=state.tasks.withIndex().filter { it.value.done }.fold(0){ m, t -> m or (1 shl t.index) }
        val before=AtelierRankedResult(state.score,state.words,state.completedTasks,state.taskSet-1,mask)
        val step=AtelierRankedProof(language,state.rankedPlan,::isWord).add(before,word)
        if(step.reject!=null) return AtelierSubmit(state,when(step.reject){
            AtelierRankedReject.DUPLICATE->AtelierReject.ALREADY_USED
            else->AtelierReject.NOT_IN_DICTIONARY
        },word)
        val result=step.result
        val completed=state.tasks.indices.filter { !state.tasks[it].done && state.tasks[it].matches(word) }
        val advance=result.stage!=before.stage
        var nextId=state.nextTileId
        val fresh=mutableSetOf<Long>()
        val pool=if(advance)state.rankedPlan[result.stage].rack.map{ c->AtelierTile(nextId++,c).also{fresh+=it.id} }else state.pool
        val tasks=if(advance)rankedTasks(state.rankedPlan[result.stage])else state.tasks.mapIndexed{i,t->t.copy(done=(result.mask and (1 shl i))!=0)}
        val next=state.copy(pool=pool,tasks=tasks,picked=emptyList(),score=result.score,words=result.words,
            nextTileId=nextId,taskSet=result.stage+1,earlierTasksDone=if(advance)state.earlierTasksDone+state.tasks.size else state.earlierTasksDone)
        return AtelierSubmit(next,null,word,word.length*WORD_LETTER_POINTS,completed.size*TASK_POINTS,completed,fresh)
    }

    private fun freshRound(difficulty: Int = 0): AtelierState {
        repeat(ROUND_TRIES) {
            val letters = seedLetters() ?: return@repeat
            val formable = formable(letters, emptySet())
            if (formable.size < MIN_FORMABLE) return@repeat
            val tasks = pickTasks(letters, formable, challenging = difficulty >= 1, hard = difficulty >= 2) ?: return@repeat
            val pool = letters.mapIndexed { i, c -> AtelierTile(i.toLong() + 1, c) }
            return AtelierState(pool = pool, tasks = tasks, nextTileId = pool.size.toLong() + 1)
        }
        throw IllegalStateException("atelier_round_unavailable")
    }

    fun submit(state: AtelierState): AtelierSubmit {
        if (state.over) return AtelierSubmit(state, AtelierReject.ROUND_OVER)
        val word = state.word
        if (word.length < MIN_WORD) return AtelierSubmit(state, AtelierReject.TOO_SHORT, word)
        if (word in state.words) return AtelierSubmit(state, AtelierReject.ALREADY_USED, word)
        if (word !in words) return AtelierSubmit(state, AtelierReject.NOT_IN_DICTIONARY, word)
        if (state.rankedPlan.isNotEmpty()) return submitRanked(state,word)

        val completed = state.tasks.indices.filter { !state.tasks[it].done && state.tasks[it].matches(word) }
        val tasks = state.tasks.mapIndexed { i, task -> if (i in completed) task.copy(done = true) else task }
        val used = state.words + word
        val wordPoints = word.length * WORD_LETTER_POINTS
        val taskPoints = completed.size * TASK_POINTS

        val keptTiles = state.pool.filter { it.id !in state.picked }
        val open = tasks.filter { !it.done }
        var nextId = state.nextTileId
        val playedLetters = state.pool.filter { it.id in state.picked }.map { it.letter }
        val practiceHistory = state.practiceRackHistory
        val refill = refillLetters(keptTiles.map { it.letter }, state.picked.size, open, used.toSet(), playedLetters,
            practiceHistory)
        val pool: List<AtelierTile>
        val fresh = mutableSetOf<Long>()
        if (refill != null) {
            val queue = ArrayDeque(refill)
            pool = state.pool.map { tile ->
                if (tile.id in state.picked) AtelierTile(nextId++, queue.removeFirst()).also { fresh += it.id } else tile
            }
        } else {
            // The kept letters cannot carry the open tasks any more: lay a whole new pool for them.
            val letters = practiceHistory?.let { history ->
                practiceQuality.next(history, random) { candidate -> richUnplayed(candidate.toList(), open, used.toSet()) }?.toList()
                    ?: practiceQuality.next(history, random) { candidate -> solvable(candidate.toList(), open, used.toSet()) }?.toList()
            } ?: poolFor(open, used.toSet(), practiceHistory) ?: state.pool.map { it.letter }
            pool = letters.map { AtelierTile(nextId++, it).also { tile -> fresh += tile.id } }
        }
        var next = state.copy(
            pool = pool,
            tasks = tasks,
            picked = emptyList(),
            score = state.score + wordPoints + taskPoints,
            words = used,
            nextTileId = nextId,
            practiceRackHistory = practiceHistory?.let { WorkshopRackQuality.remember(it, pool.joinToString("") { tile -> tile.letter.toString() }) },
        )
        if (next.allTasksDone && next.taskSet < next.taskSets) next = nextTaskSet(next, fresh)
        return AtelierSubmit(next, null, word, wordPoints, taskPoints, completed, fresh)
    }

    /** Ends the round when the clock stops. */
    fun finish(state: AtelierState): AtelierState =
        if (state.over) state else state.copy(over = true, picked = emptyList())

    /**
     * The next set of three tasks on a brand-new pool of letters, so every set feels fresh. The
     * pool comes from the round's seeded random, so in a tournament everyone gets the same
     * sequence. If no new pool can carry a set, the current letters are tried before giving up.
     */
    private fun nextTaskSet(state: AtelierState, fresh: MutableSet<Long>): AtelierState {
        val used = state.words.toSet()
        val challenging = state.difficulty >= 1 || (state.roundSeconds >= STRATEGY_ROUND_SECONDS && state.taskSet >= 2)
        val hard = state.difficulty >= 2
        val base = state.copy(taskSet = state.taskSet + 1, earlierTasksDone = state.earlierTasksDone + state.tasks.size)
        var nextId = state.nextTileId
        if (state.practiceRackHistory != null) {
            val rack = practiceQuality.next(state.practiceRackHistory, random) { candidate ->
                richUnplayed(candidate.toList(), emptyList(), used)
            }
            if (rack != null) {
                val letters = rack.toList()
                val tasks = pickTasks(letters, formable(letters, used), challenging, hard)
                if (tasks != null) {
                    fresh.clear()
                    val pool = letters.map { AtelierTile(nextId++, it).also { tile -> fresh += tile.id } }
                    return base.copy(pool = pool, tasks = tasks, nextTileId = nextId,
                        practiceRackHistory = WorkshopRackQuality.remember(state.practiceRackHistory, rack))
                }
            }
        }
        repeat(ROUND_TRIES) {
            val seed = seedLetters() ?: return@repeat
            val key = WorkshopRackQuality.signature(seed.joinToString(""))
            if (state.practiceRackHistory?.contains(key) == true) return@repeat
            val options = formable(seed, used)
            if (options.size < MIN_FORMABLE) return@repeat
            val seedTasks = pickTasks(seed, options, challenging, hard) ?: return@repeat
            fresh.clear()
            val pool = seed.map { AtelierTile(nextId++, it).also { tile -> fresh += tile.id } }
            return base.copy(pool = pool, tasks = seedTasks, nextTileId = nextId,
                practiceRackHistory = state.practiceRackHistory?.let { WorkshopRackQuality.remember(it, key) })
        }
        val letters = state.pool.map { it.letter }
        val tasks = pickTasks(letters, formable(letters, used), challenging, hard)
        if (tasks != null) return base.copy(tasks = tasks)
        // No new set could be built: the round goes on with words only.
        return state.copy(taskSets = state.taskSet)
    }

    /** Words that can be built from [letters] and have not been played yet. */
    fun formable(letters: List<Char>, used: Set<String>): List<String> {
        val sorted = letters.filter { it in alphabet }.sorted()
        if (sorted.size < MIN_WORD) return emptyList()
        if (sorted.size > POOL_SIZE) {
            val pool = counts(sorted.joinToString(""))
            return index.filter { (word, wc) -> word !in used && fits(wc, pool) }.map { it.first }
        }
        val signatures = HashSet<String>()
        val result = ArrayList<String>()
        for (mask in 1 until (1 shl sorted.size)) {
            if (Integer.bitCount(mask) < MIN_WORD) continue
            val key = buildString {
                for (i in sorted.indices) if (mask and (1 shl i) != 0) append(sorted[i])
            }
            if (signatures.add(key)) bySignature[key]?.forEach { if (it !in used) result.add(it) }
        }
        // Preserve the old index ordering and therefore deterministic seeded task selection.
        result.sort()
        return result
    }

    /** True when every open task has at least one unplayed word buildable from [letters]. */
    fun solvable(letters: List<Char>, tasks: List<AtelierTask>, used: Set<String>): Boolean {
        val formable = formable(letters, used)
        if (formable.isEmpty()) return false
        return tasks.filter { !it.done }.all { task -> formable.any { task.matches(it) } }
    }

    private fun pickTasks(letters: List<Char>, formable: List<String>, challenging: Boolean = false, hard: Boolean = false): List<AtelierTask>? {
        val byLength = formable.groupBy { it.length }
        // The final stage asks for a 5-letter "short" word and the longest word the pool allows.
        val shortLengths = (MIN_WORD..(if (hard) 5 else 4)).filter { (byLength[it]?.size ?: 0) >= 2 }
        val shortLength = (if (hard) shortLengths.filter { it >= 5 }.ifEmpty { shortLengths.filter { it >= 4 } }.ifEmpty { shortLengths }
            else if (challenging) shortLengths.filter { it >= 4 }.ifEmpty { shortLengths } else shortLengths).randomOrNull(random) ?: return null
        val longLengths = (5..POOL_SIZE).filter { (byLength[it]?.size ?: 0) >= 1 && it != shortLength }.ifEmpty { (5..POOL_SIZE).filter { (byLength[it]?.size ?: 0) >= 1 } }
        if (longLengths.isEmpty()) return null
        val longLength = (if (hard) listOf(longLengths.max()) else if (challenging) longLengths.filter { it >= 6 }.ifEmpty { longLengths } else longLengths).randomOrNull(random) ?: return null
        val letter = letters.distinct().filter { c -> formable.count { c in it } >= 2 }.randomOrNull(random) ?: return null
        return listOf(
            AtelierTask(AtelierTaskKind.LENGTH, length = shortLength),
            if (challenging) AtelierTask(AtelierTaskKind.ENDING, letter = formable.filter { it.length >= 5 }.map { it.last() }.distinct().random(random))
                else AtelierTask(AtelierTaskKind.LETTER, letter = letter),
            AtelierTask(AtelierTaskKind.LENGTH, length = longLength),
        )
    }

    private fun seedLetters(): List<Char>? {
        // Skip seed words used lately; a 7-letter seed with no repeated letters is preferred, so a
        // fresh pool is not three A's in a row.
        val freshVaried = variedSeeds.filter { it !in recentSeeds }
        val eligible = if (freshVaried.isNotEmpty()) freshVaried else {
            val fresh = seeds.filter { it !in recentSeeds }
            if (fresh.isNotEmpty()) fresh else variedSeeds.ifEmpty { seeds }
        }
        val seed = eligible.randomOrNull(random) ?: return null
        recentSeeds.addLast(seed)
        while (recentSeeds.size > RECENT_SEEDS) recentSeeds.removeFirst()
        val letters = seed.toMutableList()
        while (letters.size < POOL_SIZE) letters += weightedLetter(counts(letters.joinToString("")))
        letters.shuffle(random)
        return letters
    }

    private fun richUnplayed(letters: List<Char>, tasks: List<AtelierTask>, used: Set<String>): Boolean {
        if (!practiceQuality.isBalanced(letters.joinToString(""))) return false
        val options = formable(letters, used)
        return options.size >= 20 && options.count { it.length <= 4 } >= 8 &&
            options.count { it.length >= 5 } >= 5 && options.any { it.length == POOL_SIZE } &&
            tasks.filterNot { it.done }.all { task -> options.any(task::matches) }
    }

    private fun refillLetters(kept: List<Char>, need: Int, open: List<AtelierTask>, used: Set<String>,
        played: List<Char> = emptyList(), practiceHistory: List<String>? = null): List<Char>? {
        // Try preserving untouched tiles first. A rich complete rack is a better fallback than
        // hundreds of expensive random attempts or repeatedly offering the same few letters.
        repeat(if (practiceHistory == null) REFILL_TRIES else 12) {
            val fresh = guidedLetters(kept, need, open, used, played)
            val letters = kept + fresh
            if (practiceHistory == null) {
                if (solvable(letters, open, used)) return fresh
            } else if (WorkshopRackQuality.signature(letters.joinToString("")) !in practiceHistory &&
                richUnplayed(letters, open, used)) return fresh
        }
        return null
    }

    /**
     * For each open task (random order) adds the letters one real word for it still needs, then
     * fills the rest by frequency. Fill letters never push a letter past [MAX_SAME] copies and
     * avoid the letters just played, so the same letters do not keep coming back.
     */
    private fun guidedLetters(kept: List<Char>, need: Int, open: List<AtelierTask>, used: Set<String>, played: List<Char> = emptyList()): List<Char> {
        val result = mutableListOf<Char>()
        for (task in open.shuffled(random)) {
            val have = counts((kept + result).joinToString(""))
            val room = need - result.size
            val candidates = index.filter { (word, wc) -> word !in used && task.matches(word) && missing(wc, have) <= room }
            // Prefer words that need fewer of the letters that were just played.
            val (_, wc) = candidates.shuffled(random).minByOrNull { (word, _) -> word.count { it in played } } ?: continue
            for (i in wc.indices) repeat((wc[i] - have[i]).coerceAtLeast(0)) { result += alphabet[i] }
        }
        while (result.size < need) result += weightedLetter(counts((kept + result).joinToString("")), played)
        result.shuffle(random)
        return result
    }

    private fun poolFor(open: List<AtelierTask>, used: Set<String>, practiceHistory: List<String>? = null): List<Char>? {
        repeat(ROUND_TRIES) {
            val letters = seedLetters() ?: return null
            if (practiceHistory?.contains(WorkshopRackQuality.signature(letters.joinToString(""))) == true) return@repeat
            if (solvable(letters, open, used)) return letters
        }
        return null
    }

    /**
     * A letter by language frequency, skipping letters already [MAX_SAME] times in the pool and,
     * when possible, the letters just played.
     */
    private fun weightedLetter(have: IntArray? = null, avoid: List<Char> = emptyList()): Char {
        val capped = weights.filter { (c, _) -> have == null || have[alphabet.indexOf(c).coerceAtLeast(0)] < MAX_SAME }
        val choices = capped.filter { it.first !in avoid }.ifEmpty { capped }.ifEmpty { weights }
        val total = choices.sumOf { it.second }
        var roll = random.nextDouble() * total
        for ((letter, weight) in choices) {
            roll -= weight
            if (roll <= 0) return letter
        }
        return choices.last().first
    }

    private fun counts(text: String): IntArray {
        val result = IntArray(alphabet.length)
        for (c in text) {
            val i = alphabet.indexOf(c)
            if (i >= 0) result[i]++
        }
        return result
    }

    private fun fits(word: IntArray, pool: IntArray): Boolean {
        for (i in word.indices) if (word[i] > pool[i]) return false
        return true
    }

    private fun missing(word: IntArray, pool: IntArray): Int {
        var total = 0
        for (i in word.indices) total += (word[i] - pool[i]).coerceAtLeast(0)
        return total
    }

    companion object {
        const val POOL_SIZE = 7
        /** Fill letters never make a letter appear more than this many times in the pool. */
        const val MAX_SAME = 2
        /** How many recent seed words are kept out of the next sets. */
        const val RECENT_SEEDS = 40
        const val MIN_WORD = 3
        const val ROUND_SECONDS = 60
        const val LONG_ROUND_SECONDS = 120
        const val STRATEGY_ROUND_SECONDS = 180
        const val MARATHON_ROUND_SECONDS = 300
        const val TASKS_PER_SET = 3
        const val WORD_LETTER_POINTS = 10
        const val TASK_POINTS = 50

        /** Task sets per round: 2 in the 1-minute round (6 tasks), 5 in the 2-minute round (15 tasks). */
        fun setsFor(seconds: Int): Int = when {
            seconds >= MARATHON_ROUND_SECONDS -> 12
            seconds >= STRATEGY_ROUND_SECONDS -> 8
            seconds >= LONG_ROUND_SECONDS -> 5
            else -> 2
        }
        private const val MIN_FORMABLE = 6
        private const val ROUND_TRIES = 600
        private const val REFILL_TRIES = 120
        const val TR_ALPHABET = "abcçdefgğhıijklmnoöprsştuüvyz"
        const val EN_ALPHABET = "abcdefghijklmnopqrstuvwxyz"

        // Approximate letter frequencies of running text, used for filler letters.
        private val TR_FREQUENCY = listOf(
            'a' to 11.9, 'e' to 8.9, 'i' to 8.6, 'n' to 7.2, 'r' to 6.9, 'l' to 5.9, 'ı' to 5.1, 'k' to 4.7,
            'd' to 4.7, 'm' to 3.7, 'y' to 3.3, 'u' to 3.2, 't' to 3.0, 's' to 3.0, 'b' to 2.8, 'o' to 2.5,
            'ü' to 1.9, 'ş' to 1.8, 'z' to 1.5, 'g' to 1.3, 'ç' to 1.2, 'h' to 1.2, 'ğ' to 1.1, 'v' to 1.0,
            'c' to 1.0, 'p' to 0.9, 'ö' to 0.8, 'f' to 0.4,
        )
        private val EN_FREQUENCY = listOf(
            'e' to 12.7, 't' to 9.1, 'a' to 8.2, 'o' to 7.5, 'i' to 7.0, 'n' to 6.7, 's' to 6.3, 'h' to 6.1,
            'r' to 6.0, 'd' to 4.3, 'l' to 4.0, 'c' to 2.8, 'u' to 2.8, 'm' to 2.4, 'w' to 2.4, 'f' to 2.2,
            'g' to 2.0, 'y' to 2.0, 'p' to 1.9, 'b' to 1.5, 'v' to 1.0, 'k' to 0.8,
        )

        /** Upper-case display with the right locale (Turkish i → İ, ı → I). */
        fun display(letter: Char, language: String): String =
            letter.toString().uppercase(if (language == "en") Locale.ENGLISH else Locale.forLanguageTag("tr-TR"))

        /** The shared seed of a day's official round, e.g. ("tr", "2026-09-27"). */
        fun dailySeed(language: String, day: String): Long = "atelier:$language:$day".hashCode().toLong()

        fun display(word: String, language: String): String =
            word.uppercase(if (language == "en") Locale.ENGLISH else Locale.forLanguageTag("tr-TR"))
    }
}
