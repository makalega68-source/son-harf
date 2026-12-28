package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun LearningJournalScreen(user:String,onBack:()->Unit) {
    val english=SonHarfUiState.isEnglish
    val context=LocalContext.current
    val journal=remember(context,user,english){ LearningJournal(context,user,english) }
    var entries by remember(journal){mutableStateOf(journal.entries())}
    var learned by remember(journal){mutableStateOf(emptySet<String>())}
    var revealed by remember(journal){mutableStateOf(false)}
    var lookup by remember(journal){mutableStateOf<String?>(null)}
    var remove by remember(journal){mutableStateOf<String?>(null)}
    val today=studyToday()
    val words=remember(english){studySuggestions(english)}
    var browse by remember(english,today){mutableIntStateOf(Math.floorMod(today,words.size.toLong()).toInt())}
    val suggestion=words[browse]
    val due=entries.filter { it.due<=today }.sortedBy { it.due }
    val next=due.firstOrNull { it.word !in learned }
    var suggestionRevealed by remember(browse){mutableStateOf(false)}
    BackHandler(onBack=onBack)
    LazyColumn(Modifier.fillMaxSize().background(LobbyPalette.Ground),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item { MainScreenHeader(sh("Kelime Defterim","My Word Journal"),sh("Öğren · Hatırla · Geliş","Learn · Recall · Improve"),onBack=onBack) }
        item {
            ActivityTile(sh("Öğrenme durumun","Your learning progress")) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)){Text("${entries.size}",color=LobbyPalette.Accent,fontSize=25.sp,fontWeight=FontWeight.Black);Text(sh("Kayıtlı kelime","Saved words"),color=LobbyPalette.Muted)}
                    Column(Modifier.weight(1f)){Text("${due.size}",color=LobbyPalette.Accent,fontSize=25.sp,fontWeight=FontWeight.Black);Text(sh("Tekrar bekleyen","Due for review"),color=LobbyPalette.Muted)}
                }
                Text(sh("Bu defter cihazında saklanır. Puan ve sıralamadan bağımsızdır.","This journal is stored on this device. It does not affect scores or rankings."),color=LobbyPalette.Muted,fontSize=11.sp)
            }
        }
        item {
            ActivityTile(sh("Yeni kelime keşfet","Discover a word")) {
                Text(suggestion.word,color=LobbyPalette.Ink,fontSize=27.sp,fontWeight=FontWeight.Black)
                if(suggestionRevealed) Text(suggestion.clue,color=LobbyPalette.Ink)
                else TextButton(onClick={suggestionRevealed=true}) { Text(sh("Anlamını göster","Reveal meaning"),color=LobbyPalette.Accent) }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    val saved=entries.any { it.word==suggestion.word }
                    Button(onClick={if(journal.add(suggestion.word,suggestion.clue))entries=journal.entries()},enabled=!saved && entries.size<LEARNING_LIMIT,modifier=Modifier.weight(1f)) {
                        Text(if(saved)sh("Kayıtlı","Saved")else if(entries.size>=LEARNING_LIMIT)sh("Defter dolu","Journal full")else sh("Deftere ekle","Save"))
                    }
                    OutlinedButton(onClick={browse=(browse+1)%words.size},modifier=Modifier.weight(1f)){Text(sh("Başka kelime","Next word"),color=LobbyPalette.Accent)}
                }
            }
        }
        item {
            ActivityTile(sh("Hatırlama alıştırması","Recall practice")) {
                if(next==null) {
                    Text(if(due.isEmpty())sh("Şu anda tekrar bekleyen kelime yok.","No words are due right now.")else sh("Bu turun alıştırması bitti.","This review round is complete."),color=LobbyPalette.Muted)
                    if(due.isNotEmpty()) TextButton(onClick={learned=emptySet();revealed=false}) { Text(sh("Tekrar başla","Review again"),color=LobbyPalette.Accent) }
                } else {
                    Text(next.word,color=LobbyPalette.Ink,fontSize=27.sp,fontWeight=FontWeight.Black)
                    if(!revealed) {
                        Text(sh("Anlamını kendi kendine söyle, sonra karşılaştır.","Recall the meaning, then compare."),color=LobbyPalette.Muted)
                        Button(onClick={revealed=true},modifier=Modifier.fillMaxWidth()){Text(sh("Anlamı göster","Show meaning"))}
                    } else {
                        if(next.clue.isNotBlank())Text(next.clue,color=LobbyPalette.Ink)
                        else TextButton(onClick={lookup=next.word}){Text(sh("Sözlükte anlamını aç","Look up the meaning"),color=LobbyPalette.Accent)}
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick={journal.review(next.word,false,today);entries=journal.entries();learned=learned+next.word;revealed=false},modifier=Modifier.weight(1f)){Text(sh("Tekrar gerek","Review again"),color=LobbyPalette.Accent)}
                            Button(onClick={journal.review(next.word,true,today);entries=journal.entries();learned=learned+next.word;revealed=false},modifier=Modifier.weight(1f)){Text(sh("Hatırladım","Remembered"))}
                        }
                    }
                }
            }
        }
        if(entries.isNotEmpty()) item { Text(sh("KAYITLI KELİMELER","SAVED WORDS"),color=LobbyPalette.Ink,fontWeight=FontWeight.Bold) }
        items(entries.sortedByDescending { it.stage },key={it.word}) { entry ->
            LobbyCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.word,color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
                        Text(if(entry.due<=today)sh("Tekrar zamanı","Due now")else sh("${entry.due-today} gün sonra tekrar","Review in ${entry.due-today} days"),color=LobbyPalette.Muted,fontSize=11.sp)
                    }
                    TextButton(onClick={lookup=entry.word}){Text(sh("Anlam","Meaning"),color=LobbyPalette.Accent)}
                    TextButton(onClick={remove=entry.word}){Text(sh("Sil","Remove"),color=LobbyPalette.ErrorText)}
                }
            }
        }
    }
    lookup?.let{WordDefinitionDialog(it,if(english)"en" else "tr"){lookup=null}}
    remove?.let{word-> AlertDialog(onDismissRequest={remove=null},title={Text(sh("Kelime defterinden çıkar?","Remove from journal?"))},text={Text(word)},confirmButton={TextButton(onClick={journal.remove(word);entries=journal.entries();remove=null}){Text(sh("Sil","Remove"))}},dismissButton={TextButton(onClick={remove=null}){Text(sh("Vazgeç","Cancel"))}})}
}
