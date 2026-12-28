package com.sonharf.game

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.OnlineGameBackend
import com.sonharf.game.data.SupabaseProvider
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.temporal.ChronoUnit

private const val WEEKLY_ROW_LIMIT = 1000

@Serializable
internal data class WeeklyMatchRow(
    val id: String,
    @SerialName("first_player") val firstPlayer: String,
    @SerialName("second_player") val secondPlayer: String? = null,
    @SerialName("winner_id") val winnerId: String? = null,
    @SerialName("finished_at") val finishedAt: String? = null,
)

@Serializable
internal data class WeeklyPeriod(val matches: Int = 0, val wins: Int = 0) {
    val winRate: Int? get() = if (matches == 0) null else (wins * 100L / matches).toInt()
}
internal data class WeeklyModeReport(val current: WeeklyPeriod, val previous: WeeklyPeriod, val incomplete: Boolean)

/** Display-only report: timestamped, authenticated two-player results, not a reward or a ranking. */
internal fun weeklyModeReport(rows: List<WeeklyMatchRow>, user: String, now: Instant, capped: Boolean): WeeklyModeReport {
    val seven = now.minus(7, ChronoUnit.DAYS)
    val fourteen = now.minus(14, ChronoUnit.DAYS)
    var current = WeeklyPeriod()
    var previous = WeeklyPeriod()
    var incomplete = capped
    for (row in rows.distinctBy { it.id }) {
        if (row.secondPlayer == null || row.firstPlayer == row.secondPlayer ||
            (user != row.firstPlayer && user != row.secondPlayer)) continue
        val at = row.finishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (at == null) { incomplete = true; continue }
        if (at < fourteen || at > now) continue
        val won = if (row.winnerId == user) 1 else 0
        if (at >= seven) current = WeeklyPeriod(current.matches + 1, current.wins + won)
        else previous = WeeklyPeriod(previous.matches + 1, previous.wins + won)
    }
    return WeeklyModeReport(current, previous, incomplete)
}

@Serializable internal data class AtelierReportPeriod(val runs:Int=0,val words:Int=0,@SerialName("best_score") val bestScore:Int=0,@SerialName("avg_score") val averageScore:Int=0)
@Serializable internal data class AtelierDurationReport(val seconds:Int,val current:AtelierReportPeriod,val previous:AtelierReportPeriod)
@Serializable internal data class AtelierPersonalReport(val modes:List<AtelierDurationReport> = emptyList())

private suspend fun fetchAtelierPersonalReport(language:String):AtelierPersonalReport =
    SupabaseProvider.client.postgrest.rpc("atelier_personal_weekly_v1",buildJsonObject { put("p_language",language) }).decodeAs<AtelierPersonalReport>()

@Serializable internal data class ArenaReportMode(val format:String,val current:WeeklyPeriod,val previous:WeeklyPeriod)
@Serializable internal data class ArenaPersonalReport(val modes:List<ArenaReportMode> = emptyList())
private suspend fun fetchArenaPersonalReport(language:String):ArenaPersonalReport =
    SupabaseProvider.client.postgrest.rpc("tahti_personal_weekly_v1",buildJsonObject { put("p_language",language) }).decodeAs<ArenaPersonalReport>()

internal fun weeklyRateChange(report:WeeklyModeReport):Int? {
    if(report.incomplete)return null
    val current=report.current.winRate ?: return null
    val previous=report.previous.winRate ?: return null
    return current-previous
}

/** Only five small result columns; owner filters complement the existing participant RLS. */
private suspend fun fetchWeeklyRows(user: String, now: Instant, siege: Boolean): List<WeeklyMatchRow> {
    val first = if (siege) "player_one_id" else "host_id"
    val second = if (siege) "player_two_id" else "guest_id"
    val table = if (siege) "word_siege_games" else "game_rooms"
    return SupabaseProvider.client.from(table).select(
        Columns.raw("id,first_player:$first,second_player:$second,winner_id,finished_at")
    ) {
        filter {
            eq("status", "finished")
            if (!siege) eq("is_bot", false)
            gte("finished_at", now.minus(14, ChronoUnit.DAYS).toString())
            lte("finished_at", now.toString())
            or { eq(first, user); eq(second, user) }
        }
        order("finished_at", Order.DESCENDING)
        limit(WEEKLY_ROW_LIMIT.toLong())
    }.decodeList()
}

