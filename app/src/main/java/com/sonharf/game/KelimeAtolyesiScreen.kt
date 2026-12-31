package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.AtelierBoardDto
import com.sonharf.game.data.AtelierCompetitionBackend
import com.sonharf.game.data.AtelierWeeklyRewardDto
import com.sonharf.game.data.SharedDictionaryService
import com.sonharf.game.data.SupabaseProvider
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val COMBO_WINDOW_MS = 6_000L
private const val COMBO_STEP_POINTS = 10
private const val COMBO_MAX_BONUS = 30

/** Ranked events cannot grant a gameplay advantage from ownership or paid hint inventory. */
internal fun atelierRoundHintAllowance(competitive: Boolean, practiceAllowance: Int): Int =
    if (competitive) MascotHints.HINTS_PER_MATCH else practiceAllowance.coerceAtLeast(0)
internal fun atelierAllowsPurchasedHints(practice: Boolean): Boolean = practice

/** Light natural-wood table palette for Kelime Atölyesi. */
/** Word Workshop palette: warm wood by default, a matching night palette on the Black Theme. */
private object AtelierUi {
    private val dark: Boolean get() = SonHarfCosmetics.darkArenaTheme
    // The app's petrol look (no bought theme equipped): the same light-on-dark contrast as Black.
    private val petrol: Boolean get() = SonHarfCosmetics.petrolMenus
    val WoodTop: Color get() = if (dark) Color(0xFF1A2029) else if (petrol) Color(0xFF14596A) else Color(0xFFF3E8D3)
    val WoodBottom: Color get() = if (dark) Color(0xFF0F1318) else if (petrol) Color(0xFF0B323C) else Color(0xFFE6D3B0)
    val Cream: Color get() = if (dark) Color(0xFF1F2630) else if (petrol) Color(0xFF135463) else Color(0xFFFCF8F0)
    val TileEdge: Color get() = if (dark) Color(0xFF3A4452) else if (petrol) Color(0xFF2A7486) else Color(0xFFCDB387)
    val TileUsed: Color get() = if (dark) Color(0xFF2A313B) else if (petrol) Color(0xFF0E3E4A) else Color(0xFFE9DCC3)
    val Ink: Color get() = if (dark) Color(0xFFEEF2F6) else if (petrol) Color(0xFFF2F8F9) else Color(0xFF2B2720)
    val InkMuted: Color get() = if (dark) Color(0xFFA3AFBD) else if (petrol) Color(0xFFA8C8CF) else Color(0xFF6E665A)
    val Success: Color get() = if (dark || petrol) Color(0xFF93F6C7) else Color(0xFF105432)
    val Green: Color get() = if (dark) Color(0xFF3E9F6A) else if (petrol) Color(0xFF2E8B45) else Color(0xFF2E7A53)
    val GreenSoft: Color get() = if (dark) Color(0xFF1E3A2B) else if (petrol) Color(0xFF1D5E45) else Color(0xFFDDEDE1)
    val Gold: Color get() = if (dark) Color(0xFFFFD582) else if (petrol) Color(0xFFFFD582) else Color(0xFF795020)
    val GoldSoft: Color get() = if (dark) Color(0xFF3A3222) else if (petrol) Color(0xFF3B4A3A) else Color(0xFFF1E4C3)
    val Danger: Color get() = if (dark) Color(0xFFE57A73) else if (petrol) Color(0xFFFF9A8F) else Color(0xFFA9453D)
}

private data class AtelierFeedback(val text: String, val positive: Boolean, val nonce: Int)

private object AtelierRecords {
    private const val PREFS = "kelime_atolyesi_records"
    fun best(context: android.content.Context, language: String, seconds: Int = 60): Int {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        return prefs.getInt("best_${language}_$seconds", if (seconds == 60) prefs.getInt("best_$language", 0) else 0)
    }

    fun save(context: android.content.Context, language: String, score: Int, seconds: Int = 60): Int {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val best = maxOf(best(context, language, seconds), score)
        prefs.edit().putInt("best_${language}_$seconds", best).apply()
        return best
    }
}

/** The mascot the player picked, if owned, else their first owned character; visual companion only. */
/** The player's own mascot for the Workshop row; none for a player who owns none. */
private fun atelierMascotSkin(context: android.content.Context): WordSiegeMascotSkin? {
    val owned = WordSiegeMascotOwnership.owned
    val picked = WordSiegeMascotBond(context).skinChoice
    if (SonHarfCosmetics.throneChampion) return WordSiegeMascotSkin.GOLD_KING
    return picked?.takeIf { it in owned } ?: owned.minByOrNull { it.ordinal }
}

private fun atelierTaskText(task: AtelierTask, language: String): String = when (task.kind) {
    AtelierTaskKind.LENGTH -> sh("${task.length} harfli kelime kur", "Build a ${task.length}-letter word")
    AtelierTaskKind.ENDING -> sh("“${KelimeAtolyesiEngine.display(task.letter, language)}” ile biten kelime kur", "Build a word ending in “${KelimeAtolyesiEngine.display(task.letter, language)}”")
    AtelierTaskKind.LETTER -> {
        val letter = KelimeAtolyesiEngine.display(task.letter, language)
        sh("“$letter” harfini kullan", "Use the letter “$letter”")
    }
}

