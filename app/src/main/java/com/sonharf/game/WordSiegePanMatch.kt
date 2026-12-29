package com.sonharf.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonharf.game.data.OnlineGameBackend
import com.sonharf.game.data.getVipEntitlements
import com.sonharf.game.data.previewPremiumWordSiegeMove
import com.sonharf.game.data.WordSiegePlacement
import com.sonharf.game.data.ProfileDto
import com.sonharf.game.data.WordSiegeCellDto
import com.sonharf.game.data.WordSiegeGameDto
import com.sonharf.game.data.WordSiegeMoveDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private val PanSiegeTile get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.ivory else Color(0xFFF7E3A6)
private val PanSiegeTileBorder get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bevel else Color(0xFFC9A560)
private val PanSiegeBoardSurface = Color(0xFFEFE7D2)
private val PanSiegeFrameNavy get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.frame else Color(0xFF102C4C)
private val PanSiegeFrameEdge get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.frameEdge else Color(0xFF9EC7D8)
private val PanSiegeFrameInner get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.frameShade else Color(0xFFD7E7ED)
private val PanSiegeNeutral get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.empty else Color(0xFFF3EEDF)
private val PanSiegeMine get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.mine else Color(0xFF2E9E54)
private val PanSiegeRival get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.rival else Color(0xFFD83B35)
private val PanSiegeNeutralBorder get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.emptyEdge else Color(0xFFDCD3BD)
private val PanSiegeBonusBorder get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonusBorder else Color(0xFFC9BFA5)
private val PanSiegeMineBorder get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.mine else Color(0xFF58C07A)
private val PanSiegeRivalBorder get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.rival else Color(0xFFEE6F69)
private val PanSiegeBonus2H get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonus2H else Color(0xFFE0F3EF)
private val PanSiegeBonus3H get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonus3H else Color(0xFFC3E7DF)
private val PanSiegeBonus2K get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonus2K else Color(0xFFFFF0D3)
private val PanSiegeBonus3K get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonus3K else Color(0xFFF6D596)
private val PanSiegeBonus4K get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonus4K else Color(0xFFF3E8CD)
private val PanSiegeBonusStar get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonusStar else Color(0xFFFBEBB5)
private val PanSiegeLastMove = Color(0xFFE0A82E)
private val PanSiegeDefinitionBadge = Color(0xFF5C8299)
private val PanSiegeBonusLabel get() = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.bonusLabel else Color(0xFF3F4A5A)
private val PanSiegeCellSize = 52.dp
internal const val WORD_SIEGE_BOT_FALLBACK_DELAY_MS = 15_000L

