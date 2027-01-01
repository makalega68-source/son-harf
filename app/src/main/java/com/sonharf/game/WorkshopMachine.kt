package com.sonharf.game

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** The live selection always takes precedence, even mid-stroke. The receipt
 * is driven by the accepted move, never by a guess or a timer. */
internal data class PressReceipt(val word: String = "", val sequence: Long = 0L)

internal fun pressGlyphs(selection: String, receipt: PressReceipt, stamping: Boolean): String =
    if (selection.isEmpty() && stamping && receipt.sequence > 0) receipt.word else selection

@Composable
internal fun WorkshopMachine(
    selection: String, receipt: PressReceipt, enabled: Boolean, compact: Boolean,
    flight: WorkshopFlight? = null, picked: List<Long> = emptyList(),
    remove: (Int) -> Unit,
) {
    val reduced = arenaLightEffects()
    val foreground = rememberAppForeground()
    val motion = remember { Animatable(0f) }
    var seen by remember { mutableLongStateOf(receipt.sequence) }
    var printing by remember { mutableStateOf(false) }
    LaunchedEffect(receipt.sequence,foreground,reduced,selection.isEmpty()) {
        val fresh = receipt.sequence > 0 && receipt.sequence != seen
        seen = receipt.sequence
        printing = false
        motion.snapTo(0f)
        if (fresh && foreground && selection.isEmpty() && receipt.word.isNotBlank()) {
            printing = true
            try {
                if (!reduced) motion.animateTo(0f, keyframes {
                    durationMillis = 390
                    0f at 0
                    1f at 95
                    1f at 150
                    0f at 360
                })
                kotlinx.coroutines.delay(if (reduced) 420L else 230L)
            } finally { printing = false }
        }
    }
    val shown = pressGlyphs(selection,receipt,printing)
    val top = rememberArtPainter(R.drawable.kt76_press, ArtCache.HERO_MAX_WIDTH_PX)
    val shape = RoundedCornerShape(16.dp)
    val hint = sh("Harf presi", "Letter press")
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(if(flight!=null) 3.8f else if(compact) 2.83f else 2.08f)
        .clip(shape).background(Color(0xFF402110)).border(1.dp, Color(0xFFBC8643),shape)
        .semantics { contentDescription = hint }) {
        val height = maxHeight
        val width = maxWidth
        // Keep the plate parallel to the seven independently tappable types.
        val imageHeight = if (flight!=null) height*1.85f else if (compact) height*1.37f else height
        val imageY = height-imageHeight
        Canvas(Modifier.matchParentSize()) {
            translate(0f, imageY.toPx()) {
                with(top) { draw(size = Size(size.width,imageHeight.toPx())) }
            }
        }
        val tileSize = minOf(width*.124f, imageHeight*.298f)
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
            .offset(y = imageY + imageHeight*.716f-tileSize*.5f)
            .padding(horizontal=width*.042f),
            horizontalArrangement=Arrangement.SpaceEvenly) {
            repeat(7) { i ->
                val glyph = shown.getOrNull(i)?.toString().orEmpty()
                val live = i in selection.indices
                val label = sh("Harf ${i+1}, $glyph, çıkar", "Letter ${i+1}, $glyph, remove")
                val target = if (live) Modifier.clickable(enabled = enabled, onClickLabel = label) {
                    remove(i)
                } else Modifier
                Box(Modifier.size(tileSize).then(flight?.target(i,false) ?: Modifier).then(target),contentAlignment=Alignment.Center) {
                    if (glyph.isEmpty() || (live && picked.getOrNull(i)?.let { flight?.moving(it) } == true)) {
                        val well=RoundedCornerShape(7.dp)
                        Box(Modifier.fillMaxSize().padding(1.dp).clip(well)
                            .background(Brush.verticalGradient(listOf(Color(0xC1190C05),Color(0x6A431F0C))))
                            .border(1.dp,if (i == selection.length && enabled) CircuitGold else Color(0x8997653B),well))
                    } else {
                        DuelDie(glyph, CircuitGold, Color(0xFF41200E),
                            Modifier.fillMaxSize().graphicsLayer {
                                scaleY = 1f - .13f * motion.value
                                translationY = size.height * .065f * motion.value
                            },gold=true,large=true,
                            description=if(live) sh("Seçili harf ${i+1} $glyph","Selected letter ${i+1} $glyph") else glyph,
                            pitch={6f},yaw={0f})
                    }
                }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val t = motion.value
            if (t <= 0f || !printing || selection.isNotEmpty()) return@Canvas
            val h = imageHeight.toPx()
            val pos = imageY.toPx()
            clipRect(0f, pos + h*.42f, size.width, pos+h*(.535f+t*.216f)) {
                translate(0f, pos+h*.216f*t) {
                    with(top) { draw(size = Size(size.width,h)) }
                }
            }
            if (t > .7f) drawRect(Color(0xFFFFCE67).copy(alpha=(t-.7f)*.75f),
                topLeft=androidx.compose.ui.geometry.Offset(0f,pos+h*(.518f+t*.216f)),
                size=Size(size.width,3.dp.toPx()))
        }
    }
}