@Composable
internal fun KelimeAtolyesiScreen(onExit: () -> Unit) {
    var aiPractice by remember { mutableStateOf(false) }
    if (aiPractice) {
        WorkshopAiScreen(onBack = { aiPractice = false })
        return
    }
    val context = LocalContext.current
    val language = SharedDictionaryService.canonicalLanguage(SonHarfUiState.language)
    val scope = rememberCoroutineScope()
    // Follows the owned mascots as they load (none for a player who owns none).
    val mascotSkin = atelierMascotSkin(context)
    // Eve (owned and chosen) sits in the mascot's place.
    val eveOwned = EveOwnership.activeForCurrentUser(context)
    LaunchedEffect(Unit) {
        val userId = runCatching { SupabaseProvider.client.auth.currentUserOrNull()?.id }.getOrNull()
        EveOwnership.refresh(context, userId)
    }

    var engine by remember(language) { mutableStateOf<KelimeAtolyesiEngine?>(null) }
    var state by remember(language) { mutableStateOf<AtelierState?>(null) }
    var loadFailed by remember(language) { mutableStateOf(false) }
    var loadNonce by remember { mutableIntStateOf(0) }
    var roundKey by remember { mutableIntStateOf(0) }
    val contentScroll = rememberScrollState()
    val flight = remember(roundKey) { WorkshopFlight() }
    // Each duration has its own daily race and personal record.
    var roundSeconds by remember { mutableIntStateOf(KelimeAtolyesiEngine.STRATEGY_ROUND_SECONDS) }
    var secondsLeft by remember { mutableIntStateOf(KelimeAtolyesiEngine.STRATEGY_ROUND_SECONDS) }
    var busy by remember { mutableStateOf(false) }
    var startingRound by remember { mutableStateOf(false) }
    var hintLoading by remember { mutableStateOf(false) }
    var buyingHint by remember { mutableStateOf(false) }
    var roundDeadlineMs by remember { mutableStateOf(0L) }
    var roundGeneration by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<AtelierFeedback?>(null) }
    var gain by remember { mutableIntStateOf(0) }
    var gainNonce by remember { mutableIntStateOf(0) }
    var happyUntil by remember { mutableStateOf(0L) }
    var best by remember(language) { mutableIntStateOf(AtelierRecords.best(context, language, roundSeconds)) }
    var newBest by remember { mutableStateOf(false) }
    // Mascot hints: three per round, only when the player taps the hint button.
    var hintsLeft by remember { mutableIntStateOf(MascotHints.freeHints) }
    // Once the free hints are used, one more can be bought per round, never more.
    var hintBought by remember { mutableStateOf(false) }
    // Action: quick words chain into a combo.
    var combo by remember { mutableIntStateOf(0) }
    var comboNonce by remember { mutableIntStateOf(0) }
    var confettiNonce by remember { mutableIntStateOf(0) }
    var shakeNonce by remember { mutableIntStateOf(0) }
    var lastWordAt by remember { mutableStateOf(0L) }
    var hintText by remember { mutableStateOf<String?>(null) }
    var mascotAction by remember { mutableStateOf<WordSiegeMascotAction?>(null) }
    var mascotActionKey by remember { mutableStateOf(0L) }
    // Competition: the lobby (daily race + boards), practice rounds and the one official daily run.
    val online = SupabaseProvider.configured
    var mode by remember { mutableStateOf(AtelierMode.LOBBY) }
    // A new stage starts from the top so its mascot and heading cannot remain above the
    // preserved scroll offset from the previous stage.
    LaunchedEffect(roundKey, mode) {
        contentScroll.scrollTo(0)
    }
    var board by remember { mutableStateOf<AtelierBoardDto?>(null) }
    var weeklyBoard by remember { mutableStateOf(false) }
    var loadingBoard by remember { mutableStateOf(false) }
    var boardNonce by remember { mutableIntStateOf(0) }
    var reward by remember { mutableStateOf<AtelierWeeklyRewardDto?>(null) }
    var lobbyNotice by remember { mutableStateOf<String?>(null) }
    var startingDaily by remember { mutableStateOf(false) }
    var raceBoard by remember { mutableStateOf<AtelierBoardDto?>(null) }
    var dailyLine by remember { mutableStateOf<String?>(null) }
    var dailyDay by remember { mutableStateOf<String?>(null) }
    var savingDaily by remember { mutableStateOf(false) }
    var dailySaveFailed by remember { mutableStateOf(false) }
    var tournament by remember { mutableStateOf<com.sonharf.game.data.AtelierTournament?>(null) }
    var tournamentEntry by remember { mutableStateOf<com.sonharf.game.data.TournamentEntry?>(null) }
    var savingTournament by remember { mutableStateOf(false) }
    // One tap runs the whole tournament: "ready" joins at the start, every next stage starts by itself.
    var autoTournament by remember { mutableStateOf(false) }
    var readyForTournament by remember { mutableStateOf(false) }
    val myId = remember { runCatching { SupabaseProvider.client.auth.currentUserOrNull()?.id }.getOrNull() }
    var tournamentSaveFailed by remember { mutableStateOf(false) }
    var scheduleFailed by remember { mutableStateOf(!online) }
    var scheduleRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(mode, scheduleRetry) {
        if (!online || (mode != AtelierMode.LOBBY && mode != AtelierMode.TOURNAMENT)) return@LaunchedEffect
        while (true) {
            gameRequestResult { com.sonharf.game.data.ThroneBackend.tournament() }
                .onSuccess { tournament = it; scheduleFailed = false }
                .onFailure {
                    // A stale schedule cannot enroll a player. Preserve any match already in progress.
                    scheduleFailed = true
                    if (mode == AtelierMode.LOBBY) tournament = null
                }
            // Faster during the tournament: the live ranking and the next stage's opening matter.
            delay(if (mode == AtelierMode.TOURNAMENT) 5_000 else 10_000)
        }
    }
    fun saveTournament(finished: AtelierState) {
        val entry = tournamentEntry ?: return
        if (savingTournament) return
        savingTournament = true
        tournamentSaveFailed = false
        dailyLine = sh("Turnuva sonucu kaydediliyor…", "Saving tournament result…")
        val generation = roundGeneration
        scope.launch {
            try {
                gameRequestResult { com.sonharf.game.data.ThroneBackend.finish(entry, finished.score, finished.words, finished.completedTasks) }
                    .onSuccess { result ->
                        if (roundGeneration != generation) return@onSuccess
                        dailyLine = sh("${entry.stage}. aşama tamamlandı · +${result.xp} XP · ×${entry.multiplier}", "Stage ${entry.stage} completed · +${result.xp} XP · ×${entry.multiplier}")
                        tournamentSaveFailed = false
                    }.onFailure {
                        if (roundGeneration != generation) return@onFailure
                        val terminal = listOf("stage_expired","invalid_transcript","implausible_score","invalid_ranked_transcript","ranked_rack_mismatch","ranked_score_mismatch","proof_required").any { code -> code in it.message.orEmpty() }
                        tournamentSaveFailed = !terminal
                        dailyLine = if ("stage_expired" in it.message.orEmpty()) sh("Aşamanın kayıt süresi doldu. Bir sonraki turnuvada görüşelim.", "The stage submission window closed. Join the next tournament.")
                            else if (terminal) sh("Sunucu bu sonucu doğrulayamadı; XP eklenmedi.", "The server could not validate this result; no XP was added.")
                            else sh("Sonuç kaydedilemedi. Süre dolmadan tekrar kaydet.", "Result could not be saved. Retry before the stage expires.")
                    }
            } finally { savingTournament = false }
        }
    }

    LaunchedEffect(language, roundSeconds) { best = AtelierRecords.best(context, language, roundSeconds) }

    fun toLobby() {
        if (buyingHint) return // Finish the existing purchase before changing its round.
        roundGeneration += 1
        mode = AtelierMode.LOBBY
        state = null
        boardNonce += 1
    }

    BackHandler { if (mode == AtelierMode.LOBBY) onExit() else toLobby() }

    LaunchedEffect(mode, weeklyBoard, boardNonce, language, roundSeconds) {
        if (mode != AtelierMode.LOBBY || !online) return@LaunchedEffect
        loadingBoard = true
        gameRequestResult { AtelierCompetitionBackend.board(language, weeklyBoard, roundSeconds) }.onSuccess { board = it }
        gameRequestResult { AtelierCompetitionBackend.weeklyReward(language) }.onSuccess { reward = it }
        loadingBoard = false
    }

    fun saveDaily(finished: AtelierState) {
        val day = dailyDay ?: return
        if (savingDaily) return
        savingDaily = true
        dailySaveFailed = false
        dailyLine = sh("Puanın doğrulanıyor…", "Verifying your score…")
        val generation = roundGeneration
        val duration = roundSeconds
        val lang = language
        scope.launch {
            try {
                gameRequestResult {
                    AtelierCompetitionBackend.finishDaily(lang, duration, day, finished.score, finished.words, finished.completedTasks)
                }.onSuccess { r ->
                    if (roundGeneration != generation) return@onSuccess
                    dailyLine = if (r.rank == 1) sh("🥇 Bugünün lideri sensin! (${r.total} oyuncu)", "🥇 You lead today! (${r.total} players)")
                        else sh("Bugün ${r.rank}. sıradasın · ${r.total} oyuncu", "You're #${r.rank} today · ${r.total} players")
                }.onFailure { e ->
                    if (roundGeneration != generation) return@onFailure
                    val terminal = listOf("invalid_transcript","implausible_score","no_open_run","daily_expired","proof_required").any { it in e.toString() }
                    dailySaveFailed = !terminal
                    dailyLine = if (terminal) sh("Sunucu sonucu doğrulayamadı; sıralama puanı eklenmedi.", "The server could not verify the result; no leaderboard points were added.")
                        else sh("Bağlantı sorunu. Sonucu yeniden kaydedebilirsin.", "Connection problem. You can retry saving the result.")
                }
            } finally { savingDaily = false }
        }
    }

    fun endRound(finished: AtelierState) {
        state = finished
        newBest = finished.score > best
        best = AtelierRecords.save(context, language, finished.score, roundSeconds)
        if (finished.everySetDone) SonHarfSoundFx.victory() else SonHarfSoundFx.softNotify()
        if (mode == AtelierMode.TOURNAMENT) saveTournament(finished)
        if (mode == AtelierMode.DAILY) saveDaily(finished)
    }

    fun startRound(seed: Long? = null, difficulty: Int = 0, rankedPlan: List<AtelierRankedSet> = emptyList()) {
        val e = engine ?: return
        if (startingRound || busy || buyingHint) return
        startingRound = true
        val generation = ++roundGeneration
        val duration = roundSeconds
        scope.launch {
            try {
                val fresh = withContext(Dispatchers.Default) {
                    e.reseed(seed ?: System.nanoTime())
                    runCatching { if (rankedPlan.isNotEmpty()) e.newRankedRound(duration,rankedPlan) else e.newRound(duration, difficulty) }.getOrNull()
                }
                if (generation != roundGeneration || mode == AtelierMode.LOBBY) return@launch
                if (fresh == null) { loadFailed = true; return@launch }
                state = fresh
                feedback = null
                newBest = false
                hintsLeft = atelierRoundHintAllowance(mode == AtelierMode.DAILY || mode == AtelierMode.TOURNAMENT, MascotHints.freeHints)
                hintBought = false
                hintText = null
                combo = 0
                lastWordAt = 0L
                secondsLeft = duration
                roundDeadlineMs = android.os.SystemClock.elapsedRealtime() + duration * 1_000L
                roundKey += 1
            } finally { startingRound = false }
        }
    }

    LaunchedEffect(language, loadNonce) {
        roundGeneration += 1
        loadFailed = false
        engine = null
        state = null
        val dictionary = runCatching { SharedDictionaryService.preloadCanonical(context, language) }.getOrNull()
        val built = dictionary?.let { words ->
            withContext(Dispatchers.Default) { KelimeAtolyesiEngine(words, language).takeIf { it.playable } }
        }
        if (built == null) {
            loadFailed = true
            return@LaunchedEffect
        }
        engine = built
        // Rounds start from the lobby: the official daily race or free practice.
        // Do not restart a consumed ranked stage when dictionary/language changes mid-round.
        if (mode == AtelierMode.TOURNAMENT) toLobby() else if (mode != AtelierMode.LOBBY) startRound()
    }

    fun startTournament() {
        if (startingDaily || startingRound || busy || engine == null) return
        startingDaily = true
        val generation = roundGeneration
        scope.launch {
            try {
                gameRequestResult { com.sonharf.game.data.ThroneBackend.start(language) }
                    .onSuccess { entry ->
                        if (generation != roundGeneration) return@onSuccess
                        if (entry.rankedPlan.size != KelimeAtolyesiEngine.setsFor(entry.seconds)) {
                            lobbyNotice=sh("Sunucu geçerli harf setlerini hazırlayamadı.","The server could not prepare valid letter sets.")
                            return@onSuccess
                        }
                        tournamentEntry = entry
                        roundSeconds = entry.seconds
                        mode = AtelierMode.TOURNAMENT
                        autoTournament = true
                        readyForTournament = false
                        dailyLine = null
                        // Same letters for everyone in this stage of this tournament; harder each stage.
                        startRound(KelimeAtolyesiEngine.dailySeed(language, entry.seedKey), difficulty = entry.stage - 1, rankedPlan=entry.rankedPlan)
                    }.onFailure { lobbyNotice = sh("Bu aşamaya girilemedi. Önceki aşamayı ve kalan süreyi kontrol et.", "Unable to enter. Check the previous stage and remaining time.") }
            } finally { startingDaily = false }
        }
    }

    // "Hazırım": join stage 1 as soon as the tournament opens.
    LaunchedEffect(tournament, readyForTournament, mode) {
        val t = tournament ?: return@LaunchedEffect
        if (readyForTournament && mode == AtelierMode.LOBBY && t.active && t.stage == 1 && t.myStages.none { it.stage == 1 }) startTournament()
    }
    // Next stage starts by itself once this one is saved and the server opens the next.
    LaunchedEffect(tournament, state?.over, mode, savingTournament) {
        val t = tournament ?: return@LaunchedEffect
        val entry = tournamentEntry ?: return@LaunchedEffect
        if (mode != AtelierMode.TOURNAMENT || !autoTournament || state?.over != true || savingTournament) return@LaunchedEffect
        val saved = t.myStages.any { it.stage == entry.stage && it.finished }
        if (saved && entry.stage < 3 && t.active && t.stage == entry.stage + 1 && t.myStages.none { it.stage == entry.stage + 1 }) {
            SonHarfSoundFx.bonus()
            startTournament()
        }
    }

    fun startPractice() {
        if (startingRound || startingDaily || busy) return
        mode = AtelierMode.PRACTICE
        dailyLine = null
        startRound()
    }

    fun startDaily() {
        if (startingDaily || startingRound || busy || savingDaily || engine == null) return
        startingDaily = true
        dailySaveFailed = false
        lobbyNotice = null
        scope.launch {
            val started = gameRequestResult { AtelierCompetitionBackend.startDaily(language, roundSeconds) }.getOrNull()
            when {
                started == null -> lobbyNotice = sh("Yarış başlatılamadı. Bağlantını kontrol et.", "Could not start the race. Check your connection.")
                !started.started -> {
                    lobbyNotice = sh("Bugünkü hakkını zaten kullandın. Yarın yeni yarış!", "You already used today's try. New race tomorrow!")
                    boardNonce += 1
                }
                else -> {
                    raceBoard = if (!weeklyBoard) board else null
                    mode = AtelierMode.DAILY
                    dailyDay = started.day
                    dailyLine = null
                    startRound(KelimeAtolyesiEngine.dailySeed(language, started.day))
                }
            }
            startingDaily = false
        }
    }

    fun claimReward() {
        scope.launch {
            gameRequestResult { AtelierCompetitionBackend.claimWeeklyReward(language) }
                .onSuccess { r ->
                    lobbyNotice = if (r.claimed) sh("+${r.reward} Altın hesabına eklendi!", "+${r.reward} Gold added!")
                        else sh("Bu ödül alınamadı.", "This reward could not be claimed.")
                    if (r.claimed) SonHarfSoundFx.bonus()
                    boardNonce += 1
                }
                .onFailure { lobbyNotice = sh("Ödül alınamadı. Tekrar dene.", "Could not claim. Try again.") }
        }
    }

    // Absolute deadline catches up after backgrounding or a slow frame.
    LaunchedEffect(roundKey) {
        if (roundKey == 0) return@LaunchedEffect
        while (true) {
            delay(1_000)
            val current = state ?: break
            if (current.over) break
            secondsLeft = atelierRemainingSeconds(roundDeadlineMs, android.os.SystemClock.elapsedRealtime())
            if (secondsLeft == 0) {
                engine?.let { endRound(it.finish(current)) }
                break
            }
        }
    }

    LaunchedEffect(mode, roundKey, state?.over) {
        if (mode != AtelierMode.DAILY || state == null || state?.over == true) return@LaunchedEffect
        while (true) {
            gameRequestResult { AtelierCompetitionBackend.board(language, weekly = false, seconds = roundSeconds) }
                .onSuccess { raceBoard = it }
            delay(15_000)
        }
    }

    fun submit() {
        val e = engine ?: return
        val before = state ?: return
        if (busy || hintLoading || startingRound || before.over || before.picked.isEmpty()) return
        busy = true
        scope.launch {
            val result = try {
                withContext(Dispatchers.Default) { runCatching { e.submit(before) }.getOrNull() }
            } finally { busy = false }
            if (result == null) {
                feedback = AtelierFeedback(sh("Kelime kontrol edilemedi. Tekrar deneyebilirsin.", "Could not check the word. You can try again."), false, (feedback?.nonce ?: 0) + 1)
                return@launch
            }
            if (state !== before) return@launch // the round ended while the word was being checked
            val shown = KelimeAtolyesiEngine.display(result.word, language)
            val nonce = (feedback?.nonce ?: 0) + 1
            when (result.reject) {
                AtelierReject.TOO_SHORT -> feedback = AtelierFeedback(sh("En az 3 harf kullan.", "Use at least 3 letters."), false, nonce)
                AtelierReject.ALREADY_USED -> feedback = AtelierFeedback(sh("“$shown” bu turda kullanıldı.", "“$shown” was already used this round."), false, nonce)
                AtelierReject.NOT_IN_DICTIONARY -> feedback = AtelierFeedback(sh("“$shown” sözlükte yok.", "“$shown” is not in the dictionary."), false, nonce)
                AtelierReject.ROUND_OVER -> Unit
                null -> {
                    val now = android.os.SystemClock.elapsedRealtime()
                    combo = if (lastWordAt > 0L && now - lastWordAt <= COMBO_WINDOW_MS) combo + 1 else 1
                    lastWordAt = now
                    val comboBonus = if (combo >= 2 && before.rankedPlan.isEmpty()) (COMBO_STEP_POINTS * (combo - 1)).coerceAtMost(COMBO_MAX_BONUS) else 0
                    if (result.completed.isNotEmpty()) confettiNonce += 1
                    if (comboBonus > 0) comboNonce += 1
                    state = result.state.copy(score = result.state.score + comboBonus)
                    hintText = null
                    mascotAction = if (result.completed.isNotEmpty()) WordSiegeMascotAction.CLAP else WordSiegeMascotAction.HOP
                    mascotActionKey += 1
                    gain = result.gained + comboBonus
                    gainNonce += 1
                    val taskNote = if (result.completed.isNotEmpty()) {
                        sh(" · Görev +${result.taskPoints}", " · Task +${result.taskPoints}")
                    } else ""
                    val comboNote = if (comboBonus > 0) sh(" · KOMBO x$combo", " · COMBO x$combo") else ""
                    feedback = AtelierFeedback("$shown +${result.wordPoints}$taskNote$comboNote", true, nonce)
                    if (comboBonus > 0 && result.completed.isEmpty()) {
                        mascotAction = WordSiegeMascotAction.DANCE
                    }
                    if (result.completed.isNotEmpty()) {
                        happyUntil = System.currentTimeMillis() + 1_600
                        SonHarfSoundFx.missionComplete()
                    } else {
                        SonHarfSoundFx.puzzleSuccess()
                    }
                    return@launch
                }
            }
            shakeNonce += 1
            SonHarfSoundFx.puzzleError()
        }
    }

    fun askHint() {
        val e = engine ?: return
        val current = state ?: return
        if (hintsLeft <= 0 || current.over || busy || hintLoading) return
        hintLoading = true
        scope.launch {
            try {
                val word = withContext(Dispatchers.Default) {
                    val open = current.tasks.filter { !it.done }
                    val options = e.formable(current.pool.map { it.letter }, current.words.toSet())
                    if (open.isEmpty()) options.maxByOrNull { it.length }
                    else open.firstNotNullOfOrNull { task -> options.filter { task.matches(it) }.minByOrNull { it.length } }
                }
                if (state !== current || current.over) return@launch
                hintsLeft -= 1
                mascotAction = WordSiegeMascotAction.POINT
                mascotActionKey += 1
                hintText = if (word == null) sh("Harflerini incele, bir kelime saklanıyor!", "Look at the letters, a word is hiding!")
                    else sh("Cevap: ${MascotHints.full(word, language)}", "Answer: ${MascotHints.full(word, language)}")
            } finally { hintLoading = false }
        }
    }
    val hintScope = rememberCoroutineScope()
    fun buyHint() {
        if (!atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE) || buyingHint || hintBought || state?.over != false) return
        buyingHint = true
        hintScope.launch {
            try {
            val bought = gameRequestResult { com.sonharf.game.data.GameHintBackend.buyHint("kelime_atolyesi") }.getOrNull()
            if (bought != null) {
                hintBought = true
                hintsLeft += 1
                askHint()
            } else {
                hintText = sh("Altın yetmedi... biraz daha oynayıp biriktirelim!", "Not enough gold... let's play a bit more!")
            }
            } finally { buyingHint = false }
        }
    }
    // Hints won with a rewarded video are spent before any coins.
    val bankedHints = if (atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE)) RewardPassState.hints("kelime_atolyesi") else 0
    fun useBankedHint() {
        if (!atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE) || buyingHint || state?.over != false) return
        buyingHint = true
        hintScope.launch {
            try {
            if (gameRequestResult { RewardPassState.useHint("kelime_atolyesi") }.getOrDefault(false)) {
                hintsLeft += 1
                askHint()
            }
            } finally { buyingHint = false }
        }
    }

    Box(
        Modifier
            .fillMaxSize().then(flight.anchor())
            .background(Brush.verticalGradient(if (mode == AtelierMode.LOBBY) listOf(LobbyPalette.Ground, LobbyPalette.Ground) else listOf(AtelierUi.WoodTop, AtelierUi.WoodBottom))),
    ) {
        if (mode != AtelierMode.LOBBY && state?.over == false) {
            androidx.compose.foundation.Image(rememberArtPainter(R.drawable.royal_press, ArtCache.HERO_MAX_WIDTH_PX),
                null, contentScale=androidx.compose.ui.layout.ContentScale.Crop,modifier=Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                AtelierUi.WoodTop.copy(alpha=.90f),AtelierUi.WoodTop.copy(alpha=.24f),
                AtelierUi.WoodBottom.copy(alpha=.46f),AtelierUi.WoodBottom.copy(alpha=.76f)))))
        }
        // The clock and score stay pinned on top while playing; only the content below scrolls.
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val current = state
            if (mode != AtelierMode.LOBBY) Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AtelierTopBar(
                    seconds = secondsLeft,
                    score = current?.score ?: 0,
                    onBack = { if (mode == AtelierMode.LOBBY) onExit() else toLobby() },
                )
                if (mode == AtelierMode.TOURNAMENT && current != null && !current.over)
                    AtelierTournamentLive(tournament, tournamentEntry, myId, current.score)
            }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(contentScroll)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (mode == AtelierMode.LOBBY) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick=onExit){Icon(Icons.Rounded.ArrowBack,null,tint=AtelierUi.Ink)}
                    HfGameArt(R.drawable.kelime_atolyesi_game_icon,48.dp,48.dp,description=null)
                    Column(Modifier.padding(start=8.dp)) {
                        Text(sh("KELİME ATÖLYESİ","WORD WORKSHOP"),color=AtelierUi.Ink,fontSize=21.sp,fontWeight=FontWeight.Black)
                    }
                }
                RealmBanner(false, sh("Harf presi", "Letter press"),
                    sh("Yedi harften kelimeler üret, görevleri tamamla.", "Make words from seven letters and complete tasks."))
            } else {
            AtelierMascotRow(
                eveOwned = eveOwned,
                skin = mascotSkin,
                mood = when {
                    happyUntil > System.currentTimeMillis() || current?.over == true && current.everySetDone -> WordSiegeMascotEmotion.HAPPY
                    current != null && !current.over && secondsLeft <= 10 -> WordSiegeMascotEmotion.STRESSED
                    combo >= 2 && android.os.SystemClock.elapsedRealtime() - lastWordAt <= COMBO_WINDOW_MS -> WordSiegeMascotEmotion.EXCITED
                    else -> WordSiegeMascotEmotion.CALM
                },
                actionKey = mascotActionKey,
                action = mascotAction,
                hint = when {
                    mode == AtelierMode.LOBBY -> sh("Bugünün yarışına hazır mısın? Herkes aynı harflerle!", "Ready for today's race? Same letters for everyone!")
                    current?.over == true -> sh("Tur bitti.", "Round over.")
                    hintText != null -> hintText!!
                    else -> sh("Harflere dokun, kelimeni kur.", "Tap letters to build your word.")
                },
                hintsLeft = if (current != null && !current.over) hintsLeft + bankedHints else 0,
                canBuyHint = atelierAllowsPurchasedHints(mode == AtelierMode.PRACTICE) && current != null && !current.over && !hintBought,
                onHint = {
                    when {
                        hintsLeft > 0 -> askHint()
                        bankedHints > 0 -> useBankedHint()
                        mode == AtelierMode.PRACTICE -> buyHint()
                        else -> Unit
                    }
                },
            )
            }
            when {
                loadFailed -> AtelierLoadError { loadNonce += 1 }
                mode == AtelierMode.LOBBY -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AtelierLobby(
                    online = online,
                    board = board,
                    weekly = weeklyBoard,
                    loadingBoard = loadingBoard,
                    reward = reward,
                    notice = lobbyNotice,
                    starting = startingDaily || startingRound || busy || engine == null,
                    seconds = roundSeconds,
                    onSeconds = { roundSeconds = it },
                    onWeekly = { weeklyBoard = it },
                    onDaily = { startDaily() },
                    onPractice = { if (engine != null) startPractice() },
                    onAi = { aiPractice = true },
                    onClaim = { claimReward() },
                    tournament = {
                        if (tournament == null) {
                            TournamentConnection(scheduleFailed, online) {
                                scheduleFailed = false
                                scheduleRetry++
                            }
                        } else {
                            AtelierTournamentCompact(tournament, startingDaily || startingRound || engine == null,
                                onJoin = { startTournament() }, ready = readyForTournament,
                                onReady = { readyForTournament = true })
                        }
                    },
                    leaderboard = { if (tournament != null) AtelierTournamentLeaderboard(online) },
                )
                }
                current == null -> Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = AtelierUi.Green)
                        Text(sh("Harfler hazırlanıyor…", "Preparing letters…"), color = AtelierUi.InkMuted, fontSize = 14.sp)
                    }
                }
                current.over -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (mode == AtelierMode.TOURNAMENT && autoTournament) AtelierTournamentIntermission(
                        event = tournament, entry = tournamentEntry, myId = myId, stageScore = current.score,
                        saving = savingTournament, onLeave = { autoTournament = false; toLobby() },
                    )
                    if (mode == AtelierMode.TOURNAMENT && tournamentSaveFailed) {
                        Button(onClick = { saveTournament(current) }, enabled = !savingTournament) { Text(sh("Sonucu tekrar kaydet", "Retry saving result")) }
                    }
                    if (mode == AtelierMode.DAILY && dailySaveFailed) {
                        Button(onClick = { saveDaily(current) }, enabled = !savingDaily) { Text(sh("Sonucu tekrar kaydet", "Retry saving result")) }
                    }
                    // Between stages the intermission is the whole screen; the full result shows after the final.
                    if (!(mode == AtelierMode.TOURNAMENT && autoTournament && (tournamentEntry?.stage ?: 3) < 3)) AtelierResult(
                    state = current,
                    language = language,
                    best = best,
                    newBest = newBest,
                    daily = mode == AtelierMode.DAILY || mode == AtelierMode.TOURNAMENT,
                    dailyLine = dailyLine,
                    tournament = mode == AtelierMode.TOURNAMENT,
                    onNewRound = { if (mode != AtelierMode.PRACTICE) toLobby() else startRound() },
                    onLobby = { toLobby() },
                    onExit = onExit,
                )
                }
                else -> {
                    // Tasks and the word slot on top; the letter pool sits at the bottom right above
                    // Temizle / Gönder, where the thumbs are.
                    if (mode == AtelierMode.DAILY) AtelierRivalStrip(raceBoard, current.score)
                    AtelierMatchProgressCard(roundSeconds, secondsLeft, current, combo, best)
                    AtelierTasks(current, language)
                    AtelierSlot(current, language, flight, gain = gain, gainNonce = gainNonce, shakeNonce = shakeNonce) { index ->
                        SonHarfSoundFx.puzzleKey()
                        if (!busy && !hintLoading) { val current = state ?: return@AtelierSlot; flight.cancel(); state = current.unpickAt(index) }
                    }
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if(feedback==null)Color.Transparent else Color(0xDD151E28)),contentAlignment=Alignment.Center) { AtelierFeedbackLine(feedback) }
                    AtelierPool(current, language, flight) { tileId ->
                        SonHarfSoundFx.puzzleTap()
                        if (!busy && !hintLoading) {
                            val current = state ?: return@AtelierPool
                            state = current.pick(tileId)
                            val index = current.pool.indexOfFirst { it.id == tileId }
                            if (index >= 0 && state?.picked?.size == current.picked.size + 1) {
                                flight.send(tileId, KelimeAtolyesiEngine.display(current.pool[index].letter, language),
                                    index, current.picked.size)
                            }
                        }
                    }
                    AtelierActions(
                        canClear = current.picked.isNotEmpty() && !busy && !hintLoading,
                        canSubmit = current.picked.isNotEmpty() && !busy && !hintLoading,
                        onClear = { if (!busy && !hintLoading) { flight.cancel(); state = state?.clearPicks() } },
                        onShuffle = {
                            SonHarfSoundFx.puzzleTap()
                            if (!busy && !hintLoading) state = state?.let { it.copy(pool = it.pool.shuffled()) }
                        },
                        onSubmit = { flight.cancel(); submit() },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        }
        if (mode != AtelierMode.LOBBY) flight.Draw(Modifier.matchParentSize())
        ArenaMoveImpact(eventKey = if (gainNonce > 0 && state?.words?.isNotEmpty() == true && mode != AtelierMode.LOBBY) "$roundKey:$gainNonce" else null,
            label = if (combo >= 3) sh("KOMBO ×$combo · +$gain", "COMBO ×$combo · +$gain") else sh("KELİME TAMAM · +$gain", "WORD COMPLETE · +$gain"),
            accent = AtelierUi.Green, modifier = Modifier.matchParentSize(), bannerTop = 110.dp)
        ArenaCriticalFrame(secondsLeft, state?.over == false && mode != AtelierMode.LOBBY, Modifier.matchParentSize())
        AtelierConfetti(confettiNonce, Modifier.fillMaxSize())
        AtelierComboBanner(comboNonce, combo, Modifier.align(Alignment.Center))
    }
}