@Composable
internal fun WordSiegePanMatch(
    game: WordSiegeGameDto,
    me: String?,
    profiles: Map<String, ProfileDto>,
    moves: List<WordSiegeMoveDto>,
    placements: Map<Int, Int>,
    selectedRackIndex: Int?,
    busy: Boolean,
    notice: String?,
    onBack: () -> Unit,
    onBoardCell: (Int) -> Unit,
    onRackTile: (Int) -> Unit,
    onSubmit: () -> Unit,
    onPass: () -> Unit,
    onExchange: () -> Unit,
    onChat: () -> Unit,
    onForfeit: () -> Unit,
    onCancelWaiting: () -> Unit,
    /** Finger-dragged tiles replace the pending placements (drag-and-drop). */
    onPlacementsChange: (Map<Int, Int>) -> Unit = {},
    onDropPlacement: ((Int, Int?, Int?) -> Unit)? = null,
    onReplay: () -> Unit = onBack,
    onContinue: (WordSiegeGameDto) -> Unit = {},
) {
    var resultDismissed by androidx.compose.runtime.saveable.rememberSaveable(game.id) { mutableStateOf(false) }
    if (game.status == "finished") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack, enabled = !busy) { Text(sh("OYUNLARIM", "MY GAMES")) }
            PanSiegeFinishedCard(game, me, playAnimation = !resultDismissed, onResultDismissed = { resultDismissed = true })
            SiegePostMatchPanel(game, onReplay, busy, onContinue)
            notice?.let { Text(it, color = Hf.Red) }
        }
        return
    }
    val mine = me?.let(profiles::get)
    val opponentId = if (me == game.playerOneId) game.playerTwoId else game.playerOneId
    val opponent = opponentId?.let(profiles::get)
    val myOwner = if (me == game.playerOneId) 1 else 2
    val rivalOwner = if (myOwner == 1) 2 else 1
    val myTurn = game.status == "playing" && game.currentPlayerId == me
    val rack = if (me == game.playerOneId) game.playerOneRack else game.playerTwoRack.orEmpty()
    val canAct = myTurn && !busy
    // Mascot hints: three per match (a word the rack can make, worked out off the main thread).
    val hintContext = androidx.compose.ui.platform.LocalContext.current
    val hintScope = rememberCoroutineScope()
    val hintKey = "siege:${game.id}"
    var hintsUsed by remember(game.id) { mutableIntStateOf(MatchHintLedger.used(hintContext, hintKey)) }
    var hintRequest by remember(game.id) { mutableStateOf<Pair<Int, String>?>(null) }
    var hintBusy by remember(game.id) { mutableStateOf(false) }
    // The hint move's cells: its tiles are placed for the player and the mascot flies there.
    var hintCells by remember(game.id) { mutableStateOf<List<Int>>(emptyList()) }
    // The coroutine checks the live game, not the one captured when the hint was asked.
    val currentGame = rememberUpdatedState(game to moves.lastOrNull()?.id)
    val hintsLeft = (MascotHints.HINTS_PER_MATCH - hintsUsed).coerceAtLeast(0)
    fun askHint() {
        if (hintBusy || hintsLeft <= 0 || !canAct) return
        hintBusy = true
        val boardSnapshot = game.board
        val rackSnapshot = rack
        val moveKey = moves.lastOrNull()?.id
        val latestGame = currentGame
        hintScope.launch {
            // Same as practice: the best move this rack can play on the real board, worked out off
            // the main thread on a copy where "mine" is owner 1, then placed for the player to confirm.
            val move = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    if (!com.sonharf.game.data.SharedDictionaryService.hasSnapshot(game.language)) {
                        com.sonharf.game.data.SharedDictionaryService.restorePersisted(hintContext, game.language)
                    }
                    val state = WordSiegePracticeState(
                        board = boardSnapshot.map { cell ->
                            cell.copy(owner = when (cell.owner) { 0 -> 0; myOwner -> 1; else -> 2 })
                        },
                        bag = "",
                        playerRack = rackSnapshot,
                        botRack = "",
                        language = game.language,
                        currentOwner = 1,
                    )
                    WordSiegePracticeEngine.hintMove(state)
                }
            }.getOrNull()
            hintBusy = false
            // The turn moved on while it was thinking: say nothing stale.
            if (latestGame.value.second != moveKey || latestGame.value.first.board != boardSnapshot) return@launch
            hintsUsed += 1
            MatchHintLedger.record(hintContext, hintKey, hintsUsed)
            val key = (hintRequest?.first ?: 0) + 1
            if (move != null) {
                onPlacementsChange(move.placements)
                hintCells = move.placements.keys.sorted()
                val word = MascotHints.full(move.primaryWord, game.language)
                hintRequest = key to sh(
                    "Tam buraya: $word (+${move.wordScore} puan). Taşları yerleştirdim, onayla!",
                    "Right here: $word (+${move.wordScore} points). Tiles placed, confirm it!",
                )
            } else {
                hintCells = emptyList()
                hintRequest = key to sh(
                    "Bu harflerle oynanacak kelime yok. DEĞİŞTİR ile harflerini yenile.",
                    "No playable word with these letters. Use EXCHANGE for new ones.",
                )
            }
        }
    }
    val lastMove = moves.lastOrNull()
    val myAreaCount = panSiegeAreaCount(game, myOwner)
    val rivalAreaCount = panSiegeAreaCount(game, rivalOwner)
    val myWordPoints = panSiegeWordScore(game, myOwner)
    val rivalWordPoints = panSiegeWordScore(game, rivalOwner)
    val myTerritoryPoints = if (myOwner == 1) game.playerOneAreaScore else game.playerTwoAreaScore
    val rivalTerritoryPoints = if (rivalOwner == 1) game.playerOneAreaScore else game.playerTwoAreaScore
    val myTargetScore = WordSiegeFinalRules.scoreWithTerritoryLedger(myWordPoints, myTerritoryPoints)
    val rivalTargetScore = WordSiegeFinalRules.scoreWithTerritoryLedger(rivalWordPoints, rivalTerritoryPoints)
    val boardOwners = remember(game.id,game.board,lastMove?.id) { game.board.map { it.owner } }
    val captureTracker = remember(game.id) {
        WordSiegeCaptureTracker(
            initialUpdateKey = lastMove?.id?.toString(),
            initialOwners = boardOwners,
        )
    }
    var captureQueue by remember(game.id) { mutableStateOf<List<WordSiegeCaptureBatch>>(emptyList()) }
    var pendingMyCapturePoints by remember(game.id) { mutableIntStateOf(0) }
    var pendingRivalCapturePoints by remember(game.id) { mutableIntStateOf(0) }
    var pendingMyLossPoints by remember(game.id) { mutableIntStateOf(0) }
    var pendingRivalLossPoints by remember(game.id) { mutableIntStateOf(0) }
    var myScoreArrivalTick by remember(game.id) { mutableIntStateOf(0) }
    var rivalScoreArrivalTick by remember(game.id) { mutableIntStateOf(0) }
    var myScoreLossTick by remember(game.id) { mutableIntStateOf(0) }
    var rivalScoreLossTick by remember(game.id) { mutableIntStateOf(0) }
    var myScoreTargetInWindow by remember(game.id) { mutableStateOf(Offset.Unspecified) }
    var rivalScoreTargetInWindow by remember(game.id) { mutableStateOf(Offset.Unspecified) }

    val moveOwner = when (lastMove?.playerId) {
        game.playerOneId -> 1
        game.playerTwoId -> 2
        else -> null
    }
    val captureCandidate = captureTracker.preview(
        updateKey = lastMove?.id?.toString(),
        currentOwners = boardOwners,
        capturingOwner = moveOwner,
        expectedCaptured = lastMove?.capturedCells ?: 0,
    )
    val candidateAlreadyQueued = captureCandidate?.let { candidate ->
        captureQueue.any { it.updateKey == candidate.updateKey }
    } ?: false
    val candidateMyPoints =
        if (!candidateAlreadyQueued && captureCandidate?.owner == myOwner) captureCandidate.points else 0
    val candidateRivalPoints =
        if (!candidateAlreadyQueued && captureCandidate?.owner == rivalOwner) captureCandidate.points else 0
    val candidateMyLoss =
        if (!candidateAlreadyQueued && captureCandidate?.owner == rivalOwner) captureCandidate.opponentLossPoints else 0
    val candidateRivalLoss =
        if (!candidateAlreadyQueued && captureCandidate?.owner == myOwner) captureCandidate.opponentLossPoints else 0
    val displayedMyScore = wordSiegeDisplayedScore(
        myTargetScore, pendingMyCapturePoints + candidateMyPoints, pendingMyLossPoints + candidateMyLoss,
    )
    val displayedRivalScore = wordSiegeDisplayedScore(
        rivalTargetScore, pendingRivalCapturePoints + candidateRivalPoints, pendingRivalLossPoints + candidateRivalLoss,
    )

    LaunchedEffect(lastMove?.id, boardOwners) {
        val move = lastMove ?: return@LaunchedEffect
        val owner = when (move.playerId) {
            game.playerOneId -> 1
            game.playerTwoId -> 2
            else -> return@LaunchedEffect
        }
        val batch = captureTracker.preview(
            updateKey = move.id.toString(),
            currentOwners = boardOwners,
            capturingOwner = owner,
            expectedCaptured = move.capturedCells,
        ) ?: return@LaunchedEffect
        captureTracker.consume(batch, boardOwners)
        if (captureQueue.none { it.updateKey == batch.updateKey }) {
            captureQueue = captureQueue + batch
            SonHarfSoundFx.castleCapture()
            if (batch.owner == myOwner) {
                pendingMyCapturePoints += batch.points
                pendingRivalLossPoints += batch.opponentLossPoints
            } else if (batch.owner == rivalOwner) {
                pendingRivalCapturePoints += batch.points
                pendingMyLossPoints += batch.opponentLossPoints
            }
        }
    }

    val activeCapture = captureQueue.firstOrNull()
    val captureEffect = activeCapture?.let { batch ->
        WordSiegeCaptureEffect(
            batch = batch,
            targetInWindow = if (batch.owner == myOwner) myScoreTargetInWindow else rivalScoreTargetInWindow,
            accent = if (batch.owner == myOwner) PanSiegeMineBorder else PanSiegeRivalBorder,
            onCubeArrived = { index ->
                if (batch.owner == myOwner) {
                    pendingMyCapturePoints =
                        (pendingMyCapturePoints - WORD_SIEGE_CAPTURE_POINTS_PER_CUBE).coerceAtLeast(0)
                    myScoreArrivalTick += 1
                    if (index in batch.opponentIndices) {
                        pendingRivalLossPoints =
                            (pendingRivalLossPoints - WORD_SIEGE_OPPONENT_LOSS_PER_CUBE).coerceAtLeast(0)
                        rivalScoreLossTick += 1
                    }
                } else {
                    pendingRivalCapturePoints =
                        (pendingRivalCapturePoints - WORD_SIEGE_CAPTURE_POINTS_PER_CUBE).coerceAtLeast(0)
                    rivalScoreArrivalTick += 1
                    if (index in batch.opponentIndices) {
                        pendingMyLossPoints =
                            (pendingMyLossPoints - WORD_SIEGE_OPPONENT_LOSS_PER_CUBE).coerceAtLeast(0)
                        myScoreLossTick += 1
                    }
                }
            },
            onFinished = {
                captureQueue = captureQueue.filterNot { it.updateKey == batch.updateKey }
            },
        )
    }
    val myMapControl = ((myAreaCount * 100f) / WordSiegeBoardSpec.CellCount).toInt().coerceIn(0, 100)
    val rivalMapControl = ((rivalAreaCount * 100f) / WordSiegeBoardSpec.CellCount).toInt().coerceIn(0, 100)
    val displayedCurrentPlayerId = game.currentPlayerId
    var fallbackPracticeActive by remember(game.id) { mutableStateOf(false) }
    var shuffleSeed by remember(game.id) { mutableIntStateOf(0) }
    var boardViewportMode by remember(game.id) { mutableStateOf(WordSiegeBoardViewportMode.FIT) }
    val visualMyTurn = game.status == "playing" && displayedCurrentPlayerId == me
    val rackOrder = remember(rack, shuffleSeed) {
        if (shuffleSeed == 0) rack.indices.toList() else wordSiegeShuffledRackIndices(rack.length, shuffleSeed)
    }
    val readyFeedback = wordSiegeValidationFeedback(
        placementsCount = placements.size,
        turkish = !SonHarfUiState.isEnglish,
    )
    val tileDrag = remember(game.id) { WordSiegeTileDrag() }
    // Local validity remains free. Paid score data comes from the entitlement-gated RPC.
    val premiumBackend = remember { OnlineGameBackend() }
    var scoreAccess by remember(game.id) { mutableStateOf(false) }
    var scoreRetry by remember(game.id) { mutableIntStateOf(0) }
    var scoreError by remember(game.id) { mutableStateOf(false) }
    var pendingScore by remember(game.id) { mutableStateOf<Int?>(null) }
    var pendingValid by remember(game.id) { mutableStateOf(false) }
    LaunchedEffect(game.id, game.moveCount, scoreRetry) {
        runCatching { premiumBackend.getVipEntitlements() }
            .onSuccess { scoreAccess = it.scoreCalculatorAccess; scoreError = false }
            .onFailure { scoreError = true }
    }
    LaunchedEffect(placements, game.board, rack, canAct, scoreAccess, scoreRetry) {
        pendingScore = null
        pendingValid = false
        if (placements.isEmpty() || !canAct) return@LaunchedEffect
        val tiles = placements.toMap()
        delay(150L)
        pendingValid = withContext(Dispatchers.Default) {
            runCatching { WordSiegePracticeEngine.previewValidScore(game.board, rack, tiles, game.language) }.getOrNull() != null
        }
        if (scoreAccess) {
            val orientation = runCatching { WordSiegeFinalRules.detectOrientation(game.board, tiles.keys) }.getOrNull()
                ?: return@LaunchedEffect
            runCatching {
                premiumBackend.previewPremiumWordSiegeMove(game.id,
                    tiles.entries.sortedBy { it.key }.map { WordSiegePlacement(index=it.key,rackIndex=it.value) },
                    orientation == WordSiegeOrientation.HORIZONTAL)
            }.onSuccess {
                pendingValid = it.valid
                pendingScore = it.totalScore.takeIf { _ -> it.valid }
                scoreError = false
            }.onFailure { scoreError = true }
        }
    }
    fun dropTile(rackIndex: Int, fromCell: Int?, target: Int?) {
        if (!canAct) return
        if (onDropPlacement != null) onDropPlacement(rackIndex, fromCell, target)
        else onPlacementsChange(wordSiegeDropTile(placements, game.board, rackIndex, fromCell, target, allowRackReplacement = false))
    }

    LaunchedEffect(game.id, game.status) {
        if (game.status == "waiting") {
            delay(WORD_SIEGE_BOT_FALLBACK_DELAY_MS)
            fallbackPracticeActive = true
        } else {
            fallbackPracticeActive = false
        }
    }

    if (fallbackPracticeActive && game.status == "waiting") {
        WordSiegePracticeScreen(
            onExit = { fallbackPracticeActive = false },
            matchmakingFallback = true,
        )
        return
    }

    var scoreDetails by remember { mutableStateOf(false) }
    SiegeGameTheme {
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(WordSiegeGameUi.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (boardViewportMode == WordSiegeBoardViewportMode.FIT) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, sh("Oyunlar", "Games"), tint = WordSiegeGameUi.Text)
            }
            Column(Modifier.weight(1f)) {
                Text(sh("KELİME KUŞATMASI", "WORD SIEGE"), color = WordSiegeGameUi.Text, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    if (game.status == "playing") {
                        if (visualMyTurn) sh("SIRA SENDE", "YOUR TURN") else sh("RAKİPTE", "RIVAL'S TURN")
                    } else panSiegeStatusLabel(game, me),
                    color = if (visualMyTurn) PanSiegeMineBorder else PanSiegeRivalBorder,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            if (scoreDetails) TextButton(onClick = { scoreDetails = false }) { Text(sh("Küçült", "Collapse"), fontSize = 10.sp) }
            IconButton(onClick = onForfeit, enabled = game.status == "playing" && !busy, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Flag, sh("Pes et", "Forfeit"), tint = WordSiegeGameUi.Red)
            }
        }

        }

        if ((!scoreDetails || boardViewportMode != WordSiegeBoardViewportMode.FIT) && game.status == "playing") {
            PanSiegeCompactScoreStrip(
                mine = mine,
                myName = mine?.displayName ?: sh("Sen", "You"),
                myScore = displayedMyScore,
                myActive = displayedCurrentPlayerId == me,
                rival = opponent,
                rivalName = opponent?.displayName ?: sh("Rakip", "Rival"),
                rivalScore = displayedRivalScore,
                rivalActive = displayedCurrentPlayerId == opponentId,
                bagCount = game.bag.length,
                onDetails = if (boardViewportMode == WordSiegeBoardViewportMode.FIT) ({ scoreDetails = true }) else null,
                onMyScoreCenter = { myScoreTargetInWindow = it },
                onRivalScoreCenter = { rivalScoreTargetInWindow = it },
            )
        } else
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PanSiegePlayerCard(
                profile = mine,
                fallbackName = sh("Sen", "You"),
                score = displayedMyScore,
                wordPoints = myWordPoints,
                territoryPoints = myTerritoryPoints,
                areaCount = myAreaCount,
                accent = PanSiegeMineBorder,
                active = displayedCurrentPlayerId == me,
                leading = myTargetScore > rivalTargetScore,
                modifier = Modifier.weight(1f),
                scoreArrivalTick = myScoreArrivalTick,
                scoreLossTick = myScoreLossTick,
                onScoreCenterChanged = { myScoreTargetInWindow = it },
                nameStyleId = SonHarfCosmetics.nameStyleId,
            )
            PanSiegePlayerCard(
                profile = opponent,
                fallbackName = if (game.status == "waiting") sh("Rakip aranıyor", "Finding rival") else sh("Rakip", "Rival"),
                score = displayedRivalScore,
                wordPoints = rivalWordPoints,
                territoryPoints = rivalTerritoryPoints,
                areaCount = rivalAreaCount,
                accent = PanSiegeRivalBorder,
                active = displayedCurrentPlayerId == opponentId,
                leading = rivalTargetScore > myTargetScore,
                modifier = Modifier.weight(1f),
                scoreArrivalTick = rivalScoreArrivalTick,
                scoreLossTick = rivalScoreLossTick,
                onScoreCenterChanged = { rivalScoreTargetInWindow = it },
                mascot = rememberRivalMascot(opponent?.id),
            )
        }


        if (game.status == "waiting") {
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                color = WordSiegeGameUi.Surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, WordSiegeGameUi.Border),
            ) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = SiegePurple)
                    Spacer(Modifier.height(12.dp))
                    Text(sh("RAKİP ARANIYOR", "FINDING A RIVAL"), color = WordSiegeGameUi.Text, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        sh(
                            "15 saniye içinde rakip bulunmazsa geçici AI maçı hemen başlayacak. Gerçek rakip araması arka planda sürecek.",
                            "If no rival is found within 15 seconds, a temporary AI match starts immediately while real matchmaking continues in the background.",
                        ),
                        color = WordSiegeGameUi.Muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onCancelWaiting, enabled = !busy, border = BorderStroke(1.dp, WordSiegeGameUi.Red)) {
                        Text(sh("ARAMAYI İPTAL ET", "CANCEL SEARCH"), color = WordSiegeGameUi.Red, fontWeight = FontWeight.Bold)
                    }
                }
            }
            notice?.let { PanSiegeNotice(it) }
            return@Column
        }

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
        PanSiegeBoard(
            gameId = game.id,
            language = game.language,
            board = game.board,
            rack = rack,
            placements = placements,
            myOwner = myOwner,
            enabled = canAct,
            playerTurn = myTurn,
            lastMoveMine = lastMove?.playerId == me,
            lastMove = lastMove,
            captureEffect = captureEffect,
            viewportMode = boardViewportMode,
            onViewportModeChange = { boardViewportMode = it },
            modifier = Modifier.fillMaxSize(),
            mascotSignal = lastMove?.let { move ->
                val mineMove = move.playerId == me
                when {
                    mineMove && move.primaryWord.length >= 8 ->
                        WordSiegeMascotSignal("rare:${move.id}", WordSiegeMascotEvent.RARE_WORD, word = move.primaryWord)
                    mineMove && (move.totalScore >= 25 || move.capturedCells >= 3 || move.opponentCaptured > 0) ->
                        WordSiegeMascotSignal("big:${move.id}", WordSiegeMascotEvent.BIG_PRAISE, word = move.primaryWord)
                    mineMove -> WordSiegeMascotSignal("ok:${move.id}", WordSiegeMascotEvent.PRAISE, word = move.primaryWord)
                    move.totalScore >= 25 || move.opponentCaptured > 0 ->
                        WordSiegeMascotSignal("rival:${move.id}", WordSiegeMascotEvent.RIVAL_STRONG)
                    rivalTargetScore - myTargetScore >= 40 ->
                        WordSiegeMascotSignal("behind:${move.id}", WordSiegeMascotEvent.BEHIND)
                    else -> null
                }
            },
            mascotOutcome = if (game.status == "finished") {
                when (game.winnerId) {
                    null -> WordSiegeMascotOutcome.DRAW
                    me -> WordSiegeMascotOutcome.WIN
                    else -> WordSiegeMascotOutcome.LOSS
                }
            } else {
                null
            },
            playerName = mine?.displayName,
            playerGender = mine?.gender,
            tileDrag = tileDrag,
            onTileDrop = ::dropTile,
            pendingValid = pendingValid,
            pendingScore = pendingScore.takeIf { scoreAccess },
            onCell = onBoardCell,
            onChat = onChat,
            hint = hintRequest,
            hintCells = hintCells,
        )
        SiegeMoveAccent(
            eventKey = lastMove?.id?.toString(),
            label = lastMove?.let { move ->
                when {
                    move.opponentCaptured > 0 -> sh("KÜP ELE GEÇİRİLDİ · ${move.opponentCaptured}", "CUBES CAPTURED · ${move.opponentCaptured}")
                    move.totalScore >= 25 -> sh("GÜÇLÜ HAMLE · +${move.totalScore}", "POWER MOVE · +${move.totalScore}")
                    else -> sh("${move.primaryWord} · +${move.totalScore}", "${move.primaryWord} · +${move.totalScore}")
                }
            }.orEmpty(),
            accent = if (lastMove?.playerId == me) PanSiegeMineBorder else PanSiegeRivalBorder,
            modifier = Modifier.matchParentSize(), bannerTop = 10.dp,
        )
        }

        if (game.status == "playing") {
            if (scoreError) TextButton(onClick = { scoreRetry++ }, contentPadding = PaddingValues(0.dp)) {
                Text(sh("Önizleme alınamadı · Yenile", "Preview unavailable · Retry"), color = WordSiegeGameUi.Gold, fontSize = 9.sp)
            }
            if (boardViewportMode == WordSiegeBoardViewportMode.FIT) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (placements.isNotEmpty()) {
                        Text(readyFeedback.message, color = PanSiegeMineBorder, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    } else Spacer(Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }

                // Keep the online arena clear; the PRO score remains above the word.
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rackOrder.forEach { rackIndex ->
                    val letter = rack.getOrNull(rackIndex) ?: return@forEach
                    PanSiegeRackTile(
                        letter = letter,
                        selected = selectedRackIndex == rackIndex,
                        used = rackIndex in placements.values || tileDrag.rackIndex == rackIndex,
                        enabled = canAct,
                        modifier = Modifier.weight(1f).wordSiegeTileDragSource(
                            drag = tileDrag,
                            enabled = canAct && rackIndex !in placements.values,
                            rackIndex = rackIndex,
                            fromCell = null,
                            letter = letter,
                            onDrop = ::dropTile,
                        ),
                        onClick = { onRackTile(rackIndex) },
                    )
                }
                repeat((7 - rack.length).coerceAtLeast(0)) { Spacer(Modifier.weight(1f).height(48.dp)) }
            }

            Row(Modifier.fillMaxWidth()) {
                WordSiegeCompactAction(sh("GERİ AL", "UNDO"), Icons.Rounded.Undo,
                    canAct && placements.isNotEmpty(), Modifier.weight(1f)) {
                    placements.keys.lastOrNull()?.let(onBoardCell)
                }
                WordSiegeCompactAction(sh("KARIŞTIR", "SHUFFLE"), Icons.Rounded.Shuffle,
                    canAct && rack.length > 1, Modifier.weight(1f)) {
                    shuffleSeed = if (shuffleSeed == Int.MAX_VALUE) 1 else shuffleSeed + 1
                }
                WordSiegeCompactAction(sh("PAS", "PASS"), Icons.Rounded.SkipNext,
                    canAct, Modifier.weight(1f), onPass)
                WordSiegeCompactAction(sh("DEĞİŞTİR", "EXCHANGE"), Icons.Rounded.SwapHoriz,
                    canAct && game.bag.isNotEmpty(), Modifier.weight(1f), onExchange)
                WordSiegeCompactAction(sh("İPUCU ($hintsLeft)", "HINT ($hintsLeft)"), Icons.Rounded.Lightbulb,
                    canAct && hintsLeft > 0 && !hintBusy, Modifier.weight(1f), ::askHint)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    WordSiegeSideAction(
                        sh("SOHBET", "CHAT"),
                        Icons.Rounded.Chat,
                        modifier = Modifier.width(74.dp),
                        onClick = onChat,
                    )
                    ChatUnreadDot(GameChatBadge.unread)
                }
                Button(
                    onClick = onSubmit,
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                    enabled = canAct && placements.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(40.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PanSiegeMineBorder,
                        contentColor = Color.White,
                        disabledContainerColor = WordSiegeGameUi.DisabledBackground,
                        disabledContentColor = WordSiegeGameUi.DisabledContent,
                    ),
                    contentPadding = PaddingValues(horizontal = 3.dp),
                ) {
                    // PRO's move score now floats above the word on the board.
                    if (busy) CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(sh("HAMLEYİ ONAYLA", "CONFIRM MOVE"), fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
                WordSiegeOnlineBagButton(
                    game = game,
                    modifier = Modifier.width(82.dp),
                )
            }
        } else {
            PanSiegeFinishedCard(game, me, playAnimation = false)
        }

        notice?.let { PanSiegeNotice(it) }
        if (boardViewportMode == WordSiegeBoardViewportMode.FIT) lastMove?.let { PanSiegeLastMoveInfo(it) }
        if (game.status == "playing") {
            WordSiegeTurnStrip(
                text = if (visualMyTurn) sh("SIRA SENDE • Kelimeni oluştur", "YOUR TURN • Build your word") else sh("RAKİP OYNUYOR", "RIVAL IS PLAYING"),
                playerTurn = visualMyTurn,
                playerAccent = PanSiegeMineBorder,
                rivalAccent = PanSiegeRivalBorder,
            )
        }
    }
    WordSiegeTileDragOverlay(tileDrag)
    }
    }
}

