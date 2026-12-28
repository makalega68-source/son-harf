package com.sonharf.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.WordSiegeCellDto

/** Synthetic words only; every visible tile uses the production board/rack renderers. */
@Composable internal fun SculptedSiegeReview() {
    var selectedCell by remember { mutableIntStateOf(-1) }
    val board = remember { List(225) { WordSiegeCellDto(bonus = WordSiegeBoardSpec.bonusAt(it)) }.toMutableList().apply {
        "KALEM".forEachIndexed { i, letter -> this[110 + i] = WordSiegeCellDto(letter = letter.toString(), owner = 1) }
        this[96] = WordSiegeCellDto(letter = "K", owner = 2)
        this[126] = WordSiegeCellDto(letter = "L", owner = 2)
        this[141] = WordSiegeCellDto(letter = "E", owner = 2)
        "OYUN".forEachIndexed { i, letter -> this[170 + i] = WordSiegeCellDto(letter = letter.toString(), owner = 2) }
    } }
    Column(Modifier.fillMaxSize().background(WordSiegeGameUi.Background).statusBarsPadding().navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("KELİME KUŞATMASI", color = WordSiegeGameUi.Text, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ANTRENMAN", color = Color(0xFF2D855A), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("SIRA SENDE", color = WordSiegeGameUi.Text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        WordSiegePracticeBoard(board, "KALEMİR", emptyMap(), 1, true,
            modifier = Modifier.fillMaxWidth().height(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp + 16.dp).semantics { contentDescription = "Kuşatma tahtası" }, onCell = { selectedCell=it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            "KALEMİR".forEach { letter -> WordSiegePracticeRackTile(letter, false, false, true, Modifier.weight(1f), {}) }
        }
        Text("YEŞİL SENİN • KIRMIZI RAKİBİN", color = WordSiegeGameUi.Navy, fontSize = 11.sp,
            fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            SiegeSolidTile("K", "1", Color(0xFF20965A), Color.White, Modifier.size(96.dp), "Yeşil K taşı")
            SiegeSolidTile("A", "1", Color(0xFFE24D44), Color.White, Modifier.size(96.dp), "Kırmızı A taşı")
            SiegeSolidTile("L", "1", Color(0xFFFFF2CB), Color(0xFF293B35), Modifier.size(96.dp), "Fildişi L taşı")
        }
        Text(if(selectedCell>=0)"Kare seçildi" else "Taşını seç • Kelimeni oluştur", color = WordSiegeGameUi.Navy, fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 8.dp))
    }
}
