package com.sonharf.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Brand stage stays high-contrast; every owned theme has its own material tint. */
internal data class LobbyStageColors(val sky:Color,val grid:Color,val band:Color,val nav:Color,val chip:Color)
internal fun lobbyStageColors(id:String?, petrol:Boolean):LobbyStageColors = when {
    id in BlackGameThemeIds -> LobbyStageColors(Color(0xFF343B43),Color(0xFF636D79),Color(0xFF1C222A),Color(0xFF101419),Color(0xFF3D4854))
    id==WALNUT_IVORY_THEME_ID -> LobbyStageColors(Color(0xFF68482F),Color(0xFFC8A879),Color(0xFF4A3020),Color(0xFF302016),Color(0xFF714A2E))
    id=="theme_neon" -> LobbyStageColors(Color(0xFF3F305B),Color(0xFF79639D),Color(0xFF29203D),Color(0xFF171226),Color(0xFF594376))
    id=="theme_aurora" -> LobbyStageColors(Color(0xFF234659),Color(0xFF56868C),Color(0xFF183447),Color(0xFF101D2A),Color(0xFF365D68))
    id=="theme_monster_blue" -> LobbyStageColors(Color(0xFF325F84),Color(0xFF8DAFC8),Color(0xFF1C415E),Color(0xFF132D43),Color(0xFF365E80))
    petrol -> LobbyStageColors(Color(0xFF14596A),Color(0xFF2A7486),Color(0xFF0D3C48),Color(0xFF0B323C),Color(0xFF1F7489))
    else -> LobbyStageColors(Color(0xFF45576C),Color(0xFF8196AA),Color(0xFF2A3848),Color(0xFF1D2936),Color(0xFF415972))
}
internal object LobbyBrand {
    private val stage get()=lobbyStageColors(SonHarfCosmetics.activeThemeId,SonHarfCosmetics.petrolMenus)
    val Sky get() = stage.sky
    val Grid get() = stage.grid
    val Band get() = stage.band
    val NavBar get() = stage.nav
    val Chip get() = stage.chip
    val Play = Color(0xFF2E8B45)      // the logo's green tiles
    val PlayEdge = Color(0xFF1D5E2D)
    val Games = Color(0xFFC9372C)     // the logo's red tiles
    val GamesEdge = Color(0xFF8A2119)
    val Gold = Color(0xFFF2C14E)
}