@Composable
private fun PanSiegeBoard(
    gameId: String,
    language: String = "tr",
    board: List<WordSiegeCellDto>,
    rack: String,
    placements: Map<Int, Int>,
    myOwner: Int,
    enabled: Boolean,
    playerTurn: Boolean,
    lastMoveMine: Boolean,
    lastMove: WordSiegeMoveDto?,
    captureEffect: WordSiegeCaptureEffect? = null,
    viewportMode: WordSiegeBoardViewportMode,
    onViewportModeChange: (WordSiegeBoardViewportMode) -> Unit,
    modifier: Modifier = Modifier,
    mascotSignal: WordSiegeMascotSignal? = null,
    mascotOutcome: WordSiegeMascotOutcome? = null,
    playerName: String? = null,
    playerGender: String? = null,
    tileDrag: WordSiegeTileDrag? = null,
    onTileDrop: (rackIndex: Int, fromCell: Int?, target: Int?) -> Unit = { _, _, _ -> },
    pendingValid: Boolean = false,
    pendingScore: Int? = null,
    onCell: (Int) -> Unit,
    onChat: () -> Unit,
    hint: Pair<Int, String>? = null,
    hintCells: List<Int> = emptyList(),
) {
    val density = LocalDensity.current
    // Compose rounds each cell individually. Keep the last row, hit tests and artwork aligned.
    val tilePx = siegeCellPixels(with(density) { PanSiegeCellSize.toPx() })
    val boardSide = with(density) { (tilePx * WordSiegeBoardSpec.Size).toDp() }
    val boardPx = tilePx * WordSiegeBoardSpec.Size
    val cacheAllowed = rememberSiegeGridCacheAllowed(boardPx)
    var movingGrid by remember { mutableStateOf(false) }
    var gestureOverview by remember { mutableStateOf(true) }
    var viewport by remember(gameId) { mutableStateOf(IntSize.Zero) }
    var closePan by remember(gameId) { mutableStateOf(Offset.Zero) }
    var initialized by remember(gameId) { mutableStateOf(false) }
    var viewportOriginInWindow by remember(gameId) { mutableStateOf(Offset.Unspecified) }
    val mascotTouches = remember(gameId) { WordSiegeMascotTouchState() }
    var observedMoveId by remember(gameId) { mutableStateOf(lastMove?.id) }
    var actionVfxMoveId by remember(gameId) { mutableStateOf<Long?>(null) }
    var highlightedIndices by remember(gameId) { mutableStateOf<Set<Int>>(emptySet()) }
    val highlightAlpha = remember(gameId) { Animatable(0f) }
    // Two-finger pinch sets the zoom freely between "whole framed board" and the close view; there is
    // no double-tap toggle any more. FIT from the parent means "start zoomed out".
    // The classic light board is the default; a bought skin replaces it; Walnut/Black themes keep their own.
    val boardSkin = WordSiegeBoardSkins.presentation
    val socketGrid = rememberSiegeSocketGrid(board,boardSkin)
    val cachedField = hasCachedSiegeField(boardSkin)
    var userScale by remember(gameId) { mutableStateOf<Float?>(null) }
    val fitScale = remember(viewport, boardPx, boardSkin) {
        wordSiegeSkinnedFitScale(viewport.width.toFloat(), viewport.height.toFloat(), boardPx, boardSkin)
    }
    val maxScale = maxOf(WORD_SIEGE_ONLINE_MAX_CLOSE_SCALE * 1.15f, fitScale)
    val startScale = remember(viewport, boardPx, viewportMode, fitScale) {
        if (viewportMode == WordSiegeBoardViewportMode.FIT) fitScale else wordSiegeOnlineCloseScale(
            viewportWidthPx = viewport.width.toFloat(),
            viewportHeightPx = viewport.height.toFloat(),
            boardWidthPx = boardPx,
        )
    }
    // Zoom and pan change every frame of a pinch. They are read only in derived states, the draw
    // layer and small child scopes, never in this body: reading them here recomposed all 225 cells
    // on every frame, which is what made zooming stutter.
    val closeScaleState = remember(fitScale, maxScale, startScale) {
        derivedStateOf { (userScale ?: startScale).coerceIn(fitScale, maxScale) }
    }
    val transformState = remember(viewport, boardPx, boardSkin, closeScaleState) {
        derivedStateOf {
            val closeScale = closeScaleState.value
            // Pan limits include the skin's frame, so the frame can be seen and never covers cells.
            WordSiegeBoardTransform(
                scale = closeScale,
                pan = clampWordSiegeSkinnedPan(closePan, viewport.width.toFloat(), viewport.height.toFloat(), boardPx, closeScale, boardSkin),
                renderedWidthPx = boardPx * closeScale,
                renderedHeightPx = boardPx * closeScale,
            )
        }
    }
    val transform by transformState
    // Quantised, so the cells only redraw when the visible border width really changes.
    val borderWidthQuarterDp by remember(transformState) {
        derivedStateOf { kotlin.math.round(wordSiegeBoardBorderWidthDp(transform.scale) * 4f) / 4f }
    }
    val overviewMode by remember(closeScaleState, fitScale) { derivedStateOf { if (movingGrid) gestureOverview else closeScaleState.value <= fitScale * 1.3f } }
    // Like Kelimelik: zooming in tells the screen to fold its header into a slim strip, so the board
    // gets that room; zooming back out brings the large cards back. Two thresholds keep the fold
    // from flickering as the board's own size changes with it.
    var zoomedIn by remember(gameId) { mutableStateOf(viewportMode == WordSiegeBoardViewportMode.CLOSE) }
    // The fold waits until the fingers lift: folding mid-pinch resized the board under the fingers,
    // which made the zoom wobble and stutter.
    var pinching by remember(gameId) { mutableStateOf(false) }
    // Decided only when a pinch ends, never because the layout moved. Watching the scale against
    // the fit size let a resize decide it: a notice under the board, or the fold itself, changed
    // the fit size, flipped the fold, resized the board again, and the screen shook up and down
    // without end (worst on tablets).
    val currentGestureTransform by rememberUpdatedState(transformState)
    fun settleFold(fit: Float) {
        val ratio = if (fit > 0f) currentGestureTransform.value.scale / fit else 1f
        if (!zoomedIn && ratio > 1.3f) zoomedIn = true
        else if (zoomedIn && ratio < 1.1f) zoomedIn = false
    }
    LaunchedEffect(zoomedIn) {
        val mode = if (zoomedIn) WordSiegeBoardViewportMode.CLOSE else WordSiegeBoardViewportMode.FIT
        if (mode != viewportMode) onViewportModeChange(mode)
    }
    // The last played word gets a small "?" on its last tile: tapping it shows the word's meaning.
    val lastWord = remember(board, lastMove?.id) {
        lastMove?.let { move -> resolvePracticeLastWord(board, move.placedTiles.map { it.index }.toSet()) }
    }
    var definitionWord by remember(gameId) { mutableStateOf<String?>(null) }
    // Where the mascot should fly (a hint's answer, fresh territory). Only a new place counts as a
    // change, so the pinch moving the board under it does not recompose the mascot every frame.
    val mascotVisitState = remember(hint, hintCells, placements, lastMove, lastMoveMine, viewport, tilePx) {
        derivedStateOf(
            object : SnapshotMutationPolicy<WordSiegeMascotVisit?> {
                override fun equivalent(a: WordSiegeMascotVisit?, b: WordSiegeMascotVisit?) = a?.key == b?.key
            },
        ) {
            if (hint != null && hintCells.isNotEmpty() && placements.keys.containsAll(hintCells)) {
                // A requested hint: fly to the exact spot of the answer word.
                wordSiegeMascotCellVisit(
                    key = "hintmove:${hint.first}",
                    indices = hintCells,
                    transform = transformState.value,
                    cellSizePx = tilePx,
                    viewportWidthPx = viewport.width.toFloat(),
                    viewportHeightPx = viewport.height.toFloat(),
                    kind = WordSiegeMascotVisitKind.ANSWER,
                )
            } else {
                // After a strong capture it may fly over to admire the new territory.
                lastMove?.takeIf { lastMoveMine && (it.capturedCells >= 2 || it.opponentCaptured > 0) }?.let { move ->
                    wordSiegeMascotCellVisit(
                        key = "cap:${move.id}",
                        indices = move.placedTiles.map { it.index },
                        transform = transformState.value,
                        cellSizePx = tilePx,
                        viewportWidthPx = viewport.width.toFloat(),
                        viewportHeightPx = viewport.height.toFloat(),
                        kind = WordSiegeMascotVisitKind.CAPTURE,
                    )
                }
            }
        }
    }
    val mascotVisit by mascotVisitState
    PanSiegeScoped { WordSiegeRegisterBoardHitTest(tileDrag, viewportOriginInWindow, viewport, { transform }, tilePx) }
    val dragHover by remember(tileDrag) { derivedStateOf { tileDrag?.hoverCell } }
    val draggedFrom = tileDrag?.fromCell

    fun clampClosePan(candidate: Offset): Offset = clampWordSiegeSkinnedPan(
        candidate,
        viewport.width.toFloat(),
        viewport.height.toFloat(),
        boardPx,
        closeScaleState.value,
        boardSkin,
    )

    fun centerCloseOn(index: Int): Offset =
        wordSiegeCenteredClosePan(
            index = index,
            viewportWidthPx = viewport.width.toFloat(),
            viewportHeightPx = viewport.height.toFloat(),
            boardWidthPx = boardPx,
            cellSizePx = tilePx,
            scale = closeScaleState.value,
        )

    // The gesture handler outlives recompositions: it reads the latest sizes, scale and pan, and is
    // never restarted mid-pinch (restarting it was what stopped the zoom after a tiny step).
    val gestureFit by rememberUpdatedState(fitScale)
    val gestureMax by rememberUpdatedState(maxScale)
    val gestureBoardPx by rememberUpdatedState(boardPx)
    val gestureViewport by rememberUpdatedState(viewport)
    val gestureSkin by rememberUpdatedState(boardSkin)

    /** Centre button: back to the close view around a cell. */
    fun recenterOn(focusIndex: Int) {
        val target = wordSiegeOnlineCloseScale(viewport.width.toFloat(), viewport.height.toFloat(), boardPx).coerceIn(fitScale, maxScale)
        userScale = target
        closePan = wordSiegeCenteredClosePan(
            index = focusIndex,
            viewportWidthPx = viewport.width.toFloat(),
            viewportHeightPx = viewport.height.toFloat(),
            boardWidthPx = boardPx,
            cellSizePx = tilePx,
            scale = target,
        )
    }

    LaunchedEffect(viewport, gameId, boardPx) {
        if (!initialized && viewport.width > 0 && viewport.height > 0) {
            closePan = centerCloseOn(WordSiegeBoardSpec.CenterIndex)
            initialized = true
            observedMoveId = lastMove?.id
            // Opening a game marks the last word too, so it never has to be searched for.
            lastMove?.let { move ->
                highlightedIndices = move.placedTiles.map { it.index }.filter(WordSiegeBoardSpec::isValidIndex).toSet()
                highlightAlpha.snapTo(WORD_SIEGE_LAST_MOVE_REST_ALPHA)
            }
        } else if (initialized) {
            closePan = clampClosePan(closePan)
        }
    }

    LaunchedEffect(lastMove?.id, viewportMode) {
        val moveId = lastMove?.id
        if (initialized && moveId != null && moveId != observedMoveId) {
            observedMoveId = moveId
            actionVfxMoveId = moveId
            highlightedIndices = lastMove.placedTiles.map { it.index }.filter(WordSiegeBoardSpec::isValidIndex).toSet()
            highlightAlpha.snapTo(0f)
            launch {
                highlightAlpha.animateTo(1f, tween(WORD_SIEGE_LAST_MOVE_ENTER_MS))
                delay(WORD_SIEGE_LAST_MOVE_HOLD_MS.toLong())
                highlightAlpha.animateTo(WORD_SIEGE_LAST_MOVE_REST_ALPHA, tween(WORD_SIEGE_LAST_MOVE_EXIT_MS))
            }
            if (siegeCanFollowMove(viewportMode, movingGrid, tileDrag?.rackIndex, tileDrag?.fromCell)) {
                val indices = lastMove.placedTiles.map { it.index }.filter(WordSiegeBoardSpec::isValidIndex)
                if (indices.isNotEmpty()) {
                    val avgRow = indices.map(WordSiegeBoardSpec::row).average()
                    val avgColumn = indices.map(WordSiegeBoardSpec::column).average()
                    val targetIndex = WordSiegeBoardSpec.index(
                        avgRow.toInt().coerceIn(0, WordSiegeBoardSpec.Size - 1),
                        avgColumn.toInt().coerceIn(0, WordSiegeBoardSpec.Size - 1),
                    )
                    closePan = centerCloseOn(targetIndex)
                }
            }
        }
    }

    val resolvedIndices = remember(actionVfxMoveId, lastMove?.id) {
        val move = lastMove
        if (move != null && actionVfxMoveId == move.id) {
            move.placedTiles.map { it.index }.filter(WordSiegeBoardSpec::isValidIndex).toSet()
        } else {
            emptySet()
        }
    }
    val actionVfxEvents = remember(gameId, placements, actionVfxMoveId, resolvedIndices) {
        buildList {
            placements.toSortedMap().forEach { (index, rackIndex) ->
                if (WordSiegeBoardSpec.isValidIndex(index)) {
                    add(PurchasedBoardVfxEvent("placement:$gameId:$index:$rackIndex", index, PurchasedBoardVfxKind.PLACEMENT))
                }
            }
            resolvedIndices.sorted().forEach { index ->
                add(PurchasedBoardVfxEvent("resolved:$actionVfxMoveId:$index", index, PurchasedBoardVfxKind.RESOLVED))
            }
        }
    }

    Surface(
        modifier = modifier,
        color = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.frame else Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (boardSkin != null) 0.dp else 2.dp, if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.frameEdge else Color(0xFFD2DBE5)),
        shadowElevation = if (WordSiegeWalnutIvory.enabled) 7.dp else 14.dp,
    ) {
      WordSiegeSkinnedBoard(boardSkin, Modifier.fillMaxSize()) { viewportModifier ->
        Box(
            viewportModifier
                .then(
                    if (boardSkin != null) Modifier.clip(RoundedCornerShape(6.dp))
                    else Modifier
                        .padding(5.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.boardGrain else Brush.linearGradient(listOf(Color(0xFFD6CFC1), Color(0xFFD1CABB), Color(0xFFD6CFC1), Color(0xFFCEC6B6))))
                        .border(1.dp, if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.frameShade else Color(0xFFC9A560), RoundedCornerShape(14.dp)),
                )
                .clipToBounds()
                .onGloballyPositioned {
                    viewport = it.size
                    viewportOriginInWindow = it.localToWindow(Offset.Zero)
                }
                .wordSiegeMascotTouchWatcher(mascotTouches)
                // One finger pans, two fingers pinch to zoom around the fingers.
                .pointerInput(gameId) {
                    detectWordSiegeBoardGestures(onEnd = {
                        movingGrid = false
                        if (pinching) { pinching = false; settleFold(gestureFit) }
                    }) { centroid, pan, zoom ->
                        if (!movingGrid) { gestureOverview = currentGestureTransform.value.scale <= gestureFit * 1.3f; movingGrid = true }
                        if (zoom != 1f) pinching = true
                        val before = currentGestureTransform.value
                        val oldScale = before.scale
                        val newScale = (oldScale * zoom).coerceIn(gestureFit, gestureMax)
                        val ratio = if (oldScale > 0f) newScale / oldScale else 1f
                        userScale = newScale
                        closePan = clampWordSiegeSkinnedPan(
                            centroid + (before.pan - centroid) * ratio + pan,
                            gestureViewport.width.toFloat(),
                            gestureViewport.height.toFloat(),
                            gestureBoardPx,
                            newScale,
                            gestureSkin,
                        )
                    }
                },
        ) {
            Column(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(boardSide)
                    .graphicsLayer {
                        translationX = transform.pan.x
                        translationY = transform.pan.y
                        scaleX = transform.scale
                        scaleY = transform.scale
                        transformOrigin = TransformOrigin(0f, 0f)
                        // While a finger moves the board it is drawn once into a cached layer and only
                        // that picture is moved: redrawing 225 rounded, shadowed cells every frame is
                        // what made panning and zooming stutter. It redraws sharp when the fingers lift.
                        compositingStrategy = CompositingStrategy.Auto
                    }
                    // The skin's slab belongs to the board: it zooms and pans with the cells.
                    .wordSiegeBoardFrame(boardSkin, LocalWordSiegePlate.current)
                    // A cached field is a single raster already. Do not create a second
                    // RenderNode at all; purchased noncached skins can still use the pinch cache.
                    .then(if(!cachedField && cacheAllowed) Modifier.graphicsLayer {
                        compositingStrategy = if (movingGrid) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    } else Modifier)
                    .then(socketGrid),
            ) {
                repeat(WordSiegeBoardSpec.Size) { row ->
                    Row {
                        repeat(WordSiegeBoardSpec.Size) { column ->
                            val index = WordSiegeBoardSpec.index(row, column)
                            val placedRackIndex = placements[index]
                            val pendingRackIndex = placedRackIndex?.takeIf { index != draggedFrom }
                            val pending = pendingRackIndex != null
                            val boardCell = board.getOrElse(index) { WordSiegeCellDto(bonus = WordSiegeBoardSpec.bonusAt(index)) }
                            PanSiegeBoardCell(
                                cell = boardCell,
                                pendingLetter = pendingRackIndex?.let(rack::getOrNull),
                                pending = pending,
                                myOwner = myOwner,
                                enabled = enabled,
                                overview = overviewMode,
                                flatSocketGrid = cachedField,
                                size = PanSiegeCellSize,
                                // Only pending tiles use the zoom-dependent outline.
                                borderWidth = if (pending) borderWidthQuarterDp.dp else 0.dp,
                                lastMoveHighlight = { if (index in highlightedIndices) highlightAlpha.value else 0f },
                                showDefinitionBadge = lastWord?.badgeIndex == index && !pending,
                                onDefinitionClick = { lastWord?.word?.let { definitionWord = it } },
                                onClick = { onCell(index) },
                                dropTarget = dragHover == index && boardCell.letter == null,
                                // Keyed on the placed tile so the gesture survives the tile hiding while carried.
                                dragSource = if (placedRackIndex != null) {
                                    Modifier.wordSiegeTileDragSource(
                                        drag = tileDrag,
                                        enabled = enabled,
                                        rackIndex = placedRackIndex,
                                        fromCell = index,
                                        letter = rack.getOrNull(placedRackIndex) ?: ' ',
                                        onDrop = onTileDrop,
                                    )
                                } else Modifier,
                            )
                        }
                    }
                }
            }

            // Overlays follow the zoom in their own scope, so a pinch never redraws the cells.
            if (placements.isNotEmpty() || actionVfxEvents.isNotEmpty() || captureEffect != null) PanSiegeScopedBox(Modifier.matchParentSize()) {
                if (placements.isNotEmpty()) WordSiegePendingMoveBadges(
                    cells = placements.keys.filter { it != draggedFrom }.takeIf { it.size == placements.size }.orEmpty(),
                    transform = transform,
                    cellSizePx = tilePx,
                    valid = pendingValid,
                    score = pendingScore,
                )

                if (actionVfxEvents.isNotEmpty()) PurchasedBoardActionVfxOverlay(
                    events = actionVfxEvents,
                    transform = transform,
                    cellSizePx = tilePx,
                    modifier = Modifier.matchParentSize(),
                )

                captureEffect?.let { effect ->
                    val sourcePositions = effect.batch.indices.associateWith { index ->
                        wordSiegeCaptureCellCenterInWindow(
                            index = index,
                            transform = transform,
                            cellSizePx = tilePx,
                            viewportOriginInWindow = viewportOriginInWindow,
                        )
                    }
                    WordSiegeCaptureFlightOverlay(
                        effect = effect,
                        sourcePositionsInWindow = sourcePositions,
                        anchorOriginInWindow = viewportOriginInWindow,
                    )
                }
            }
            // The mascot sits in its own scope: a pinch changes its target only when the place to
            // visit changes, so it is not rebuilt on every frame of a zoom.
            Box(Modifier.matchParentSize()) {
                // Tapping the mascot sends it flying to another perch.
                if (WordSiegeBoardCompanionPreference.visible) WordSiegeMascotCompanion(
                    anchors = WordSiegeBoardMascotPerches,
                    mascotSize = 76.dp,
                    moveId = lastMove?.id,
                    lastMoveMine = lastMoveMine,
                    playerTurn = playerTurn,
                    modifier = Modifier.matchParentSize().padding(3.dp),
                    moveScore = lastMove?.totalScore ?: 0,
                    capturedCells = lastMove?.capturedCells ?: 0,
                    opponentCaptured = lastMove?.opponentCaptured ?: 0,
                    moveCell = lastMove?.placedTiles?.firstOrNull()?.index,
                    pendingCells = placements.keys,
                    signal = mascotSignal,
                    outcome = mascotOutcome,
                    playerName = playerName,
                    hint = hint,
                    playerGender = playerGender,
                    touches = mascotTouches,
                    visit = mascotVisit,
                )
            }
            // The board stays clear: chat lives in the action row below, and pinching or double-
            // tapping is enough to move around.
        }
      }
    }
    definitionWord?.let { word ->
        WordDefinitionDialog(word = word, language = language, onDismiss = { definitionWord = null })
    }
}

