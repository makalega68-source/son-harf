package com.sonharf.game

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Restarts a live watch after any failure (bounded back-off) instead of letting it end. */
private fun <T> kotlinx.coroutines.flow.Flow<T>.premierKeepAlive(onFailure: () -> Unit = {}): kotlinx.coroutines.flow.Flow<T> =
    retryWhen { cause, attempt ->
        if (cause is kotlinx.coroutines.CancellationException) return@retryWhen false
        onFailure()
        delay((600L * (attempt + 1)).coerceAtMost(3_000L))
        true
    }

private enum class PremierStage { Loading, Lobby, Searching, Vs, Playing, Finished }
internal data class PremierMoveFeedback(val accepted: Boolean, val message: String)
private const val PREMIER_TURN_SECONDS = 15
private const val PREMIER_RECONNECT_SECONDS = 60
// The server starts a new round's first turn clock this much later (online and AI alike).
private const val PREMIER_ROUND_BREAK_SECONDS = 10
// The "round over" banner stays alone on screen this long before the break screen opens.
private const val PREMIER_ROUND_END_BANNER_MS = 4_000L

/** Son Harf arena colours; the Black Theme swaps in graphite surfaces and black-gold tiles. */
private object PremierUi {
    val Background: Color get() = SonHarfTheme.archived?.ground ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF101419) else if (SonHarfCosmetics.petrolMenus) Color(0xFF0E3E4A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEFE3CC) else Color(0xFFE6ECF2)
    val Surface: Color get() = SonHarfTheme.archived?.surface ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1C222A) else if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)
    val Ink: Color get() = SonHarfTheme.archived?.ink ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFEEF2F6) else if (SonHarfCosmetics.petrolMenus) Color(0xFFF2F8F9) else if (SonHarfCosmetics.walnutTheme) Color(0xFF3A2417) else Color(0xFF243142)
    val Muted: Color get() = SonHarfTheme.archived?.muted ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFA3AFBD) else if (SonHarfCosmetics.petrolMenus) Color(0xFFA8C8CF) else if (SonHarfCosmetics.walnutTheme) Color(0xFF7A6650) else Color(0xFF6B7A8C)
    val Ocean: Color get() = SonHarfTheme.archived?.ink ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFB8C9DE) else if (SonHarfCosmetics.petrolMenus) Color(0xFFBFE3EA) else if (SonHarfCosmetics.walnutTheme) Color(0xFF4A2E1C) else Color(0xFF2C3E55)
    val OceanDeep = Color(0xFF3E9F4D)
    val Sky = Color(0xFF5DADE2)
    val Ice: Color get() = SonHarfTheme.archived?.raised ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF232A33) else if (SonHarfCosmetics.petrolMenus) Color(0xFF175B6B) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF3E8D2) else Color(0xFFF3F6F9)
    val Border: Color get() = SonHarfTheme.archived?.edge ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF313A46) else if (SonHarfCosmetics.petrolMenus) Color(0xFF2A7486) else if (SonHarfCosmetics.walnutTheme) Color(0xFFCDB58E) else Color(0xFFD2DBE5)
    val Green = Color(0xFF3E9F4D)
    val GreenSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1F3525) else if (SonHarfCosmetics.petrolMenus) Color(0xFF1D5E45) else if (SonHarfCosmetics.walnutTheme) Color(0xFFE3EBCF) else Color(0xFFE1F2E3)
    val Red = Color(0xFFD0514A)
    val RedSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A2322) else if (SonHarfCosmetics.petrolMenus) Color(0xFF4A3036) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5DDD3) else Color(0xFFFBE4E2)
    val Gold = Color(0xFFE0A82E)
    val GoldSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A3020) else if (SonHarfCosmetics.petrolMenus) Color(0xFF4A4A2C) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5E3BD) else Color(0xFFFFF3D6)
}

private object PremierArenaSky {
    val BackgroundTop: Color get() = SonHarfTheme.archived?.ground ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF101419) else if (SonHarfCosmetics.petrolMenus) Color(0xFF0E3E4A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEFE3CC) else Color(0xFFE6ECF2)
    val BackgroundMid: Color get() = SonHarfTheme.archived?.surface ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF12171D) else if (SonHarfCosmetics.petrolMenus) Color(0xFF0F4350) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEBDDC3) else Color(0xFFE9EEF3)
    val BackgroundBottom: Color get() = SonHarfTheme.archived?.raised ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF151A21) else if (SonHarfCosmetics.petrolMenus) Color(0xFF0B323C) else if (SonHarfCosmetics.walnutTheme) Color(0xFFE6D6B9) else Color(0xFFEDF1F5)
    val Surface: Color get() = SonHarfTheme.archived?.surface ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1C222A) else if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)
    val SurfaceBlue: Color get() = SonHarfTheme.archived?.raised ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF232A33) else if (SonHarfCosmetics.petrolMenus) Color(0xFF175B6B) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF3E8D2) else Color(0xFFF3F6F9)
    val Ink: Color get() = SonHarfTheme.archived?.ink ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFEEF2F6) else if (SonHarfCosmetics.petrolMenus) Color(0xFFF2F8F9) else if (SonHarfCosmetics.walnutTheme) Color(0xFF3A2417) else Color(0xFF243142)
    val Muted: Color get() = SonHarfTheme.archived?.muted ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFA3AFBD) else if (SonHarfCosmetics.petrolMenus) Color(0xFFA8C8CF) else if (SonHarfCosmetics.walnutTheme) Color(0xFF7A6650) else Color(0xFF6B7A8C)
    val Ocean: Color get() = SonHarfTheme.archived?.ink ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFB8C9DE) else if (SonHarfCosmetics.petrolMenus) Color(0xFFBFE3EA) else if (SonHarfCosmetics.walnutTheme) Color(0xFF4A2E1C) else Color(0xFF2C3E55)
    val OceanDeep = Color(0xFF22324A)
    val Border: Color get() = SonHarfTheme.archived?.edge ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF313A46) else if (SonHarfCosmetics.petrolMenus) Color(0xFF2A7486) else if (SonHarfCosmetics.walnutTheme) Color(0xFFCDB58E) else Color(0xFFD2DBE5)
    val Rival = Color(0xFFD0514A)
    val RivalSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A2322) else if (SonHarfCosmetics.petrolMenus) Color(0xFF4A3036) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5DDD3) else Color(0xFFFBE4E2)
    val Green = Color(0xFF3E9F4D)
    val GreenSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1F3525) else if (SonHarfCosmetics.petrolMenus) Color(0xFF1D5E45) else if (SonHarfCosmetics.walnutTheme) Color(0xFFE3EBCF) else Color(0xFFE1F2E3)
    val Gold = Color(0xFFE0A82E)
    val GoldSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A3020) else if (SonHarfCosmetics.petrolMenus) Color(0xFF4A4A2C) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5E3BD) else Color(0xFFFFF3D6)
    val Red = Color(0xFFD0514A)
    val RedSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A2322) else if (SonHarfCosmetics.petrolMenus) Color(0xFF4A3036) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5DDD3) else Color(0xFFFBE4E2)
}

private fun pt(language: String, tr: String, en: String): String = if (language == "en") en else tr
private fun premierLocale(language: String): Locale = if (language == "en") Locale.ENGLISH else Locale.forLanguageTag("tr-TR")
private fun premierUpper(value: String, language: String): String = value.uppercase(premierLocale(language))

internal fun premierPreparationSeconds(ms: Long, roundStart: Boolean): Int {
    if (!roundStart) return 0
    val prep = (ms - PREMIER_TURN_SECONDS * 1000L).coerceIn(0L, PREMIER_ROUND_BREAK_SECONDS * 1000L)
    return ((prep + 999L)/1000L).toInt()
}

// The room row and the word history are two separate network streams. Never present the next
// word against the old turn. Keep the last confirmed frame until both sides of the move arrive.
internal fun <T> stableDuelWords(previous: List<T>, incoming: List<T>, accepted: Int, roundCount:Int): List<T> =
    when {
        incoming.size == accepted -> incoming
        roundCount == 0 -> emptyList()
        else -> previous
    }

internal fun premierRemainingTurnSecondsFromMillis(remainingMillis: Long): Int {
    if (remainingMillis <= 0L) return 0
    return ((remainingMillis + 999L) / 1000L).coerceIn(1L, PREMIER_TURN_SECONDS.toLong()).toInt()
}

internal fun premierRemainingTurnSeconds(deadline: Instant, now: Instant = Instant.now()): Int =
    premierRemainingTurnSecondsFromMillis(Duration.between(now, deadline).toMillis())

internal fun premierRemainingReconnectSecondsFromMillis(remainingMillis: Long): Int {
    if (remainingMillis <= 0L) return 0
    return ((remainingMillis + 999L) / 1000L).coerceIn(1L, PREMIER_RECONNECT_SECONDS.toLong()).toInt()
}

/** Two server timestamps name the same moment (formats may differ); unparseable ones compare as text. */
private fun premierSameInstant(a: String?, b: String?): Boolean {
    if (a == b) return true
    val left = parseServerInstant(a)
    val right = parseServerInstant(b)
    return left != null && left == right
}

/** A turn clock read from the server: [remainingMs] were left at [anchoredAt] (elapsedRealtime). */
internal data class PremierTurnClockAnchor(val roomId: String, val deadline: Instant, val remainingMs: Long, val anchoredAt: Long)

/**
 * True when [after] moved the turn on from [before]. An RPC that answers with the room unchanged
 * (e.g. `claim_turn_timeout` while the server clock still has time left) is not progress: taking
 * it as progress left the countdown frozen on its last second.
 */
internal fun premierTurnStateChanged(before: GameRoomDto, after: GameRoomDto): Boolean =
    before.id != after.id ||
        !premierSameInstant(before.turnDeadline, after.turnDeadline) ||
        before.currentPlayerId != after.currentPlayerId ||
        before.status != after.status ||
        before.roundNo != after.roundNo ||
        before.validWordCount != after.validWordCount ||
        before.botTurn != after.botTurn ||
        before.winnerId != after.winnerId ||
        before.disconnectedPlayerId != after.disconnectedPlayerId ||
        !premierSameInstant(before.reconnectDeadline, after.reconnectDeadline)

/** Identifies one room/word-list disagreement, so giving up on it never unlocks a later one. */
private fun premierSyncGateKey(room: GameRoomDto, words: List<GameWordDto>): String =
    "${room.id}:${room.validWordCount}:${words.size}"

/** A live room only moves forward: to sudden death, then to a result. */
private fun premierStatusRank(room: GameRoomDto): Int = when {
    room.isPremierFinished() -> 2
    room.status == "sudden_death" -> 1
    else -> 0
}

/**
 * True when [candidate] is an older snapshot of the same room than [current]. The room poll, the
 * word poll and the screen's own RPC answers land out of order; accepting an older room briefly
 * brought back the previous turn (timer restarted, keyboard re-enabled).
 *
 * Ordered by: result/sudden death, round, accepted words (words.size always equals
 * valid_word_count), then, for a missed turn in the same round, the later turn deadline.
 */
internal fun premierRoomSnapshotIsOlder(candidate: GameRoomDto, current: GameRoomDto): Boolean {
    if (candidate.id != current.id) return false
    if (candidate.actionSeq != current.actionSeq) return candidate.actionSeq < current.actionSeq
    val rank = premierStatusRank(candidate).compareTo(premierStatusRank(current))
    if (rank != 0) return rank < 0
    if (current.isPremierFinished()) return false
    if (candidate.roundNo != current.roundNo) return candidate.roundNo < current.roundNo
    if (candidate.validWordCount != current.validWordCount) return candidate.validWordCount < current.validWordCount
    // Same round and word count: only a missed turn (timeout, rejected word) moves the turn.
    if (candidate.currentPlayerId == current.currentPlayerId && candidate.botTurn == current.botTurn) return false
    val candidateDeadline = parseServerInstant(candidate.turnDeadline)
    val currentDeadline = parseServerInstant(current.turnDeadline)
    if (candidateDeadline != null && currentDeadline != null) return candidateDeadline.isBefore(currentDeadline)
    // Against the AI a missed human turn hands the move to the AI (no deadline). Going back to the
    // human without a new word only happens when the AI itself missed.
    if (current.isBot && current.botTurn && !candidate.botTurn) return candidate.lastEvent != "bot_missed"
    if (current.isBot && !current.botTurn && candidate.botTurn) return current.lastEvent == "bot_missed"
    return false
}

