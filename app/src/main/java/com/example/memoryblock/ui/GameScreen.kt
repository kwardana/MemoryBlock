package com.example.memoryblock.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.memoryblock.ui.components.TeamBattleDialog
import com.example.memoryblock.ui.theme.Player1Color
import com.example.memoryblock.ui.theme.Player2Color
import com.example.memoryblock.viewmodel.GameViewModel
import com.example.memoryblock.viewmodel.GameViewModelFactory
import com.example.memoryblock.viewmodel.GroupCompetitionController
import com.example.memoryblock.viewmodel.TeamBattleController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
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
    var turnSecondsLeft by remember { mutableStateOf(turnLimitSeconds) }

    val p1Score = state.scores.getOrElse(0) { 0 }
    val p2Score = state.scores.getOrElse(1) { 0 }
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

    var showCompetitionMenu by remember { mutableStateOf(false) }
    var showGroupCompetitionDialog by remember { mutableStateOf(false) }
    var showTeamBattleDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.currentPlayer, p1Score, p2Score, state.isGameOver, state.boardSize) {
        turnSecondsLeft = turnLimitSeconds
    }

// Hitung mundur per 1 detik selama permainan aktif
    LaunchedEffect(state.currentPlayer, p1Score, p2Score, state.isGameOver) {
        if (state.isGameOver) return@LaunchedEffect
        while (turnSecondsLeft > 0) {
            kotlinx.coroutines.delay(1000L)
            turnSecondsLeft = (turnSecondsLeft - 1).coerceAtLeast(0)
        }
        if (!state.isGameOver) {
            vm.onTurnTimeout()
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

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        SizeMenu(
                            current = state.boardSize,
                            onSelect = { selectedSize -> vm.newGame(size = selectedSize) }
                        )
                        ModeToolbarMenu(
                            currentMode = state.gameMode,
                            onSelectMode = { mode ->
                                vm.selectGameMode(mode)
                                if (mode == GameMode.ONLINE_DUAL) {
                                    showOnlineDialog = true
                                }
                            }
                        )
                    }
                },
                title = {
                    Text(
                        text = "Memory Block",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showCompetitionMenu = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Menu Kompetisi",
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showCompetitionMenu,
                            onDismissRequest = { showCompetitionMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Kompetisi Grup (1/2 Liga)") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showCompetitionMenu = false
                                    showGroupCompetitionDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Team Battle (5v5)") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Groups,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showCompetitionMenu = false
                                    val score = CompetitionEngine.calculateSkillScore(
                                        state.stats,
                                        state.bestStreak
                                    )
                                    val div = CompetitionEngine.resolveDivision(score)
                                    teamBattleController.startNewTeamBattle(
                                        division = div,
                                        localNickname = playerName,
                                        localSkillScore = score
                                    )
                                    showTeamBattleDialog = true
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = if (isMuted) "Nyalakan suara" else "Bisukan suara",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { showStats = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Statistik",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { vm.newGame() },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Restart",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.onlineStatusMessage?.let { status ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.gameMode == GameMode.ONLINE_DUAL) {
                        TextButton(
                            onClick = { showOnlineDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(24.dp)
                        ) {
                            Text(
                                text = state.roomCode ?: "Atur Room",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            val formattedTurnCountdown = String.format(Locale.US, "00:%02d", turnSecondsLeft)

            CompactScoreStrip(
                isSinglePlayer = state.isSinglePlayer,
                player1Score = state.scores.getOrElse(0) { 0 },
                player2Score = state.scores.getOrElse(1) { 0 },
                isPlayer1Active = state.currentPlayer == 0 && !state.isGameOver,
                isPlayer2Active = state.currentPlayer == 1 && !state.isGameOver,
                pairsLeft = state.pairsLeft,
                currentStreak = state.currentStreak,
                formattedTime = state.formattedTime,
                isGameOver = state.isGameOver
            )

            GameBoard(
                state = state,
                onCardClick = vm::onCardClicked,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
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

    if (showTeamBattleDialog) {
        TeamBattleDialog(
            uiState = teamBattleState,
            onSwapOrder = teamBattleController::swapTeamAOrder,
            onLockLineup = teamBattleController::lockTeamALineup,
            onRecordWinA = { slotNum ->
                teamBattleController.recordSlotResult(slotNumber = slotNum, scoreA = 1, scoreB = 0)
            },
            onRecordWinB = { slotNum ->
                teamBattleController.recordSlotResult(slotNumber = slotNum, scoreA = 0, scoreB = 1)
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
            onDismiss = { showTeamBattleDialog = false }
        )
    }

    if (showOnlineDialog) {
        OnlineRoomDialog(
            currentRoomCode = state.roomCode,
            isConnecting = state.isConnectingOnline,
            statusMessage = state.onlineStatusMessage,
            onCreateRoom = {
                vm.createOnlineRoom(state.boardSize)
            },
            onJoinRoom = { roomInput ->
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
            confirmButton = { Button(onClick = { vm.newGame() }) { Text("Main Lagi") } }
        )
    }
}

private class StreakSoundPlayer {
    private val sampleRate = 22050

    // Do (C5), Re (D5), Mi (E5), Fa (F5), Sol (G5), La (A5), Si (B5), Do' (C6)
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

    private fun playTone(freqHz: Double, durationMs: Int, amplitude: Double) {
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
            Thread.sleep((durationMs + 25).toLong())
        } finally {
            track.stop()
            track.release()
        }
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
    formattedTime: String,
    isGameOver: Boolean
) {
    val turnText = when {
        isGameOver -> "Selesai • $formattedTime"
        isSinglePlayer -> "Single • Sisa $pairsLeft • $formattedTime"
        isPlayer1Active -> "Giliran P1 • Sisa $pairsLeft • $formattedTime"
        isPlayer2Active -> "Giliran P2 • Sisa $pairsLeft • $formattedTime"
        else -> "Menunggu • $formattedTime"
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

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isPlayer1Active) Color(0xFF1C1F26) else Color.LightGray.copy(alpha = 0.6f),
                        border = BorderStroke(1.5.dp, Color(0xFF1C1F26)),
                        modifier = Modifier.size(11.dp)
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
                        border = BorderStroke(1.5.dp, Color(0xFF5D4037)),
                        modifier = Modifier.size(11.dp)
                    ) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141118))
                    .border(1.5.dp, Color(0xFF2E2936), CircleShape)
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
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp)
                )

                if (!isGameOver && currentStreak >= 2) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFF9800),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                    ) {
                        Text(
                            text = "${currentStreak}x",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
        shape = RoundedCornerShape(9.dp),
        color = if (isActive) color else color.copy(alpha = 0.68f),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) Color.White else color.copy(alpha = 0.4f)
        ),
        shadowElevation = if (isActive) 2.dp else 0.dp,
        modifier = modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
            Text(
                text = score.toString().padStart(2, '0'),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModeToolbarMenu(
    currentMode: GameMode,
    onSelectMode: (GameMode) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = when (currentMode) {
        GameMode.TUTORIAL_SINGLE -> "Single Player"
        GameMode.LOCAL_DUAL -> "Dual Player"
        GameMode.ONLINE_DUAL -> "Online"
    }

    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(9.dp),
            color = Color(0xFFEAE2F8),
            border = BorderStroke(1.dp, Color(0xFFD2C4EC)),
            modifier = Modifier.height(28.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = currentLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF2B1E4A),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Pilih mode",
                    tint = Color(0xFF4A347A),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            GameMode.entries.forEach { mode ->
                val label = when (mode) {
                    GameMode.TUTORIAL_SINGLE -> "Single Player"
                    GameMode.LOCAL_DUAL -> "Dual Player"
                    GameMode.ONLINE_DUAL -> "Online"
                }
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelectMode(mode)
                    }
                )
            }
        }
    }
}

@Composable
private fun SizeMenu(
    current: BoardSize,
    onSelect: (BoardSize) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(9.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.height(28.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = current.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Pilih ukuran papan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false }
        ) {
            BoardSize.entries.forEach { sizeOption ->
                DropdownMenuItem(
                    text = { Text("Papan ${sizeOption.label}") },
                    onClick = {
                        open = false
                        onSelect(sizeOption)
                    }
                )
            }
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