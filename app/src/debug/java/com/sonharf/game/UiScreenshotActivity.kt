package com.sonharf.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import java.time.Instant

/** Debug-only host used by CI to render the real production Compose shell for screenshots. */
object ConversationFixture { @Volatile var extra=0 }

object CipherKeyLayout {
    @Volatile var rendered = -1
    @Volatile var callback = -1
    @Volatile var touch = ""
    val bounds=java.util.concurrent.ConcurrentHashMap<String,android.graphics.Rect>()
}

class UiScreenshotActivity : ComponentActivity() {
    override fun dispatchTouchEvent(event:android.view.MotionEvent):Boolean {
        if(intent.getStringExtra("game_stage")=="daily-cipher") {
            CipherKeyLayout.touch += " ${event.actionMasked}@${event.x.toInt()},${event.y.toInt()}"
        }
        return super.dispatchTouchEvent(event)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getStringExtra("review_stage")?.startsWith("home-") == true) {
            com.sonharf.game.data.SharedDictionaryService.attach(this)
        }
        SonHarfUiState.language = if(intent.getStringExtra("qa_language")=="en") "en" else "tr"
        // Read-only result scene; only emulator's debug-only effect setting is changed.
        if(intent.getStringExtra("game_stage")?.startsWith("result-") == true) {
            getSharedPreferences("arena_visuals",MODE_PRIVATE).edit()
                .putBoolean("light",intent.getStringExtra("game_stage")?.contains("light") == true).commit()
        }
        SonHarfCosmetics.restore(this)
        // Local synthetic entitlement only in this debug host. No purchase or server call.
        if (intent.getStringExtra("game_stage") in listOf("premium-board", "arena")) {
            getSharedPreferences("word_siege_mascot_ownership", MODE_PRIVATE).edit()
                .putStringSet("owned", setOf(WordSiegeMascotSkin.ORB.productId)).commit()
            WordSiegeMascotBond(this).skinChoice = WordSiegeMascotSkin.ORB
            SonHarfCosmetics.gameThemeId = null
            WordSiegeBoardSkins.select(this, null)
        }
        if (intent.getBooleanExtra("clear_qa_mascot", false)) {
            getSharedPreferences("word_siege_mascot_ownership", MODE_PRIVATE).edit().clear().commit()
        }
        WordSiegeMascotOwnership.restore(this)
        if (intent.getStringExtra("game_stage") == "sculpted-board") {
            SonHarfCosmetics.gameThemeId = null
            WordSiegeBoardSkins.select(this, null)
            WordSiegeBoardCompanionPreference.setVisible(this, false)
        }
        if(intent.getStringExtra("game_stage")=="tile-match") {
            // Debug-only entitlement preview; never persists or modifies real ownership.
            SonHarfCosmetics.tileSkinId=intent.getStringExtra("tile_review")?.takeIf { it in SiegeTileCollectionIds }
        }
        TickerMotion.enabled = intent.getBooleanExtra("board_motion", false)
        MascotWelcomeTourGate.enabled = false
        if (intent.getStringExtra("review_stage") == "mascot-drag" && intent.getBooleanExtra("reset_mascot_position", false)) {
            getSharedPreferences("mascot_placement", MODE_PRIVATE).edit().remove("qa-drag:x").remove("qa-drag:y").commit()
        }
        if (intent.getStringExtra("game_stage") == "expert") SonHarfCosmetics.gameThemeId = "theme_black"
        if (intent.hasExtra("review_stage")) SonHarfCosmetics.gameThemeId =
            if (intent.getStringExtra("review_stage").orEmpty().contains("dark")) "theme_black" else null
        intent.getStringExtra("theme_review")?.let { theme ->
            SonHarfCosmetics.menuPetrol = theme == "petrol"
            SonHarfCosmetics.gameThemeId = when (theme) {
                "black" -> "theme_black"
                "walnut" -> WALNUT_IVORY_THEME_ID
                "aurora" -> "theme_aurora"
                "neon" -> "theme_neon"
                "blue-white" -> "theme_monster_blue"
                else -> null
            }
            android.util.Log.i("ThemeQA", "theme=$theme dark=${SonHarfTheme.IsDark} active=${SonHarfCosmetics.activeThemeId}")
        }
        setContent {
            val statusBarBackground = SonHarfTheme.Background
            SideEffect { applyThemeStatusBar(window, statusBarBackground) }
            SonHarfMaterialTheme {
            if (intent.hasExtra("review_stage")) EntryAndStoreReview(intent.getStringExtra("review_stage").orEmpty())
            else if (intent.hasExtra("game_stage")) GameStageFixture(intent.getStringExtra("game_stage").orEmpty())
            else if (intent.getBooleanExtra("walnut_ivory_board", false)) WalnutIvoryScreenshotFixture()
            else PremiumUnifiedProApp(onSignedOut = {})
            }
        }
    }
}

