package com.example.memoryblock.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.memoryblock.data.StatsRepository
import com.example.memoryblock.model.*
import com.example.memoryblock.network.FirebaseOnlineGameRepository
import com.example.memoryblock.network.LeaderboardRepository
import com.example.memoryblock.network.OnlineGameRepository
import com.example.memoryblock.network.OnlineRoomState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class GameViewModel(
    application: Application,
    private val onlineRepository: OnlineGameRepository? = null
) : AndroidViewModel(application) {

    private val statsRepository = StatsRepository(application.applicationContext)
    private val leaderboardRepository = LeaderboardRepository(application.applicationContext)

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val _playerName = MutableStateFlow("Pemain_0000")
    val playerName: StateFlow<String> = _playerName.asStateFlow()

    private val _leaderboard = MutableStateFlow(LeaderboardUiModel())
    val leaderboard: StateFlow<LeaderboardUiModel> = _leaderboard.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private var matchRecordedForCurrentGame = false
    private var roomObserverJob: Job? = null
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            val initialName = leaderboardRepository.getOrCreateNickname()
            _playerName.value = initialName
            _leaderboard.value = refreshLeaderboard(_state.value.stats, _state.value.scores, initialName)
        }
        viewModelScope.launch {
            leaderboardRepository.nicknameFlow.collect { name ->
                _playerName.value = name
                val cur = _state.value
                _leaderboard.value = refreshLeaderboard(cur.stats, cur.scores, name)
            }
        }
        viewModelScope.launch {
            statsRepository.statsFlow.collect { latestStats ->
                _state.update { cur ->
                    _leaderboard.value = refreshLeaderboard(latestStats, cur.scores, _playerName.value)
                    cur.copy(stats = latestStats)
                }
            }
        }
        newGame(mode = GameMode.LOCAL_DUAL, size = BoardSize.S6X6)
    }

    fun onTurnTimeout() {
        val cur = _state.value
        if (cur.isGameOver) return

        val closedCards = cur.cards.map { card ->
            if (card.isFaceUp && !card.isMatched) card.copy(isFaceUp = false) else card
        }

        val nextPlayer = if (cur.isSinglePlayer) 0 else (1 - cur.currentPlayer)

        _state.value = cur.copy(
            cards = closedCards,
            currentPlayer = nextPlayer
        )
    }

    private fun startRoundTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _state.value
                if (cur.isGameOver) {
                    break
                }
                _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    private fun stopRoundTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun updateNickname(newName: String) {
        viewModelScope.launch {
            val savedName = leaderboardRepository.updateNickname(newName)
            _playerName.value = savedName
            val cur = _state.value
            _leaderboard.value = refreshLeaderboard(cur.stats, cur.scores, savedName)
        }
    }

    fun selectGameMode(mode: GameMode) {
        if (mode != GameMode.ONLINE_DUAL) {
            val activeRoom = _state.value.roomCode
            roomObserverJob?.cancel()
            _state.update { it.copy(roomCode = null, onlineStatusMessage = null) }
            if (!activeRoom.isNullOrBlank()) {
                viewModelScope.launch {
                    onlineRepository?.leaveRoom(activeRoom)
                }
            }
        }
        newGame(mode = mode, size = _state.value.boardSize)
    }

    fun startHierarchyGame(mode: GameMode, size: BoardSize) {
        if (mode != GameMode.ONLINE_DUAL) {
            val activeRoom = _state.value.roomCode
            roomObserverJob?.cancel()
            _state.update { it.copy(roomCode = null, onlineStatusMessage = null) }
            if (!activeRoom.isNullOrBlank()) {
                viewModelScope.launch {
                    onlineRepository?.leaveRoom(activeRoom)
                }
            }
        }
        newGame(size = size, mode = mode)
    }

    fun newGame(
        size: BoardSize = _state.value.boardSize,
        mode: GameMode = _state.value.gameMode
    ) {
        val cards = generateShuffledCards(size)
        matchRecordedForCurrentGame = false
        _state.update { cur ->
            val initialScores = if (mode == GameMode.TUTORIAL_SINGLE) listOf(0) else listOf(0, 0)
            val initialStreaks = if (mode == GameMode.TUTORIAL_SINGLE) listOf(0) else listOf(0, 0)
            _leaderboard.value = refreshLeaderboard(cur.stats, initialScores, _playerName.value)
            GameUiState(
                gameMode = mode,
                boardSize = size,
                cards = cards,
                currentPlayer = 0,
                scores = initialScores,
                streaks = initialStreaks,
                bestStreak = 0,
                elapsedSeconds = 0,
                stats = cur.stats,
                roomCode = if (mode == GameMode.ONLINE_DUAL) cur.roomCode else null,
                onlineStatusMessage = if (mode == GameMode.TUTORIAL_SINGLE) {
                    "Mode Single Player: Cocokkan semua pasangan kartu secara mandiri."
                } else null
            )
        }
        startRoundTimer()
        if (mode == GameMode.ONLINE_DUAL && _state.value.roomCode != null) {
            syncOnlineState()
        }
    }

    fun playAgain() {
        val cur = _state.value
        if (cur.gameMode == GameMode.ONLINE_DUAL) {
            createOnlineRoom(cur.boardSize)
        } else {
            newGame(size = cur.boardSize, mode = cur.gameMode)
        }
    }

    fun createOnlineRoom(size: BoardSize = _state.value.boardSize) {
        val repo = onlineRepository
        if (repo == null) {
            _state.update {
                it.copy(
                    gameMode = GameMode.ONLINE_DUAL,
                    onlineStatusMessage = "Backend online belum dihubungkan."
                )
            }
            return
        }
        val cards = generateShuffledCards(size)
        _state.update { it.copy(gameMode = GameMode.ONLINE_DUAL, isConnectingOnline = true) }
        viewModelScope.launch {
            repo.createRoom(size, cards)
                .onSuccess { code ->
                    matchRecordedForCurrentGame = false
                    val defaultScores = listOf(0, 0)
                    val defaultStreaks = listOf(0, 0)
                    _state.update { cur ->
                        _leaderboard.value = refreshLeaderboard(cur.stats, defaultScores, _playerName.value)
                        GameUiState(
                            gameMode = GameMode.ONLINE_DUAL,
                            boardSize = size,
                            cards = cards,
                            scores = defaultScores,
                            streaks = defaultStreaks,
                            bestStreak = 0,
                            elapsedSeconds = 0,
                            stats = cur.stats,
                            roomCode = code,
                            isConnectingOnline = false,
                            onlineStatusMessage = "Room aktif: $code. Bagikan kode ke Pemain 2."
                        )
                    }
                    startRoundTimer()
                    observeOnlineRoom(code)
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isConnectingOnline = false,
                            onlineStatusMessage = "Gagal membuat room: ${err.message}"
                        )
                    }
                }
        }
    }

    fun joinOnlineRoom(rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (code.isEmpty()) return
        val repo = onlineRepository
        if (repo == null) {
            _state.update {
                it.copy(
                    gameMode = GameMode.ONLINE_DUAL,
                    onlineStatusMessage = "Backend online belum dihubungkan."
                )
            }
            return
        }
        _state.update { it.copy(gameMode = GameMode.ONLINE_DUAL, isConnectingOnline = true) }
        viewModelScope.launch {
            repo.joinRoom(code)
                .onSuccess { room ->
                    matchRecordedForCurrentGame = false
                    _state.update { cur ->
                        _leaderboard.value = refreshLeaderboard(cur.stats, room.scores, _playerName.value)
                        cur.copy(
                            gameMode = GameMode.ONLINE_DUAL,
                            boardSize = room.boardSize,
                            cards = room.cards,
                            currentPlayer = room.currentPlayer,
                            scores = room.scores,
                            streaks = listOf(0, 0),
                            bestStreak = 0,
                            elapsedSeconds = 0,
                            firstSelected = room.firstSelected,
                            isInputLocked = room.isInputLocked,
                            isGameOver = room.isGameOver,
                            roomCode = code,
                            isConnectingOnline = false,
                            onlineStatusMessage = "Terhubung ke room $code (${room.playerCount}/2 pemain)."
                        )
                    }
                    if (room.isGameOver) {
                        stopRoundTimer()
                    } else {
                        startRoundTimer()
                    }
                    observeOnlineRoom(code)
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isConnectingOnline = false,
                            onlineStatusMessage = "Gagal masuk room: ${err.message}"
                        )
                    }
                }
        }
    }

    private fun observeOnlineRoom(code: String) {
        val repo = onlineRepository ?: return
        roomObserverJob?.cancel()
        roomObserverJob = viewModelScope.launch {
            repo.observeRoom(code).collect { room ->
                if (room.isGameOver) {
                    stopRoundTimer()
                }
                _state.update { cur ->
                    _leaderboard.value = refreshLeaderboard(cur.stats, room.scores, _playerName.value)
                    cur.copy(
                        boardSize = room.boardSize,
                        cards = room.cards,
                        currentPlayer = room.currentPlayer,
                        scores = room.scores,
                        firstSelected = room.firstSelected,
                        isInputLocked = room.isInputLocked,
                        isGameOver = room.isGameOver,
                        roomCode = code
                    )
                }
                if (room.isGameOver && !matchRecordedForCurrentGame) {
                    matchRecordedForCurrentGame = true
                    val roomWinner: Int? = when {
                        room.scores.getOrElse(0) { 0 } > room.scores.getOrElse(1) { 0 } -> 0
                        room.scores.getOrElse(1) { 0 } > room.scores.getOrElse(0) { 0 } -> 1
                        else -> null
                    }
                    val currentNick = _playerName.value
                    launch {
                        statsRepository.recordMatchResult(roomWinner)
                        leaderboardRepository.recordOnlineMatchResult(
                            localPlayerIndex = 0,
                            winnerIndex = roomWinner,
                            playerLabel = currentNick
                        )
                    }
                    _events.tryEmit(GameEvent.OpenLeaderboard)
                }
            }
        }
    }

    private fun syncOnlineState() {
        val repo = onlineRepository ?: return
        val s = _state.value
        val code = s.roomCode ?: return
        if (s.gameMode != GameMode.ONLINE_DUAL) return
        viewModelScope.launch {
            repo.pushState(
                OnlineRoomState(
                    roomCode = code,
                    boardSize = s.boardSize,
                    cards = s.cards,
                    currentPlayer = s.currentPlayer,
                    scores = s.scores,
                    firstSelected = s.firstSelected,
                    isInputLocked = s.isInputLocked,
                    isGameOver = s.isGameOver
                )
            )
        }
    }

    fun resetStats() {
        viewModelScope.launch {
            statsRepository.resetStats()
        }
    }

    fun onCardClicked(index: Int) {
        val s = _state.value
        val card = s.cards.getOrNull(index) ?: return
        if (s.isInputLocked || s.isGameOver || card.isFaceUp || card.isMatched) return

        val flipped = s.cards.updated(index) { it.copy(isFaceUp = true) }
        val first = s.firstSelected

        if (first == null) {
            _state.value = s.copy(cards = flipped, firstSelected = index)
            syncOnlineState()
            return
        }

        if (flipped[first].symbol == flipped[index].symbol) {
            val matched = flipped
                .updated(first) { it.copy(isMatched = true) }
                .updated(index) { it.copy(isMatched = true) }

            val scoreIdx = if (s.isSinglePlayer) 0 else s.currentPlayer.coerceIn(0, s.scores.lastIndex)
            val updatedScores: MutableList<Int> = s.scores.toMutableList().apply {
                if (scoreIdx in indices) this[scoreIdx] = this[scoreIdx] + 1
            }

            val streakIdx = if (s.isSinglePlayer) 0 else s.currentPlayer.coerceIn(0, s.streaks.lastIndex)
            val updatedStreaks: MutableList<Int> = s.streaks.toMutableList().apply {
                if (streakIdx in indices) this[streakIdx] = this[streakIdx] + 1
            }
            val currentPlayerStreak = updatedStreaks.getOrElse(streakIdx) { 1 }
            val maxActiveStreak = (updatedStreaks.maxOrNull() ?: 0).coerceAtLeast(s.bestStreak)

            val over = matched.all { it.isMatched }
            if (over) {
                stopRoundTimer()
            }
            val nextState = s.copy(
                cards = matched,
                scores = updatedScores,
                streaks = updatedStreaks,
                bestStreak = maxActiveStreak,
                firstSelected = null,
                isGameOver = over
            )
            _leaderboard.value = refreshLeaderboard(s.stats, updatedScores, _playerName.value)
            _state.value = nextState
            _events.tryEmit(GameEvent.Match(streak = currentPlayerStreak))
            syncOnlineState()

            if (over && !matchRecordedForCurrentGame) {
                matchRecordedForCurrentGame = true
                val winnerIndex = nextState.winner
                if (s.gameMode == GameMode.LOCAL_DUAL || s.gameMode == GameMode.ONLINE_DUAL) {
                    viewModelScope.launch {
                        statsRepository.recordMatchResult(winnerIndex)
                    }
                    _events.tryEmit(GameEvent.OpenLeaderboard)
                }
            }
        } else {
            val actingPlayer = s.currentPlayer
            val resetIdx = if (s.isSinglePlayer) 0 else actingPlayer.coerceIn(0, s.streaks.lastIndex)
            val resetStreaks: MutableList<Int> = s.streaks.toMutableList().apply {
                if (resetIdx in indices) this[resetIdx] = 0
            }
            _state.value = s.copy(
                cards = flipped,
                streaks = resetStreaks,
                firstSelected = null,
                isInputLocked = true
            )
            _events.tryEmit(GameEvent.Mismatch)
            syncOnlineState()
            viewModelScope.launch {
                delay(MISMATCH_DELAY_MS)
                _state.update { cur ->
                    val nextPlayer = when (cur.gameMode) {
                        GameMode.LOCAL_DUAL, GameMode.ONLINE_DUAL -> 1 - actingPlayer
                        GameMode.TUTORIAL_SINGLE -> 0
                    }
                    cur.copy(
                        cards = cur.cards
                            .updated(first) { it.copy(isFaceUp = false) }
                            .updated(index) { it.copy(isFaceUp = false) },
                        currentPlayer = nextPlayer,
                        isInputLocked = false
                    )
                }
                syncOnlineState()
            }
        }
    }

    private fun refreshLeaderboard(
        stats: PlayerStats,
        scores: List<Int>,
        currentNick: String
    ): LeaderboardUiModel {
        val played = stats.totalGames.coerceAtLeast(1)
        val entries = listOf(
            LeaderboardEntry(
                id = "current_device",
                name = currentNick,
                played = played,
                wins = stats.player1Wins + scores.getOrElse(0) { 0 },
                draws = stats.draws,
                isCurrentDevice = true
            ),
            LeaderboardEntry(
                id = "player_2",
                name = "P2 (Lawan)",
                played = played,
                wins = stats.player2Wins + scores.getOrElse(1) { 0 },
                draws = stats.draws,
                isCurrentDevice = false
            ),
            LeaderboardEntry(id = "raka_99", name = "Raka_99", played = 80, wins = 72),
            LeaderboardEntry(id = "nadia_k", name = "Nadia_K", played = 60, wins = 51),
            LeaderboardEntry(id = "bima_id", name = "Bima_ID", played = 50, wins = 40),
            LeaderboardEntry(id = "salsa_m", name = "Salsa_M", played = 44, wins = 34),
            LeaderboardEntry(id = "dimas_r", name = "Dimas_R", played = 38, wins = 28),
            LeaderboardEntry(id = "tari_a", name = "Tari_A", played = 35, wins = 25),
            LeaderboardEntry(id = "fajar_w", name = "Fajar_W", played = 30, wins = 21),
            LeaderboardEntry(id = "lala_p", name = "Lala_P", played = 26, wins = 17),
            LeaderboardEntry(id = "yoga_s", name = "Yoga_S", played = 22, wins = 14),
            LeaderboardEntry(id = "mira_d", name = "Mira_D", played = 18, wins = 11)
        )
        return buildLeaderboard(entries = entries, limit = 10)
    }

    private fun generateShuffledCards(size: BoardSize): List<MemoryCard> {
        val symbols = CardImages.all.shuffled().take(size.totalPairs)
        return (symbols + symbols).shuffled()
            .mapIndexed { index, s -> MemoryCard(id = index, symbol = s) }
    }

    private inline fun List<MemoryCard>.updated(i: Int, f: (MemoryCard) -> MemoryCard) =
        mapIndexed { idx, c -> if (idx == i) f(c) else c }

    override fun onCleared() {
        stopRoundTimer()
        roomObserverJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val MISMATCH_DELAY_MS = 900L
    }
}

class GameViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GameViewModel::class.java)) {
            return GameViewModel(
                application = application,
                onlineRepository = FirebaseOnlineGameRepository()
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}