package com.example.memoryblock.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.memoryblock.model.BoardSize
import com.example.memoryblock.model.CompetitionEngine
import com.example.memoryblock.model.GameEvent
import com.example.memoryblock.model.GameMode
import com.example.memoryblock.model.PlayerStats
import com.example.memoryblock.ui.components.GameBoard
import com.example.memoryblock.ui.components.GroupCompetitionDialog
import com.example.memoryblock.ui.components.LeaderboardDialog
import com.example.memoryblock.ui.components.TeamBattleOutstandingScreen
import com.example.memoryblock.ui.theme.Player1Color
import com.example.memoryblock.ui.theme.Player2Color
import com.example.memoryblock.viewmodel.GameViewModel
import com.example.memoryblock.viewmodel.GameViewModelFactory
import com.example.memoryblock.viewmodel.GroupCompetitionController
import com.example.memoryblock.viewmodel.TeamBattleController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private enum class ActiveToolbarMenu {
    NONE,
    SINGLE_DEVICE,
    MULTIPLAYER_COMPETITION
}

private enum class HierarchySubAction {
    SINGLE_PLAYER,
    DUAL_PLAYER,
    DUAL_PLAYER_ONLINE,
    COMPETITION,
    TEAM_BATTLE
}

private data class PendingModeSwitch(
    val action: HierarchySubAction,
    val cols: Int,
    val rows: Int
)

private val MATRIX_OPTIONS: List<Pair<Int, Int>> = listOf(
    6 to 6,
    6 to 7,
    6 to 8
)