/** Dedicated game stage. Account, progression and event details open on demand. */
@Composable
internal fun HomeLobbyScreen(
    backend: OnlineGameBackend,
    isPro: Boolean,
    onProfile: () -> Unit,
    onShop: () -> Unit,
    onPro: () -> Unit,
    onSettings: () -> Unit,
    onNewGame: () -> Unit,
    onMyGames: () -> Unit,
    onFriends: () -> Unit,
    onEvents: () -> Unit,
    onWorkshop: () -> Unit,
    onLastLetter: () -> Unit,
    gameLanguage: String,
    onGameLanguage: (String) -> Unit,
    onGames: () -> Unit,
    onChoose: (PlayPath) -> Unit,
    onResume: (TurnTarget) -> Unit,
    onInvites: () -> Unit,
    onThrone: () -> Unit,
    onStore: () -> Unit,
    socialBadge: Int,
    onClubs: () -> Unit = {},
    onCosmetics: () -> Unit = onShop,
    onMascots: () -> Unit = onShop,
    onWeekly: () -> Unit = onThrone,
    onClubTable: () -> Unit = onClubs,
    onProgress: () -> Unit = {},
    onVillage: (() -> Unit)? = null,
    onWorldChat: (() -> Unit)? = null,
) {
    val me = backend.currentUserId()
    var profile by remember(me) { mutableStateOf<ProfileDto?>(OwnProfile.snapshot()?.takeIf { it.id == me }) }
    var goals by remember(me) { mutableStateOf<List<UnifiedMissionDto>>(emptyList()) }
    var queue by remember(me) { mutableStateOf(HomeQueue()) }
    var waitingForMe by remember(me) { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var leagueInfo by remember { mutableStateOf(false) }
    var guide by remember { mutableStateOf<LobbyGuideTopic?>(null) }
    var adminOpen by remember { mutableStateOf(false) }
    // The admin list loads once; the menu entry appears only for admins.
    LaunchedEffect(Unit) { AdminRoster.refresh() }
    val foreground = rememberAppForeground()
    // Eve (earned on the throne podium, automatic for admins) replaces the floating mascot on
    // the home screen while she is switched on: never two mascots at once.
    val lobbyContext = LocalContext.current
    remember { EveOwnership.restore(lobbyContext) }
    LaunchedEffect(me, foreground) { if (foreground) EveOwnership.refresh(lobbyContext, me) }
    val eveHere = EveOwnership.showOnHome(me)
    val workshopStatus = if (GameAvailability.wordWorkshop) rememberWorkshopStatus() else sh("Yakında", "Coming soon")

    LaunchedEffect(me) {
        if (!SupabaseProvider.configured) return@LaunchedEffect
        profile = me?.let { id -> gameRequestResult { backend.getProfile(id) }.getOrNull() }
    }
    // The frame, styles and mascots shown come from this account's server data: whatever another
    // account left on this phone is dropped first, then the real ones are loaded.
    LaunchedEffect(me) {
        if (!SupabaseProvider.configured || me.isNullOrBlank()) return@LaunchedEffect
        AccountCaches.ensureFor(lobbyContext, me)
        gameRequestResult { backend.getEquippedCosmetics() }.onSuccess { SonHarfCosmetics.applyAndPersist(lobbyContext, it) }
        runCatching { WordSiegeMascotOwnership.refresh(lobbyContext) }
    }
    LaunchedEffect(me,foreground) {
        if (!SupabaseProvider.configured || me.isNullOrBlank() || !foreground) return@LaunchedEffect
        while(true) {
            gameRequestResult { backend.getUnifiedMissions() }.onSuccess { goals=it }
            delay(60_000)
        }
    }
    // Keep the turn target even when its notification has already been read.
    LaunchedEffect(me, foreground) {
        if (me == null || !foreground) return@LaunchedEffect
        while (true) {
            coroutineScope {
                val classic = async { if (GameAvailability.wordSiege) gameRequestResult { backend.getWordSiegeGameSummaries("classic", finishedLimit = 0) }.getOrNull() else emptyList() }
                val series = async { if (GameAvailability.wordSiege) gameRequestResult { backend.getWordSiegeGameSummaries("series", finishedLimit = 0) }.getOrNull() else emptyList() }
                val rooms = async { gameRequestResult { backend.getLastLetterRooms() }.getOrNull() }
                val inv1 = async { if (GameAvailability.wordSiege) gameRequestResult { backend.getIncomingWordSiegeInvites().map { "si:${it.id}" } }.getOrDefault(emptyList()) else emptyList() }
                val inv2 = async { gameRequestResult { backend.getIncomingGameInvites().map { "gi:${it.id}" } }.getOrDefault(emptyList()) }
                val rows = matchListRows(classic.await().orEmpty() + series.await().orEmpty(), rooms.await().orEmpty(), me)
                // Each waiting turn is keyed by its deadline, so a new turn in the same game counts again.
                val turns = rows.filter { !it.finished && it.turn == HomeTurn.YOURS }
                queue = HomeQueue(turns.map { TurnTarget(it.kind,it.id) }, inv1.await().size+inv2.await().size)
                val waiting = turns.map { "${it.kind}:${it.id}:${it.date}" } +
                    inv1.await() + inv2.await()
                waitingForMe = SeenBadges.report(myGamesBadgeKey(me), waiting.toSet())
            }
            delay(20_000)
        }
    }

    val p = profile
    val league = ratingLeagueProgress(p?.rating ?: 1000)
    var centre by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        val goal=homeGoal(goals)
        LobbyHall(p?.diamonds,waitingForMe,onShop,onLastLetter,onNewGame,onWorkshop,
            queue=queue, mission=goal, goalPath=goal?.let{missionPath(it,goals)},player=me?:"guest",
            onGames=onGames,onChoose=onChoose,onResume=onResume,onInvites=onInvites,
            onThrone=onThrone,onStore=onStore,onFriends=onFriends,onProgress=onProgress,socialBadge=socialBadge,
            onVillage=onVillage,onWorldChat=onWorldChat,
            onMyGames={
                            me?.let { SeenBadges.markSeen(myGamesBadgeKey(it)) }
                            waitingForMe=0
                            onMyGames()
            },
            menu={
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.background(LobbyBrand.NavBar.copy(alpha=.87f), CircleShape)) {
                        Icon(Icons.Rounded.Menu, sh("Menü", "Menu"), tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {

                        LobbyMenuItem(Icons.Rounded.Groups, sh("Arkadaşlar", "Friends") + if (isPro) "" else " · PRO") { menuOpen = false; onFriends() }
                        LobbyMenuItem(Icons.Rounded.Pets, sh("Maskotlar","Mascots")) { menuOpen = false; onMascots() }
                        LobbyMenuItem(Icons.Rounded.Diamond, "PRO") { menuOpen = false; onPro() }
                        LobbyMenuItem(Icons.Rounded.WorkspacePremium, sh("Ligim", "My league")) { menuOpen = false; leagueInfo = true }
                        LobbyMenuItem(Icons.Rounded.Person, sh("Oyuncu merkezi", "Player centre")) { menuOpen = false; centre = true }
                        LobbyMenuItem(Icons.Rounded.Translate, if (gameLanguage == "en") "Türkçe" else "English") {
                            menuOpen = false
                            onGameLanguage(if (gameLanguage == "en") "tr" else "en")
                        }
                        LobbyMenuItem(Icons.Rounded.Event, sh("Etkinlikler", "Events")) { menuOpen = false; onEvents() }

                        LobbyMenuItem(Icons.Rounded.Settings, sh("Ayarlar", "Settings")) { menuOpen = false; onSettings() }
                        // Only admins see this; every admin action is also checked on the server.
                        if (isAdmin(p?.id)) LobbyMenuItem(Icons.Rounded.AdminPanelSettings, sh("Yönetim Paneli", "Admin Panel")) { menuOpen = false; adminOpen = true }
                        HorizontalDivider()
                        LobbyMenuItem(if(helpOpen)Icons.Rounded.ExpandLess else Icons.Rounded.HelpOutline,
                            sh("Oyun rehberi","How to play")) { helpOpen = !helpOpen }
                        if(helpOpen) lobbyGuideTopics().forEach { topic ->
                            LobbyMenuItem(topic.icon, topic.title) { helpOpen=false;menuOpen = false; guide = topic }
                        }
                    }
                }
            },
            companion={
        if (eveHere && foreground) EveHomeFriend(
            playerName = p?.displayName,
            modifier = Modifier.matchParentSize().padding(start = 2.dp, bottom = 2.dp),
            throneRank = EveOwnership.status?.currentRank ?: -1,
            tournamentLive = workshopStatus.startsWith("Turnuva açık") || workshopStatus.startsWith("Tournament live"),
        )
        // Otherwise owned mascots keep floating over the lobby on the right; they take no row.
        if (!eveHere) WordSiegeMascotCompanion(
            anchors = listOf(Offset(.83f, .70f), Offset(.16f, .58f)),
            mascotSize = 60.dp, positionKey = "home",
            moveId = null, lastMoveMine = false, playerTurn = false,
            modifier = Modifier.matchParentSize(),
            playerName = p?.displayName, playerGender = p?.gender,
            stageY = .5f, greetAloud = true,
        )
            },
            podium={ WeeklyHall(backend,me,foreground,onWeekly,onClubTable) })
        // A brand-new player is welcomed by Obi once, with a practice turn.
        MascotWelcomeTour(playerName = p?.displayName, accountCreatedAt = p?.createdAt, onPlay=onLastLetter)
    }

    if (centre) androidx.compose.ui.window.Dialog(onDismissRequest={centre=false}) {
        Surface(color=LobbyBrand.NavBar,shape=RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical=12.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().padding(start=16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(sh("Oyuncu merkezi","Player centre"),Modifier.weight(1f),color=Color.White,fontWeight=FontWeight.Bold)
                    IconButton(onClick={centre=false}) { Icon(Icons.Rounded.Close,sh("Kapat","Close"),tint=Color.White) }
                }
                HomeSecureAccountBanner(me)
                Box(Modifier.padding(horizontal=12.dp)) { JourneyNext(backend, onProgress, onClubs, onCosmetics, onPro, isPro) }
                HomeEventPanel(onOpenEvents=onEvents,onPlay=onLastLetter)
            }
        }
    }

    if (leagueInfo) AlertDialog(
        onDismissRequest = { leagueInfo = false },
        title = { Text(lobbyLeagueName(league.leagueName) + sh(" Lig", " League"), fontWeight = FontWeight.Black) },
        text = {
            Text(
                if (league.nextAt != null) sh("Puanın ${p?.rating ?: 1000}. ${lobbyLeagueName(league.nextLeagueName)} Lig için ${league.pointsToNext} puan daha kazan. Kazandıkça puan artar, kaybedince azalır.",
                    "Your rating is ${p?.rating ?: 1000}. Earn ${league.pointsToNext} more to reach ${lobbyLeagueName(league.nextLeagueName)} League. Wins raise it, losses lower it.")
                else sh("En üst ligdesin. Puanını korumak için oynamaya devam et.", "You are in the top league. Keep playing to hold your rating."),
            )
        },
        confirmButton = { TextButton(onClick = { leagueInfo = false }) { Text(sh("TAMAM", "OK")) } },
    )
    guide?.let { LobbyGuideDialog(it) { guide = null } }
    if (adminOpen) AdminPanelDialog { adminOpen = false }
}

