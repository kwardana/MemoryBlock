package com.example.memoryblock.model

import kotlin.math.ceil

enum class SkillDivision(val title: String, val minScore: Double) {
    BRONZE("Bronze", 0.0),
    SILVER("Silver", 45.0),
    GOLD("Gold", 65.0),
    MASTER("Master", 80.0);

    fun nextDivision(): SkillDivision = when (this) {
        BRONZE -> SILVER
        SILVER -> GOLD
        GOLD -> MASTER
        MASTER -> MASTER
    }
}

enum class InviteStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED
}

data class CompetitionPlayer(
    val id: String,
    val nickname: String,
    val skillScore: Double,
    val division: SkillDivision,
    val utcOffsetHours: Int = 7,
    val hasChampionTicket: Boolean = false,
    val championBadges: Int = 0
)

data class CompetitionInvite(
    val inviteId: String,
    val groupId: String,
    val targetPlayerId: String,
    val division: SkillDivision,
    val sentAtLocalHour: Int,
    val status: InviteStatus = InviteStatus.PENDING
)

data class GroupMatchFixture(
    val matchId: String,
    val roundNumber: Int,
    val playerAId: String,
    val playerBId: String,
    val playerAScore: Int? = null,
    val playerBScore: Int? = null
) {
    val isCompleted: Boolean
        get() = playerAScore != null && playerBScore != null

    fun pointsFor(playerId: String): Int {
        val a = playerAScore ?: return 0
        val b = playerBScore ?: return 0
        if (a == b) return 1
        return when (playerId) {
            playerAId -> if (a > b) 2 else 0
            playerBId -> if (b > a) 2 else 0
            else -> 0
        }
    }

    fun isWinFor(playerId: String): Boolean {
        val a = playerAScore ?: return false
        val b = playerBScore ?: return false
        return when (playerId) {
            playerAId -> a > b
            playerBId -> b > a
            else -> false
        }
    }

    fun isDraw(): Boolean {
        val a = playerAScore ?: return false
        val b = playerBScore ?: return false
        return a == b
    }
}

data class GroupStandingRow(
    val rank: Int,
    val playerId: String,
    val nickname: String,
    val division: SkillDivision,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val points: Int,
    val isPromoted: Boolean = false,
    val earnsChampionTicket: Boolean = false
)

data class GroupCompetition(
    val groupId: String,
    val title: String,
    val division: SkillDivision,
    val maxSlots: Int = 10,
    val invitePoolSize: Int = 30,
    val members: List<CompetitionPlayer> = emptyList(),
    val fixtures: List<GroupMatchFixture> = emptyList(),
    val isHalfCompetition: Boolean = true
) {
    val isFull: Boolean
        get() = members.size >= maxSlots

    val remainingSlots: Int
        get() = (maxSlots - members.size).coerceAtLeast(0)
}

object CompetitionEngine {

    fun calculateSkillScore(stats: PlayerStats, bestStreak: Int): Double {
        if (stats.totalGames <= 0) {
            return (bestStreak * 4.0).coerceAtMost(35.0)
        }
        val winRate = (stats.player1Wins.toDouble() / stats.totalGames.toDouble()) * 100.0
        val streakBonus = (bestStreak * 2.5).coerceAtMost(15.0)
        return (winRate * 0.85 + streakBonus).coerceIn(0.0, 100.0)
    }

    fun resolveDivision(skillScore: Double): SkillDivision = when {
        skillScore >= SkillDivision.MASTER.minScore -> SkillDivision.MASTER
        skillScore >= SkillDivision.GOLD.minScore -> SkillDivision.GOLD
        skillScore >= SkillDivision.SILVER.minScore -> SkillDivision.SILVER
        else -> SkillDivision.BRONZE
    }

    /**
     * Menghitung jam lokal (0..23) dari jam UTC dan offset zona waktu (misal WIB = +7).
     */
    fun toLocalHour(utcHour: Int, utcOffsetHours: Int): Int {
        val raw = (utcHour + utcOffsetHours) % 24
        return if (raw < 0) raw + 24 else raw
    }

    /**
     * Undangan dikirim di luar jam kerja normal (default 17:00 - 21:59 waktu lokal).
     */
    fun isEligibleForEveningInvite(
        localHour: Int,
        startHourInclusive: Int = 17,
        endHourExclusive: Int = 22
    ): Boolean {
        val hour = localHour.coerceIn(0, 23)
        return hour in startHourInclusive until endHourExclusive
    }

