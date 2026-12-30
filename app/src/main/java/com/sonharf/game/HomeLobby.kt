package com.sonharf.game

import androidx.compose.foundation.BorderStroke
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
    onArena: () -> Unit = {},
    onClubs: () -> Unit = {},
    onCosmetics: () -> Unit = onShop,
    onMascots: () -> Unit = onShop,
    onWeekly: () -> Unit = onArena,
    onClubTable: () -> Unit = onClubs,
    onProgress: () -> Unit = {},
) {
    val me = backend.currentUserId()
    var profile by remember { mutableStateOf<ProfileDto?>(OwnProfile.snapshot()) }
    var waitingForMe by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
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

    LaunchedEffect(Unit) {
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
    // Only a badge count: open games where it is your turn plus pending invitations.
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
                val waiting = rows.filter { !it.finished && it.turn == HomeTurn.YOURS }.map { "${it.kind}:${it.id}:${it.date}" } +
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
        LobbyHall(p?.diamonds,isPro,waitingForMe,onShop,onPro,onMascots,onLastLetter,onNewGame,onWorkshop,onArena,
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
                        LobbyMenuItem(Icons.Rounded.Groups, sh("Kulüp Merkezi", "Club Centre")) { menuOpen = false; onClubs() }
                        LobbyMenuItem(Icons.Rounded.EmojiEvents, sh("Görevler", "Quests")) { menuOpen = false; onProgress() }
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
                        Text(sh("REHBER", "GUIDE"), Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        lobbyGuideTopics().forEach { topic ->
                            LobbyMenuItem(topic.icon, topic.title) { menuOpen = false; guide = topic }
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
            modifier = Modifier.matchParentSize().padding(horizontal=76.dp),
            playerName = p?.displayName, playerGender = p?.gender,
            stageY = .5f, greetAloud = true,
        )
            },
            podium={ WeeklyHall(backend,me,foreground,onWeekly,onClubTable) })
        // A brand-new player is welcomed by Obi once, with a short tour of the game.
        MascotWelcomeTour(playerName = p?.displayName, accountCreatedAt = p?.createdAt)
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
internal fun LobbyHall(balance:Int?,isPro:Boolean,waitingForMe:Int,
    onShop:()->Unit,onPro:()->Unit,onMascots:()->Unit,onLastLetter:()->Unit,onNewGame:()->Unit,
    onWorkshop:()->Unit,onArena:()->Unit,onMyGames:()->Unit,
    menu:@Composable ()->Unit,companion:@Composable BoxScope.()->Unit,podium:@Composable ()->Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LobbyBrand.NavBar)) {
        val compact = maxHeight < 640.dp
        val stageHeight = (maxHeight - (if(compact) 312.dp else 330.dp)).coerceIn(166.dp, 410.dp)
        val floor = LobbyBrand.NavBar
        Image(painterResource(R.drawable.throne_library), null, contentScale=ContentScale.Crop,
            alignment=Alignment.Center, modifier=Modifier.align(Alignment.TopCenter).widthIn(max=560.dp).fillMaxWidth().height(stageHeight*1.65f))
        Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to Color.Black.copy(alpha=.40f), .17f to Color.Transparent, .32f to Color.Transparent,
            .49f to floor.copy(alpha=.84f), .64f to floor)))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp),
                verticalAlignment=Alignment.CenterVertically) {
                menu()

                Image(rememberArtPainter(R.drawable.kelime_tahti_brand_logo), sh("Kelime Tahtı","Word Throne"),
                    contentScale=ContentScale.Fit, modifier=Modifier.weight(1f).height(if(compact) 52.dp else 66.dp).padding(horizontal=6.dp))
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


            Box(Modifier.fillMaxWidth().height(stageHeight - (if(compact) 60.dp else 74.dp))) {
                companion()
                LobbyOffers(isPro,onPro,onMascots)

            }
            Column(Modifier.widthIn(max=480.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                .padding(horizontal=16.dp), verticalArrangement=Arrangement.spacedBy(if(compact) 4.dp else 7.dp)) {
                RoyalGameButton(sh("Son Harf", "Last Letter"), Icons.Rounded.PlayArrow,
                    Color(0xFF208859),Color(0xFF094934),Modifier.fillMaxWidth(),true, onLastLetter, enabled = true)
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    RoyalGameButton(sh("Kuşatma","Siege"),Icons.Rounded.Shield,
                        Color(0xFF366BA8),Color(0xFF192F60),Modifier.weight(1f),false, onNewGame, enabled = GameAvailability.wordSiege)
                    RoyalGameButton(sh("Atölye","Workshop"),Icons.Rounded.Build,
                        Color(0xFF9B5433),Color(0xFF582B23),Modifier.weight(1f),false, onWorkshop, enabled = GameAvailability.wordWorkshop)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        LobbyShortcut(Icons.Rounded.GridView,sh("Oyunlarım", "My Games")) {
                            onMyGames()
                        }
                        CornerNotificationBadge(waitingForMe)
                    }
                    Box(Modifier.weight(1f)) {
                        LobbyShortcut(Icons.Rounded.EmojiEvents,sh("Arena","Arena"),onArena)
                    }
                }
                podium()
            }
            Spacer(Modifier.height(8.dp))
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