/** Debug-only seeded state; production board and rack composables render every pixel. */
@Composable
private fun WalnutIvoryScreenshotFixture() {
    val board = List(WordSiegeBoardSpec.CellCount) { index ->
        WordSiegeCellDto(bonus = WordSiegeBoardSpec.bonusAt(index))
    }.toMutableList().apply {
        this[95] = WordSiegeCellDto(letter = "K", owner = 2)
        this[96] = WordSiegeCellDto(letter = "A", owner = 2)
        this[97] = WordSiegeCellDto(letter = "L", owner = 2)
        this[110] = WordSiegeCellDto(letter = "M", owner = 1)
        this[111] = WordSiegeCellDto(letter = "E", owner = 1)
        this[125] = WordSiegeCellDto(letter = "İ", owner = 1)
        this[126] = WordSiegeCellDto(letter = "R", owner = 2)
    }
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF2EEE6)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("KELİME TAHTI", color = WordSiegeWalnutIvory.ink, fontSize = 23.sp, fontWeight = FontWeight.Black)
        Text("CEVİZ & FİLDİŞİ  ·  KELİME KUŞATMASI", color = WordSiegeWalnutIvory.secondaryInk, fontSize = 11.sp)
        WordSiegePracticeBoard(
            board = board,
            rack = "KALEMİR",
            placements = mapOf(112 to 2),
            myOwner = 1,
            enabled = true,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            onCell = {},
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            "KALEMİR".forEachIndexed { index, letter ->
                WordSiegePracticeRackTile(
                    letter = letter,
                    selected = index == 2,
                    used = index == 2,
                    enabled = true,
                    modifier = Modifier.weight(1f),
                    onClick = {},
                )
            }
        }
        Text("YEŞİL  ·  SEN      KIRMIZI  ·  RAKİP", color = WordSiegeWalnutIvory.secondaryInk, fontSize = 11.sp)
    }
}

