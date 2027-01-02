package com.sonharf.game

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.DailyCipherStatusDto
import com.sonharf.game.data.OnlineGameBackend
import com.sonharf.game.data.SupabaseProvider
import com.sonharf.game.data.getDailyCipherStatus
import com.sonharf.game.data.submitDailyCipherGuess
import kotlinx.coroutines.launch

private val CipherBg get() = LobbyPalette.Ground
private val CipherPanel get() = LobbyPalette.Paper
private val CipherPanel2 get() = SonHarfTheme.SurfaceSecondary
private val CipherCyan get() = LobbyPalette.Accent
private val CipherGold get() = if (SonHarfTheme.IsDark) Color(0xFFF2C14E) else Color(0xFF89600D)
private val CipherGreen get() = if (SonHarfTheme.IsDark) Color(0xFF85D6A1) else Color(0xFF246B3B)
private val CipherText get() = LobbyPalette.Ink
private val CipherMuted get() = LobbyPalette.Muted
// Fixed semantic clue surfaces have their own foreground, independent of the current menu theme.
private val CipherExactTile = Color(0xFF246B3B)
private val CipherMisplacedTile = Color(0xFFF2C14E)
private fun cipherTileInk(color:Color):Color = when(color) {
    CipherExactTile -> Color.White
    CipherMisplacedTile -> Color(0xFF382608)
    else -> CipherText
}

@Composable
fun DailyCipherScreen(onBack: () -> Unit) {
    val backend = remember { if (SupabaseProvider.configured) OnlineGameBackend() else null }
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<DailyCipherStatusDto?>(null) }
    var guess by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    suspend fun reload() {
        notice = ""
        val b = backend
        if (b == null) {
            notice = sh("Kelime Avı çevrimiçi bağlantı gerektirir.", "Word Hunt requires an online connection.")
            return
        }
        status = runCatching { b.getDailyCipherStatus(SonHarfUiState.language) }
            .onFailure { notice = sh("Kelime Avı yüklenemedi.", "Word Hunt could not be loaded.") }
            .getOrNull()
    }

    LaunchedEffect(Unit) {
        reload()
        runCatching { backend?.logEvent("daily_cipher_open", SonHarfUiState.language) }
    }

    fun submit() {
        val b = backend ?: return
        val clean = guess.trim()
        if (clean.length != 5 || busy) {
            notice = sh("5 harfli bir kelime yaz.", "Enter a five-letter word.")
            return
        }
        busy = true
        notice = ""
        scope.launch {
            runCatching { b.submitDailyCipherGuess(SonHarfUiState.language, clean) }
                .onSuccess {
                    status = it
                    guess = ""
                    when {
                        it.won -> SonHarfSoundFx.victory()
                        it.finished -> SonHarfSoundFx.softNotify()
                        else -> SonHarfSoundFx.cipherReveal()
                    }
                    notice = when {
                        it.won -> sh("Şifre çözüldü! +${it.rewardCoins} Altın", "Cipher solved! +${it.rewardCoins} Gold")
                        it.finished -> sh("Bugünkü hakların tamamlandı.", "Today's attempts are complete.")
                        else -> sh("İpucunu kullan ve tekrar dene.", "Use the clue and try again.")
                    }
                }
                .onFailure { error ->
                    SonHarfSoundFx.warning()
                    notice = when {
                        "guess_already_used" in error.message.orEmpty() -> sh("Bu kelimeyi zaten denedin.", "You already tried that word.")
                        "invalid_five_letter_word" in error.message.orEmpty() -> sh("Geçerli 5 harf gir.", "Enter five valid letters.")
                        else -> sh("Tahmin gönderilemedi.", "Guess could not be submitted.")
                    }
                }
            busy = false
        }
    }

    DailyCipherContent(status=status,guess=guess,busy=busy,notice=notice,onBack=onBack,
        onGuess={ guess=it.filter(Char::isLetter).take(5).uppercase(java.util.Locale.forLanguageTag(SonHarfUiState.language)) },
        onSubmit={ submit() },onRetry={ scope.launch { reload() } })
}

