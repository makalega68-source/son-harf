package com.sonharf.game

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.window.Dialog

private const val NEW_ACCOUNT_WINDOW_MS = 48L * 60 * 60 * 1000

/** The screenshot harness turns the tour off so its captures and checks see the home screen itself. */
internal object MascotWelcomeTourGate { var enabled = true }

private object MascotWelcomeTourState {
    private const val PREFS = "mascot_welcome_tour"
    private const val KEY_SEEN = "seen_v1"

    fun seen(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SEEN, false)

    fun markSeen(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SEEN, true).apply()
    }
}

@Composable
internal fun MascotWelcomeTour(playerName: String?, accountCreatedAt: String?, onPlay:()->Unit) {
    if (!MascotWelcomeTourGate.enabled) return
    // Only brand-new accounts: a returning player who reinstalls (and so lost the device flag)
    // never sees it again. Unknown creation time means no tour.
    val created = parseServerInstantMs(accountCreatedAt) ?: return
    if (System.currentTimeMillis() - created > NEW_ACCOUNT_WINDOW_MS) return
    val context = LocalContext.current
    var open by remember { mutableStateOf(!MascotWelcomeTourState.seen(context)) }
    if (!open) return
    fun close() {
        MascotWelcomeTourState.markSeen(context)
        open = false
    }
    FirstMoveDialog(playerName,::close) { close(); onPlay() }
}

@Composable
internal fun FirstMoveDialog(name:String?, close:()->Unit, play:()->Unit) {
    val first=name?.trim()?.substringBefore(' ')?.takeIf { it.length in 1..13 }
    val word=sh("KALEM","TEAM")
    val answers=listOf(sh("ELMA","BIRD"),sh("MASA","MINT"),sh("KUŞ","LAKE"))
    var picked by remember(word){mutableIntStateOf(-1)}
    var key by remember{mutableLongStateOf(0L)}
    val solved=picked==1
    Dialog(onDismissRequest=close) {
        Surface(shape=RoundedCornerShape(24.dp),color=Color(0xFF0D3441)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(if(first==null) sh("Son Harf’i dene","Try Last Letter") else sh("Hoş geldin, $first!","Welcome, $first!"),
                    color=LobbyBrand.Gold,fontWeight=FontWeight.Black,fontSize=22.sp,textAlign=TextAlign.Center)
                WordSiegeMascot(moveId=null,lastMoveMine=false,pendingCells=emptyList(),playerTurn=false,
                    requestedEmotion=WordSiegeMascotEmotion.HAPPY, modifier=Modifier.size(98.dp),actionKey=key,
                    action=if(solved) WordSiegeMascotAction.HOP else WordSiegeMascotAction.WAVE,
                    hat=WordSiegeMascotHat.NONE,skin=WordSiegeMascotSkin.ORB,onTap={key++})
                Text(sh("Ben Obi. Kelimem KALEM. Son harfimle başlayan kelimeyi seç.","I'm Obi. My word is TEAM. Pick a word that starts with its last letter."),
                    color=Color.White,fontSize=16.sp,lineHeight=21.sp,textAlign=TextAlign.Center)
                Text(if(solved) "$word  →  ${answers[1]}" else "$word  →  ?",
                    color=LobbyBrand.Gold,fontSize=24.sp,fontWeight=FontWeight.Black)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    answers.forEachIndexed { i,answer ->
                        Button(onClick={
                            picked=i;key++
                            if(i==1) SonHarfSoundFx.bonus() else SonHarfSoundFx.tap()
                        },enabled=!solved,shape=RoundedCornerShape(12.dp),contentPadding=PaddingValues(3.dp),
                            modifier=Modifier.weight(1f).heightIn(min=48.dp),
                            colors=ButtonDefaults.buttonColors(
                                containerColor=if(picked==i) Color(0xFFFFB8A3) else Color(0xFFFFE4AD),
                                contentColor=Color(0xFF35220D),disabledContainerColor=if(i==1)Color(0xFF82E7C3) else Color(0xFF284B53),
                                disabledContentColor=if(i==1) Color(0xFF142B25) else Color.White)) {
                            Text(answer,fontWeight=FontWeight.Black,fontSize=16.sp)
                        }
                    }
                }
                val tip=when {
                    solved -> sh("Doğru! KALEM, M ile biter. MASA, M ile başlar. Artık sıra rakibinde.","Correct! TEAM ends in M and MINT starts with M. Now your opponent goes.")
                    picked>=0 -> sh("KALEM’in son harfi M. M ile başlayan kelimeyi dene.","TEAM ends in M. Try a word starting with M.")
                    else -> sh("Bu bir deneme. Süre ve puan yok.","Practice freely. No timer or points.")
                }
                Text(tip,color=if(solved) Color(0xFF8DF6CE) else Color.White,
                    fontSize=15.sp,lineHeight=20.sp,textAlign=TextAlign.Center)
                if(solved) Button(onClick=play,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=LobbyBrand.Gold,contentColor=Color(0xFF31200B))) {
                    Text(sh("Son Harf’e geç","Play Last Letter"),fontWeight=FontWeight.Black)
                }
                TextButton(onClick=close) {
                    Text(if(solved) sh("Ana sayfaya dön","Return home") else sh("Atla","Skip"),color=Color.White)
                }
            }
        }
    }
}