@Composable
private fun PanSiegeLastMoveInfo(move: WordSiegeMoveDto) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = WordSiegeGameUi.Surface,
        border = BorderStroke(1.dp, WordSiegeGameUi.Border),
    ) {
        Text(
            sh(
                "Kelime +${move.wordScore}  •  Küp +${move.areaScore}  •  Toplam +${move.totalScore}",
                "Word +${move.wordScore}  •  Cubes +${move.areaScore}  •  Total +${move.totalScore}",
            ),
            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            color = WordSiegeGameUi.Text,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PanSiegeBoardCell(
    cell: WordSiegeCellDto,
    pendingLetter: Char?,
    pending: Boolean,
    myOwner: Int,
    enabled: Boolean,
    overview: Boolean,
    flatSocketGrid: Boolean,
    size: Dp,
    borderWidth: Dp,
    /** Read at draw time, so the last-move glow animates without recomposing the board. */
    lastMoveHighlight: () -> Float,
    onClick: () -> Unit,
    showDefinitionBadge: Boolean = false,
    onDefinitionClick: () -> Unit = {},
    dropTarget: Boolean = false,
    dragSource: Modifier = Modifier,
) {
    val owner = if (pending) myOwner else cell.owner
    val territoryColor = when {
        owner == 0 -> PanSiegeNeutral
        owner == myOwner -> PanSiegeMine
        else -> PanSiegeRival
    }
    val letter = pendingLetter?.toString() ?: cell.letter
    val useSolidTile = !WordSiegeWalnutIvory.enabled || hasIndependentSiegeMaterial()
    val canPlace = enabled && (cell.letter == null || pending)
    val activeBonus = if (letter == null && !cell.bonusUsed) cell.bonus else null
    if(flatSocketGrid && letter==null){
        SiegeFlatSocketHitTarget(size,activeBonus,overview,PanSiegeBonusLabel,canPlace,onClick,modifier=dragSource,
            dropTarget=dropTarget,lastMoveHighlight=lastMoveHighlight,glowColor=PanSiegeLastMove)
        return
    }
    val bonusSurface = when (activeBonus) {
        "2H" -> PanSiegeBonus2H
        "3H" -> PanSiegeBonus3H
        "2K" -> PanSiegeBonus2K
        "3K" -> PanSiegeBonus3K
        WordSiegeBoardSpec.CenterBonus -> PanSiegeBonus4K
        WordSiegeBoardSpec.StarBonus -> PanSiegeBonusStar
        else -> null
    }
    val baseColor = when {
        pending -> if (WordSiegeWalnutIvory.enabled) territoryColor else PanSiegeTile
        letter != null -> territoryColor
        bonusSurface != null -> bonusSurface
        else -> PanSiegeNeutral
    }
    val displayBase = if (pending && !WordSiegeWalnutIvory.enabled) Color(0xFFF2D680) else baseColor
    val border = when {
        pending -> PanSiegeTileBorder
        letter != null && owner == myOwner -> PanSiegeMineBorder
        letter != null && owner != 0 -> PanSiegeRivalBorder
        activeBonus == WordSiegeBoardSpec.CenterBonus || activeBonus == WordSiegeBoardSpec.StarBonus -> if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.selection else Color(0xFFB07F1E)
        activeBonus != null -> PanSiegeBonusBorder
        else -> PanSiegeNeutralBorder
    }
    val regionGap = 1.25.dp
    val skinPlate = LocalWordSiegePlate.current
    val boardInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    // Board squares are not buttons: no press animation (225 of them used to track touches and
    // shrink even while the board was being panned). A tap still places a tile.

    Box(
        Modifier
            .size(size)
            .then(dragSource)
            .combinedClickable(
                interactionSource = boardInteraction,
                indication = null,
                // No double tap: a single tap places at once, zoom is a two-finger pinch.
                onClick = {
                    dispatchWordSiegeBoardTap(
                        WordSiegeBoardTapAction.PLACE,
                        canPlace,
                        onClick,
                        {},
                    )
                },
            )
            .padding(regionGap)
            .siegeLanding(pending, letter)
            // Raised stones cast a short soft shadow; empty recesses cast none.
            .shadow(if (letter != null && !WordSiegeWalnutIvory.enabled) 2.dp else 0.dp, RoundedCornerShape(7.dp), clip = false)
            .clip(RoundedCornerShape(7.dp))
            .then(
                // On a board skin an empty cell is a stone plate of that skin, bonus tint on top.
                if (letter != null && !WordSiegeWalnutIvory.enabled) Modifier
                else if (letter == null && WordSiegeBoardSkins.presentation == WordSiegeBoardSkin.STONE_KEEP) Modifier.siegeSculptedSocket(activeBonus)
                else if (skinPlate != null && letter == null) Modifier.wordSiegePlateTexture(skinPlate).background(wordSiegeSkinCellOverlay(bonusSurface)).wordSiegeCellBevel(WordSiegeBoardSkins.active?.dark == true)
                else Modifier.background(wordSiegeCellBrush(displayBase, raised = letter != null, walnut = WordSiegeWalnutIvory.enabled))
                    // Classic board: empty and bonus squares are soft framed tiles.
                    .then(if (letter == null && !pending && !WordSiegeWalnutIvory.enabled) Modifier.wordSiegeClassicTileRim(displayBase) else Modifier)
                    // Placed stones are raised like the board's cells, with no outline.
                    .then(if (letter != null && !pending && !WordSiegeWalnutIvory.enabled) Modifier.wordSiegeCellBevel(dark = false) else Modifier),
            )
            .then(if (dropTarget) Modifier.border(3.dp, Color(0xFF2FB36A), RoundedCornerShape(7.dp)) else Modifier)
            .drawWithContent {
                drawContent()
                val glow = lastMoveHighlight()
                if (!dropTarget && glow > 0f) {
                    val stroke = (2.5.dp + 1.dp * glow).toPx()
                    drawRoundRect(
                        color = PanSiegeLastMove.copy(alpha = .6f + .4f * glow),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = if (WordSiegeWalnutIvory.enabled) Modifier.fillMaxSize().padding(if (letter != null && owner != 0) 4.dp else .75.dp)
                .shadow(if (letter != null) 1.5.dp else 0.dp, RoundedCornerShape(7.dp)) else Modifier.fillMaxSize(),
            color = Color.Transparent,
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(
                if (pending) maxOf(if (WordSiegeWalnutIvory.enabled) 1.6.dp else 1.4.dp, borderWidth) else if (WordSiegeWalnutIvory.enabled) .65.dp else .45.dp,
                if (WordSiegeWalnutIvory.enabled) (if (pending) WordSiegeWalnutIvory.selection else if (letter != null) WordSiegeWalnutIvory.bevel else if (activeBonus != null) border else WordSiegeWalnutIvory.emptyEdge) else (if (pending) border.copy(alpha = .92f) else Color.Transparent),
            ),
        ) {
            Box(
                modifier = (if (!useSolidTile && letter != null) Modifier.background(WordSiegeWalnutIvory.tile) else Modifier)
                    .drawBehind {
                        val glow = lastMoveHighlight()
                        if (glow > 0f) drawRect(PanSiegeLastMove.copy(alpha = .2f * glow))
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (letter != null && useSolidTile) {
                    SiegeSolidTile(letter, panSiegeLetterValue(letter), displayBase,
                        if (!pending && owner != 0) Color.White else Color(0xFF4A3217),
                        Modifier.matchParentSize(), sh("Taş $letter", "Tile $letter"),neutralCollectionFace=pending || owner==0)
                }
                if (WordSiegeWalnutIvory.enabled && owner != 0 && !pending) {
                    Box(
                        Modifier.align(if (owner == myOwner) Alignment.TopStart else Alignment.TopEnd)
                            .padding(3.dp).size(7.dp)
                            .clip(if (owner == myOwner) CircleShape else RoundedCornerShape(1.dp))
                            .background(if (owner == myOwner) PanSiegeMine else PanSiegeRival),
                    )
                }
                if (letter != null) {
                    if (!useSolidTile) {
                    Text(
                        letter,
                        color = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.ink else if (!pending && owner != 0) Color.White else Color(0xFF4A3217),
                        fontSize = if (overview) 24.sp else 22.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = if (overview) .10.sp else .25.sp,
                    )
                    Text(
                        panSiegeLetterValue(letter),
                        color = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.secondaryInk else (if (!pending && owner != 0) Color.White else Color(0xFF4A3217)).copy(alpha = .78f),
                        fontSize = WordSiegeBoardAccessibility.BoardLetterPoint,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    )
                    }
                    if (showDefinitionBadge) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(20.dp)
                                .clip(RoundedCornerShape(topStart = 10.dp, bottomEnd = 5.dp))
                                .background(PanSiegeDefinitionBadge)
                                .clickable(onClickLabel = sh("Kelimenin anlamı", "Word meaning"), onClick = onDefinitionClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("?", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        }
                    }
                } else if (activeBonus != null) {
                    val label = WordSiegeBoardSpec.displayBonusLabel(activeBonus, !SonHarfUiState.isEnglish)
                    WordSiegeBonusMark(activeBonus, label, overview, PanSiegeBonusLabel, WordSiegeBoardAccessibility.BoardBonus)
                }
            }
        }
    }
}

@Composable
private fun PanSiegeRackTile(
    letter: Char,
    selected: Boolean,
    used: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val useSolidTile = !WordSiegeWalnutIvory.enabled || hasIndependentSiegeMaterial()
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) .95f else 1f, tween(if (pressed) 65 else 150), label = "siege rack press")
    val lift by animateFloatAsState(if (selected && !used) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = .68f, stiffness = 460f), label = "raised rack letter")
    Surface(
        modifier = modifier.height(48.dp).graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
            translationY = -lift * 4.dp.toPx()
            rotationX = 8f * lift
            cameraDistance = density * 14f
        }
            .combinedClickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        color = if (useSolidTile) Color.Transparent else when {
            used -> WordSiegeGameUi.SurfaceSoft
            WordSiegeWalnutIvory.enabled -> WordSiegeWalnutIvory.ivory
            selected -> Color(0xFFD6C38D)
            else -> Color(0xFFE3D6B0)
        },
        shape = RoundedCornerShape(9.dp),
        border = if (useSolidTile) null else BorderStroke(if (selected) 2.dp else 1.dp, if (WordSiegeWalnutIvory.enabled) (if (selected) WordSiegeWalnutIvory.selection else WordSiegeWalnutIvory.bevel) else (if (selected) PanSiegeMineBorder else Color(0xFFC9A560))),
        shadowElevation = if (WordSiegeWalnutIvory.enabled) (if (pressed) 0.dp else if (selected) 4.dp else 2.dp) else (if (pressed) 0.dp else if (selected) 3.dp else 1.5.dp),
    ) {
        if (useSolidTile) {
            SiegeSolidTile(letter.toString(), panSiegeLetterValue(letter.toString()),
                if (selected) Color(0xFFFFDA71) else Color(0xFFFFF2CB), Color(0xFF293B35),
                Modifier.fillMaxSize(), if (used) sh("Tahtada $letter", "On board $letter") else sh("Raftaki $letter", "Rack $letter"), used,neutralCollectionFace=!selected)
        } else Box((if (WordSiegeWalnutIvory.enabled) Modifier.background(WordSiegeWalnutIvory.tile) else Modifier).arenaTileFinish().siegeEnamel(used), contentAlignment = Alignment.Center) {
            Text(
                letter.toString(),
                color = if (WordSiegeWalnutIvory.enabled) (if (used) WordSiegeWalnutIvory.ink.copy(alpha = .35f) else WordSiegeWalnutIvory.ink) else (if (used) WordSiegeGameUi.Muted.copy(alpha = .45f) else Color(0xFF4A3217)),
                fontSize = 22.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                letterSpacing = .35.sp,
            )
            Text(
                panSiegeLetterValue(letter.toString()),
                color = if (WordSiegeWalnutIvory.enabled) WordSiegeWalnutIvory.secondaryInk else WordSiegeGameUi.Muted,
                fontSize = WordSiegeBoardAccessibility.RackPoint,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
            )
        }
    }
}

@Composable
private fun PanSiegeNotice(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = WordSiegeGameUi.SurfaceSoft,
        border = BorderStroke(1.dp, WordSiegeGameUi.Border),
    ) {
        Text(message, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = WordSiegeGameUi.Text, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PanSiegePlayerCard(
    profile: ProfileDto?,
    fallbackName: String,
    score: Int,
    wordPoints: Int,
    territoryPoints: Int,
    areaCount: Int,
    accent: Color,
    active: Boolean,
    leading: Boolean,
    modifier: Modifier = Modifier,
    scoreArrivalTick: Int = 0,
    scoreLossTick: Int = 0,
    onScoreCenterChanged: (Offset) -> Unit = {},
    mascot: WordSiegeMascotSkin? = null,
    nameStyleId: String? = null,
) {
    // The rival's mascot perches on their card; no mascot of your own is needed to see it.
    Box(modifier) {
    WordSiegeScoreCard(
        name = profile?.displayName ?: fallbackName,
        score = score, wordPoints = wordPoints, territoryPoints = territoryPoints,
        area = areaCount, accent = accent, active = active, leading = leading,
        avatarPath = profile?.avatarPath, gender = profile?.gender,
        avatarVisible = profile?.avatarVisibility != "hidden", isBot = false,
        modifier = Modifier.fillMaxWidth(),
        scoreArrivalTick = scoreArrivalTick,
        scoreLossTick = scoreLossTick,
        onScoreCenterChanged = onScoreCenterChanged,
        frameId = rememberPlayerFrame(profile?.id),
        rating = profile?.rating,
        isPro = profile?.isVip == true,
        nameStyleId = nameStyleId,
        userId = profile?.id,
    )
    if (mascot != null) {
        WordSiegeMascot(
            moveId = null,
            lastMoveMine = false,
            pendingCells = emptyList(),
            playerTurn = active,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-18).dp).size(36.dp),
            // The rival's mascot, bare: your own hat is not theirs.
            hat = WordSiegeMascotHat.NONE,
            skin = mascot,
        )
    }
    }
}

@Composable
private fun PanSiegeFinishedCard(game: WordSiegeGameDto, me: String?, playAnimation: Boolean = true, onResultDismissed: () -> Unit = {}) {
    val won = game.winnerId == me
    val draw = game.winnerId == null
    val mine = if (me != null && me == game.playerTwoId) 2 else 1
    val rival = if (mine == 1) 2 else 1
    val myWords = panSiegeWordScore(game, mine)
    val rivalWords = panSiegeWordScore(game, rival)
    val myCubes = panSiegeAreaCount(game, mine)
    val myTotal = myWords + if (mine == 1) game.playerOneAreaScore else game.playerTwoAreaScore
    val rivalTotal = rivalWords + if (rival == 1) game.playerOneAreaScore else game.playerTwoAreaScore
    // Every player first sees the victory or defeat clip full screen; closing it shows the details.
    var showResult by androidx.compose.runtime.saveable.rememberSaveable(game.id) { mutableStateOf(!draw && playAnimation) }
    if (showResult) {
        MatchResultScreen(
            won = won,
            title = if (won) sh("TAHT SENİN!", "THE THRONE IS YOURS!") else sh("KAYBETTİN", "YOU LOST"),
            subtitle = null,
            mine = ResultScore(sh("SEN", "YOU"), "$myTotal"),
            rival = ResultScore(sh("RAKİP", "RIVAL"), "$rivalTotal"),
            primaryLabel = sh("DEVAM", "CONTINUE"),
            onPrimary = { showResult = false; onResultDismissed() },
            secondaryLabel = sh("DETAYLAR", "DETAILS"),
            onSecondary = { showResult = false; onResultDismissed() },
        )
    }
    HfCard(modifier = Modifier.fillMaxWidth(), color = Hf.Ground) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HfTitleRule(
                when { draw -> sh("BERABERE", "DRAW"); won -> sh("TAHT SENİN!", "THE THRONE IS YOURS!"); else -> sh("OYUN BİTTİ", "GAME OVER") },
                fontSize = 24.sp,
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PanSiegeResultSide(sh("SEN", "YOU"), myTotal, Hf.Green, Modifier.weight(1f))
                PanSiegeResultSide(sh("RAKİP", "RIVAL"), rivalTotal, Hf.Red, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            HfCard(modifier = Modifier.fillMaxWidth(), color = Hf.Ground) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    PanSiegeResultRow(sh("Kazanılan küpler", "Cubes won"), "+$myCubes")
                    HorizontalDivider(color = Hf.Gold.copy(alpha = .45f))
                    PanSiegeResultRow(sh("Kelime puanı", "Word points"), "+$myWords")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                sh("Sonuç = kelime puanı + şu an sahip olunan küpler (küp başına 2)", "Result = word score + currently owned cubes (2 per cube)"),
                color = WordSiegeGameUi.Muted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PanSiegeResultSide(label: String, score: Int, accent: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = Hf.PillShape, color = accent, border = BorderStroke(1.5.dp, Hf.Gold)) {
            Text(label, Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Hf.Text, fontSize = 17.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
        Surface(shape = RoundedCornerShape(14.dp), color = Hf.Ivory) {
            Text("$score", Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Hf.Text, fontSize = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PanSiegeResultRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Hf.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = Hf.Text, fontSize = 24.sp, fontWeight = FontWeight.Black)
    }
}

private fun panSiegeWordScore(game: WordSiegeGameDto, owner: Int): Int =
    if (owner == 1) game.playerOneWordScore else game.playerTwoWordScore

private fun panSiegeAreaCount(game: WordSiegeGameDto, owner: Int): Int =
    if (owner == 1) game.playerOneArea else game.playerTwoArea

@Composable
private fun panSiegeStatusLabel(game: WordSiegeGameDto, me: String?): String = when {
    game.status == "cancelled" -> sh("İptal edildi", "Cancelled")
    game.status != "finished" -> sh("Devam ediyor", "In progress")
    game.winnerId == null -> sh("Berabere", "Draw")
    game.winnerId == me -> sh("Kazandın", "You won")
    else -> sh("Rakip kazandı", "Rival won")
}

private fun panSiegeLetterValue(letter: String): String = when (letter) {
    "A", "E", "İ", "K", "L", "N", "R", "T" -> "1"
    "I", "M", "O", "S", "U" -> "2"
    "B", "D", "Ü", "Y" -> "3"
    "C", "Ç", "Ş", "Z" -> "4"
    "G", "H", "P" -> "5"
    "F", "Ö", "V" -> "7"
    "Ğ" -> "8"
    "J" -> "10"
    else -> "1"
}

/**
 * Perches for the board mascot (fractions of the board viewport). All sit on the outer edge,
 * where cells are rarely played; the right-hand corners stay free for the board buttons.
 */
internal val WordSiegeBoardMascotPerches = listOf(
    Offset(0f, 0f),
    Offset(0f, 1f),
    Offset(.5f, 0f),
    Offset(.5f, 1f),
    Offset(0f, .5f),
)

/** Converts board cells into a mascot visit point (viewport fraction); null when off-screen. */
internal fun wordSiegeMascotCellVisit(
    key: String,
    indices: Collection<Int>,
    transform: WordSiegeBoardTransform,
    cellSizePx: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    kind: WordSiegeMascotVisitKind,
): WordSiegeMascotVisit? {
    if (indices.isEmpty() || viewportWidthPx <= 0f || viewportHeightPx <= 0f) return null
    val row = indices.map { WordSiegeBoardSpec.row(it) + .5f }.average().toFloat()
    val column = indices.map { WordSiegeBoardSpec.column(it) + .5f }.average().toFloat()
    val x = (transform.pan.x + column * cellSizePx * transform.scale) / viewportWidthPx
    val y = (transform.pan.y + row * cellSizePx * transform.scale) / viewportHeightPx
    if (x !in .06f..0.94f || y !in .06f..0.94f) return null
    return WordSiegeMascotVisit(key, Offset(x, y), kind)
}

/** A separate recomposition scope: state read inside [content] does not redraw the caller. */
@Composable
private fun PanSiegeScoped(content: @Composable () -> Unit) {
    content()
}

/** [PanSiegeScoped] with a box, for overlays laid over the board. */
@Composable
private fun PanSiegeScopedBox(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(modifier, content = content)
}

/**
 * The slim strip shown while the board is zoomed in (Kelimelik style): small portraits, names and
 * scores either side of the bag count, so nearly the whole screen goes to the board.
 */
@Composable
internal fun PanSiegeCompactScoreStrip(
    mine: ProfileDto?,
    myName: String,
    myScore: Int,
    myActive: Boolean,
    rival: ProfileDto?,
    rivalName: String,
    rivalScore: Int,
    rivalActive: Boolean,
    bagCount: Int,
    onDetails: (() -> Unit)? = null,
    onMyScoreCenter: (Offset) -> Unit = {},
    onRivalScoreCenter: (Offset) -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(46.dp).then(if (onDetails != null) Modifier.clickable(onClick = onDetails).semantics { contentDescription = sh("Skor ayrıntıları", "Score details") } else Modifier),
        shape = RoundedCornerShape(16.dp),
        color = WordSiegeGameUi.Surface,
        border = BorderStroke(1.dp, WordSiegeGameUi.Gold.copy(alpha = .4f)),
        shadowElevation = 3.dp,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            PanSiegeStripSide(mine, myName, myScore, myActive, PanSiegeMineBorder, mirrored = false, Modifier.weight(1f), onMyScoreCenter)
            Column(Modifier.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (onDetails != null) sh("SKORLAR ⌄", "SCORES ⌄") else sh("TORBA", "BAG"), color = WordSiegeGameUi.Muted, fontSize = 7.sp, fontWeight = FontWeight.Black)
                Text("$bagCount", color = WordSiegeGameUi.Text, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
            PanSiegeStripSide(rival, rivalName, rivalScore, rivalActive, PanSiegeRivalBorder, mirrored = true, Modifier.weight(1f), onRivalScoreCenter)
        }
    }
}

@Composable
private fun PanSiegeStripSide(
    profile: ProfileDto?,
    name: String,
    score: Int,
    active: Boolean,
    accent: Color,
    mirrored: Boolean,
    modifier: Modifier,
    onScoreCenter: (Offset) -> Unit = {},
) {
    Row(
        modifier
            .background(if (active) accent.copy(alpha = .14f) else Color.Transparent, RoundedCornerShape(12.dp))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val avatar: @Composable () -> Unit = {
            ProfilePhotoAvatarWithGender(
                avatarPath = profile?.avatarPath, gender = profile?.gender, name = name,
                size = 32.dp, accent = accent, visible = profile?.avatarVisibility != "hidden",
                frameId = rememberPlayerFrame(profile?.id),
            )
        }
        val label: @Composable (Modifier) -> Unit = { m ->
            Text(name, m, color = WordSiegeGameUi.Text, fontSize = 12.sp, fontWeight = FontWeight.Black,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (mirrored) TextAlign.End else TextAlign.Start)
        }
        val points: @Composable () -> Unit = {
            Text("$score", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.onGloballyPositioned { onScoreCenter(it.localToWindow(Offset(it.size.width / 2f, it.size.height / 2f))) }.background(accent, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 1.dp))
        }
        if (mirrored) { points(); label(Modifier.weight(1f)); avatar() } else { avatar(); label(Modifier.weight(1f)); points() }
    }
}
