package com.sonharf.game.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class ClubDirectoryRowDto(
    @SerialName("club_id") val clubId: String,
    val name: String,
    val tag: String,
    val description: String = "",
    @SerialName("member_count") val memberCount: Int = 0,
    @SerialName("max_members") val maxMembers: Int = 30,
    @SerialName("weekly_points") val weeklyPoints: Long = 0,
    @SerialName("owner_name") val ownerName: String = "",
)

@Serializable
data class MyClubDto(
    @SerialName("club_id") val clubId: String,
    val name: String,
    val tag: String,
    val description: String = "",
    val role: String = "member",
    @SerialName("member_count") val memberCount: Int = 0,
    @SerialName("max_members") val maxMembers: Int = 30,
    @SerialName("weekly_points") val weeklyPoints: Long = 0,
    @SerialName("weekly_rank") val weeklyRank: Long = 0,
)

@Serializable
data class ClubMemberDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    val role: String = "member",
    val rating: Int = 1000,
    @SerialName("league_name") val leagueName: String = "BRONZ",
    @SerialName("weekly_points") val weeklyPoints: Long = 0,
    @SerialName("joined_at") val joinedAt: String,
)

@Serializable
data class ClubMessageDto(
    val id: String,
    @SerialName("club_id") val clubId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
private data class ClubMessageWrite(
    @SerialName("club_id") val clubId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
)

@Serializable
data class WeeklyTournamentDto(
    @SerialName("tournament_id") val tournamentId: String,
    val name: String,
    @SerialName("week_start") val weekStart: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    val joined: Boolean = false,
    @SerialName("my_points") val myPoints: Long = 0,
    @SerialName("my_wins") val myWins: Long = 0,
    @SerialName("my_losses") val myLosses: Long = 0,
    @SerialName("my_rank") val myRank: Long = 0,
    @SerialName("player_count") val playerCount: Long = 0,
)

@Serializable
data class WeeklyTournamentLeaderboardRowDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    val rating: Int = 1000,
    @SerialName("league_name") val leagueName: String = "BRONZ",
    val points: Long = 0,
    val wins: Long = 0,
    val losses: Long = 0,
    val rank: Long = 0,
)

@Serializable
data class ClubWeeklyMissionDto(
    val tier: Int,
    @SerialName("target_points") val targetPoints: Int,
    @SerialName("reward_coin") val rewardCoin: Int,
    @SerialName("min_contribution") val minContribution: Int,
    @SerialName("club_points") val clubPoints: Long = 0,
    @SerialName("my_points") val myPoints: Long = 0,
    val claimed: Boolean = false,
    val eligible: Boolean = false,
    @SerialName("week_start") val weekStart: String,
    @SerialName("week_end") val weekEnd: String,
)

@Serializable
data class ClubWeeklyMissionClaimDto(
    val success: Boolean = false,
    val tier: Int = 0,
    @SerialName("reward_coin") val rewardCoin: Int = 0,
    val balance: Int = 0,
)

@Serializable
data class ClubChallengeDto(
    @SerialName("challenge_id") val challengeId: String,
    @SerialName("challenger_club_id") val challengerClubId: String,
    @SerialName("challenger_name") val challengerName: String,
    @SerialName("challenger_tag") val challengerTag: String,
    @SerialName("challenged_club_id") val challengedClubId: String,
    @SerialName("challenged_name") val challengedName: String,
    @SerialName("challenged_tag") val challengedTag: String,
    val status: String,
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("challenger_points") val challengerPoints: Long = 0,
    @SerialName("challenged_points") val challengedPoints: Long = 0,
    @SerialName("can_respond") val canRespond: Boolean = false,
    @SerialName("can_create") val canCreate: Boolean = false,
)

@Serializable
data class ClubChallengeContributionDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("club_id") val clubId: String,
    @SerialName("club_tag") val clubTag: String,
    val points: Long = 0,
)