@Composable
internal fun LobbyHall(balance:Int?,waitingForMe:Int,onShop:()->Unit,onLastLetter:()->Unit,onNewGame:()->Unit,
    onWorkshop:()->Unit,onMyGames:()->Unit,
    menu:@Composable ()->Unit,companion:@Composable BoxScope.()->Unit,podium:@Composable ()->Unit,
    queue:HomeQueue=HomeQueue(),mission:UnifiedMissionDto?=null,goalPath:PlayPath?=null,
    player:String="guest",onGames:()->Unit=onMyGames,onChoose:(PlayPath)->Unit={onGames()},
    onResume:(TurnTarget)->Unit={onMyGames()},onInvites:()->Unit=onMyGames,
    onThrone:()->Unit=onGames,onStore:()->Unit=onShop,onFriends:()->Unit=onGames,
    onProgress:()->Unit=onGames,socialBadge:Int=0,
    onVillage:(()->Unit)?=null,onWorldChat:(()->Unit)?=null) {
    val field=rememberFieldStart()
    val puzzle=rememberPuzzleStep(player)
    Box(Modifier.fillMaxSize().background(LobbyBrand.NavBar),contentAlignment=Alignment.TopCenter) {
        Column(Modifier.widthIn(max=560.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=13.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical=1.dp),
                verticalAlignment=Alignment.CenterVertically) {
                menu()

                Image(rememberArtPainter(R.drawable.kelime_tahti_brand_logo), sh("Kelime Tahtı","Word Throne"),
                    contentScale=ContentScale.Fit, modifier=Modifier.weight(1f).height(64.dp).padding(horizontal=6.dp))
                Surface(onClick = onShop, shape = RoundedCornerShape(50), color = LobbyBrand.NavBar.copy(alpha=.91f)) {
                    Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        HfCoin(24.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(balance?.let { lobbyGrouped(it) } ?: "—", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines=1, overflow=TextOverflow.Ellipsis, modifier=Modifier.widthIn(max=86.dp))
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.AddCircle, sh("Altın al", "Get gold"), tint = LobbyBrand.Gold, modifier = Modifier.size(20.dp))
                    }
                }
            }


            PlayHero(queue,onLastLetter,onResume,onMyGames,onInvites,companion)
            if(mission!=null || GameAvailability.dailyPuzzles) {
                GoalStrip(mission,goalPath,puzzle) {
                    when {
                        mission==null -> onChoose(puzzle.path)
                        mission.ready() || goalPath==null -> onProgress()
                        else -> onChoose(goalPath)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(sh("Hızlı seçim","Quick picks"),Modifier.weight(1f),fontWeight=FontWeight.Bold,
                    fontSize=18.sp,color=Color.White)
                TextButton(onClick=onGames,contentPadding=PaddingValues(horizontal=4.dp)) {
                    Text(sh("Tüm oyunlar","All games"),fontWeight=FontWeight.Bold,color=LobbyBrand.Gold)
                    Icon(Icons.Rounded.ChevronRight,null,tint=LobbyBrand.Gold)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                if(PlayPath.FIELD.available) QuickPlayTile(PlayPath.FIELD.art,PlayPath.FIELD.title,
                    if(field.loading) sh("Açılıyor…","Loading…") else sh("Kaleyi yık","Storm the keep"),!field.loading,field.open)
                if(PlayPath.ATELIER.available) QuickPlayTile(PlayPath.ATELIER.art,sh("Atölye","Workshop"),
                    sh("Kelime üret","Make words"),action=onWorkshop)
                if(PlayPath.SIEGE.available) QuickPlayTile(PlayPath.SIEGE.art,sh("Kuşatma","Siege"),
                    sh("Alan kazan","Take territory"),action=onNewGame)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LobbyBrand.Band)
                .border(1.dp,LobbyBrand.Gold.copy(alpha=.22f),RoundedCornerShape(18.dp))) {
                Row(Modifier.fillMaxWidth()) {
                    HomeLink(Icons.Rounded.SportsEsports,sh("Maçlarım","Matches"),waitingForMe,onMyGames)
                    HomeLink(Icons.Rounded.EmojiEvents,sh("Taht","Throne"),action=onThrone)
                    HomeLink(Icons.Rounded.ShoppingCart,sh("Mağaza","Store"),action=onStore)
                }
                HorizontalDivider(color=LobbyBrand.Gold.copy(alpha=.18f),modifier=Modifier.padding(horizontal=12.dp))
                Row(Modifier.fillMaxWidth()) {
                    HomeLink(Icons.Rounded.Groups,sh("Arkadaşlar","Friends"),socialBadge,onFriends)
                    onWorldChat?.let { HomeLink(Icons.Rounded.Forum,sh("Dünya sohbeti","World chat"),action=it) }
                    onVillage?.let { HomeLink(Icons.Rounded.Cottage,sh("Köyüm","My village"),action=it) }
                }
            }
            podium()
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** Shown to guests only: one tap links Google to this same account, so nothing earned is lost. */
@Composable
private fun HomeSecureAccountBanner(userId: String?) {
    if (!PlayerAccount.googleAvailable) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var guest by remember(userId) { mutableStateOf(PlayerAccount.isGuest()) }
    var linking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    if (!guest && message == null) return
    Surface(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), shape = RoundedCornerShape(18.dp),
        color = LobbyBrand.Band, border = BorderStroke(1.5.dp, LobbyBrand.Gold)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Shield, null, tint = LobbyBrand.Gold, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (guest) sh("Hesabını güvenceye al", "Secure your account") else sh("Hesabın güvende", "Your account is safe"),
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Text(message ?: sh("Altınların, puanın ve ürünlerin kaybolmasın. Telefon değişse de devam et.",
                        "Keep your gold, rating and items, even on a new phone."),
                        color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                }
            }
            if (guest) Button(
                onClick = {
                    if (linking) return@Button
                    linking = true
                    scope.launch {
                        runCatching { PlayerAccount.linkGoogle(context) }
                            .onSuccess { complete ->
                                if (!complete) return@onSuccess
                                guest = PlayerAccount.isGuest()
                                message = sh("Google hesabına bağlandı. İlerlemen artık güvende.", "Linked to Google. Your progress is safe.")
                            }
                            .onFailure { error -> PlayerAccount.friendlyError(error.toString()).takeIf { it.isNotBlank() }?.let { message = it } }
                        linking = false
                    }
                },
                enabled = !linking,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LobbyBrand.Gold, contentColor = LobbyBrand.Band),
            ) { Text(if (linking) sh("BAĞLANIYOR…", "LINKING…") else sh("GOOGLE İLE GÜVENCEYE AL", "SECURE WITH GOOGLE"), fontWeight = FontWeight.Black) }
        }
    }
}