/** "KOMBO x3!" pops in the middle of the table and fades; never takes touches. */
@Composable
private fun AtelierComboBanner(nonce: Int, combo: Int, modifier: Modifier) {
    if (nonce == 0) return
    val t = remember(nonce) { Animatable(0f) }
    LaunchedEffect(nonce) { t.animateTo(1f, tween(1_100, easing = LinearEasing)) }
    val v = t.value
    if (v >= 1f) return
    val scale = if (v < .2f) .4f + .9f * (v / .2f) else 1.3f - .3f * ((v - .2f) / .8f)
    Text(
        sh("KOMBO x$combo!", "COMBO x$combo!"),
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = if (v < .7f) 1f else 1f - (v - .7f) / .3f
            rotationZ = -4f
        },
        color = AtelierUi.Gold,
        fontSize = 40.sp,
        fontWeight = FontWeight.Black,
        style = androidx.compose.ui.text.TextStyle(
            shadow = androidx.compose.ui.graphics.Shadow(Color(0x66000000), androidx.compose.ui.geometry.Offset(0f, 4f), 8f),
        ),
    )
}

/** A short burst of gold, green and cream confetti from the centre when a task is done. */
@Composable
private fun AtelierConfetti(nonce: Int, modifier: Modifier) {
    if (nonce == 0) return
    val t = remember(nonce) { Animatable(0f) }
    LaunchedEffect(nonce) { t.animateTo(1f, tween(1_200, easing = LinearEasing)) }
    if (t.value >= 1f) return
    val pieces = remember(nonce) {
        val r = kotlin.random.Random(nonce)
        List(28) { Triple(r.nextFloat() * 6.283f, .5f + r.nextFloat(), r.nextInt(3)) }
    }
    val colors = listOf(AtelierUi.Gold, AtelierUi.Green, Color(0xFFE57A73))
    androidx.compose.foundation.Canvas(modifier) {
        val v = t.value
        val origin = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * .42f)
        pieces.forEach { (angle, speed, color) ->
            val d = size.minDimension * .45f * speed * v
            val x = origin.x + kotlin.math.cos(angle) * d
            val y = origin.y + kotlin.math.sin(angle) * d + size.height * .25f * v * v
            drawRoundRect(
                color = colors[color].copy(alpha = (1f - v).coerceIn(0f, 1f)),
                topLeft = androidx.compose.ui.geometry.Offset(x, y),
                size = androidx.compose.ui.geometry.Size(14f, 8f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
            )
        }
    }
}

