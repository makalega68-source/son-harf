package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun MainRetentionScreen(
    backend: OnlineGameBackend,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onDailyChallenge: () -> Unit,
    onChoose: (PlayPath) -> Unit = { onPlay() },
    onGames: () -> Unit = onPlay,
    embedded: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<ProfileDto?>(OwnProfile.snapshot()) }
    var growth by remember { mutableStateOf<GrowthDashboardDto?>(null) }
    var meta by remember { mutableStateOf<MetaProgressV2Dto?>(null) }
    var missions by remember { mutableStateOf<List<UnifiedMissionDto>>(emptyList()) }
    var goals by remember { mutableStateOf<List<GoalRowDto>>(emptyList()) }
    var achievements by remember { mutableStateOf<List<AchievementProgressDto>>(emptyList()) }
    var mastery by remember { mutableStateOf<List<MasteryMilestoneDto>>(emptyList()) }
    var records by remember { mutableStateOf<PersonalRecordsDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busyKey by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    suspend fun reload() = coroutineScope {
        loading = true
        val id = backend.currentUserId()
        if (id==null || !SupabaseProvider.configured) {
            loading=false
            return@coroutineScope
        }
        val profileTask = async { id?.let { runCatching { backend.getProfile(it) }.getOrNull() } }
        val growthTask = async { runCatching { backend.getGrowthDashboard() }.getOrNull() }
        val metaTask = async { runCatching { backend.getMetaProgressV2() }.getOrNull() }
        val missionTask = async { runCatching { backend.getUnifiedMissions() }.getOrDefault(emptyList()) }
        val goalTask = async { runCatching { backend.getGoals() }.getOrDefault(emptyList()) }
        val achievementTask = async { runCatching { backend.getAchievements() }.getOrDefault(emptyList()) }
        val masteryTask = async { runCatching { backend.getMasteryPath() }.getOrDefault(emptyList()) }
        val recordTask = async { runCatching { backend.getPersonalRecords() }.getOrNull() }
        missions = missionTask.await()
        goals = if(missions.isEmpty()) goalTask.await() else emptyList()
        profile = profileTask.await()
        growth = growthTask.await()
        meta = metaTask.await()
        achievements = achievementTask.await()
        mastery = masteryTask.await()
        records = recordTask.await()
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    var expanded by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    val ordered=remember(missions) { orderedGoals(missions) }
    val visible=if(expanded) ordered else ordered.take(3)
    val puzzle=rememberPuzzleStep(backend.currentUserId()?:"guest")
    val context=androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(notice) {
        notice?.let { android.widget.Toast.makeText(context,it,android.widget.Toast.LENGTH_SHORT).show() }
        notice=null
    }
    val g = growth
    val m = meta
    val league = ratingLeagueProgress(profile?.rating ?: 1000)
    val xpProgress = g?.let {
        (it.levelProgress.toFloat() / it.levelTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
    } ?: 0f

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if(!embedded) item {
            MainScreenHeader(
                title = sh("Görevler ve İlerleme", "Missions & Progress"),
                subtitle = "",
                onBack = onBack,
            )
        }

        if (loading) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = LobbyPalette.Accent, trackColor = MainUi.BlueSoft) }
        }

        item {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                val label=when {
                    ordered.isNotEmpty() && ordered.all{it.claimed} -> sh("Görevler tamam","All done")
                    ordered.firstOrNull()?.ready()==true -> sh("Ödülün hazır","Reward ready")
                    else -> sh("Sıradaki hedefin","Up next")
                }
                Text(label,Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.Black,color=LobbyPalette.Ink)
                IconButton(onClick={scope.launch { reload() }},enabled=!loading && busyKey==null) {
                    Icon(Icons.Rounded.Refresh,sh("Yenile","Refresh"),tint=LobbyPalette.Accent)
                }
            }
        }
        if (missions.isEmpty() && goals.isEmpty() && !loading) {
            if(GameAvailability.dailyPuzzles) item {
                GoalStrip(null,null,puzzle) { onChoose(puzzle.path) }
            }
            item {
                Text(sh("Çevrim içi görevler yüklenemedi. Bağlandığında yenile.",
                    "Online goals are unavailable. Refresh when connected."),
                    color=LobbyPalette.Muted,fontSize=14.sp)
            }
        }
        items(visible, key = { it.missionId }) { mission ->
            val path=missionPath(mission,missions)
            MainUnifiedMissionCard(
                mission = mission,
                path = path,
                busy = busyKey != null || loading,
                onPlay = { if(path!=null) onChoose(path) else onGames() },
                onClaim = {
                    if (busyKey != null) return@MainUnifiedMissionCard
                    scope.launch {
                        busyKey = mission.missionId
                        runCatching { backend.claimUnifiedMission(mission.missionId).also { check(it.success) } }
                            .onSuccess {
                                notice = sh("+${it.rewardCoins} Altın alındı.", "+${it.rewardCoins} Gold claimed.")
                                SonHarfSoundFx.missionComplete()
                                reload()
                            }
                            .onFailure { notice = sh("Görev ödülü alınamadı.", "Mission reward could not be claimed.") }
                        busyKey = null
                    }
                },
            )
        }

        if(ordered.size>3) item {
            OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                Text(if(expanded) sh("Daha az göster","Show less")
                    else sh("Tüm günlük ve haftalık görevler (${ordered.size})","All daily and weekly goals (${ordered.size})"),
                    color=LobbyPalette.Accent,fontWeight=FontWeight.Bold)
            }
        }
        if (missions.isEmpty()) {
            items(goals, key = { it.id }) { goal ->
                MainLegacyGoalCard(
                    goal = goal,
                    busy = busyKey == goal.id,
                    onPlay = onGames,
                    onClaim = {
                        if (busyKey != null) return@MainLegacyGoalCard
                        scope.launch {
                            busyKey = goal.id
                            val reward = runCatching { backend.claimGoal(goal.id) }.getOrDefault(0)
                            notice = if (reward > 0) sh("+$reward Altın alındı.", "+$reward Gold claimed.")
                            else sh("Görev ödülü alınamadı.", "Mission reward could not be claimed.")
                            reload()
                            busyKey = null
                        }
                    },
                )
            }
        }

        item {
            OutlinedButton(onClick=onDailyChallenge,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                Text(sh("Etkinlik takvimi","Event calendar"),color=LobbyPalette.Ink)
            }
        }
        if(profile!=null || g!=null || achievements.isNotEmpty() || mastery.isNotEmpty() || records!=null) item {
            Surface(onClick={details=!details},modifier=Modifier.fillMaxWidth(),color=LobbyPalette.Soft,
                shape=RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(sh("Ligim, ödüllerim ve rekorlarım","League, rewards and records"),Modifier.weight(1f),
                        fontWeight=FontWeight.Bold,color=LobbyPalette.Ink)
                    Icon(if(details) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,null,tint=LobbyPalette.Accent)
                }
            }
        }
        if(details) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MainUi.BlueSoft,
                ) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = LobbyPalette.Paper) {
                                Icon(Icons.Rounded.Bolt, null, tint = LobbyPalette.Accent, modifier = Modifier.padding(9.dp).size(23.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${sh("SEVİYE", "LEVEL")} ${g?.level ?: 1}", color = MainUi.Text, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                Text("${g?.xp ?: 0} XP • ${m?.selectedTitle ?: g?.nextTitle.orEmpty()}", color = MainUi.Muted, fontSize = 9.sp)
                            }
                            Text("${m?.dailyPlayStreak ?: 0} 🔥", color = MainUi.Text, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        }
                        LinearProgressIndicator(
                            progress = { xpProgress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = LobbyPalette.Accent,
                            trackColor = LobbyPalette.Paper,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${g?.levelProgress ?: 0}/${g?.levelTarget ?: 500}", color = MainUi.Muted, fontSize = 9.sp)
                            Text(
                                sh("En iyi günlük seri: ${m?.bestDailyPlayStreak ?: 0}", "Best daily streak: ${m?.bestDailyPlayStreak ?: 0}"),
                                color = MainUi.Muted,
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MainMetricCard("${g?.currentWinStreak ?: 0}", sh("Galibiyet serisi", "Win streak"), Modifier.weight(1f))
                    MainMetricCard("${g?.bestStreak ?: 0}", sh("En uzun seri", "Best streak"), Modifier.weight(1f))
                    MainMetricCard("${m?.uniqueWords ?: g?.validWords ?: 0}", sh("Usta kelime", "Unique words"), Modifier.weight(1f))
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MainUi.Surface,
                    border = BorderStroke(1.dp, MainUi.Border),
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MainSectionTitle(sh("BUGÜN", "TODAY"))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(
                                onClick = {
                                    if (busyKey != null || g?.dailyClaimed != false) return@Button
                                    scope.launch {
                                        busyKey = "checkin"
                                        val reward = runCatching { backend.claimDailyCheckin() }.getOrDefault(0)
                                        notice = if (reward > 0) sh("+$reward Altın kazandın.", "You earned +$reward Gold.")
                                        else sh("Günlük ödül daha önce alındı.", "Daily reward was already claimed.")
                                        reload()
                                        busyKey = null
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = busyKey == null && g?.dailyClaimed == false,
                                colors = ButtonDefaults.buttonColors(containerColor = MainUi.Gold, contentColor = Color(0xFF3C2700)),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(if (g?.dailyClaimed == true) "✓ ${sh("ALINDI", "CLAIMED")}" else "🎁 +${g?.dailyReward ?: 5} ${goldUnit()}", fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                            OutlinedButton(
                                onClick = onDailyChallenge,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MainUi.Blue.copy(alpha = .38f)),
                            ) {
                                Text(sh("GÜNLÜK OYUNLAR", "DAILY GAMES"), color = LobbyPalette.Accent, fontWeight = FontWeight.Black, fontSize = 9.sp)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sh("3 düello tamamla", "Complete 3 duels"), color = MainUi.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("${(g?.matchesToday ?: 0).coerceAtMost(3)}/3", color = LobbyPalette.Accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                            LinearProgressIndicator(
                                progress = { ((g?.matchesToday ?: 0).coerceAtMost(3) / 3f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = LobbyPalette.SuccessText,
                                trackColor = MainUi.SurfaceSoft,
                            )
                            Button(
                                onClick = {
                                    if (busyKey != null) return@Button
                                    scope.launch {
                                        busyKey = "daily_challenge"
                                        val reward = runCatching { backend.claimDailyChallenge() }.getOrDefault(0)
                                        notice = if (reward > 0) sh("+$reward Altın kazandın.", "You earned +$reward Gold.")
                                        else sh("Görev henüz tamamlanmadı veya ödül alındı.", "Mission is incomplete or already claimed.")
                                        reload()
                                        busyKey = null
                                    }
                                },
                                enabled = busyKey == null && (g?.matchesToday ?: 0) >= 3 && g?.dailyChallengeClaimed != true,
                                modifier = Modifier.align(Alignment.End),
                                colors = ButtonDefaults.buttonColors(containerColor = MainUi.Green),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(if (g?.dailyChallengeClaimed == true) sh("ALINDI", "CLAIMED") else "+15 ${goldUnit()}", fontSize = 9.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay),
                    shape = RoundedCornerShape(20.dp),
                    color = MainUi.BlueSoft,
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(sh("YAKIN HEDEF", "NEARBY GOAL"), color = LobbyPalette.Accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text(
                            if (league.nextAt == null) sh("En üst ligdesin", "You are in the top league")
                            else sh("${league.nextLeagueName} için ${league.pointsToNext} puan", "${league.pointsToNext} points to ${league.nextLeagueName}"),
                            color = MainUi.Text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                        )
                        LinearProgressIndicator(
                            progress = { league.progress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = LobbyPalette.Accent,
                            trackColor = LobbyPalette.Paper,
                        )
                        Text(sh("Bir maç daha oynayarak hedefe yaklaş", "Play one more match to move closer"), color = MainUi.Muted, fontSize = 9.sp)
                    }
                }
            }

        item { MainSectionTitle(sh("KELİME USTALIĞI", "WORD MASTERY")) }

        if (mastery.isEmpty() && !loading) {
            item { Text(sh("Ustalık yolu ilk maçlarınla açılır.", "The mastery path unlocks with your first matches."), color = MainUi.Muted, fontSize = 10.sp) }
        }

        items(mastery.take(6), key = { it.id }) { milestone ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MainUi.Surface,
                border = BorderStroke(1.dp, if (milestone.unlocked) MainUi.Gold.copy(alpha = .45f) else MainUi.Border),
            ) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = if (milestone.unlocked) MainUi.Gold.copy(alpha = .12f) else MainUi.SurfaceSoft) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = if (milestone.unlocked) MainUi.Gold else MainUi.Muted, modifier = Modifier.padding(8.dp).size(19.dp))
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (SonHarfUiState.isEnglish) milestone.titleEn else milestone.titleTr, color = MainUi.Text, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text(if (SonHarfUiState.isEnglish) milestone.descriptionEn else milestone.descriptionTr, color = MainUi.Muted, fontSize = 9.sp)
                        }
                        Text("+${milestone.rewardCoins} ${goldUnit()}", color = MainUi.Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                    LinearProgressIndicator(
                        progress = { (milestone.progress.toFloat() / milestone.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = if (milestone.unlocked) MainUi.Gold else LobbyPalette.Accent,
                        trackColor = MainUi.SurfaceSoft,
                    )
                    if (milestone.unlocked && !milestone.claimed) {
                        TextButton(
                            onClick = {
                                if (busyKey != null) return@TextButton
                                scope.launch {
                                    busyKey = milestone.id
                                    val reward = runCatching { backend.claimMasteryReward(milestone.id) }.getOrDefault(0)
                                    notice = if (reward > 0) sh("+$reward Altın alındı.", "+$reward Gold claimed.") else sh("Ödül alınamadı.", "Reward could not be claimed.")
                                    reload()
                                    busyKey = null
                                }
                            },
                            modifier = Modifier.align(Alignment.End),
                        ) { Text(sh("ÖDÜLÜ AL", "CLAIM"), color = LobbyPalette.Accent, fontSize = 9.sp, fontWeight = FontWeight.Black) }
                    }
                }
            }
        }

        item {
            MainSectionTitle(sh("BAŞARIMLAR", "ACHIEVEMENTS"))
            Spacer(Modifier.height(8.dp))
            val unlocked = achievements.count { it.unlocked }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MainUi.Surface,
                border = BorderStroke(1.dp, MainUi.Border),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(sh("Açılan başarımlar", "Unlocked achievements"), color = MainUi.Text, fontWeight = FontWeight.Bold)
                        Text("$unlocked/${achievements.size}", color = LobbyPalette.Accent, fontWeight = FontWeight.Black)
                    }
                    achievements.take(5).forEach { achievement ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(achievement.icon, fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (SonHarfUiState.isEnglish) achievement.titleEn else achievement.titleTr,
                                color = if (achievement.unlocked) MainUi.Text else MainUi.Muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(if (achievement.unlocked) "✓" else "${achievement.currentValue}/${achievement.target}", color = if (achievement.unlocked) LobbyPalette.SuccessText else MainUi.Muted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }

        records?.let { r ->
            item {
                MainSectionTitle(sh("KİŞİSEL REKORLAR", "PERSONAL RECORDS"))
                Spacer(Modifier.height(8.dp))
                // The longest word gets its own full-width card: a long word never fits a third of a row.
                MainMetricCard(r.longestWord.ifBlank { "—" }.uppercase(), sh("En uzun kelime", "Longest word"), Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MainMetricCard(r.bestClassicScore.toString(), sh("En iyi skor", "Best score"), Modifier.weight(1f))
                    MainMetricCard(r.realPvpMatches.toString(), sh("Gerçek PvP", "Real PvP"), Modifier.weight(1f))
                }
            }
        }

        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun MainUnifiedMissionCard(
    mission: UnifiedMissionDto,
    path:PlayPath?,
    busy: Boolean,
    onPlay: () -> Unit,
    onClaim: () -> Unit,
) {
    val complete=mission.ready()
    val total=mission.target.coerceAtLeast(1)
    val progress=mission.progress.coerceIn(0,total)
    val action=when {
        complete -> sh("Ödülü al","Claim reward")
        path==PlayPath.ATELIER -> sh("Günlük yarış","Daily race")
        path==PlayPath.SIEGE -> sh("Kuşatma","Siege")
        else -> path?.title ?: sh("Oyunlar","Games")
    }
    Surface(shape=RoundedCornerShape(18.dp),color=LobbyPalette.Paper,
        border=BorderStroke(1.dp,if(complete && !mission.claimed)LobbyBrand.Gold else LobbyPalette.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(if(mission.scope=="weekly") sh("Bu hafta","This week") else sh("Bugün","Today"),
                    Modifier.weight(1f),color=LobbyPalette.Accent,fontSize=13.sp,fontWeight=FontWeight.Bold)
                if(mission.rewardCoins>0) Text("+${mission.rewardCoins} ${goldUnit()}",color=LobbyPalette.Ink,
                    fontWeight=FontWeight.Bold,fontSize=14.sp)
            }
            Text(mission.localizedTitle().replace(": "," · "),color=LobbyPalette.Ink,fontWeight=FontWeight.Black,
                fontSize=17.sp,lineHeight=22.sp)
            LinearProgressIndicator(progress={progress.toFloat()/total},modifier=Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color=LobbyPalette.Accent,trackColor=LobbyPalette.Line)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("$progress / $total",Modifier.weight(1f),color=LobbyPalette.Muted,fontSize=14.sp,fontWeight=FontWeight.Bold)
                if(mission.claimed) Text(sh("Alındı","Claimed"),color=LobbyPalette.SuccessText,fontWeight=FontWeight.Bold)
                else Button(onClick=if(complete)onClaim else onPlay,enabled=!complete || !busy,
                    modifier=Modifier.heightIn(min=48.dp).weight(2.8f,fill=false),shape=RoundedCornerShape(13.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=if(complete)LobbyBrand.Gold else Color(0xFF086559),
                        contentColor=if(complete)Color(0xFF402500) else Color.White)) {
                    Text(action,fontWeight=FontWeight.Bold,fontSize=15.sp)
                    Icon(if(complete)Icons.Rounded.CardGiftcard else Icons.Rounded.ChevronRight,null,Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun MainLegacyGoalCard(
    goal: GoalRowDto,
    busy: Boolean,
    onPlay: () -> Unit,
    onClaim: () -> Unit,
) {
    val complete = goal.progress >= goal.target
    Surface(shape = RoundedCornerShape(18.dp), color = MainUi.Surface, border = BorderStroke(1.dp, MainUi.Border)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (SonHarfUiState.isEnglish) goal.titleEn else goal.titleTr, color = MainUi.Text, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                Text("+${goal.rewardDiamonds} ${goldUnit()}", color = MainUi.Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            Text(if (SonHarfUiState.isEnglish) goal.descriptionEn else goal.descriptionTr, color = MainUi.Muted, fontSize = 9.sp)
            LinearProgressIndicator(
                progress = { (goal.progress.toFloat() / goal.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = if (complete) LobbyPalette.SuccessText else LobbyPalette.Accent,
                trackColor = MainUi.SurfaceSoft,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${goal.progress.coerceAtMost(goal.target)}/${goal.target}", color = MainUi.Muted, fontSize = 9.sp)
                when {
                    goal.claimed -> Text(sh("ALINDI", "CLAIMED"), color = LobbyPalette.SuccessText, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    complete -> TextButton(onClick = onClaim, enabled = !busy) { Text(if (busy) "…" else sh("ÖDÜLÜ AL", "CLAIM"), fontSize = 9.sp, fontWeight = FontWeight.Black) }
                    else -> TextButton(onClick = onPlay) { Text(sh("Oyunlar", "Games"), fontSize = 14.sp, fontWeight = FontWeight.Black) }
                }
            }
        }
    }
}
