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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal fun SeasonRewardDto.canCollect(premium:Boolean) =
    level>0 && amount>0 && rewardType=="son_coin" && unlocked && premiumAccess && !claimed &&
        (track=="free" || (track=="premium" && premium))

@Composable internal fun SeasonBenefits(backend:OnlineGameBackend, onClaimed:()->Unit) {
    val user=backend.currentUserId() ?: return
    var pass by remember(user) { mutableStateOf<StoreSeasonDto?>(null) }
    var expanded by remember(user) { mutableStateOf(false) }
    var busy by remember(user) { mutableStateOf(false) }
    var failed by remember(user) { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    suspend fun refresh() {
        try {
            val result=backend.getStoreSeason()
            if(backend.currentUserId()==user) pass=result
            failed=false
        } catch(ex:CancellationException) { throw ex }
        catch(_:Exception) { failed=true }
    }
    LaunchedEffect(user) { refresh() }
    val season=pass ?: return
    if(!season.active || season.seasonId.isBlank()) return
    val rewards=season.rewards.filter { it.rewardType=="son_coin" && it.track in setOf("free","premium") }
    if(rewards.isEmpty()) return
    Surface(color=LobbyPalette.Paper,shape=RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(sh("Sezon bileti · Seviye ","Season pass · Level ")+season.level,
                color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
            val ready=rewards.count { it.canCollect(season.premiumActive) }
            TextButton(onClick={expanded=!expanded}) {
                Text(if(expanded) sh("Kapat","Close") else sh("Ödüllerim · $ready hazır","My rewards · $ready ready"))
            }
            if(expanded) {
                val free=rewards.filter { it.track=="free" }.sumOf { it.amount.toLong() }
                val extra=rewards.filter { it.track=="premium" }.sumOf { it.amount.toLong() }
                Text(sh("Sezon toplamı · Ücretsiz $free, Premium ek $extra","Season total · Free $free, premium extra $extra")+" "+goldUnit(),
                    color=LobbyPalette.Ink,fontSize=12.sp)
                if(failed) Text(sh("İşlem doğrulanamadı. Durumu yenile.","Couldn't verify. Refresh your rewards."),color=LobbyPalette.Ink)
                TextButton(enabled=!busy,onClick={busy=true;scope.launch {try { refresh() } finally {busy=false}}}) {
                    Text(sh("Yenile","Refresh"))
                }
                for(step in rewards) {
                    val track=if(step.track=="free") sh("Ücretsiz","Free") else "Premium"
                    val label=when {
                        step.claimed -> sh("Alındı","Claimed")
                        step.canCollect(season.premiumActive) -> sh("Al","Claim")
                        else -> sh("Kilitli","Locked")
                    }
                    OutlinedButton(modifier=Modifier.fillMaxWidth(),enabled=!busy && !failed && step.canCollect(season.premiumActive),
                        onClick={
                            if(!busy) {
                                busy=true
                                scope.launch {
                                    try {
                                        val fresh=backend.getStoreSeason()
                                        if(backend.currentUserId()!=user) return@launch
                                        pass=fresh
                                        if(fresh.active && fresh.seasonId==season.seasonId && step in fresh.rewards && step.canCollect(fresh.premiumActive)) {
                                            check(backend.claimStoreSeasonReward(step).success)
                                            onClaimed()
                                            refresh()
                                        }
                                    } catch(ex:CancellationException) {throw ex}
                                    catch(_:Exception) {failed=true}
                                    finally {busy=false}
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
