package com.sonharf.game

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import kotlinx.coroutines.*

private val HuntGold = Color(0xFFFFCD6D)
private val HuntGreen = Color(0xFF116C56)
private val HuntSlate = Color(0xFF40566B)
private val HuntInk = Color(0xFF142632)

internal fun huntMarkColor(mark: Char?) = when (mark) {
    'G' -> HuntGreen
    'Y' -> HuntGold
    'X' -> HuntSlate
    else -> Color.Transparent
}

private fun huntLegend(mark: Char?) = when (mark) {
    'G' -> sh("Doğru yer", "In place")
    'Y' -> sh("Başka yerde", "Elsewhere")
    'X' -> sh("Yok", "Absent")
    else -> ""
}

@Composable
fun DailyCipherScreen(onBack: () -> Unit) = HuntArena(practiceOnly = false, onBack = onBack)

@Composable
internal fun HuntArena(practiceOnly: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val lang = SonHarfUiState.language
    val backend = remember { if (!practiceOnly && SupabaseProvider.configured) OnlineGameBackend() else null }
    val scope = rememberCoroutineScope()
    var practice by remember { mutableStateOf(practiceOnly) }
    var daily by remember(lang) { mutableStateOf<DailyCipherStatusDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf(false) }
    var dailyGuess by remember { mutableStateOf("") }
    var freeGuess by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val prompts = remember(lang) { HuntRules.pool(lang).shuffled() }
    var index by remember { mutableIntStateOf(0) }
    val target = prompts[index % prompts.size]
    var local by remember(index, lang) { mutableStateOf(DailyCipherStatusDto("practice", lang)) }
    val dictionary by produceState<Set<String>?>(null, lang) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("dictionary/$lang.txt").bufferedReader().useLines { lines ->
                    lines.filter { it.length == 5 }.map { HuntRules.upper(it, lang) }.toHashSet()
                }
            }.getOrElse { prompts.toHashSet() }
        }
    }
    LaunchedEffect(retry, lang) {
        loading = true
        daily = if (backend == null) null else withTimeoutOrNull(8000L) {
            gameRequestResult { backend.getDailyCipherStatus(lang) }.getOrNull()
        }
        loading = false
        if (daily != null && backend != null) runCatching { backend.logEvent("daily_cipher_open", lang) }
    }
    val status = if (practice) local else daily
    val guess = if (practice) freeGuess else dailyGuess
    var lastReveal by remember { mutableStateOf<String?>(null) }

    fun changeMode(free: Boolean) {
        if (pending || free == practice) return
        practice = free
        note = ""
        lastReveal = null
        if (!free && daily == null && !loading) retry++
    }

    fun accepted(next: DailyCipherStatusDto) {
        if (practice) { local = next; freeGuess = "" } else { daily = next; dailyGuess = "" }
        lastReveal = next.guesses.lastOrNull()
        note = ""
        when {
            next.won -> SonHarfSoundFx.victory()
            next.finished -> SonHarfSoundFx.softNotify()
            else -> SonHarfSoundFx.puzzleSuccess()
        }
    }

    fun submit() {
        val s = status ?: return
        if (pending || s.finished || guess.length != 5) return
        if (s.guesses.any { HuntRules.upper(it, lang) == guess }) {
            note = sh("Bu kelimeyi denedin.", "Already tried.")
            SonHarfSoundFx.puzzleError()
            return
        }
        if (practice) {
            if (dictionary?.contains(guess) != true) {
                note = sh("Sözlükte yok. Başka bir kelime dene.", "Not in the dictionary. Try again.")
                SonHarfSoundFx.puzzleError()
                return
            }
            val done = guess == target || s.attempts + 1 >= s.maxAttempts
            accepted(s.copy(attempts = s.attempts + 1, guesses = s.guesses + guess,
                feedbacks = s.feedbacks + HuntRules.mark(target, guess), won = guess == target,
                answer = if (done) target else null, finished = done))
            return
        }
        val server = backend ?: return
        pending = true
        scope.launch {
            try {
                gameRequestResult { server.submitDailyCipherGuess(lang, guess) }
                    .onSuccess { accepted(it) }
                    .onFailure { failure ->
                        SonHarfSoundFx.puzzleError()
                        note = when {
                            "guess_already_used" in failure.message.orEmpty() -> sh("Bu kelimeyi denedin.", "Already tried.")
                            "invalid_five_letter_word" in failure.message.orEmpty() -> sh("Sözlükte yok.", "Not in the dictionary.")
                            else -> sh("Tahmin doğrulanamadı. Tekrar dene.", "Couldn’t verify. Retry.")
                        }
                        // A lost response must not spend another guess automatically.
                        gameRequestResult { server.getDailyCipherStatus(lang) }.onSuccess {
                            if (it.guesses.size > s.guesses.size || it.challengeDate != s.challengeDate) {
                                daily = it; dailyGuess = ""; note = ""
                            }
                        }
                    }
            } finally { pending = false }
        }
    }

    Column(Modifier.fillMaxSize().duelStage(LobbyBrand.Sky, LobbyBrand.NavBar, HuntGold, false)
        .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, sh("Geri", "Back"), tint = Color.White) }
            Image(painterResource(R.drawable.arena_hunt), null, Modifier.size(42.dp))
            Text(sh("Kelime Avı", "Word Hunt"), Modifier.weight(1f).padding(start = 9.dp),
                color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            status?.let { Text("${it.attempts} / ${it.maxAttempts}", color = HuntGold, fontWeight = FontWeight.Bold) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (if (practiceOnly) listOf(true) else listOf(false, true)).forEach { free ->
                val active = practice == free
                Surface(onClick = { changeMode(free) }, enabled = !pending, shape = RoundedCornerShape(14.dp),
                    color = if (active) HuntGold else LobbyBrand.Band, modifier = Modifier.weight(1f).heightIn(min = 45.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (free) sh("Serbest av", "Practice") else sh("Günün kelimesi", "Daily word"),
                            color = if (active) HuntInk else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
        if (status == null) {
            Spacer(Modifier.height(32.dp))
            if (loading) CircularProgressIndicator(color = HuntGold)
            else {
                Text(sh("Günün kelimesine bağlanılamadı.", "Could not load today’s word."), color = Color.White)
                TextButton(onClick = { retry++ }) { Text(sh("Yeniden dene", "Retry"), color = HuntGold) }
            }
            Button(onClick = { changeMode(true) }, colors = ButtonDefaults.buttonColors(containerColor = HuntGreen)) {
                Text(sh("Çevrimdışı oyna", "Play offline"), color = Color.White)
            }
            Text(sh("Serbest av günlük hakkını kullanmaz.", "Practice leaves your daily guesses intact."),
                fontSize = 13.sp, color = Color.White)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                "GYX".forEach { mark ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).background(huntMarkColor(mark), RoundedCornerShape(4.dp))
                            .border(1.dp, Color.White.copy(alpha = .44f), RoundedCornerShape(4.dp)))
                        Text(huntLegend(mark), Modifier.padding(start = 5.dp), fontSize = 12.sp, color = Color.White)
                    }
                }
            }
            val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 705
            val tile = if (compact) 39.dp else 48.dp
            repeat(status.maxAttempts.coerceIn(1, 10)) { row ->
                val played = status.guesses.getOrNull(row)
                val current = !status.finished && row == status.guesses.size
                val letters = if (current) guess else HuntRules.upper(played.orEmpty(), lang)
                val marks = status.feedbacks.getOrNull(row).orEmpty()
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(5) { col ->
                        val letter = letters.getOrNull(col)
                        val mark = marks.getOrNull(col)
                        val tint = when {
                            mark != null -> huntMarkColor(mark)
                            letter != null -> Color(0xFFFFF1D3)
                            current -> Color(0xFF295C70)
                            else -> Color(0xFF102E42)
                        }
                        val reveal = remember(played, mark) { Animatable(if (played != null && played == lastReveal) 0f else 1f) }
                        LaunchedEffect(reveal) {
                            if (reveal.value < 1f) reveal.animateTo(1f, tween(295, delayMillis = col * 65))
                        }
                        Box(Modifier.size(width = tile + 7.dp, height = tile).graphicsLayer {
                            rotationX = (1f - reveal.value) * 84f
                            cameraDistance = 14f * density
                        }.clip(RoundedCornerShape(10.dp)).duelRelief(tint, 10.dp)
                            .border(1.dp, if (current && col == letters.length) HuntGold else Color.Transparent, RoundedCornerShape(10.dp))
                            .semantics { stateDescription = huntLegend(mark) }, contentAlignment = Alignment.Center) {
                            Text(letter?.toString().orEmpty(), modifier = Modifier.padding(bottom = 3.dp),
                                color = if (mark == 'Y' || current) HuntInk else Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                        }
                    }
                }
            }
            if (status.finished) {
                Text(if (status.won) sh("Buldun!", "Solved!") else sh("Tur bitti", "Round over"), color = HuntGold,
                    fontSize = 21.sp, fontWeight = FontWeight.Black)
                status.answer?.let { Text(HuntRules.upper(it, lang), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black) }
                if (!practice && status.won && status.rewardCoins > 0) Text("+${status.rewardCoins} ${goldUnit()}", color = HuntGold)
                if (!practice) TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, cipherShareText(status))
                    context.startActivity(Intent.createChooser(intent, sh("Sonucu paylaş", "Share result")))
                }) {
                    Icon(Icons.Rounded.Share, null, tint = HuntGold)
                    Text(sh(" Sonucu paylaş", " Share result"), color = HuntGold)
                }
                DuelAction(onClick = {
                    if (local.finished) { index++; freeGuess = "" }
                    changeMode(true)
                    lastReveal = null
                }, color = HuntGreen, modifier = Modifier.fillMaxWidth().height(55.dp)) {
                    Text(if (practice) sh("Bir tur daha", "Play again") else sh("Serbest av", "Practice"),
                        color = Color.White, fontWeight = FontWeight.Black)
                }
            } else {
                Text(when {
                    pending -> sh("Kontrol ediliyor…", "Checking…")
                    note.isNotBlank() -> note
                    practice -> sh("Serbest av · Ödülsüz antrenman", "Practice · No rewards")
                    else -> sh("Beş harfli bir kelime yaz.", "Enter a five-letter word.")
                }, color = if (note.isEmpty()) Color.White else HuntGold, fontSize = 13.sp, textAlign = TextAlign.Center)
                EmbeddedWordKeyboard(value = guess, language = lang, enabled = !pending,
                    submitEnabled = !pending && guess.length == 5 && (!practice || dictionary != null),
                    maxLength = 5, onValueChange = {
                        note = ""
                        if (practice) freeGuess = it else dailyGuess = it
                    }, onSubmit = { submit() }, huntMarks = remember(status) { HuntRules.keyMarks(status.guesses, status.feedbacks, lang) })
            }
        }
    }
}

internal fun cipherShareText(status: DailyCipherStatusDto): String = buildString {
    append(if (status.language == "en") "Kelime Tahtı · Word Hunt " else "Kelime Tahtı · Kelime Avı ")
    append(status.challengeDate).append("  ")
    append(if (status.won) "${status.attempts}/${status.maxAttempts}" else "X/${status.maxAttempts}")
    status.feedbacks.forEach { feedback ->
        append("\n")
        feedback.forEach { mark -> append(when (mark) { 'G' -> "🟩"; 'Y' -> "🟨"; else -> "⬛" }) }
    }
}
