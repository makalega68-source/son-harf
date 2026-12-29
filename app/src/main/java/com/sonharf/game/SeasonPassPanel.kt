package com.sonharf.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable internal data class PassStep(
    val level: Int, val track: String, val amount: Int,
    @SerialName("reward_type") val type: String,
    @SerialName("reward_key") val key: String = "",
    val unlocked: Boolean = false, val claimed: Boolean = false,
    @SerialName("premium_access") val accessible: Boolean = false
) {
    fun available(premium: Boolean) = level > 0 && amount > 0 && type == "son_coin" &&
        unlocked && accessible && !claimed && (track == "free" || (track == "premium" && premium))
}

@Serializable internal data class PassSnapshot(
    val active: Boolean,
    @SerialName("season_id") val id: String? = null,
    @SerialName("starts_at") val start: String? = null,
    @SerialName("ends_at") val end: String? = null,
    @SerialName("duration_days") val days: Int? = null,
    val level: Int = 0,
    @SerialName("premium_active") val premium: Boolean = false,
    val rewards: List<PassStep> = emptyList()
)

private suspend fun fetchPass(): PassSnapshot =
    SupabaseProvider.client.postgrest.rpc("get_store_season_v1").decodeCircuitRpc()

@Composable internal fun SeasonPassPanel(onClaimed: () -> Unit) {
    var pass by remember { mutableStateOf<PassSnapshot?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun refresh() {
        try {
            pass = fetchPass()
            failed = false
        } catch (ex: CancellationException) { throw ex }
        catch (_: Exception) { failed = true }
    }
    LaunchedEffect(Unit) { refresh() }
    val season = pass ?: return
    if (!season.active || season.id == null || season.rewards.isEmpty()) return
    val rewards = season.rewards.filter { it.type == "son_coin" && it.track in setOf("free","premium") }
    if (rewards.isEmpty()) return
    Surface(color=LobbyPalette.Paper,shape=RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(sh("Sezon bileti · Seviye ","Season pass · Level ")+season.level,
                color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
            val ready = rewards.count { it.available(season.premium) }
            TextButton(onClick={ expanded=!expanded }) {
                Text(if(expanded) sh("Kapat","Close") else sh("Ödüllerim · $ready hazır","My rewards · $ready ready"))
            }
            if(expanded) {
                if(failed) Text(sh("İşlem doğrulanamadı. Ödül durumunu yenile.","Couldn't verify. Refresh your rewards."),color=LobbyPalette.Ink)
                TextButton(enabled=!busy,onClick={ busy=true; scope.launch { try { refresh() } finally { busy=false } } }) {
                    Text(sh("Yenile","Refresh"))
                }
                for(step in rewards) {
                    val track = if(step.track=="free") sh("Ücretsiz","Free") else "Premium"
                    val label = when {
                        step.claimed -> sh("Alındı","Claimed")
                        step.available(season.premium) -> sh("Al","Claim")
                        else -> sh("Kilitli","Locked")
                    }
                    OutlinedButton(modifier=Modifier.fillMaxWidth(), enabled=!busy && !failed && step.available(season.premium),
                        onClick={
                            if(!busy) {
                                busy=true
                                scope.launch {
                                    try {
                                        val fresh = fetchPass()
                                        pass = fresh
                                        if(fresh.active && fresh.id==season.id && step in fresh.rewards && step.available(fresh.premium)) {
                                            val result = SupabaseProvider.client.postgrest.rpc("claim_store_season_reward_v1",buildJsonObject {
                                                put("p_level",step.level)
                                                put("p_track",step.track)
                                                put("p_reward_type",step.type)
                                                put("p_reward_key",step.key)
                                            }).decodeCircuitRpc<JsonObject>()
                                            check(result["success"]?.jsonPrimitive?.booleanOrNull==true)
                                            onClaimed()
                                            refresh()
                                        }
                                    } catch(ex:CancellationException) { throw ex }
                                    catch(_:Exception) { failed=true }
                                    finally { busy=false }
                                }
                            }
                        }) {
                        Text("${step.level} · $track · ${step.amount} ${goldUnit()} · $label",fontSize=12.sp)
                    }
                }
            }
        }
    }
}