/** Seen-memory key for the My Games badge, per player. */
internal fun myGamesBadgeKey(userId: String) = "my_games:$userId"

/** A faint word-board grid: our own backdrop, the board the game is played on. */
@Composable
internal fun LobbyBoardPattern(modifier: Modifier) {
    Canvas(modifier) {
        val cell = 44.dp.toPx()
        val line = LobbyBrand.Grid.copy(alpha = .35f)
        var x = 0f
        while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx()); x += cell }
        var y = 0f
        while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += cell }
    }
}

@Composable
private fun LobbyMenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label, fontSize = 16.sp) }, onClick = onClick, leadingIcon = { Icon(icon, null) })
}

/** Fixed order, labels and targets throughout the lobby. */
@Composable
internal fun LobbyBottomBar(selected: Int, badges: Map<Int, Int> = emptyMap(), onSelect: (Int) -> Unit) {
    val items = listOf(
        Icons.Rounded.Home to sh("Ana sayfa", "Home"),
        Icons.Rounded.GridView to sh("Oyunlar", "Games"),
        Icons.Rounded.Flag to sh("Görevler", "Goals"),
        Icons.Rounded.Shield to sh("Kulüp", "Club"),
        Icons.Rounded.Person to sh("Profil", "Profile"),
    )
    Row(Modifier.fillMaxWidth().background(LobbyBrand.NavBar).navigationBarsPadding().heightIn(min=62.dp),
        verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { index, (icon, label) ->
            val active = selected == index
            Column(Modifier.weight(1f).selectable(active,role=androidx.compose.ui.semantics.Role.Tab){onSelect(index)}
                .padding(vertical=5.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Box(Modifier.size(50.dp,30.dp).background(if(active) LobbyBrand.Gold.copy(alpha=.19f) else
                        Color.Transparent,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center) {
                        Icon(icon,null,tint=if(active)LobbyBrand.Gold else Color.White,modifier=Modifier.size(24.dp))
                    }
                    CornerNotificationBadge(badges[index] ?: 0, small = true)
                }
                Text(label, color = if (active) LobbyBrand.Gold else Color.White, fontSize = 11.sp,lineHeight=15.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,textAlign=TextAlign.Center)
            }
        }
    }
}

private fun lobbyGrouped(value: Int): String = String.format(java.util.Locale("tr", "TR"), "%,d", value)

private fun lobbyLeagueName(value: String): String = when (value) {
    "BRONZ" -> sh("Bronz", "Bronze")
    "GÜMÜŞ" -> sh("Gümüş", "Silver")
    "ALTIN" -> sh("Altın", "Gold")
    "PLATİN" -> sh("Platin", "Platinum")
    "ELMAS" -> sh("Elmas", "Diamond")
    "EFSANE" -> sh("Efsane", "Legend")
    else -> value
}

internal data class HallScore(val name:String,val score:Long,val mine:Boolean=false)
internal fun rankedHallRows(rows:List<HallScore>):List<HallScore> = rows.filter { it.score > 0L }.take(3)
internal fun podiumGap(rows:List<HallScore>,points:Long):Long? =
    if(rows.size<3 || rows.take(3).any{it.mine} || points>rows[2].score) null else rows[2].score-points+1L

@Composable
private fun WeeklyHall(backend:OnlineGameBackend,me:String?,foreground:Boolean,players:()->Unit,clubs:()->Unit) {
    var people by remember(me){mutableStateOf<List<HallScore>?>(null)}
    var teams by remember(me){mutableStateOf<List<HallScore>?>(null)}
    var points by remember(me){mutableStateOf<Long?>(null)}
    var peopleStale by remember(me){mutableStateOf(false)}
    var teamsStale by remember(me){mutableStateOf(false)}
    var loading by remember(me){mutableStateOf(true)}
    var refresh by remember(me){mutableIntStateOf(0)}
    LaunchedEffect(me,foreground,refresh) {
        if(!foreground) return@LaunchedEffect
        if(!SupabaseProvider.configured || me==null){ loading=false;return@LaunchedEffect }
        while(true) {
            coroutineScope {
                launch {
                    gameRequestResult { backend.getWeeklyTopV210(3) }
                        .onSuccess { rows -> people=rankedHallRows(rows.map{HallScore(it.username,it.rp.toLong(),it.userId==me)});peopleStale=false }
                        .onFailure { peopleStale=people!=null }
                }
                launch {
                    gameRequestResult { backend.getClubDirectory(3) }
                        .onSuccess { rows -> teams=rankedHallRows(rows.map{HallScore(it.name,it.weeklyPoints)});teamsStale=false }
                        .onFailure { teamsStale=teams!=null }
                }
                launch {
                    points=gameRequestResult { backend.getMyWeeklyRpV210() }.getOrNull()?.toLong()
                }
            }
            loading=false
            delay(60_000L)
        }
    }
    WeeklyHallPanel(people,teams,points,loading,players,clubs,
        peopleStale=peopleStale,teamsStale=teamsStale,
        onRefresh=if(me!=null && SupabaseProvider.configured) {{loading=true;refresh++}} else null)
}

@Composable
internal fun WeeklyHallPanel(people:List<HallScore>?,teams:List<HallScore>?,points:Long?,loading:Boolean,
    players:()->Unit,clubs:()->Unit,peopleStale:Boolean=false,teamsStale:Boolean=false,onRefresh:(()->Unit)?=null) {
    val gold=Color(0xFFFFDA86)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(LobbyBrand.Band,Color(0xFF192521))))
        .border(1.dp,gold.copy(.48f),RoundedCornerShape(20.dp)).padding(12.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Rounded.EmojiEvents,null,tint=gold,modifier=Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(sh("Haftanın şampiyonları","Weekly champions"),Modifier.weight(1f),
                color=gold,fontSize=17.sp,lineHeight=21.sp,fontWeight=FontWeight.Black)
            if(onRefresh!=null) IconButton(onClick=onRefresh,enabled=!loading,modifier=Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Refresh,sh("Sıralamaları yenile","Refresh rankings"),tint=gold)
            }
        }
        HallRankingSection(sh("En iyi 3 kulüp","Top 3 clubs"),teams,loading,teamsStale,clubs,
            sh("Kulüp sıralamasını aç","Open club ranking"))
        HallRankingSection(sh("En iyi 3 oyuncu","Top 3 players"),people,loading,peopleStale,players,
            sh("Oyuncu sıralamasını aç","Open player ranking"))
        if(points!=null && people!=null && !peopleStale) {
            val gap=podiumGap(people,points)
            val goal=when {
                people.firstOrNull()?.mine==true -> sh("Lidersin!","In first place!")
                people.any{it.mine}->sh("Kürsüdesin!","On the podium!")
                gap!=null -> sh("İlk 3 için +$gap RP","+$gap RP for top 3")
                else -> sh("Haftalık puanın","Weekly score")
            }
            Text("$points RP   ·   $goal",Modifier.fillMaxWidth(),textAlign=TextAlign.Center,
                fontWeight=FontWeight.Bold,color=gold,fontSize=13.sp,lineHeight=18.sp)
        }
    }
}

