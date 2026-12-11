package com.example.memoryblock.model

data class TeamMemberSlot(
    val player: CompetitionPlayer,
    val lineupOrder: Int, // 1..5
    val isCaptain: Boolean = false
)

data class CompetitionTeam(
    val teamId: String,
    val teamName: String,
    val division: SkillDivision,
    val members: List<CompetitionPlayer>, // Idealnya 5 pemain
    val lineupOrderIds: List<String> = emptyList(),
    val isLineupLocked: Boolean = false,
    val teamWins: Int = 0,
    val teamLosses: Int = 0
) {
    val captain: CompetitionPlayer?
        get() = members.maxByOrNull { it.skillScore }

    val averageSkill: Double
        get() = if (members.isEmpty()) 0.0 else members.map { it.skillScore }.average()

    fun orderedMembers(): List<TeamMemberSlot> {
        val capId = captain?.id
        val byId = members.associateBy { it.id }
        val orderedIds = if (lineupOrderIds.size == members.size && lineupOrderIds.toSet() == byId.keys) {
            lineupOrderIds
        } else {
            members.sortedByDescending { it.skillScore }.map { it.id }
        }
        return orderedIds.mapIndexed { idx, id ->
            val player = byId.getValue(id)
            TeamMemberSlot(
                player = player,
                lineupOrder = idx + 1,
                isCaptain = player.id == capId
            )
        }
    }
}

data class ParallelDuelSlot(
    val slotNumber: Int, // 1..5
    val teamAPlayerId: String,
    val teamAPlayerName: String,
    val teamBPlayerId: String,
    val teamBPlayerName: String,
    val teamAScore: Int? = null,
    val teamBScore: Int? = null
) {
    val isCompleted: Boolean
        get() = teamAScore != null && teamBScore != null

    val winnerTeamId: String?
        get() {
            val a = teamAScore ?: return null
            val b = teamBScore ?: return null
            return when {
                a > b -> "A"
                b > a -> "B"
                else -> null
            }
        }
}

data class TeamVsTeamMatch(
    val matchId: String,
    val teamA: CompetitionTeam,
    val teamB: CompetitionTeam,
    val slots: List<ParallelDuelSlot> = emptyList()
) {
    val teamAWonSlots: Int
        get() = slots.count { it.winnerTeamId == "A" }

    val teamBWonSlots: Int
        get() = slots.count { it.winnerTeamId == "B" }

    val completedSlotsCount: Int
        get() = slots.count { it.isCompleted }

    /**
     * Dalam 5 partai paralel, tim pertama yang mencapai 3 kemenangan sudah mengunci kemenangan.
     */
    val winningTeamSide: String?
        get() = when {
            teamAWonSlots >= 3 -> "A"
            teamBWonSlots >= 3 -> "B"
            slots.isNotEmpty() && slots.all { it.isCompleted } -> when {
                teamAWonSlots > teamBWonSlots -> "A"
                teamBWonSlots > teamAWonSlots -> "B"
                else -> null
            }
            else -> null
        }

    val isDecidedEarly: Boolean
        get() = (teamAWonSlots >= 3 || teamBWonSlots >= 3) && completedSlotsCount < slots.size
}

object TeamBattleEngine {

    /**
     * Memilih 2 tim beranggota 5 orang dengan rata-rata skill terdekat
     * agar pertandingan antar-grup seimbang.
     */
    fun findBalancedOpponentTeam(
        sourceTeam: CompetitionTeam,
        candidateTeams: List<CompetitionTeam>
    ): CompetitionTeam? {
        return candidateTeams
            .filter { it.teamId != sourceTeam.teamId && it.members.size == sourceTeam.members.size }
            .minByOrNull { kotlin.math.abs(it.averageSkill - sourceTeam.averageSkill) }
    }

    /**
     * Menetapkan urutan tampil pemain (1..5) oleh Captain.
     * Jika ID tidak lengkap, otomatis jatuh ke urutan skill tertinggi ke terendah.
     */
    fun setCaptainLineup(
        team: CompetitionTeam,
        orderedPlayerIds: List<String>,
        lockNow: Boolean = false
    ): CompetitionTeam {
        val memberMap = team.members.associateBy { it.id }
        val validUniqueIds = orderedPlayerIds.distinct().filter { it in memberMap }
        val finalOrder = if (validUniqueIds.size == team.members.size) {
            validUniqueIds
        } else {
            val remaining = team.members
                .filterNot { it.id in validUniqueIds }
                .sortedByDescending { it.skillScore }
                .map { it.id }
            validUniqueIds + remaining
        }
        return team.copy(
            lineupOrderIds = finalOrder,
            isLineupLocked = lockNow || team.isLineupLocked
        )
    }

    /**
     * Membentuk 5 partai paralel (Slot #1 vs Slot #1 .. Slot #5 vs Slot #5).
     * Susunan lawan tetap disembunyikan sampai kedua tim mengunci lineup (blind).
     */
    fun buildParallelSlots(
        teamA: CompetitionTeam,
        teamB: CompetitionTeam
    ): List<ParallelDuelSlot> {
        val orderedA = teamA.orderedMembers()
        val orderedB = teamB.orderedMembers()
        val pairCount = minOf(orderedA.size, orderedB.size)

        return (0 until pairCount).map { idx ->
            val slotA = orderedA[idx]
            val slotB = orderedB[idx]
            val revealOpponent = teamA.isLineupLocked && teamB.isLineupLocked
            ParallelDuelSlot(
                slotNumber = idx + 1,
                teamAPlayerId = slotA.player.id,
                teamAPlayerName = slotA.player.nickname,
                teamBPlayerId = slotB.player.id,
                teamBPlayerName = if (revealOpponent) slotB.player.nickname else "Tersembunyi (Blind)",
                teamAScore = null,
                teamBScore = null
            )
        }
    }
}