package com.sonharf.game

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.CircuitPlayer
import com.sonharf.game.data.CircuitRoom
import com.sonharf.game.data.CircuitWord
import com.sonharf.game.data.SharedDictionaryService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

private const val AI_PLAYER = "workshop-local-player"
private const val AI_RIVAL = "workshop-computer"

private fun WorkshopAiLevel.label() = when (this) {
    WorkshopAiLevel.RELAXED -> sh("Rahat", "Relaxed")
    WorkshopAiLevel.BALANCED -> sh("Dengeli", "Balanced")
    WorkshopAiLevel.EXPERT -> sh("Usta", "Expert")
}

/** Local computer practice. Its results never enter live ranking or purchase systems. */
@Composable internal fun WorkshopAiScreen(onBack: () -> Unit, rackFactory: ((Set<String>, String) -> String)? = null) {
    val context = LocalContext.current
    val language = SharedDictionaryService.canonicalLanguage(SonHarfUiState.language)
    val scope = rememberCoroutineScope()
    val foreground = rememberAppForeground()
    var dictionary by remember(language) { mutableStateOf<Set<String>?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var loadingError by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf(WorkshopAiLevel.BALANCED) }
    var duel by remember { mutableStateOf<WorkshopAiDuel?>(null) }
    var view by remember { mutableStateOf<WorkshopAiView?>(null) }
    var starting by remember { mutableStateOf(false) }
    var startClock by remember { mutableLongStateOf(0L) }
    var startWall by remember { mutableLongStateOf(0L) }
    var wallNow by remember { mutableLongStateOf(0L) }
    var generation by remember { mutableIntStateOf(0) }
    var word by remember { mutableStateOf("") }
    var accepted by remember { mutableStateOf("") }
    var burst by remember { mutableLongStateOf(0L) }
    var notice by remember { mutableStateOf("") }
    val playerName = OwnProfile.snapshot()?.displayName.orEmpty().ifBlank { sh("Sen", "You") }

    LaunchedEffect(language, retry) {
        loadingError = false
        try { dictionary = SharedDictionaryService.preloadCanonical(context, language) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { loadingError = true }
    }
    fun start() {
        val words = dictionary ?: return
        if (starting) return
        starting = true; notice = ""
        val chosenLevel = level
        scope.launch {
            try {
                val next = withContext(Dispatchers.Default) {
                    val rack = rackFactory?.invoke(words, language)
                        ?: WorkshopRackQuality(words, language).next(WorkshopRackHistory.read(context, language, "ai"))
                        ?: error("workshop_rich_rack_unavailable")
                    WorkshopAiDuel(rack, language, words, chosenLevel,
                        botMayUse = { SharedDictionaryService.isBotAllowedWord(it, language) })
                }
                startClock = SystemClock.elapsedRealtime() + 3_000L
                startWall = System.currentTimeMillis() + 3_000L
                wallNow = startWall - 3_000L
                word = ""; accepted = ""; burst = 0; generation++
                if (rackFactory == null) WorkshopRackHistory.record(context, language, "ai", next.letters)
                view = next.view(); duel = next
                ArenaMetrics.record("ai_start", chosenLevel.name)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                notice = if (e.message == "workshop_rich_rack_unavailable")
                    sh("Yeterli doğrulanmış kelime içeren harf seti hazırlanamadı.", "Could not prepare a rack with enough verified words.")
                else sh("AI maçı hazırlanamadı. Yeniden deneyebilirsin.", "Could not prepare the AI match. Please retry.")
            }
            finally { starting = false }
        }
    }
    LaunchedEffect(duel, foreground) {
        val current = duel ?: return@LaunchedEffect
        if (!foreground) return@LaunchedEffect
        while (true) {
            val elapsed = SystemClock.elapsedRealtime() - startClock
            wallNow = startWall + elapsed
            val next = current.advance(elapsed)
            if (next.finished && view?.finished != true) ArenaMetrics.record("ai_finish",current.level.name)
            view = next
            if (next.finished) { notice = ""; word = ""; break }
            delay(1_000L - Math.floorMod(elapsed, 1_000L))
        }
    }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, sh("Atölyeye dön", "Back to workshop"), tint = CircuitHeading) }
            Column(Modifier.weight(1f)) {
                Text(sh("ATÖLYE · AI RAKİP", "WORKSHOP · AI RIVAL"), color = CircuitHeading,
                    fontWeight = FontWeight.Black, fontSize = 15.sp)
                val count = view?.rivalWordCount ?: 0
                Text(if (duel == null) sh("Bilgisayara karşı Akıl Savaşı", "Battle of Wits against the computer")
                    else if (view?.finished == false) sh("AI · ${duel?.level?.label()} · 60 saniye", "AI · ${duel?.level?.label()} · 60 seconds")
                    else sh("AI · ${duel?.level?.label()} · $count kelime buldu", "AI · ${duel?.level?.label()} · $count words found"),
                    color = CircuitMuted, fontSize = 11.sp)
            }
            Icon(Icons.Rounded.SmartToy, null, tint = com.sonharf.game.CircuitPlayer)
        }
        val current = duel
        val snapshot = view
        if (current == null || snapshot == null) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircuitStudio(emotion = "Excited", modifier = Modifier.fillMaxWidth().height(180.dp))
                Text(sh("YEDİ HARF. AYNI ŞANS.", "SEVEN LETTERS. THE SAME CHANCE."), color = CircuitHeading,
                    fontSize = 23.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text(sh("İkinize aynı 7 harf verilir. 60 saniyede en iyi kelimelerini bul. Ortak kelimeler 0; farklı kelimeler harf başına 10 puan.",
                    "Both sides receive the same 7 letters. Find your best words in 60 seconds. Shared words score 0; unique words score 10 per letter."),
                    color = CircuitMuted, textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 21.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkshopAiLevel.entries.forEach { choice ->
                        FilterChip(selected = level == choice, onClick = { level = choice }, enabled = !starting,
                            label = { Text(choice.label(), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CircuitGold,
                                selectedLabelColor = CircuitInk, labelColor = CircuitHeading))
                    }
                }
                Button(onClick = { start() }, enabled = dictionary != null && !starting,
                    modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CircuitGold, contentColor = CircuitInk)) {
                    if (starting || dictionary == null && !loadingError) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(sh("AI MAÇINI BAŞLAT", "START AI MATCH"), fontWeight = FontWeight.Black)
                }
                if (loadingError) TextButton(onClick = { retry++ }) { Text(sh("Sözlüğü yeniden yükle", "Reload dictionary"), color = com.sonharf.game.CircuitPlayer) }
                if (notice.isNotBlank()) Text(notice, color = CircuitOpponent)
                Text(sh("AI antrenmanı · Sıralamaya etki etmez", "AI practice · Does not affect ranking"), color = CircuitMuted, fontSize = 12.sp)
            }
        } else {
            val room = workshopAiRoom(current, snapshot, generation, startWall, wallNow, playerName)
            Box(Modifier.weight(1f)) {
                if (snapshot.finished) CircuitResult(room, AI_PLAYER, starting, notice,
                    onRematch = { start() }, onExit = onBack,
                    exitLabel = sh("Atölyeye dön", "Back to workshop"), rematchLabel = sh("AI İLE RÖVANŞ", "AI REMATCH"))
                else CircuitMatch(room, AI_PLAYER, wallNow, word, 1, false, !foreground, notice,
                    acceptedWord = accepted, burst = burst, onWord = { word = it; notice = "" },
                    onTarget = {}, onDefense = {}, onSubmit = {
                        val rejected = current.submit(word, SystemClock.elapsedRealtime() - startClock)
                        view = current.view()
                        if (rejected == null) {
                            accepted = word; word = ""; burst++; notice = ""
                            SonHarfSoundFx.pressStrike()
                        } else {
                            SonHarfSoundFx.puzzleError()
                            notice = when (rejected) {
                            WorkshopAiReject.NOT_STARTED -> sh("Ortak başlangıcı bekle.", "Wait for the shared start.")
                            WorkshopAiReject.ROUND_OVER -> ""
                            WorkshopAiReject.TOO_SHORT -> sh("En az 3 harfli kelime kur.", "Build a word of at least 3 letters.")
                            WorkshopAiReject.LETTERS -> sh("Yalnız raftaki harfleri verilen sayıda kullan.", "Use only the available rack letters and counts.")
                            WorkshopAiReject.DICTIONARY -> sh("Kelime oyun sözlüğünde bulunamadı.", "Word not found in the game dictionary.")
                            WorkshopAiReject.DUPLICATE -> sh("Bu kelimeyi zaten kullandın.", "You already used this word.")
                        }
                        }
                    })
            }
        }
    }
}

