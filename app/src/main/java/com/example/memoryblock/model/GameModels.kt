package com.example.memoryblock.model

import java.util.Locale
import kotlin.math.sqrt

object CardImages {
    val all: List<String> = listOf(
        "🐶", "🐱", "🦊", "🐼", "🐸", "🦁", "🐵", "🐙",
        "🦄", "🐧", "🐢", "🦋", "🍎", "🍕", "⚽", "🚀",
        "🌟", "🎸", "🍒", "🍉", "🍅", "🐚", "☕", "👕",
        "😎", "🍳", "👍", "🎈", "🎵", "🌈"
    )
}

enum class GameMode(val title: String, val subtitle: String) {
    TUTORIAL_SINGLE("Tutorial (1 Pemain)", "Latihan sendiri, tanpa lawan"),
    LOCAL_DUAL("Dual Player (1 HP)", "Main bergantian di satu perangkat"),
    ONLINE_DUAL("Online Player", "Dual player lewat internet antar-HP")
}

enum class BoardSize(val label: String, val columns: Int, val rows: Int) {
    S6X6("6x6", 6, 6),
    S6X7("6x7", 6, 7),
    S6X8("6x8", 6, 8),
    S6X9("6x9", 6, 9);

    val totalCards get() = columns * rows
    val totalPairs get() = totalCards / 2
}

data class MemoryCard(
    val id: Int,
    val symbol: String,
    val isFaceUp: Boolean = false,
    val isMatched: Boolean = false
)

data class PlayerStats(
    val totalGames: Int = 0,
    val player1Wins: Int = 0,
    val player2Wins: Int = 0,
    val draws: Int = 0
) {
    val player1WinRate: Float
        get() = if (totalGames == 0) 0f else (player1Wins.toFloat() / totalGames) * 100f

    val player2WinRate: Float
        get() = if (totalGames == 0) 0f else (player2Wins.toFloat() / totalGames) * 100f
}

data class LeaderboardRowItem(
    val rank: Int,
    val name: String,
    val played: Int,
    val wins: Int,
    val isCurrentDevice: Boolean = false
) {
    val rawWinRate: Float
        get() = if (played <= 0) 0f else (wins.toFloat() / played.toFloat()) * 100f

    val weightedScore: Float
        get() = (wilsonScore() * 100.0).toFloat()

    fun wilsonScore(z: Double = 1.96): Double {
        if (played <= 0) return 0.0
        val n = played.toDouble()
        val p = wins.coerceIn(0, played).toDouble() / n
        val z2 = z * z
        val num = p + z2 / (2.0 * n) - z * sqrt((p * (1.0 - p) + z2 / (4.0 * n)) / n)
        val den = 1.0 + z2 / n
        return (num / den).coerceAtLeast(0.0)
    }
}

fun buildLeaderboardRows(
    stats: PlayerStats,
    currentScores: List<Int>,
    limit: Int = 10
): Pair<List<LeaderboardRowItem>, LeaderboardRowItem?> {
    val p1Played = stats.totalGames.coerceAtLeast(1)
    val p2Played = stats.totalGames.coerceAtLeast(1)

    val rawPlayers = listOf(
        Triple("Pemain HP Ini", p1Played, stats.player1Wins + currentScores.getOrElse(0) { 0 }),
        Triple("P2 (Lawan)", p2Played, stats.player2Wins + currentScores.getOrElse(1) { 0 }),
        Triple("Raka_99", 80, 72),
        Triple("Nadia_K", 60, 51),
        Triple("Bima_ID", 50, 40),
        Triple("Salsa_M", 44, 34),
        Triple("Dimas_R", 38, 28),
        Triple("Tari_A", 35, 25),
        Triple("Fajar_W", 30, 21),
        Triple("Lala_P", 26, 17),
        Triple("Yoga_S", 22, 14),
        Triple("Mira_D", 18, 11)
    )

    val ranked = rawPlayers
        .sortedWith(
            compareByDescending<Triple<String, Int, Int>> { item ->
                LeaderboardRowItem(
                    rank = 0,
                    name = item.first,
                    played = item.second,
                    wins = item.third
                ).wilsonScore()
            }
                .thenByDescending { it.third }
                .thenByDescending { it.second }
        )
        .mapIndexed { idx, item ->
            LeaderboardRowItem(
                rank = idx + 1,
                name = item.first,
                played = item.second,
                wins = item.third,
                isCurrentDevice = item.first == "Pemain HP Ini"
            )
        }

    val topTen = ranked.take(limit)
    val deviceRow = ranked.firstOrNull { it.isCurrentDevice }
    val currentDeviceItem = if (deviceRow != null && deviceRow.rank > limit) deviceRow else null
    return topTen to currentDeviceItem
}

sealed interface GameEvent {
    data class Match(val streak: Int) : GameEvent
    data object Mismatch : GameEvent
    data object OpenLeaderboard : GameEvent
}

fun formatElapsedTime(seconds: Int): String {
    val safeSeconds = seconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val secs = safeSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, secs)
}

data class GameUiState(
    val gameMode: GameMode = GameMode.LOCAL_DUAL,
    val boardSize: BoardSize = BoardSize.S6X6,
    val cards: List<MemoryCard> = emptyList(),
    val currentPlayer: Int = 0,
    val scores: List<Int> = listOf(0, 0),
    val streaks: List<Int> = listOf(0, 0),
    val bestStreak: Int = 0,
    val elapsedSeconds: Int = 0,
    val firstSelected: Int? = null,
    val isInputLocked: Boolean = false,
    val isGameOver: Boolean = false,
    val stats: PlayerStats = PlayerStats(),
    val roomCode: String? = null,
    val isConnectingOnline: Boolean = false,
    val onlineStatusMessage: String? = null
) {
    val isSinglePlayer: Boolean
        get() = gameMode == GameMode.TUTORIAL_SINGLE

    val pairsLeft: Int
        get() = cards.count { !it.isMatched } / 2

    val currentStreak: Int
        get() = if (isSinglePlayer) streaks.firstOrNull() ?: 0
        else streaks.getOrElse(currentPlayer) { 0 }

    val formattedTime: String
        get() = formatElapsedTime(elapsedSeconds)

    val winner: Int?
        get() {
            if (isSinglePlayer || !isGameOver) return null
            val p1 = scores.getOrElse(0) { 0 }
            val p2 = scores.getOrElse(1) { 0 }
            return when {
                p1 > p2 -> 0
                p2 > p1 -> 1
                else -> null
            }
        }
}