/** Seeded debug-only data; these are the same composables used by the live screens. */
@Composable private fun GameStageFixture(stage:String) {
 val now=Instant.parse("2026-10-02T09:34:00Z").toEpochMilli()
 val event=AtelierTournament(serverTime="2026-10-02T09:34:00Z",nextStart="2026-10-02T11:00:00Z",eventStart="2026-10-02T09:00:00Z",active=false)
 val players=listOf(ThroneRow(1,"preview-1","Ümit",1189,gender="erkek"),ThroneRow(2,"preview-2","Selin",357,gender="kadın"),ThroneRow(3,"preview-3","Arda",120,gender="erkek"))
 val me=ProfileDto("preview-1","Ümit",gender="erkek",rating=617)
 when(stage) {
  "navigation-scenarios" -> {
      // Only the debug APK has this activity. Never claim a live reward or open a live room here.
      var phase by remember { mutableStateOf(0) }
      val pending=TurnTarget("series","test-room")
      val queue=when(phase) {
          0 -> HomeQueue(listOf(pending),1)
          1 -> HomeQueue(invites=1)
          2 -> HomeQueue(listOf(pending,TurnTarget("son_harf","test-two")))
          else -> HomeQueue()
      }
      val goal=com.sonharf.game.data.UnifiedMissionDto("daily_featured","daily","2027-01-02",
          "Atölye · Günün yarışını tamamla","Workshop · Finish the daily race","atelier",1,
          if(phase>=4)1 else 0,5,phase>=4,false,20)
      Box(Modifier.fillMaxSize().background(LobbyBrand.NavBar).statusBarsPadding().navigationBarsPadding()) {
          if(phase==5) Text("QA passed",color=Color.White) else
          LobbyHall(1240,1,{},{},{},{},{ check(phase==2); phase++ },menu={},companion={},podium={},
              queue=queue,mission=goal,goalPath=missionPath(goal,listOf(goal)),
              onResume={check(it==pending && phase==0); phase++},
              onInvites={check(phase==1);phase++},
              onChoose={check(it==PlayPath.ATELIER && phase==3);phase++},
              onProgress={check(phase==4);phase++})
      }
  }
  "kale-atelier" -> KelimeAtolyesiScreen(onExit = {})
  "practice-gallery" -> PracticeWarScreen(CircuitMode.CLUBS){}
  "fort-playable" -> {
    val game=remember { PracticeWar("clubs","tr",setOf("kal","kale"),listOf("kaleauu")).also { it.begin(0) } }
    var typed by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(game.view()) }
    var note by remember { mutableStateOf("") }
    var slot by remember { mutableIntStateOf(1) }
    var repair by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding()) {
        CircuitMatch(state,"cpu0",3500L,typed,slot,repair,false,note,
          onWord={ typed=it }, onTarget={slot=it}, onDefense={repair=it},onSubmit={
            val problem=game.submit(typed,slot,repair,3500L)
            note=problem?:"Kaydedildi"
            if(problem==null) typed=""
            state=game.view()
          })
    }
  }
  "circuit-castle-motion" -> CircuitCastleMotionReview()
  "forge-model" -> Box(Modifier.fillMaxSize().background(CircuitBackground).statusBarsPadding().navigationBarsPadding()) {
      PressModelPreview {}
  }
  "circuit-mind", "circuit-castles", "circuit-final", "circuit-result", "circuit-obi" -> CircuitReview(stage)
  "workshop-ai" -> WorkshopAiScreen(onBack = {})
  // Only the rack is seeded; production AI, canonical dictionary, actual clock and UI are unchanged.
  "workshop-ai-repeat" -> WorkshopAiScreen(onBack = {}, rackFactory = { _, _ -> "masakil" })
  "learning" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) { LearningJournalScreen("qa-learning",onBack={}) }
  "result-light-win", "result-light-lose", "result-full-win" -> {
      val won=stage.endsWith("win")
      MatchResultScreen(won=won,title=if(won)sh("Zafer","Victory") else sh("Yenilgi","Defeat"),
          subtitle=sh("Test maçı","QA match"),mine=ResultScore(sh("Sen","You"),if(won) "2" else "1"),
          rival=ResultScore(sh("Rakip","Rival"),if(won) "1" else "2"),
          primaryLabel=sh("Yeniden oyna","Play again"),onPrimary={},secondaryLabel=sh("Çık","Exit"),onSecondary={},lastLetter=true)
  }
  "daily-missing", "daily-shuffle", "daily-memory" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
      val mode=when(stage) {
          "daily-missing" -> DailyWordEvent.MISSING
          "daily-memory" -> DailyWordEvent.MEMORY
          else -> DailyWordEvent.MIX
      }
      DailyWordEventScreen(mode,"qa-premium-daily",archiveDay="2027-01-02",onExit={})
  }
  "special-day" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) { DailyWordEventScreen(DailyWordEvent.MIX,"qa-learning",special=SpecialDayWindow(specialDayCatalog.first(),java.time.LocalDate.parse("2027-01-01")),onExit={}) }
  "conversation-world","conversation-club" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
      val world=stage=="conversation-world"
      val room=if(world) ConversationRoom() else ConversationRoom("test-club","Boğaz Muhafızları")
      ConversationPage(room,"me",{},fetch={
          (40+ConversationFixture.extra downTo 1).map { i ->
              ConversationLine("line-$i",if(i%3==0)"me" else "guest","Deniz",
                  (if(world)"Dünya" else "Kulüp")+" mesajı $i",Instant.ofEpochSecond(1798400000L+i*60).toString())
          }
      },send={_,_->error("fixture")},moderate={_,_->error("fixture")})
  }
  "daily-cipher" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
      var guess by remember { mutableStateOf("") }
      var notice by remember { mutableStateOf("") }
      var status by remember { mutableStateOf(DailyCipherStatusDto("2026-12-28","tr")) }
      SideEffect { CipherKeyLayout.rendered=guess.length }
      DailyCipherContent(status,guess,false,notice,{},onGuess={CipherKeyLayout.callback=it.length;guess=it},onSubmit={
          if(guess.length==5) {
              status=status.copy(attempts=status.attempts+1,guesses=status.guesses+guess,feedbacks=status.feedbacks+"XYGXX")
              guess="";notice="Deneme kaydedildi"
          }
      },onRetry={},keyDecoration={ key ->
          Modifier.onGloballyPositioned { coordinates ->
              val p=coordinates.positionInWindow()
              val x=p.x.toInt()
              val y=p.y.toInt()
              CipherKeyLayout.bounds[key]=android.graphics.Rect(x,y,x+coordinates.size.width,y+coordinates.size.height)
          }
      })
  }
  "events-calendar" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) { EventsCalendarScreen(onBack={},onAtelier={},onThrone={}) }
  "profile-theme" -> Column(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
      MainScreenHeader(sh("Profil","Profile"),"")
      ProfileHero(me,"Bronz Lig",617,64,LobbyPalette.Ink,false,{}, {})
  }
  "weekly-report" -> Column(Modifier.fillMaxSize().background(LobbyPalette.Paper).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
      Text(sh("Haftalık Performans","Weekly Performance"),color=LobbyPalette.Ink,fontWeight=FontWeight.Bold,fontSize=22.sp)
      WeeklyModeLine("Son Harf",WeeklyModeReport(WeeklyPeriod(10,7),WeeklyPeriod(8,4),false))
      WorkshopReportLine(AtelierPersonalReport(listOf(AtelierDurationReport(60,AtelierReportPeriod(3,28,300,230),AtelierReportPeriod(2,18,240,190)))))
      ArenaReportLines(ArenaPersonalReport(listOf(ArenaReportMode("mind",WeeklyPeriod(4,3),WeeklyPeriod(2,1)),ArenaReportMode("clubs",WeeklyPeriod(2,1),WeeklyPeriod(1,0)))))
  }
  "social-search" -> Column(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
      MainScreenHeader("Arkadaşlar","")
      Text("Oyuncu bul",color=LobbyPalette.Ink,fontWeight=FontWeight.Bold)
      SocialPlayerSearchField("Selin"){}
  }
  "chat-theme" -> Column(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding().padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
      MascotChatHeader({})
      MascotMessageBubble(MascotChatMessage(1L,"Merhaba! Kelime defterinde yeni bir kelime keşfedelim mi?",true))
      MascotMessageBubble(MascotChatMessage(2L,"Bugün bir yeni kelime öğrenmek istiyorum.",false))
      ChatComposer("Bir ipucu verir misin?",{},true,{},true)
  }
  "missions-theme" -> Box(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding()) {
      MainRetentionScreen(OnlineGameBackend(),onBack={},onPlay={},onDailyChallenge={})
  }
  "tile-materials" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
     Text("3B taş materyalleri",color=SonHarfTheme.TextPrimary,fontWeight=FontWeight.Black,fontSize=20.sp)
     listOf(Triple("board_river_valley","Nehir Vadisi","River Valley"),Triple("board_frost_citadel","Buz Kalesi","Frost Citadel"),Triple("board_obsidian","Obsidyen","Obsidian")).forEach { (id,tr,en)->
         Text(tr,color=SonHarfTheme.TextPrimary,fontWeight=FontWeight.Bold)
         StoreProductPreview(ShopItemDto(id,"board_skin",tr,en,diamondPrice=0),Modifier.fillMaxWidth().height(144.dp),expanded=true)
     }
  }
  "club-prestige" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().padding(12.dp)) {
      ClubProfilePrestigeCard(MyClubDto("club-fixture","Kuzey Kalesi","KK",memberCount=10),ClubEmblem("club-fixture","castle","forest"),ClubThroneState("w","w","end","now","club-fixture",ClubThroneOwner("club-fixture","Kuzey Kalesi"),"crowned")){}
  }
  "guild-76" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
      ClubKeepCard(0,"shield","gold")
      PersonalVillage("fixture","guild-76",0,listOf(100L,200L,300L))
  }
  "press-76" -> WorkshopAiScreen(onBack = {},rackFactory = { _, _ -> "kalemir" })
  "personal-village" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp)) {
      PersonalVillage("fixture","village",100,listOf(50L,100L))
  }
  "club-keep" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp)) { ClubKeepCard(1,"castle","forest") }
  "club-season" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp)) {
      val standings=listOf(
          ClubThroneStanding("club-fixture","Kuzey Kalesi","KK",8,5,1,"castle","forest"),
          ClubThroneStanding("club-fixture-2","Ay Işığı","AI",6,4,2,"moon","gold"),
          ClubThroneStanding("club-fixture-3","Akıncılar","AK",5,3,3,"shield","gold"))
      val own=ClubThroneStanding("club-fixture-4","Yıldız Muhafızları","YM",4,2,4,"shield","gold")
      CircuitClubSeasonCard(ClubSeasonState("2026-12-28",2,"2027-01-25T00:00:00+03:00",own.clubId,own,standings,
          listOf(ClubSeasonChampion("2026-11-30","club-fixture","Kuzey Kalesi","KK",9,7,"crowned","castle","forest"))),false)
  }
  "club-war-map" -> {
      var current by remember { mutableStateOf(CircuitWarMap("2026-09-28","2026-10-04T21:00:00Z",List(9){CircuitRegion(it)})) }
      var selected by remember { mutableIntStateOf(4) }
      LaunchedEffect(Unit) {
          delay(1600)
          current=current.copy(regions=current.regions.map { if(it.region==4)CircuitRegion(4,"club-fixture","Kuzey Kalesi","castle","forest")else it })
      }
      Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp)) {
          CircuitWarMapCard(current,selected){selected=it}
      }
  }
  "tile-collections" -> Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
     Text("3B harf taşı koleksiyonları",color=SonHarfTheme.TextPrimary,fontWeight=FontWeight.Black,fontSize=20.sp)
     listOf(Triple("tile_walnut","Usta Ceviz","Crafted Walnut"),Triple("tile_porcelain","Saray Porseleni","Palace Porcelain"),Triple("tile_lapis","Lacivert Mücevher","Lapis Jewel")).forEach { (id,tr,en)->
         Text(tr,color=SonHarfTheme.TextPrimary,fontWeight=FontWeight.Bold)
         StoreProductPreview(ShopItemDto(id,"tile_skin",tr,en,diamondPrice=1400),Modifier.fillMaxWidth().height(110.dp),expanded=true)
     }
  }
  "premium-board", "tile-match" -> PremiumSiegeReview()
  "critical-review" -> Column(Modifier.fillMaxSize().background(LobbyPalette.Ground).statusBarsPadding().navigationBarsPadding(),
      verticalArrangement=Arrangement.SpaceEvenly,horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally) {
      Text("Kritik hamle",color=LobbyPalette.Ink)
      for(mine in listOf(true,false)) {
          // Freeze the effect midway for a reproducible frame. Real match timing remains untouched.
          Column(Modifier.fillMaxWidth().height(210.dp).background(LobbyPalette.Paper)
              .duelEdgeImpact(mine,if(mine)Color(0xFFE0A82E) else Color(0xFFD0514A)){.46f}
              .padding(12.dp),horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally) {
              Box(Modifier.fillMaxWidth().height(55.dp)) {
                  PremierLastWordCard("tr","DENİZCİ",mine,1,false,null)
              }
              PremierTargetCard("tr","İ","classic",2,90.dp,active=!mine)
          }
      }
  }
  "sculpted-board" -> SculptedSiegeReview()
  "fallback"->FallbackRuntimeFixture()
  "hall" -> {
      var pressed by remember { mutableStateOf("") }
      Column(Modifier.fillMaxSize().background(LobbyBrand.NavBar).statusBarsPadding()) {
          Box(Modifier.weight(1f)) {
              LobbyHall(1240,0,{pressed="shop"},{},{},{},{},
                  menu={Text("☰",color=Color.White,modifier=Modifier.padding(12.dp),fontSize=24.sp)},companion={},
                  podium={ WeeklyHallPanel(listOf(HallScore("Deniz",920),HallScore("Ece",785),HallScore("Bora",680)),
                      listOf(HallScore("Kuzey",4300),HallScore("Anka",3270),HallScore("Efeler",2980)),650L,false,
                      {pressed="solo"},{pressed="team"}) })
              if(pressed.isNotEmpty()) Text(pressed,color=Color.White)
          }
          LobbyBottomBar(0) { pressed="nav$it" }
      }
  }
  "entry" -> EntryReview()
  "google-return" -> GoogleReturnReview()
  "third-round" -> DuelReview(expert = false, clock = true)
  "arena", "expert" -> DuelReview(expert = stage == "expert")
  "compact" -> androidx.compose.foundation.layout.Box(
      Modifier.fillMaxSize().background(Color(0xFF0C2737)),
      contentAlignment=androidx.compose.ui.Alignment.Center,
  ) {
      androidx.compose.foundation.layout.Box(Modifier.size(320.dp, 604.dp)) {
          DuelReview(expert=false, compact=true)
      }
  }

  "critical" -> DuelReview(expert=true, critical=true)
  "obi-materials" -> ObiMaterialsReview()
  "obi" -> androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(Color(0xFF0C2737))) { ObiShowcase("tr") {} }
  "search"->PremierSearching("tr",me,{})
  "duel"->PremierLobby("tr",me,"",false,{}, {}, {})
  "versus"->PremierVsScreen("tr",me,null,GameRoomDto("preview","PREVIEW","preview-1",status="playing",isBot=true,botName="Selin"))
  else->Column(Modifier.fillMaxSize().background(SonHarfTheme.Background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
   when(stage) {
    "throne","throne-vacant" -> {
      val owner=if(stage=="throne")ClubThroneOwner("preview-club","Kuzey Kalesi","KK",4,3,"2026-09-21","castle","forest")else null
      ClubThroneCard(ClubThroneState("2026-09-28","2026-09-21","2026-10-04T21:00:00Z","2026-10-02T09:34:00Z",
       myClubId=if(owner!=null)"preview-club"else null,owner=owner,state=if(owner!=null)"crowned"else "contested",
       standings=if(owner!=null)listOf(ClubThroneStanding("preview-club","Kuzey Kalesi","KK",2,2,1L,"bolt","ocean"))else emptyList(),
       history=if(owner!=null)listOf(ClubThroneHistory("2026-09-21","preview-club","Kuzey Kalesi","KK",4,3,"crowned","castle","forest"))else emptyList()),false,now,{})
    }
    "atelier"->{AtelierTournamentPanel(event,false,onJoin={});AtelierLobby(true,null,false,false,null,null,false,180,{}, {}, {}, {}, {})}
    else->{PremiumOtherGames({},{});TournamentHomeStage(event,now,onOpen={});GameWeeklyPodium(players)}
   }
  }
 }
}