private fun workshopAiRoom(duel: WorkshopAiDuel, state: WorkshopAiView, generation: Int,
    starts: Long, now: Long, playerName: String): CircuitRoom {
    fun time(value: Long) = Instant.ofEpochMilli(value).toString()
    val shared = if (state.finished) state.mine.toSet().intersect(state.rival.toSet()) else emptySet()
    val words = state.mine.map { AI_PLAYER to it } + state.rival.map { AI_RIVAL to it }
    return CircuitRoom(id = "local-ai-$generation", code = "AI", format = "mind", language = duel.language,
        status = if (state.finished) "finished" else "playing", phase = "mind", phaseNo = 1,
        serverTime = time(now), startsAt = time(starts), endsAt = time(starts + duel.durationMillis),
        mySide = 0, letters = duel.letters, score0 = state.mineScore, score1 = state.rivalScore,
        winner = if (!state.finished) null else when {
            state.mineScore > state.rivalScore -> 0
            state.mineScore < state.rivalScore -> 1
            else -> -1
        }, players = listOf(CircuitPlayer(AI_PLAYER, playerName, 0), CircuitPlayer(AI_RIVAL, "AI · ${duel.level.label()}", 1)),
        rivalCount = state.rivalWordCount,
        eventSeq = (state.mine.size + state.rivalWordCount).toLong(),
        words = words.asReversed().map { (id, word) -> CircuitWord(id, word, 1, 1, "mind", word.length * 10, word in shared) })
}