@Composable internal fun WorkshopHeader() {
    var inspect by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        RealmBanner(false,sh("Kelimeyi bas","Print a word"),
            sh("Alttan en az 3 harf seç. Üstteki harfe dokunarak geri al.",
               "Pick 3 or more letters. Tap a letter above to return it."))
        OutlinedButton(onClick={inspect=true},modifier=Modifier.fillMaxWidth(),
            border=BorderStroke(1.dp,LobbyPalette.Line)) {
            Text(sh("Bir kelimeyle dene","Try a practice word"),color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
        }
    }
    if(inspect) PressModelPreview { inspect=false }
}

/** An unscored example that uses exactly the same tile selection as a match. */
@Composable internal fun PressModelPreview(close:()->Unit) {
    val en=SonHarfUiState.isEnglish
    val target=if(en) "STONE" else "KALEM"
    val rack=if(en) "TENOSAR" else "ELMKARİ"
    var word by remember(target) { mutableStateOf("") }
    var done by remember(target) { mutableStateOf(false) }
    var error by remember(target) { mutableStateOf(false) }
    var seq by remember(target) { mutableLongStateOf(0) }
    Dialog(onDismissRequest=close) {
        Surface(color=CircuitBackground,shape=RoundedCornerShape(20.dp),border=BorderStroke(1.dp,CircuitGold)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Text(sh("Deneme · Puan yazılmaz","Practice · Unscored"),Modifier.padding(12.dp),
                    color=CircuitHeading,fontWeight=FontWeight.Black,fontSize=17.sp)
                Text(when {
                    done -> sh("KALEM basıldı! Maçta ortak kelimeler puan getirmez.",
                        "STONE printed! Shared words score zero in a duel.")
                    error -> sh("Hedef KALEM. Üstte yanlış harfe dokunup düzelt.",
                        "Aim for STONE. Tap the letter above to correct it.")
                    else -> sh("KALEM yazmak için K, A, L, E, M taşlarına sırayla dokun ve kelimeyi bas.",
                        "Tap S, T, O, N, E in order, then print the word.")
                },modifier=Modifier.padding(horizontal=15.dp).padding(bottom=12.dp),color=CircuitText,
                    fontSize=14.sp,lineHeight=19.sp)
                WorkshopLetterComposer(rack,word,if(en)"en" else "tr",!done,
                    onWord={word=it;error=false},onSubmit={
                        if(word==target) {
                            word=""; seq++; done=true; SonHarfSoundFx.pressStrike()
                        } else { error=true; SonHarfSoundFx.puzzleError() }
                    },press=PressReceipt(if(done)target else "",seq), practice=true)
                Row(Modifier.padding(6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    if(done) TextButton(onClick={done=false;error=false}) {
                        Text(sh("Yeniden dene","Try again"),color=CircuitHeading)
                    }
                    TextButton(onClick=close){Text(sh("Kapat","Close"),color=CircuitText)}
                }
            }
        }
    }
}
