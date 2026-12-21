package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Immediate, silent entry. Language selection and the existing authentication flow stay intact. */
@Composable
internal fun IntroWelcomeScreen(onContinue: (String) -> Unit) {
    var selected by remember { mutableStateOf(if (SonHarfUiState.isEnglish) "en" else "tr") }
    val english = selected == "en"
    val preview = BuildConfig.APPLICATION_ID.endsWith(".arena")
    var demo by remember { mutableIntStateOf(-1) }
    val originalLanguage = remember { SonHarfUiState.language }
    if (preview && demo >= 0) {
        val stop: () -> Unit = { demo = -1; SonHarfUiState.language = originalLanguage }
        androidx.activity.compose.BackHandler(onBack = stop)
        when (demo) {
            0 -> ArenaChainPractice(selected, stop)
            1 -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
                WordSiegePracticeScreen(onExit = stop)
            }
            2 -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
                AtelierArena(practiceOnly = true, onExit = stop)
            }
            3 -> HuntArena(practiceOnly = true, onBack = stop)
        }
        return
    }
    val tight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 760
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(LobbyBrand.Sky, LobbyBrand.Band, LobbyBrand.NavBar)))) {
        ArenaHarbour(Modifier.fillMaxWidth().fillMaxHeight(.50f))
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = if (tight) 10.dp else 19.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (tight) 11.dp else 16.dp),
        ) {
            Spacer(Modifier.height(if (tight) 0.dp else 16.dp))
            Image(rememberArtPainter(R.drawable.kelime_tahti_brand_logo), "Kelime Tahtı",
                modifier = Modifier.fillMaxWidth().height(if (tight) 112.dp else 155.dp).duelEntrance(), contentScale = ContentScale.Fit)
            if (preview) Text(if (english) "Tap a game to practice without signing in" else "Giriş yapmadan denemek için oyuna dokun",
                color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                val names = if (english) listOf("Last Letter", "Siege", "Workshop", "Hunt") else listOf("Son Harf", "Kuşatma", "Atölye", "Av")
                listOf(R.drawable.arena_duel, R.drawable.arena_siege, R.drawable.arena_workshop, R.drawable.arena_hunt).forEachIndexed { i, art ->
                    if (preview) Surface(
                        onClick = { SonHarfUiState.language = selected; demo = i },
                        modifier = Modifier.weight(1f).sonHarfPressScale(), shape = RoundedCornerShape(15.dp),
                        color = LobbyBrand.Band, border = BorderStroke(1.dp, LobbyBrand.Grid)) {
                        Column(Modifier.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(art), null, Modifier.size(44.dp).duelEntrance())
                            Text(names[i], color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                                textAlign = TextAlign.Center, maxLines = 2)
                        }
                    } else Image(painterResource(art), null, Modifier.size(48.dp).duelEntrance())
                }
            }
            Text(if (english) "YOUR WORDS. YOUR THRONE." else "KELİMELER SENİN. TAHT SENİN.",
                color = LobbyBrand.Gold, fontWeight = FontWeight.Black, fontSize = 19.sp, textAlign = TextAlign.Center)
            if (!preview) Text(if (english) "Duel a rival, take the board or crack today’s hidden word."
                else "Kelime zinciri kur, rakibinin kalesini kuşat ya da günün gizli kelimesini bul.",
                color = Color.White.copy(alpha = .86f), fontSize = 14.sp, textAlign = TextAlign.Center)
            Surface(shape = RoundedCornerShape(24.dp), color = LobbyBrand.Band.copy(alpha = .92f), border = BorderStroke(1.dp, LobbyBrand.Grid)) {
                Column(Modifier.fillMaxWidth().padding(if (tight) 12.dp else 17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (english) "Choose your language" else "Dilini seç",
                        color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), fontSize = 15.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("tr" to "TÜRKÇE", "en" to "ENGLISH").forEach { (language, label) ->
                            val chosen = selected == language
                            Surface(onClick = { selected = language }, modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = if (chosen) LobbyBrand.Play else LobbyBrand.NavBar,
                                border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) LobbyBrand.Gold else LobbyBrand.Grid)) {
                                Box(Modifier.padding(14.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    if (!preview) Text(if (english) "Last Letter · Word Siege · Word Workshop · Word Hunt" else "Son Harf · Kelime Kuşatması · Kelime Atölyesi · Kelime Avı",
                        color = Color.White.copy(alpha = .7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), fontSize = 12.sp)
                }
            }
            Button(onClick = { onContinue(selected) }, modifier = Modifier.fillMaxWidth().height(58.dp).sonHarfPressScale(),
                shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = LobbyBrand.Play, contentColor = Color.White)) {
                Text(if (preview) (if (english) "SIGN IN OR REGISTER" else "GİRİŞ YAP VEYA KAYDOL") else if (english) "LET'S PLAY" else "BAŞLA", fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
