package com.sonharf.game

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The preview holds no backend reference and never equips a style on the player's account. */
@Composable
internal fun ArenaShowcase(onSection: (Int) -> Unit) {
    var pos by rememberSaveable { mutableIntStateOf(0) }
    val options = listOf(4, 2, 6)
    val label = when (pos) {
        0 -> sh("Obi ile tanış", "Meet Obi")
        1 -> sh("Tahtanı seç", "Pick a board")
        else -> sh("Tuşları dene", "Try the keys")
    }
    val gold = LobbyBrand.Gold
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF18535E), Color(0xFF0B263F), Color(0xFF132840))))
        .border(1.dp, gold.copy(alpha = .72f), RoundedCornerShape(20.dp))
        .padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(sh("ÖN İZLEME", "PREVIEW"), color = gold, fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.weight(1f))
            Text("${pos + 1} / 3", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { pos = (pos + 2) % 3 }) {
                Icon(Icons.Rounded.ChevronLeft, sh("Önceki", "Previous"), tint = Color.White)
            }
            Box(Modifier.weight(1f).height(114.dp), contentAlignment = Alignment.Center) {
                key(pos) {
                    when (pos) {
                        0 -> WordSiegeMascot(moveId = null, lastMoveMine = false, pendingCells = emptyList(),
                            playerTurn = false, requestedEmotion = WordSiegeMascotEmotion.HAPPY, hat = WordSiegeMascotHat.NONE,
                            modifier = Modifier.size(112.dp).duelEntrance())
                        1 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            WordSiegeBoardSkin.entries.filter { it.id in WordSiegeBoardSkin.productIds }.forEach {
                                Image(painterResource(it.artRes), null, Modifier.weight(1f).aspectRatio(1f).duelEntrance())
                            }
                        }
                        else -> SampleKeys("keyboard_crystal")
                    }
                }
            }
            IconButton(onClick = { pos = (pos + 1) % 3 }) {
                Icon(Icons.Rounded.ChevronRight, sh("Sonraki", "Next"), tint = Color.White)
            }
        }
        Surface(onClick = { onSection(options[pos]) }, shape = RoundedCornerShape(14.dp), color = gold,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).heightIn(min = 44.dp).sonHarfPressScale()) {
            Box(contentAlignment = Alignment.Center) {
                Text(label, color = LobbyBrand.NavBar, fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        }
    }
}

/** Local test keys use exactly the same painted faces and press states as the duel. */
@Composable
internal fun SampleKeys(id: String) {
    val palette = SonHarfCosmetics.keyboardPaletteFor(id)
    var typed by remember(id) { mutableStateOf("") }
    val prompt = sh("KALEM", "CROWN")
    Column(Modifier.fillMaxWidth().duelEntrance(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(typed.ifEmpty { sh("Bir tuşa dokun", "Tap a key") }, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 4.dp))
        Row(Modifier.fillMaxWidth().keyboardTray(palette, RoundedCornerShape(12.dp), crownBand = 18.dp)
            .padding(horizontal = 7.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            prompt.forEach { letter ->
                SkinKey(KeyKind.LETTER, enabled = true, radius = 6.dp,
                    modifier = Modifier.weight(1f).height(41.dp), palette = palette, onClick = {
                        typed = (typed + letter).takeLast(5)
                        SonHarfSoundFx.typingClick()
                    }) {
                    Text(letter.toString(), color = palette.labelColor(KeyKind.LETTER, true),
                        fontSize = 17.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
