package com.sonharf.game

import androidx.compose.foundation.BorderStroke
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

/** Copies are consumed in rack order; removing any position returns exactly one copy. */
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

@Composable internal fun WorkshopLetterComposer(letters: String, word: String, language: String,
    enabled: Boolean, onWord: (String) -> Unit, onSubmit: () -> Unit, compact: Boolean = false) {
    var order by remember(letters) { mutableStateOf(letters.indices.toList()) }
    val gap = if (compact) 5.dp else 9.dp
    val used = workshopUsedSlots(letters, word, language)
    Surface(color = Color(0xFF102D3A), shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, CircuitGold.copy(alpha = .35f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal=13.dp, vertical=gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(word.ifBlank { sh("KELİMENİ KUR", "BUILD YOUR WORD") }, color = CircuitGold,
                fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1)
            Text(if (word.length >= 3) sh("Olası +${word.length*10}", "Up to +${word.length*10}") else sh("En az 3 harf", "3+ letters"),
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CircuitBlue)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(7) { index ->
                    val glyph = word.getOrNull(index)?.toString().orEmpty()
                    Box(Modifier.weight(1f).heightIn(max = if (compact) 42.dp else 56.dp).aspectRatio(1f).clickable(enabled = enabled && glyph.isNotEmpty()) {
                        onWord(workshopRemoveLetter(word, index)); SonHarfSoundFx.typingClick()
                    }, contentAlignment = Alignment.Center) {
                        if (glyph.isEmpty()) Surface(Modifier.fillMaxSize().padding(2.dp), shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1D404D), border = BorderStroke(1.dp, Color(0xFF46616A))) {}
                        else DuelDie(glyph, CircuitBlue, CircuitInk, Modifier.fillMaxSize(), gold = false,
                            large = false, description = sh("Seçili harf ${index + 1} $glyph", "Selected letter ${index + 1} $glyph"), pitch = { 6f }, yaw = { 0f })
                    }
                }
            }
            Text(sh("Silmek için üstteki harfe dokun", "Tap a selected letter to remove it"), color = Color(0xFFADC4CD), fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                order.forEach { index ->
                    val ch = letters[index]
                    val glyph = ch.toString().uppercase(if (language == "en") java.util.Locale.ENGLISH else java.util.Locale.forLanguageTag("tr"))
                    Box(Modifier.weight(1f).heightIn(max = if (compact) 42.dp else 56.dp).aspectRatio(1f).clickable(enabled = enabled && index !in used && word.length < 7) {
                        onWord(word + glyph); SonHarfSoundFx.typingClick()
                    }) {
                        DuelDie(glyph, if (index in used) Color(0xFF34515C) else Color(0xFFFFE5AB),
                            if (index in used) Color(0xFF829AA4) else CircuitInk, Modifier.fillMaxSize(), gold = index !in used,
                            large = false, description = sh("Raftaki $glyph", "Rack $glyph"), pitch = { 6f }, yaw = { 0f })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                IconButton(onClick = {
                    val next = order.shuffled()
                    order = if (order == next) order.drop(1) + order.take(1) else next
                    SonHarfSoundFx.tap()
                },enabled = enabled,modifier = Modifier.clip(CircleShape).background(Color(0xFF204858))) {
                    Icon(Icons.Rounded.Shuffle, sh("Harfleri karıştır","Shuffle tiles"), tint = CircuitBlue)
                }
                OutlinedButton(onClick = { onWord("") }, enabled = enabled && word.isNotEmpty(), modifier = Modifier.weight(1f).height(48.dp), contentPadding = PaddingValues(horizontal=2.dp)) {
                    Text(sh("TEMİZLE", "CLEAR"), color = CircuitGold, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(onClick = onSubmit, enabled = enabled && word.length >= 3 && CircuitRules.fits(word, letters, language),
                    modifier = Modifier.weight(1.51f).height(48.dp), contentPadding = PaddingValues(horizontal=3.dp), colors = ButtonDefaults.buttonColors(containerColor = CircuitGold, contentColor = CircuitInk)) {
                    Text(sh("GÖNDER", "SEND"), fontWeight = FontWeight.Black, fontSize=15.sp, maxLines=1)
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