@Composable
private fun HallRankingSection(title:String,rows:List<HallScore>?,loading:Boolean,stale:Boolean,
    open:()->Unit,destinationLabel:String) {
    val surface=Color(0xFF132A2A)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(surface)
        .semantics { contentDescription=destinationLabel }
        .clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=open).padding(horizontal=12.dp,vertical=8.dp),
        verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=36.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(title,Modifier.weight(1f),fontWeight=FontWeight.Black,color=Color.White,fontSize=15.sp,lineHeight=20.sp)
            Icon(Icons.Rounded.ChevronRight,null,tint=LobbyBrand.Gold)
        }
        if(stale) Text(sh("Son alınan sonuç · bağlantı bekleniyor","Last loaded results · waiting for connection"),
            color=LobbyBrand.Gold,fontSize=12.sp)
        if(rows.isNullOrEmpty()) Text(when {
            loading -> sh("Yükleniyor…","Loading…")
            rows==null -> sh("Veri alınamadı","Unavailable")
            else -> sh("Henüz puan yok","No scores yet")
        },color=Color.White.copy(.85f),fontSize=13.sp)
        rows?.take(3)?.forEachIndexed { i,row ->
            val medal=listOf(Color(0xFFFFD778),Color(0xFFDAE8F2),Color(0xFFF5B489))[i]
            Row(Modifier.fillMaxWidth().heightIn(min=28.dp),verticalAlignment=Alignment.CenterVertically) {
                Text((i+1).toString(),Modifier.width(26.dp),fontWeight=FontWeight.Black,color=medal,fontSize=15.sp,lineHeight=20.sp)
                Text(row.name,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,
                    color=if(row.mine) Color(0xFF89FFDA) else Color.White,fontSize=14.sp,lineHeight=20.sp)
                Text(row.score.toString(),Modifier.padding(start=8.dp),fontSize=14.sp,lineHeight=20.sp,color=medal,fontWeight=FontWeight.Bold)
            }
        }
    }
}