/** Rendered by both the live screen and a local debug-only QA fixture. */
@Composable
internal fun DailyCipherContent(
    status:DailyCipherStatusDto?, guess:String, busy:Boolean, notice:String,
    onBack:()->Unit, onGuess:(String)->Unit, onSubmit:()->Unit, onRetry:()->Unit,
    keyDecoration:(String)->Modifier={Modifier},
) {
    val context=LocalContext.current
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CipherPanel2,CipherBg,CipherBg)))) {
        HallArt(PlayPath.HUNT.art, Modifier.matchParentSize(), CipherBg, centreAlpha=.86f, edgeAlpha=.62f)
        Column(Modifier.fillMaxSize().padding(horizontal=14.dp,vertical=8.dp),
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF152122))) {
            HallArt(PlayPath.HUNT.art,Modifier.matchParentSize(),centreAlpha=.25f)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xF2071B23),Color(0x88071B23),Color.Transparent))))
            Row(Modifier.fillMaxWidth().heightIn(min=62.dp).padding(end=12.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=onBack) { Icon(Icons.Rounded.ArrowBack,sh("Geri","Back"),tint=Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(sh("KELİME AVI","WORD HUNT"),color=Color(0xFFFFE3A4),fontSize=20.sp,fontWeight=FontWeight.Black)
                    Text(sh("Günün 5 harfli kelimesi","Today's five-letter word"),color=Color.White,fontSize=10.sp)
                }
                Text("1×", Modifier.background(Color(0xC0102025),RoundedCornerShape(8.dp)).padding(6.dp),
                    color=Color(0xFFFFDC97),fontWeight=FontWeight.Black)
            }
            }
            CipherHowToCard(compact=true)
            val s=status
            if(s==null) {
                Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                    if(notice.isBlank()) CircularProgressIndicator(color=CipherCyan)
                    else Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(notice,color=CipherText,textAlign=TextAlign.Center)
                        OutlinedButton(onClick=onRetry) { Text(sh("Tekrar dene","Retry")) }
                    }
                }
            } else if(s.finished) {
                // A finished game can scroll; the complete grid and share action remain accessible.
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    repeat(6){ row -> CipherGuessRow(s.guesses.getOrNull(row).orEmpty(),s.feedbacks.getOrNull(row).orEmpty(),38.dp) }
                    Card(colors=CardDefaults.cardColors(containerColor=CipherPanel),shape=RoundedCornerShape(18.dp),
                        border=BorderStroke(1.dp,if(s.won) CipherGreen else CipherGold)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            Text(if(s.won) sh("ŞİFRE ÇÖZÜLDÜ","CIPHER SOLVED") else sh("BUGÜNLÜK TAMAMLANDI","DONE FOR TODAY"),
                                color=if(s.won) CipherGreen else CipherGold,fontWeight=FontWeight.Black)
                            Text(s.answer.orEmpty(),color=CipherText,fontSize=24.sp,fontWeight=FontWeight.Black)
                            if(s.won) Text("+${s.rewardCoins} ${goldUnit().uppercase()}",color=CipherGold,fontWeight=FontWeight.Black)
                            OutlinedButton(onClick={
                                val intent=Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,cipherShareText(s)) }
                                context.startActivity(Intent.createChooser(intent,sh("Sonucu paylaş","Share result")))
                            },border=BorderStroke(1.dp,CipherCyan)) {
                                Icon(Icons.Rounded.Share,null);Spacer(Modifier.width(6.dp))
                                Text(sh("SONUCU PAYLAŞ","SHARE RESULT"),fontWeight=FontWeight.Bold)
                            }
                        }
                    }
                    if(notice.isNotBlank()) Text(notice,Modifier.fillMaxWidth(),color=CipherGold,textAlign=TextAlign.Center,fontSize=12.sp)
                }
            } else {
                // Measure the non-weighted keyboard and input first. On compact phones the
                // six rows shrink together; only the guess history can scroll if necessary.
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val gap=4.dp
                    val rowHeight=((maxHeight-gap*5)/6).coerceIn(25.dp,38.dp)
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(gap)) {
                        repeat(6){ row -> CipherGuessRow(s.guesses.getOrNull(row).orEmpty(),s.feedbacks.getOrNull(row).orEmpty(),rowHeight) }
                    }
                }
                if(notice.isNotBlank()) Text(notice,Modifier.fillMaxWidth(),color=CipherGold,textAlign=TextAlign.Center,fontSize=12.sp,maxLines=2)
                Surface(Modifier.fillMaxWidth().heightIn(min=44.dp),shape=RoundedCornerShape(12.dp),color=CipherPanel,
                    border=BorderStroke(1.dp,CipherMuted.copy(alpha=.5f))) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(sh("TAHMİN","GUESS"),color=CipherMuted,fontSize=11.sp,fontWeight=FontWeight.Bold)
                        Text(guess.ifBlank { "– – – – –" },Modifier.weight(1f),color=CipherText,fontSize=20.sp,
                            fontWeight=FontWeight.Black,textAlign=TextAlign.Center,maxLines=1)
                        Text("${guess.length}/5",color=CipherMuted,fontSize=11.sp)
                    }
                }
                EmbeddedWordKeyboard(value=guess,language=SonHarfUiState.language,enabled=!busy,
                    submitEnabled=!busy && guess.length==5,maxLength=5,onValueChange=onGuess,onSubmit=onSubmit,keyDecoration=keyDecoration)
            }
        }
    }
}

