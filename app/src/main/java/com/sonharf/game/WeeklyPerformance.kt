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
    var expanded by remember(user) { mutableStateOf(false) }
    var duel by remember(user) { mutableStateOf<WeeklyModeReport?>(null) }
    var siege by remember(user) { mutableStateOf<WeeklyModeReport?>(null) }
    var failed by remember(user) { mutableStateOf(false) }
    var loading by remember(user) { mutableStateOf(false) }
    var retry by remember(user) { mutableIntStateOf(0) }
    LaunchedEffect(user, expanded, retry) {
        if (!expanded) return@LaunchedEffect
        if (backend.currentUserId() != user) return@LaunchedEffect
        loading = true
        failed = false
        try {
            val now = Instant.now()
            coroutineScope {
                val d = async { gameRequestResult { fetchWeeklyRows(user, now, false) } }
                val s = async { gameRequestResult { fetchWeeklyRows(user, now, true) } }
                val a = d.await(); val b = s.await()
                if (backend.currentUserId() != user) return@coroutineScope
                duel = a.getOrNull()?.let { weeklyModeReport(it, user, now, it.size >= WEEKLY_ROW_LIMIT) }
                siege = b.getOrNull()?.let { weeklyModeReport(it, user, now, it.size >= WEEKLY_ROW_LIMIT) }
                failed = a.isFailure || b.isFailure
            }
        } finally { loading = false }
    }
    HorizontalDivider(color = LobbyPalette.Line)
    TextButton(onClick = { expanded = !expanded }) {
        Text(if (expanded) sh("HAFTALIK RAPORU GİZLE", "HIDE WEEKLY REPORT")
            else sh("HAFTALIK PERFORMANS", "WEEKLY PERFORMANCE"), color = Hf.Green, fontWeight = FontWeight.Bold)
    }
    if (expanded) {
        Text(sh("Son 7 gün / önceki 7 gün · Gerçek rakip maçları", "Last 7 days / previous 7 days · Real-player matches"),
            color = LobbyPalette.Muted, fontSize = 11.sp)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Hf.Green)
        duel?.let { WeeklyModeLine(sh("Son Harf", "Last Letter"), it) }
        siege?.let { WeeklyModeLine(sh("Kelime Kuşatması", "Word Siege"), it) }
        if (failed) TextButton(onClick = { retry++ }, enabled = !loading) {
            Text(sh("Rapor eksik · Tekrar dene", "Incomplete report · Retry"), color = Hf.Red)
        }
    }
}

@Composable
private fun WeeklyModeLine(title: String, report: WeeklyModeReport) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = LobbyPalette.Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (report.incomplete) {
            Text(sh("Kayıtlar eksik; aşağıdaki sayılar en az bu kadardır.", "Incomplete records; counts below are minimums."),
                color = LobbyPalette.Muted, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((label, period) in listOf(sh("Son 7 gün", "Last 7 days") to report.current,
                sh("Önceki 7 gün", "Previous 7 days") to report.previous)) {
                Column(Modifier.weight(1f)) {
                    Text(label, color = LobbyPalette.Muted, fontSize = 11.sp)
                    Text(sh("${period.matches} maç · ${period.wins} galibiyet",
                        "${period.matches} matches · ${period.wins} wins"), color = LobbyPalette.Ink, fontSize = 12.sp)
                    if (!report.incomplete) Text(period.winRate?.let { sh("%$it", "$it%") } ?: "—",
                        color = Hf.Green, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
