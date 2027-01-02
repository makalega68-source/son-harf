package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

internal enum class DailyWordEvent { MIX, MISSING, MEMORY }
internal data class EventWord(val word:String,val clue:String)
internal fun dailyBaseWords(english:Boolean):List<String> = if(english)listOf(
        "APPLE|A fruit", "OCEAN|A very large sea", "TIGER|A striped big cat", "CLOUD|It floats in the sky",
        "BREAD|A baked food", "CHAIR|You sit on it", "CLOCK|It tells the time", "HORSE|An animal you can ride",
        "LEMON|A sour yellow fruit", "MOUSE|A small rodent", "PIANO|An instrument with keys", "RIVER|Flowing water",
        "SNAKE|A reptile without legs", "SPOON|A utensil for soup", "TRAIN|It travels on rails", "WHALE|A large sea mammal",
        "ZEBRA|A striped African animal", "BRUSH|A tool for painting", "CROWN|A ruler wears it", "EARTH|Our planet",
        "GRAPE|A fruit that grows in bunches", "HEART|It pumps blood", "HOUSE|A place to live", "LIGHT|It removes darkness",
        "NIGHT|The dark part of the day", "PEACH|A fuzzy fruit", "SHEEP|It produces wool", "STONE|A piece of rock",
        "WATER|What we drink", "WHEAT|A grain used for flour") else listOf(
        "ELMA|Kırmızı veya yeşil bir meyve", "DENİZ|Tuzlu büyük su kütlesi", "KAPLAN|Çizgili büyük kedi", "BULUT|Gökyüzünde süzülür",
        "EKMEK|Fırında pişen temel yiyecek", "MASA|Üzerinde yemek yenir", "SAAT|Zamanı gösterir", "KALEM|Yazı yazma aracı",
        "LİMON|Ekşi sarı meyve", "FARE|Küçük bir kemirgen", "PİYANO|Tuşlu bir müzik aleti", "NEHİR|Akıp giden su yolu",
        "YILAN|Bacaksız sürüngen", "KAŞIK|Çorba içme aracı", "TREN|Ray üzerinde gider", "BALİNA|Büyük deniz memelisi",
        "ZEBRA|Çizgili Afrika hayvanı", "FIRÇA|Boya sürme aracı", "KİTAP|Okumak için sayfaları çevir", "DÜNYA|Yaşadığımız gezegen",
        "ÜZÜM|Salkım halinde yetişen meyve", "KALP|Kanı pompalar", "ORMAN|Ağaçlarla kaplı geniş alan", "IŞIK|Karanlığı aydınlatır",
        "GECE|Günün karanlık bölümü", "ARMUT|Altı geniş, üstü dar meyve", "KOYUN|Yün veren hayvan", "TOPRAK|Bitkilerin yetiştiği zemin",
        "YAĞMUR|Buluttan düşen su damlaları", "BUĞDAY|Un yapılan tahıl")
internal fun dailyEventWords(day:String,english:Boolean,event:DailyWordEvent,version:Int=dailyDeckVersion(day,null,false)):List<EventWord> =
    dailyDeck(day,english,event,dailyBaseWords(english),version)
internal fun dailyEventDay():String=LocalDate.now(ZoneId.of("Europe/Istanbul")).toString()
internal fun dailyEventTitle(event:DailyWordEvent):String=when(event) {
    DailyWordEvent.MIX->sh("Harf Karışıklığı","Letter Shuffle")
    DailyWordEvent.MISSING->sh("Kayıp Harf","Missing Letter")
    DailyWordEvent.MEMORY->sh("Hafıza Turu","Memory Round")
}
internal fun dailyEventHint(event:DailyWordEvent):String=when(event) {
    DailyWordEvent.MIX->sh("İpucunu oku, karışık harfleri sırala.","Read the clue and arrange the shuffled letters.")
    DailyWordEvent.MISSING->sh("Kelimeyi tamamlayan harfi bul.","Find the letter that completes the word.")
    DailyWordEvent.MEMORY->sh("Kelimeye 4 saniye bak, sonra hatırla.","Study the word for 4 seconds, then recall it.")
}
internal fun eventProgressKey(user:String,day:String,english:Boolean,event:DailyWordEvent)="$user:$day:$english:${event.name}"
internal fun eventScore(answers:String)=answers.take(5).count { it=='1' }*20

