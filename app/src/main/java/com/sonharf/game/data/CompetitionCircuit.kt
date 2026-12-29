package com.sonharf.game.data

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.result.PostgrestResult
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable internal data class CircuitPlayer(
    val id: String, val name: String, val side: Int,
    val rematch: Boolean = false, val withdrawn: Boolean = false,
)
@Serializable internal data class CircuitCastle(val slot: Int, val owner: Int, val health: Int, val captures: Int = 0)
@Serializable internal data class CircuitWord(
    @SerialName("user_id") val userId: String, val word: String, val round: Int,
    @SerialName("phase_no") val phaseNo: Int = 0, val phase: String, val points: Int, val shared: Boolean = false,
)
@Serializable internal data class CircuitRound(val round: Int, val phase: String, val winner: Int, val score0: Int, val score1: Int)
@Serializable internal data class CircuitRoom(
    val id: String, val code: String, val format: String, val language: String,
    val status: String, val phase: String, @SerialName("round_no") val roundNo: Int = 1,
    @SerialName("phase_no") val phaseNo: Int = 0,
    @SerialName("server_time") val serverTime: String,
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("turn_deadline") val turnDeadline: String? = null,
    @SerialName("turn_user") val turnUser: String? = null,
    @SerialName("my_side") val mySide: Int, val capacity: Int = 2,
    val letters: String = "", val target: String = "a",
    val score0: Int = 0, val score1: Int = 0, val wins0: Int = 0, val wins1: Int = 0,
    val flags0: Int = 0, val flags1: Int = 0, val winner: Int? = null,
    @SerialName("last_word") val lastWord: String = "",
    @SerialName("last_action") val lastAction: String = "",
    @SerialName("event_seq") val eventSeq: Long = 0,
    @SerialName("rematch_id") val rematchId: String? = null,
    @SerialName("reward_reason") val rewardReason: String = "",
    @SerialName("host_name") val hostName: String = "",
    @SerialName("guest_name") val guestName: String = "",
    val players: List<CircuitPlayer> = emptyList(), val castles: List<CircuitCastle> = emptyList(),
    val words: List<CircuitWord> = emptyList(), val history: List<CircuitRound> = emptyList(),
    @SerialName("rival_count") val rivalCount: Int? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val streak: Int = 0, val accepted: Boolean? = null,
)
@Serializable internal data class CircuitRegion(val region: Int, val owner: String? = null, val name: String = "", val symbol: String = "shield", val tone: String = "gold")
@Serializable internal data class CircuitClubStanding(val id: String, val name: String, val trophies: Int, val symbol: String = "shield", val tone: String = "gold")
@Serializable internal data class CircuitWarMap(
    val week: String, @SerialName("resets_at") val resetsAt: String,
    val regions: List<CircuitRegion> = emptyList(), val standings: List<CircuitClubStanding> = emptyList(),
)

@Serializable internal data class ClubThroneStanding(
    @SerialName("club_id") val clubId: String, val name: String, val tag: String = "",
    val wins: Int = 0, val regions: Int = 0, val rank: Long = 0,
    val symbol: String = "shield", val tone: String = "gold",
)
@Serializable internal data class ClubThroneOwner(
    @SerialName("club_id") val clubId: String, val name: String, val tag: String = "",
    val wins: Int = 0, val regions: Int = 0, @SerialName("war_week") val warWeek: String = "",
    val symbol: String = "shield", val tone: String = "gold",
)
@Serializable internal data class ClubThroneHistory(
    @SerialName("war_week") val warWeek: String, @SerialName("club_id") val clubId: String? = null,
    @SerialName("club_name") val clubName: String = "", @SerialName("club_tag") val clubTag: String = "",
    val wins: Int = 0, val regions: Int = 0, val outcome: String = "",
    val symbol: String = "shield", val tone: String = "gold",
)
@Serializable internal data class ClubThroneState(
    val week: String, @SerialName("starts_week") val startsWeek: String,
    @SerialName("resets_at") val resetsAt: String, @SerialName("server_time") val serverTime: String,
    @SerialName("my_club_id") val myClubId: String? = null,
    val owner: ClubThroneOwner? = null, val state: String = "",
    val standings: List<ClubThroneStanding> = emptyList(), val history: List<ClubThroneHistory> = emptyList(),
)