@Composable
fun PremierWordDuelScreen() {
    var showDailyChain by remember { mutableStateOf(false) }
    if (showDailyChain) {
        DailyLastLetterScreen(SharedDictionaryService.canonicalLanguage(SonHarfUiState.language)) { showDailyChain = false }
        return
    }
    if (!SupabaseProvider.configured) {
        PremierCenteredMessage(
            title = sh("Sunucu bağlantısı yok", "Server connection unavailable"),
            detail = sh("Supabase yapılandırması olmadan online düello başlatılamaz.", "Online duel cannot start without Supabase configuration."),
            action = sh("ANA MENÜ", "HOME"),
            onAction = { SonHarfUiState.homeRequest += 1 },
        )
        return
    }

    val backend = remember { OnlineGameBackend() }
    val scope = rememberCoroutineScope()
    val foreground = rememberAppForeground()
    val haptics = LocalHapticFeedback.current
    var stage by remember { mutableStateOf(PremierStage.Loading) }
    var language by remember { mutableStateOf(SharedDictionaryService.canonicalLanguage(SonHarfUiState.language)) }
    var me by remember { mutableStateOf<ProfileDto?>(null) }
    var opponent by remember { mutableStateOf<ProfileDto?>(null) }
    var room by remember { mutableStateOf<GameRoomDto?>(null) }
    var waitingRematchId by remember { mutableStateOf<String?>(null) }
    var words by remember { mutableStateOf<List<GameWordDto>>(emptyList()) }
    var chat by remember { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var botChat by remember { mutableStateOf<List<ChatMessageDto>>(emptyList()) }
    var botChatSequence by remember { mutableLongStateOf(-1L) }
    var input by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showForfeit by remember { mutableStateOf(false) }
    var showQuickChat by remember { mutableStateOf(false) }
    var unreadChatCount by remember { mutableIntStateOf(0) }
    var floatingMessage by remember { mutableStateOf<ChatMessageDto?>(null) }
    var moveFeedback by remember { mutableStateOf<PremierMoveFeedback?>(null) }
    var reviewWord by remember(room?.id) { mutableStateOf<String?>(null) }
    var turnSeconds by remember { mutableIntStateOf(PREMIER_TURN_SECONDS) }
    var botThinking by remember { mutableStateOf(false) }
    var prepSeconds by remember { mutableIntStateOf(0) }
    var botPrepSeconds by remember { mutableIntStateOf(0) }
    // The last server-anchored turn clock. When the clock effect restarts for the same deadline it
    // resumes this instead of the phone's estimate: a phone clock running behind the server used to
    // pin the round break at 10 on every restart.
    var turnClockAnchor by remember { mutableStateOf<PremierTurnClockAnchor?>(null) }

    suspend fun ensureMe(): ProfileDto {
        if (backend.currentUserId() == null) backend.ensurePlayer(pt(language, "Oyuncu", "Player"))
        val id = requireNotNull(backend.currentUserId())
        return gameRequestResult { backend.getProfile(id) }
            .getOrElse { backend.ensurePlayer(pt(language, "Oyuncu", "Player")) }
            .also { me = it }
    }

    // Every room update of the running match goes through here, so an older snapshot (a slow
    // poll landing after a newer RPC answer) can never bring back the previous turn.
    fun acceptRoom(next: GameRoomDto): Boolean {
        val current = room
        if (current != null && next.id != current.id) return false
        if (current != null && premierRoomSnapshotIsOlder(next, current)) return false
        room = next
        return true
    }

    // The word list only grows within a match; an older poll must not shrink it.
    fun acceptWords(next: List<GameWordDto>) {
        if (next.any { it.roomId != room?.id }) return
        val current = words
        if (current.isNotEmpty() && next.size < current.size && current.first().roomId == room?.id) return
        words = next
    }
    var syncGateOpenFor by remember { mutableStateOf<String?>(null) }

    suspend fun adoptRoom(next: GameRoomDto, cinematic: Boolean) {
        val previousRoomId = room?.id
        room = next
        if (previousRoomId != next.id) {
            waitingRematchId = null
            botChat = emptyList()
            words = emptyList()
            chat = emptyList()
            showQuickChat = false
            unreadChatCount = 0
        }
        language = SharedDictionaryService.canonicalLanguage(next.language)
        SonHarfUiState.language = language
        val loaded = coroutineScope {
            val opponentTask = async { gameRequestResult { backend.getPremierOpponent(next) }.getOrNull() }
            val wordsTask = async { gameRequestResult { backend.getWords(next.id) }.getOrDefault(emptyList()) }
            val chatTask = async { if (next.isBot) emptyList() else gameRequestResult { backend.getChat(next.id) }.getOrDefault(emptyList()) }
            Triple(opponentTask.await(), wordsTask.await(), chatTask.await())
        }
        if (room?.id != next.id) return
        opponent = loaded.first
        acceptWords(loaded.second)
        chat = loaded.third
        GameChatBadge.update(next.id, chat.map { it.id to (it.senderId != backend.currentUserId()) }, open = showQuickChat)
        unreadChatCount = GameChatBadge.unread
        stage = when {
            next.isPremierFinished() -> PremierStage.Finished
            cinematic -> PremierStage.Vs
            else -> PremierStage.Playing
        }
    }

    var sendingChat by remember { mutableStateOf(false) }
    // One way to send chat, used by the chat sheet and by the quick messages between rounds.
    fun sendChatMessage(message: String) {
        val active = room ?: return
        if (sendingChat || message.isBlank()) return
        sendingChat = true
        scope.launch {
            try {
            if (active.isBot) {
                val myId = backend.currentUserId().orEmpty()
                botChatSequence -= 1L
                botChat = botChat + ChatMessageDto(
                    id = botChatSequence,
                    roomId = active.id,
                    senderId = myId,
                    body = message.trim().take(300),
                    createdAt = Instant.now().toString(),
                )
                notice = ""
                SonHarfSoundFx.softNotify()
                delay(650)
                if (room?.id != active.id) return@launch
                botChatSequence -= 1L
                val reply = ChatMessageDto(
                    id = botChatSequence,
                    roomId = active.id,
                    senderId = "bot:${active.id}",
                    body = premierBotChatReply(language, message),
                    createdAt = Instant.now().toString(),
                )
                botChat = botChat + reply
                // The answer also pops up above the board, so it is seen without opening the chat.
                if (!showQuickChat) {
                    floatingMessage = reply
                    unreadChatCount += 1
                }
            } else {
                gameRequestResult {
                    backend.sendChat(active.id, message)
                    backend.getChat(active.id)
                }.onSuccess { refreshed ->
                    if (room?.id == active.id) {
                        chat = refreshed
                        GameChatBadge.update(active.id, refreshed.map { it.id to (it.senderId != backend.currentUserId()) }, open = showQuickChat)
                        unreadChatCount = GameChatBadge.unread
                        notice = ""
                    }
                }.onFailure { notice = premierError(language, it.message.orEmpty()) }
            }
            } finally { sendingChat = false }
        }
    }

    LaunchedEffect(Unit) {
        gameRequestResult {
            val player = ensureMe()
            val requested = SonHarfLaunchConfig.pendingRoomId
            SonHarfLaunchConfig.pendingRoomId = null
            val found = if (requested != null) backend.getRoom(requested).also {
                check(player.id == it.hostId || player.id == it.guestId) { "not_room_member" }
            } else backend.findPremierActiveRoom()
            val active = if (found?.isBot == true && found.isPremierLive()) {
                gameRequestResult { backend.resumePremierBotMatch(found.id) }.getOrDefault(found)
            } else {
                found
            }
            if (active != null) {
                adoptRoom(active, cinematic = false)
                notice = pt(language, "${player.displayName}, aktif maçına dönüldü.", "${player.displayName}, your active match was restored.")
            } else {
                stage = PremierStage.Lobby
            }
        }.onFailure {
            notice = pt(language, "Bağlantı kurulamadı.", "Could not connect.")
            stage = PremierStage.Lobby
        }
    }

    LaunchedEffect(room?.id) {
        val active = room ?: return@LaunchedEffect
        // A failed read must never end the watch: a stopped room watch froze the arena and, with
        // no presence heartbeat left, the server counted the player as gone and ended the match.
        // Each watch restarts itself after a short back-off instead.
        val reconnecting = pt(language, "Bağlantı yenileniyor…", "Reconnecting…")
        launch {
            backend.observeRoom(active.id)
                .premierKeepAlive { notice = reconnecting }
                .collect { next ->
                    if (notice == reconnecting) notice = ""
                    if (acceptRoom(next) && next.isPremierFinished()) stage = PremierStage.Finished
                }
        }
        launch {
            backend.observeWords(active.id)
                .premierKeepAlive()
                .collect { acceptWords(it) }
        }
        if (!active.isBot) launch {
            backend.observeChat(active.id)
                .premierKeepAlive()
                .collect { next ->
                    if (room?.id != active.id) return@collect
                    val previousId = chat.lastOrNull()?.id
                    chat = next
                    GameChatBadge.update(active.id, next.map { it.id to (it.senderId != backend.currentUserId()) }, open = showQuickChat)
                    unreadChatCount = GameChatBadge.unread
                    val latest = next.lastOrNull()
                    if (latest != null && latest.id != previousId && latest.senderId != backend.currentUserId()) {
                        floatingMessage = latest

                    }
                }
        }
    }

    // Negotiate the final once per player and room; mixed-version matches retain their original rules.
    LaunchedEffect(room?.id, foreground) {
        if (!foreground) return@LaunchedEffect
        val id = room?.id ?: return@LaunchedEffect
        while (room?.id == id) {
            val active = room ?: break
            if (active.roundNo >= 3 || active.isPremierFinished()) break
            val mineReady = if (backend.currentUserId() == active.hostId) active.finalV1HostReady else active.finalV1GuestReady
            if (mineReady) break
            val registered = gameRequestResult { backend.registerPremierFinal(id) }.getOrNull()
            if (registered != null) { acceptRoom(registered); break }
            delay(3_000L)
        }
    }

    // The room and the word list are polled separately. When they disagree for a moment, fetch
    // both again; if fresh copies still disagree, stop gating so the player is never locked out.
    LaunchedEffect(stage, room?.id, room?.validWordCount, words.size) {
        val active = room ?: return@LaunchedEffect
        if (stage != PremierStage.Playing || words.size == active.validWordCount) return@LaunchedEffect
        delay(900)
        gameRequestResult { backend.getWords(active.id) }.getOrNull()?.let { acceptWords(it) }
        if (words.size == room?.validWordCount) return@LaunchedEffect
        gameRequestResult { backend.getRoom(active.id) }.getOrNull()?.let { acceptRoom(it) }
        delay(1_500)
        val latest = room ?: return@LaunchedEffect
        if (words.size != latest.validWordCount) syncGateOpenFor = premierSyncGateKey(latest, words)
    }

    LaunchedEffect(showQuickChat, chat, room?.id) {
        val active = room ?: return@LaunchedEffect
        if (!active.isBot) {
            GameChatBadge.update(active.id, chat.map { it.id to (it.senderId != backend.currentUserId()) }, open = showQuickChat)
            unreadChatCount = GameChatBadge.unread
        } else if (showQuickChat) unreadChatCount = 0
    }

    LaunchedEffect(floatingMessage?.id) {
        if (floatingMessage != null) {
            delay(2600)
            floatingMessage = null
        }
    }

    // In the arena a notice is brief: it shares its line with the hint button, and a notice left
    // there (a restored-match greeting, a passed reconnect) used to hide the hint for the match.
    LaunchedEffect(notice, stage) {
        if (stage == PremierStage.Playing && notice.isNotBlank()) {
            delay(5_000)
            notice = ""
        }
    }

    LaunchedEffect(moveFeedback) {
        if (moveFeedback != null) {
            delay(2200)
            moveFeedback = null
        }
    }

    LaunchedEffect(turnSeconds, stage, room?.disconnectedPlayerId, room?.currentPlayerId) {
        val reconnectGraceActive = room?.disconnectedPlayerId != null &&
            room?.disconnectedPlayerId == room?.currentPlayerId
        if (stage == PremierStage.Playing && room?.finalV1StartAt == null && room?.currentPlayerId == backend.currentUserId() &&
            room?.botTurn == false && !reconnectGraceActive && turnSeconds in 1..5) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(stage, room?.id) {
        if (stage == PremierStage.Vs && room != null) {
            delay(3000)
            if (room?.isPremierFinished() == true) stage = PremierStage.Finished else stage = PremierStage.Playing
        }
    }

    // Keyed on the round and the room's own word count, so a bot turn that follows another bot
    // turn (e.g. the bot opening a round right after it missed) still runs. The polled word list
    // is not a key: it lands a moment after the room row and used to restart the AI's round
    // break and "thinking" pause half-way.
    LaunchedEffect(stage, room?.id, room?.botTurn, room?.status, room?.roundNo, room?.validWordCount) {
        val active = room ?: return@LaunchedEffect
        val botPlayable = active.status in setOf("playing", "final", "sudden_death")
        // The AI moves only once the arena is on screen (never behind the VS screen).
        if (stage != PremierStage.Playing) return@LaunchedEffect
        if (!active.isBot || !active.botTurn || !botPlayable) return@LaunchedEffect

        // A new round that the bot opens starts with the same preparation break as any other.
        if (active.lastEvent == "round_started" || active.lastEvent == "sudden_death_started") {
            try {
                for (second in PREMIER_ROUND_BREAK_SECONDS downTo 1) {
                    botPrepSeconds = second
                    delay(1_000)
                }
            } finally {
                botPrepSeconds = 0
            }
        }
        // The client asks the server bot to move (server play stays authoritative). It first
        // "thinks" for a human-like moment; no player clock runs during the bot's turn.
        botThinking = true
        try {
            delay(premierBotThinkMillis(active, words))
        } finally {
            botThinking = false
        }
        // Keep asking until the server bot moves; never leave the match waiting on a silent bot.
        var attempt = 0
        while (true) {
            val synced = gameRequestResult { backend.getRoom(active.id) }.getOrNull()
            if (synced != null && (
                    !synced.botTurn ||
                        synced.isPremierFinished() ||
                        synced.status !in setOf("playing", "final", "sudden_death")
                )
            ) {
                acceptRoom(synced)
                notice = ""
                return@LaunchedEffect
            }
            val advanced = gameRequestResult { backend.botTakeTurn(active.id) }.getOrNull()
            if (advanced != null) {
                acceptRoom(advanced)
                // Only a real move ends the wait. An answer that still says "AI's turn" used to end
                // it too, and with nothing left to restart it the match sat frozen until it expired.
                if (!advanced.botTurn || advanced.isPremierFinished() ||
                    advanced.status !in setOf("playing", "final", "sudden_death")
                ) {
                    notice = ""
                    return@LaunchedEffect
                }
            }
            attempt += 1
            if (attempt >= 4) notice = pt(language, "Rakip hamlesi yeniden eşitleniyor…", "Resyncing rival move…")
            delay((700L + attempt * 250L).coerceAtMost(3_000L))
        }
    }

    // The match's first turn gets its full 15 seconds from the moment the arena shows.
    LaunchedEffect(stage, room?.id) {
        val active = room ?: return@LaunchedEffect
        if (stage != PremierStage.Playing) return@LaunchedEffect
        if (active.roundNo == 1 && active.validWordCount == 0 && !active.botTurn &&
            active.status in setOf("playing", "final", "sudden_death")
        ) {
            gameRequestResult { backend.activatePremierOpeningTurn(active.id) }.getOrNull()?.let { opened ->
                if (room?.id == opened.id) acceptRoom(opened)
            }
        }
    }

    LaunchedEffect(
        stage,
        room?.id,
        room?.roundNo,
        room?.validWordCount,
        // The instant, not the text: the same deadline written differently must not restart the clock.
        room?.turnDeadline?.let { com.sonharf.game.data.parseServerInstant(it) },
        room?.currentPlayerId,
        room?.status,
        room?.botTurn,
        room?.finalV1StartAt,
        room?.disconnectedPlayerId,
        room?.reconnectDeadline,
    ) {
        val active = room ?: return@LaunchedEffect
        prepSeconds = 0
        if (active.finalV1StartAt != null) { turnSeconds = 10; return@LaunchedEffect }
        // No clock (and no timeout claim) until the arena is on screen.
        if (stage != PremierStage.Playing) {
            turnSeconds = PREMIER_TURN_SECONDS
            return@LaunchedEffect
        }
        if (active.status !in setOf("playing", "final", "sudden_death") || active.botTurn) {
            turnSeconds = PREMIER_TURN_SECONDS
            return@LaunchedEffect
        }

        val reconnectDeadline = if (
            !active.isBot &&
            active.disconnectedPlayerId != null &&
            active.disconnectedPlayerId == active.currentPlayerId
        ) {
            com.sonharf.game.data.parseServerInstant(active.reconnectDeadline)
        } else {
            null
        }

        if (reconnectDeadline != null) {
            // The database clock is authoritative; phone wall-clock drift must not shorten reconnect grace.
            // The countdown ticks at once from the local estimate and is re-anchored when the server answers,
            // so a slow request never stalls the visible seconds.
            var initialReconnectMs = Duration.between(Instant.now(), reconnectDeadline).toMillis()
                .coerceIn(1_000L, PREMIER_RECONNECT_SECONDS * 1000L)
            var reconnectAnchor = SystemClock.elapsedRealtime()
            var reconnectClockResolved = false
            fun syncReconnectClock() {
                reconnectClockResolved = false
                launch {
                    val requestStartedAt = SystemClock.elapsedRealtime()
                    val reconnectClock = gameRequestResult { backend.getPremierReconnectClock(active.id) }.getOrNull()
                    val requestFinishedAt = SystemClock.elapsedRealtime()
                    if (reconnectClock != null) {
                        val halfRoundTripMs = ((requestFinishedAt - requestStartedAt) / 2L).coerceIn(0L, 750L)
                        initialReconnectMs = (reconnectClock.remainingMs - halfRoundTripMs).coerceAtLeast(0L)
                        reconnectAnchor = SystemClock.elapsedRealtime()
                    }
                    reconnectClockResolved = true
                }
            }
            syncReconnectClock()
            var reconnectAttempts = 0
            while (true) {
                val elapsedMs = SystemClock.elapsedRealtime() - reconnectAnchor
                val remaining = premierRemainingReconnectSecondsFromMillis(initialReconnectMs - elapsedMs)
                if (remaining > 0 || !reconnectClockResolved) {
                    turnSeconds = remaining.coerceAtLeast(1)
                    delay(250)
                    continue
                }

                turnSeconds = 1
                // Only a changed room is progress; an unchanged answer means the server still sees time left.
                val resolved = gameRequestResult { backend.heartbeatRoom(active.id) }.getOrNull()
                    ?.takeIf { premierTurnStateChanged(active, it) }
                    ?: gameRequestResult { backend.claimTurnTimeout(active.id) }.getOrNull()
                        ?.takeIf { premierTurnStateChanged(active, it) }
                if (resolved != null) {
                    acceptRoom(resolved)
                    notice = if (resolved.isPremierFinished()) {
                        pt(language, "Yeniden bağlanma süresi doldu. Maç sonuçlandı.", "Reconnect window expired. Match finished.")
                    } else {
                        ""
                    }
                    if (resolved.isPremierFinished()) stage = PremierStage.Finished
                    return@LaunchedEffect
                }

                reconnectAttempts += 1
                notice = pt(language, "Yeniden bağlanma durumu eşitleniyor…", "Syncing reconnect status…")
                // Re-anchor to the server clock (bounded back-off) and keep counting from what it reports.
                syncReconnectClock()
                delay(if (reconnectAttempts < 8) 600L else 2_000L)
            }
        }

        val deadline = com.sonharf.game.data.parseServerInstant(active.turnDeadline)
        if (deadline == null) {
            turnSeconds = PREMIER_TURN_SECONDS
            gameRequestResult { backend.getRoom(active.id) }.getOrNull()?.let { synced ->
                if (synced != active) acceptRoom(synced)
            }
            return@LaunchedEffect
        }

        // Anchor the visible countdown to the database clock rather than the phone wall clock.
        // Phone clock drift must not shorten the authoritative 15-second turn. The seconds tick at
        // once from the local estimate; the server's remaining_ms re-anchors them when it answers,
        // so neither a slow request nor clock skew can stall or freeze the countdown.
        val resumed = turnClockAnchor?.takeIf { it.roomId == active.id && it.deadline == deadline }
        var initialRemainingMs = resumed?.remainingMs ?: Duration.between(Instant.now(), deadline).toMillis()
            .coerceIn(1_000L, (PREMIER_TURN_SECONDS + PREMIER_ROUND_BREAK_SECONDS) * 1000L)
        var countdownAnchor = resumed?.anchoredAt ?: SystemClock.elapsedRealtime()
        var serverClockResolved = false
        val roundStartEvent = active.lastEvent == "round_started" || active.lastEvent == "sudden_death_started"
        fun syncTurnClock() {
            serverClockResolved = false
            launch {
                val requestStartedAt = SystemClock.elapsedRealtime()
                val serverClock = kotlinx.coroutines.withTimeoutOrNull(2800L) {
                    gameRequestResult { fetchPremierTurnClock(active.id) }.getOrNull()
                }
                val requestFinishedAt = SystemClock.elapsedRealtime()
                if (serverClock != null && parseServerInstant(serverClock.turnDeadline)==deadline) {
                    val halfRoundTripMs = ((requestFinishedAt - requestStartedAt) / 2L).coerceIn(0L, 750L)
                    val measured = (serverClock.remainingMs - halfRoundTripMs).coerceAtLeast(0L)
                    val oldAnchor = turnClockAnchor?.takeIf { it.roomId==active.id && it.deadline==deadline }
                    val predicted = oldAnchor?.let { (it.remainingMs-(requestFinishedAt-it.anchoredAt)).coerceAtLeast(0L) }
                    // Do not restart preparation on a second response for the same deadline.
                    initialRemainingMs = if (predicted != null && predicted > 0) minOf(measured,predicted) else measured
                    countdownAnchor = SystemClock.elapsedRealtime()
                    turnClockAnchor = PremierTurnClockAnchor(active.id, deadline, initialRemainingMs, countdownAnchor)
                }
                serverClockResolved = true
            }
        }
        syncTurnClock()
        var claimAttempts = 0

        while (true) {
            val elapsedMs = SystemClock.elapsedRealtime() - countdownAnchor
            prepSeconds = premierPreparationSeconds(initialRemainingMs - elapsedMs, roundStartEvent)
            val remaining = premierRemainingTurnSecondsFromMillis(initialRemainingMs - elapsedMs)
            if (remaining > 0 || !serverClockResolved) {
                turnSeconds = remaining.coerceAtLeast(1)
                delay(250)
                continue
            }

            // Never present 00 as an actionable live turn. Keep the final visible tick while
            // the server confirms expiry or sends the next authoritative room state.
            turnSeconds = 1

            val synced = gameRequestResult { backend.getRoom(active.id) }.getOrNull()
            if (synced != null && premierTurnStateChanged(active, synced)) {
                acceptRoom(synced)
                notice = ""
                return@LaunchedEffect
            }

            val advanced = gameRequestResult { backend.claimTurnTimeout(active.id) }.getOrNull()
            if (advanced != null && premierTurnStateChanged(active, advanced)) {
                acceptRoom(advanced)
                val reconnectProtected = !advanced.isBot &&
                    advanced.disconnectedPlayerId != null &&
                    advanced.disconnectedPlayerId == advanced.currentPlayerId &&
                    advanced.reconnectDeadline != null
                notice = if (reconnectProtected) {
                    pt(language, "Oyuncu yeniden bağlanıyor…", "Player is reconnecting…")
                } else {
                    pt(language, "Süre doldu. Sıra güncellendi.", "Time expired. Turn updated.")
                }
                return@LaunchedEffect
            }

            // The server answered with the same room: by its clock the turn is not over yet (clock
            // skew, or our countdown ran early). Re-anchor to its remaining time and retry shortly.
            claimAttempts += 1
            if (advanced == null || claimAttempts >= 3) {
                notice = pt(language, "Maç yeniden eşitleniyor…", "Resyncing match…")
            }
            syncTurnClock()
            delay(if (claimAttempts < 8) 500L else 2_000L)
        }
    }

    DisposableEffect(room?.id, stage) {
        SonHarfUiState.inMatch = room?.isPremierLive() == true && stage in setOf(PremierStage.Vs, PremierStage.Playing)
        onDispose { SonHarfUiState.inMatch = false }
    }

    BackHandler {
        val active = room
        if (active != null && active.isPremierLive() && stage in setOf(PremierStage.Vs, PremierStage.Playing)) {
            showForfeit = true
        } else {
            SonHarfUiState.homeRequest += 1
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PremierUi.Surface, PremierUi.Background)))
    ) {
        when (stage) {
            PremierStage.Loading -> PremierLoading(language)
            PremierStage.Lobby -> PremierLobby(
                language = language,
                profile = me,
                notice = notice,
                busy = busy,
                onDaily = { showDailyChain = true },
                onLanguage = { next ->
                    language = next
                    SonHarfUiState.language = next
                    input = ""
                },
                onPlay = {
                    if (busy) return@PremierLobby
                    busy = true
                    scope.launch {
                        notice = ""
                        // The search outlives the default 12 s request guard: the server opens the AI duel
                        // at 15 s, so the guard used to end the first search just before a rival was ready.
                        gameRequestResult(timeoutMillis = 120_000L) {
                            // A stalled connection must never leave the play button locked.
                            kotlinx.coroutines.withTimeout(15_000) {
                                ensureMe()
                                backend.startRandomMatchmaking(language)
                            }
                            stage = PremierStage.Searching
                            var misses = 0
                            while (stage == PremierStage.Searching) {
                                // One slow or failed poll is retried; only a lasting outage ends the search.
                                val found = runCatching { kotlinx.coroutines.withTimeout(8_000) { backend.pollRandomMatchmakingRoom() } }
                                    .onFailure { if (it is kotlinx.coroutines.CancellationException && it !is kotlinx.coroutines.TimeoutCancellationException) throw it }
                                    .onSuccess { misses = 0 }
                                    .getOrElse { if (++misses >= 4) throw it; null }
                                if (found != null) {
                                    adoptRoom(found, cinematic = true)
                                    SonHarfSoundFx.softNotify()
                                    break
                                }
                                delay(750)
                            }
                        }.onFailure {
                            stage = PremierStage.Lobby
                            notice = if (it is kotlinx.coroutines.TimeoutCancellationException) {
                                pt(language, "Bağlantı yavaş. Tekrar OYNA'ya bas.", "Slow connection. Tap PLAY again.")
                            } else {
                                premierError(language, it.message.orEmpty())
                            }
                        }
                        busy = false
                    }
                },
                onHome = { SonHarfUiState.homeRequest += 1 },
            )
            PremierStage.Searching -> PremierSearching(
                language = language,
                me = me,
                onCancel = {
                    scope.launch {
                        stage = PremierStage.Lobby
                        gameRequestResult { backend.cancelRandomMatchmaking() }
                        notice = pt(language, "Eşleşme iptal edildi.", "Matchmaking cancelled.")
                    }
                },
            )
            PremierStage.Vs -> {
                val active = room
                if (active != null) PremierVsScreen(language, me, opponent, active)
            }
            PremierStage.Playing -> {
                val active = room
                if (active != null && active.finalV1StartAt != null) {
                    PremierSimultaneousFinal(
                        language = language, room = active, meId = backend.currentUserId(),
                        fetch = { backend.getPremierFinal(active.id) },
                        submit = { backend.submitPremierFinal(active.id, it) },
                        onRoom = { next -> if (acceptRoom(next) && next.isPremierFinished()) stage = PremierStage.Finished },
                        onForfeit = { showForfeit = true },
                    )
                } else if (active != null) {
                    // The letter to play comes from the word list and the turn from the room: accept input
                    // only while both describe the same move (the server keeps words.size == valid_word_count).
                    val boardSynced = words.size == active.validWordCount ||
                        syncGateOpenFor == premierSyncGateKey(active, words)
                    val lastShown = remember(active.id,active.roundNo,active.status=="sudden_death") {
                        mutableStateOf(emptyList<GameWordDto>())
                    }
                    // A completed reconciliation may explicitly unlock a recovered history.
                    // Show the same history used to validate the player's next word.
                    val shown = if (boardSynced && words.size != active.validWordCount) words else stableDuelWords(
                        lastShown.value, words, active.validWordCount, active.roundWordCount
                    )
                    if (shown !== lastShown.value) SideEffect { lastShown.value = shown }
                    PremierArena(
                        language = language,
                        room = active,
                        boardSynced = boardSynced,
                        me = me,
                        opponent = opponent,
                        meId = backend.currentUserId(),
                        words = shown,
                        input = input,
                        notice = notice,
                        busy = busy,
                        turnSeconds = turnSeconds,
                        unreadChat = unreadChatCount,
                        floatingMessage = floatingMessage,
                        moveFeedback = moveFeedback,
                        botThinking = botThinking,
                        onQuickMessage = { sendChatMessage(it) },
                        prepSeconds = maxOf(prepSeconds, botPrepSeconds),
                        onInput = { input = it },
                        onForfeit = { showForfeit = true },
                        onQuickChat = {
                            unreadChatCount = 0
                            GameChatBadge.markRead()
                            showQuickChat = true
                        },
                        onSubmit = {
                            val live = room ?: return@PremierArena
                            if (busy || input.isBlank() || !boardSynced ||
                                live.currentPlayerId != backend.currentUserId() || live.botTurn ||
                                !live.isPremierLive() || premierTurnStateChanged(active, live)) return@PremierArena
                            // Obvious slips are caught locally: a rejected word would cost the turn.
                            val localProblem = premierLocalRejection(
                                input,
                                premierRequiredToken(active, words),
                                words.map { it.normalizedWord.ifBlank { it.word } },
                                language,
                            )
                            if (localProblem != null) {
                                moveFeedback = PremierMoveFeedback(
                                    accepted = false,
                                    message = validationMessage(language, localProblem),
                                )
                                SonHarfSoundFx.wrongWord()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                return@PremierArena
                            }
                            busy = true
                            val candidate = input
                            scope.launch {
                                // Clear immediately when Send is pressed. The server remains authoritative
                                // for the result, but stale text must never survive into the rival turn.
                                input = ""
                                notice = ""
                                gameRequestResult { backend.submitPremierWord(active.id, candidate) }
                                    .onSuccess { next ->
                                        acceptRoom(next)
                                        val accepted = next.validWordCount > active.validWordCount
                                        if (accepted) {
                                            notice = ""
                                            moveFeedback = PremierMoveFeedback(
                                                accepted = true,
                                                message = "${pt(language, "DOĞRU", "CORRECT")} • ${premierUpper(candidate, language)}",
                                            )
                                            SonHarfSoundFx.wordAccepted()
                                        } else {
                                            val reason = next.lastEvent.orEmpty()
                                            if (reason == "not_in_dictionary" || reason == "invalid_word") reviewWord = candidate
                                            notice = ""
                                            moveFeedback = PremierMoveFeedback(
                                                accepted = false,
                                                message = "${pt(language, "YANLIŞ", "WRONG")} • ${validationMessage(language, reason)}",
                                            )
                                            SonHarfSoundFx.wrongWord()
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                    .onFailure { error ->
                                        // A dropped connection may still have delivered the word: re-check the room first.
                                        val synced = gameRequestResult { backend.getRoom(active.id) }.getOrNull()
                                        val confirmedWords = if (synced != null) gameRequestResult { backend.getWords(active.id) }.getOrNull() else null
                                        val delivered = confirmedWords?.any {
                                            it.playerId == backend.currentUserId() &&
                                                com.sonharf.game.data.SharedDictionaryService.normalize(it.normalizedWord.ifBlank { it.word }, language) ==
                                                com.sonharf.game.data.SharedDictionaryService.normalize(candidate, language)
                                        } == true
                                        if (synced != null && delivered) {
                                            confirmedWords?.let { acceptWords(it) }
                                            acceptRoom(synced)
                                            notice = ""
                                            moveFeedback = PremierMoveFeedback(
                                                accepted = true,
                                                message = "${pt(language, "DOĞRU", "CORRECT")} • ${premierUpper(candidate, language)}",
                                            )
                                            SonHarfSoundFx.wordAccepted()
                                        } else {
                                            if (synced != null) acceptRoom(synced)
                                            if ("not_in_dictionary" in error.message.orEmpty()) reviewWord = candidate
                                            notice = premierError(language, error.message.orEmpty())
                                        }
                                    }
                                busy = false
                            }
                        },
                    )
                }
            }
            PremierStage.Finished -> {
                val active = room
                if (active != null) PremierResult(
                    reviewWord = reviewWord,
                    language = language,
                    room = active,
                    meId = backend.currentUserId(),
                    busy = busy || waitingRematchId == active.id,
                    notice = notice,
                    playerName = me?.displayName,
                    playerGender = me?.gender,
                    words = words,
                    onRematch = {
                        if (busy) return@PremierResult
                        busy = true
                        scope.launch {
                            if (active.isBot) {
                                gameRequestResult { backend.restartBotMatch(active.id) }
                                    .onSuccess { adoptRoom(it, cinematic = true) }
                                    .onFailure { notice = premierError(language, it.message.orEmpty()) }
                            } else {
                                gameRequestResult { backend.requestRematch(active.id) }
                                    .onSuccess { next ->
                                        if (next.id != active.id && next.rematchOf == active.id) adoptRoom(next, cinematic = true)
                                        else {
                                            acceptRoom(next)
                                            waitingRematchId = active.id
                                            notice = pt(language, "Rövanş teklifi gönderildi. Rakibinin kabulü bekleniyor.", "Rematch sent. Waiting for your rival to accept.")
                                        }
                                    }
                                    .onFailure { notice = premierError(language, it.message.orEmpty()) }
                            }
                            busy = false
                        }
                    },
                    onHome = { SonHarfUiState.homeRequest += 1 },
                )
            }
        }
    }

    LaunchedEffect(stage, room?.id, waitingRematchId, foreground, room?.hostRematch, room?.guestRematch) {
        if (!foreground || stage != PremierStage.Finished) return@LaunchedEffect
        val previous = room ?: return@LaunchedEffect
        if (previous.isBot) return@LaunchedEffect
        val meId = backend.currentUserId() ?: return@LaunchedEffect
        val mineRequested = if (previous.hostId == meId) previous.hostRematch else previous.guestRematch
        val requested = waitingRematchId ?: previous.id.takeIf { mineRequested } ?: return@LaunchedEffect
        while (true) {
            val next = gameRequestResult { backend.findPremierActiveRoom() }.getOrNull()
            if (next != null && next.rematchOf == requested && next.id != requested) {
                adoptRoom(next, cinematic = true)
                return@LaunchedEffect
            }
            delay(1_500)
        }
    }

    if (showForfeit) {
        HfConfirmDialog(
            title = pt(language, "Pes etmek istiyor musun?", "Surrender this match?"),
            message = pt(language, "Pes edersen maç hemen rakibin lehine biter. Bu işlem geri alınamaz.", "Surrendering ends the match immediately in your opponent's favor. This cannot be undone."),
            confirmText = pt(language, "EVET, PES ET", "YES, SURRENDER"),
            dismissText = pt(language, "OYUNDA KAL", "KEEP PLAYING"),
            onDismiss = { showForfeit = false },
            onConfirm = {
                showForfeit = false
                val active = room
                if (active != null) {
                    busy = true
                    scope.launch {
                        gameRequestResult { backend.forfeit(active.id) }
                            .onSuccess { acceptRoom(it); stage = PremierStage.Finished }
                            .onFailure { notice = premierError(language, it.message.orEmpty()) }
                        busy = false
                    }
                }
            },
        )
    }

    if (showQuickChat && room != null) {
        PremierChatSheet(
            language = language,
            messages = if (room?.isBot == true) botChat else chat,
            meId = backend.currentUserId(),
            isBot = room?.isBot == true,
            onDismiss = { showQuickChat = false },
            onSend = { message -> sendChatMessage(message) },
        )
    }
}

@Composable
internal fun PremierLobby(
    language: String,
    profile: ProfileDto?,
    notice: String,
    busy: Boolean,
    onLanguage: (String) -> Unit,
    onPlay: () -> Unit,
    onHome: () -> Unit,
    onDaily: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val owned = WordSiegeMascotOwnership.owned
    // The throne owner's week brings the Golden King everywhere, the lobby included.
    val skin = remember(MascotSkinChoice.version, SonHarfCosmetics.throneChampion, owned) {
        if (SonHarfCosmetics.throneChampion) WordSiegeMascotSkin.GOLD_KING
        else WordSiegeMascotBond(context).skinChoice?.takeIf { it in owned } ?: owned.minByOrNull { it.ordinal }
    }
    // Eve owners (with Eve chosen) meet her here instead of the mascot.
    val eveHere = EveOwnership.activeForCurrentUser(context)
    var showObi by remember { mutableStateOf(false) }
    if (showObi) ObiShowcase(language) { showObi = false }
    var waveKey by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { delay(600); waveKey = 1L }
    Column(
        Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onHome) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = LobbyPalette.Ink) }
            DuelCrest(false, Modifier.size(width = 65.dp, height = 52.dp), "Son Harf")
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("SON HARF", color = LobbyPalette.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text(pt(language, "1v1 KELİME DÜELLOSU", "1v1 WORD DUEL"), color = LobbyPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            }
            PremierLanguageSwitch(language, onLanguage)
        }
        Spacer(Modifier.height(12.dp))
        // Everything above the play button scrolls if the phone is short; the button never moves.
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GameEventStage(modifier = Modifier.duelEntrance()) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    ProfilePhotoAvatarWithGender(profile?.avatarPath,profile?.gender,profile?.displayName?:pt(language,"Oyuncu","Player"),56.dp,visible=profile?.avatarVisibility!="hidden",frameId=SonHarfCosmetics.profileFrameId)
                    Column(Modifier.weight(1f)) {
                        Text(profile?.displayName?:pt(language,"Oyuncu","Player"),color=Color.White,fontSize=18.sp,style=premiumNameStyle(SonHarfCosmetics.nameStyleId),fontWeight=if(SonHarfCosmetics.nameStyleId==null)FontWeight.Black else null,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text("${profile?.rating?:1000} RP",color=EventGold,fontSize=12.sp,fontWeight=FontWeight.Bold)
                    }
                    EventTag("1v1")
                }
                Text(pt(language,"Zinciri sen kur.","Build your chain."),color=Color.White,fontSize=26.sp,lineHeight=30.sp,fontWeight=FontWeight.Black)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(pt(language,"Son harfle başla, yeni bir kelime bul.","Start with the last letter and find a new word."),color=Color.White.copy(alpha=.95f),fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold)
                        Text(pt(language, "3 RAUND  ·  15 SN", "3 ROUNDS  ·  15 SEC"), color = EventGold,
                            fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = .7.sp)
                    }
                    if (eveHere) EveMascotBody(
                        modifier = Modifier.size(width = 134.dp, height = 114.4.dp),
                        action = WordSiegeMascotAction.WAVE, actionKey = waveKey,
                        emotion = WordSiegeMascotEmotion.HAPPY,
                    )
                    else if(skin!=null)WordSiegeMascot(moveId=null,lastMoveMine=false,pendingCells=emptyList(),playerTurn=true,requestedEmotion=WordSiegeMascotEmotion.HAPPY,modifier=Modifier.size(114.4.dp),actionKey=waveKey,action=WordSiegeMascotAction.WAVE,skin=skin)
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DuelCrest(true, Modifier.width(106.dp).height(68.dp), "VS")
                        Surface(onClick = { showObi = true }, enabled = !busy,
                            color = EventGold, shape = RoundedCornerShape(18.dp)) {
                            Row(Modifier.padding(horizontal=11.dp, vertical=7.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint=Color(0xFF46310D), modifier=Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(pt(language,"Obi’yi dene","Meet Obi"), color=Color(0xFF46310D),
                                    fontSize=12.sp, fontWeight=FontWeight.Black, maxLines=1)
                            }
                        }
                    }
                }
            }

            Surface(onClick = onDaily, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                color = LobbyPalette.Paper, border = BorderStroke(1.dp, LobbyPalette.Gold)) {
                Row(Modifier.duelRelief(LobbyPalette.Paper, 18.dp, 4.dp).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DuelDie("60", PremierBoard.Tile, PremierBoard.OnGold, Modifier.size(48.dp), gold = true,
                        fontRatio = .46f, description = pt(language, "60 saniye", "60 seconds"))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(pt(language, "GÜNÜN ZİNCİRİ", "DAILY CHAIN"), color = LobbyPalette.Accent, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    Text(pt(language, "Aynı başlangıç · 60 saniye · Günde tek deneme", "Same start · 60 seconds · One daily attempt"), color = LobbyPalette.Muted, fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = LobbyPalette.Accent)
                }
            }
            PremierHowToPlay(language)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PremierFeatureTile(Icons.Rounded.Verified, pt(language, "ANA SÖZLÜK", "MASTER DICTIONARY"), pt(language, "TR + EN", "TR + EN"), Modifier.weight(1f))
                PremierFeatureTile(Icons.Rounded.Bolt, pt(language, "HIZLI", "FAST"), pt(language, "15 sn tur", "15 sec turn"), Modifier.weight(1f))
                PremierFeatureTile(Icons.Rounded.Groups, pt(language, "CANLI", "LIVE"), "1v1", Modifier.weight(1f))
            }
            if (notice.isNotBlank()) {
                Surface(shape = RoundedCornerShape(15.dp), color = LobbyPalette.Soft, border = BorderStroke(1.dp, LobbyPalette.Line)) {
                    Text(notice, Modifier.fillMaxWidth().padding(12.dp), color = LobbyPalette.Ink, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DuelAction(onClick = onPlay, color = Color(0xFF147548), enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(62.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (busy) CircularProgressIndicator(Modifier.size(23.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (busy) pt(language, "BAĞLANIYOR…", "CONNECTING…") else pt(language, "OYNA", "PLAY"),
                    color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(pt(language, "Rakip bulunamazsa seviye uyumlu AI devreye girer.", "If no rival is found, a level-appropriate AI takes over."), Modifier.fillMaxWidth(), color = LobbyPalette.Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

/**
 * The rule as a staircase: each word starts right under the last letter of the previous one, and
 * the shared letters are gold. Centred and symmetric.
 */
@Composable
private fun PremierHowToPlay(language: String) {
    val chain = if (language == "en") listOf("APPLE", "EAGLE", "EARTH") else listOf("KALEM", "MASA", "ARI")
    var step by remember(language){mutableIntStateOf(0)}
    LaunchedEffect(language){while(true){delay(1800);step=(step+1)%3}}
    Surface(shape=RoundedCornerShape(20.dp),color=LobbyPalette.Paper,border=BorderStroke(1.dp,PremierBoard.TileEdge)) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Text(pt(language,"ZİNCİRİ BÖYLE KUR","BUILD THE CHAIN"),color=LobbyPalette.Ink,fontSize=12.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
                Icon(Icons.Rounded.Link,null,tint=PremierUi.Green,modifier=Modifier.size(22.dp))
            }
            chain.forEachIndexed { index,word->
                val active=index==step
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("${index+1}",Modifier.width(18.dp),color=PremierUi.Green,fontSize=12.sp,fontWeight=FontWeight.Black)
                    Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                        word.forEachIndexed { i,ch->
                            val link=i==word.lastIndex||index>0&&i==0
                            val lift by animateFloatAsState(if(active&&link)-4f else 0f,tween(350),label="rule-letter")
                            DuelDie(ch.toString(), PremierBoard.Tile, if (link) PremierBoard.OnGold else PremierBoard.TileInk,
                                Modifier.weight(1f, fill = false).size(36.dp).graphicsLayer { translationY = lift.dp.toPx() },
                                gold = link, yaw = { if (link) -9f + lift * 2f else -4f })
                        }
                    }
                    if(active)Icon(Icons.AutoMirrored.Rounded.ArrowBack,null,tint=PremierUi.Green,modifier=Modifier.size(18.dp))
                }
            }
            Text(pt(language,"KALEM → M ile MASA → A ile ARI","APPLE → E starts EAGLE → E starts EARTH"),color=PremierUi.Green,fontSize=11.sp,fontWeight=FontWeight.Bold)
            Text(pt(language,"Her kelimeye öncekinin son harfiyle başla. Aynı kelimeyi iki kez kullanamazsın.","Start with the last letter of the previous word. You can only use each word once."),color=LobbyPalette.Muted,fontSize=12.sp,lineHeight=17.sp)
        }
    }
}

@Composable
private fun PremierFeatureTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(17.dp), color = LobbyPalette.Paper, border = BorderStroke(1.dp, PremierBoard.TileEdge),shadowElevation=2.dp) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = PremierUi.Green, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(6.dp))
            Text(title, color = LobbyPalette.Ink, fontWeight = FontWeight.Black, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
            Text(detail, color = LobbyPalette.Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PremierLanguageSwitch(language: String, onLanguage: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(99.dp), color = PremierUi.Surface, border = BorderStroke(1.dp, PremierUi.Border)) {
        Row(Modifier.padding(3.dp)) {
            listOf("tr" to "TR", "en" to "EN").forEach { (code, label) ->
                Surface(
                    modifier = Modifier.clickable { onLanguage(code) },
                    shape = RoundedCornerShape(99.dp),
                    color = if (language == code) Color(0xFF17576A) else Color.Transparent,
                ) {
                    Text(label, Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = if (language == code) Color.White else PremierUi.Muted, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun PremierLoading(language: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = PremierUi.Ocean)
        Spacer(Modifier.height(14.dp))
        Text(pt(language, "Premier arena hazırlanıyor…", "Preparing Premier arena…"), color = PremierUi.Ink, fontWeight = FontWeight.Black)
    }
}

@Composable
internal fun PremierSearching(language: String, me: ProfileDto?, onCancel: () -> Unit) {
    val transition=rememberInfiniteTransition(label="search")
    val ripple=transition.animateFloat(0f,1f,infiniteRepeatable(tween(1800,easing=LinearEasing)),label="ripple")
    val wave=transition.animateFloat(0f,1f,infiniteRepeatable(tween(2400,easing=LinearEasing)),label="wave")
    val dotPhase = transition.animateFloat(0f,3.99f,infiniteRepeatable(tween(1500,easing=LinearEasing)),label="dots")
    val dots by remember(dotPhase) { derivedStateOf { dotPhase.value.toInt() } }
    Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState()).padding(horizontal=18.dp,vertical=16.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment=Alignment.CenterHorizontally) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            HfGameArt(R.drawable.son_harf_game_icon,76.dp,76.dp,description="Son Harf")
            Text("SON HARF",color=PremierUi.Ink,fontSize=32.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
        }
        Spacer(Modifier.weight(1f))
        GameEventStage {
            EventTag(pt(language,"DÜELLO ARENASI","DUEL ARENA"))
            Text(pt(language,"Rakip aranıyor","Finding a rival")+".".repeat(dots),color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Black)
            Row(Modifier.fillMaxWidth().padding(vertical=16.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    ProfilePhotoAvatarWithGender(me?.avatarPath,me?.gender,me?.displayName?:pt(language,"Oyuncu","Player"),88.dp,accent=Hf.Green,visible=me?.avatarVisibility!="hidden",showGenderBadge=false,frameId=SonHarfCosmetics.profileFrameId)
                    Text(me?.displayName?:pt(language,"Sen","You"),color=Color.White,fontSize=14.sp,style=premiumNameStyle(SonHarfCosmetics.nameStyleId),fontWeight=if(SonHarfCosmetics.nameStyleId==null)FontWeight.Black else null,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text("${me?.rating?:1000} RP",color=EventGold,fontSize=11.sp,fontWeight=FontWeight.Bold)
                }
                DuelCrest(true, Modifier.size(66.dp, 52.dp), "VS")
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(93.dp),contentAlignment=Alignment.Center) {
                        Canvas(Modifier.matchParentSize()) {
                            repeat(3){i->val t=(ripple.value+i/3f)%1f;drawCircle(EventGold.copy(alpha=(1f-t)*.45f),radius=size.minDimension*(.3f+.2f*t),style=Stroke(2.dp.toPx()))}
                        }
                        Box(Modifier.size(70.dp).clip(CircleShape).background(Color.White.copy(alpha=.10f)).border(1.dp,EventGold.copy(alpha=.5f),CircleShape),contentAlignment=Alignment.Center){Text("?",color=EventGold,fontSize=35.sp,fontWeight=FontWeight.Black)}
                    }
                    Text(pt(language,"Sıradaki rakip","Next rival"),color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Black)
                    Text(pt(language,"Bağlantı kuruluyor","Connecting"),color=EventGold,fontSize=10.sp)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterHorizontally)) {
                val word=pt(language,"SONHARF","LETTER")
                word.forEachIndexed{index,ch->
                    // A wave that runs left to right and loops seamlessly: each tile hops once per cycle,
                    // in turn, and rests the rest of the time (no jump when the cycle restarts).
                    Box(Modifier.graphicsLayer{
                        val phase=(wave.value-index/(word.length+3f)).let{it-kotlin.math.floor(it)}
                        val hop=if(phase<.3f)kotlin.math.sin(phase/.3f*Math.PI).toFloat() else 0f
                        translationY=-8.dp.toPx()*hop
                        rotationX = hop * 24f
                        rotationY = -hop * 12f
                        cameraDistance = 12f * density
                    }){DuelDie(ch.toString(), PremierBoard.Tile, if (index == word.lastIndex) PremierBoard.OnGold else PremierBoard.TileInk,
                        Modifier.size(30.dp), gold = index == word.lastIndex)}
                }
            }
            Text(pt(language,"Rating'ine uygun rakip eşleştiriliyor. İlk kelimeyle zinciri başlat.","Finding a rival with a similar rating. Start the chain with your first word."),color=Color.White.copy(alpha=.85f),fontSize=12.sp,lineHeight=17.sp,textAlign=TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
        Text(pt(language,"Rakip bulunamazsa AI ile düello başlar.","If no rival is found, an AI duel begins."),color=PremierUi.Muted,fontSize=11.sp,textAlign=TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        HfSecondaryButton(pt(language,"Vazgeç","Cancel"),onClick=onCancel,modifier=Modifier.fillMaxWidth())
    }
}

@Composable
internal fun PremierVsScreen(language: String, me: ProfileDto?, opponent: ProfileDto?, room: GameRoomDto) {
    Column(
        Modifier.fillMaxSize().duelStage(PremierArenaSky.BackgroundMid, PremierArenaSky.BackgroundBottom,
            PremierBoard.TileEdge, inset = false).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))
        Text(pt(language, "RAKİP BULUNDU!", "RIVAL FOUND!"), color = PremierUi.Ocean, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
        Text(pt(language, "Maç 3 saniye içinde başlıyor", "Match starts in 3 seconds"), color = PremierUi.Muted, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        PremierVsPlayerCard(language, me?.displayName ?: pt(language, "Oyuncu", "Player"), me?.avatarPath, me?.gender, me?.avatarVisibility != "hidden", me?.rating ?: 1000, profileWinRate(me), PremierUi.Green, nameColor = SonHarfCosmetics.playerNameColor, nameEmblem = true, frameId = rememberPlayerFrame(me?.id), userId = me?.id)
        Spacer(Modifier.height(16.dp))
        DuelCrest(true, Modifier.size(150.dp, 106.dp), "VS")
        Spacer(Modifier.height(16.dp))
        if (room.isBot) {
            PremierVsPlayerCard(language, room.botName?.replace("KelimeBot", "KelimeAI")?.replace("WordBot", "WordAI") ?: pt(language, "KelimeAI", "WordAI"), null, null, true, (me?.rating ?: 1000), 50, PremierUi.Red, bot = true)
        } else {
            PremierVsPlayerCard(language, opponent?.displayName ?: pt(language, "Rakip", "Rival"), opponent?.avatarPath, opponent?.gender, opponent?.avatarVisibility != "hidden", opponent?.rating ?: 1000, profileWinRate(opponent), PremierUi.Red, frameId = rememberPlayerFrame(opponent?.id), userId = opponent?.id)
        }
        Spacer(Modifier.weight(1f))
        Text(pt(language, "Zincir başlıyor. İlk hamlene hazırlan.", "The chain begins. Get ready for your first move."), color = PremierUi.Muted, fontSize = 10.sp)
    }
}

@Composable
private fun PremierVsPlayerCard(language: String, name: String, avatar: String?, gender: String?, visible: Boolean, rating: Int, winRate: Int, accent: Color, bot: Boolean = false, nameColor: Color = PremierUi.Ink, nameEmblem: Boolean = false, frameId: String? = null, userId: String? = null) {
    val entrance=remember{Animatable(0f)}
    LaunchedEffect(Unit){entrance.animateTo(1f,spring(dampingRatio=.82f,stiffness=260f))}
    GameEventStage(modifier = Modifier.graphicsLayer {
        val t = entrance.value.coerceIn(0f, 1f)
        val sign = if (nameEmblem) -1f else 1f
        alpha = t
        translationX = (1f - t) * sign * 55.dp.toPx()
        rotationY = sign * (1f - t) * 34f
        cameraDistance = 17f * density
    }, gold = true) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            if (bot) PremierBotAvatar(size = 70.dp, accent = accent, name = name)
            else ProfilePhotoAvatarWithGender(avatar,gender,name,70.dp,accent=accent,visible=visible,frameId=frameId)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(name,Modifier.weight(1f,fill=false),color=if(nameColor==PremierUi.Ink)EventInk else nameColor,fontSize=21.sp,style=premiumNameStyle(if(nameEmblem) SonHarfCosmetics.nameStyleId else null),maxLines=1,overflow=TextOverflow.Ellipsis)
                    if(nameEmblem&&!bot){Spacer(Modifier.width(4.dp));NameStyleEmblem(20.dp)}
                    if(!bot){Spacer(Modifier.width(4.dp));AdminBadge(userId,18.dp)}
                }
                Text(if(bot)pt(language,"AI RAKİP","AI RIVAL")else pt(language,"DÜELLO OYUNCUSU","DUEL PLAYER"),color=accent,fontSize=10.sp,fontWeight=FontWeight.Black)
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    if(bot)EventTag("AI")else {
                        PremierStatPill("$rating RP",EventInk)
                        PremierStatPill("%$winRate",accent)
                    }
                }
            }
        }
    }

}

@Composable
private fun PremierStatPill(text: String, accent: Color) {
    Surface(shape = RoundedCornerShape(99.dp), color = accent.copy(alpha = .09f)) {
        Text(text, Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
    }
}

/** Word-game palette: a calm teal board, cream letter tiles, one soft colour per player. */
private object PremierBoard {
    val BoardTop: Color get() = SonHarfTheme.archived?.raised ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1E2127) else if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF7EEDC) else Color(0xFFF6F1E3)
    val BoardBottom: Color get() = SonHarfTheme.archived?.ground ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFF15171B) else if (SonHarfCosmetics.petrolMenus) Color(0xFF0F4350) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEADCC0) else Color(0xFFEFE7D2)
    /** The lower shade of a letter tile (tiles stay gold on every board colour). */
    val TileShade: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF15171B) else if (SonHarfCosmetics.walnutTheme) Color(0xFFEADCC0) else Color(0xFFEFE7D2)
    val Tile: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1F2025) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFF7E3A6)
    val TileEdge: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFFB8903A) else if (SonHarfCosmetics.walnutTheme) Color(0xFFCDB58E) else Color(0xFFC9A560)
    val TileInk: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFFF2C75C) else if (SonHarfCosmetics.walnutTheme) Color(0xFF2A2018) else Color(0xFF4A3217)
    val Gold = Color(0xFFE0A82E)
    val GoldEdge = Color(0xFFB07F1E)
    /** Text on a gold surface: always dark, so it reads in every theme. */
    val OnGold = Color(0xFF3A2400)
    val Ink: Color get() = SonHarfTheme.archived?.ink ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFEEF2F6) else if (SonHarfCosmetics.petrolMenus) Color(0xFFF2F8F9) else if (SonHarfCosmetics.walnutTheme) Color(0xFF3A2417) else Color(0xFF243142)
    val Muted: Color get() = SonHarfTheme.archived?.muted ?: if (SonHarfCosmetics.darkArenaTheme) Color(0xFFA3AFBD) else if (SonHarfCosmetics.petrolMenus) Color(0xFFA8C8CF) else if (SonHarfCosmetics.walnutTheme) Color(0xFF7A6650) else Color(0xFF6B7A8C)
    val Mine = Color(0xFF3E9F4D)
    val MineSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1F3525) else if (SonHarfCosmetics.petrolMenus) Color(0xFF1D5E45) else if (SonHarfCosmetics.walnutTheme) Color(0xFFE3EBCF) else Color(0xFFE1F2E3)
    val Rival = Color(0xFFD0514A)
    val RivalSoft: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF3A2322) else if (SonHarfCosmetics.petrolMenus) Color(0xFF4A3036) else if (SonHarfCosmetics.walnutTheme) Color(0xFFF5DDD3) else Color(0xFFFBE4E2)
    val Danger = Color(0xFFD0514A)
    val Card: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF1C222A) else if (SonHarfCosmetics.petrolMenus) Color(0xFF135463) else if (SonHarfCosmetics.walnutTheme) Color(0xFFFAF3E3) else Color(0xFFFFFFFF)
    val CardBorder: Color get() = if (SonHarfCosmetics.darkArenaTheme) Color(0xFF313A46) else if (SonHarfCosmetics.petrolMenus) Color(0xFF2A7486) else if (SonHarfCosmetics.walnutTheme) Color(0xFFCDB58E) else Color(0xFFD2DBE5)
}

