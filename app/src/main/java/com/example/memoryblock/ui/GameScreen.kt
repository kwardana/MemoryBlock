package com.example.memoryblock.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.memoryblock.model.BoardSize
import com.example.memoryblock.model.CompetitionEngine
import com.example.memoryblock.model.GameEvent
import com.example.memoryblock.model.GameMode
import com.example.memoryblock.ui.components.ActiveToolbarMenu
import com.example.memoryblock.ui.components.CompactScoreStrip
import com.example.memoryblock.ui.components.CompactTopBar
import com.example.memoryblock.ui.components.GameBoard
import com.example.memoryblock.ui.components.GroupCompetitionDialog
import com.example.memoryblock.ui.components.HierarchySubAction
import com.example.memoryblock.ui.components.LeaderboardDialog
import com.example.memoryblock.ui.components.OnlineRoomDialog
import com.example.memoryblock.ui.components.StatsDialog
import com.example.memoryblock.ui.components.TeamBattleOutstandingScreen
import com.example.memoryblock.viewmodel.GameViewModel
import com.example.memoryblock.viewmodel.GameViewModelFactory
import com.example.memoryblock.viewmodel.GroupCompetitionController
import com.example.memoryblock.viewmodel.TeamBattleController
import kotlinx.coroutines.delay

private data class PendingModeSwitch(
    val action: HierarchySubAction,
    val cols: Int,
    val rows: Int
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
    val effectiveSinglePlayer = state.gameMode == GameMode.TUTORIAL_SINGLE || state.isSinglePlayer
    val isOnlineRoomActive = state.gameMode == GameMode.ONLINE_DUAL && !state.roomCode.isNullOrBlank()
    val canResetGame = !state.isGameOver && !isOnlineRoomActive

    fun resolveBoardSize(colsDim: Int, rowsDim: Int): BoardSize {
        val targetPairs = (colsDim * rowsDim) / 2
        return BoardSize.entries.firstOrNull {
            (it.columns == colsDim && it.rows == rowsDim) ||
                    (it.rows == colsDim && it.columns == rowsDim)
        } ?: BoardSize.entries.firstOrNull {
            it.totalPairs == targetPairs
        } ?: BoardSize.entries.first()
    }

    fun startFreshTeamBattle() {
        val score = CompetitionEngine.calculateSkillScore(state.stats, state.bestStreak)
        val division = CompetitionEngine.resolveDivision(score)
        teamBattleController.startNewTeamBattle(
            division = division,
            localNickname = playerName,
            localSkillScore = score
        )
    }

    fun ensureTeamBattleInitialized() {
        if (teamBattleState.match == null) {
            startFreshTeamBattle()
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
        turnResetKey++

        when (action) {
            HierarchySubAction.SINGLE_PLAYER -> {
                vm.startHierarchyGame(mode = GameMode.TUTORIAL_SINGLE, size = matchedBoardSize)
            }

            HierarchySubAction.DUAL_PLAYER -> {
                vm.startHierarchyGame(mode = GameMode.LOCAL_DUAL, size = matchedBoardSize)
            }

            HierarchySubAction.DUAL_PLAYER_ONLINE -> {
                vm.startHierarchyGame(mode = GameMode.ONLINE_DUAL, size = matchedBoardSize)
                showOnlineDialog = true
            }

            HierarchySubAction.COMPETITION -> {
                vm.newGame(size = matchedBoardSize, mode = state.gameMode)
                showGroupCompetitionDialog = true
            }

            HierarchySubAction.TEAM_BATTLE -> {
                vm.newGame(size = matchedBoardSize, mode = state.gameMode)
                startFreshTeamBattle()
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

    LaunchedEffect(
        state.currentPlayer,
        state.isGameOver,
        state.boardSize,
        showTeamBattleOutstandingScreen,
        turnResetKey
    ) {
        if (state.isGameOver || showTeamBattleOutstandingScreen) return@LaunchedEffect

        turnSecondsLeft = turnLimitSeconds
        while (turnSecondsLeft > 0) {
            delay(1000L)
            turnSecondsLeft = (turnSecondsLeft - 1).coerceAtLeast(0)
        }

        if (!state.isGameOver && !showTeamBattleOutstandingScreen) {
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
                turnResetKey++
                startFreshTeamBattle()
            },
            onBack = {
                turnResetKey++
                showTeamBattleOutstandingScreen = false
            }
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
                canReset = canResetGame,
                onRestart = {
                    turnResetKey++
                    vm.newGame()
                }
            )

            CompactScoreStrip(
                isSinglePlayer = effectiveSinglePlayer,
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
            effectiveSinglePlayer -> "🎉 Latihan Selesai!"
            state.winner == 0 -> "🏆 P1 menang!"
            state.winner == 1 -> "🏆 P2 menang!"
            else -> "🤝 Seri!"
        }
        val streakInfo = if (state.bestStreak >= 2) "\nCombo terbaik: ${state.bestStreak}x" else ""
        val timeInfo = "\nWaktu: ${state.formattedTime}"
        val detail = if (effectiveSinglePlayer) {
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