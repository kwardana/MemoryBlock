package com.example.memoryblock.model

import kotlin.math.sqrt

data class LeaderboardEntry(
    val id: String,
    val name: String,
    val played: Int,
    val wins: Int,
    val draws: Int = 0,
    val isCurrentDevice: Boolean = false
) {
    val rawWinRate: Float
        get() = if (played <= 0) 0f else (wins.toFloat() / played.toFloat()) * 100f

    val effectiveWinRate: Float
        get() = (wilsonScore() * 100.0).toFloat()

    /**
     * Wilson score lower bound (z = 1.96 untuk kepercayaan ~95%).
     * Mencegah 1 main 1 menang mengalahkan rekor konsisten dengan banyak laga.
     */
    fun wilsonScore(z: Double = 1.96): Double {
        if (played <= 0) return 0.0
        val n = played.toDouble()
        val p = wins.coerceIn(0, played).toDouble() / n
        val z2 = z * z
        val numerator = p + z2 / (2.0 * n) - z * sqrt((p * (1.0 - p) + z2 / (4.0 * n)) / n)
        val denominator = 1.0 + z2 / n
        return (numerator / denominator).coerceAtLeast(0.0)
    }
}

data class RankedPlayer(
    val rank: Int,
    val entry: LeaderboardEntry
)

data class LeaderboardUiModel(
    val topTen: List<RankedPlayer> = emptyList(),
    val currentDevicePlayer: RankedPlayer? = null,
    val isCurrentDeviceInTopTen: Boolean = false
)

fun buildLeaderboard(
    entries: List<LeaderboardEntry>,
    limit: Int = 10
): LeaderboardUiModel {
    val sorted = entries.sortedWith(
        compareByDescending<LeaderboardEntry> { it.wilsonScore() }
            .thenByDescending { it.wins }
            .thenByDescending { it.played }
            .thenBy { it.name.lowercase() }
    )

    val rankedAll = sorted.mapIndexed { index, item ->
        RankedPlayer(rank = index + 1, entry = item)
    }

    val topTen = rankedAll.take(limit)
    val currentDeviceRanked = rankedAll.firstOrNull { it.entry.isCurrentDevice }
    val inTopTen = currentDeviceRanked != null && currentDeviceRanked.rank <= limit

    return LeaderboardUiModel(
        topTen = topTen,
        currentDevicePlayer = currentDeviceRanked,
        isCurrentDeviceInTopTen = inTopTen
    )
}