@Serializable
data class WeeklyTournamentHistoryDto(
    @SerialName("tournament_id") val tournamentId: String,
    val name: String,
    @SerialName("week_start") val weekStart: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    val points: Long = 0,
    val wins: Long = 0,
    val losses: Long = 0,
    val matches: Long = 0,
    @SerialName("final_rank") val finalRank: Long = 0,
    @SerialName("participant_count") val participantCount: Long = 0,
    @SerialName("reward_coins") val rewardCoins: Int = 0,
    @SerialName("reward_claimed") val rewardClaimed: Boolean = false,
    @SerialName("reward_eligible") val rewardEligible: Boolean = false,
)

@Serializable
data class TournamentRewardClaimDto(
    val success: Boolean = false,
    val rank: Int = 0,
    @SerialName("reward_coins") val rewardCoins: Int = 0,
    val balance: Int = 0,
)

suspend fun OnlineGameBackend.getClubDirectory(limit: Int = 30): List<ClubDirectoryRowDto> =
    SupabaseProvider.client.postgrest.rpc(
        "get_club_directory_v1",
        buildJsonObject { put("p_limit", limit.coerceIn(1, 100)) },
    ).decodeList()

suspend fun OnlineGameBackend.getMyClub(): MyClubDto? =
    SupabaseProvider.client.postgrest.rpc("get_my_club_v1").decodeList<MyClubDto>().firstOrNull()

suspend fun OnlineGameBackend.getClubMembers(clubId: String): List<ClubMemberDto> =
    SupabaseProvider.client.postgrest.rpc(
        "get_club_members_v1",
        buildJsonObject { put("p_club_id", clubId) },
    ).decodeList()

suspend fun OnlineGameBackend.createClub(name: String, tag: String, description: String): String =
    SupabaseProvider.client.postgrest.rpc(
        "create_club_v1",
        buildJsonObject {
            put("p_name", name.trim())
            put("p_tag", tag.trim())
            put("p_description", description.trim())
        },
    ).decodeAs()

suspend fun OnlineGameBackend.joinClub(clubId: String): String =
    SupabaseProvider.client.postgrest.rpc(
        "join_club_v1",
        buildJsonObject { put("p_club_id", clubId) },
    ).decodeAs()

suspend fun OnlineGameBackend.leaveClub() {
    SupabaseProvider.client.postgrest.rpc("leave_club_v1")
}

suspend fun OnlineGameBackend.transferClubOwner(userId: String) {
    SupabaseProvider.client.postgrest.rpc(
        "transfer_club_owner_v1",
        buildJsonObject { put("p_user_id", userId) },
    )
}

suspend fun OnlineGameBackend.manageClubMember(userId: String, action: String) {
    SupabaseProvider.client.postgrest.rpc("manage_my_club_member_v1", buildJsonObject {
        put("p_user_id",userId); put("p_action",action)
    })
}

suspend fun OnlineGameBackend.getClubMessages(clubId: String): List<ClubMessageDto> =
    SupabaseProvider.client.from("club_messages")
        .select {
            filter { eq("club_id", clubId) }
            order("created_at", Order.DESCENDING)
            order("id", Order.DESCENDING)
            limit(100L)
        }
        .decodeList<ClubMessageDto>().asReversed()

suspend fun OnlineGameBackend.sendClubMessage(clubId: String, text: String) {
    val me = currentUserId() ?: error("not_authenticated")
    val body = text.trim()
    require(body.isNotEmpty() && body.length <= 300)
    SupabaseProvider.client.from("club_messages")
        .insert(ClubMessageWrite(clubId, me, body))
}

suspend fun OnlineGameBackend.reportClubMember(userId: String) {
    val me = currentUserId() ?: error("not_authenticated")
    require(userId != me) { "cannot_report_self" }
    SupabaseProvider.client.postgrest.rpc(
        "report_player",
        buildJsonObject {
            put("p_reported_id", userId)
            put("p_reason", "club_chat_spam_or_abuse")
        },
    )
}

suspend fun OnlineGameBackend.blockClubMember(userId: String) {
    val me = currentUserId() ?: error("not_authenticated")
    require(userId != me) { "cannot_block_self" }
    SupabaseProvider.client.postgrest.rpc(
        "block_user",
        buildJsonObject { put("p_blocked_id", userId) },
    )
}

