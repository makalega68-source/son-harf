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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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

/** Lobby colours: deep petrol board behind the logo; the action tiles reuse its green and red. */
internal object LobbyBrand {
    val Sky = Color(0xFF124357)
    val Grid = Color(0xFF2B6577)
    val Band = Color(0xFF0A3041)
    val NavBar = Color(0xFF061E30)
    val Chip = Color(0xFF194D61)
    val Play = Color(0xFF108361)      // the logo's green tiles
    val PlayEdge = Color(0xFF065342)
    val Games = Color(0xFFC9372C)     // the logo's red tiles
    val GamesEdge = Color(0xFF8A2119)
    val Gold = Color(0xFFFFD37A)
}

/** One tap to each arena. The active matches and invitations have a dedicated route. */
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
    onHunt: () -> Unit,
    onLastLetter: () -> Unit,
    gameLanguage: String,
    onGameLanguage: (String) -> Unit,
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
                val seriesInvites = async { if (GameAvailability.wordSiege) gameRequestResult { backend.getIncomingWordSiegeSeriesInvites().map { "series:${it.id}" } }.getOrDefault(emptyList()) else emptyList() }
                val inv2 = async { gameRequestResult { backend.getIncomingGameInvites().map { "gi:${it.id}" } }.getOrDefault(emptyList()) }
                val rows = matchListRows(classic.await().orEmpty() + series.await().orEmpty(), rooms.await().orEmpty(), me)
                // Each waiting turn is keyed by its deadline, so a new turn in the same game counts again.
                val waiting = rows.filter { !it.finished && it.turn == HomeTurn.YOURS }.map { "${it.kind}:${it.id}:${it.date}" } +
                    inv1.await() + seriesInvites.await() + inv2.await()
                waitingForMe = SeenBadges.report(myGamesBadgeKey(me), waiting.toSet())
            }
            delay(20_000)
        }
    }

    val p = profile
    val matches = (p?.wins ?: 0) + (p?.losses ?: 0)
    val winRate = if (matches == 0) 0 else (p?.wins ?: 0) * 100 / matches
    val league = ratingLeagueProgress(p?.rating ?: 1000)

    Box(Modifier.fillMaxSize().background(LobbyBrand.Sky)) {
        Box(Modifier.matchParentSize().duelStage(LobbyBrand.Sky, LobbyBrand.NavBar, LobbyBrand.Gold, false))

        val window = androidx.compose.ui.platform.LocalConfiguration.current
        val small = window.screenHeightDp < 790 || window.fontScale > 1.1f
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // Top band: menu on the left (settings live there), coins on the right.
            Row(Modifier.fillMaxWidth().background(LobbyBrand.Band).padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.Menu, sh("Menü", "Menu"), tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        LobbyMenuItem(Icons.Rounded.Groups, sh("Arkadaşlar", "Friends") + if (isPro) "" else " · PRO") { menuOpen = false; onFriends() }
                        LobbyMenuItem(Icons.Rounded.Event, sh("Etkinlikler", "Events")) { menuOpen = false; onEvents() }
                        LobbyMenuItem(Icons.Rounded.WorkspacePremium, "PRO") { menuOpen = false; onPro() }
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
                Spacer(Modifier.weight(1f))
                // App language (menus and game words); the old game centre that held it is gone.
                Surface(onClick = { onGameLanguage(if (gameLanguage == "en") "tr" else "en") }, shape = RoundedCornerShape(50),
                    color = LobbyBrand.Chip, modifier = Modifier.padding(end = 8.dp)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Translate, sh("Dil", "Language"), tint = LobbyBrand.Gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (gameLanguage == "en") "EN" else "TR", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }
                }
                Surface(onClick = onShop, shape = RoundedCornerShape(50), color = LobbyBrand.Chip) {
                    Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        HfCoin(24.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(p?.diamonds?.let { lobbyGrouped(it) } ?: "—", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.AddCircle, sh("Altın al", "Get gold"), tint = LobbyBrand.Gold, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Box(Modifier.fillMaxWidth().height(if (small) 68.dp else 92.dp), contentAlignment = Alignment.Center) {
                ArenaHarbour(Modifier.matchParentSize())
                Image(rememberArtPainter(R.drawable.kelime_tahti_brand_logo), "Kelime Tahtı",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(vertical = 5.dp).duelEntrance())
            }

            // Player card: photo, name with win rate and rating, and the league badge with its "?".
            Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
                color = LobbyBrand.Band, border = BorderStroke(1.5.dp, LobbyBrand.Grid)) {
                Row(Modifier.duelRelief(LobbyBrand.Band, 20.dp, 3.dp).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clip(CircleShape).clickable(onClickLabel = sh("Profili aç", "Open profile"), onClick = onProfile)) {
                        FramedProfilePhotoAvatar(avatarPath = p?.avatarPath, gender = p?.gender,
                            name = p?.displayName ?: sh("Oyuncu", "Player"), size = 52.dp,
                            frameId = rememberPlayerFrame(p?.id), accent = LobbyBrand.Gold,
                            visible = p?.avatarVisibility != "hidden", isPro = p?.isVip == true)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(p?.displayName?.ifBlank { null } ?: sh("Oyuncu", "Player"), Modifier.weight(1f, fill = false), color = Color.White,
                                fontSize = 18.sp, style = premiumNameStyle(SonHarfCosmetics.nameStyleId),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            AdminBadge(p?.id, 17.dp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LobbyPill(sh("Başarı ", "Win ") + "%$winRate")
                            LobbyPill("${p?.rating ?: 1000} RP", gold = true)
                        }
                    }
                    Surface(onClick = { leagueInfo = true }, shape = RoundedCornerShape(14.dp), color = LobbyBrand.Chip) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, sh("Lig nedir?", "League info"), tint = LobbyBrand.Gold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lobbyLeagueName(league.leagueName), color = Color.White, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LobbyGameCard(R.drawable.arena_duel, sh("Son Harf", "Last Letter"),
                        sh("Yeni Oyun", "New Game") + " · 1v1", Color(0xFF137D60), Color(0xFF063C40), onClick = onLastLetter)
                    LobbyGameCard(R.drawable.arena_siege, sh("Kelime Kuşatması", "Word Siege"),
                        sh("Alanı fethet", "Claim territory"), Color(0xFFAD5132), Color(0xFF522C36),
                        onClick = onNewGame, enabled = GameAvailability.wordSiege)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LobbyGameCard(R.drawable.arena_workshop, sh("Kelime Atölyesi", "Word Workshop"),
                        workshopStatus, Color(0xFF7451AA), Color(0xFF362A59),
                        onClick = onWorkshop, enabled = GameAvailability.wordWorkshop)
                    LobbyGameCard(R.drawable.arena_hunt, sh("Kelime Avı", "Word Hunt"),
                        sh("Günün kelimesi", "Daily word"), Color(0xFF227AA7), Color(0xFF103656),
                        onClick = onHunt, enabled = GameAvailability.wordHunt)
                }
                LobbyBigButton(Icons.Rounded.GridView, sh("Oyunlarım", "My Games"), LobbyBrand.Chip, LobbyBrand.NavBar,
                    Modifier.fillMaxWidth(), badge = waitingForMe, onClick = {
                        me?.let { SeenBadges.markSeen(myGamesBadgeKey(it)) }
                        waitingForMe = 0
                        onMyGames()
                    })
            }
            HomeSecureAccountBanner(me)
            // Room to scroll the last card clear of the home friend at the bottom.
            Spacer(Modifier.height(if (eveHere) 140.dp else 96.dp))
        }
        // Eve, the 3D forest friend, roams the lobby for her owners. Her 3D view is released
        // whenever the app is in the background (no GPU or battery use there).
        if (eveHere && foreground) EveHomeFriend(
            playerName = p?.displayName,
            modifier = Modifier.matchParentSize().padding(start = 2.dp, bottom = 2.dp),
            throneRank = EveOwnership.status?.currentRank ?: -1,
            tournamentLive = workshopStatus.startsWith("Turnuva açık") || workshopStatus.startsWith("Tournament live"),
        )
        // Otherwise owned mascots keep floating over the lobby on the right; they take no row.
        if (!eveHere) WordSiegeMascotCompanion(
            anchors = listOf(Offset(.86f, .17f), Offset(.14f, .17f)),
            mascotSize = 70.dp, positionKey = "home",
            moveId = null, lastMoveMine = false, playerTurn = false,
            modifier = Modifier.matchParentSize(),
            playerName = p?.displayName, playerGender = p?.gender,
            stageY = .5f, greetAloud = true,
        )
        // A brand-new player is welcomed by Obi once, with a short tour of the game.
        MascotWelcomeTour(playerName = p?.displayName, accountCreatedAt = p?.createdAt)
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
                            .onSuccess {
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

/** A game row: icon on the left, name and one live line in the middle, an arrow on the right. */
@Composable
internal fun ArenaHarbour(modifier: Modifier) {
    Box(modifier) {
        Image(rememberArtPainter(R.drawable.arena_bosphorus, 1250), null,
            modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop,
            alignment = Alignment.Center)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            LobbyBrand.NavBar.copy(alpha = .18f), Color.Transparent, Color.Transparent, LobbyBrand.NavBar.copy(alpha = .8f)))))
    }
}

