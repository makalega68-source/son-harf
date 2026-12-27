package com.sonharf.game.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable internal data class ClubEmblem(
    @SerialName("club_id") val clubId: String,
    val symbol: String = "shield",
    val tone: String = "gold",
)

internal object ClubEmblemsBackend {
    suspend fun get(clubId: String): ClubEmblem =
        SupabaseProvider.client.postgrest.rpc("get_club_emblem_v1", buildJsonObject { put("p_club_id", clubId) }).decodeObjectRpc()
    suspend fun set(symbol: String, tone: String): ClubEmblem =
        SupabaseProvider.client.postgrest.rpc("set_my_club_emblem_v1", buildJsonObject {
            put("p_symbol", symbol); put("p_tone", tone)
        }).decodeObjectRpc()
}