@Composable
fun GameScreen(
    vm: GameViewModel = viewModel(
        factory = GameViewModelFactory(
            LocalContext.current.applicationContext as Application
        )
    )
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val turnLimitSeconds = 15
    var turnSecondsLeft by remember { mutableIntStateOf(turnLimitSeconds) }
    var turnResetKey by remember { mutableIntStateOf(0) }

    val playerName by vm.playerName.collectAsStateWithLifecycle()
    val leaderboard by vm.leaderboard.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val soundPlayer = remember { StreakSoundPlayer() }
    var isMuted by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showOnlineDialog by remember { mutableStateOf(false) }
    var showLeaderboardDialog by remember { mutableStateOf(false) }

    val competitionController = remember { GroupCompetitionController() }
    val competitionState by competitionController.state.collectAsStateWithLifecycle()

    val teamBattleController = remember { TeamBattleController() }
    val teamBattleState by teamBattleController.state.collectAsStateWithLifecycle()

    var activeMenu by remember { mutableStateOf(ActiveToolbarMenu.NONE) }
    var showGroupCompetitionDialog by remember { mutableStateOf(false) }
    var showTeamBattleOutstandingScreen by remember { mutableStateOf(false) }
    var pendingSwitch by remember { mutableStateOf<PendingModeSwitch?>(null) }

    val activeRoomCode = if (state.gameMode == GameMode.ONLINE_DUAL) state.roomCode else null
    val isSingleDeviceActive = state.gameMode == GameMode.TUTORIAL_SINGLE || state.gameMode == GameMode.LOCAL_DUAL
    val isMultiplayerCompetitionActive = !isSingleDeviceActive

    fun resolveBoardSize(colsDim: Int, rowsDim: Int): BoardSize {
        val targetPairs = (colsDim * rowsDim) / 2
        return BoardSize.entries.firstOrNull {
            (it.columns == colsDim && it.rows == rowsDim) ||
                    (it.rows == colsDim && it.columns == rowsDim)
        } ?: BoardSize.entries.firstOrNull {
            it.totalPairs == targetPairs
        } ?: BoardSize.entries.first()
    }

    fun ensureTeamBattleInitialized() {
        if (teamBattleState.match == null) {
            val score = CompetitionEngine.calculateSkillScore(state.stats, state.bestStreak)
            val div = CompetitionEngine.resolveDivision(score)
            teamBattleController.startNewTeamBattle(
                division = div,
                localNickname = playerName,
                localSkillScore = score
            )
        }
    }

    fun executeHierarchySelection(
        action: HierarchySubAction,
        cols: Int,
        rows: Int
    ) {
        activeMenu = ActiveToolbarMenu.NONE
        pendingSwitch = null
        val matchedBoardSize = resolveBoardSize(cols, rows)

        when (action) {
            HierarchySubAction.SINGLE_PLAYER -> {
                turnResetKey++
                vm.startHierarchyGame(mode = GameMode.TUTORIAL_SINGLE, size = matchedBoardSize)
            }

            HierarchySubAction.DUAL_PLAYER -> {
                turnResetKey++
                vm.startHierarchyGame(mode = GameMode.LOCAL_DUAL, size = matchedBoardSize)
            }

            HierarchySubAction.DUAL_PLAYER_ONLINE -> {
                turnResetKey++
                vm.startHierarchyGame(mode = GameMode.ONLINE_DUAL, size = matchedBoardSize)
                showOnlineDialog = true
            }

            HierarchySubAction.COMPETITION -> {
                turnResetKey++
                vm.newGame(size = matchedBoardSize, mode = state.gameMode)
                showGroupCompetitionDialog = true
            }

            HierarchySubAction.TEAM_BATTLE -> {
                turnResetKey++
                vm.newGame(size = matchedBoardSize, mode = state.gameMode)
                val score = CompetitionEngine.calculateSkillScore(state.stats, state.bestStreak)
                val div = CompetitionEngine.resolveDivision(score)
                teamBattleController.startNewTeamBattle(
                    division = div,
                    localNickname = playerName,
                    localSkillScore = score
                )
                showTeamBattleOutstandingScreen = true
            }
        }
    }

    fun hasMeaningfulProgress(): Boolean {
        if (state.isGameOver) return false
        val totalScored = state.scores.sum()
        val elapsedSeconds = turnLimitSeconds - turnSecondsLeft
        return totalScored > 0 || elapsedSeconds >= 5
    }

    fun requestHierarchySelection(
        action: HierarchySubAction,
        cols: Int,
        rows: Int
    ) {
        activeMenu = ActiveToolbarMenu.NONE
        if (hasMeaningfulProgress()) {
            pendingSwitch = PendingModeSwitch(action = action, cols = cols, rows = rows)
        } else {
            executeHierarchySelection(action = action, cols = cols, rows = rows)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            soundPlayer.release()
        }
    }

    LaunchedEffect(state.currentPlayer, state.isGameOver, state.boardSize, turnResetKey) {
        turnSecondsLeft = turnLimitSeconds
        if (state.isGameOver) return@LaunchedEffect

        while (turnSecondsLeft > 0) {
            delay(1000L)
            turnSecondsLeft = (turnSecondsLeft - 1).coerceAtLeast(0)
        }

        if (!state.isGameOver) {
            vm.onTurnTimeout()
            turnResetKey++
        }
    }

    LaunchedEffect(playerName, state.stats, state.bestStreak) {
        competitionController.syncLocalPlayer(
            nickname = playerName,
            stats = state.stats,
            bestStreak = state.bestStreak
        )
    }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is GameEvent.Match -> {
                    turnResetKey++
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (!isMuted) {
                        soundPlayer.playMatchStreak(e.streak)
                    }
                }
                GameEvent.Mismatch -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!isMuted) {
                        soundPlayer.playMismatch()
                    }
                }
                GameEvent.OpenLeaderboard -> showLeaderboardDialog = true
            }
        }
    }

    if (showTeamBattleOutstandingScreen) {
        TeamBattleOutstandingScreen(
            uiState = teamBattleState,
            activeSlotTurnSeconds = turnSecondsLeft,
            onSwapOrder = teamBattleController::swapTeamAOrder,
            onLockLineup = teamBattleController::lockTeamALineup,
            onAddPointA = { slotNum ->
                teamBattleController.addPointA(slotNum)
            },
            onAddPointB = { slotNum ->
                teamBattleController.addPointB(slotNum)
            },
            onRecordWinA = { slotNum ->
                teamBattleController.recordSlotResult(slotNumber = slotNum, scoreA = 1, scoreB = 0)
            },
            onRecordWinB = { slotNum ->
                teamBattleController.recordSlotResult(slotNumber = slotNum, scoreA = 0, scoreB = 1)
            },
            onRefreshStatus = {
                teamBattleController.refreshBattleStatus()
            },
            onResetBattle = {
                val score = CompetitionEngine.calculateSkillScore(state.stats, state.bestStreak)
                val div = CompetitionEngine.resolveDivision(score)
                teamBattleController.startNewTeamBattle(
                    division = div,
                    localNickname = playerName,
                    localSkillScore = score
                )
            },
            onBack = { showTeamBattleOutstandingScreen = false }
        )
        return
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .statusBarsPadding()
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CompactTopBar(
                activeMenu = activeMenu,
                isSingleDeviceActive = isSingleDeviceActive,
                isMultiplayerCompetitionActive = isMultiplayerCompetitionActive,
                roomCode = activeRoomCode,
                onToggleSingleDevice = {
                    activeMenu = if (activeMenu == ActiveToolbarMenu.SINGLE_DEVICE) {
                        ActiveToolbarMenu.NONE
                    } else {
                        ActiveToolbarMenu.SINGLE_DEVICE
                    }
                },
                onToggleMultiplayerCompetition = {
                    activeMenu = if (activeMenu == ActiveToolbarMenu.MULTIPLAYER_COMPETITION) {
                        ActiveToolbarMenu.NONE
                    } else {
                        ActiveToolbarMenu.MULTIPLAYER_COMPETITION
                    }
                },
                onDismissMenu = { activeMenu = ActiveToolbarMenu.NONE },
                onSelectHierarchyOption = ::requestHierarchySelection,
                onOpenOutstanding = {
                    activeMenu = ActiveToolbarMenu.NONE
                    ensureTeamBattleInitialized()
                    showTeamBattleOutstandingScreen = true
                },
                onOpenOnlineRoom = {
                    activeMenu = ActiveToolbarMenu.NONE
                    showOnlineDialog = true
                },
                isMuted = isMuted,
                onToggleMute = { isMuted = !isMuted },
                onOpenStats = { showStats = true },
                onRestart = {
                    turnResetKey++
                    vm.newGame()
                }
            )

            CompactScoreStrip(
                isSinglePlayer = state.isSinglePlayer,
                player1Score = state.scores.getOrElse(0) { 0 },
                player2Score = state.scores.getOrElse(1) { 0 },
                isPlayer1Active = state.currentPlayer == 0 && !state.isGameOver,
                isPlayer2Active = state.currentPlayer == 1 && !state.isGameOver,
                pairsLeft = state.pairsLeft,
                currentStreak = state.currentStreak,
                turnSecondsLeft = turnSecondsLeft,
                formattedTime = state.formattedTime,
                isGameOver = state.isGameOver
            )

            GameBoard(
                state = state,
                onCardClick = { idx ->
                    vm.onCardClicked(idx)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }

    val currentPending = pendingSwitch
    if (currentPending != null) {
        AlertDialog(
            onDismissRequest = { pendingSwitch = null },
            title = { Text("Ganti Mode atau Matriks?") },
            text = {
                Text(
                    "Permainan saat ini (${state.boardSize.label}) akan dimulai ulang ke ukuran ${currentPending.cols} x ${currentPending.rows}."
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingSwitch = null }) {
                    Text("Batal")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        executeHierarchySelection(
                            action = currentPending.action,
                            cols = currentPending.cols,
                            rows = currentPending.rows
                        )
                    }
                ) {
                    Text("Lanjutkan")
                }
            }
        )
    }

    if (showGroupCompetitionDialog) {
        GroupCompetitionDialog(
            uiState = competitionState,
            onJoinSlot = competitionController::acceptLocalInvite,
            onFillSlots = competitionController::fillRemainingSlotsAutomatically,
            onRecordSampleWinA = { fixture ->
                competitionController.recordMatchResult(fixture.matchId, scoreA = 2, scoreB = 0)
            },
            onRecordSampleDraw = { fixture ->
                competitionController.recordMatchResult(fixture.matchId, scoreA = 1, scoreB = 1)
            },
            onResetSampleGroup = { competitionController.initializeSampleCompetition() },
            onDismiss = { showGroupCompetitionDialog = false }
        )
    }

    if (showOnlineDialog) {
        OnlineRoomDialog(
            currentRoomCode = state.roomCode,
            isConnecting = state.isConnectingOnline,
            statusMessage = state.onlineStatusMessage,
            onCreateRoom = {
                turnResetKey++
                vm.createOnlineRoom(state.boardSize)
            },
            onJoinRoom = { roomInput ->
                turnResetKey++
                vm.joinOnlineRoom(roomInput)
                showOnlineDialog = false
            },
            onDismiss = { showOnlineDialog = false }
        )
    }

    if (showStats) {
        StatsDialog(
            stats = state.stats,
            onReset = { vm.resetStats() },
            onDismiss = { showStats = false }
        )
    }

    if (showLeaderboardDialog) {
        LeaderboardDialog(
            leaderboard = leaderboard,
            currentNickname = playerName,
            onUpdateNickname = vm::updateNickname,
            onPlayAgain = {
                showLeaderboardDialog = false
                turnResetKey++
                vm.playAgain()
            },
            onOk = {
                showLeaderboardDialog = false
            }
        )
    } else if (state.isGameOver) {
        val result = when {
            state.isSinglePlayer -> "🎉 Latihan Selesai!"
            state.winner == 0 -> "🏆 P1 menang!"
            state.winner == 1 -> "🏆 P2 menang!"
            else -> "🤝 Seri!"
        }
        val streakInfo = if (state.bestStreak >= 2) "\nCombo terbaik: ${state.bestStreak}x" else ""
        val timeInfo = "\nWaktu: ${state.formattedTime}"
        val detail = if (state.isSinglePlayer) {
            "Semua ${state.boardSize.totalPairs} pasangan berhasil ditemukan.$streakInfo$timeInfo"
        } else {
            "P1: ${state.scores.getOrElse(0) { 0 }} pasangan\nP2: ${state.scores.getOrElse(1) { 0 }} pasangan$streakInfo$timeInfo"
        }
        AlertDialog(
            onDismissRequest = {},
            title = { Text(result) },
            text = { Text(detail) },
            confirmButton = {
                Button(
                    onClick = {
                        turnResetKey++
                        vm.newGame()
                    }
                ) {
                    Text("Main Lagi")
                }
            }
        )
    }
}