@Composable
internal fun WeeklyPerformanceSection(backend: OnlineGameBackend, user: String) {
    val english=SonHarfUiState.isEnglish
    val context=androidx.compose.ui.platform.LocalContext.current
    val journal=remember(context,user,english){LearningJournal(context,user,english)}
    var expanded by remember(user) { mutableStateOf(false) }
    var atelier by remember(user,english) { mutableStateOf<AtelierPersonalReport?>(null) }
    var arena by remember(user,english) { mutableStateOf<ArenaPersonalReport?>(null) }
    var duel by remember(user) { mutableStateOf<WeeklyModeReport?>(null) }
    var siege by remember(user) { mutableStateOf<WeeklyModeReport?>(null) }
    var failed by remember(user) { mutableStateOf(false) }
    var loading by remember(user) { mutableStateOf(false) }
    var retry by remember(user) { mutableIntStateOf(0) }
    LaunchedEffect(user, english, expanded, retry) {
        if (!expanded) return@LaunchedEffect
        if (backend.currentUserId() != user) return@LaunchedEffect
        loading = true
        failed = false
        try {
            val now = Instant.now()
            coroutineScope {
                val d = async { gameRequestResult { fetchWeeklyRows(user, now, false) } }
                val s = async { gameRequestResult { fetchWeeklyRows(user, now, true) } }
                val workshop=if(GameAvailability.wordWorkshop) async { gameRequestResult { fetchAtelierPersonalReport(if(english)"en" else "tr") } } else null
                val arenaRequest=async { gameRequestResult { fetchArenaPersonalReport(if(english)"en" else "tr") } }
                val a = d.await(); val b = s.await(); val w=workshop?.await(); val ar=arenaRequest.await()
                if (backend.currentUserId() != user) return@coroutineScope
                duel = a.getOrNull()?.let { weeklyModeReport(it, user, now, it.size >= WEEKLY_ROW_LIMIT) }
                siege = b.getOrNull()?.let { weeklyModeReport(it, user, now, it.size >= WEEKLY_ROW_LIMIT) }
                atelier=w?.getOrNull()
                arena=ar.getOrNull()
                failed = a.isFailure || b.isFailure || w?.isFailure==true || ar.isFailure
            }
        } finally { loading = false }
    }
    HorizontalDivider(color = LobbyPalette.Line)
    TextButton(onClick = { expanded = !expanded }) {
        Text(if (expanded) sh("HAFTALIK RAPORU GİZLE", "HIDE WEEKLY REPORT")
            else sh("HAFTALIK PERFORMANS", "WEEKLY PERFORMANCE"), color = LobbyPalette.Accent, fontWeight = FontWeight.Bold)
    }
    if (expanded) {
        Text(sh("Son 7 gün / önceki 7 gün · Gerçek rakip maçları", "Last 7 days / previous 7 days · Real-player matches"),
            color = LobbyPalette.Muted, fontSize = 11.sp)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = LobbyPalette.Accent)
        duel?.let { WeeklyModeLine(sh("Son Harf", "Last Letter"), it) }
        siege?.let { WeeklyModeLine(sh("Kelime Kuşatması", "Word Siege"), it) }
        atelier?.let { WorkshopReportLine(it) }
        arena?.let { ArenaReportLines(it) }
        if(GameAvailability.dailyPuzzles){
            val entries=journal.entries();val due=entries.count{it.due<=studyToday()}
            Text(sh("Kelime defteri · ${entries.size} kayıt · $due tekrar bekliyor","Word journal · ${entries.size} saved · $due due"),color=LobbyPalette.Ink,fontSize=12.sp)
            Text(sh("Öğrenme kayıtları bu cihazdan.","Learning records from this device."),color=LobbyPalette.Muted,fontSize=10.sp)
        }
        if (failed) TextButton(onClick = { retry++ }, enabled = !loading) {
            Text(sh("Rapor eksik · Tekrar dene", "Incomplete report · Retry"), color = LobbyPalette.ErrorText)
        }
    }
}