@Composable
private fun CipherHowToCard(compact: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CipherPanel.copy(alpha = .92f)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CipherCyan.copy(alpha = .25f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(if (compact) 7.dp else 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            CipherLegend("A", CipherExactTile, sh("Doğru yer", "Exact"), compact)
            CipherLegend("R", CipherMisplacedTile, sh("Var, yeri farklı", "Wrong spot"), compact)
            CipherLegend("K", CipherPanel2, sh("Yok", "Absent"), compact)
        }
    }
}

@Composable
private fun CipherLegend(letter: String, color: Color, label: String, compact: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = RoundedCornerShape(8.dp), color = color) {
            Box(Modifier.size(if (compact) 28.dp else 34.dp), contentAlignment = Alignment.Center) {
                Text(letter, color = cipherTileInk(color), fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
        Text(label, color = CipherMuted, fontSize = if (compact) 6.sp else 7.sp)
    }
}

@Composable
private fun CipherGuessRow(word: String, feedback: String, cellHeight: Dp) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        repeat(5) { index ->
            val marker = feedback.getOrNull(index)
            val color = when (marker) {
                'G' -> CipherExactTile
                'Y' -> CipherMisplacedTile
                'X' -> CipherPanel2
                else -> Color.Transparent
            }
            val cellModifier = Modifier.weight(1f).height(cellHeight).cipherReveal(marker,index)
                .semantics(mergeDescendants=true) {
                    if (marker != null) contentDescription = word.getOrNull(index).toString() + " · " + when(marker) {
                        'G' -> sh("Doğru yerde","Exact")
                        'Y' -> sh("Var, yeri farklı","Wrong spot")
                        else -> sh("Yok","Absent")
                    }
                }
            Surface(
                modifier = cellModifier,
                shape = RoundedCornerShape(9.dp),
                color = if (marker == null) CipherPanel.copy(.80f) else color,
                shadowElevation = if(marker == null) 0.dp else 3.dp,
                border = BorderStroke(1.dp, if (marker == null) CipherMuted.copy(alpha = .35f) else color),
            ) {
                Box(Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(.14f),
                    Color.Transparent,Color.Black.copy(.11f)))),contentAlignment = Alignment.Center) {
                    Text(word.getOrNull(index)?.toString().orEmpty(), color = cipherTileInk(color), fontSize = if (cellHeight < 30.dp) 15.sp else 18.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

private fun cipherShareText(status: DailyCipherStatusDto): String = buildString {
    append(if (SonHarfUiState.isEnglish) "Son Harf • Daily Cipher " else "Son Harf • Günün Şifresi ")
    append(if (status.won) "${status.attempts}/${status.maxAttempts}" else "X/${status.maxAttempts}")
    append("\n")
    status.feedbacks.forEach { feedback ->
        feedback.forEach { marker ->
            append(when (marker) {
                'G' -> "🟩"
                'Y' -> "🟨"
                else -> "⬛"
            })
        }
        append("\n")
    }
    append("#SonHarf")
}