@Serializable internal data class ClubSeasonChampion(
    @SerialName("season_start") val seasonStart: String, @SerialName("club_id") val clubId: String? = null,
    @SerialName("club_name") val clubName: String = "", @SerialName("club_tag") val clubTag: String = "",
    val wins: Int = 0, val regions: Int = 0, val outcome: String,
    val symbol: String = "shield", val tone: String = "gold",
)
@Serializable internal data class ClubKeepStatus(@SerialName("club_id") val clubId:String, val wins:Int)
@Serializable internal data class ClubSeasonState(
    @SerialName("season_start") val seasonStart: String,
    val week: Int, @SerialName("resets_at") val resetsAt: String,
    @SerialName("my_club_id") val myClubId: String? = null,
    val own: ClubThroneStanding? = null,
    val standings: List<ClubThroneStanding> = emptyList(),
    val history: List<ClubSeasonChampion> = emptyList(),
)

/** Arena RPCs return a JSON object (jsonb), not a table-row array. */
internal inline fun <reified T> PostgrestResult.decodeCircuitRpc(): T = decodeObjectRpc()

internal object CompetitionCircuit {
    suspend fun open(format: String, language: String, publicQueue: Boolean, region: Int): CircuitRoom =
        SupabaseProvider.client.postgrest.rpc("tahti_arena_open_v1", buildJsonObject {
            put("p_format", format); put("p_language", language); put("p_public", publicQueue); put("p_region", region)
        }).decodeCircuitRpc()
    suspend fun join(code: String): CircuitRoom = SupabaseProvider.client.postgrest.rpc(
        "tahti_arena_join_v1", buildJsonObject { put("p_code", code.trim()) },
    ).decodeCircuitRpc()
    suspend fun state(id: String): CircuitRoom = SupabaseProvider.client.postgrest.rpc(
        "tahti_arena_state_v1", buildJsonObject { put("p_room_id", id) },
    ).decodeCircuitRpc()
    suspend fun submit(room: CircuitRoom, word: String, request: String, target: Int, defense: Boolean): CircuitRoom =
        SupabaseProvider.client.postgrest.rpc("tahti_arena_submit_v1", buildJsonObject {
            put("p_room_id", room.id); put("p_word", word); put("p_request_id", request)
            put("p_phase_no", room.phaseNo); put("p_target", target); put("p_defense", defense)
        }).decodeCircuitRpc()
    suspend fun leave(id: String) { SupabaseProvider.client.postgrest.rpc(
        "tahti_arena_leave_v1", buildJsonObject { put("p_room_id", id) },
    ) }
    suspend fun rematch(id: String): CircuitRoom = SupabaseProvider.client.postgrest.rpc(
        "tahti_arena_rematch_v1", buildJsonObject { put("p_room_id", id) },
    ).decodeCircuitRpc()
    suspend fun clubThrone(): ClubThroneState = SupabaseProvider.client.postgrest.rpc("tahti_club_throne_v1").decodeCircuitRpc()
    suspend fun clubKeep(): ClubKeepStatus = SupabaseProvider.client.postgrest.rpc("tahti_club_keep_v1").decodeCircuitRpc()
    suspend fun clubSeason(): ClubSeasonState = SupabaseProvider.client.postgrest.rpc("tahti_club_season_v1").decodeCircuitRpc()
    suspend fun warMap(): CircuitWarMap = SupabaseProvider.client.postgrest.rpc("tahti_club_war_map_v1").decodeCircuitRpc()
}
