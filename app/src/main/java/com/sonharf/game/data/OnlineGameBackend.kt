package com.sonharf.game.data

import com.sonharf.game.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.signInAnonymously
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.Realtime
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class ProfileDto(
    val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("avatar_visibility") val avatarVisibility: String = "visible",
    val gender: String? = null,
    @SerialName("allow_match_chat") val allowMatchChat: Boolean = true,
    @SerialName("presence_status") val presenceStatus: String = "offline",
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("chat_suspended_until") val chatSuspendedUntil: String? = null,
    @SerialName("is_vip") val isVip: Boolean = false,
    val diamonds: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val rating: Int = 1000,
    /** When the account was created; only brand-new accounts get Obi's welcome tour. */
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class GameRoomDto(
    val id: String,
    val code: String,
    @SerialName("host_id") val hostId: String,
    @SerialName("guest_id") val guestId: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val status: String,
    val language: String = "tr",
    @SerialName("host_score") val hostScore: Int = 0,
    @SerialName("guest_score") val guestScore: Int = 0,
    @SerialName("host_streak") val hostStreak: Int = 0,
    @SerialName("guest_streak") val guestStreak: Int = 0,
    @SerialName("valid_word_count") val validWordCount: Int = 0,
    @SerialName("action_seq") val actionSeq: Long = 0,
    @SerialName("final_moves_remaining") val finalMovesRemaining: Int = 0,
    @SerialName("last_event") val lastEvent: String? = null,
    @SerialName("last_event_player_id") val lastEventPlayerId: String? = null,
    @SerialName("current_player_id") val currentPlayerId: String? = null,
    @SerialName("winner_id") val winnerId: String? = null,
    @SerialName("turn_deadline") val turnDeadline: String? = null,
    @SerialName("round_no") val roundNo: Int = 1,
    @SerialName("round_word_count") val roundWordCount: Int = 0,
    @SerialName("host_rounds") val hostRounds: Int = 0,
    @SerialName("guest_rounds") val guestRounds: Int = 0,
    // Current-round standing: the round is decided by these, not by the match totals.
    @SerialName("host_round_score") val hostRoundScore: Int = 0,
    @SerialName("guest_round_score") val guestRoundScore: Int = 0,
    @SerialName("host_round_words") val hostRoundWords: Int = 0,
    @SerialName("guest_round_words") val guestRoundWords: Int = 0,
    @SerialName("rematch_of") val rematchOf: String? = null,
    @SerialName("host_rematch") val hostRematch: Boolean = false,
    @SerialName("guest_rematch") val guestRematch: Boolean = false,
    @SerialName("is_bot") val isBot: Boolean = false,
    @SerialName("bot_name") val botName: String? = null,
    @SerialName("bot_turn") val botTurn: Boolean = false,
    @SerialName("disconnected_player_id") val disconnectedPlayerId: String? = null,
    @SerialName("reconnect_deadline") val reconnectDeadline: String? = null,
    @SerialName("game_mode") val gameMode: String = "normal",
    @SerialName("winner_is_bot") val winnerIsBot: Boolean = false,
    @SerialName("final_v1_host_ready") val finalV1HostReady: Boolean = false,
    @SerialName("final_v1_guest_ready") val finalV1GuestReady: Boolean = false,
    @SerialName("final_v1_start_at") val finalV1StartAt: String? = null,
    @SerialName("final_v1_host_locked") val finalV1HostLocked: Boolean = false,
    @SerialName("final_v1_guest_locked") val finalV1GuestLocked: Boolean = false,
    @SerialName("final_v1_host_word") val finalV1HostWord: String? = null,
    @SerialName("final_v1_guest_word") val finalV1GuestWord: String? = null,
)

@Serializable
data class PremierFinalStateDto(
    val room: GameRoomDto,
    val prompt: String? = null,
    @SerialName("prep_ms") val prepMs: Long = 0,
    @SerialName("remaining_ms") val remainingMs: Long = 0,
)

@Serializable
data class PremierFinalSubmitDto(
    val room: GameRoomDto,
    val accepted: Boolean = false,
    val reason: String = "",
)

@Serializable
data class PremierReconnectClockDto(
    @SerialName("remaining_ms") val remainingMs: Long = 0,
    @SerialName("reconnect_deadline") val reconnectDeadline: String? = null,
)

@Serializable
data class GameWordDto(
    val id: Long,
    @SerialName("room_id") val roomId: String,
    @SerialName("player_id") val playerId: String? = null,
    val word: String,
    @SerialName("normalized_word") val normalizedWord: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("is_bot") val isBot: Boolean = false,
)

@Serializable
data class ChatMessageDto(
    val id: Long,
    @SerialName("room_id") val roomId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class TriviaQuestionDto(
    val id: Long,
    val language: String,
    val question: String,
    @SerialName("option_a") val optionA: String,
    @SerialName("option_b") val optionB: String,
    @SerialName("option_c") val optionC: String,
    @SerialName("option_d") val optionD: String,
)

@Serializable
data class TriviaRoundDto(
    val id: String,
    @SerialName("room_id") val roomId: String,
    val milestone: Int,
    @SerialName("bonus_points") val bonusPoints: Int,
    @SerialName("question_id") val questionId: Long,
    @SerialName("reveal_at") val revealAt: String,
    @SerialName("answer_deadline") val answerDeadline: String? = null,
    @SerialName("result_until") val resultUntil: String? = null,
    @SerialName("host_answer") val hostAnswer: Long? = null,
    @SerialName("guest_answer") val guestAnswer: Long? = null,
    @SerialName("bot_answer") val botAnswer: Long? = null,
    @SerialName("correct_answer") val correctAnswer: Long? = null,
)

@Serializable
data class TriviaAnswerDto(
    val id: String,
    @SerialName("round_id") val roundId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("answer_index") val answerIndex: Long,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class FriendshipDto(
    @SerialName("user_id") val userId: String,
    @SerialName("friend_id") val friendId: String,
    val status: String,
    @SerialName("requested_by") val requestedBy: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class GameInviteDto(
    val id: String,
    @SerialName("sender_id") val senderId: String,
    @SerialName("receiver_id") val receiverId: String,
    val status: String,
    @SerialName("room_id") val roomId: String? = null,
    val language: String = "tr",
    @SerialName("created_at") val createdAt: String,
)

@Serializable
private data class ProfileWrite(
    val id: String,
    @SerialName("display_name") val displayName: String,
)

@Serializable
private data class ChatWrite(
    @SerialName("room_id") val roomId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
)

@Serializable
private data class MatchmakingQueueDto(
    @SerialName("user_id") val userId: String,
    val status: String,
    @SerialName("room_id") val roomId: String? = null,
)

object SupabaseProvider {
    val configured: Boolean = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_KEY.isNotBlank()
    val client: SupabaseClient by lazy {
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
            defaultSerializer = RowTolerantSerializer()
            install(Auth) {
                // Must match the app's verification/recovery links (sonharf://auth); otherwise
                // handleDeeplinks silently ignores them and the player is left on the code screen.
                scheme = "sonharf"
                host = "auth"
            }
            install(Postgrest)
            install(Realtime)
        }
    }
}

class OnlineGameBackend(private val supabase: SupabaseClient = SupabaseProvider.client) {
    suspend fun ensurePlayer(displayName: String): ProfileDto {
        if (supabase.auth.currentUserOrNull() == null) supabase.auth.signInAnonymously()
        val id = requireNotNull(supabase.auth.currentUserOrNull()?.id)
        val profile = supabase.from("profiles")
            .upsert(ProfileWrite(id, displayName.trim().ifBlank { "Oyuncu" }.take(24))) { select() }
            .decodeSingle<ProfileDto>()
        runCatching { setPresence("online") }
        return profile
    }

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    suspend fun setPresence(status: String) {
        if (status != "offline" && !com.sonharf.game.AppPresenceState.foreground) return
        supabase.postgrest.rpc("set_presence", buildJsonObject { put("p_status", status) })
    }

    suspend fun startRandomMatchmaking(language: String) {
        supabase.postgrest.rpc("join_random_matchmaking", buildJsonObject { put("p_language", language) })
    }

    suspend fun pollRandomMatchmakingRoom(): GameRoomDto? {
        supabase.postgrest.rpc("poll_random_matchmaking")
        val me = currentUserId() ?: return null
        val queue = supabase.from("matchmaking_queue")
            .select { filter { eq("user_id", me) } }
            .decodeList<MatchmakingQueueDto>()
            .firstOrNull() ?: return null
        return queue.roomId?.let { getRoom(it) }
    }

    suspend fun cancelRandomMatchmaking() {
        supabase.postgrest.rpc("cancel_random_matchmaking")
    }

    suspend fun submitWord(roomId: String, word: String): GameRoomDto =
        supabase.postgrest.rpc(
            "submit_word_v3",
            buildJsonObject { put("p_room_id", roomId); put("p_word", word.trim()) },
        ).decodeSingle()

    suspend fun registerPremierFinal(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("register_sonharf_final_v1", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun getPremierFinal(roomId: String): PremierFinalStateDto =
        supabase.postgrest.rpc("get_sonharf_final_v1", buildJsonObject { put("p_room_id", roomId) }).decodeObjectRpc()

    suspend fun submitPremierFinal(roomId: String, word: String): PremierFinalSubmitDto =
        supabase.postgrest.rpc("submit_sonharf_final_v1", buildJsonObject {
            put("p_room_id", roomId); put("p_word", word.trim())
        }).decodeObjectRpc()

    suspend fun claimTurnTimeout(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("claim_turn_timeout", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun answerTrivia(roundId: String, answerIndex: Int): GameRoomDto =
        supabase.postgrest.rpc(
            "answer_trivia_v3",
            buildJsonObject { put("p_round_id", roundId); put("p_answer_index", answerIndex) },
        ).decodeSingle()

    suspend fun claimTriviaTimeout(roundId: String): GameRoomDto =
        supabase.postgrest.rpc(
            "claim_estimate_timeout_v1",
            buildJsonObject { put("p_round_id", roundId) },
        ).decodeSingle()

    suspend fun heartbeatRoom(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("heartbeat_room", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun getPremierReconnectClock(roomId: String): PremierReconnectClockDto =
        supabase.postgrest.rpc(
            "get_premier_reconnect_clock_v1",
            buildJsonObject { put("p_room_id", roomId) },
        ).decodeObjectRpc()

    suspend fun botTakeTurn(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("bot_take_turn", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun resumePremierBotMatch(roomId: String): GameRoomDto =
        supabase.postgrest.rpc(
            "resume_premier_bot_match_v1",
            buildJsonObject { put("p_room_id", roomId) },
        ).decodeSingle()

    /**
     * Starts the untouched opening turn's 15 seconds now (once per match). Matchmaking and the VS
     * screen used to eat the first turn, so it expired before the arena was even on screen.
     */
    suspend fun activatePremierOpeningTurn(roomId: String): GameRoomDto =
        supabase.postgrest.rpc(
            "activate_premier_opening_turn_v1",
            buildJsonObject { put("p_room_id", roomId) },
        ).decodeSingle()

    suspend fun botAnswerTrivia(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("bot_answer_trivia", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun forfeit(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("forfeit_room", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun requestRematch(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("request_rematch", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun restartBotMatch(roomId: String): GameRoomDto =
        supabase.postgrest.rpc("restart_bot_match", buildJsonObject { put("p_room_id", roomId) }).decodeSingle()

    suspend fun sendChat(roomId: String, text: String) {
        val id = requireNotNull(currentUserId())
        val body = text.trim().take(300)
        require(body.isNotEmpty())
        supabase.from("chat_messages").insert(ChatWrite(roomId, id, body))
    }

    suspend fun blockUser(userId: String) {
        supabase.postgrest.rpc("block_user", buildJsonObject { put("p_blocked_id", userId) })
    }

    suspend fun reportUser(userId: String, roomId: String, reason: String): Int =
        supabase.postgrest.rpc(
            "report_player",
            buildJsonObject { put("p_reported_id", userId); put("p_reason", reason); put("p_room_id", roomId) },
        ).decodeSingle()

    suspend fun setPhotoAccess(viewerId: String, allowed: Boolean) {
        supabase.postgrest.rpc(
            "set_photo_access",
            buildJsonObject { put("p_viewer_id", viewerId); put("p_allowed", allowed) },
        )
    }

    suspend fun sendFriendRequest(friendId: String) {
        supabase.postgrest.rpc("send_friend_request", buildJsonObject { put("p_friend_id", friendId) })
    }

    suspend fun respondFriendRequest(friendId: String, accept: Boolean) {
        supabase.postgrest.rpc(
            "respond_friend_request",
            buildJsonObject { put("p_friend_id", friendId); put("p_accept", accept) },
        )
    }

    suspend fun getFriendships(): List<FriendshipDto> =
        supabase.from("friendships").select().decodeList()

    suspend fun getProfile(id: String): ProfileDto =
        supabase.from("profiles").select { filter { eq("id", id) } }.decodeSingle<ProfileDto>()
            .also { com.sonharf.game.OwnProfile.remember(it) }

    suspend fun getProfilesParallel(ids: List<String>): List<ProfileDto> = coroutineScope {
        // One `id in (...)` query per 50 ids; bounded per-id batches only if that query fails.
        ids.filter { it.isNotBlank() }.distinct().chunked(50).flatMap { chunk ->
            com.sonharf.game.gameRequestResult {
                supabase.from("profiles").select { filter { isIn("id", chunk) } }.decodeList<ProfileDto>()
            }.getOrElse {
                chunk.chunked(6).flatMap { batch ->
                    batch.map { id -> async { com.sonharf.game.gameRequestResult { getProfile(id) }.getOrNull() } }.awaitAll().filterNotNull()
                }
            }
        }
    }

    suspend fun getFriends(): List<Pair<FriendshipDto, ProfileDto>> {
        val me = currentUserId() ?: return emptyList()
        val links = getFriendships().filter { it.status == "accepted" }
        val profiles = getProfilesParallel(links.map { if (it.userId == me) it.friendId else it.userId }).associateBy { it.id }
        return links.mapNotNull { link -> profiles[if (link.userId == me) link.friendId else link.userId]?.let { link to it } }
    }

    suspend fun getIncomingFriendRequests(): List<Pair<FriendshipDto, ProfileDto>> {
        val me = currentUserId() ?: return emptyList()
        val links = getFriendships().filter { it.status == "pending" && it.requestedBy != me }
        val profiles = getProfilesParallel(links.map { it.requestedBy }).associateBy { it.id }
        return links.mapNotNull { link -> profiles[link.requestedBy]?.let { link to it } }
    }

    suspend fun inviteFriend(friendId: String, language: String): GameInviteDto =
        supabase.postgrest.rpc(
            "invite_friend_to_game",
            buildJsonObject { put("p_friend_id", friendId); put("p_language", language) },
        ).decodeSingle()

    suspend fun getIncomingGameInvites(): List<GameInviteDto> {
        val me = currentUserId() ?: return emptyList()
        return supabase.from("game_invites")
            .select { filter { eq("receiver_id", me) } }
            .decodeList<GameInviteDto>()
            .filter { it.status == "pending" }
    }

    suspend fun getOutgoingGameInvites(inviteIds: Set<String>): List<GameInviteDto> {
        val me = currentUserId() ?: return emptyList()
        if (inviteIds.isEmpty()) return emptyList()
        return supabase.from("game_invites")
            .select { filter { eq("sender_id", me); isIn("id", inviteIds.toList()) } }
            .decodeList<GameInviteDto>()
    }

    suspend fun respondGameInvite(inviteId: String, accept: Boolean): GameRoomDto? {
        supabase.postgrest.rpc(
            "respond_game_invite",
            buildJsonObject { put("p_invite_id", inviteId); put("p_accept", accept) },
        )
        if (!accept) return null
        val invite = supabase.from("game_invites")
            .select { filter { eq("id", inviteId) } }
            .decodeSingle<GameInviteDto>()
        return invite.roomId?.let { getRoom(it) }
    }

    suspend fun getRoom(id: String): GameRoomDto =
        supabase.from("game_rooms").select { filter { eq("id", id) } }.decodeSingle()

    suspend fun getWords(id: String): List<GameWordDto> =
        supabase.from("game_words")
            .select { filter { eq("room_id", id) } }
            .decodeList<GameWordDto>()
            .sortedBy { it.id }

    suspend fun getChat(id: String): List<ChatMessageDto> =
        supabase.from("chat_messages")
            .select { filter { eq("room_id", id); gte("created_at", java.time.Instant.now().minusSeconds(15L * 86400).toString()) } }
            .decodeList<ChatMessageDto>()
            .sortedBy { it.id }

    suspend fun getActiveTriviaRound(id: String): TriviaRoundDto? =
        supabase.from("trivia_rounds")
            .select { filter { eq("room_id", id) } }
            .decodeList<TriviaRoundDto>()
            .maxByOrNull { it.revealAt }

    suspend fun getMyTriviaAnswer(roundId: String): TriviaAnswerDto? {
        val me = currentUserId() ?: return null
        return supabase.from("trivia_answers")
            .select {
                filter {
                    eq("round_id", roundId)
                    eq("player_id", me)
                }
            }
            .decodeList<TriviaAnswerDto>()
            .firstOrNull()
    }

    suspend fun finishTriviaResult(roundId: String): GameRoomDto =
        supabase.postgrest.rpc(
            "finish_bilbakalim_result_v1",
            buildJsonObject { put("p_round_id", roundId) },
        ).decodeSingle()

    suspend fun getTriviaQuestion(id: Long): TriviaQuestionDto =
        supabase.from("trivia_questions").select { filter { eq("id", id) } }.decodeSingle()

    // Each screen used to poll every 0.7 s (room, words) and 0.9 s (chat): about four requests a
    // second per player, which slows everyone down as players come online. Realtime now wakes the
    // loop on a real change; while it is connected only a slow safety read remains (the room keeps
    // its 4-second presence heartbeat), and if it drops the old interval takes over again.
    fun observeRoom(id: String, intervalMs: Long = 700): Flow<GameRoomDto> = channelFlow {
        val wake = LiveWake(this, listOf(LiveWatch("game_rooms", "id", id)))
        var previous: GameRoomDto? = null
        var lastHeartbeatAt = 0L
        while (currentCoroutineContext().isActive) {
            val now = System.nanoTime()
            val heartbeatDue = now - lastHeartbeatAt >= 4_000_000_000L
            val result = if (heartbeatDue) {
                lastHeartbeatAt = now
                com.sonharf.game.gameRequestResult { heartbeatRoom(id) }
            } else {
                com.sonharf.game.gameRequestResult { getRoom(id) }
            }
            if (result.isSuccess) {
                val next = result.getOrThrow()
                if (next != previous) {
                    send(next)
                    previous = next
                }
                wake.await(pollMs = intervalMs, safetyMs = 3_800)
            } else {
                delay(1200)
            }
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    fun observeWords(id: String, intervalMs: Long = 700): Flow<List<GameWordDto>> = channelFlow {
        val wake = LiveWake(this, listOf(LiveWatch("game_words", "room_id", id)))
        var previous = emptyList<GameWordDto>()
        while (currentCoroutineContext().isActive) {
            val result = com.sonharf.game.gameRequestResult { getWords(id) }
            if (result.isSuccess) {
                val next = result.getOrThrow()
                if (next != previous) {
                    send(next)
                    previous = next
                }
                wake.await(pollMs = intervalMs, safetyMs = 6_000)
            } else {
                delay(1200)
            }
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    fun observeChat(id: String, intervalMs: Long = 900): Flow<List<ChatMessageDto>> = channelFlow {
        val wake = LiveWake(this, listOf(LiveWatch("chat_messages", "room_id", id)))
        var previous = emptyList<ChatMessageDto>()
        while (currentCoroutineContext().isActive) {
            val result = com.sonharf.game.gameRequestResult { getChat(id) }
            if (result.isSuccess) {
                val next = result.getOrThrow()
                if (next != previous) {
                    send(next)
                    previous = next
                }
                wake.await(pollMs = intervalMs, safetyMs = 10_000)
            } else {
                delay(1400)
            }
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)
}