@Composable
private fun RoyalGameButton(label:String, icon:ImageVector, top:Color, bottom:Color, modifier:Modifier,
    primary:Boolean, action:()->Unit, enabled:Boolean) {
    val shell=RoundedCornerShape(if(primary) 25.dp else 19.dp)
    val rim=if(primary) Color(0xFFFFD87E) else Color(0xFFE9C997)
    val face=if(enabled) top else LobbyBrand.Chip
    val base=if(enabled) bottom else LobbyBrand.Band
    Box(modifier.clip(shell).background(base).border(if(primary) 2.dp else 1.dp,rim,shell)
        .clickable(enabled=enabled, onClickLabel = sh("Yeni Oyun", "New Game"), role=androidx.compose.ui.semantics.Role.Button,onClick=action)
        .padding(start=2.dp,end=2.dp,top=2.dp,bottom=6.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=if(primary) 49.dp else 42.dp).clip(shell)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(face,base)))
            .border(1.dp,Color.White.copy(alpha=.22f),shell).padding(horizontal=6.dp,vertical=5.dp),
            horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
            Icon(icon,null,tint=if(primary) Color.White else rim,modifier=Modifier.size(if(primary) 35.dp else 21.dp))
            Spacer(Modifier.width(6.dp))
            Text(if(enabled) label else sh("Yakında","Coming soon"),color=Color.White,
                fontWeight=FontWeight.Black,fontSize=if(primary) 26.sp else 17.sp,
                textAlign=TextAlign.Center,modifier=Modifier.weight(1f,fill=false))
        }
    }
}