    /**
     * Memilih kandidat undangan dari pool berdasarkan cluster divisi yang sama
     * dan jam lokal yang berada pada rentang sore/malam.
     */
    fun selectInviteCandidates(
        candidates: List<CompetitionPlayer>,
        targetDivision: SkillDivision,
        utcHourNow: Int,
        invitePoolLimit: Int = 30,
        allowDivisionFallback: Boolean = true
    ): List<CompetitionInvite> {
        val eligibleByTimeAndCluster = candidates.filter { player ->
            val localHour = toLocalHour(utcHourNow, player.utcOffsetHours)
            player.division == targetDivision && isEligibleForEveningInvite(localHour)
        }

        val pool = if (eligibleByTimeAndCluster.isNotEmpty() || !allowDivisionFallback) {
            eligibleByTimeAndCluster
        } else {
            candidates.filter { player ->
                val localHour = toLocalHour(utcHourNow, player.utcOffsetHours)
                isEligibleForEveningInvite(localHour)
            }
        }

        return pool
            .sortedByDescending { if (it.hasChampionTicket) 1 else 0 }
            .take(invitePoolLimit)
            .mapIndexed { idx, player ->
                val localHour = toLocalHour(utcHourNow, player.utcOffsetHours)
                CompetitionInvite(
                    inviteId = "inv_${targetDivision.name.lowercase()}_${player.id}_$idx",
                    groupId = "grp_${targetDivision.name.lowercase()}",
                    targetPlayerId = player.id,
                    division = targetDivision,
                    sentAtLocalHour = localHour,
                    status = InviteStatus.PENDING
                )
            }
    }

    /**
     * Algoritma otomatis menyusun jadwal pasangan (fixtures) untuk grup.
     * Pada 1/2 kompetisi (isHalfCompetition = true), setiap pemain hanya memainkan
     * separuh dari total pertemuan unik yang tersedia agar durasi kompetisi ringkas.
     */
    fun generateGroupFixtures(
        members: List<CompetitionPlayer>,
        isHalfCompetition: Boolean = true
    ): List<GroupMatchFixture> {
        if (members.size < 2) return emptyList()

        val sortedIds = members.map { it.id }
        val uniquePairs = mutableListOf<Pair<String, String>>()
        for (i in sortedIds.indices) {
            for (j in i + 1 until sortedIds.size) {
                uniquePairs += sortedIds[i] to sortedIds[j]
            }
        }

        val targetMatchCount = if (isHalfCompetition) {
            ceil(uniquePairs.size / 2.0).toInt().coerceAtLeast(1)
        } else {
            uniquePairs.size
        }

        val matchesPerPlayer = mutableMapOf<String, Int>().apply {
            sortedIds.forEach { put(it, 0) }
        }
        val selectedPairs = mutableListOf<Pair<String, String>>()

        // Urutkan pasangan agar beban tanding tiap pemain merata
        val remaining = uniquePairs.toMutableList()
        while (selectedPairs.size < targetMatchCount && remaining.isNotEmpty()) {
            remaining.sortBy { (a, b) ->
                (matchesPerPlayer[a] ?: 0) + (matchesPerPlayer[b] ?: 0)
            }
            val nextPair = remaining.removeAt(0)
            selectedPairs += nextPair
            matchesPerPlayer[nextPair.first] = (matchesPerPlayer[nextPair.first] ?: 0) + 1
            matchesPerPlayer[nextPair.second] = (matchesPerPlayer[nextPair.second] ?: 0) + 1
        }

        val maxPerRound = (members.size / 2).coerceAtLeast(1)
        return selectedPairs.mapIndexed { index, (a, b) ->
            GroupMatchFixture(
                matchId = "m_${index + 1}_${a}_$b",
                roundNumber = (index / maxPerRound) + 1,
                playerAId = a,
                playerBId = b
            )
        }
    }

    /**
     * Menghitung klasemen grup dengan poin Menang = 2, Seri = 1, Kalah = 0,
     * serta menandai promosi divisi (Top 2) & tiket Champions Group (Rank 1).
     */
    fun computeStandings(
        members: List<CompetitionPlayer>,
        fixtures: List<GroupMatchFixture>
    ): List<GroupStandingRow> {
        val rows = members.map { member ->
            val involved = fixtures.filter {
                it.isCompleted && (it.playerAId == member.id || it.playerBId == member.id)
            }
            var wins = 0
            var draws = 0
            var losses = 0
            var points = 0

            involved.forEach { match ->
                points += match.pointsFor(member.id)
                when {
                    match.isWinFor(member.id) -> wins++
                    match.isDraw() -> draws++
                    else -> losses++
                }
            }

            GroupStandingRow(
                rank = 0,
                playerId = member.id,
                nickname = member.nickname,
                division = member.division,
                played = involved.size,
                wins = wins,
                draws = draws,
                losses = losses,
                points = points
            )
        }

        return rows
            .sortedWith(
                compareByDescending<GroupStandingRow> { it.points }
                    .thenByDescending { it.wins }
                    .thenBy { it.losses }
                    .thenBy { it.nickname }
            )
            .mapIndexed { idx, row ->
                val rank = idx + 1
                row.copy(
                    rank = rank,
                    isPromoted = rank <= 2,
                    earnsChampionTicket = rank == 1
                )
            }
    }
}