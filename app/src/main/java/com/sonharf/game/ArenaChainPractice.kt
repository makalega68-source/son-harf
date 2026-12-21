package com.sonharf.game

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.SharedDictionaryService
import kotlinx.coroutines.delay

/** Local round. The word list is shared, the clock, record and played words stay on this device. */
internal object SoloChain {
    enum class Error { EXPIRED, SHAPE, START, REPEAT, ENDING, UNKNOWN }
    fun remaining(end: Long, now: Long) = ((end - now).coerceIn(0L, 60_000L) + 999).div(1000).toInt()
    fun check(word: String, words: List<String>, language: String, allowed: Set<String>, end: Long, now: Long): Error? =
        when {
            now >= end -> Error.EXPIRED
            !SharedDictionaryService.hasValidShape(word, language) -> Error.SHAPE
            words.lastOrNull()?.lastOrNull() != word.firstOrNull() -> Error.START
            word in words -> Error.REPEAT
            language == "tr" && word.endsWith("ğ") -> Error.ENDING
            word !in allowed -> Error.UNKNOWN
            else -> null
        }
}

@Composable
internal fun ArenaChainPractice(language: String, onExit: () -> Unit) {
    BackHandler(onBack = onExit)
    val context = LocalContext.current
    val records = remember { context.getSharedPreferences("solo_chain", 0) }
    var best by remember(language) { mutableIntStateOf(records.getInt(language, 0)) }
    var dict by remember(language) { mutableStateOf<Set<String>?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(language, retry) {
        dict = null
        dict = runCatching { SharedDictionaryService.preloadCanonical(context, language) }.getOrDefault(emptySet())
    }
    var end by remember { mutableLongStateOf(0L) }
    var left by remember { mutableIntStateOf(60) }
    var words by remember { mutableStateOf(emptyList<String>()) }
    var draft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    val score = (words.size - 1).coerceAtLeast(0)
    val playing = end > 0 && left > 0
    val last = HuntRules.upper(words.lastOrNull().orEmpty(), language)
    val required = last.takeLast(1)
    LaunchedEffect(end) {
        if (end <= 0) return@LaunchedEffect
        while (true) {
            left = SoloChain.remaining(end, SystemClock.elapsedRealtime())
            if (left <= 0) break
            delay(125)
        }
        SonHarfSoundFx.softNotify()
    }
    fun start() {
        val seeds = if (language == "tr") listOf("balık", "yatak", "bıçak", "bebek", "çiçek", "yürek")
            else listOf("music", "lilac", "basic", "magic", "comic")
        val more = if (language == "tr") listOf("elma", "kalem", "kitap", "deniz", "masal", "bahar")
            else listOf("water", "lemon", "stone", "sun", "word", "rain")
        val choices = if (end == 0L) seeds else more + seeds
        val first = choices.filter { it in dict.orEmpty() && it != words.firstOrNull() }.randomOrNull()
            ?: dict.orEmpty().firstOrNull { it.length in 3..6 && !it.endsWith("ğ") } ?: return
        words = listOf(first)
        draft = ""
        notice = ""
        left = 60
        end = SystemClock.elapsedRealtime() + 60_000
        SonHarfSoundFx.tap()
    }
    fun submit() {
        if (!playing || draft.isBlank()) return
        val word = SharedDictionaryService.normalize(draft, language)
        val problem = SoloChain.check(word, words, language, dict.orEmpty(), end, SystemClock.elapsedRealtime())
        if (problem != null) {
            notice = when (problem) {
                SoloChain.Error.START -> sh("“$required” ile başla.", "Start with $required.")
                SoloChain.Error.SHAPE -> sh("En az iki harf yaz.", "Use at least two letters.")
                SoloChain.Error.REPEAT -> sh("Bu kelime zincirde var.", "Already in the chain.")
                SoloChain.Error.ENDING -> sh("Ğ ile biten kelime kullanılamaz.", "Words cannot end in Ğ.")
                SoloChain.Error.UNKNOWN -> sh("Sözlükte yok. Tekrar dene.", "Not in the dictionary. Try again.")
                SoloChain.Error.EXPIRED -> { left = 0; "" }
            }
            SonHarfSoundFx.puzzleError()
            return
        }
        words = words + word
        val total = words.size - 1
        if (total > best) {
            best = total
            records.edit().putInt(language, best).apply()
        }
        draft = ""
        notice = ""
        if (total % 5 == 0) SonHarfSoundFx.streak() else SonHarfSoundFx.puzzleSuccess()
    }
    Column(Modifier.fillMaxSize().background(LobbyBrand.NavBar).statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onExit) { Icon(Icons.Rounded.ArrowBack, sh("Geri", "Back"), tint = Color.White) }
            Text(sh("Son Harf", "Last Letter"), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text(sh("Rekor  $best", "Best  $best"), color = LobbyBrand.Gold, fontWeight = FontWeight.Bold)
        }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = LobbyBrand.Band,
            border = BorderStroke(1.dp, LobbyBrand.Grid)) {
            Column(Modifier.padding(16.dp).arenaSweep(if (playing && score > 0) score else null, true),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!playing) {
                    Image(painterResource(R.drawable.arena_duel), null, Modifier.size(102.dp).duelEntrance())
                    Text(if (end > 0) sh("$score kelimelik zincir", "$score words chained") else sh("Serbest zincir", "Free chain"),
                        color = LobbyBrand.Gold, fontWeight = FontWeight.Black, fontSize = 24.sp)
                    Text(if (end > 0) words.takeLast(7).joinToString(" → ") { HuntRules.upper(it, language) }
                        else sh("60 saniyen var. Son harfle yeni kelime kur. Aynı kelimeyi iki kez kullanamazsın.",
                                "You have 60 seconds. Start with the last letter. No repeats."),
                        textAlign = TextAlign.Center, color = Color.White)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(sh("Zincir  $score", "Chain  $score"), Modifier.arenaScore(score), color = LobbyBrand.Gold, fontWeight = FontWeight.Bold)
                        Text("$left s", fontWeight = FontWeight.Black, color = if (left <= 10) Color(0xFFFF9686) else Color.White)
                    }
                    LinearProgressIndicator(progress = { left / 60f }, modifier = Modifier.fillMaxWidth(),
                        color = if (left <= 10) Color(0xFFFF9686) else LobbyBrand.Gold, trackColor = LobbyBrand.Grid)
                    Text(last, Modifier.arenaLand(last), fontSize = if (last.length > 11) 20.sp else 28.sp,
                        color = Color.White, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Text(sh("“$required” ile başla", "Start with $required"), color = LobbyBrand.Gold, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (playing) {
            Text(draft.ifEmpty { "·  ·  ·" }, fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(notice.ifEmpty { if (score > 0) sh("Zincire eklendi  +1", "Added  +1") else sh("Sıra sende", "Your turn") },
                color = if (notice.isBlank()) Color(0xFF88EDD1) else Color(0xFFFFB097), fontWeight = FontWeight.Bold)
            EmbeddedWordKeyboard(draft, language, enabled = true, submitEnabled = draft.length >= 2, maxLength = 30,
                onValueChange = { draft = it; notice = "" }, onSubmit = { submit() })
        } else {
            if (dict == null) CircularProgressIndicator(color = LobbyBrand.Gold)
            else if (dict.isNullOrEmpty()) TextButton(onClick = { retry++ }) { Text(sh("Sözlüğü yeniden yükle", "Reload dictionary"), color = Color.White) }
            else Button(onClick = { start() }, modifier = Modifier.fillMaxWidth().height(56.dp).sonHarfPressScale(),
                shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = LobbyBrand.Play)) {
                Text(if (end > 0L) sh("Bir tur daha", "Play again") else sh("Zinciri başlat", "Start chain"), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(sh("Antrenman · Sıralamayı etkilemez", "Practice · Unranked"), color = Color.White.copy(alpha = .8f))
        }
    }
}
