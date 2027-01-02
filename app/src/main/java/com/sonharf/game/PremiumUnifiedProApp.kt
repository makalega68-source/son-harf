package com.sonharf.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.OnlineGameBackend
import com.sonharf.game.data.getInventory
import com.sonharf.game.data.ProfileDto
import com.sonharf.game.data.SharedDictionaryService
import com.sonharf.game.data.SupabaseProvider
import com.sonharf.game.data.getWordSiegeGame
import com.sonharf.game.data.useInviteCode
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

private enum class PremiumDestination {
    HOME, CLUB, CLUB_TABLE, VILLAGE, WORLD_CHAT, WEEKLY, PROGRESS, MY_GAMES, GAMES, COMPETE, PROFILE, COLLECTION,
    LAST_LETTER, SIEGE, WORD_WORKSHOP, CIRCUIT, HUNT, CHAIN, PUZZLE,
    ACTIVITY, EVENTS, RIVALS, SOCIAL, SETTINGS, ACCOUNT, PROFILE_DETAILS, SHOP, PRO, PRIVATE_ROOM, MASCOT_CHAT
}

@Composable
fun PremiumUnifiedProApp(onSignedOut: () -> Unit) {
    val backend = remember { OnlineGameBackend() }
    var destination by remember { mutableStateOf(PremiumDestination.HOME) }
    var arenaInvitation by rememberSaveable { mutableStateOf("") }

    var gameReturn by remember { mutableStateOf(PremiumDestination.HOME) }
    var selectedCircuit by remember { mutableStateOf("clubs") }
    var puzzleEvent by remember { mutableStateOf(DailyWordEvent.MISSING) }
    var guideTab by remember { mutableIntStateOf(0) }
    var guideReturn by remember { mutableStateOf(PremiumDestination.HOME) }
    var secondaryReturn by remember { mutableStateOf(PremiumDestination.HOME) }
    var gamesFilter by rememberSaveable { mutableStateOf(PlayFilter.ALL) }
    var gamesQuery by rememberSaveable { mutableStateOf("") }
    val libraryList=androidx.compose.foundation.lazy.rememberLazyListState()
    val inGame = destination in setOf(PremiumDestination.LAST_LETTER, PremiumDestination.SIEGE,
        PremiumDestination.WORD_WORKSHOP, PremiumDestination.CIRCUIT, PremiumDestination.HUNT,
        PremiumDestination.CHAIN, PremiumDestination.PUZZLE)
    fun openGuide(tab:Int=0) {
        guideTab=tab
        guideReturn=if(tab==1) PremiumDestination.GAMES else PremiumDestination.HOME
        destination=PremiumDestination.PROGRESS
    }
    fun secondary(target:PremiumDestination) {
        secondaryReturn=destination
        destination=target
    }
    var gamesTab by remember { mutableIntStateOf(0) }
    var shopInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var proReturn by remember { mutableStateOf(PremiumDestination.PROFILE) }
    var settingsReturn by remember { mutableStateOf(PremiumDestination.HOME) }
    var isPro by remember { mutableStateOf(false) }
    var startQuickDuel by remember { mutableStateOf(false) }
    var unavailableGame by remember { mutableStateOf<String?>(null) }
    var gameLaunchRevision by remember { mutableIntStateOf(0) }
    val homeRequest = SonHarfUiState.homeRequest
    val defaultGameLanguage = SharedDictionaryService.canonicalLanguage(SonHarfUiState.language)
    var siegeLanguage by rememberSaveable { mutableStateOf(defaultGameLanguage) }
    var lastLetterLanguage by rememberSaveable { mutableStateOf(defaultGameLanguage) }
    var workshopLanguage by rememberSaveable { mutableStateOf(defaultGameLanguage) }
    var uiLanguageBeforeGame by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun showAllGames() {
        gamesFilter=PlayFilter.ALL
        gamesQuery=""
        destination=PremiumDestination.GAMES
        scope.launch { libraryList.scrollToItem(0) }
    }
    val shellContext = androidx.compose.ui.platform.LocalContext.current
    val foregroundSession = rememberAppForeground()
    LaunchedEffect(foregroundSession) {
        if (foregroundSession) ArenaMetrics.record("session")
    }
    LaunchedEffect(destination) {
        CrashReporter.activeMode = destination.name
        if (destination == PremiumDestination.SHOP) ArenaMetrics.record("shop_open")
        if (android.os.Build.VERSION.SDK_INT >= 30) runCatching {
            shellContext.getSystemService(android.app.ActivityManager::class.java)
                ?.setProcessStateSummary(("${BuildConfig.VERSION_CODE}|"+destination.name).toByteArray())
        }
    }
    LaunchedEffect(Unit) {
        if (!SupabaseProvider.configured) return@LaunchedEffect
        // Owned mascots come from verified purchases on the server.
        WordSiegeMascotOwnership.refresh(shellContext)
        // Rewarded-video passes: banked hints and a day's keyboard or theme.
        RewardPassState.refresh()
    }
    fun openGame(target: PremiumDestination, language: String, quickDuel: Boolean = false) {
        val closedTitle = when {
            target == PremiumDestination.SIEGE && !GameAvailability.wordSiege -> sh("Kelime Kuşatması", "Word Siege")
            target == PremiumDestination.WORD_WORKSHOP && !GameAvailability.wordWorkshop -> sh("Kelime Atölyesi", "Word Workshop")
            else -> null
        }
        if (closedTitle != null) {
            unavailableGame = closedTitle
            return
        }
        gameReturn = when(destination) {
            PremiumDestination.MY_GAMES, PremiumDestination.GAMES, PremiumDestination.PROGRESS,
            PremiumDestination.EVENTS -> destination
            else -> PremiumDestination.HOME
        }
        gameLaunchRevision++
        startQuickDuel = quickDuel
        if (uiLanguageBeforeGame == null) uiLanguageBeforeGame = SonHarfUiState.language
        SonHarfUiState.language = SharedDictionaryService.canonicalLanguage(language)
        destination = target
    }

    fun leaveGame(target: PremiumDestination = gameReturn) {
        uiLanguageBeforeGame?.let { SonHarfUiState.language = it }
        uiLanguageBeforeGame = null
        destination = target
    }

    fun openPath(path:PlayPath) {
        if(!path.available) { unavailableGame=path.title; return }
        when(path) {
            PlayPath.LAST -> openGame(PremiumDestination.LAST_LETTER,lastLetterLanguage)
            PlayPath.SIEGE -> openGame(PremiumDestination.SIEGE,siegeLanguage)
            PlayPath.ATELIER -> openGame(PremiumDestination.WORD_WORKSHOP,workshopLanguage)
            PlayPath.HUNT -> openGame(PremiumDestination.HUNT,defaultGameLanguage)
            PlayPath.CHAIN -> openGame(PremiumDestination.CHAIN,defaultGameLanguage)
            PlayPath.MISSING, PlayPath.MIX, PlayPath.MEMORY -> {
                puzzleEvent=requireNotNull(path.daily)
                openGame(PremiumDestination.PUZZLE,defaultGameLanguage)
            }
            PlayPath.FIELD -> Unit // Each field card starts its own native Activity via rememberFieldStart.
            PlayPath.WAR,PlayPath.MIND,PlayPath.CASTLES,PlayPath.SUDDEN,PlayPath.SERIES -> {
                selectedCircuit=requireNotNull(path.circuit)
                openGame(PremiumDestination.CIRCUIT,defaultGameLanguage)
            }
        }
    }

    fun openPlayerTarget(kind: String, id: String?) {
        scope.launch {
            try {
                when (kind) {
                    "invite" -> {
                        backend.useInviteCode(requireNotNull(id))
                        destination = PremiumDestination.SOCIAL
                        android.widget.Toast.makeText(shellContext, sh("Arkadaşlık isteği gönderildi", "Friend request sent"), android.widget.Toast.LENGTH_SHORT).show()
                    }
                    "arena" -> {
                        arenaInvitation = requireNotNull(id)
                        if (!inGame) openPath(PlayPath.WAR)
                        else android.widget.Toast.makeText(shellContext, sh("Davetin Taht Arenası’nda bekliyor","Your invitation is waiting in Throne Arena"), android.widget.Toast.LENGTH_SHORT).show()
                    }
                    "social" -> destination = PremiumDestination.SOCIAL
                    "activity" -> destination = PremiumDestination.ACTIVITY
                    "siege", "series" -> {
                        if (!GameAvailability.wordSiege) {
                            unavailableGame = sh("Kelime Kuşatması", "Word Siege")
                            return@launch
                        }
                        val game = backend.getWordSiegeGame(requireNotNull(id))
                        val me = backend.currentUserId()
                        check(me != null && (me == game.playerOneId || me == game.playerTwoId))
                        com.sonharf.game.data.WordSiegeLaunchConfig.open(game)
                        openGame(PremiumDestination.SIEGE, game.language)
                    }
                    "son_harf" -> {
                        val room = backend.getRoom(requireNotNull(id))
                        val me = backend.currentUserId()
                        check(me != null && (me == room.hostId || me == room.guestId))
                        SonHarfLaunchConfig.pendingRoomId = room.id
                        openGame(PremiumDestination.LAST_LETTER, room.language)
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) {
                val match=kind in setOf("siege","series","son_harf")
                val error=if(match) sh("Maç açılamadı. Maçlarım’dan tekrar dene.","Try opening it again from Matches.")
                    else sh("Bağlantı açılamadı. Lütfen tekrar dene.","Could not open. Please retry.")
                android.widget.Toast.makeText(shellContext,error,android.widget.Toast.LENGTH_LONG).show()
                if(match && !inGame && destination!=PremiumDestination.MY_GAMES) {
                    gamesTab=0
                    secondaryReturn=PremiumDestination.HOME
                    destination=PremiumDestination.MY_GAMES
                }
            }
        }
    }
    LaunchedEffect(PlayerLinks.pending) {
        PlayerLinks.take(shellContext)?.let { openPlayerTarget(it.kind, it.id) }
    }
    LaunchedEffect(Unit) {
        MatchNotifications.schedule(shellContext)
    }

    LaunchedEffect(Unit) {
        backend.currentUserId()?.let { id ->
            AccountCaches.ensureFor(shellContext, id)
            val login = AccountCaches.session ?: return@LaunchedEffect
            val equipped = gameRequestResult { backend.getEquippedCosmetics() }
            if (!login.accepts(AccountCaches.session,backend.currentUserId())) return@LaunchedEffect
            equipped.onSuccess { SonHarfCosmetics.applyAndPersist(shellContext,it) }
            val profile = gameRequestResult { backend.getProfile(id).isVip }
            if (!login.accepts(AccountCaches.session,backend.currentUserId())) return@LaunchedEffect
            isPro = profile.getOrDefault(false)
            val inventory = gameRequestResult { backend.getInventory() }
            if (!login.accepts(AccountCaches.session,backend.currentUserId())) return@LaunchedEffect
            inventory.onSuccess { WordSiegeBoardSkins.reconcileOwned(shellContext,id,it) }
        }
    }
    LaunchedEffect(homeRequest) {
        if (homeRequest > 0) {
            uiLanguageBeforeGame?.let { SonHarfUiState.language = it }
            uiLanguageBeforeGame = null
            destination = gameReturn
        }
    }
    AppPresence(backend, destination in setOf(PremiumDestination.LAST_LETTER, PremiumDestination.SIEGE, PremiumDestination.WORD_WORKSHOP))

    BackHandler(enabled = destination != PremiumDestination.HOME) {
        destination = when (destination) {
            PremiumDestination.SETTINGS -> settingsReturn
            PremiumDestination.PROFILE_DETAILS, PremiumDestination.COLLECTION -> PremiumDestination.PROFILE
            PremiumDestination.PRO -> proReturn
            PremiumDestination.PRIVATE_ROOM -> PremiumDestination.PRO
            PremiumDestination.RIVALS -> PremiumDestination.PROFILE
            PremiumDestination.SOCIAL, PremiumDestination.SHOP -> PremiumDestination.HOME
            PremiumDestination.ACCOUNT -> PremiumDestination.SETTINGS
            PremiumDestination.PROGRESS -> guideReturn
            PremiumDestination.MY_GAMES, PremiumDestination.EVENTS -> secondaryReturn
            PremiumDestination.LAST_LETTER, PremiumDestination.SIEGE, PremiumDestination.WORD_WORKSHOP,
            PremiumDestination.CIRCUIT, PremiumDestination.HUNT, PremiumDestination.CHAIN, PremiumDestination.PUZZLE -> {
                if(destination==PremiumDestination.CIRCUIT) arenaInvitation=""
                uiLanguageBeforeGame?.let { SonHarfUiState.language = it }
                uiLanguageBeforeGame = null
                gameReturn
            }
            else -> PremiumDestination.HOME
        }
    }

    val lobbyTabs = listOf(
        PremiumDestination.HOME, PremiumDestination.GAMES, PremiumDestination.PROGRESS,
        PremiumDestination.CLUB, PremiumDestination.PROFILE,
    )
    val topLevel = destination in lobbyTabs || destination in setOf(
        PremiumDestination.MY_GAMES, PremiumDestination.EVENTS,
        PremiumDestination.SHOP, PremiumDestination.PROFILE, PremiumDestination.SOCIAL, PremiumDestination.RIVALS,
    )
    var incomingSocialCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(destination) { if (destination == PremiumDestination.SOCIAL) incomingSocialCount = 0 }
    // Every page, game screens included, wears the app's petrol colours unless a bought theme
    // (Black, Walnut) is equipped; the siege board keeps its own board skin.
    SonHarfCosmetics.menuPetrol = true
    val scheme = if (SonHarfTheme.IsDark || SonHarfCosmetics.darkArenaTheme) {
        darkColorScheme(
            primary = SonHarfTheme.Primary,
            secondary = SonHarfTheme.PremiumGold,
            tertiary = SonHarfTheme.Success,
            background = SonHarfTheme.Background,
            surface = SonHarfTheme.Surface,
            surfaceVariant = SonHarfTheme.SurfaceElevated,
            surfaceContainerLowest = SonHarfTheme.Background,
            surfaceContainerLow = SonHarfTheme.SurfaceSecondary,
            surfaceContainer = SonHarfTheme.Surface,
            surfaceContainerHigh = SonHarfTheme.SurfaceElevated,
            surfaceContainerHighest = SonHarfTheme.SurfaceElevated,
            secondaryContainer = SonHarfTheme.PrimarySoft,
            onSecondaryContainer = SonHarfTheme.TextPrimary,
            onPrimary = SonHarfTheme.OnPrimary,
            onSecondary = SonHarfTheme.OnGold,
            onBackground = SonHarfTheme.TextPrimary,
            onSurface = SonHarfTheme.TextPrimary,
            onSurfaceVariant = SonHarfTheme.TextSecondary,
            outline = SonHarfTheme.Border,
            outlineVariant = SonHarfTheme.Border,
            error = SonHarfTheme.Error,
        )
    } else {
        lightColorScheme(
            primary = SonHarfTheme.Primary,
            secondary = SonHarfTheme.Turquoise,
            tertiary = SonHarfTheme.Success,
            background = SonHarfTheme.Background,
            surface = SonHarfTheme.Surface,
            onPrimary = SonHarfTheme.OnPrimary,
            onBackground = SonHarfTheme.TextPrimary,
            onSurface = SonHarfTheme.TextPrimary,
            error = SonHarfTheme.Error,
        )
    }

    GameFrameProfile(destination.name, inGame && foregroundSession)
    val pageScheme = if (inGame) scheme else scheme.copy(
        primary = LobbyPalette.Accent, onPrimary = if (SonHarfTheme.IsDark) Color(0xFF193523) else Color.White,
        primaryContainer = LobbyPalette.Soft, onPrimaryContainer = LobbyPalette.Ink,
        secondary = LobbyPalette.Gold, secondaryContainer = LobbyPalette.Soft,
        onSecondaryContainer = LobbyPalette.Ink, background = LobbyPalette.Ground,
        surface = LobbyPalette.Paper, surfaceVariant = LobbyPalette.Soft,
        surfaceContainer = LobbyPalette.Paper, surfaceContainerHigh = LobbyPalette.Paper,
        surfaceContainerHighest = LobbyPalette.Soft, surfaceContainerLow = LobbyPalette.Paper,
        surfaceContainerLowest = LobbyPalette.Ground,
        onBackground = LobbyPalette.Ink, onSurface = LobbyPalette.Ink,
        onSurfaceVariant = LobbyPalette.Muted, outline = LobbyPalette.Line, outlineVariant = LobbyPalette.Line,
    )
    MaterialTheme(
        colorScheme = pageScheme,
        typography = SonHarfTypography,
        shapes = SonHarfShapes,
    ) {
        Scaffold(
            containerColor = if (inGame) SonHarfTheme.Background else if (SonHarfCosmetics.petrolMenus) LobbyBrand.NavBar else LobbyPalette.Ground,
            // Arenas own the full viewport below the system bars. Menu chrome must not shorten
            // the workshop playfield or push its mascot out of view.
            topBar = {
                if (!inGame) Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    ThroneChampionWatcher()
                    CrashReportUploader()
                    if (destination == PremiumDestination.EVENTS) TopNewsTicker()
                    if (destination != PremiumDestination.HOME) {
                        if (destination !in setOf(PremiumDestination.LAST_LETTER, PremiumDestination.SIEGE, PremiumDestination.WORD_WORKSHOP)) SonHarfTopAdBanner(isPremium = isPro)
                    }
                }
            },
            bottomBar = {
                val tab = if(destination in setOf(PremiumDestination.CLUB_TABLE,PremiumDestination.VILLAGE)) 3 else lobbyTabs.indexOf(destination)
                if (!inGame) {
                    if (tab>=0 || topLevel || destination in setOf(PremiumDestination.COMPETE,PremiumDestination.WEEKLY)) {
                        LobbyBottomBar(selected = tab, badges = mapOf(0 to incomingSocialCount)) { index ->
                            if(index==2) openGuide()
                            else destination = lobbyTabs[index]
                        }
                    } else Spacer(Modifier.navigationBarsPadding())
                }
            },
        ) { padding ->
            // consumeWindowInsets: the Scaffold padding already contains the status bar, so screens that
            // add statusBarsPadding() themselves (the game arenas) no longer get a second, empty band on top.
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                // Menu pages sit on the premium petrol board; the arenas draw their own ground.
                if (!inGame && destination != PremiumDestination.HOME && SonHarfCosmetics.petrolMenus) PremiumMenuBackdrop(Modifier.matchParentSize())
                // Clean paper menus; the game arenas retain their own surfaces.
                key(destination, gameLaunchRevision) {
                when (destination) {
                    PremiumDestination.HOME -> HomeLobbyScreen(
                        backend = backend,
                        isPro = isPro,
                        onProfile = { destination = PremiumDestination.PROFILE },
                        // The balance chip's + opens the Gold packs.
                        onShop = { shopInitialTab = 9; destination = PremiumDestination.SHOP },
                        onPro = { proReturn = PremiumDestination.HOME; destination = PremiumDestination.PRO },
                        onSettings = { settingsReturn = PremiumDestination.HOME; destination = PremiumDestination.SETTINGS },
                        onNewGame = { openGame(PremiumDestination.SIEGE, siegeLanguage) },
                        onMyGames = { gamesTab = 0; secondary(PremiumDestination.MY_GAMES) },
                        onFriends = { destination = PremiumDestination.SOCIAL },
                        onEvents = { secondary(PremiumDestination.EVENTS) },
                        onWorkshop = { openGame(PremiumDestination.WORD_WORKSHOP, workshopLanguage) },
                        onLastLetter = { openGame(PremiumDestination.LAST_LETTER, lastLetterLanguage) },
                        onProgress = { openGuide() },
                        onGames = ::showAllGames,
                        onChoose = ::openPath, onResume = { openPlayerTarget(it.kind,it.id) },
                        onInvites = { gamesTab=2; secondary(PremiumDestination.MY_GAMES) },
                        onThrone = { destination = PremiumDestination.COMPETE },
                        onStore = { shopInitialTab=0; destination=PremiumDestination.SHOP },
                        socialBadge = incomingSocialCount,
                        onClubs = { destination = PremiumDestination.CLUB },
                        onVillage = { destination = PremiumDestination.VILLAGE },
                        onWorldChat = { destination = PremiumDestination.WORLD_CHAT },
                        onMascots = { shopInitialTab = 4; destination = PremiumDestination.SHOP },
                        onClubTable = { destination = PremiumDestination.CLUB_TABLE },
                        onWeekly = { destination = PremiumDestination.WEEKLY },
                        onCosmetics = { shopInitialTab = 0; destination = PremiumDestination.SHOP },
                        gameLanguage = SonHarfUiState.language,
                        // One switch for the whole app: menus and the word language of every game.
                        onGameLanguage = {
                            SonHarfPreferences.setLanguage(shellContext, it)
                            siegeLanguage = it; lastLetterLanguage = it; workshopLanguage = it
                        },
                    )
                    PremiumDestination.MY_GAMES -> MyGamesScreen(backend, onOpen = { kind, id -> openPlayerTarget(kind, id) }, initialTab = gamesTab, onBack = { destination = secondaryReturn })
                    PremiumDestination.GAMES -> GameLibrary(gamesFilter,gamesQuery,libraryList,
                        setFilter={ gamesFilter=it; scope.launch { libraryList.scrollToItem(0) } },
                        setQuery={ gamesQuery=it; scope.launch { libraryList.scrollToItem(0) } },
                        onChoose=::openPath,
                        onMatches={ gamesTab=0; secondary(PremiumDestination.MY_GAMES) },
                        onEvents={ secondary(PremiumDestination.EVENTS) },onTraining={openGuide(1)},
                        onClubs={destination=PremiumDestination.CLUB},onBack={destination=PremiumDestination.HOME})
                    PremiumDestination.COMPETE, PremiumDestination.CLUB, PremiumDestination.CLUB_TABLE, PremiumDestination.VILLAGE, PremiumDestination.WEEKLY ->
                        CompetitionHubScreen(
                            clubEntry = destination == PremiumDestination.CLUB || destination == PremiumDestination.CLUB_TABLE || destination == PremiumDestination.VILLAGE,
                            startVillage = destination == PremiumDestination.VILLAGE,
                            startClubTable = destination == PremiumDestination.CLUB_TABLE,
                            startWeekly = destination == PremiumDestination.WEEKLY,
                            onBack = { destination = PremiumDestination.HOME },
                        )
                    PremiumDestination.WORLD_CHAT -> ConversationScreen(ConversationRoom()) { destination=PremiumDestination.HOME }
                    PremiumDestination.PROGRESS -> PlayerJourney(backend,
                        onBack = { destination=guideReturn },tab=guideTab,selectTab={guideTab=it},
                        onPlay = { openPath(PlayPath.LAST) },onChoose=::openPath,
                        onGames=::showAllGames,
                        onEvents = { secondary(PremiumDestination.EVENTS) })
                    PremiumDestination.CIRCUIT -> CompetitionCircuitScreen(initialMode=selectedCircuit,
                        initialCode=arenaInvitation,onBack={arenaInvitation=""; leaveGame()})
                    PremiumDestination.HUNT -> Box(Modifier.fillMaxSize().systemBarsPadding()) {
                        DailyCipherScreen { leaveGame() }
                    }
                    PremiumDestination.CHAIN -> DailyLastLetterScreen(SonHarfUiState.language) { leaveGame() }
                    PremiumDestination.PUZZLE -> Box(Modifier.fillMaxSize().systemBarsPadding()) {
                        val backLabel=when(gameReturn) {
                            PremiumDestination.GAMES -> sh("Oyunlara dön","Back to games")
                            PremiumDestination.PROGRESS -> sh("Görevlere dön","Back to goals")
                            else -> sh("Ana sayfaya dön","Return home")
                        }
                        DailyWordEventScreen(puzzleEvent,backend.currentUserId()?:"guest",exitLabel=backLabel) { leaveGame() }
                    }
                    PremiumDestination.PROFILE -> MainPlayerProfileScreen(
                        backend,
                        { destination = PremiumDestination.PROFILE_DETAILS },
                        { proReturn = PremiumDestination.PROFILE; destination = PremiumDestination.PRO },
                        { destination = PremiumDestination.COLLECTION },
                        { settingsReturn = PremiumDestination.PROFILE; destination = PremiumDestination.SETTINGS },
                        { destination = PremiumDestination.SOCIAL },
                        onRivals = { destination = PremiumDestination.RIVALS },
                        onCompete = { destination = PremiumDestination.CLUB },
                    )
                    PremiumDestination.COLLECTION -> PlayerCollectionScreen(backend) { destination = PremiumDestination.PROFILE }
                    PremiumDestination.SHOP -> EconomyShopScreen(
                        initialTab = shopInitialTab,
                        onBack = { destination = PremiumDestination.HOME },
                        onMembershipChanged = { isPro = it },
                        onCollection = { destination = PremiumDestination.COLLECTION },
                        onPro = { proReturn = PremiumDestination.SHOP; destination = PremiumDestination.PRO },
                    )
                    PremiumDestination.PRO -> UnifiedProVipScreen(
                        backend = backend,
                        onBack = { destination = proReturn },
                        onPrivateRoom = { destination = PremiumDestination.PRIVATE_ROOM },
                        onFriends = { destination = PremiumDestination.SOCIAL },
                        onQuickDuel = { openGame(PremiumDestination.SIEGE, siegeLanguage, quickDuel = true) },
                    )
                    PremiumDestination.PRIVATE_ROOM -> PrivateRoomCenterScreen(
                        onBack = { destination = PremiumDestination.PRO },
                        onRoomReady = { language -> openGame(PremiumDestination.LAST_LETTER, language) },
                    )
                    PremiumDestination.LAST_LETTER -> OnlineGameScreenV6()
                    PremiumDestination.SIEGE -> WordSiegeEntryScreen(
                        startQuickDuel = startQuickDuel,
                        onExit = { leaveGame() },
                        onOpenStore = { shopInitialTab = 0; leaveGame(PremiumDestination.SHOP) },
                        onFriends = { leaveGame(PremiumDestination.SOCIAL) },
                    )
                    PremiumDestination.WORD_WORKSHOP -> KelimeAtolyesiScreen {
                        leaveGame()
                    }
                    PremiumDestination.ACTIVITY -> SocialActivityScreen(backend,
                        onOpenTarget = ::openPlayerTarget,
                        onBack = { destination = PremiumDestination.HOME },
                        onFriends = { destination = PremiumDestination.SOCIAL },
                        onOpenGame = { game ->
                            com.sonharf.game.data.WordSiegeLaunchConfig.open(game)
                            openGame(PremiumDestination.SIEGE, game.language)
                        })
                    PremiumDestination.EVENTS -> EventsCalendarScreen(
                        onBack = { destination = secondaryReturn },
                        onAtelier = { openGame(PremiumDestination.WORD_WORKSHOP, workshopLanguage) },
                        onThrone = { destination = PremiumDestination.COMPETE })
                    PremiumDestination.SOCIAL, PremiumDestination.RIVALS -> MainSocialScreen(
                        backend = backend,
                        isPro = isPro,
                        onPro = { proReturn = PremiumDestination.SOCIAL; destination = PremiumDestination.PRO },
                        initialTab = if (destination == PremiumDestination.RIVALS) 2 else 0,
                        onOpenSiege = { game ->
                            com.sonharf.game.data.WordSiegeLaunchConfig.open(game)
                            openGame(PremiumDestination.SIEGE, game.language)
                        },
                        onPlay = { openGame(PremiumDestination.LAST_LETTER, lastLetterLanguage) },
                        onSiege = { openGame(PremiumDestination.SIEGE, siegeLanguage) },
                    )
                    PremiumDestination.SETTINGS -> MainSettingsScreen(
                        backend,
                        { destination = settingsReturn },
                        { destination = PremiumDestination.ACCOUNT },
                        onSignedOut,
                    )
                    PremiumDestination.ACCOUNT -> CompleteProfileScreen(1) {
                        destination = PremiumDestination.SETTINGS
                    }
                    PremiumDestination.PROFILE_DETAILS -> CompleteProfileScreen(0) {
                        destination = PremiumDestination.PROFILE
                    }
                    PremiumDestination.MASCOT_CHAT -> MascotChatScreen(
                        onBack = { destination = PremiumDestination.HOME },
                        mascotSkin = WordSiegeMascotSkin.ORB,
                    )
                }
                }
                // Friend requests and game invitations are announced on every main page,
                // not only inside the Friends page, so they never wait unseen.
                IncomingSocialWatcher(
                    backend = backend,
                    enabled = topLevel,
                    onCount = { incomingSocialCount = it },
                    onOpen = { destination = PremiumDestination.ACTIVITY },
                    modifier = Modifier.align(Alignment.TopCenter),
                    onAcceptedSiege = { game ->
                        com.sonharf.game.data.WordSiegeLaunchConfig.open(game)
                        openGame(PremiumDestination.SIEGE, game.language)
                    },
                    onAcceptedLastLetter = { room ->
                        SonHarfLaunchConfig.pendingRoomId = room.id
                        openGame(PremiumDestination.LAST_LETTER, room.language)
                    },
                )
                unavailableGame?.let { title ->
                    AlertDialog(
                        onDismissRequest = { unavailableGame = null },
                        title = { Text(title, fontWeight = FontWeight.Bold) },
                        text = { Text(sh("Yakında. Yeni oyunlar güncellemelerle açılacak.", "Coming soon. New games will open in future updates.")) },
                        confirmButton = { TextButton(onClick = { unavailableGame = null }) { Text(sh("Tamam", "OK")) } },
                    )
                }
            }
        }
    }
}
