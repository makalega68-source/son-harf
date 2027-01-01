package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Canonical multiset helper retained for word validation and legacy callers. */
internal fun workshopUsedSlots(letters: String, word: String, language: String): Set<Int> {
    val remaining = CircuitRules.normalize(word, language).groupingBy { it }.eachCount().toMutableMap()
    return buildSet {
        CircuitRules.normalize(letters, language).forEachIndexed { index, ch ->
            val count = remaining[ch] ?: 0
            if (count > 0) { add(index); remaining[ch] = count - 1 }
        }
    }
}
internal fun workshopRemoveLetter(word: String, index: Int): String =
    if (index in word.indices) word.removeRange(index, index + 1) else word

/** Each physical tile has its own stable rack index, even when its glyph is duplicated. */
internal fun workshopSelectionFor(letters: String, word: String, previous: List<Int>, language: String): List<Int> {
    val rack = CircuitRules.normalize(letters, language)
    val wanted = CircuitRules.normalize(word, language)
    val result = mutableListOf<Int>()
    wanted.forEachIndexed { position, ch ->
        val preferred = previous.getOrNull(position)
        val index = preferred?.takeIf { it in rack.indices && it !in result && rack[it] == ch }
            ?: rack.indices.firstOrNull { it !in result && rack[it] == ch }
        if (index != null) result.add(index)
    }
    return result
}
internal fun workshopSelectionWord(letters: String, slots: List<Int>, language: String): String =
    slots.mapNotNull { letters.getOrNull(it) }.joinToString("").uppercase(
        if (language == "en") java.util.Locale.ENGLISH else java.util.Locale.forLanguageTag("tr"))