suspend fun OnlineGameBackend.getWeeklyTournament(): WeeklyTournamentDto =
    SupabaseProvider.client.postgrest.rpc("get_weekly_tournament_v1").decodeSingle()

suspend fun OnlineGameBackend.joinWeeklyTournament(): String =
    SupabaseProvider.client.postgrest.rpc("join_weekly_tournament_v1").decodeAs()

suspend fun OnlineGameBackend.getWeeklyTournamentLeaderboard(limit: Int = 50): List<WeeklyTournamentLeaderboardRowDto> =
    SupabaseProvider.client.postgrest.rpc(
        "get_weekly_tournament_leaderboard_v1",
        buildJsonObject { put("p_limit", limit.coerceIn(1, 100)) },
    ).decodeList()

suspend fun OnlineGameBackend.getClubWeeklyMissions(): List<ClubWeeklyMissionDto> =
    SupabaseProvider.client.postgrest.rpc("get_club_weekly_missions_v1").decodeList()

suspend fun OnlineGameBackend.claimClubWeeklyMission(tier: Int): ClubWeeklyMissionClaimDto =
    SupabaseProvider.client.postgrest.rpc(
        "claim_club_weekly_mission_v1",
        buildJsonObject { put("p_tier", tier.coerceIn(1, 3)) },
    ).decodeSingle()

suspend fun OnlineGameBackend.getMyClubChallenge(): ClubChallengeDto? =
    SupabaseProvider.client.postgrest.rpc("get_my_club_challenge_v1").decodeList<ClubChallengeDto>().firstOrNull()

suspend fun OnlineGameBackend.createClubChallenge(targetClubId: String): String =
    SupabaseProvider.client.postgrest.rpc(
        "create_club_challenge_v1",
        buildJsonObject { put("p_target_club_id", targetClubId) },
    ).decodeAs()

suspend fun OnlineGameBackend.respondClubChallenge(challengeId: String, accept: Boolean): String =
    SupabaseProvider.client.postgrest.rpc(
        "respond_club_challenge_v1",
        buildJsonObject {
            put("p_challenge_id", challengeId)
            put("p_accept", accept)
        },
    ).decodeAs()

suspend fun OnlineGameBackend.getClubChallengeContributions(challengeId: String): List<ClubChallengeContributionDto> =
    SupabaseProvider.client.postgrest.rpc(
        "get_club_challenge_contributions_v1",
        buildJsonObject { put("p_challenge_id", challengeId) },
    ).decodeList()

suspend fun OnlineGameBackend.getWeeklyTournamentHistory(limit: Int = 12): List<WeeklyTournamentHistoryDto> =
    SupabaseProvider.client.postgrest.rpc(
        "get_weekly_tournament_history_v1",
        buildJsonObject { put("p_limit", limit.coerceIn(1, 52)) },
    ).decodeList()

suspend fun OnlineGameBackend.claimPreviousWeeklyTournamentReward(): TournamentRewardClaimDto =
    SupabaseProvider.client.postgrest.rpc("claim_previous_weekly_tournament_reward_v1").decodeAs()

@Serializable
internal data class ConversationLine(
    val id:String,
    @SerialName("sender_id") val senderId:String,
    @SerialName("display_name") val displayName:String,
    val body:String,
    @SerialName("created_at") val createdAt:String,
)

internal suspend fun OnlineGameBackend.worldFeed():List<ConversationLine> =
    SupabaseProvider.client.postgrest.rpc("tahti_world_feed_v1").decodeList<ConversationLine>()

internal suspend fun OnlineGameBackend.sendWorld(body:String, request:String) {
    SupabaseProvider.client.postgrest.rpc("tahti_world_send_v1",buildJsonObject {
        put("p_body",body)
        put("p_request_id",request)
    })
}

internal suspend fun OnlineGameBackend.reportWorld(line:ConversationLine) {
    require(line.senderId!=currentUserId())
    SupabaseProvider.client.postgrest.rpc("report_player",buildJsonObject {
        put("p_reported_id",line.senderId)
        put("p_reason","world_chat_spam_or_abuse:"+line.id)
    })
}