@Composable
private fun LobbyShortcut(icon:ImageVector,label:String,action:()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(16.dp))
        .clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=action).padding(horizontal=4.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        Icon(icon,null,tint=LobbyBrand.Gold,modifier=Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label,Modifier.weight(1f,fill=false),color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Bold)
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

/** Flat five-tab bar (Mağaza · Taht · Oyna · Arkadaşlar · Profil); Oyna is a green letter-tile. */
@Composable
internal fun LobbyBottomBar(selected: Int, badges: Map<Int, Int> = emptyMap(), onSelect: (Int) -> Unit) {
    val items = listOf(
        Icons.Rounded.ShoppingCart to sh("Mağaza", "Store"),
        Icons.Rounded.EmojiEvents to sh("Taht", "Throne"),
        if(selected==2) Icons.Rounded.Shield to sh("Kulüp","Club") else Icons.Rounded.PlayArrow to sh("Oyna", "Play"),
        Icons.Rounded.Groups to sh("Arkadaşlar", "Friends"),
        Icons.Rounded.Person to sh("Profil", "Profile"),
    )
    Row(Modifier.fillMaxWidth().background(LobbyBrand.NavBar).navigationBarsPadding().height(64.dp),
        verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { index, (icon, label) ->

            val active = selected == index && selected != 2
            Column(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = label) { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                // The badge sits outside the clipped icon plate, so it is never cut off.
                Box {
                    Box(Modifier.size(width = if (index == 2) 46.dp else 52.dp, height = if (index == 2) 36.dp else 30.dp)
                        .clip(RoundedCornerShape(if (index == 2) 12.dp else 15.dp))
                        .background(when {
                            index == 2 && selected==2 -> LobbyBrand.Gold
                            index == 2 -> LobbyBrand.Play
                            active -> LobbyBrand.Gold.copy(alpha = .22f)
                            else -> Color.Transparent
                        }), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = if (index==2 && selected==2) Color(0xFF432604) else if (active && index != 2) LobbyBrand.Gold else Color.White,
                            modifier = Modifier.size(if (index == 2) 30.dp else 26.dp))
                    }
                    CornerNotificationBadge(badges[index] ?: 0, small = true)
                }
                Spacer(Modifier.height(2.dp))
                Text(label, color = if (active) LobbyBrand.Gold else Color.White.copy(alpha = .85f), fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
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

@Composable
private fun BoxScope.LobbyOffers(active:Boolean, pro:()->Unit, mascots:()->Unit) {
    val shell=RoundedCornerShape(20.dp)
    Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal=10.dp),
        horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
        listOf(true,false).forEach { gold ->
            val ink=if(gold) Color(0xFF442200) else Color.White
            val colors=if(gold) listOf(Color(0xFFFFF3AB),Color(0xFFFFCD56),Color(0xFFE68A17))
                else listOf(Color(0xFF9752EA),Color(0xFF532AAD),Color(0xFF29105F))
            Column(Modifier.width(76.dp).clip(shell).background(androidx.compose.ui.graphics.Brush.verticalGradient(colors))
                .border(1.5.dp,if(gold) Color(0xFFFFEBA2) else Color(0xFFE7C4FF),shell)
                .clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=if(gold) pro else mascots)
                .padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                if(gold) Icon(if(active) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,null,
                    Modifier.size(38.dp),tint=ink)
                else WordSiegeMascot(moveId=null,lastMoveMine=false,pendingCells=emptyList(),playerTurn=false,
                    modifier=Modifier.size(38.dp),skin=WordSiegeMascotSkin.ORB,onTap=mascots)
                Text(if(gold) "PRO" else sh("Maskot al","Mascots"),color=ink,fontWeight=FontWeight.Black,
                    fontSize=if(gold) 16.sp else 13.sp,lineHeight=18.sp,textAlign=TextAlign.Center)
            }
        }
    }
}

internal data class HallScore(val name:String,val score:Long,val mine:Boolean=false)
internal fun podiumGap(rows:List<HallScore>,points:Long):Long? =
    if(rows.size<3 || rows.take(3).any{it.mine} || points>rows[2].score) null else rows[2].score-points+1L

@Composable
private fun WeeklyHall(backend:OnlineGameBackend,me:String?,foreground:Boolean,players:()->Unit,clubs:()->Unit) {
    var people by remember(me){mutableStateOf<List<HallScore>?>(null)}
    var teams by remember(me){mutableStateOf<List<HallScore>?>(null)}
    var points by remember(me){mutableStateOf<Long?>(null)}
    var loading by remember(me){mutableStateOf(true)}
    LaunchedEffect(me,foreground) {
        if(!foreground) return@LaunchedEffect
        if(!SupabaseProvider.configured || me==null){ loading=false;return@LaunchedEffect }
        while(true) {
            coroutineScope {
                launch {
                    people=gameRequestResult { backend.getWeeklyTopV210(3) }.getOrNull()?.take(3)
                        ?.map{HallScore(it.username,it.rp.toLong(),it.userId==me)}
                }
                launch {
                    teams=gameRequestResult { backend.getClubDirectory(3) }.getOrNull()?.take(3)
                        ?.map{HallScore(it.name,it.weeklyPoints)}
                }
                launch { points=gameRequestResult { backend.getMyWeeklyRpV210() }.getOrNull()?.toLong() }
            }
            loading=false
            delay(60_000L)
        }
    }
    WeeklyHallPanel(people,teams,points,loading,players,clubs)
}

@Composable
internal fun WeeklyHallPanel(people:List<HallScore>?,teams:List<HallScore>?,points:Long?,loading:Boolean,
    players:()->Unit,clubs:()->Unit) {
    val gold=Color(0xFFFFDA86)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(LobbyBrand.Band,Color(0xFF081821))))
        .border(1.dp,gold.copy(.48f),RoundedCornerShape(18.dp)).padding(vertical=6.dp)) {
        Text(sh("HAFTANIN İLK 3’Ü","WEEKLY TOP 3"),Modifier.align(Alignment.CenterHorizontally),
            color=gold,fontSize=12.sp,lineHeight=16.sp,letterSpacing=1.3.sp,fontWeight=FontWeight.Black)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            HallColumn(sh("Oyuncular","Players"),people,loading,players)
            Box(Modifier.width(1.dp).fillMaxHeight().background(gold.copy(.25f)))
            HallColumn(sh("Kulüpler","Clubs"),teams,loading,clubs)
        }
        if(points!=null && people!=null) {
            val gap=podiumGap(people,points)
            val goal=when {
                people.firstOrNull()?.mine==true -> sh("Lidersin!","In first place!")
                people.any{it.mine}->sh("Kürsüdesin!","On the podium!")
                gap!=null -> sh("İlk 3 için +$gap RP","+$gap RP for top 3")
                else -> sh("Haftalık puanın","Weekly score")
            }
            Text("$points RP   ·   $goal",Modifier.fillMaxWidth().padding(top=4.dp),textAlign=TextAlign.Center,
                fontWeight=FontWeight.Bold,color=gold,fontSize=12.sp,lineHeight=16.sp)
        }
    }
}