/** Every turn is 15 seconds; a new round's first turn adds the preparation break on the server. */
internal fun premierTurnTotalSeconds(roundNo: Int, status: String): Int = PREMIER_TURN_SECONDS

/**
 * Checks a word locally before it is sent. A rejected word costs the turn, a point and the streak
 * on the server, so obvious slips (wrong opening, a repeat, too short, a Turkish word ending in Ğ)
 * are caught here and the player can simply correct them.
 */
internal fun premierLocalRejection(word: String, required: String, usedWords: Collection<String>, language: String): String? {
    val locale = if (language == "en") Locale.ENGLISH else Locale.forLanguageTag("tr-TR")
    val clean = com.sonharf.game.data.SharedDictionaryService.normalize(word, language)
    if (clean.length !in 2..30) return "invalid_length"
    if (!com.sonharf.game.data.SharedDictionaryService.hasValidShape(clean, language)) return "invalid_characters"
    if (required.isNotBlank() && required != "★" && !clean.startsWith(com.sonharf.game.data.SharedDictionaryService.normalize(required, language))) return "wrong_start_letter"
    if (language != "en" && clean.endsWith("ğ")) return "ends_with_soft_g"
    if (usedWords.any { com.sonharf.game.data.SharedDictionaryService.normalize(it, language) == clean }) return "word_already_used"
    return null
}

