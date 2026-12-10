package com.example.memoryblock.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.memoryblock.data.StatsRepository
import com.example.memoryblock.model.*
import com.example.memoryblock.network.FirebaseOnlineGameRepository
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

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val _leaderboard = MutableStateFlow(LeaderboardUiModel())
    val leaderboard: StateFlow<LeaderboardUiModel> = _leaderboard.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private var matchRecordedForCurrentGame = false
    private var roomObserverJob: Job? = null

    init {
        viewModelScope.launch {
            statsRepository.statsFlow.collect { latestStats ->
                _state.update { cur ->
                    _leaderboard.value = refreshLeaderboard(latestStats, cur.scores)
                    cur.copy(stats = latestStats)
                }
            }
        }
        newGame(mode = GameMode.LOCAL_DUAL, size = BoardSize.S4X6)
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

    fun newGame(
        size: BoardSize = _state.value.boardSize,
        mode: GameMode = _state.value.gameMode
    ) {
        val cards = generateShuffledCards(size)
        matchRecordedForCurrentGame = false
        _state.update { cur ->
            val initialScores = if (mode == GameMode.TUTORIAL_SINGLE) listOf(0) else listOf(0, 0)
            _leaderboard.value = refreshLeaderboard(cur.stats, initialScores)
            GameUiState(
                gameMode = mode,
                boardSize = size,
                cards = cards,
                currentPlayer = 0,
                scores = initialScores,
                stats = cur.stats,
                roomCode = if (mode == GameMode.ONLINE_DUAL) cur.roomCode else null,
                onlineStatusMessage = if (mode == GameMode.TUTORIAL_SINGLE) {
                    "Mode Tutorial: Cocokkan semua pasangan kartu secara mandiri."
                } else null
            )
        }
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
                    _state.update { cur ->
                        _leaderboard.value = refreshLeaderboard(cur.stats, defaultScores)
                        GameUiState(
                            gameMode = GameMode.ONLINE_DUAL,
                            boardSize = size,
                            cards = cards,
                            scores = defaultScores,
                            stats = cur.stats,
                            roomCode = code,
                            isConnectingOnline = false,
                            onlineStatusMessage = "Room aktif: $code. Bagikan kode ke Pemain 2."
                        )
                    }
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
                        _leaderboard.value = refreshLeaderboard(cur.stats, room.scores)
                        cur.copy(
                            gameMode = GameMode.ONLINE_DUAL,
                            boardSize = room.boardSize,
                            cards = room.cards,
                            currentPlayer = room.currentPlayer,
                            scores = room.scores,
                            firstSelected = room.firstSelected,
                            isInputLocked = room.isInputLocked,
                            isGameOver = room.isGameOver,
                            roomCode = code,
                            isConnectingOnline = false,
                            onlineStatusMessage = "Terhubung ke room $code (${room.playerCount}/2 pemain)."
                        )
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
                _state.update { cur ->
                    _leaderboard.value = refreshLeaderboard(cur.stats, room.scores)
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
                    launch {
                        statsRepository.recordMatchResult(roomWinner)
                    }
                    _events.tryEmit(GameEvent.OPEN_LEADERBOARD)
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
            val updatedScores = s.scores.toMutableList().apply {
                val scoreIdx = if (s.isSinglePlayer) 0 else s.currentPlayer.coerceIn(0, lastIndex)
                this[scoreIdx] = this[scoreIdx] + 1
            }
            val over = matched.all { it.isMatched }
            val nextState = s.copy(
                cards = matched,
                scores = updatedScores,
                firstSelected = null,
                isGameOver = over
            )
            _leaderboard.value = refreshLeaderboard(s.stats, updatedScores)
            _state.value = nextState
            _events.tryEmit(GameEvent.MATCH)
            syncOnlineState()

            if (over && !matchRecordedForCurrentGame) {
                matchRecordedForCurrentGame = true
                val winnerIndex = nextState.winner
                if (s.gameMode == GameMode.LOCAL_DUAL || s.gameMode == GameMode.ONLINE_DUAL) {
                    viewModelScope.launch {
                        statsRepository.recordMatchResult(winnerIndex)
                    }
                    _events.tryEmit(GameEvent.OPEN_LEADERBOARD)
                }
            }
        } else {
            val actingPlayer = s.currentPlayer
            _state.value = s.copy(cards = flipped, firstSelected = null, isInputLocked = true)
            _events.tryEmit(GameEvent.MISMATCH)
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

    private fun refreshLeaderboard(stats: PlayerStats, scores: List<Int>): LeaderboardUiModel {
        val played = stats.totalGames.coerceAtLeast(1)
        val entries = listOf(
            LeaderboardEntry(
                id = "current_device",
                name = "Pemain HP Ini",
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