/** Production live-board layout with synthetic profiles and no mutable backend connection. */
@Composable private fun PremiumSiegeReview() {
    val board = List(225) { WordSiegeCellDto(bonus = WordSiegeBoardSpec.bonusAt(it)) }.toMutableList().apply {
        "KALEM".forEachIndexed { i, c -> this[110 + i] = WordSiegeCellDto(letter = c.toString(), owner = 1) }
        "ARMA".forEachIndexed { i, c -> this[95 + i * 15] = WordSiegeCellDto(letter = c.toString(), owner = 2) }
    }
    val game = WordSiegeGameDto("00000000-0000-0000-0000-000000000321", "preview-1", "preview-2",
        status = "playing", currentPlayerId = "preview-1", board = board, playerOneRack = "KALEMİR",
        playerOneWordScore = 24, playerOneAreaScore = 5, playerTwoWordScore = 20, playerTwoAreaScore = 8,
        bag = "A".repeat(78))
    WordSiegePanMatch(game, "preview-1", mapOf("preview-1" to ProfileDto("preview-1", "Ümit"),
        "preview-2" to ProfileDto("preview-2", "Selin")), emptyList(), emptyMap(), null, false, null,
        {}, {}, {}, {}, {}, {}, {}, {}, {})
}

/** Real production fallback timer; only rival arrival is seeded at 32 seconds. No account writes. */
@Composable private fun FallbackRuntimeFixture() {
    var rivalArrived by remember { mutableStateOf(false) }
    // The AI match shows from 15 s until the rival arrives; a wide window keeps slow emulator dumps inside it.
    LaunchedEffect(Unit) { delay(32_000); rivalArrived=true }
    val game=WordSiegeGameDto("00000000-0000-0000-0000-000000000123","preview-1",
        playerTwoId=if(rivalArrived) "preview-2" else null,status=if(rivalArrived) "playing" else "waiting",
        currentPlayerId="preview-1",board=List(225) { WordSiegeCellDto() },playerOneRack="KALEMİR")
    WordSiegePanMatch(game,"preview-1",mapOf("preview-1" to ProfileDto("preview-1","Ümit"),"preview-2" to ProfileDto("preview-2","Selin")),
        emptyList(),emptyMap(),null,false,null,{}, {}, {}, {}, {}, {}, {}, {}, {})
}