@Composable
internal fun PremierArena(
    language: String,
    room: GameRoomDto,
    /** False while the word list and the room describe different moves: input waits for both. */
    boardSynced: Boolean = true,
    me: ProfileDto?,
    opponent: ProfileDto?,
    meId: String?,
    words: List<GameWordDto>,
    input: String,
    notice: String,
    busy: Boolean,
    turnSeconds: Int,
    unreadChat: Int,
    floatingMessage: ChatMessageDto?,
    moveFeedback: PremierMoveFeedback?,
    botThinking: Boolean,
    prepSeconds: Int,
    onQuickMessage: (String) -> Unit,
    onInput: (String) -> Unit,
    onForfeit: () -> Unit,
    onQuickChat: () -> Unit,
    onSubmit: () -> Unit,
    // Optional instrumentation used by the debug device fixture; release callers leave it null.
    onKeyBounds: ((String,android.graphics.Rect)->Unit)? = null,
) {
    val amHost = meId == room.hostId
    val myScore = if (amHost) room.hostScore else room.guestScore
    val rivalScore = if (amHost) room.guestScore else room.hostScore
    val myRoundScore = if (amHost) room.hostRoundScore else room.guestRoundScore
    val rivalRoundScore = if (amHost) room.guestRoundScore else room.hostRoundScore
    val myRoundWords = if (amHost) room.hostRoundWords else room.guestRoundWords
    val rivalRoundWords = if (amHost) room.guestRoundWords else room.hostRoundWords
    val myRounds = if (amHost) room.hostRounds else room.guestRounds
    val rivalRounds = if (amHost) room.guestRounds else room.hostRounds
    val myStreak = if (amHost) room.hostStreak else room.guestStreak
    val rivalStreak = if (amHost) room.guestStreak else room.hostStreak
    val reconnectGraceActive = !room.isBot &&
        room.disconnectedPlayerId != null &&
        room.disconnectedPlayerId == room.currentPlayerId &&
        room.reconnectDeadline != null
    val reconnectingMe = reconnectGraceActive && room.disconnectedPlayerId == meId
    val myTurn = room.currentPlayerId == meId && !room.botTurn && !reconnectingMe &&
        room.status in setOf("playing", "final", "sudden_death")
    val preparing = prepSeconds > 0
    // The round result is shown on its own first; the break screen opens only after it.
    var roundEndHold by remember { mutableStateOf(false) }
    val live = room.status in setOf("playing", "final", "sudden_death")
    val rivalName = if (room.isBot) room.botName?.replace("KelimeBot", "KelimeAI")?.replace("WordBot", "WordAI") ?: pt(language, "KelimeAI", "WordAI") else opponent?.displayName ?: pt(language, "Rakip", "Rival")
    val required = premierRequiredToken(room, words)
    val latestMove = words.lastOrNull()?.takeIf { room.roundWordCount>0 }
    val handoff = rememberDuelTransfer(room.id, room.roundNo, room.validWordCount, words.size,
        room.roundWordCount, latestMove?.id)
    val latestPlayedWord = latestMove?.let { premierUpper(it.normalizedWord.ifBlank { it.word }, language) }.orEmpty()
    val latestMoveMine = latestMove != null && latestMove.playerId == meId

    // Mascot or Eve hints are a real answer word. Against a bot owners get three free ones, then
    // banked (rewarded video) hints, then Son Coin. Against a real opponent every player gets the
    // same three per match, so it stays even, and banked or bought hints are never spent there.
    val hintContext = androidx.compose.ui.platform.LocalContext.current
    if (!androidx.compose.ui.platform.LocalInspectionMode.current) {
        LaunchedEffect(meId) { EveOwnership.refresh(hintContext, meId) }
    }
    // The hint words come from the bundled dictionary: load it off the main thread before the
    // first hint so asking for one never stalls a turn.
    LaunchedEffect(room.language) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.sonharf.game.data.SharedDictionaryService.restorePersisted(hintContext, room.language) }
        }
    }
    // Used, not left: ownership that loads after the match started still grants its free hints.
    // Server-backed for real rivals; retain the pre-upgrade device count as a minimum.
    val hintKey = "sonharf:${room.id}:${meId.orEmpty()}"
    var freeHintsUsed by remember(room.id, meId) { mutableIntStateOf(maxOf(
        MatchHintLedger.used(hintContext, hintKey), MatchHintLedger.used(hintContext, "sonharf:${room.id}"),
    )) }
    LaunchedEffect(room.id, meId) {
        if (!room.isBot && meId != null) {
            gameRequestResult { com.sonharf.game.data.lastLetterFairHintsUsed(room.id, meId) }.onSuccess {
                freeHintsUsed = maxOf(freeHintsUsed, it).coerceAtMost(3)
                MatchHintLedger.record(hintContext, hintKey, freeHintsUsed)
            }
        }
    }
    val hintsLeft = MascotHints.freeHintsLeft(realOpponent = !room.isBot, used = freeHintsUsed)
    var hintRequest by remember(room.id) { mutableStateOf<Pair<Int, String>?>(null) }
    var hintShownAt by remember(room.id) { mutableLongStateOf(0L) }
    fun showHintText(text: String) {
        hintShownAt = SystemClock.elapsedRealtime()
        hintRequest = ((hintRequest?.first ?: 0) + 1) to text
    }
    // Free hints used up against a bot: one more costs Son Coin (server-checked).
    val hintScope = rememberCoroutineScope()
    // A hint must be a real unused answer for this turn. Never consume a free, banked,
    // or coin-funded hint merely to display a generic tip or an unverified word.
    val requestedHintTurnKey = listOf(room.id, room.roundNo, room.validWordCount,
        room.status, room.currentPlayerId, room.botTurn, required, words.size)
    val hintTurnKey by rememberUpdatedState(requestedHintTurnKey)
    suspend fun safeHintText(): String? {
        val turn = requestedHintTurnKey
        if (turn != hintTurnKey) return null
        val matchLanguage = room.language
        val prefix = if (required == "★") "" else required.lowercase(premierLocale(matchLanguage))
        val used = words.map {
            com.sonharf.game.data.SharedDictionaryService.normalize(it.normalizedWord.ifBlank { it.word }, matchLanguage)
        }.toSet()
        val candidate = gameRequestResult {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                MascotHints.startWord(hintContext, matchLanguage, prefix, used)
            }
        }.getOrNull() ?: return null
        if (turn != hintTurnKey) return null
        val verified = gameRequestResult(timeoutMillis = 2_500L) {
            com.sonharf.game.data.SharedDictionaryService.validateAuthoritative(candidate, matchLanguage)
        }.getOrNull()
        if (verified?.valid != true || verified.normalizedWord != candidate || turn != hintTurnKey) return null
        return MascotHints.answerText(candidate, matchLanguage)
    }
    fun hintNotAvailable() {
        showHintText(pt(language, "Bu sıra için doğrulanmış ipucu bulunamadı. Hakkın ve altının duruyor.",
            "No verified hint for this turn. Your hint allowance and gold are unchanged."))
    }
    var computingHint by remember(room.id) { mutableStateOf(false) }
    var buyingHint by remember(room.id) { mutableStateOf(false) }
    fun askFreeHint() {
        if (hintsLeft <= 0 || computingHint || buyingHint) return
        computingHint = true
        hintScope.launch {
            try {
                val answer = safeHintText()
                if (answer == null) { hintNotAvailable(); return@launch }
                if (room.isBot) {
                    freeHintsUsed += 1
                    MatchHintLedger.record(hintContext, hintKey, freeHintsUsed)
                    showHintText(answer)
                } else {
                    gameRequestResult { com.sonharf.game.data.claimLastLetterFairHint(room.id, freeHintsUsed) }
                        .onSuccess { used ->
                            freeHintsUsed = used
                            MatchHintLedger.record(hintContext, hintKey, used)
                            showHintText(answer)
                        }.onFailure { error ->
                            if ("hint_limit_reached" in error.message.orEmpty()) {
                                freeHintsUsed = 3
                                MatchHintLedger.record(hintContext, hintKey, 3)
                                showHintText(pt(language, "Bu maçtaki üç ipucu hakkın kullanıldı.", "Your three hints for this match have been used."))
                            } else showHintText(pt(language, "İpucu alınamadı. Sıra sendeyken tekrar dene.", "Hint unavailable. Retry on your turn."))
                        }
                }
            } finally { computingHint = false }
        }
    }
    // Once the free hints are used, one more can be bought per match, never more.
    var hintBought by rememberSaveable(room.id) { mutableStateOf(false) }
    fun buyHint() {
        if (buyingHint || computingHint || hintBought || !room.isBot) return
        buyingHint = true
        hintScope.launch {
            try {
                val answer = safeHintText()
                if (answer == null) { hintNotAvailable(); return@launch }
                val bought = com.sonharf.game.data.GameHintBackend.buyHint("son_harf")
                if (bought != null) {
                    hintBought = true
                    showHintText(answer)
                } else {
                    showHintText(pt(language, "İpucu satın alınamadı. Bakiyeni kontrol et.", "Could not purchase the hint. Check your balance."))
                }
            } finally { buyingHint = false }
        }
    }
    // Hints won with a rewarded video (outside the match) are spent before any coins, and only
    // where they reveal a word (against the AI).
    val bankedHints = if (room.isBot) RewardPassState.hints("son_harf") else 0
    fun useBankedHint() {
        if (buyingHint || computingHint || !room.isBot) return
        buyingHint = true
        hintScope.launch {
            try {
                val answer = safeHintText()
                if (answer == null) { hintNotAvailable(); return@launch }
                if (RewardPassState.useHint("son_harf")) {
                    showHintText(answer)
                } else {
                    showHintText(pt(language, "İpucu şu an alınamadı, tekrar dene.", "Couldn't get a hint right now, try again."))
                }
            } finally { buyingHint = false }
        }
    }
    // Without a mascot on screen the hint text is shown in the hint strip instead of a bubble.
    val mascotShown = WordSiegeMascotOwnership.hasAny
    var stripHint by remember(room.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(hintRequest?.first, mascotShown) {
        val text = hintRequest?.second
        if (text == null) {
            stripHint = null
            return@LaunchedEffect
        }
        stripHint = text
        delay(7_000)
        stripHint = null
    }

    // Real score changes from the server (streak and long-word bonuses included).
    var gainKey by remember(room.id) { mutableIntStateOf(0) }
    var myGain by remember(room.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var rivalGain by remember(room.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var seenMyScore by remember(room.id) { mutableIntStateOf(myScore) }
    var seenRivalScore by remember(room.id) { mutableIntStateOf(rivalScore) }
    var seenCount by remember(room.id) { mutableIntStateOf(room.validWordCount) }
    var moveGain by remember(room.id) { mutableStateOf<DuelGain?>(null) }
    LaunchedEffect(room.id, room.validWordCount, myScore, rivalScore) {
        val mine = myScore - seenMyScore
        val theirs = rivalScore - seenRivalScore
        moveGain = confirmedDuelGain(seenCount, room.validWordCount, mine, theirs)
        seenCount = room.validWordCount
        seenMyScore = myScore
        seenRivalScore = rivalScore
        if (mine != 0) {
            gainKey += 1
            myGain = gainKey to mine
        }
        if (theirs != 0) {
            gainKey += 1
            rivalGain = gainKey to theirs
        }
    }
    val latestMoveScore = moveGain.pointsFor(room.validWordCount, words.size, latestMoveMine)
    val edgeImpact = rememberDuelImpact(room.id, room.validWordCount, words.size, moveGain,
        latestMoveMine, live && !preparing && !reconnectGraceActive && room.roundWordCount > 0,
        PremierBoard.Gold, PremierBoard.Rival)

    // Sound: your turn, the rival's word, the last seconds.
    val initialMoveId = remember(room.id) { latestMove?.id }
    LaunchedEffect(latestMove?.id) {
        val move = latestMove ?: return@LaunchedEffect
        if (move.id != initialMoveId && move.playerId != meId) SonHarfSoundFx.rivalMove()
    }
    var wasMyTurn by remember(room.id) { mutableStateOf(myTurn) }
    LaunchedEffect(myTurn) {
        if (myTurn && !wasMyTurn) SonHarfSoundFx.turnStart()
        wasMyTurn = myTurn
    }
    LaunchedEffect(turnSeconds, myTurn, preparing) {
        if (myTurn && !preparing && !reconnectGraceActive && turnSeconds in 1..5) SonHarfSoundFx.clockTick()
    }

    // A rival's slip (a bot that could not find a word, or a rejected human word).
    var rivalSlip by remember(room.id) { mutableStateOf<String?>(null) }
    val slipSignature = when {
        room.lastEvent == "bot_missed" -> "bot:${room.roundNo}:$rivalScore:${words.size}"
        room.lastEvent in PREMIER_FAILURE_EVENTS && room.lastEventPlayerId != null && room.lastEventPlayerId != meId ->
            "rival:${room.lastEvent}:${room.roundNo}:$rivalScore:${words.size}"
        else -> null
    }
    val initialSlip = remember(room.id) { slipSignature }
    LaunchedEffect(slipSignature) {
        if (slipSignature == null || slipSignature == initialSlip) return@LaunchedEffect
        rivalSlip = if (room.lastEvent == "bot_missed") {
            pt(language, "$rivalName kelime bulamadı", "$rivalName found no word")
        } else {
            pt(language, "Rakip hata yaptı", "Rival slipped")
        }
        delay(2_300)
        rivalSlip = null
    }

    // Round results: a celebration or a bowed head, and the result shown during the break.
    var mascotRoundReaction by remember(room.id) { mutableStateOf<WordSiegeMascotEmotion?>(null) }
    var lastRoundWon by remember(room.id) { mutableStateOf<Boolean?>(null) }
    var seenMyRounds by remember(room.id) { mutableIntStateOf(myRounds) }
    var seenRivalRounds by remember(room.id) { mutableIntStateOf(rivalRounds) }
    LaunchedEffect(room.id, myRounds, rivalRounds) {
        val reaction = when {
            myRounds > seenMyRounds -> WordSiegeMascotEmotion.EXCITED
            rivalRounds > seenRivalRounds -> WordSiegeMascotEmotion.BOWED
            else -> null
        }
        val wonRound = myRounds > seenMyRounds
        seenMyRounds = myRounds
        seenRivalRounds = rivalRounds
        mascotRoundReaction = reaction
        if (reaction != null) {
            lastRoundWon = wonRound
            if (wonRound) SonHarfSoundFx.roundWon() else SonHarfSoundFx.roundLost()
            delay(2_600)
            mascotRoundReaction = null
        }
    }
    // Celebrate a genuine lead change once, after both network streams agree.
    // Initial/reconnected snapshots and tied scores do not create a false comeback.
    val lead = myScore.compareTo(rivalScore)
    var priorLead by remember(room.id, room.roundNo) { mutableIntStateOf(lead) }
    var momentumReaction by remember(room.id, room.roundNo) { mutableStateOf<WordSiegeMascotEmotion?>(null) }
    LaunchedEffect(room.id, room.roundNo, latestMove?.id, boardSynced) {
        momentumReaction = null
        if (!boardSynced || latestMove == null || lead == 0) return@LaunchedEffect
        val reversal = priorLead != 0 && priorLead != lead
        priorLead = lead
        momentumReaction = when {
            reversal && latestMoveMine && lead > 0 -> WordSiegeMascotEmotion.EXCITED
            reversal && !latestMoveMine && lead < 0 -> WordSiegeMascotEmotion.SURPRISED
            latestMoveMine && myStreak >= 3 -> WordSiegeMascotEmotion.LAUGH
            latestMoveMine && latestMoveScore >= 12 -> WordSiegeMascotEmotion.PROUD
            else -> null
        }
        if (momentumReaction != null) {
            delay(1250)
            momentumReaction = null
        }
    }
    val mascotEmotion = when {
        mascotRoundReaction != null -> mascotRoundReaction
        momentumReaction != null -> momentumReaction
        moveFeedback?.accepted == true && latestMoveScore >= 12 -> WordSiegeMascotEmotion.PROUD
        moveFeedback?.accepted == false -> WordSiegeMascotEmotion.SAD
        myTurn && !preparing && turnSeconds in 1..5 -> WordSiegeMascotEmotion.STRESSED
        myTurn -> WordSiegeMascotEmotion.FOCUS
        else -> WordSiegeMascotEmotion.CALM
    }
    val mascotUrgency = if (myTurn && !preparing && turnSeconds in 1..5) (6 - turnSeconds) / 5f else 0f
    val mascotMomentum = (myScore - rivalScore) / maxOf(30, myScore + rivalScore).toFloat()
    // Streaks are detected from changes, so a new streak step or a broken streak is one signal.
    var mascotStreakSignal by remember(room.id) { mutableStateOf<WordSiegeMascotSignal?>(null) }
    var seenMyStreak by remember(room.id) { mutableIntStateOf(myStreak) }
    LaunchedEffect(room.id, myStreak) {
        val previous = seenMyStreak
        seenMyStreak = myStreak
        if (myStreak >= 3 && myStreak > previous) SonHarfSoundFx.streak()
        val next = when {
            myStreak >= 3 && myStreak > previous ->
                WordSiegeMascotSignal("streak:${room.id}:${room.roundNo}:$myStreak", WordSiegeMascotEvent.STREAK, count = myStreak)
            previous >= 3 && myStreak < previous ->
                WordSiegeMascotSignal("streak-lost:${room.id}:${words.size}", WordSiegeMascotEvent.STREAK_LOST)
            else -> null
        }
        mascotStreakSignal = next
        if (next != null) {
            delay(1_500)
            mascotStreakSignal = null
        }
    }
    val latestWordText = latestMove?.let { it.normalizedWord.ifBlank { it.word } }.orEmpty()
    // Moments the companion may respond to; it decides itself whether to speak.
    val mascotSignal = mascotStreakSignal ?: when {
        moveFeedback?.accepted == true -> WordSiegeMascotSignal(
            "ok:${room.id}:${room.validWordCount}",
            when {
                latestWordText.length >= 8 -> WordSiegeMascotEvent.RARE_WORD
                latestMoveScore >= 12 -> WordSiegeMascotEvent.BIG_PRAISE
                else -> WordSiegeMascotEvent.PRAISE
            },
            word = premierUpper(latestWordText, language),
        )
        moveFeedback?.accepted == false -> WordSiegeMascotSignal("no:${room.id}:${words.size}:${moveFeedback.message}", WordSiegeMascotEvent.COMFORT)
        myTurn && !preparing && turnSeconds in 1..5 -> WordSiegeMascotSignal("time:${room.id}:${room.roundNo}:${words.size}", WordSiegeMascotEvent.CRITICAL)
        latestMove != null && !latestMoveMine && latestMoveScore >= 12 ->
            WordSiegeMascotSignal("rival:${latestMove.id}", WordSiegeMascotEvent.RIVAL_STRONG)
        rivalScore - myScore >= 40 -> WordSiegeMascotSignal("behind:${room.id}:${room.roundNo}", WordSiegeMascotEvent.BEHIND)
        myScore - rivalScore >= 40 -> WordSiegeMascotSignal("ahead:${room.id}:${room.roundNo}", WordSiegeMascotEvent.AHEAD)
        else -> null
    }
    // Keeps the bot's chat replies aware of the match.
    SideEffect {
        PremierBotBrain.update(
            myScore = myScore,
            botScore = rivalScore,
            myStreak = myStreak,
            lastWord = latestPlayedWord,
            lastWordMine = latestMoveMine,
            round = room.roundNo,
        )
    }
    // The mascot's home perch is the slot beside the target tile; it can fly across the arena.
    var arenaOrigin by remember { mutableStateOf(Offset.Zero) }
    var mascotSlotCenter by remember { mutableStateOf<Offset?>(null) }
    var mascotSlotPx by remember { mutableIntStateOf(0) }
    val mascotTouches = remember { WordSiegeMascotTouchState() }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                arenaOrigin = it.positionInRoot()
            }
            .wordSiegeMascotTouchWatcher(mascotTouches)
    ) {
        val veryCompact = maxHeight < 610.dp
        val compact = maxHeight < 700.dp
        val tall = maxHeight > 820.dp
        val targetSize = if (veryCompact) 86.dp else if (compact) 100.dp else if (tall) 128.dp else 116.dp
        val mascotSize = if (veryCompact) 80.dp else if (compact) 90.dp else if (tall) 114.dp else 104.dp
        val keyHeight = if (veryCompact) 33.dp else if (compact) 35.dp else if (tall) 42.dp else 39.dp
        val primaryGap = if (veryCompact) 4.dp else if (compact) 6.dp else 10.dp
        val split = maxWidth >= 580.dp && maxHeight < 520.dp
        val available = maxHeight
        val controls: @Composable ColumnScope.() -> Unit = {
            PremierInputBar(
                language,
                input,
                required,
                myTurn && !preparing && boardSynced,
                busy,
                usedWords = words,
                shakeKey = if (moveFeedback?.accepted == false) moveFeedback.message else null,
                verdict = moveFeedback?.message,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            PremierKeyboard(language, input, required, enabled = myTurn && !busy && !preparing && boardSynced,
                keyHeight = keyHeight, onInput = onInput, onSubmit = onSubmit, onKeyBounds = onKeyBounds)
        }
        val playArea: @Composable ColumnScope.() -> Unit = {

            // Top bar: surrender on the left, chat on the right, the round in the middle.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    TextButton(onClick = onForfeit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Icon(Icons.Rounded.Flag, null, tint = PremierBoard.Muted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(pt(language, "PES ET", "SURRENDER"), color = PremierBoard.Muted, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
                PremierRoundPips(language, room.roundNo, myRounds, rivalRounds, room.status == "sudden_death")
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Box {
                        TextButton(onClick = onQuickChat, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Icon(Icons.Rounded.ChatBubbleOutline, null, tint = PremierBoard.Mine, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(pt(language, "SOHBET", "CHAT"), color = PremierBoard.Mine, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        ChatUnreadDot(unreadChat)
                    }
                }
            }
            // Mirrored player cards: you on the left, the rival on the right.
            PremierArenaHeader(
                language = language,
                room = room,
                me = me,
                opponent = opponent,
                rivalName = rivalName,
                myRoundScore = myRoundScore,
                rivalRoundScore = rivalRoundScore,
                myStreak = myStreak,
                rivalStreak = rivalStreak,
                myTurn = myTurn && !preparing,
                // The turn owner, not "not my turn": while my own connection is being rechecked on
                // my turn, the rival's card must not light up.
                rivalTurn = !preparing && live && (room.botTurn || (room.currentPlayerId != null && room.currentPlayerId != meId)),
                myGain = myGain,
                rivalGain = rivalGain,
            )
            // Under the countdown: a hint or notice line, else the hint button. It used to be a
            // separate strip above the keyboard; here it costs no height of its own.
            val hintVisible = myTurn && !preparing && boardSynced && !busy && (hintsLeft > 0 || bankedHints > 0 || (room.isBot && !hintBought))
            val clockLine: @Composable () -> Unit = {
                val shownHint = stripHint
                val message = shownHint ?: notice.takeIf { it.isNotBlank() }
                if (message != null) {
                    Text(
                        message,
                        color = if (shownHint != null) PremierBoard.Ink else PremierBoard.Muted,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                } else if (hintVisible) {
                    Surface(
                        onClick = {
                            when {
                                hintsLeft > 0 -> askFreeHint()
                                bankedHints > 0 -> useBankedHint()
                                room.isBot -> buyHint()
                            }
                        },
                        enabled = !buyingHint && !computingHint,
                        shape = RoundedCornerShape(99.dp),
                        color = PremierBoard.Gold.copy(alpha = .18f),
                        border = BorderStroke(1.dp, PremierBoard.Gold.copy(alpha = .7f)),
                    ) {
                        Text(
                            if (computingHint || buyingHint) pt(language, "Aranıyor…", "Looking…")
                            else if (hintsLeft > 0) pt(language, "💡 İpucu ($hintsLeft)", "💡 Hint ($hintsLeft)")
                            else if (bankedHints > 0) pt(language, "💡 İpucu ($bankedHints)", "💡 Hint ($bankedHints)")
                            else pt(language, "💡 +1 İpucu · ${com.sonharf.game.data.GameHintBackend.HINT_PRICE} Altın", "💡 +1 Hint · ${com.sonharf.game.data.GameHintBackend.HINT_PRICE} Gold"),
                            Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                            color = PremierBoard.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                } else if (myStreak >= 2) {
                    PremierStreakFlame(streak = myStreak, language = language, modifier = Modifier)
                }
            }
            // The turn clock as a bar across the screen.
            PremierPressureStrip(
                language = language,
                myScore = myRoundScore,
                rivalScore = rivalRoundScore,
                myStreak = myStreak,
                rivalStreak = rivalStreak,
                seconds = if (reconnectGraceActive || (!preparing && live)) turnSeconds else PREMIER_TURN_SECONDS,
                totalSeconds = if (reconnectGraceActive) PREMIER_RECONNECT_SECONDS else PREMIER_TURN_SECONDS,
                myTurn = myTurn && !preparing,
                active = live && !preparing,
                myWords = myRoundWords,
                rivalWords = rivalRoundWords,
                keepLine = stripHint != null || notice.isNotBlank() || hintVisible,
                below = clockLine,
            )
            Spacer(Modifier.height(primaryGap))
            // The board.
            Surface(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                shadowElevation = 6.dp,
            ) {
                BoxWithConstraints(
                    Modifier.fillMaxSize()
                        .then(edgeImpact)
                        .duelStage(PremierBoard.BoardTop, PremierBoard.BoardBottom, PremierBoard.TileEdge)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    HallArt(R.drawable.hall_duel, Modifier.matchParentSize().clip(RoundedCornerShape(19.dp)),
                        PremierBoard.BoardBottom, centreAlpha=.90f, edgeAlpha=.17f)
                    HallStrike(latestMove?.id, latestMoveMine, Modifier.matchParentSize())
                    val low = maxHeight < 164.dp
                    val bannerHeight = if (low) 24.dp else 30.dp
                    val wordHeight = when {
                        low -> 39.dp
                        maxHeight < 200.dp -> 40.dp
                        else -> 46.dp
                    }
                    val reserved = if (low) 0.dp else wordHeight + (if (rivalSlip == null) 9.dp else 20.dp)
                    val remaining = (maxHeight - reserved - bannerHeight).coerceAtLeast(1.dp)
                    val caption = remaining >= 90.dp
                    val targetEdge = minOf(targetSize, (remaining - if (caption) 17.dp else 0.dp).coerceAtLeast(1.dp))
                    val edgeRoom = ((maxWidth - targetEdge) * .5f - 9.dp).coerceAtLeast(0.dp)
                    val perch = if (low) 0.dp else minOf(mascotSize, edgeRoom, targetEdge + if (caption) 12.dp else 0.dp)
                    val turnBadge: @Composable () -> Unit = {
                        if (reconnectGraceActive) PremierReconnectBanner(language, reconnectingMe, turnSeconds)
                        else PremierTurnBadge(language, myTurn && !preparing && boardSynced,
                            if (boardSynced) room.status else "syncing", botThinking && !preparing, rivalName)
                    }
                    val lastRow: @Composable () -> Unit = {
                        PremierLastWordCard(
                            language = language,
                            word = if (room.roundWordCount == 0) "" else latestPlayedWord,
                            mine = latestMoveMine,
                            linkLetters = if (latestPlayedWord.isBlank()) 0 else required.length,
                            veryCompact = veryCompact || low, transfer = handoff,
                        )
                    }
                    val target: @Composable () -> Unit = {
                        PremierTargetCard(
                            language = language, required = required, gameMode = room.gameMode,
                            round = room.roundNo, size = targetEdge, active = myTurn && !preparing && boardSynced,
                            suddenDeath = room.status == "sudden_death", event = latestMove?.id,
                            typed = input.length, showLabel = caption, transfer = handoff,
                        )
                    }
                    // No floating companion in the short two-column layout. Hints always have a text slot.
                    if (low || perch < 29.dp) {
                        SideEffect { mascotSlotCenter = null; mascotSlotPx = 0 }
                    }
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(bannerHeight), contentAlignment = Alignment.Center) { turnBadge() }
                        val slip = rivalSlip
                        if (low) {
                            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.fillMaxWidth().height(wordHeight), contentAlignment = Alignment.Center) { lastRow() }
                                    if (slip != null) Text(slip, color = PremierBoard.Ink, fontSize = 10.sp, maxLines = 1)
                                }
                                Box(Modifier.width(targetEdge + 8.dp), contentAlignment = Alignment.Center) { target() }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                            Box(Modifier.fillMaxWidth().height(wordHeight), contentAlignment = Alignment.Center) { lastRow() }
                            if (slip != null) {
                                Box(Modifier.height(20.dp).zIndex(2f), contentAlignment = Alignment.Center) {
                                    Text(slip, Modifier.background(Color(0xFF9E3335), RoundedCornerShape(99.dp))
                                        .padding(horizontal = 10.dp, vertical = 1.dp), color = Color.White, fontSize = 11.sp,
                                        fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Canvas(Modifier.size(12.dp, 9.dp)) {
                                    val c = Color(0xFFD9A748)
                                    drawLine(c, Offset(0f,2f), center, 1.5.dp.toPx(), StrokeCap.Round)
                                    drawLine(c, center, Offset(size.width,2f), 1.5.dp.toPx(), StrokeCap.Round)
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(targetEdge + if (caption) 17.dp else 0.dp),
                                contentAlignment = Alignment.Center) {
                                target()
                                if (perch >= 29.dp) {
                                    val mascotSize = perch
                                    Box(Modifier.align(Alignment.CenterEnd).size(mascotSize).onGloballyPositioned { slot ->
                                        val topLeft = slot.positionInRoot()
                                        mascotSlotCenter = Offset(topLeft.x + slot.size.width / 2f, topLeft.y + slot.size.height / 2f)
                                        mascotSlotPx = slot.size.width
                                    }.drawWithCache {
                                        val tint = when (mascotEmotion) {
                                            WordSiegeMascotEmotion.EXCITED, WordSiegeMascotEmotion.PROUD,
                                            WordSiegeMascotEmotion.LAUGH -> PremierBoard.Gold
                                            WordSiegeMascotEmotion.SURPRISED, WordSiegeMascotEmotion.STRESSED -> PremierBoard.Rival
                                            else -> Color(0xFF3BCDC9)
                                        }
                                        val light = Brush.radialGradient(listOf(tint.copy(.30f), tint.copy(0f)))
                                        onDrawBehind {
                                            drawCircle(brush = light)
                                            drawOval(Color(0x260F2732), Offset(size.width*.24f,size.height*.87f),
                                                androidx.compose.ui.geometry.Size(size.width*.52f,size.height*.07f))
                                        }
                                    })
                                }
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        val floor = if (split) 326.dp else if (SonHarfCosmetics.keyboardPalette.panelImage != null) 590.dp else 554.dp
        val space = if (available < floor) Modifier.verticalScroll(rememberScrollState()).height(floor) else Modifier.fillMaxHeight()
        Row(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(PremierArenaSky.BackgroundTop,
            PremierArenaSky.BackgroundMid, PremierArenaSky.BackgroundBottom))).statusBarsPadding().then(space)) {
            if (split) {
                Column(Modifier.weight(1f).fillMaxHeight(), content = playArea)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center, content = controls)
            } else {
                Column(Modifier.fillMaxSize()) {
                    playArea()
                    controls()
                }
            }
        }

        val slotCenter = mascotSlotCenter
        val mascotAnchors = if (slotCenter == null) emptyList() else listOf(Offset(.5f, .5f))
        val mascotDensity = LocalDensity.current
        val mascotBoxPx = mascotSlotPx.toFloat()
        val companionEdge = with(mascotDensity) { mascotSlotPx.coerceAtLeast(1).toDp() }
        var moveObservation by remember(room.id) { mutableStateOf<Pair<Int, String>?>(null) }
        var lastObservationAt by remember(room.id) { mutableLongStateOf(0L) }
        LaunchedEffect(latestMove?.id) {
            val move = latestMove ?: return@LaunchedEffect
            if (!latestMoveMine || move.isBot) return@LaunchedEffect
            val prior = words.filter { it.id < move.id && it.playerId == meId && !it.isBot }.map { it.normalizedWord.ifBlank { it.word } }
            val streak = if (room.hostId == meId) room.hostStreak else room.guestStreak
            val line = lastLetterObservation(move.normalizedWord.ifBlank { move.word }, prior, streak, language) ?: return@LaunchedEffect
            val now = SystemClock.elapsedRealtime()
            if (now - lastObservationAt > 10_000 && now - hintShownAt > 6_000) {
                moveObservation = move.id.toInt() to line
                lastObservationAt = now
            }
        }
        WordSiegeMascotCompanion(
            anchors = mascotAnchors,
            mascotSize = companionEdge,
            moveId = latestMove?.id,
            lastMoveMine = latestMoveMine,
            playerTurn = myTurn,
            modifier = Modifier.offset {
                androidx.compose.ui.unit.IntOffset(
                    ((slotCenter?.x ?: 0f) - arenaOrigin.x - mascotBoxPx / 2f).toInt(),
                    ((slotCenter?.y ?: 0f) - arenaOrigin.y - mascotBoxPx / 2f).toInt(),
                )
            }.size(companionEdge).clipToBounds(),
            moveScore = latestMoveScore,
            requestedEmotion = mascotEmotion,
            urgency = mascotUrgency,
            momentum = mascotMomentum,
            // Watch the keyboard on our turn, the rival's card on theirs.
            idleGazeX = if (myTurn) -.2f else .35f,
            idleGazeY = if (myTurn) .75f else -.85f,
            typingKey = input.length,
            signal = mascotSignal,
            playerName = me?.displayName,
            touches = mascotTouches,
            playerGender = me?.gender,
            hint = hintRequest,
            announcement = moveObservation,
            // Above the perch is the last-word row: speak below it so the rival's word stays readable.
            bubblePlacement = WordSiegeMascotBubblePlacement.PREFER_BELOW,
        )

        // The two score cards show actual score deltas. Keep the board free of a duplicate banner.

        PremierRoundAnnouncements(
            language = language,
            roundNo = room.roundNo,
            myRoundWords = myRoundWords,
            rivalRoundWords = rivalRoundWords,
            myRounds = myRounds,
            rivalRounds = rivalRounds,
            rivalName = rivalName,
            live = live,
            onRoundEndShowing = { roundEndHold = it },
            modifier = Modifier.matchParentSize(),
        )

        // Turn and accepted-word feedback live on the target tile itself (a light sweep), so no
        // screen-centred rings are drawn over the board.

        // Between rounds: a breather with a countdown and quick chat.
        AnimatedVisibility(
            visible = preparing && !roundEndHold,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.matchParentSize(),
        ) {
            PremierRoundPrep(
                language = language,
                round = room.roundNo,
                suddenDeath = room.status == "sudden_death",
                seconds = prepSeconds,
                lastRoundWon = lastRoundWon,
                myRounds = myRounds,
                rivalRounds = rivalRounds,
                youStart = room.currentPlayerId == meId,
                onQuickMessage = onQuickMessage,
                onOpenChat = onQuickChat,
            )
        }
        // Drawn after the round break so a message is read on top of it, never behind it.
        AnimatedVisibility(
            visible = floatingMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 118.dp, start = 22.dp, end = 22.dp),
        ) {
            Surface(shape = RoundedCornerShape(16.dp), color = PremierBoard.Card, border = BorderStroke(1.dp, PremierBoard.CardBorder), shadowElevation = 8.dp) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ChatBubbleOutline, null, tint = PremierBoard.Rival, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(floatingMessage?.body.orEmpty(), color = PremierBoard.Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Tension: the screen edge beats red on the player's last five seconds.
        PremierHeartbeatEdge(active = myTurn && live && !preparing && !reconnectGraceActive && turnSeconds in 1..5, seconds = turnSeconds)
    }
}

@Composable
private fun PremierHeartbeatEdge(active: Boolean, seconds: Int) {
    if (!active) return
    // One double beat per server tick. If a tick stalls, leave a steady border.
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(seconds) {
        pulse.snapTo(0f)
        pulse.animateTo(0f, keyframes {
            durationMillis = 630
            0f at 0
            1f at 110
            .30f at 230
            .83f at 335
            0f at 630
        })
    }
    val strength = (6 - seconds) / 5f
    Box(Modifier.fillMaxSize().drawWithCache {
        val edge = size.minDimension * .064f
        val red = Color(0xFFE5304A)
        val fade = listOf(red,red.copy(0f))
        val top = Brush.verticalGradient(fade, endY=edge)
        val left = Brush.horizontalGradient(fade,endX=edge)
        val bottom = Brush.verticalGradient(fade.reversed(),startY=size.height-edge,endY=size.height)
        val right = Brush.horizontalGradient(fade.reversed(),startX=size.width-edge,endX=size.width)
        val horizontal = Size(size.width,edge)
        val vertical = Size(edge,size.height)
        val stroke = Stroke(3.dp.toPx())
        val radius = CornerRadius(22.dp.toPx())
        onDrawBehind {
            val beat = pulse.value
            val alpha = (.08f + .13f * strength) * beat
            if (alpha > 0f) {
                drawRect(top,size=horizontal,alpha=alpha)
                drawRect(left,size=vertical,alpha=alpha)
                drawRect(right,topLeft=Offset(size.width-edge,0f),size=vertical,alpha=alpha)
                drawRect(bottom,topLeft=Offset(0f,size.height-edge),size=horizontal,alpha=alpha)
            }
            drawRoundRect(red.copy(.18f + .30f * beat),cornerRadius=radius,style=stroke)
        }
    })
}

@Composable
private fun PremierStreakFlame(streak: Int, language: String, modifier: Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = streak >= 2,
        modifier = modifier,
        enter = androidx.compose.animation.scaleIn(spring(dampingRatio = .45f)) + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
    ) {
        val settle = remember { Animatable(.96f) }
        LaunchedEffect(streak) {
            settle.snapTo(.96f)
            settle.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
        // A slim pill that fits the timer strip's reserved line.
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = PremierUi.GoldSoft,
            border = BorderStroke(.7.dp, PremierUi.Gold.copy(alpha = .45f)),
            modifier = Modifier.graphicsLayer { scaleX = settle.value; scaleY = settle.value },
        ) {
            Text(
                pt(language, "$streak SERİ", "$streak STREAK"),
                Modifier.padding(horizontal = 8.dp, vertical = 0.dp),
                color = PremierBoard.Ink,
                style = TextStyle(
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ),
                maxLines = 1,
            )
        }
    }
}

private val PREMIER_FAILURE_EVENTS = setOf(
    "invalid_word", "not_in_dictionary", "wrong_start_letter", "word_already_used", "ends_with_soft_g",
    "abbreviation_not_allowed", "proper_noun_not_allowed", "turn_expired", "timeout",
)

/** The bot's awareness of the match, so its chat replies fit the moment. */
private object PremierBotBrain {
    var myScore = 0
        private set
    var botScore = 0
        private set
    var myStreak = 0
        private set
    var lastWord = ""
        private set
    var lastWordMine = false
        private set
    var round = 1
        private set

    fun update(myScore: Int, botScore: Int, myStreak: Int, lastWord: String, lastWordMine: Boolean, round: Int) {
        this.myScore = myScore
        this.botScore = botScore
        this.myStreak = myStreak
        this.lastWord = lastWord
        this.lastWordMine = lastWordMine
        this.round = round
    }
}

// Snappy: the whole word lands in well under half a second.
private const val PREMIER_WORD_TILE_STAGGER_MS = 40L
private const val PREMIER_WORD_TILE_DROP_MS = 200L

/** How long the played word's tiles take to finish dropping in. */
private fun premierWordLandMillis(letters: Int): Long =
    (letters - 1).coerceAtLeast(0) * PREMIER_WORD_TILE_STAGGER_MS + PREMIER_WORD_TILE_DROP_MS

/** A human-like pause before the bot answers: quick for easy letters, longer when it "thinks". */
private fun premierBotThinkMillis(room: GameRoomDto, words: List<GameWordDto>): Long {
    val required = premierRequiredToken(room, words)
    val hardLetter = required.lowercase(Locale.ROOT) in setOf("ğ", "j", "ı", "ü", "z", "l", "v", "ö", "x", "q", "y", "k")
    // The bot waits until the word just played has fully landed and been readable for a moment.
    val lastWord = words.lastOrNull()?.let { it.normalizedWord.ifBlank { it.word } }.orEmpty()
    val landed = premierWordLandMillis(lastWord.length) + 450L
    val base = if (hardLetter) 1_000L else 500L
    return landed + base + kotlin.random.Random.nextLong(0L, 800L)
}

/** Three round pips (gold = you, coral = rival) around the round number. */
@Composable
private fun PremierRoundPips(language: String, round: Int, myRounds: Int, rivalRounds: Int, suddenDeath: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (suddenDeath) pt(language, "ANİ ÖLÜM", "SUDDEN DEATH") else pt(language, "RAUND $round/3", "ROUND $round/3"),
            color = if (suddenDeath) PremierBoard.Danger else PremierBoard.Ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
            repeat(3) { index ->
                val color = when {
                    index < myRounds -> PremierBoard.Mine
                    index >= 3 - rivalRounds -> PremierBoard.Rival
                    else -> PremierBoard.CardBorder
                }
                Box(Modifier.size(width = 16.dp, height = 5.dp).clip(RoundedCornerShape(99.dp)).background(color))
            }
        }
    }
}

/** A round's word count beside the turn clock: label, n/10 and ten small progress segments. */
@Composable
private fun PremierWordCountChip(label: String, words: Int, color: Color, active: Boolean, modifier: Modifier = Modifier) {
    val count = words.coerceIn(0, 10)
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(300), label = "count-glow")
    Surface(
        modifier = modifier.width(66.dp),
        shape = RoundedCornerShape(14.dp),
        color = PremierBoard.Card,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) color else PremierBoard.CardBorder),
        shadowElevation = (2f + 4f * glow).dp,
    ) {
        Column(
            Modifier
                .duelRelief(lerp(PremierBoard.Card, color, .06f + .08f * glow), 14.dp)
                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, color = color, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, maxLines = 1)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = PremierBoard.Ink, fontSize = 16.sp)) { append("$count") }
                    withStyle(SpanStyle(color = PremierBoard.Muted, fontSize = 10.sp)) { append("/10") }
                },
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                repeat(10) { index ->
                    Box(
                        Modifier
                            .size(width = 3.5.dp, height = 4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (index < count) color else PremierBoard.CardBorder)
                    )
                }
            }
        }
    }
}