@Composable
private fun AtelierTopBar(seconds: Int, score: Int, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.Rounded.ArrowBack, sh("Geri", "Back"), tint = AtelierUi.Ink)
        }
        HfGameArt(R.drawable.kelime_atolyesi_game_icon, 56.dp, 56.dp, description = "Kelime Atölyesi")
        Spacer(Modifier.width(6.dp))
        Text(
            sh("Atölye", "Workshop"),
            modifier = Modifier.weight(1f),
            color = AtelierUi.Ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AtelierChip(
            label = sh("Süre", "Time"),
            value = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
            accent = if (seconds <= 10) AtelierUi.Danger else AtelierUi.Ink,
            pulse = seconds in 1..10,
        )
        Spacer(Modifier.width(8.dp))
        AtelierChip(label = sh("Puan", "Score"), value = score.toString(), accent = AtelierUi.Success)
    }
}

@Composable
private fun AtelierChip(label: String, value: String, accent: Color, pulse: Boolean = false) {
    val beat = if (pulse) {
        val animation by androidx.compose.animation.core.rememberInfiniteTransition(label = "chip")
            .animateFloat(1f, 1.035f, androidx.compose.animation.core.infiniteRepeatable(tween(600), androidx.compose.animation.core.RepeatMode.Reverse), label = "chip-beat")
        animation
    } else 1f
    Column(
        Modifier
            .graphicsLayer { if (pulse) { scaleX = beat; scaleY = beat } }
            .clip(RoundedCornerShape(12.dp))
            .background(AtelierUi.Cream)
            .border(1.dp, AtelierUi.TileEdge.copy(alpha = .6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = AtelierUi.InkMuted, fontSize = 10.sp)
        Text(value, color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AtelierMascotRow(
    eveOwned: Boolean,
    skin: WordSiegeMascotSkin?,
    mood: WordSiegeMascotEmotion,
    actionKey: Long,
    action: WordSiegeMascotAction?,
    hint: String,
    hintsLeft: Int,
    canBuyHint: Boolean,
    onHint: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Visual companion only: no speech bubble, no pop-ups.
        if (eveOwned) EveMascotBody(
            modifier = Modifier.size(width = 116.dp, height = 80.dp),
            action = action,
            actionKey = actionKey,
            emotion = mood,
        ) else if (skin != null) WordSiegeMascot(
            moveId = null,
            lastMoveMine = false,
            pendingCells = emptyList(),
            playerTurn = true,
            requestedEmotion = mood,
            modifier = Modifier.size(80.dp),
            actionKey = actionKey,
            action = action,
            skin = skin,
        )
        Spacer(Modifier.width(10.dp))
        Text(hint, color = AtelierUi.Ink, fontSize = 13.sp, modifier = Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(AtelierUi.Cream.copy(alpha=.94f)).padding(8.dp))
        if (hintsLeft > 0 || canBuyHint) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onHint,
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, AtelierUi.Gold),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AtelierUi.GoldSoft, contentColor = AtelierUi.Ink),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(
                    if (hintsLeft > 0) sh("💡 İpucu ($hintsLeft)", "💡 Hint ($hintsLeft)")
                    else "💡 ${com.sonharf.game.data.GameHintBackend.HINT_PRICE} ${goldUnit()}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun AtelierPool(state: AtelierState, language: String, flight: WorkshopFlight, onPick: (Long) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 10.dp
        val tile = min(60.dp, (maxWidth - gap * 3) / 4)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
            listOf(state.pool.take(4), state.pool.drop(4)).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { t ->
                        AtelierPoolTile(
                            letter = KelimeAtolyesiEngine.display(t.letter, language),
                            tileId = t.id,
                            position = flight.target(state.pool.indexOf(t), source = true),
                            size = tile,
                            used = t.id in state.picked,
                            onClick = { onPick(t.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AtelierPoolTile(letter: String, tileId: Long, position: Modifier, size: Dp, used: Boolean, onClick: () -> Unit) {
    // Each new tile (a fresh round or a refill) settles in with a short pop.
    val appear = remember(tileId) { Animatable(0f) }
    LaunchedEffect(tileId) { appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .82f, stiffness = 420f)) }
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val squeeze by androidx.compose.animation.core.animateFloatAsState(if (pressed) .96f else 1f, tween(110, easing = FastOutSlowInEasing), label = "tile-press")
    Box(
        Modifier.size(size).then(position)
            .clickable(interactionSource = press, indication = null, enabled = !used, onClick = onClick)
            .semantics { contentDescription = letter },
        contentAlignment = Alignment.Center,
    ) {
        DuelDie(letter, if (SonHarfCosmetics.darkArenaTheme) Color(0xFF303845) else Color(0xFFFAE7BA),
            if (SonHarfCosmetics.darkArenaTheme) Color.White else Color(0xFF39200C),
            Modifier.fillMaxSize().clearAndSetSemantics { }.graphicsLayer {
                scaleX = (.70f + .30f * appear.value) * squeeze
                scaleY = scaleX
                translationY = (1f - appear.value) * -this.size.height*.38f
                alpha = if (used) .24f else appear.value.coerceIn(0f, 1f)
            }, large = true, fontRatio = .64f,
            pitch = { 10f + (1f-appear.value)*28f + (1f-squeeze)*120f }, yaw = { 0f })
    }
}

@Composable
private fun AtelierTasks(state: AtelierState, language: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AtelierUi.WoodBottom.copy(alpha=.86f)).padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (state.everySetDone) sh("Tüm görevler tamam! Süre bitene kadar kelime kurmaya devam.", "All tasks done! Keep building words until time runs out.")
            else sh("Görev seti ${state.taskSet}/${state.taskSets} · ${state.completedTasks}/${state.totalTasks} görev", "Task set ${state.taskSet}/${state.taskSets} · ${state.completedTasks}/${state.totalTasks} tasks"),
            color = AtelierUi.Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
        )
        state.tasks.forEachIndexed { index, task -> AtelierTaskCard(index, task, language) }
        if(state.rankedPlan.isNotEmpty()) Text(
            if (state.rankedPlan.isNotEmpty()) sh("Yedi harf görev seti boyunca kalır. Üç görev tamamlanınca yeni harfler gelir.", "The seven letters stay for the set. Complete all three tasks to receive new letters.")
            else sh("Bir kelime, uyduğu tüm görevleri aynı anda tamamlar.", "One word completes every task it fits at once."),
            color = AtelierUi.InkMuted,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun AtelierTaskCard(index: Int, task: AtelierTask, language: String) {
    val background by animateColorAsState(if (task.done) AtelierUi.GreenSoft else AtelierUi.Cream.copy(alpha=.93f), tween(300), label = "task-bg")
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(task.done) {
        if (task.done) {
            pulse.snapTo(1.06f)
            pulse.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 35.dp)
            .graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(1.dp, if (task.done) AtelierUi.Green.copy(alpha = .7f) else AtelierUi.TileEdge.copy(alpha = .7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (task.done) AtelierUi.Green else AtelierUi.GoldSoft),
            contentAlignment = Alignment.Center,
        ) {
            if (task.done) {
                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
            } else {
                Text("${index + 1}", color = AtelierUi.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            atelierTaskText(task, language),
            modifier = Modifier.weight(1f),
            color = if (task.done) AtelierUi.Success else AtelierUi.Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "+${KelimeAtolyesiEngine.TASK_POINTS}",
            color = if (task.done) AtelierUi.Green else AtelierUi.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AtelierSlot(state: AtelierState, language: String, flight: WorkshopFlight, gain: Int, gainNonce: Int, shakeNonce: Int, onUnpick: (Int) -> Unit) {
    // A wrong word shakes the slot left and right; the letters stay where they are.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeNonce) {
        if (shakeNonce > 0) for (x in listOf(7f, -6f, 4f, -2f, 0f)) shake.animateTo(x, tween(45))
    }
    Column(Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.fillMaxWidth()) {
            AtelierPressRail(gainNonce)
            if(!arenaLightEffects()) DuelSparks(if(gainNonce>0)gainNonce.toLong() else null,Color(0xFFFFBE52),Modifier.matchParentSize(),landing=true)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 6.dp
            val cell = min(46.dp, (maxWidth - gap * 6) / 7)
            val letters = state.picked.mapNotNull { id -> state.pool.firstOrNull { it.id == id }?.letter }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                for (i in 0 until KelimeAtolyesiEngine.POOL_SIZE) {
                    val letter = letters.getOrNull(i)
                    Box(
                        Modifier
                            .size(cell).then(flight.target(i, source = false))
                            .clip(RoundedCornerShape(10.dp))
                            .background(arenaTileBrush(if (letter != null) AtelierUi.Cream else AtelierUi.WoodTop.copy(alpha = .7f)))
                            .arenaTileFinish()
                            .border(
                                1.dp,
                                if (letter != null) AtelierUi.Green.copy(alpha = .75f) else AtelierUi.TileEdge.copy(alpha = .55f),
                                RoundedCornerShape(10.dp),
                            )
                            .then(if (letter != null) Modifier.clickable { onUnpick(i) } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (letter != null && !flight.moving(state.picked[i])) {
                            val glyph = KelimeAtolyesiEngine.display(letter, language)
                            DuelDie(glyph, AtelierUi.Gold, Color(0xFF39200C), Modifier.fillMaxSize(),
                                gold = true, large = true, description = sh("Seçili $glyph", "Selected $glyph"),
                                pitch = { 10f }, yaw = { 0f })
                        }
                    }
                }
            }
            // The score float: drawn above the slot, never intercepts touches.
            if (gainNonce > 0) {
                val rise = remember(gainNonce) { Animatable(0f) }
                LaunchedEffect(gainNonce) { rise.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
                Text(
                    "+$gain",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            translationY = -rise.value * 46f
                            alpha = (1f - rise.value).coerceIn(0f, 1f)
                        },
                    color = AtelierUi.Green,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun AtelierFeedbackLine(feedback: AtelierFeedback?) {
    Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.Center) {
        if (feedback != null) {
            Text(
                feedback.text,
                color = if (feedback.positive) Color(0xFF96FFD2) else Color(0xFFFFBCA6),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AtelierActions(canClear: Boolean, canSubmit: Boolean, onClear: () -> Unit, onShuffle: () -> Unit, onSubmit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onClear,
            enabled = canClear,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AtelierUi.TileEdge),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = AtelierUi.Cream, contentColor = AtelierUi.Ink),
        ) {
            Text(sh("Temizle", "Clear"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = onShuffle,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AtelierUi.TileEdge),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = AtelierUi.GoldSoft, contentColor = AtelierUi.Ink),
        ) {
            Text("⟲", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onSubmit,
            enabled = canSubmit,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AtelierUi.Green,
                contentColor = Color.White,
                disabledContainerColor = AtelierUi.Green.copy(alpha = .35f),
                disabledContentColor = Color.White.copy(alpha = .85f),
            ),
        ) {
            Text(sh("Gönder", "Submit"), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AtelierResult(
    state: AtelierState,
    language: String,
    best: Int,
    newBest: Boolean,
    daily: Boolean,
    dailyLine: String?,
    onNewRound: () -> Unit,
    onLobby: () -> Unit,
    onExit: () -> Unit,
    tournament: Boolean = false,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AtelierUi.Cream)
            .border(1.dp, AtelierUi.Gold.copy(alpha = .55f), RoundedCornerShape(18.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (state.everySetDone) sh("Süre doldu · Tüm görevler tamam!", "Time's up · All tasks done!") else sh("Süre doldu!", "Time's up!"),
            color = AtelierUi.Ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Text("${state.score}", color = AtelierUi.Green, fontSize = 44.sp, fontWeight = FontWeight.Bold)
        if (daily) {
            Text(if (tournament) sh("TURNUVA", "TOURNAMENT") else sh("GÜNLÜK YARIŞ", "DAILY RACE"), color = AtelierUi.Gold, fontSize = 13.sp, fontWeight = FontWeight.Black)
            dailyLine?.let { Text(it, color = AtelierUi.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
        }
        Text(
            if (newBest) sh("Yeni en iyi skor!", "New best score!") else sh("En iyi: $best", "Best: $best"),
            color = if (newBest) AtelierUi.Gold else AtelierUi.InkMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            sh("Tamamlanan görevler: ${state.completedTasks}/${state.totalTasks}", "Tasks completed: ${state.completedTasks}/${state.totalTasks}"),
            color = AtelierUi.Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        state.tasks.forEach { task ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (task.done) "✓" else "–",
                    color = if (task.done) AtelierUi.Success else AtelierUi.InkMuted,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(24.dp),
                )
                Text(atelierTaskText(task, language), color = if (task.done) AtelierUi.Ink else AtelierUi.InkMuted, fontSize = 14.sp)
            }
        }
        if (state.words.isNotEmpty()) {
            Text(
                state.words.joinToString(" · ") { KelimeAtolyesiEngine.display(it, language) },
                color = AtelierUi.InkMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onNewRound,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AtelierUi.Green, contentColor = Color.White),
        ) {
            Text(if (daily) sh("Atölye Menüsü", "Workshop Menu") else sh("Yeni Tur", "New Round"), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        if (!daily) {
            OutlinedButton(
                onClick = onLobby,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AtelierUi.Gold),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AtelierUi.Ink),
            ) {
                Text(sh("Atölye Menüsü", "Workshop Menu"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        OutlinedButton(
            onClick = onExit,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AtelierUi.TileEdge),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AtelierUi.Ink),
        ) {
            Text(sh("Çık", "Exit"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AtelierLoadError(onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AtelierUi.Cream)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            sh("Sözlük yüklenemedi. İnternet bağlantını kontrol et.", "The dictionary could not be loaded. Check your connection."),
            color = AtelierUi.Ink,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AtelierUi.Green, contentColor = Color.White),
        ) {
            Text(sh("Tekrar dene", "Retry"))
        }
    }
}

@Composable
private fun AtelierMatchProgressCard(seconds: Int, remaining: Int, state: AtelierState, combo: Int, best: Int) {
    val phase = atelierMatchPhase(seconds, remaining)
    val title = when (phase) {
        AtelierMatchPhase.WARMUP -> sh("HAZIRLIK", "WARM-UP")
        AtelierMatchPhase.STRATEGY -> sh("STRATEJİ", "STRATEGY")
        AtelierMatchPhase.FINAL -> sh("FİNAL", "FINAL PUSH")
    }
    val objective = if (best > state.score) sh("Rekor için ${best - state.score + 1} puan", "${best - state.score + 1} points to beat your best")
        else sh("Çıtayı yükselt: uzun kelime + görev + seri", "Raise the bar: long words + tasks + streaks")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AtelierUi.Cream)
        .border(.8.dp, AtelierUi.Gold.copy(alpha = .5f), RoundedCornerShape(14.dp)).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = AtelierUi.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.weight(1f))
            Text(sh("${state.words.size} kelime · ${combo.coerceAtLeast(0)} seri", "${state.words.size} words · ${combo.coerceAtLeast(0)} streak"),
                color = AtelierUi.InkMuted, fontSize = 11.sp)
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { (1f - remaining.toFloat() / seconds.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)),
            color = if (phase == AtelierMatchPhase.FINAL) AtelierUi.Gold else AtelierUi.Green,
            trackColor = AtelierUi.TileUsed,
        )
        if (best>state.score && best-state.score<200) Text(objective, color = AtelierUi.Ink, fontSize = 12.sp, maxLines = 2)
    }
}

private fun atelierStageName(stage: Int): String = when (stage) {
    1 -> sh("Hazırlık", "Warm-up")
    2 -> sh("Yarı Final", "Semi-final")
    else -> sh("Final", "Final")
}

/** Your live place in the tournament while you play: rank, players, and the gap to the leader. */
@Composable
private fun AtelierTournamentLive(
    event: com.sonharf.game.data.AtelierTournament?,
    entry: com.sonharf.game.data.TournamentEntry?,
    myId: String?,
    liveScore: Int,
) {
    val rows = event?.rows.orEmpty()
    val earlier = rows.firstOrNull { it.userId == myId }?.score ?: 0
    val mine = earlier + liveScore
    val rivals = rows.filter { it.userId != myId }
    val rank = 1 + rivals.count { it.score > mine }
    val players = maxOf(rows.size + if (rows.none { it.userId == myId }) 1 else 0, 1)
    val leader = rivals.maxByOrNull { it.score }
    val pulse by rememberInfiniteTransition(label = "live").animateFloat(.35f, 1f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "dot")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(Brush.horizontalGradient(listOf(Color(0xFF0D3C48), Color(0xFF14596A))))
        .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFE5484D).copy(alpha = pulse)))
        Column(Modifier.weight(1f)) {
            Text(sh("CANLI · ${atelierStageName(entry?.stage ?: 1).uppercase()} · ×${entry?.multiplier ?: 1.5}",
                "LIVE · ${atelierStageName(entry?.stage ?: 1).uppercase()} · ×${entry?.multiplier ?: 1.5}"),
                color = Color(0xFFF2C14E), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text(when {
                leader == null -> sh("Lider sensin! Farkı aç.", "You lead! Pull away.")
                mine > leader.score -> sh("Lider sensin! ${leader.name} ${mine - leader.score} puan geride.", "You lead! ${leader.name} is ${mine - leader.score} behind.")
                else -> sh("Lider ${leader.name} · ${leader.score - mine + 1} puanla geçersin", "Leader ${leader.name} · ${leader.score - mine + 1} to pass")
            }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("#$rank", color = Color(0xFFF2C14E), fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(sh("$players oyuncu", "$players players"), color = Color.White.copy(alpha = .8f), fontSize = 10.sp)
        }
    }
}

/** Between stages: your stage score, the clock to the next stage (which starts by itself) and the live board. */
@Composable
private fun AtelierTournamentIntermission(
    event: com.sonharf.game.data.AtelierTournament?,
    entry: com.sonharf.game.data.TournamentEntry?,
    myId: String?,
    stageScore: Int,
    saving: Boolean,
    onLeave: () -> Unit,
) {
    val stage = entry?.stage ?: 1
    val now = serverNow(event?.serverTime.orEmpty(), entry?.eventStart)
    val nextOpens = tournamentTimeMillis(event?.stageEnds.orEmpty())
    val rows = event?.rows.orEmpty()
    val myRank = rows.firstOrNull { it.userId == myId }?.rank
    GameEventStage {
        EventTag(sh("${stage}. AŞAMA TAMAM", "STAGE $stage DONE"))
        Text(sh("$stageScore puan", "$stageScore points"), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        if (myRank != null) Text(sh("Turnuvada şu an ${myRank}. sıradasın", "You are #$myRank in the tournament"), color = EventGold, fontWeight = FontWeight.Bold)
        if (stage < 3) {
            Text(sh("Sıradaki: ${atelierStageName(stage + 1)} · ${stage + 1} dk · daha zor görevler, yeni harfler",
                "Next: ${atelierStageName(stage + 1)} · ${stage + 1} min · harder tasks, new letters"),
                color = Color.White.copy(alpha = .9f), fontSize = 12.sp)
            EventCountdown(when {
                saving -> "—:—:—"
                now == 0L || nextOpens == 0L -> "—:—:—"
                else -> tournamentClockText(nextOpens, now)
            })
            Text(sh("Aşama açılınca oyun kendiliğinden başlar. Bu ekranda kal!", "The game starts by itself when the stage opens. Stay here!"),
                color = EventGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        } else {
            Text(sh("Turnuva bitti! Kürsü son sıralamayla belirlenir.", "Tournament over! The final ranking sets the podium."),
                color = Color.White, fontSize = 13.sp)
        }
        if (rows.isNotEmpty()) {
            Text(sh("CANLI SIRALAMA", "LIVE RANKING"), color = EventGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
            rows.take(5).forEach { row ->
                val me = row.userId == myId
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (me) EventGold.copy(alpha = .22f) else Color.Transparent).padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${row.rank}.", Modifier.width(28.dp), color = EventGold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Text(if (me) sh("${row.name} (sen)", "${row.name} (you)") else row.name, Modifier.weight(1f), color = Color.White,
                        fontSize = 13.sp, fontWeight = if (me) FontWeight.Black else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${row.stages}/3 · ${row.score}", color = Color.White, fontSize = 12.sp)
                }
            }
        }
        if (stage < 3) TextButton(onClick = onLeave) { Text(sh("Turnuvadan ayrıl", "Leave the tournament"), color = Color.White.copy(alpha = .75f)) }
    }
}