@Composable
private fun RowScope.HallColumn(title:String,rows:List<HallScore>?,loading:Boolean,open:()->Unit) {
    val destinationLabel=if(title==sh("Oyuncular","Players")) sh("Oyuncu sıralaması","Player ranking") else sh("Kulüp sıralaması","Club ranking")
    Column(Modifier.weight(1f).heightIn(min=78.dp).semantics { contentDescription=destinationLabel }.clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=open)
        .padding(horizontal=8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(title,Modifier.weight(1f),fontWeight=FontWeight.Black,color=Color.White,fontSize=14.sp,lineHeight=20.sp)
            Text("›",color=LobbyBrand.Gold,fontSize=18.sp,lineHeight=20.sp)
        }
        if(rows.isNullOrEmpty()) Text(when {
            loading -> sh("Yükleniyor…","Loading…")
            rows==null -> sh("Veri alınamadı","Unavailable")
            else -> sh("Henüz puan yok","No scores yet")
        },color=Color.White.copy(.78f),fontSize=12.sp)
        rows?.take(3)?.forEachIndexed { i,row ->
            val medal=listOf(Color(0xFFFFD778),Color(0xFFDAE8F2),Color(0xFFF5B489))[i]
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text((i+1).toString(),Modifier.width(16.dp),fontWeight=FontWeight.Black,color=medal,fontSize=13.sp,lineHeight=18.sp)
                Text(row.name,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,
                    color=if(row.mine) Color(0xFF89FFDA) else Color.White,fontSize=12.sp,lineHeight=18.sp)
                Text(row.score.toString(),Modifier.padding(start=3.dp),fontSize=12.sp,lineHeight=18.sp,color=medal,fontWeight=FontWeight.Bold)
            }
        }
    }
}