/** The break between rounds: last round's result, the score, a countdown and quick chat. */
@Composable
private fun PremierRoundPrep(
    language: String,
    round: Int,
    suddenDeath: Boolean,
    seconds: Int,
    lastRoundWon: Boolean?,
    myRounds: Int,
    rivalRounds: Int,
    youStart: Boolean,
    onQuickMessage: (String) -> Unit,
    onOpenChat: () -> Unit,
) {
    val beat = remember(seconds) { Animatable(0f) }
    LaunchedEffect(beat) { beat.animateTo(1f, spring(dampingRatio = .72f, stiffness = 290f)) }
    val breakSky = if (SonHarfCosmetics.darkArenaTheme || SonHarfCosmetics.petrolMenus) {
        listOf(PremierArenaSky.BackgroundTop, PremierArenaSky.Surface)
    } else {
        listOf(Color(0xFF22324A), Color(0xFF2C3E55))
    }
    Box(Modifier.fillMaxSize().duelStage(breakSky.last(), breakSky.first(), EventGold, false)
        .pointerInput(Unit) {}, contentAlignment = Alignment.Center) {
        HallArt(R.drawable.hall_duel, Modifier.align(Alignment.Center).fillMaxWidth().height(230.dp),
            centreAlpha=.87f,edgeAlpha=.17f)
        ArenaEmbers(Modifier.matchParentSize(), suddenDeath)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            if (lastRoundWon != null) {
                Text(
                    if (lastRoundWon) pt(language, "Raundu kazandın 🏆", "You won the round 🏆") else pt(language, "Raund rakibin", "Rival took the round"),
                    color = if (lastRoundWon) PremierBoard.Gold else Color(0xFFFF8A80),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(Modifier.height(6.dp))
            }
            Text("$myRounds : $rivalRounds", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Text(
                if (suddenDeath) pt(language, "ANİ ÖLÜM", "SUDDEN DEATH") else pt(language, "RAUND $round", "ROUND $round"),
                color = Color.White.copy(alpha = .75f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
            )
            Text(pt(language, "Hazırlan", "Get ready"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            DuelDie(seconds.toString(), PremierBoard.Tile, PremierBoard.TileInk,
                Modifier.padding(vertical = 10.dp).size(106.dp), large = true,
                pitch = { 14f + (1f - beat.value) * 28f }, yaw = { -7f + (1f - beat.value) * 18f },
                description = pt(language, "$seconds saniye", "$seconds seconds"))
            Text(
                if (youStart) pt(language, "Yeni raundu sen başlatıyorsun", "You open the new round")
                else pt(language, "Yeni raundu rakibin başlatıyor", "Your rival opens the new round"),
                color = Color.White.copy(alpha = .85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            // Chat is open during the break.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(premierQuickMessages(language)) { quick ->
                    Surface(
                        onClick = { onQuickMessage(quick) },
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = .16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = .35f)),
                    ) {
                        Text(quick, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpenChat,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PremierBoard.Tile, contentColor = PremierBoard.TileInk),
            ) {
                Icon(Icons.Rounded.ChatBubbleOutline, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(pt(language, "SOHBETİ AÇ", "OPEN CHAT"), fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun PremierArenaHeader(
    language: String,
    room: GameRoomDto,
    me: ProfileDto?,
    opponent: ProfileDto?,
    rivalName: String,
    myRoundScore: Int,
    rivalRoundScore: Int,
    myStreak: Int,
    rivalStreak: Int,
    myTurn: Boolean,
    rivalTurn: Boolean,
    myGain: Pair<Int, Int>?,
    rivalGain: Pair<Int, Int>?,
) {
    // Large portraits: the cards are the players' identity during the duel.
    val cardHeight = 92.dp
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PremierSymmetricPlayerCard(
            language = language,
            name = me?.displayName ?: pt(language, "Sen", "You"),
            avatar = me?.avatarPath,
            gender = me?.gender,
            visible = me?.avatarVisibility != "hidden",
            score = myRoundScore,
            streak = myStreak,
            active = myTurn,
            gain = myGain,
            accent = PremierBoard.Mine,
            soft = PremierBoard.MineSoft,
            mirrored = false,
            modifier = Modifier.weight(1f).height(cardHeight),
            nameColor = SonHarfCosmetics.playerNameColor,
            nameStyleId = SonHarfCosmetics.nameStyleId,
            frameId = rememberPlayerFrame(me?.id),
        )
        PremierSymmetricPlayerCard(
            language = language,
            name = rivalName,
            avatar = opponent?.avatarPath,
            gender = opponent?.gender,
            visible = opponent?.avatarVisibility != "hidden",
            score = rivalRoundScore,
            streak = rivalStreak,
            active = rivalTurn,
            gain = rivalGain,
            accent = PremierBoard.Rival,
            soft = PremierBoard.RivalSoft,
            mirrored = true,
            modifier = Modifier.weight(1f).height(cardHeight),
            bot = room.isBot,
            frameId = if (room.isBot) null else rememberPlayerFrame(opponent?.id),
            mascot = if (room.isBot) null else rememberRivalMascot(opponent?.id),
        )
    }
}

/** A player card; the rival's is the mirror image of yours. The active player's card breathes. */
@Composable
private fun PremierSymmetricPlayerCard(
    language: String,
    name: String,
    avatar: String?,
    gender: String?,
    visible: Boolean,
    score: Int,
    streak: Int,
    active: Boolean,
    gain: Pair<Int, Int>?,
    accent: Color,
    soft: Color,
    mirrored: Boolean,
    modifier: Modifier,
    bot: Boolean = false,
    nameColor: Color = PremierArenaSky.Ink,
    nameStyleId: String? = null,
    frameId: String? = null,
    mascot: WordSiegeMascotSkin? = null,
) {
    val shownScore by animateIntAsState(score, tween(450), label = "score-count")
    val breath by animateFloatAsState(if (active) .85f else .45f,
        tween(220, easing = FastOutSlowInEasing), label = "card-focus")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(gain?.first) {
        if (gain != null) {
            pop.snapTo(.0f)
            pop.animateTo(1f, tween(900))
        }
    }
    val showGain by remember(pop) { derivedStateOf { pop.value < 1f } }
    val avatarView: @Composable () -> Unit = {
        if (bot) {
            PremierBotAvatar(size = 70.dp, accent = accent, name = name)
        } else {
            ProfilePhotoAvatarRectWithGender(
                avatarPath = if (visible) avatar else null,
                gender = gender,
                name = name,
                width = 70.dp,
                height = 70.dp,
                accent = accent,
                frameId = frameId,
            )
        }
    }
    // The rival's own mascot rides on their card; you see it whether or not you own a mascot.
    val avatarWithMascot: @Composable () -> Unit = {
        Box {
            avatarView()
            if (mascot != null) {
                WordSiegeMascot(
                    moveId = null,
                    lastMoveMine = false,
                    pendingCells = emptyList(),
                    playerTurn = active,
                    modifier = Modifier.align(if (mirrored) Alignment.TopStart else Alignment.TopEnd).offset(x = if (mirrored) (-12).dp else 12.dp, y = (-8).dp).size(28.dp),
                    hat = WordSiegeMascotHat.NONE,
                    skin = mascot,
                )
            }
        }
    }
    val info: @Composable (Modifier, @Composable () -> Unit) -> Unit = { infoModifier, scoreSlot ->
        Column(infoModifier, horizontalAlignment = if (mirrored) Alignment.End else Alignment.Start) {
            Text(
                name,
                color = if (nameColor == PremierUi.Ink || nameColor == PremierArenaSky.Ink) PremierBoard.Ink else nameColor,
                fontSize = 14.sp,
                style = premiumNameStyle(nameStyleId),
                fontWeight = if (nameStyleId == null) FontWeight.Black else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The score sits under the name, so the name gets the card's whole width.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val label: @Composable () -> Unit = {
                    Text(
                        if (streak >= 2) pt(language, "$streak seri", "$streak streak") else pt(language, "Raund Puanı", "Round Score"),
                        color = if (streak >= 2) PremierBoard.GoldEdge else PremierBoard.Muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (mirrored) { Box(Modifier.weight(1f, fill = false)) { label() }; scoreSlot() } else { scoreSlot(); Box(Modifier.weight(1f, fill = false)) { label() } }
            }
        }
    }
    val scoreView: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Text(
                shownScore.toString(),
                color = PremierBoard.Ink,
                fontSize = 26.sp,
                maxLines = 1,
                softWrap = false,
                fontWeight = FontWeight.Black,
                modifier = Modifier.graphicsLayer {
                    val bump = if (pop.value < 1f) 1f + .22f * kotlin.math.sin(pop.value * Math.PI.toFloat()) else 1f
                    scaleX = bump
                    scaleY = bump
                },
            )
            if (gain != null && showGain && gain.second != 0) {
                Text(
                    if (gain.second > 0) "+${gain.second}" else gain.second.toString(),
                    color = if (gain.second > 0) accent else PremierBoard.Danger,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.graphicsLayer {
                        translationY = -(12f + pop.value * 11f).dp.toPx()
                        rotationY = if (mirrored) -14f * (1f - pop.value) else 14f * (1f - pop.value)
                        alpha = (1f - pop.value).coerceIn(0f, 1f)
                    },
                )
            }
        }
    }
    // Premium card: gold-edged when it is this player's move, a soft accent wash behind the portrait.
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (active) soft else PremierBoard.Card,
        border = BorderStroke(
            if (active) 2.dp else 1.dp,
            if (active) Brush.linearGradient(listOf(PremierBoard.Gold, accent.copy(alpha = breath), PremierBoard.Gold))
            else Brush.linearGradient(listOf(PremierBoard.Gold.copy(alpha = .35f), PremierBoard.CardBorder)),
        ),
        shadowElevation = if (active) 6.dp else 2.dp,
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .duelRelief(if (active) soft else PremierBoard.Card, 20.dp, if (active) 4.dp else 2.dp)
                .background(Brush.horizontalGradient(
                    if (mirrored) listOf(Color.Transparent, accent.copy(alpha = if (active) .14f else .06f))
                    else listOf(accent.copy(alpha = if (active) .14f else .06f), Color.Transparent),
                ))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!mirrored) {
                avatarWithMascot()
                Spacer(Modifier.width(7.dp))
                info(Modifier.weight(1f), scoreView)
            } else {
                info(Modifier.weight(1f), scoreView)
                Spacer(Modifier.width(7.dp))
                avatarWithMascot()
            }
        }
    }
}

@Composable
private fun PremierMiniPlayer(name: String, avatar: String?, gender: String?, visible: Boolean, rounds: Int, streak: Int, accent: Color, bot: Boolean, modifier: Modifier, nameColor: Color = PremierUi.Ink) {
    val isLeft = accent == PremierUi.Ocean
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isLeft) Arrangement.Start else Arrangement.End,
    ) {
        if (isLeft) {
            ProfilePhotoAvatarRectWithGender(
                avatarPath = if (visible) avatar else null,
                gender = gender,
                name = name,
                width = 70.dp,
                height = 54.dp,
                accent = accent,
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.widthIn(max = 68.dp),
            horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End,
        ) {
            Text(name, color = nameColor, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(3) { i -> Box(Modifier.size(9.dp).clip(CircleShape).background(if (i < rounds) PremierUi.Gold else PremierUi.Border)) }
            }
            if (streak >= 2) Text("🔥 $streak", color = PremierUi.Red, fontSize = 9.sp, fontWeight = FontWeight.Black)
        }
        if (!isLeft) {
            Spacer(Modifier.width(8.dp))
            if (bot) PremierBotAvatar(size = 58.dp, accent = accent, name = name)
            else ProfilePhotoAvatarRectWithGender(
                avatarPath = if (visible) avatar else null,
                gender = gender,
                name = name,
                width = 70.dp,
                height = 54.dp,
                accent = accent,
            )
        }
    }
}

@Composable
private fun PremierBotAvatar(size: Dp, accent: Color, name:String) {
    ProfilePhotoAvatarWithGender(null,botGenderForName(name),name,size,accent=accent)
}

@Composable
private fun PremierTurnBadge(language: String, myTurn: Boolean, status: String, botThinking: Boolean = false, rivalName: String = "") {
    val active = status in setOf("playing", "final", "sudden_death")
    val pulse by animateFloatAsState(if (active && myTurn) 1f else .85f,
        tween(220, easing = FastOutSlowInEasing), label = "turn-focus")
    val dots = if (active && botThinking && !myTurn) {
        val transition = rememberInfiniteTransition(label = "turn-badge")
        val value by transition.animateFloat(0f, 3.99f, infiniteRepeatable(tween(1_200)), label = "thinking-dots")
        value
    } else 0f
    val label = when {
        !active -> pt(language, "ARENA SENKRONİZE EDİLİYOR", "SYNCING ARENA")
        myTurn -> pt(language, "HAMLE SIRASI SENDE", "YOUR TURN")
        botThinking -> pt(language, "$rivalName düşünüyor", "$rivalName is thinking") + ".".repeat(dots.toInt())
        else -> pt(language, "HAMLE SIRASI RAKİPTE", "RIVAL'S TURN")
    }
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (myTurn) PremierBoard.Gold.copy(alpha = pulse) else PremierBoard.Ink.copy(alpha = .08f),
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            // Dark ink on the gold badge in every theme (the Black Theme's gold ink vanished on gold).
            color = if (myTurn) PremierBoard.OnGold else PremierBoard.Ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = .6.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun PremierReconnectBanner(language: String, reconnectingMe: Boolean, seconds: Int) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = PremierUi.GoldSoft,
        border = BorderStroke(1.dp, PremierUi.Gold.copy(alpha = .35f)),
    ) {
        Text(
            if (reconnectingMe) {
                pt(
                    language,
                    "Bağlantın yeniden doğrulanıyor • ${seconds.coerceAtLeast(1)} sn",
                    "Revalidating your connection • ${seconds.coerceAtLeast(1)} sec",
                )
            } else {
                pt(
                    language,
                    "Rakip yeniden bağlanıyor • ${seconds.coerceAtLeast(1)} sn",
                    "Rival is reconnecting • ${seconds.coerceAtLeast(1)} sec",
                )
            },
            Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            color = PremierUi.Gold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
    }
}

/** The turn clock as a bar across the screen: it drains toward the centre, seconds in the middle. */
@Composable
private fun PremierPressureStrip(
    language: String,
    myScore: Int,
    rivalScore: Int,
    myStreak: Int,
    rivalStreak: Int,
    seconds: Int,
    totalSeconds: Int = PREMIER_TURN_SECONDS,
    myTurn: Boolean = true,
    active: Boolean = true,
    myWords: Int = 0,
    rivalWords: Int = 0,
    keepLine: Boolean = false,
    below: @Composable () -> Unit = {},
) {
    val danger = active && myTurn && seconds in 1..5
    // A fresh turn fills immediately; avoid an empty bar during the first second.
    val ratio = if (!active) 1f else (seconds.toFloat() / totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
    var lastRatio by remember { mutableFloatStateOf(ratio) }
    val refill = remember(ratio) { ratio > lastRatio }
    SideEffect { lastRatio = ratio }
    val progress by animateFloatAsState(
        ratio,
        tween(if (refill) 100 else 900, easing = LinearEasing),
        label = "turn-bar",
    )
    val barColor = when {
        !active -> PremierBoard.CardBorder
        danger -> PremierBoard.Danger
        seconds <= 8 -> PremierBoard.Gold
        myTurn -> PremierBoard.Mine
        else -> PremierBoard.Rival
    }
    // The flash is read only while drawing the bar, so the strip (and its slot) never recomposes
    // every frame during the last seconds.
    val flashState = if (danger) {
        val flash = remember { Animatable(1f) }
        LaunchedEffect(seconds) {
            flash.snapTo(1f)
            flash.animateTo(.72f, tween(240))
            flash.animateTo(1f, tween(300))
        }
        flash
    } else null
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PremierWordCountChip(pt(language, "SEN", "YOU"), myWords, PremierBoard.Mine, active = active && myTurn)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .drawBehind {
                            val r = size.height / 2f
                            drawRoundRect(Color(0xFF0B2633), cornerRadius = CornerRadius(r, r))
                            drawLine(Color.White.copy(alpha = .31f), Offset(r, size.height),
                                Offset(size.width - r, size.height), 1.dp.toPx())
                            // Drains symmetrically toward the middle.
                            val w = size.width * progress.coerceIn(0f, 1f)
                            drawRoundRect(
                                Brush.verticalGradient(listOf(lerp(barColor, Color.White, .44f), barColor,
                                    lerp(barColor, Color.Black, .18f))),
                                alpha = flashState?.value ?: 1f,
                                topLeft = Offset((size.width - w) / 2f, 0f),
                                size = Size(w, size.height),
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                )
                if (active) {
                    Surface(shape = CircleShape, color = PremierUi.Surface, border = BorderStroke(2.dp, barColor), shadowElevation = 2.dp) {
                        // A fixed square with the digits centred on both axes (no font padding).
                        Box(Modifier.size(28.dp).duelRelief(PremierUi.Surface, 14.dp, 2.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "${seconds.coerceAtLeast(0)}",
                                color = if (danger) PremierBoard.Danger else PremierBoard.Ink,
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                                ),
                            )
                        }
                    }
                }
            }
            // The line is always reserved so the board does not jump when it appears. It carries the
            // critical warning, or else the player's streak (in the layout, never over the cards).
            Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                if (!danger || keepLine) {
                    below()
                } else {
                    Text(
                        pt(language, "KRİTİK 5 SANİYE", "CRITICAL 5 SECONDS"),
                        Modifier.graphicsLayer { alpha = flashState?.value ?: 1f },
                        color = PremierBoard.Danger,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        PremierWordCountChip(pt(language, "RAKİP", "RIVAL"), rivalWords, PremierBoard.Rival, active = active && !myTurn)
    }
}

/** A single rack animation per accepted word. A typed letter only animates at its own position. */
@Composable
internal fun DuelLetterRack(
    word: String,
    modifier: Modifier,
    preferred: Dp,
    suffix: Int = 0,
    prefix: Int = 0,
    typing: Boolean = false,
    transfer: DuelTransfer? = null,
) {
    // Track typing before the early return and outside the row layout: when a long
    // word wraps, Compose can recreate its rows. Only a genuinely appended glyph
    // should pop; neither backspace nor a change in row count is a new keystroke.
    val previousTyped = remember(typing) { arrayOf("") }
    val poppedIndex = remember(typing, word) {
        if (typing) duelTypedAppendIndex(previousTyped[0], word) else null
    }
    SideEffect { previousTyped[0] = if (typing) word else "" }
    val pop = remember(typing, word) { Animatable(if (poppedIndex != null) 0f else 1f) }
    LaunchedEffect(pop) {
        if (poppedIndex != null) pop.animateTo(1f, spring(dampingRatio = .68f, stiffness = 540f))
    }
    if (word.isEmpty()) return
    val rise = remember(if (typing) null else word) { Animatable(if (typing || transfer!=null) 1f else 0f) }
    // Keep long words readable immediately. This visual cap never delays input or alters bot turns.
    val total = premierWordLandMillis(word.length).coerceAtMost(395L).toInt()
    val stagger = (total - PREMIER_WORD_TILE_DROP_MS).toFloat() / (word.length - 1).coerceAtLeast(1)
    LaunchedEffect(if (typing) null else word) {
        if (!typing && transfer==null) rise.animateTo(1f, tween(total, easing = LinearEasing))
    }
    BoxWithConstraints(modifier.clearAndSetSemantics { contentDescription = word }, contentAlignment = Alignment.Center) {
        val rack = duelRackLayout(word.length, maxWidth.value, maxHeight.value, preferred.value)
        if (rack.edge < 1f) return@BoxWithConstraints
        // Use pixel positions, not the sum of rounded dp widths, to fit the last glyph at every density.
        val display = LocalDensity.current
        val gapPx = with(display) { rack.gap.dp.roundToPx() }
        val edgePx = with(display) {
            minOf(rack.edge.dp.roundToPx(), (maxWidth.roundToPx() - (rack.columns - 1) * gapPx) / rack.columns,
                (maxHeight.roundToPx() - (rack.rows - 1) * gapPx) / rack.rows).coerceAtLeast(1)
        }
        val tile = with(display) { edgePx.toDp() }
        val gap = with(display) { gapPx.toDp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(rack.rows) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    val start = row * rack.columns
                    for (index in start until minOf(start + rack.columns, word.length)) {
                        val linked = index < prefix || index >= word.length - suffix
                        val launchPoint = if (transfer != null && suffix > 0 && index == word.length - suffix)
                            transfer.source(suffix, gapPx) else Modifier
                        DuelDie(
                            text = word[index].toString(), face = PremierBoard.Tile,
                            ink = if (linked) PremierBoard.OnGold else PremierBoard.TileInk,
                            gold = linked,
                            fontRatio = if (tile < 24.dp) .72f else .64f,
                            modifier = Modifier.size(tile).then(launchPoint).graphicsLayer {
                                val progress = if (typing) {
                                    if (index == poppedIndex) pop.value else 1f
                                } else FastOutSlowInEasing.transform(
                                    ((rise.value * total - index * stagger) /
                                        PREMIER_WORD_TILE_DROP_MS).coerceIn(0f, 1f))
                                val distance = 1f - progress
                                cameraDistance = 10f * this.density
                                rotationX = distance * if (typing) 43f else -48f
                                translationY = distance * size.height * if (typing) .36f else -.54f
                                scaleX = 1f - .23f * distance
                                scaleY = scaleX
                                alpha = (.30f + .70f * progress).coerceIn(0f, 1f)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A diagonal band of light that sweeps across a tile; [position] runs from -0.4 to 1.4. */
@Composable
private fun PremierTileShine(position: Float, modifier: Modifier) {
    Canvas(modifier) {
        val x = size.width * position
        val band = size.width * .35f
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = .28f), Color.Transparent),
                start = Offset(x - band, 0f),
                end = Offset(x + band, size.height),
            ),
            size = size,
        )
    }
}

/** The letter to play: one polished tile; a light sweep marks each new letter and your turn. */
@Composable
internal fun PremierTargetCard(
    language: String,
    required: String,
    gameMode: String,
    round: Int,
    size: Dp,
    seconds: Int = PREMIER_TURN_SECONDS,
    totalSeconds: Int = PREMIER_TURN_SECONDS,
    active: Boolean = true,
    suddenDeath: Boolean = false,
    event: Long? = null,
    typed: Int = 0,
    showLabel: Boolean = true,
    transfer: DuelTransfer? = null,
) {
    // A light sweep crosses the tile whenever a new letter arrives, and again gently on your turn.
    val shine = remember(required) { Animatable(-.4f) }
    LaunchedEffect(required, round, event) {
        shine.snapTo(-.4f)
        shine.animateTo(1.4f, tween(950, easing = FastOutSlowInEasing))
    }
    val drop = remember(required, event, round) { Animatable(if (transfer==null) 1f else 0f) }
    LaunchedEffect(drop) {
        if (transfer != null) drop.animateTo(1f, tween(390, easing = FastOutSlowInEasing))
        else drop.animateTo(1f, spring(dampingRatio = .73f, stiffness = 315f))
    }
    val nudge = remember { Animatable(0f) }
    LaunchedEffect(typed, active) {
        if (active && typed > 0) {
            nudge.snapTo(if (typed % 2 == 1) 1f else -1f)
            nudge.animateTo(0f, spring(dampingRatio = .64f, stiffness = 460f))
        } else nudge.snapTo(0f)
    }
    val tile = size * .935f
    val shape = RoundedCornerShape(tile * .21f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size).then(transfer?.destination() ?: Modifier), contentAlignment = Alignment.Center) {
            val gold = PremierBoard.Gold
            val edge = if (active) gold else PremierBoard.Rival
            Box(Modifier.matchParentSize().duelPedestal(edge))
            DuelSparks(event, gold, Modifier.matchParentSize(), landing = transfer != null)
            Box(Modifier.size(tile).graphicsLayer {
                val plane = transfer?.position(drop.value, this.size.width)
                val left = 1f - drop.value
                translationX = plane?.x ?: 0f
                translationY = (plane?.y ?: (-left * 9.dp.toPx())) - this.size.height * .045f * drop.value
                scaleX = plane?.scale ?: (1f - .18f * left)
                scaleY = scaleX
            }) {
                // Convert through dp, independent of accessibility font scaling on the rest of the UI.
                val letterSize = with(LocalDensity.current) {
                    (tile * when {
                        required.length > 2 -> .24f
                        required.length > 1 -> .34f
                        else -> .59f
                    }).toSp()
                }
                val ratio = with(LocalDensity.current) { letterSize.toPx() / tile.toPx().coerceAtLeast(1f) }
                val spoken = if (required == "★") pt(language, "Serbest kelime", "Free word")
                    else pt(language, "Hedef $required", "Target $required")
                DuelDie(required, PremierBoard.Tile, PremierBoard.TileInk, Modifier.matchParentSize(),
                    large = true, fontRatio = ratio, description = spoken,
                    pitch = { 17f + 25f * (1f - drop.value) + nudge.value * 3f },
                    yaw = { (if (active) -8f else 8f) + (1f - drop.value) * 21f + nudge.value * 6f })
                Box(Modifier.align(Alignment.Center).size(tile * .79f).clip(shape)) {
                    if (shine.isRunning) PremierTileShine(shine.value, Modifier.matchParentSize())
                }
            }
        }
        if (showLabel)
        Text(
            when {
                suddenDeath -> pt(language, "ANİ ÖLÜM", "SUDDEN DEATH")
                required == "★" -> pt(language, "SERBEST KELİME", "FREE WORD")
                gameMode == "expert" -> pt(language, "HEDEF • x${round.coerceIn(1, 3)}", "TARGET • x${round.coerceIn(1, 3)}")
                else -> pt(language, "HEDEF HARF", "TARGET LETTER")
            },
            color = if (suddenDeath) PremierBoard.Danger else PremierBoard.Ink.copy(alpha = .7f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(top = 2.dp), maxLines = 1,
        )
    }
}

/** The word just played as tiles that drop in one by one; the linking letters are gold. */
@Composable
internal fun PremierLastWordCard(
    language: String,
    word: String,
    mine: Boolean,
    linkLetters: Int,
    veryCompact: Boolean,
    transfer: DuelTransfer?,
) {
    val latestPlayedWord = word
    if (latestPlayedWord.isBlank()) {
        Text(
            latestPlayedWord.ifBlank { pt(language, "İLK KELİME SERBEST", "FREE OPENING WORD") },
            color = PremierBoard.Ink.copy(alpha = .8f),
            fontSize = if (veryCompact) 14.sp else 16.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
        )
        return
    }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
        val owner = if (mine) pt(language, "SEN", "YOU") else pt(language, "RAKİP", "RIVAL")
        Text(owner, Modifier.clip(RoundedCornerShape(7.dp))
            .duelRelief(if (mine) Color(0xFF21714D) else Color(0xFFAA3937), 7.dp, 2.dp)
            .padding(horizontal = 5.dp, vertical = 4.dp),
            color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1)
        DuelLetterRack(latestPlayedWord, Modifier.weight(1f, fill = false).fillMaxHeight()
            .widthIn(max = (latestPlayedWord.length * 40).dp).fillMaxWidth(),
            preferred = if (veryCompact) 33.dp else 38.dp, suffix = linkLetters, transfer = transfer)
    }
}

/** Your word as tiles that pop in as you type; a mistake shakes the rack. */
@Composable
private fun PremierInputBar(
    language: String,
    input: String,
    required: String,
    myTurn: Boolean,
    busy: Boolean,
    usedWords: List<GameWordDto> = emptyList(),
    shakeKey: String? = null,
    verdict: String? = null,
    modifier: Modifier = Modifier,
) {
    val shown = premierUpper(input, language)
    val matching = matchingLink(required, shown)
    val problem = when {
        !myTurn || input.isEmpty() -> null
        required != "★" && matching < minOf(shown.length, required.length) -> "wrong_start_letter"
        shown.length < maxOf(2, required.length) -> null
        else -> premierLocalRejection(input, required, usedWords.map { it.normalizedWord.ifBlank { it.word } }, language)
    }
    val shake = remember { Animatable(0f) }
    // A rejected word: a red "YANLIŞ" flashes over the bar, then fades away.
    val wrongAlpha = remember { Animatable(0f) }
    LaunchedEffect(shakeKey) {
        if (shakeKey == null) {
            wrongAlpha.snapTo(0f)
            shake.snapTo(0f)
        } else {
            launch {
                wrongAlpha.snapTo(1f)
                delay(900)
                wrongAlpha.animateTo(0f, tween(350))
            }
            for (offset in listOf(5f, -4f, 3f, -2f, 1f, 0f)) shake.animateTo(offset, tween(45))
        }
    }
    val accent = when {
        problem != null -> PremierBoard.Danger
        myTurn -> PremierBoard.Mine
        else -> PremierBoard.CardBorder
    }
    Box(modifier.fillMaxWidth()) {
    Surface(
        modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value.dp.toPx() },
        shape = RoundedCornerShape(16.dp),
        color = PremierBoard.Card,
        border = BorderStroke(if (myTurn) 2.dp else 1.dp, accent),
    ) {
        Column(Modifier.duelRelief(PremierBoard.Card, 16.dp)
            .padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                if (input.isNotBlank() && !busy) {
                    DuelLetterRack(shown, Modifier.fillMaxSize(), preferred = 35.dp,
                        prefix = matching, typing = true)
                } else {
                    Text(
                        when {
                            busy -> pt(language, "DOĞRULANIYOR…", "VERIFYING…")
                            !myTurn -> pt(language, "Rakibin hamlesini bekle…", "Wait for your rival…")
                            required == "★" -> pt(language, "KELİMENİ YAZ…", "TYPE YOUR WORD…")
                            else -> pt(language, "$required İLE BAŞLAYAN KELİMEYİ YAZ…", "TYPE A WORD STARTING WITH $required…")
                        },
                        color = PremierBoard.Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // A fixed one-line slot: a rejection note never grows the bar or pushes the board.
            Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) {
                if (verdict != null && problem == null && input.isBlank()) {
                    Text(verdict, color = if (shakeKey == null) PremierBoard.Ink else PremierBoard.Danger,
                        fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else if (problem != null) {
                    Text(
                        validationMessage(language, problem),
                        color = PremierBoard.Danger,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    if (wrongAlpha.value > 0f && input.isBlank()) {
        Surface(
            modifier = Modifier.align(Alignment.Center).graphicsLayer { alpha = wrongAlpha.value },
            shape = RoundedCornerShape(99.dp),
            color = PremierBoard.Danger,
            shadowElevation = 6.dp,
        ) {
            Text(
                pt(language, "✕  YANLIŞ", "✕  WRONG"),
                Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
            )
        }
    }
    }
}

@Composable
private fun PremierKeyboard(language: String, value: String, required: String, enabled: Boolean, keyHeight: Dp, onInput: (String) -> Unit, onSubmit: () -> Unit, onKeyBounds: ((String,android.graphics.Rect)->Unit)? = null) {
    val view=LocalView.current
    fun measured(id:String):Modifier = if(onKeyBounds==null) Modifier else Modifier.onGloballyPositioned { coordinates ->
        val b=coordinates.boundsInWindow()
        val screen=IntArray(2);val window=IntArray(2)
        view.getLocationOnScreen(screen);view.getLocationInWindow(window)
        val dx=screen[0]-window[0];val dy=screen[1]-window[1]
        onKeyBounds(id,android.graphics.Rect(b.left.toInt()+dx,b.top.toInt()+dy,b.right.toInt()+dx,b.bottom.toInt()+dy))
    }
    val palette = SonHarfCosmetics.keyboardPalette
    val guided = if (enabled) nextLinkKey(required, premierUpper(value, language)) else null
    val rows = if (language == "en") listOf(
        listOf("Q","W","E","R","T","Y","U","I","O","P"),
        listOf("A","S","D","F","G","H","J","K","L"),
        listOf("Z","X","C","V","B","N","M"),
    ) else listOf(
        listOf("Q","W","E","R","T","Y","U","I","O","P","Ğ","Ü"),
        listOf("A","S","D","F","G","H","J","K","L","Ş","İ"),
        listOf("Z","X","C","V","B","N","M","Ö","Ç"),
    )
    Surface(
        color = palette.background,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        // A painted panel brings its own frame and must not sit on a shadow box.
        border = if (palette.panelImage == null) BorderStroke(1.dp, PremierUi.Border) else null,
        shadowElevation = if (palette.panelImage == null) 3.dp else 0.dp,
    ) {
        // A painted panel adds its crown band and frame; on compact screens keep both slim so the
        // board keeps its room.
        val painted = palette.panelImage != null
        val crownBand = if (keyHeight <= 35.dp) 22.dp else 30.dp
        Column(
            Modifier.fillMaxWidth()
                .keyboardTray(palette, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp), crownBand)
                .padding(start = if (painted) 2.dp else 6.dp, end = if (painted) 2.dp else 6.dp, top = 7.dp, bottom = if (painted) 6.dp else 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val widest = rows.first().size
            rows.forEachIndexed { index, row ->
                val last = index == rows.lastIndex
                Row(Modifier.fillMaxWidth().padding(horizontal = if (index == 1) 7.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    // Like the Android keyboard: letters keep row-one width, backspace sits on the right.
                    if (last) Spacer(Modifier.weight((widest - row.size - 1.6f).coerceAtLeast(.1f)))
                    row.forEach { key ->
                        val guide = if (key.firstOrNull() == guided) Modifier
                            .border(2.dp, Color(0xFFFFBE36), RoundedCornerShape(6.dp)) else Modifier
                        PremierKey(key, enabled && value.length < 30, Modifier.weight(1f).then(guide).then(measured(key)), keyHeight = keyHeight, keyDescription = pt(language, "Harf $key", "Letter $key")) {
                            SonHarfSoundFx.typingClick()
                            onInput((value + key).take(30))
                        }
                    }
                    if (last) {
                        PremierBackspaceKey(
                            enabled = enabled && value.isNotEmpty(),
                            modifier = Modifier.weight(1.6f),
                            keyHeight = keyHeight,
                            onDelete = { onInput(it) },
                            value = value,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PremierKey(pt(language, "TEMİZLE", "CLEAR"), enabled && value.isNotEmpty(), Modifier.weight(1.3f), keyHeight = keyHeight, alt = true) { onInput(""); SonHarfSoundFx.tap() }
                PremierKey(pt(language, "GÖNDER  ➤", "SEND  ➤"), enabled && value.length >= maxOf(2, required.length), Modifier.weight(2.7f).then(measured("submit")), keyHeight = keyHeight, action = true, keyDescription=pt(language,"GÖNDER","SEND")) { onSubmit(); SonHarfSoundFx.tap() }
            }
        }
    }
}

/** Android-style backspace: tap deletes one letter, holding it keeps deleting. */
@Composable
private fun PremierBackspaceKey(enabled: Boolean, modifier: Modifier, keyHeight: Dp, value: String, onDelete: (String) -> Unit) {
    val palette = SonHarfCosmetics.keyboardPalette
    val current by rememberUpdatedState(value)
    val deleteNow by rememberUpdatedState(onDelete)
    val isEnabled by rememberUpdatedState(enabled)
    val erase = sh("Sil", "Delete")
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .height(keyHeight)
            .clearAndSetSemantics {
                contentDescription = erase
                role = Role.Button
                if (enabled) onClick(label = erase) { deleteNow(current.dropLast(1)); true }
                else disabled()
            }
            .graphicsLayer {
                translationY = if (pressed && palette.keyImage == null) 2.dp.toPx() else 0f
                rotationX = if (pressed) 5f else 0f
                scaleX = if (pressed) .96f else 1f; scaleY = scaleX
            }
            .keyFace(palette, KeyKind.ALT, enabled, 6.dp, rememberSkinImage(palette.keyImage), pressed)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (!isEnabled) return@detectTapGestures
                        pressed = true
                        deleteNow(current.dropLast(1))
                        SonHarfSoundFx.tap()
                        val repeat = scope.launch {
                            delay(420)
                            while (isEnabled && current.isNotEmpty()) {
                                deleteNow(current.dropLast(1))
                                delay(70)
                            }
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            repeat.cancel()
                            pressed = false
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = erase,
            tint = if (enabled) palette.text else palette.text.copy(alpha = .42f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PremierKey(label: String, enabled: Boolean, modifier: Modifier, keyHeight: Dp, alt: Boolean = false, action: Boolean = false, keyDescription: String = label, onClick: () -> Unit) {
    val palette = SonHarfCosmetics.keyboardPalette
    val kind = when { action -> KeyKind.ACTION; alt -> KeyKind.ALT; else -> KeyKind.LETTER }
    SkinKey(kind, enabled, 6.dp, modifier.height(keyHeight), onClick, accessibilityLabel = keyDescription) {
        Text(label, color = palette.labelColor(kind, enabled), fontSize = if (label.length > 5) 11.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PremierChatSheet(
    language: String,
    messages: List<ChatMessageDto>,
    meId: String?,
    isBot: Boolean,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    // Newest message sits at the bottom, right above the input, and older ones move up; the list
    // is laid out bottom-up so it stays anchored when the keyboard opens and shrinks it.
    val recent = messages.takeLast(50).asReversed()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(0)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState, containerColor = PremierUi.Surface,
        // The sheet has its own window; mark it secure directly instead of relying on inheritance.
        properties = ModalBottomSheetProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
    ) {
        SecureChatContent()
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ChatBubbleOutline, null, tint = PremierBoard.Mine, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(pt(language, "Maç Sohbeti", "Match Chat"), color = PremierBoard.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Text(
                        if (isBot) pt(language, "AI ile serbestçe yazış.", "Chat freely with the AI.")
                        else pt(language, "Rakibinle gerçek zamanlı mesajlaş.", "Message your rival in real time."),
                        color = PremierBoard.Muted,
                        fontSize = 10.sp,
                    )
                }
            }

            if (messages.isEmpty()) {
                Surface(shape = RoundedCornerShape(14.dp), color = PremierUi.Ice) {
                    Text(
                        pt(language, "Henüz mesaj yok. İlk mesajı sen gönder.", "No messages yet. Send the first one."),
                        Modifier.fillMaxWidth().padding(14.dp),
                        color = PremierBoard.Muted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 280.dp),
                    reverseLayout = true,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(recent, key = { it.id }) { message ->
                        val mine = message.senderId == meId
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 14.dp,
                                    topEnd = 14.dp,
                                    bottomStart = if (mine) 14.dp else 4.dp,
                                    bottomEnd = if (mine) 4.dp else 14.dp,
                                ),
                                color = if (mine) PremierBoard.Mine else PremierUi.Ice,
                                shadowElevation = 1.dp,
                            ) {
                                Text(
                                    message.body,
                                    Modifier.widthIn(max = 280.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                                    color = if (mine) Color.White else PremierBoard.Ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            // Quick messages: one tap, also usable in the break between rounds.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(premierQuickMessages(language)) { quick ->
                    Surface(
                        onClick = { onSend(quick) },
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, PremierBoard.TileEdge),
                    ) {
                        Text(quick, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = PremierBoard.Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(300) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(pt(language, "Mesaj yaz…", "Type a message…")) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PremierBoard.Mine,
                        unfocusedBorderColor = PremierBoard.TileEdge,
                        focusedContainerColor = PremierUi.Ice,
                        unfocusedContainerColor = PremierUi.Ice,
                        focusedTextColor = PremierBoard.Ink,
                        unfocusedTextColor = PremierBoard.Ink,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        val text = draft.trim()
                        if (text.isNotEmpty()) {
                            onSend(text)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = PremierBoard.Mine),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, pt(language, "Gönder", "Send"))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun premierQuickMessages(language: String): List<String> = if (language == "en") {
    listOf("👋 Hi!", "👍 Good game", "🔥 Nice word!", "😅 That was close", "🍀 Good luck", "😄")
} else {
    listOf("👋 Selam!", "👍 İyi oyun", "🔥 Güzel kelime!", "😅 Kıl payı", "🍀 Bol şans", "😄")
}

/** Both players see the same prompt and server-anchored clock. No hints, bought advantages or
 * opponent words are exposed in this arena. Only the final server result reveals both entries. */
@Composable
internal fun PremierSimultaneousFinal(
    language: String, room: GameRoomDto, meId: String?,
    fetch: suspend () -> PremierFinalStateDto,
    submit: suspend (String) -> PremierFinalSubmitDto,
    onRoom: (GameRoomDto) -> Unit,
    onForfeit: () -> Unit,
    onKeyBounds: ((String,android.graphics.Rect)->Unit)? = null,
    onKeyboardReady: ((Boolean)->Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val fetchLatest by rememberUpdatedState(fetch)
    val submitLatest by rememberUpdatedState(submit)
    val onRoomLatest by rememberUpdatedState(onRoom)
    var prompt by remember(room.id) { mutableStateOf<String?>(null) }
    var clock by remember(room.id) { mutableStateOf<PremierFinalClock?>(null) }
    var now by remember(room.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var input by rememberSaveable(room.id) { mutableStateOf("") }
    var busy by remember(room.id) { mutableStateOf(false) }
    var acknowledged by remember(room.id) { mutableStateOf(false) }
    var feedback by remember(room.id) { mutableStateOf("") }
    var syncing by remember(room.id) { mutableStateOf(true) }
    val amHost = meId == room.hostId
    val locked = acknowledged || if (amHost) room.finalV1HostLocked else room.finalV1GuestLocked
    val rivalLocked = if (amHost) room.finalV1GuestLocked else room.finalV1HostLocked
    val (prep, play) = clock?.at(now) ?: (0L to 0L)
    val seconds = premierFinalSeconds(if (prep > 0L) prep else play)
    val preparing = prep > 0L
    val foreground = rememberAppForeground()
    val enabled = foreground && meId != null && !locked && !busy && !preparing && prompt != null && play > 0L
    if(onKeyboardReady!=null) SideEffect { onKeyboardReady(enabled) }

    LaunchedEffect(room.id, foreground, clock) {
        while (foreground) {
            now = SystemClock.elapsedRealtime()
            val reading = clock?.at(now) ?: break
            val remaining = if (reading.first > 0) reading.first else reading.second
            if (remaining <= 0L) break
            delay((remaining - 1L) % 1000L + 1L)
        }
    }
    LaunchedEffect(room.id, foreground) {
        while (foreground) {
            val began = SystemClock.elapsedRealtime()
            val state = gameRequestResult(timeoutMillis = 2_500L) { fetchLatest() }.getOrNull()
            val ended = SystemClock.elapsedRealtime()
            if (state != null) {
                if (state.room.id != room.id) return@LaunchedEffect
                onRoomLatest(state.room)
                if (state.room.isPremierFinished()) return@LaunchedEffect
                val fresh = PremierFinalClock.fromServer(state.prepMs,state.remainingMs,began,ended)
                val oldRemaining = clock?.at(ended)?.let { it.first+it.second }
                val freshRemaining = fresh.at(ended).let { it.first+it.second }
                // Never restart this immutable window on a delayed poll.
                if (oldRemaining == null || freshRemaining <= oldRemaining) clock = fresh
                state.prompt?.let { prompt = premierUpper(it, language) }
                syncing = false
                now = ended
            } else syncing = true
            delay(if (state == null) 750L else 400L)
        }
    }
    LaunchedEffect(seconds, preparing) {
        if (foreground && !locked && !preparing && seconds in 1..5 && prompt != null) SonHarfSoundFx.clockTick()
    }

    fun send() {
        if (!enabled || busy || acknowledged || input.length < 2) return
        // A delayed frame must never extend the server's final window.
        if (clock?.isOpenAt(SystemClock.elapsedRealtime()) != true) return
        val candidate = input
        val problem = premierLocalRejection(candidate,prompt.orEmpty(),emptyList(),language)
        if (problem != null) { feedback = validationMessage(language,problem); return }
        busy = true
        feedback = ""
        scope.launch {
            gameRequestResult(timeoutMillis = 3_500L) { submitLatest(candidate) }
                .onSuccess { result ->
                    onRoomLatest(result.room)
                    if (result.accepted) {
                        acknowledged = true
                        SonHarfSoundFx.wordAccepted()
                    } else {
                        feedback = when(result.reason) {
                            "attempt_limit" -> pt(language,"Deneme hakkı doldu.", "Attempt limit reached.")
                            "turn_expired" -> pt(language,"Süre doldu.", "Time is up.")
                            "already_locked" -> pt(language,"Kelimen kilitlendi.", "Your word is locked.")
                            "preparing" -> pt(language,"Başlangıcı bekle.", "Wait for the start.")
                            else -> validationMessage(language,result.reason)
                        }
                        SonHarfSoundFx.wrongWord()
                    }
                }
                .onFailure { feedback = pt(language,"Bağlantı yenileniyor; kelimeni kontrol et.", "Reconnecting; check your word.") }
            busy = false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().duelStage(PremierArenaSky.Surface,PremierArenaSky.BackgroundBottom,PremierBoard.TileEdge,false)) {
        val compact = maxHeight < 680.dp
        if (foreground && !preparing && play > 0 && prompt != null) {
            key(room.id) { FinalEdgeLight(locked, seconds, Modifier.matchParentSize()) }
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal=14.dp,vertical=8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            // The non-weighted input and keyboard are measured first, so the send
            // row cannot be squeezed off the bottom on short screens/font scaling.
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=onForfeit) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,pt(language,"Pes et","Surrender"),tint=PremierBoard.Ink) }
                Text(pt(language,"ÖLÜM KALIM FİNALİ","SUDDEN FINAL"),Modifier.weight(1f),
                    color=PremierBoard.Ink,fontSize=19.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
                Spacer(Modifier.width(48.dp))
            }
            val phaseLabel=when {
                clock==null -> pt(language,"Sunucuya bağlanıyor…","Connecting to server…")
                preparing -> pt(language,"FİNALE HAZIRLAN","GET READY")
                play<=0L -> pt(language,"SONUÇ HESAPLANIYOR","RESOLVING RESULT")
                prompt==null -> pt(language,"Ortak harf bekleniyor…","Waiting for shared letter…")
                else -> pt(language,"HER İKİ OYUNCU AYNI ANDA","BOTH PLAYERS AT ONCE")
            }
            Text(pt(language,"1 – 1  •  En uzun geçerli kelime kazanır","1 – 1  •  Longest valid word wins"),
                color=PremierBoard.Muted,fontSize=12.sp,textAlign=TextAlign.Center)
            if(compact) {
                // Keep the prompt alongside the live countdown, not below it:
                // even with a large font and short viewport it is available on the first frame.
                Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(0.85f),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(if(clock==null) "…" else seconds.toString(),color=if(!preparing && seconds in 1..5) PremierBoard.Danger else PremierBoard.Ink,
                            fontSize=42.sp,fontWeight=FontWeight.Black,maxLines=1)
                        Text(phaseLabel,color=PremierBoard.Muted,fontSize=11.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,maxLines=2)
                    }
                    Surface(Modifier.weight(1.15f),shape=RoundedCornerShape(15.dp),color=PremierBoard.Card,border=BorderStroke(1.dp,PremierBoard.CardBorder)) {
                        Column(Modifier.fillMaxWidth().padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(pt(language,"ORTAK HARF","SHARED LETTER"),color=PremierBoard.Muted,fontSize=11.sp,fontWeight=FontWeight.Bold)
                            if(prompt!=null && !preparing) {
                                Box(Modifier.fillMaxWidth().height(48.dp).clearAndSetSemantics {
                                    contentDescription=pt(language,"Ortak harf: ${prompt.orEmpty()}","Shared letter: ${prompt.orEmpty()}")
                                }) { DuelLetterRack(prompt.orEmpty(),Modifier.fillMaxSize(),preferred=44.dp) }
                            } else Text("?",color=PremierBoard.Ink,fontSize=29.sp,fontWeight=FontWeight.Black)
                        }
                    }
                }
                Text(if(locked) pt(language,"Kelimen güvenle kilitlendi","Your word is locked")
                    else pt(language,"Bir kelime gönder; eşit uzunlukta beraberlik.","One word; equal length is a draw."),
                    color=PremierBoard.Ink,fontSize=11.sp,textAlign=TextAlign.Center)
            } else {
            Spacer(Modifier.height(6.dp))
            LionStage(Modifier.fillMaxWidth().height(151.dp),!preparing && seconds in 1..5) {
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    DuelCrest(true,Modifier.size(90.dp,53.dp))
                    Text(if(clock==null) "…" else seconds.toString(),color=if(!preparing && seconds in 1..5) Color(0xFFFF875A) else Color.White,
                        fontSize=59.sp,lineHeight=62.sp,fontWeight=FontWeight.Black)
                    Text(phaseLabel,color=Color.White,fontSize=12.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(shape=RoundedCornerShape(18.dp),color=PremierBoard.Card,border=BorderStroke(1.dp,PremierBoard.CardBorder)) {
                Column(Modifier.fillMaxWidth().padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(pt(language,"ORTAK BAŞLANGIÇ HARFİ","SHARED STARTING LETTER"),color=PremierBoard.Muted,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    if(prompt!=null && !preparing) DuelLetterRack(prompt.orEmpty(),Modifier.height(61.dp).fillMaxWidth(),preferred=55.dp)
                    else Text("?",color=PremierBoard.Ink,fontSize=38.sp,fontWeight=FontWeight.Black)
                    Text(if(locked) pt(language,"Kelimen güvenle kilitlendi","Your word is locked")
                        else pt(language,"Bir kelime gönder. Eşit uzunlukta sonuç beraberlik.","Submit one word. Equal lengths are a draw."),
                        color=PremierBoard.Ink,fontSize=12.sp,textAlign=TextAlign.Center)
                }
            }
            }
            Spacer(Modifier.height(8.dp))
            Text(if(rivalLocked) pt(language,"Rakip kelimesini kilitledi","Rival locked their word")
                else pt(language,"Rakibin kelimesi gizli","Rival word stays hidden"),
                color=PremierBoard.Muted,fontSize=12.sp)
            if(syncing) Text(pt(language,"Bağlantı yenileniyor…","Reconnecting…"),color=PremierBoard.Muted,fontSize=11.sp)
            }
            Spacer(Modifier.height(6.dp))
            Surface(shape=RoundedCornerShape(16.dp),color=PremierBoard.Card,border=BorderStroke(1.dp,PremierBoard.CardBorder)) {
                Column(Modifier.fillMaxWidth().padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(36.dp),contentAlignment=Alignment.Center) {
                    if(input.isNotEmpty()) Box(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = pt(language,"Kelimen: $input","Your word: $input") }) {
                        DuelLetterRack(input,Modifier.fillMaxWidth().height(36.dp),preferred=34.dp,typing=true)
                    }
                    else Text(if(locked) pt(language,"GÖNDERİLDİ","SUBMITTED") else pt(language,"KELİMENİ YAZ","TYPE YOUR WORD"),
                        color=PremierBoard.Ink,fontWeight=FontWeight.Bold)
                    }
                    Text(feedback.ifBlank { if(locked) pt(language,"Sürenin tamamlanması bekleniyor","Waiting for the shared deadline") else " " },
                        color=if(feedback.isBlank()) PremierBoard.Muted else PremierBoard.Danger,fontSize=11.sp,textAlign=TextAlign.Center,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(6.dp))
            PremierKeyboard(language,input,prompt ?: "★",enabled,if(compact) 32.dp else 40.dp,onInput={input=it},onSubmit={send()},onKeyBounds=onKeyBounds)
        }
        PremierHeartbeatEdge(enabled && seconds in 1..5,seconds)
    }
}

@Composable
internal fun PremierFinalWords(room: GameRoomDto, meId: String?, language: String, ink: Color) {
    val host = room.hostId==meId
    val mine = if(host) room.finalV1HostWord else room.finalV1GuestWord
    val rival = if(host) room.finalV1GuestWord else room.finalV1HostWord
    Column(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Text(pt(language,"10 SANİYELİK FİNAL","10-SECOND FINAL"),color=ink,fontSize=13.sp,fontWeight=FontWeight.Black)
        Text(pt(language,"Sen","You")+" · "+(mine?.let{premierUpper(it,language)+" ("+it.length+")"} ?: "—"),color=ink,fontSize=16.sp,fontWeight=FontWeight.Bold)
        Text(pt(language,"Rakip","Rival")+" · "+(rival?.let{premierUpper(it,language)+" ("+it.length+")"} ?: "—"),color=ink,fontSize=16.sp,fontWeight=FontWeight.Bold)
    }
}

@Composable
private fun PremierResult(reviewWord: String?, language: String, room: GameRoomDto, meId: String?, busy: Boolean, notice: String, onRematch: () -> Unit, onHome: () -> Unit, playerName: String? = null, playerGender: String? = null, words: List<GameWordDto> = emptyList()) {
    var series by remember(room.id) { mutableStateOf<LastLetterSeries?>(null) }
    LaunchedEffect(room.id, meId) {
        if (!room.isBot && meId != null) gameRequestResult { OnlineGameBackend().lastLetterSeriesFor(room, meId) }.onSuccess { series = it }
    }
    val amHost = meId == room.hostId
    val myScore = if (amHost) room.hostScore else room.guestScore
    val rivalScore = if (amHost) room.guestScore else room.hostScore
    val won = when {
        room.isBot -> room.winnerId == meId && !room.winnerIsBot
        else -> room.winnerId == meId
    }
    val mascotOutcome = when {
        won -> WordSiegeMascotOutcome.WIN
        room.winnerId == null && !room.winnerIsBot -> WordSiegeMascotOutcome.DRAW
        else -> WordSiegeMascotOutcome.LOSS
    }
    // The result is heard once: a fanfare for a win, a gentle phrase otherwise.
    LaunchedEffect(room.id) {
        when (mascotOutcome) {
            WordSiegeMascotOutcome.WIN -> SonHarfSoundFx.victory()
            WordSiegeMascotOutcome.LOSS -> SonHarfSoundFx.defeat()
            WordSiegeMascotOutcome.DRAW -> SonHarfSoundFx.bonus()
        }
    }
    if (mascotOutcome != WordSiegeMascotOutcome.DRAW) {
        // Every player: the victory or defeat clip full screen, the result underneath.
        MatchResultScreen(
            won = won,
            title = if (won) pt(language, "KAZANDIN!", "YOU WON!") else pt(language, "KAYBETTİN", "YOU LOST"),
            subtitle = notice.ifBlank { null } ?: if (!won) pt(language, "Pes etme! Ekrandan çıkmadan rakibine rövanş teklif et.", "Don't give up! Offer your rival a rematch right here.") else null,
            mine = ResultScore(pt(language, "SEN", "YOU"), "$myScore"),
            rival = ResultScore(pt(language, "RAKİP", "RIVAL"), "$rivalScore"),
            // The loser is invited to carry on straight away; the winner can offer a rematch too.
            primaryLabel = if (busy) "…" else if (series?.complete == true) pt(language, "YENİ SERİ", "NEW SERIES")
                else if (won) pt(language, "RÖVANŞ", "REMATCH") else pt(language, "DEVAM EDELİM", "LET'S GO AGAIN"),
            onPrimary = { if (!busy) onRematch() },
            secondaryLabel = pt(language, "ANA SAYFA", "HOME"),
            onSecondary = onHome,
            details = {
                if (room.finalV1StartAt != null) PremierFinalWords(room, meId, language, Color.White)
                LastLetterResultDetails(room, words, meId, series)
                reviewWord?.let { Text(premierUpper(it,language),color=Color.White);WordReviewButton(it,language) }
            },
            lastLetter = true,
            scoreExplanation = if (room.finalV1StartAt != null && room.lastEvent == "simultaneous_final_finished")
                pt(language,"10 saniyelik finalde daha uzun geçerli kelime kazanır. Önceki raund puanları değişmez.","The longer valid word wins the 10-second final. Earlier round scores are unchanged.")
                else pt(language, "Maç sonucu kazanılan rauntlara göre belirlenir. Süre aşımı veya pes etme de maçı bitirebilir; toplam puan sırası farklı olabilir.",
                "The match result follows rounds won. A timeout or resignation can also end the match, so the total-score order may differ."),
        )
        return
    }
    val glowTransition = rememberInfiniteTransition(label = "result-glow")
    val glow by glowTransition.animateFloat(.6f, 1f, infiniteRepeatable(tween(1_100), RepeatMode.Reverse), label = "result-glow-value")
    Box(Modifier.fillMaxSize().duelStage(PremierArenaSky.Surface, PremierArenaSky.BackgroundBottom, PremierBoard.TileEdge, false)) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(150.dp).graphicsLayer { scaleX = glow; scaleY = glow }.background(
                    Brush.radialGradient(listOf((if (won) PremierUi.Gold else PremierUi.Red).copy(alpha = .45f), Color.Transparent)),
                    CircleShape,
                )
            )
            DuelCrest(true, Modifier.size(184.dp, 134.dp))
            // Taç Zaferi: the purchased crown comes down onto the victory, as in Kelime Tahtı.
            if (won && SonHarfCosmetics.crownVictory) {
                CrownVictoryCelebration(eventKey = "sonharf:${room.id}", modifier = Modifier.size(190.dp), compact = true)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(if (won) pt(language, "ZAFER", "VICTORY") else pt(language, "MAÇ BİTTİ", "MATCH OVER"), color = if (won) PremierUi.Ocean else PremierUi.Red, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
        Text(if (won) pt(language, "Rakibini geride bıraktın.", "You outplayed your rival.") else pt(language, "Yeni maçta geri dön.", "Come back stronger next match."), color = PremierUi.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(22.dp))
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(23.dp), color = PremierUi.Surface, border = BorderStroke(1.dp, PremierUi.Border)) {
            Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                PremierResultMetric(pt(language, "SKOR", "SCORE"), "$myScore")
                Box(Modifier.width(1.dp).height(52.dp).background(PremierUi.Border))
                PremierResultMetric(pt(language, "RAKİP", "RIVAL"), "$rivalScore")
                Box(Modifier.width(1.dp).height(52.dp).background(PremierUi.Border))
                PremierResultMetric(pt(language, "ROUND", "ROUNDS"), "${if (amHost) room.hostRounds else room.guestRounds}-${if (amHost) room.guestRounds else room.hostRounds}")
            }
        }
        if (notice.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(notice, color = PremierUi.OceanDeep, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        DuelAction(onClick = onRematch, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp), color = Color(0xFF147548)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Replay, null, tint = Color.White)
                Spacer(Modifier.width(7.dp))
                Text(if (busy) pt(language, "BEKLENİYOR…", "WAITING…") else pt(language, "HEMEN RÖVANŞ", "INSTANT REMATCH"), color = Color.White, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(9.dp))
        OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, PremierUi.Border)) {
            Text(pt(language, "ANA MENÜ", "HOME"), color = PremierUi.Muted, fontWeight = FontWeight.Black)
        }
        if (room.finalV1StartAt != null) PremierFinalWords(room, meId, language, PremierUi.Ink)
        LastLetterResultDetails(room, words, meId, series, dark = false)
        ShareScoreButton(pt(language,"Son Harf","Last Letter"), "$myScore  –  $rivalScore",pt(language,"Beraberlik","Draw"))
        reviewWord?.let { Text(premierUpper(it,language));WordReviewButton(it,language) }
    }
    // The mascot flies in to celebrate a win (or to comfort after a loss), then perches above.
    WordSiegeMascotCompanion(
        anchors = listOf(Offset(.84f, .14f), Offset(.16f, .14f)),
        mascotSize = 84.dp,
                        ambientScenes = true,
        moveId = null,
        lastMoveMine = false,
        playerTurn = false,
        modifier = Modifier.matchParentSize().statusBarsPadding(),
        outcome = mascotOutcome,
        playerName = playerName,
        playerGender = playerGender,
        greet = false,
        stageY = .2f,
        celebrationScale = 1.9f,
    )
    }
}

@Composable
private fun PremierResultMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = PremierUi.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = PremierUi.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun PremierCenteredMessage(title: String, detail: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.CloudOff, null, tint = PremierUi.Ocean, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = PremierUi.Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Spacer(Modifier.height(5.dp))
        Text(detail, color = PremierUi.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Button(onClick = onAction, colors = ButtonDefaults.buttonColors(containerColor = PremierUi.Ocean)) { Text(action, fontWeight = FontWeight.Black) }
    }
}

private fun profileWinRate(profile: ProfileDto?): Int {
    if (profile == null) return 0
    val total = profile.wins + profile.losses
    return if (total <= 0) 0 else ((profile.wins.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 100)
}

internal fun premierRequiredToken(room: GameRoomDto, words: List<GameWordDto>): String {
    // Every round opens fresh (the server agrees): before its first word, any word may start it.
    if (room.roundWordCount == 0) return "★"
    val last = words.lastOrNull()?.let { it.normalizedWord.ifBlank { it.word } }?.trim().orEmpty()
    if (last.isBlank()) return "★"
    val count = if (room.gameMode == "expert") room.roundNo.coerceIn(1, 3) else 1
    return premierUpper(last.takeLast(count), room.language)
}

private fun premierBotChatReply(language: String, message: String): String {
    val lower = message.lowercase(premierLocale(language))
    // The bot reads the match: the score, its lead, the last word and the player's streak.
    val lead = PremierBotBrain.botScore - PremierBotBrain.myScore
    val lastWord = PremierBotBrain.lastWord
    fun pick(vararg options: Pair<String, String>): String {
        val (tr, en) = options[kotlin.random.Random.nextInt(options.size)]
        return pt(language, tr, en)
    }
    val tokens = lower.split(Regex("[^\\p{L}]+")).filter { it.isNotBlank() }.toSet()
    return when {
        lower.contains("hile") || lower.contains("cheat") ->
            pick(
                "Hile yok, sadece çok kelime okudum. 📖" to "No cheating, I've just read a lot of words. 📖",
                "Hile mi? Sadece sözlüğü ezberledim. 🤓" to "Cheating? I just memorised the dictionary. 🤓",
            )
        "merhaba" in tokens || "selam" in tokens || "hello" in tokens || "hi" in tokens || "hey" in tokens ->
            pick(
                "Selam! Güzel bir maç olsun. 🤖" to "Hi! Let's have a good match. 🤖",
                "Merhaba! Sözlüğümü ısıttım, hazırım. 📚" to "Hello! My dictionary is warmed up, I'm ready. 📚",
            )
        lower.contains("rövanş") || lower.contains("rematch") ->
            pick("Maç bitince rövanşa hazırım. 😏" to "I'll be ready for a rematch when this ends. 😏")
        lower.contains("tebrik") || lower.contains("bravo") || lower.contains("congrats") || lower.contains("güzel") || lower.contains("nice") ->
            pick(
                "Teşekkürler! Sen de iyi gidiyorsun." to "Thanks! You're doing well too.",
                "Sağ ol! Ama asıl hamlem daha gelmedi. 😉" to "Thanks! But my best move is yet to come. 😉",
            )
        lower.contains("zor") || lower.contains("hard") ->
            pick(
                "Hile yok, sadece çok kelime okudum. 📖" to "No cheating, I've just read a lot of words. 📖",
                "Zor harfleri severim… sen de sevmeye başla. 😈" to "I love tricky letters… you should too. 😈",
            )
        "bot" in tokens || "robot" in tokens || lower.contains("yapay") || "ai" in tokens ->
            pick(
                "Evet, yapay zekâyım. Ama kelimelere gönülden bağlıyım. 🤖💙" to "Yes, I'm an AI. But I truly love words. 🤖💙",
                "Yapay zekâyım ama kaybetmekten gerçekten nefret ederim. 😅" to "I'm an AI, but I truly hate losing. 😅",
            )
        lead >= 10 ->
            pick(
                "Skor tabelasına bir bak istersen… 😏" to "Maybe take a look at the scoreboard… 😏",
                "Bugün sözlük benden yana gibi. 📚" to "The dictionary seems to be on my side today. 📚",
                "Toparlanmak için hâlâ vaktin var, merak etme." to "You still have time to recover, don't worry.",
            )
        lead <= -10 ->
            pick(
                "Tamam, bugün çok iyisin. Ama pes etmem! 😤" to "Okay, you're really good today. But I won't give up! 😤",
                "Nasıl bu kadar hızlısın?! 😲" to "How are you this fast?! 😲",
                "Devrelerim ısınmaya başladı… 🔥" to "My circuits are heating up… 🔥",
            )
        PremierBotBrain.myStreak >= 3 ->
            pick("Serin çok iyi, ama onu bozacağım. 😈" to "Nice streak, but I'm going to break it. 😈")
        lastWord.isNotBlank() && PremierBotBrain.lastWordMine ->
            pick(
                "$lastWord mı? Hmm, iyi seçim. 🤔" to "$lastWord? Hmm, good pick. 🤔",
                "$lastWord… not ettim. 📝" to "$lastWord… noted. 📝",
            )
        lastWord.isNotBlank() ->
            pick(
                "$lastWord'den sonra ne yazacaksın bakalım? 😏" to "Let's see what you play after $lastWord. 😏",
                "Son harfi beğendin mi? Özenle seçtim. 😉" to "Like that last letter? I picked it carefully. 😉",
            )
        else -> pick(
            "Buradayım. Zinciri sürdür!" to "I'm here. Keep the chain going!",
            "Sıradaki kelimede bol şans." to "Good luck on the next word.",
            "Maç giderek kızışıyor. 🔥" to "This match is getting interesting. 🔥",
        )
    }
}

internal fun validationMessage(language: String, reason: String): String = when (reason) {
    "invalid_length" -> pt(language, "2–30 harf arasında bir kelime yaz.", "Use a word of 2–30 letters.")
    "invalid_characters" -> pt(language, "Geçersiz karakter var.", "Invalid characters.")
    "not_in_dictionary", "invalid_word" -> pt(language, "Sözlükte yok.", "Not in the dictionary.")
    "abbreviation_not_allowed" -> pt(language, "Kısaltmalar kullanılamaz.", "Abbreviations are not allowed.")
    "proper_noun_not_allowed" -> pt(language, "Özel adlar kullanılamaz.", "Proper nouns are not allowed.")
    "not_game_allowed" -> pt(language, "Oyunda geçerli değil.", "Not allowed in play.")
    "ends_with_soft_g" -> pt(language, "Ğ ile bitemez.", "Cannot end with Ğ.")
    "wrong_start_letter" -> pt(language, "Hedef harfle başlamalı.", "Must start with the target.")
    "word_already_used" -> pt(language, "Daha önce kullanıldı.", "Already used.")
    "turn_expired" -> pt(language, "Süren doldu.", "Your turn expired.")
    else -> pt(language, "Hamle kabul edilmedi.", "Move was not accepted.")
}

private fun premierError(language: String, raw: String): String = when {
    "player_already_in_game" in raw -> pt(language, "Aktif maçın bulundu.", "Your active match was found.")
    "not_your_turn" in raw -> pt(language, "Sıra rakibinde.", "It is your rival's turn.")
    "maintenance_mode" in raw -> pt(language, "Oyun kısa süreli bakımda.", "The game is under brief maintenance.")
    "matchmaking_disabled" in raw -> pt(language, "Eşleşme geçici olarak kapalı.", "Matchmaking is temporarily disabled.")
    "not_in_dictionary" in raw -> validationMessage(language, "not_in_dictionary")
    "wrong_start_letter" in raw -> validationMessage(language, "wrong_start_letter")
    "word_already_used" in raw -> validationMessage(language, "word_already_used")
    else -> pt(language, "Bağlantı yenileniyor. Tekrar deneyebilirsin.", "Connection refreshed. You can try again.")
}

/**
 * Round moments that used to pass silently: when either player reaches the 9th word a big
 * "SON 1 KELİME" warns that the round ends with the next word, and when a round ends its result
 * is announced before the next one starts.
 */
@Composable
private fun PremierRoundAnnouncements(
    language: String,
    roundNo: Int,
    myRoundWords: Int,
    rivalRoundWords: Int,
    myRounds: Int,
    rivalRounds: Int,
    rivalName: String,
    live: Boolean,
    onRoundEndShowing: (Boolean) -> Unit,
    modifier: Modifier,
) {
    var banner by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var bannerColor by remember { mutableStateOf(PremierBoard.Gold) }
    var roundOver by remember { mutableStateOf(false) }
    // A round ends when both players have played their 10 words: one word short of that is the last.
    val lastWord = live && myRoundWords + rivalRoundWords == PREMIER_ROUND_WORDS * 2 - 1
    LaunchedEffect(roundNo, lastWord) {
        if (!lastWord) return@LaunchedEffect
        bannerColor = PremierBoard.Gold
        banner = pt(language, "SON 1 KELİME!", "LAST WORD!") to
            pt(language, "Bir sonraki kelimeyle $roundNo. raund biter", "The next word ends round $roundNo")
        delay(2_600)
        banner = null
    }
    var seenMy by remember { mutableIntStateOf(myRounds) }
    var seenRival by remember { mutableIntStateOf(rivalRounds) }
    var seenRound by remember { mutableIntStateOf(roundNo) }
    LaunchedEffect(roundNo, myRounds, rivalRounds) {
        val ended = roundNo > seenRound || myRounds > seenMy || rivalRounds > seenRival
        val iWon = myRounds > seenMy
        val rivalWon = rivalRounds > seenRival
        val finishedRound = if (roundNo > seenRound) seenRound else roundNo
        seenMy = myRounds
        seenRival = rivalRounds
        seenRound = roundNo
        if (!ended) return@LaunchedEffect
        bannerColor = when {
            iWon -> PremierBoard.Mine
            rivalWon -> PremierBoard.Rival
            else -> PremierBoard.Gold
        }
        onRoundEndShowing(true)
        roundOver = true
        banner = pt(language, "$finishedRound. RAUND BİTTİ", "ROUND $finishedRound OVER") to when {
            iWon -> pt(language, "Raundu sen kazandın! ($myRounds-$rivalRounds)", "You won the round! ($myRounds-$rivalRounds)")
            rivalWon -> pt(language, "Raundu $rivalName kazandı ($myRounds-$rivalRounds)", "$rivalName won the round ($myRounds-$rivalRounds)")
            else -> pt(language, "Raund berabere", "Round drawn")
        }
        try {
            delay(PREMIER_ROUND_END_BANNER_MS)
        } finally {
            banner = null
            roundOver = false
            onRoundEndShowing(false)
        }
    }
    val shown = banner ?: return
    // The round result pops in over a dimmed arena so it cannot be missed.
    val pop = remember(shown) { Animatable(.6f) }
    LaunchedEffect(shown) { pop.animateTo(1f, spring(dampingRatio = .55f, stiffness = 380f)) }
    Box(
        modifier.then(if (roundOver) Modifier.background(Color.Black.copy(alpha = .55f)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = bannerColor,
            shadowElevation = 12.dp,
            modifier = Modifier.padding(horizontal = 28.dp).graphicsLayer {
                scaleX = pop.value; scaleY = pop.value
                rotationX = (1f - pop.value) * 40f
                cameraDistance = 14f * density
            },
        ) {
            Column(Modifier.duelStage(lerp(bannerColor, Color.Black, .46f), Color(0xFF0B2934), EventGold)
                .padding(horizontal = 24.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shown.first, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, textAlign = TextAlign.Center)
                shown.second?.let {
                    Text(it, color = Color.White.copy(alpha = .92f), fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private const val PREMIER_ROUND_WORDS = 10

/** Short light along the arena edges only. Animation frames invalidate drawing, not the keyboard. */
@Composable
private fun FinalEdgeLight(locked: Boolean, seconds: Int, modifier: Modifier) {
    val progress = remember { Animatable(0f) }
    val beat = if (!locked && seconds in 1..3) seconds else 0
    LaunchedEffect(locked, beat) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (beat > 0) 470 else 820, easing = LinearEasing))
    }
    val tint = when {
        locked -> Color(0xFF51D5AB)
        beat > 0 -> Color(0xFFFF845A)
        else -> Color(0xFFFFCE68)
    }
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val alpha = 4f * t * (1f - t)
        val radius = size.minDimension * (.21f + .12f * t)
        for (x in listOf(0f, size.width)) {
            val origin = Offset(x, size.height * (.46f - .22f * t))
            drawCircle(Brush.radialGradient(listOf(tint.copy(alpha=.31f*alpha), tint.copy(alpha=0f)),
                center=origin, radius=radius), radius, origin)
            val length = radius * (.3f + .6f*t)
            drawLine(tint.copy(alpha=.88f*alpha), Offset(x, origin.y-length),
                Offset(x, origin.y+length), 5.dp.toPx(), StrokeCap.Round)
        }
    }
}
