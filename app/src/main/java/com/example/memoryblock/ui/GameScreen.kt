package com.example.memoryblock.ui

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.memoryblock.ui.components.CompactScoreStrip
import com.example.memoryblock.ui.components.GameBoard
import com.example.memoryblock.ui.components.GroupCompetitionDialog
import com.example.memoryblock.ui.components.LeaderboardDialog
import com.example.memoryblock.ui.components.OnlineRoomDialog
import com.example.memoryblock.ui.components.StatsDialog
import com.example.memoryblock.ui.components.TeamBattleOutstandingScreen
import com.example.memoryblock.viewmodel.GameViewModel
import com.example.memoryblock.viewmodel.GameViewModelFactory
import com.example.memoryblock.viewmodel.GroupCompetitionController
import com.example.memoryblock.viewmodel.TeamBattleController
import kotlinx.coroutines.delay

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

    // 1. Timer giliran hanya berjalan saat layar papan utama aktif & game belum selesai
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

            val effectiveSinglePlayer = state.gameMode == GameMode.TUTORIAL_SINGLE || state.isSinglePlayer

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