@Composable
private fun RowScope.LobbyGameCard(
    icon: Int, title: String, detail: String, light: Color, base: Color,
    onClick: () -> Unit, enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(19.dp)
    Surface(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f).sonHarfPressScale().duelEntrance(),
        shape = shape, color = base, border = BorderStroke(1.dp, Brush.verticalGradient(listOf(
            Color(0xFFFFE0A0).copy(alpha = .8f), Color.White.copy(alpha = .2f))))) {
        Box(Modifier.background(Brush.verticalGradient(listOf(light, base)))) {
            Canvas(Modifier.matchParentSize()) {
                val r = size.height * .59f
                val hub = Offset(size.width * .5f, size.height * .29f)
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .25f), Color.Transparent), hub, r), r, hub)
                for (i in 0..2) drawCircle(Color.White.copy(alpha = .08f), r * (.62f + i * .21f), hub,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(icon), null, modifier = Modifier.size(if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 790) 44.dp else 54.dp))
                Text(title, color = Color.White, fontSize = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 370) 13.sp else 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(detail, color = Color(0xFFFFE3AE), fontSize = 11.sp, lineHeight = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(9.dp).size(20.dp)
                    .background(Color.Black.copy(alpha = .22f), CircleShape).padding(2.dp))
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

@Composable
private fun LobbyPill(text: String, info: Boolean = false, gold: Boolean = false, onClick: (() -> Unit)? = null) {
    Surface(onClick = onClick ?: {}, enabled = onClick != null, shape = RoundedCornerShape(10.dp), color = LobbyBrand.Chip) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = if (gold) LobbyBrand.Gold else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (info) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.HelpOutline, sh("Bu ne?", "What is this?"), tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun LobbyBigButton(icon: ImageVector, label: String, color: Color, edge: Color, modifier: Modifier,
    badge: Int = 0, onClick: () -> Unit) {
    Box(modifier) {
        DuelAction(onClick = onClick, color = color, edge = edge, label = label,
            modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Row(Modifier.padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
                Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black,
                    maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
            }
        }
        CornerNotificationBadge(badge)
    }
}

/** Flat five-tab bar (Mağaza · Taht · Oyna · Arkadaşlar · Profil); Oyna is a green letter-tile. */
@Composable
internal fun LobbyBottomBar(selected: Int, badges: Map<Int, Int> = emptyMap(), onSelect: (Int) -> Unit) {
    val items = listOf(
        Icons.Rounded.ShoppingCart to sh("Mağaza", "Store"),
        Icons.Rounded.EmojiEvents to sh("Taht", "Throne"),
        Icons.Rounded.PlayArrow to sh("Oyna", "Play"),
        Icons.Rounded.Groups to sh("Arkadaşlar", "Friends"),
        Icons.Rounded.Person to sh("Profil", "Profile"),
    )
    Row(Modifier.fillMaxWidth().background(LobbyBrand.NavBar).navigationBarsPadding().height(72.dp),
        verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { index, (icon, label) ->
            val active = selected == index
            Column(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = label) { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                // The badge sits outside the clipped icon plate, so it is never cut off.
                Box {
                    Box(Modifier.size(width = if (index == 2) 46.dp else 52.dp, height = if (index == 2) 40.dp else 30.dp)
                        .clip(RoundedCornerShape(if (index == 2) 12.dp else 15.dp))
                        .background(when {
                            index == 2 -> LobbyBrand.Play
                            active -> LobbyBrand.Gold.copy(alpha = .22f)
                            else -> Color.Transparent
                        }), contentAlignment = Alignment.Center) {
                        Icon(icon, label, tint = if (active && index != 2) LobbyBrand.Gold else Color.White,
                            modifier = Modifier.size(if (index == 2) 30.dp else 26.dp))
                    }
                    CornerNotificationBadge(badges[index] ?: 0, small = true)
                }
                Spacer(Modifier.height(3.dp))
                Text(label, color = if (active) LobbyBrand.Gold else Color.White.copy(alpha = .85f), fontSize = 12.sp,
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