@Composable
internal fun WeeklyModeLine(title: String, report: WeeklyModeReport) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = LobbyPalette.Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (report.incomplete) {
            Text(sh("Kayıtlar eksik; aşağıdaki sayılar en az bu kadardır.", "Incomplete records; counts below are minimums."),
                color = LobbyPalette.Muted, fontSize = 11.sp)
        }
        weeklyRateChange(report)?.let { change ->
            val signed=if(change>0)"+$change" else change.toString()
            Text(sh("Galibiyet oranı değişimi: $signed yüzde puan","Win-rate change: $signed percentage points"),color=LobbyPalette.Muted,fontSize=11.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((label, period) in listOf(sh("Son 7 gün", "Last 7 days") to report.current,
                sh("Önceki 7 gün", "Previous 7 days") to report.previous)) {
                Column(Modifier.weight(1f)) {
                    Text(label, color = LobbyPalette.Muted, fontSize = 11.sp)
                    Text(sh("${period.matches} maç · ${period.wins} galibiyet",
                        "${period.matches} matches · ${period.wins} wins"), color = LobbyPalette.Ink, fontSize = 12.sp)
                    if (!report.incomplete) Text(period.winRate?.let { sh("%$it", "$it%") } ?: "—",
                        color = LobbyPalette.Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable internal fun WorkshopReportLine(report:AtelierPersonalReport) {
    Column(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Text(sh("Kelime Atölyesi · Resmî günlük yarış","Word Workshop · Official daily races"),color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
        Text(sh("Yalnızca aynı süreli ve seçili dildeki tamamlanmış yarışlar karşılaştırılır.","Only completed races of the same duration in the selected language are compared."),color=LobbyPalette.Muted,fontSize=10.sp)
        val modes=report.modes.filter{it.current.runs>0 || it.previous.runs>0}
        if(modes.isEmpty())Text(sh("Son 14 günde kayıtlı yarış yok.","No recorded races in the last 14 days."),color=LobbyPalette.Muted,fontSize=11.sp)
        modes.forEach { mode->
            Text(sh("${mode.seconds} saniye","${mode.seconds} seconds"),color=LobbyPalette.Accent,fontSize=12.sp,fontWeight=FontWeight.Bold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf(sh("Son 7 gün","Last 7 days") to mode.current,sh("Önceki 7 gün","Previous 7 days") to mode.previous).forEach { (label,period)->
                    Column(Modifier.weight(1f)) {
                        Text(label,color=LobbyPalette.Muted,fontSize=10.sp)
                        Text(sh("${period.runs} yarış · ${period.words} kelime","${period.runs} races · ${period.words} words"),color=LobbyPalette.Ink,fontSize=11.sp)
                        if(period.runs>0) {
                            Text(sh("Ort. ${period.averageScore} puan","Avg. ${period.averageScore} points"),color=LobbyPalette.Ink,fontSize=11.sp)
                            Text(sh("Rekor ${period.bestScore}","Best ${period.bestScore}"),color=LobbyPalette.Accent,fontSize=11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun ArenaReportLines(report:ArenaPersonalReport) {
    HorizontalDivider(color=LobbyPalette.Line)
    Text(sh("Taht Arenası · Seçili dil","Crown Arena · Selected language"),color=LobbyPalette.Ink,fontSize=13.sp,fontWeight=FontWeight.Bold)
    val played=report.modes.filter { it.current.matches>0 || it.previous.matches>0 }
    if(played.isEmpty()) Text(sh("Son 14 günde tamamlanmış arena maçı yok.","No completed arena matches in the last 14 days."),color=LobbyPalette.Muted,fontSize=11.sp)
    played.forEach { mode ->
        val title=when(mode.format) {
            "deathmatch" -> sh("Ölüm Kalım","Deathmatch")
            "mind" -> sh("Akıl Savaşı","Mind Battle")
            "castles" -> sh("Üç Kale","Three Castles")
            "throne" -> sh("Üçlü Seri","Three-game Series")
            "clubs" -> sh("Kulüp Savaşları","Club Wars")
            else -> null
        }
        if(title!=null) WeeklyModeLine(title,WeeklyModeReport(mode.current,mode.previous,false))
    }
    if(played.any { it.format=="clubs" }) Text(sh("Kulüp savaşlarında kişisel katılım sonuçları gösterilir; kulüp ligi puanı ayrı hesaplanır.","Club wars show personal match participation; club league points are calculated separately."),color=LobbyPalette.Muted,fontSize=10.sp)
}