@Composable internal fun WorkshopLetterComposer(letters: String, word: String, language: String,
    enabled: Boolean, onWord: (String) -> Unit, onSubmit: () -> Unit, compact: Boolean = false,
    press: PressReceipt? = null, practice: Boolean = false) {
    var order by remember(letters) { mutableStateOf(letters.indices.toList()) }
    val gap = if (compact) 4.dp else if (press!=null) 7.dp else 9.dp
    var selection by remember(letters, language) { mutableStateOf(workshopSelectionFor(letters, word, emptyList(), language)) }
    var emittedWord by remember(letters, language) { mutableStateOf(word) }
    // Reset/reconcile only when the parent changes the word (e.g. after a successful submit).
    // Internal taps preserve the exact physical copy, independent of shuffle order.
    val visibleSelection = if (word == emittedWord) selection else workshopSelectionFor(letters, word, selection, language)
    val visibleWord = workshopSelectionWord(letters, visibleSelection, language)
    val used = visibleSelection.toSet()
    SideEffect {
        if (word != emittedWord) { selection = visibleSelection; emittedWord = word }
    }
    fun update(next: List<Int>) {
        selection = next
        emittedWord = workshopSelectionWord(letters, next, language)
        onWord(emittedWord)
    }
    Surface(color = CircuitSurface, shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, CircuitGold.copy(alpha = .35f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal=13.dp, vertical=gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            if (press != null) {
                WorkshopMachine(visibleWord,press,enabled,compact) { index ->
                    if (index in visibleSelection.indices) {
                        update(visibleSelection.filterIndexed { i, _ -> i != index })
                        SonHarfSoundFx.puzzleTap()
                    }
                }
                val caption = when {
                    visibleWord.isEmpty() && press.sequence>0L && press.word.isNotEmpty() ->
                        press.word + sh(" basıldı", " printed")
                    visibleWord.isEmpty() -> sh("Alttan en az 3 harf seç","Choose 3 or more tiles below")
                    visibleWord.length<3 -> sh("${3-visibleWord.length} harf daha seç", "Pick ${3-visibleWord.length} more")
                    else -> sh("Üstteki harfe dokunarak sil","Tap a letter above to remove it")
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(caption,Modifier.weight(1f),color=CircuitText,fontSize=12.sp,fontWeight=FontWeight.SemiBold,
                        maxLines=2,overflow=TextOverflow.Ellipsis)
                    if (!practice && visibleWord.length>=3) Text(sh("Olası +${visibleWord.length*10}","Up to +${visibleWord.length*10}"),
                        color=CircuitPlayer,fontWeight=FontWeight.Black,fontSize=13.sp)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(visibleWord.ifBlank { sh("KELİMENİ KUR", "BUILD YOUR WORD") }, color = CircuitHeading,
                    fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1)
                Text(if (visibleWord.length >= 3) sh("Olası +${visibleWord.length*10}", "Up to +${visibleWord.length*10}") else sh("En az 3 harf", "3+ letters"),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CircuitPlayer)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) { index ->
                        val glyph = visibleWord.getOrNull(index)?.toString().orEmpty()
                        Box(Modifier.weight(1f).heightIn(max = if (compact) 42.dp else 56.dp).aspectRatio(1f).clickable(enabled = enabled && glyph.isNotEmpty()) {
                            if (index in visibleSelection.indices) { update(visibleSelection.filterIndexed { i, _ -> i != index }); SonHarfSoundFx.typingClick() }
                        }, contentAlignment = Alignment.Center) {
                            if (glyph.isEmpty()) Surface(Modifier.fillMaxSize().padding(2.dp), shape = RoundedCornerShape(10.dp),
                                color = CircuitRaised, border = BorderStroke(1.dp, CircuitBorder)) {}
                            else DuelDie(glyph, CircuitBlue, CircuitInk, Modifier.fillMaxSize(), gold = false,
                                large = false, description = sh("Seçili harf ${index + 1} $glyph", "Selected letter ${index + 1} $glyph"), pitch = { 6f }, yaw = { 0f })
                        }
                    }
                }
                Text(sh("Silmek için üstteki harfe dokun", "Tap a selected letter to remove it"), color = CircuitMuted, fontSize = 11.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                order.forEach { index ->
                    val ch = letters[index]
                    val glyph = ch.toString().uppercase(if (language == "en") java.util.Locale.ENGLISH else java.util.Locale.forLanguageTag("tr"))
                    val press by animateFloatAsState(if (index in used) .90f else 1f, tween(140), label = "rack-press-$index")
                    Box(Modifier.weight(1f).heightIn(max = if (compact) 42.dp else 56.dp).aspectRatio(1f).clickable(enabled = enabled && index !in used && visibleWord.length < 7) {
                        if (index !in visibleSelection && visibleSelection.size < 7) { update(visibleSelection + index); SonHarfSoundFx.typingClick() }
                    }) {
                        DuelDie(glyph, if (index in used) Color(0xFF34515C) else Color(0xFFFFE5AB),
                            if (index in used) Color(0xFF829AA4) else CircuitInk, Modifier.fillMaxSize().graphicsLayer { scaleX = press; scaleY = press }, gold = index !in used,
                            large = false, description = sh("Raftaki $glyph, taş ${index + 1}", "Rack $glyph, tile ${index + 1}"), pitch = { 6f }, yaw = { 0f })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                IconButton(onClick = {
                    val next = order.shuffled()
                    order = if (order == next) order.drop(1) + order.take(1) else next
                    SonHarfSoundFx.tap()
                },enabled = enabled,modifier = Modifier.clip(CircleShape).background(CircuitRaised)) {
                    Icon(Icons.Rounded.Shuffle, sh("Harfleri karıştır","Shuffle tiles"), tint = CircuitPlayer)
                }
                OutlinedButton(onClick = { update(emptyList()); SonHarfSoundFx.puzzleTap() }, enabled = enabled && visibleWord.isNotEmpty(), modifier = Modifier.weight(1f).height(48.dp), contentPadding = PaddingValues(horizontal=2.dp)) {
                    Text(sh("TEMİZLE", "CLEAR"), color = CircuitHeading, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(onClick = onSubmit, enabled = enabled && visibleWord.length >= 3 && CircuitRules.fits(visibleWord, letters, language),
                    modifier = Modifier.weight(1.51f).height(48.dp), contentPadding = PaddingValues(horizontal=3.dp), colors = ButtonDefaults.buttonColors(containerColor = CircuitGold, contentColor = CircuitInk)) {
                    Text(if(press!=null)sh("KELİMEYİ BAS","PRINT WORD") else sh("GÖNDER", "SEND"), fontWeight = FontWeight.Black, fontSize=if(press==null)15.sp else 13.sp, maxLines=1)
                }
            }
        }
    }
}

@Composable internal fun HomeDiscoveryCard(title: String, detail: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = SonHarfSurface, shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SonHarfGold.copy(alpha = .35f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = SonHarfGold, fontSize = 16.sp, fontWeight = FontWeight.Black)
            Text(detail, color = SonHarfText, fontSize = 12.sp)
        }
    }
}