@Composable
private fun CompactTopBar(
    activeMenu: ActiveToolbarMenu,
    isSingleDeviceActive: Boolean,
    isMultiplayerCompetitionActive: Boolean,
    roomCode: String?,
    onToggleSingleDevice: () -> Unit,
    onToggleMultiplayerCompetition: () -> Unit,
    onDismissMenu: () -> Unit,
    onSelectHierarchyOption: (action: HierarchySubAction, cols: Int, rows: Int) -> Unit,
    onOpenOutstanding: () -> Unit,
    onOpenOnlineRoom: () -> Unit,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onOpenStats: () -> Unit,
    onRestart: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "MemoryBlock",
            fontSize = 14.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Tombol Single Device
            Box {
                ToolbarIconTile(
                    selected = activeMenu == ActiveToolbarMenu.SINGLE_DEVICE,
                    highlighted = isSingleDeviceActive,
                    contentDescription = "Single Device",
                    onClick = onToggleSingleDevice,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (activeMenu == ActiveToolbarMenu.SINGLE_DEVICE) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = onDismissMenu,
                        modifier = Modifier.widthIn(min = 240.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Smartphone,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "SINGLE DEVICE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            GridChoiceGroup(
                                title = "single player",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.SINGLE_PLAYER, c, r)
                                }
                            )

                            GridChoiceGroup(
                                title = "dual player",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.DUAL_PLAYER, c, r)
                                }
                            )
                        }
                    }
                }
            }

            // 2. Tombol Gabungan Multiplayer + Piala (tanpa duplikasi)
            Box {
                ToolbarIconTile(
                    selected = activeMenu == ActiveToolbarMenu.MULTIPLAYER_COMPETITION,
                    highlighted = isMultiplayerCompetitionActive,
                    showStatusDot = !roomCode.isNullOrBlank(),
                    contentDescription = "Multiplayer & Kompetisi",
                    onClick = onToggleMultiplayerCompetition,
                    modifier = Modifier
                        .width(42.dp)
                        .height(30.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                if (activeMenu == ActiveToolbarMenu.MULTIPLAYER_COMPETITION) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = onDismissMenu,
                        modifier = Modifier.widthIn(min = 255.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Groups,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "MULTIPLAYER & COMPETITION",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            GridChoiceGroup(
                                title = "dual player online",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.DUAL_PLAYER_ONLINE, c, r)
                                }
                            )

                            GridChoiceGroup(
                                title = "Competition",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.COMPETITION, c, r)
                                }
                            )

                            GridChoiceGroup(
                                title = "Team Battle",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.TEAM_BATTLE, c, r)
                                }
                            )

                            HorizontalDivider()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenOutstanding)
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Leaderboard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Outstanding Position (5v5)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (roomCode != null) {
                                TextButton(
                                    onClick = onOpenOnlineRoom,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text(
                                        text = "Atur Room ($roomCode)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Tombol Suara
            ToolbarIconTile(
                selected = false,
                highlighted = false,
                contentDescription = if (isMuted) "Nyalakan suara" else "Bisukan suara",
                onClick = onToggleMute,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }

            // 4. Tombol Info / Statistik
            ToolbarIconTile(
                selected = false,
                highlighted = false,
                contentDescription = "Statistik",
                onClick = onOpenStats,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }

            // 5. Tombol Restart
            ToolbarIconTile(
                selected = false,
                highlighted = false,
                contentDescription = "Restart",
                onClick = onRestart,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolbarIconTile(
    selected: Boolean,
    highlighted: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showStatusDot: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer
        highlighted -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        selected || highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Box(modifier = modifier) {
        Surface(
            shape = shape,
            color = bgColor,
            border = BorderStroke(if (selected || highlighted) 1.25.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .clickable(onClick = onClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                content()
            }
        }

        if (showStatusDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2E7D32))
            )
        }
    }
}

@Composable
private fun GridChoiceGroup(
    title: String,
    sizes: List<Pair<Int, Int>>,
    onPick: (cols: Int, rows: Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            sizes.forEach { (cols, rows) ->
                OutlinedButton(
                    onClick = { onPick(cols, rows) },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                ) {
                    Text(
                        text = "$cols x $rows",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private class StreakSoundPlayer {
    private val sampleRate = 22050

    private val scaleNotesHz = listOf(
        523.25,
        587.33,
        659.25,
        698.46,
        783.99,
        880.00,
        987.77,
        1046.50
    )

    suspend fun playMatchStreak(streak: Int) = withContext(Dispatchers.Default) {
        val noteIndex = (streak.coerceAtLeast(1) - 1).coerceIn(0, scaleNotesHz.lastIndex)
        val freq = scaleNotesHz[noteIndex]
        playTone(freqHz = freq, durationMs = 155, amplitude = 0.28)
    }

    suspend fun playMismatch() = withContext(Dispatchers.Default) {
        playTone(freqHz = 220.0, durationMs = 180, amplitude = 0.22)
    }

    private suspend fun playTone(freqHz: Double, durationMs: Int, amplitude: Double) {
        val numSamples = ((sampleRate * durationMs) / 1000.0).toInt().coerceAtLeast(1)
        val samples = ShortArray(numSamples)
        val fadeSamples = (numSamples * 0.15f).toInt().coerceAtLeast(1)

        for (i in 0 until numSamples) {
            val angle = 2.0 * PI * i * freqHz / sampleRate
            val envelope = when {
                i < fadeSamples -> i.toDouble() / fadeSamples.toDouble()
                i > numSamples - fadeSamples -> (numSamples - i).toDouble() / fadeSamples.toDouble()
                else -> 1.0
            }
            val value = sin(angle) * amplitude * envelope
            samples[i] = (value * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            delay((durationMs + 25).toLong())
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    fun release() {
        // AudioTrack dilepas per pemutaran di blok finally
    }
}

@Composable
private fun CompactScoreStrip(
    isSinglePlayer: Boolean,
    player1Score: Int,
    player2Score: Int,
    isPlayer1Active: Boolean,
    isPlayer2Active: Boolean,
    pairsLeft: Int,
    currentStreak: Int,
    turnSecondsLeft: Int,
    formattedTime: String,
    isGameOver: Boolean
) {
    val isLowTime = !isGameOver && turnSecondsLeft <= 5
    val turnLabel = String.format(Locale.US, "%02ds", turnSecondsLeft.coerceAtLeast(0))
    val turnText = when {
        isGameOver -> "Selesai • $formattedTime"
        isSinglePlayer -> "Single • $turnLabel • $formattedTime"
        isPlayer1Active -> "P1 • $turnLabel • $formattedTime"
        isPlayer2Active -> "P2 • $turnLabel • $formattedTime"
        else -> "Sisa $pairsLeft • $formattedTime"
    }

    val p1 = player1Score.coerceAtLeast(0)
    val p2 = player2Score.coerceAtLeast(0)
    val totalScore = p1 + p2

    val targetBlueFraction = when {
        totalScore == 0 -> 0.5f
        else -> p1.toFloat() / totalScore.toFloat()
    }.coerceIn(0f, 1f)

    val animatedBlueFraction by animateFloatAsState(
        targetValue = targetBlueFraction,
        label = "scoreBarBlueFraction"
    )
    val animatedRedFraction = (1f - animatedBlueFraction).coerceAtLeast(0f)

    val timerBorderColor by animateColorAsState(
        targetValue = if (isLowTime) Color(0xFFFF9800) else Color(0xFF2E2936),
        label = "timerBarBorderColor"
    )
    val timerTextColor by animateColorAsState(
        targetValue = if (isLowTime) Color(0xFFFFE082) else Color.White,
        label = "timerBarTextColor"
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isSinglePlayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactPlayerBadge(
                        label = "P1",
                        score = p1,
                        isActive = !isGameOver,
                        color = Player1Color
                    )
                    Text(
                        text = "Sisa $pairsLeft • $formattedTime",
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isPlayer1Active) Color(0xFF1C1F26) else Color.LightGray.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, Color(0xFF1C1F26)),
                        modifier = Modifier.size(8.dp)
                    ) {}

                    CompactPlayerBadge(
                        label = "P1",
                        score = p1,
                        isActive = isPlayer1Active,
                        color = Player1Color,
                        modifier = Modifier.weight(1f)
                    )

                    CompactPlayerBadge(
                        label = "P2",
                        score = p2,
                        isActive = isPlayer2Active,
                        color = Player2Color,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (isPlayer2Active) Color(0xFFFBC02D) else Color.LightGray.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, Color(0xFF5D4037)),
                        modifier = Modifier.size(8.dp)
                    ) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141118))
                    .border(
                        width = if (isLowTime) 1.5.dp else 1.dp,
                        color = timerBorderColor,
                        shape = CircleShape
                    )
            ) {
                if (isSinglePlayer) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Player1Color)
                    )
                } else if (totalScore == 0) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Player1Color.copy(alpha = 0.55f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Player2Color.copy(alpha = 0.55f))
                        )
                    }
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (animatedBlueFraction > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .weight(animatedBlueFraction)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Player1Color.copy(alpha = 0.88f),
                                                Player1Color
                                            )
                                        )
                                    )
                            )
                        }
                        if (animatedRedFraction > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .weight(animatedRedFraction)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Player2Color,
                                                Player2Color.copy(alpha = 0.88f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }

                Text(
                    text = turnText,
                    color = timerTextColor,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (isLowTime) FontWeight.ExtraBold else FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 36.dp)
                )

                if (!isGameOver && currentStreak >= 2) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFF9800),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 3.dp)
                    ) {
                        Text(
                            text = "${currentStreak}x",
                            color = Color.White,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPlayerBadge(
    label: String,
    score: Int,
    isActive: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isActive) color else color.copy(alpha = 0.68f),
        border = BorderStroke(
            width = if (isActive) 1.dp else 0.75.dp,
            color = if (isActive) Color.White else color.copy(alpha = 0.4f)
        ),
        shadowElevation = if (isActive) 1.dp else 0.dp,
        modifier = modifier.height(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
            Text(
                text = score.toString().padStart(2, '0'),
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OnlineRoomDialog(
    currentRoomCode: String?,
    isConnecting: Boolean,
    statusMessage: String?,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(currentRoomCode) { mutableStateOf(false) }
    var inputCode by remember(currentRoomCode) { mutableStateOf(currentRoomCode ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Multiplayer Online") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Buat room baru atau masukkan kode room untuk bermain dengan P2 lewat internet.")
                OutlinedTextField(
                    value = inputCode,
                    onValueChange = { inputCode = it.uppercase() },
                    label = { Text("Kode Room") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!currentRoomCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Room aktif: $currentRoomCode",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(currentRoomCode))
                                copied = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(if (copied) "Tersalin" else "Salin Kode")
                        }
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage, style = MaterialTheme.typography.bodySmall)
                }
                if (isConnecting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("Tutup") }
                TextButton(onClick = onCreateRoom, enabled = !isConnecting) { Text("Buat Room") }
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoinRoom(inputCode) },
                enabled = !isConnecting && inputCode.isNotBlank()
            ) {
                Text("Gabung")
            }
        }
    )
}

@Composable
private fun StatsDialog(
    stats: PlayerStats,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val p1Rate = String.format(Locale.US, "%.1f%%", stats.player1WinRate)
    val p2Rate = String.format(Locale.US, "%.1f%%", stats.player2WinRate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Statistik Permainan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Total pertandingan: ${stats.totalGames}", fontWeight = FontWeight.SemiBold)
                HorizontalDivider()
                Text("P1 menang: ${stats.player1Wins} ($p1Rate)")
                Text("P2 menang: ${stats.player2Wins} ($p2Rate)")
                Text("Seri: ${stats.draws}")
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) { Text("Reset") }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Tutup") }
        }
    )
}