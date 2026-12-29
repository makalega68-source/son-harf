package com.sonharf.game.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable internal data class VillageSnapshot(
    val revision: Long, val roof: Int, val banner: Int, val night: Boolean, val house: Int, val seals: Long
) {
    val nextCost: Int? get() = when(house) { 0 -> 1; 1 -> 3; 2 -> 6; else -> null }
    val canUpgrade: Boolean get() = nextCost?.let { seals >= it } == true
}
internal suspend fun villageRequest(player: String, change: VillageSnapshot? = null, upgrade: Boolean = false): VillageSnapshot {
    if (upgrade) require(change?.canUpgrade == true)
    return SupabaseProvider.client.postgrest.rpc("tahti_village_v1",buildJsonObject {
        put("p_actor",player)
        change?.let {
            put("p_revision",it.revision)
            put("p_roof",it.roof)
            put("p_banner",it.banner)
            put("p_night",it.night)
            if(upgrade) put("p_house",it.house+1)
        }
    }).decodeCircuitRpc()
}