@Composable
internal fun DailyWordEventScreen(event:DailyWordEvent,user:String,archiveDay:String?=null,special:SpecialDayWindow?=null,
    exitLabel:String=sh("Etkinliklere dön","Back to events"),onExit:()->Unit) {
    val context=LocalContext.current
    val english=SonHarfUiState.isEnglish
    val day=remember(archiveDay) { archiveDay ?: dailyEventDay() }
    val prefs=remember { context.getSharedPreferences("daily_word_events_v1",0) }
    val seed=special?.let { "${it.event.id}:${it.date}:$english" } ?: "$day:$english:${event.name}"
    val key=special?.let { specialEventProgressKey(user,english,it) } ?: (eventProgressKey(user,day,english,event) + if(archiveDay!=null) ":practice" else "")
    val versionKey = "$user:$day:$english:deck_version"
    val deckVersion = remember(user, day, english) {
        val pinned = prefs.getInt(versionKey, 0).takeIf { it == 1 || it == 2 }
        val legacyProgress = DailyWordEvent.entries.any { mode ->
            val oldKey = eventProgressKey(user, day, english, mode)
            !prefs.getString(oldKey, null).isNullOrEmpty() ||
                !prefs.getString("$oldKey:practice", null).isNullOrEmpty()
        }
        dailyDeckVersion(day, pinned, legacyProgress)
    }
    val words=remember(key, deckVersion) { special?.event?.words(english) ?: dailyEventWords(day,english,event,deckVersion) }
    val journal=remember(context,user,english){ LearningJournal(context,user,english) }
    var saved by remember(key){ mutableStateOf(journal.entries().map { it.word }.toSet()) }
    var answers by remember(key) { mutableStateOf(prefs.getString(key,"").orEmpty().take(5)) }
    var round by remember(key) { mutableIntStateOf(answers.length) }
    var picked by remember(key,round) { mutableStateOf<List<Int>>(emptyList()) }
    var feedback by remember(key,round) { mutableStateOf<Boolean?>(null) }
    var countdown by remember(key,round) { mutableIntStateOf(if(event==DailyWordEvent.MEMORY)4 else 0) }
    BackHandler(onBack=onExit)
    LaunchedEffect(key,round) { while(countdown>0) { delay(1_000);countdown-- } }
    val word=words.getOrNull(round)
    val missing=remember(key,round) { if(word==null)0 else Random((seed+round).hashCode()).nextInt(word.word.length) }
    val letters=remember(key,round) {
        if(word==null)emptyList() else if(event==DailyWordEvent.MISSING) {
            val alphabet=if(english)"ABCDEFGHIJKLMNOPQRSTUVWXYZ" else "ABCÇDEFGĞHIİJKLMNOÖPRSŞTUÜVYZ"
            (alphabet.filter { it!=word.word[missing] }.toList().shuffled(Random((seed+round).hashCode())).take(3)+word.word[missing]).shuffled(Random((seed+round+"options").hashCode()))
        } else word.word.toList().shuffled(Random((seed+round+"letters").hashCode())).let { if(it.joinToString("")==word.word)it.drop(1)+it.first() else it }
    }
    val answer=picked.joinToString("") { letters[it].toString() }
    val revealed=event==DailyWordEvent.MEMORY && countdown>0
    val art = when(event) {
        DailyWordEvent.MISSING -> PlayPath.MISSING.art
        DailyWordEvent.MEMORY -> PlayPath.MEMORY.art
        DailyWordEvent.MIX -> PlayPath.MIX.art
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(LobbyPalette.Ground)) {
        val paneHeight = maxHeight
        val sceneHeight = (paneHeight * .34f).coerceIn(178.dp, 286.dp)
        HallArt(art, Modifier.matchParentSize(), LobbyPalette.Ground, centreAlpha=.92f, edgeAlpha=.79f)
        // A bounded minimum fills taller phones; the very same layout scrolls on short
        // displays and with large type. No letter or confirmation button is covered.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .heightIn(min=paneHeight).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            MainScreenHeader(special?.event?.title(english) ?: dailyEventTitle(event),if(special!=null) sh("Özel gün · Ücretsiz alıştırma","Special day · Free practice") else archiveDay?.let { sh("$it · Alıştırma","$it · Practice") } ?: sh("Günün 5 bulmacası","Today's 5 puzzles"),onBack=onExit)
            if(word==null) {
                LobbyCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Text(sh("Tur tamamlandı!","Round complete!"),fontSize=24.sp,fontWeight=FontWeight.Bold)
                        Text("${eventScore(answers)} / 100",fontSize=36.sp,fontWeight=FontWeight.Black,color=LobbyPalette.Accent)
                        Text(if(special!=null) sh("Özel gün alıştırması tamamlandı. Kelimelerini defterinden tekrar edebilirsin.","Special day practice complete. Review words in your journal.") else if (archiveDay == null) sh("Yarın 5 yeni bulmacayla tekrar oyna.","Come back tomorrow for 5 new puzzles.") else sh("Arşiv alıştırması tamamlandı.","Archive practice complete."),textAlign=TextAlign.Center,color=LobbyPalette.Muted)
                    }
                }
                Spacer(Modifier.weight(1f))
                if(archiveDay==null && special==null) ShareScoreButton(dailyEventTitle(event), "${eventScore(answers)} / 100", day)
                Button(onClick=onExit,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text(exitLabel) }
            } else {
                LobbyCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal=14.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Text("${round+1} / 5",color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
                            Text(sh("${eventScore(answers)} puan","${eventScore(answers)} points"),color=LobbyPalette.Accent,fontWeight=FontWeight.Black)
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            repeat(5) { index ->
                                val mark = answers.getOrNull(index)
                                val color = when(mark) {
                                    '1' -> LobbyPalette.SuccessText
                                    '0' -> LobbyPalette.ErrorText
                                    else -> if(index==round) LobbyPalette.Gold else LobbyPalette.Line
                                }
                                Box(Modifier.weight(1f).height(9.dp).clip(RoundedCornerShape(5.dp)).background(color)
                                    .semantics {
                                        contentDescription=when(mark) {
                                            '1' -> sh("Bulmaca ${index+1}: doğru","Puzzle ${index+1}: correct")
                                            '0' -> sh("Bulmaca ${index+1}: yanlış","Puzzle ${index+1}: incorrect")
                                            else -> if(index==round) sh("Bulmaca ${index+1}: sırada","Puzzle ${index+1}: current") else sh("Bulmaca ${index+1}: bekliyor","Puzzle ${index+1}: pending")
                                        }
                                    })
                            }
                        }
                    }
                }
                Text(dailyEventHint(event),fontSize=16.sp,color=LobbyPalette.Ink,fontWeight=FontWeight.Medium)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF152322)).border(1.dp,Color(0xFFD5BA79),RoundedCornerShape(20.dp))) {
                    HallArt(art, Modifier.matchParentSize(), centreAlpha=.47f, edgeAlpha=.08f)
                    HallStrike(feedback, feedback==true, Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth().heightIn(min=sceneHeight).padding(14.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom) {
                        // Leave the top of the illustrated chamber visible, and put clue
                        // and word in a readable material panel instead of covering all art.
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xC009171D),Color(0xE009171D))))
                            .padding(horizontal=10.dp,vertical=12.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            if(event!=DailyWordEvent.MEMORY) Text(word.clue,color=Color.White,
                                fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                            val glyphs=when {
                                revealed -> word.word
                                event==DailyWordEvent.MISSING -> word.word.mapIndexed { i,c ->
                                    if(i==missing) (answer.firstOrNull() ?: '_') else c
                                }.joinToString("")
                                else -> answer.padEnd(word.word.length,'_')
                            }
                            DuelLetterRack(glyphs,Modifier.fillMaxWidth().height(56.dp),48.dp)
                            if(revealed) {
                                Text("$countdown",fontSize=24.sp,color=Color(0xFFFFE1A9),fontWeight=FontWeight.Black)
                                LinearProgressIndicator(progress={countdown/4f},modifier=Modifier.fillMaxWidth(),
                                    color=Color(0xFFFFD486),trackColor=Color(0xFF445051))
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if(!revealed) {
                    LobbyCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            if(feedback==null) {
                                Text(sh("Harfler","Letters"),color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
                            }
                            if(feedback==null) letters.indices.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                    row.forEach { i ->
                                        OutlinedButton(onClick={
                                            SonHarfSoundFx.tileLand()
                                            picked=if(event==DailyWordEvent.MISSING)listOf(i) else picked+i
                                        },enabled=i !in picked,
                                            modifier=Modifier.weight(1f).heightIn(min=56.dp).semantics {
                                                contentDescription=sh("Harf seç: ${letters[i]}","Select letter: ${letters[i]}")
                                            },contentPadding=PaddingValues(4.dp),shape=RoundedCornerShape(13.dp),
                                            border=androidx.compose.foundation.BorderStroke(1.dp,LobbyPalette.Line)) {
                                            if(i in picked) Text(letters[i].toString(),color=LobbyPalette.Muted,fontSize=23.sp,fontWeight=FontWeight.Bold)
                                            else DuelDie(letters[i].toString(),Color(0xFFFFEDB9),Color(0xFF37200B),Modifier.size(46.dp),gold=true,large=true,description="")
                                        }
                                    }
                                    repeat(4-row.size){Spacer(Modifier.weight(1f))}
                                }
                            }
                            if(event==DailyWordEvent.MISSING && answer.isNotEmpty() && feedback==null)Text(sh("Seçimin: $answer","Your choice: $answer"),color=LobbyPalette.Ink)
                            if(feedback==null) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(onClick={SonHarfSoundFx.puzzleTap();picked=emptyList()},modifier=Modifier.weight(1f).heightIn(min=52.dp),enabled=picked.isNotEmpty()) { Text(sh("Sil","Clear")) }
                                    Button(onClick={
                                        val correct=answer==if(event==DailyWordEvent.MISSING)word.word[missing].toString() else word.word
                                        if (feedback != null) return@Button
                                        if (correct) SonHarfSoundFx.dailyPuzzleSolved() else SonHarfSoundFx.puzzleError()
                                        feedback=correct;answers+=(if(correct)"1" else "0");prefs.edit().putString(key,answers).apply {
                                            if(special==null) putInt(versionKey,deckVersion)
                                        }.apply()
                                    },enabled=answer.length==(if(event==DailyWordEvent.MISSING)1 else word.word.length),modifier=Modifier.weight(1f).heightIn(min=52.dp)) { Text(sh("Kontrol et","Check")) }
                                }
                            } else {
                                Text(if(feedback==true)sh("Doğru! +20 puan","Correct! +20 points") else sh("Doğru kelime: ${word.word}","The word was: ${word.word}"),color=if(feedback==true)LobbyPalette.SuccessText else LobbyPalette.ErrorText,fontSize=18.sp,fontWeight=FontWeight.Bold)
                                Text(word.clue,color=LobbyPalette.Muted)
                                OutlinedButton(onClick={ if(journal.add(word.word,word.clue)) saved=journal.entries().map { it.word }.toSet() },enabled=word.word !in saved && saved.size<LEARNING_LIMIT,modifier=Modifier.fillMaxWidth()) { Text(if(word.word in saved)sh("Defterde kayıtlı","Saved in journal") else if(saved.size>=LEARNING_LIMIT)sh("Defter dolu","Journal full")else sh("Kelime defterine ekle","Save to word journal")) }
                                Button(onClick={round=answers.length},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) { Text(if(round==4)sh("Sonucu gör","See result")else sh("Sonraki","Next")) }
                            }
                        }
                    }
                }
            }
        }
    }
}
