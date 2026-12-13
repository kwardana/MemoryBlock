package com.example.memoryblock.viewmodel

import com.example.memoryblock.model.CompetitionPlayer
import com.example.memoryblock.model.CompetitionTeam
import com.example.memoryblock.model.ParallelDuelSlot
import com.example.memoryblock.model.SkillDivision
import com.example.memoryblock.model.TeamBattleEngine
import com.example.memoryblock.model.TeamVsTeamMatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TeamBattleUiState(
    val match: TeamVsTeamMatch? = null,
    val selectedDivision: SkillDivision = SkillDivision.SILVER,
    val statusMessage: String? = null
)

class TeamBattleController {

    private val _state = MutableStateFlow(TeamBattleUiState())
    val state: StateFlow<TeamBattleUiState> = _state.asStateFlow()

    init {
        startNewTeamBattle(division = SkillDivision.SILVER)
    }

    fun startNewTeamBattle(
        division: SkillDivision = _state.value.selectedDivision,
        localNickname: String = "Pemain_0000",
        localSkillScore: Double = 55.0
    ) {
        val baseScore = when (division) {
            SkillDivision.BRONZE -> 32.0
            SkillDivision.SILVER -> 55.0
            SkillDivision.GOLD -> 73.0
            SkillDivision.MASTER -> 88.0
        }

        val teamAPlayers = listOf(
            CompetitionPlayer(
                id = "a1",
                nickname = localNickname,
                skillScore = localSkillScore.coerceIn(0.0, 100.0),
                division = division
            ),
            CompetitionPlayer("a2", "Raka_99", (baseScore + 6.0).coerceAtMost(100.0), division),
            CompetitionPlayer("a3", "Nadia_K", (baseScore + 2.0).coerceAtMost(100.0), division),
            CompetitionPlayer("a4", "Bima_ID", (baseScore - 2.0).coerceAtLeast(0.0), division),
            CompetitionPlayer("a5", "Salsa_M", (baseScore - 5.0).coerceAtLeast(0.0), division)
        )

        val teamBPlayers = listOf(
            CompetitionPlayer("b1", "Dimas_R", (baseScore + 7.0).coerceAtMost(100.0), division),
            CompetitionPlayer("b2", "Tari_A", (baseScore + 3.0).coerceAtMost(100.0), division),
            CompetitionPlayer("b3", "Fajar_W", (baseScore + 1.0).coerceAtMost(100.0), division),
            CompetitionPlayer("b4", "Lala_P", (baseScore - 3.0).coerceAtLeast(0.0), division),
            CompetitionPlayer("b5", "Yoga_S", (baseScore - 6.0).coerceAtLeast(0.0), division)
        )

        val initialTeamA = CompetitionTeam(
            teamId = "team_alpha",
            teamName = "Regu Alpha",
            division = division,
            members = teamAPlayers,
            lineupOrderIds = teamAPlayers.sortedByDescending { it.skillScore }.map { it.id },
            isLineupLocked = false
        )

        val initialTeamB = CompetitionTeam(
            teamId = "team_beta",
            teamName = "Regu Beta",
            division = division,
            members = teamBPlayers,
            lineupOrderIds = teamBPlayers.sortedByDescending { it.skillScore }.map { it.id },
            isLineupLocked = false
        )

        val balancedTeamB = TeamBattleEngine.findBalancedOpponentTeam(
            sourceTeam = initialTeamA,
            candidateTeams = listOf(initialTeamB)
        ) ?: initialTeamB

        val slots = TeamBattleEngine.buildParallelSlots(initialTeamA, balancedTeamB)
        val newMatch = TeamVsTeamMatch(
            matchId = "tvt_${division.name.lowercase()}_01",
            teamA = initialTeamA,
            teamB = balancedTeamB,
            slots = slots
        )

        val capA = initialTeamA.captain?.nickname ?: "-"
        val capB = balancedTeamB.captain?.nickname ?: "-"

        _state.update {
            it.copy(
                match = newMatch,
                selectedDivision = division,
                statusMessage = "Captain Alpha: $capA • Captain Beta: $capB. Susun urutan blind lalu kunci lineup."
            )
        }
    }

    fun swapTeamAOrder(indexA: Int, indexB: Int) {
        _state.update { cur ->
            val match = cur.match ?: return@update cur
            val teamA = match.teamA
            if (teamA.isLineupLocked) {
                return@update cur.copy(statusMessage = "Lineup Regu Alpha sudah dikunci.")
            }
            val currentOrder = teamA.orderedMembers().map { it.player.id }.toMutableList()
            if (indexA !in currentOrder.indices || indexB !in currentOrder.indices || indexA == indexB) {
                return@update cur
            }
            val tmp = currentOrder[indexA]
            currentOrder[indexA] = currentOrder[indexB]
            currentOrder[indexB] = tmp

            val updatedA = TeamBattleEngine.setCaptainLineup(teamA, currentOrder, lockNow = false)
            val updatedSlots = TeamBattleEngine.buildParallelSlots(updatedA, match.teamB)
            cur.copy(
                match = match.copy(teamA = updatedA, slots = updatedSlots),
                statusMessage = "Urutan Regu Alpha diperbarui (belum dikunci)."
            )
        }
    }

    fun lockTeamALineup() {
        _state.update { cur ->
            val match = cur.match ?: return@update cur
            val lockedA = match.teamA.copy(isLineupLocked = true)
            // Untuk simulasi lokal langsung, Kapten lawan otomatis mengunci urutan saat Regu Alpha mengunci
            val lockedB = match.teamB.copy(isLineupLocked = true)
            val revealedSlots = TeamBattleEngine.buildParallelSlots(lockedA, lockedB)

            cur.copy(
                match = match.copy(teamA = lockedA, teamB = lockedB, slots = revealedSlots),
                statusMessage = "Lineup terkunci! 5 partai paralel (Slot #1-#5) terbuka dan dapat dimainkan bersamaan."
            )
        }
    }

    fun recordSlotResult(slotNumber: Int, scoreA: Int, scoreB: Int) {
        _state.update { cur ->
            val match = cur.match ?: return@update cur
            val bothLocked = match.teamA.isLineupLocked && match.teamB.isLineupLocked
            if (!bothLocked) {
                return@update cur.copy(statusMessage = "Kunci lineup kedua regu terlebih dahulu sebelum memulai partai.")
            }

            val updatedSlots: List<ParallelDuelSlot> = match.slots.map { slot ->
                if (slot.slotNumber == slotNumber) {
                    slot.copy(
                        teamAScore = scoreA.coerceAtLeast(0),
                        teamBScore = scoreB.coerceAtLeast(0)
                    )
                } else {
                    slot
                }
            }

            val updatedMatch = match.copy(slots = updatedSlots)
            val msg = when (updatedMatch.winningTeamSide) {
                "A" -> "${updatedMatch.teamA.teamName} unggul ${updatedMatch.teamAWonSlots}-${updatedMatch.teamBWonSlots} dan mengamankan kemenangan seri!"
                "B" -> "${updatedMatch.teamB.teamName} unggul ${updatedMatch.teamBWonSlots}-${updatedMatch.teamAWonSlots} dan mengamankan kemenangan seri!"
                else -> "Partai #$slotNumber selesai (${updatedMatch.teamAWonSlots} - ${updatedMatch.teamBWonSlots})."
            }

            cur.copy(
                match = updatedMatch,
                statusMessage = msg
            )
        }
    }

    fun addPointA(slotNumber: Int) {
        _state.update { cur ->
            val match = cur.match ?: return@update cur
            val bothLocked = match.teamA.isLineupLocked && match.teamB.isLineupLocked
            if (!bothLocked) {
                return@update cur.copy(statusMessage = "Kunci lineup kedua regu terlebih dahulu sebelum menambah poin.")
            }

            val updatedSlots: List<ParallelDuelSlot> = match.slots.map { slot ->
                if (slot.slotNumber == slotNumber && !slot.isCompleted) {
                    val currentA = slot.teamAScore ?: 0
                    slot.copy(teamAScore = currentA + 1)
                } else {
                    slot
                }
            }

            val updatedMatch = match.copy(slots = updatedSlots)
            cur.copy(
                match = updatedMatch,
                statusMessage = "Poin Regu Alpha bertambah pada Partai #$slotNumber."
            )
        }
    }

    fun addPointB(slotNumber: Int) {
        _state.update { cur ->
            val match = cur.match ?: return@update cur
            val bothLocked = match.teamA.isLineupLocked && match.teamB.isLineupLocked
            if (!bothLocked) {
                return@update cur.copy(statusMessage = "Kunci lineup kedua regu terlebih dahulu sebelum menambah poin.")
            }

            val updatedSlots: List<ParallelDuelSlot> = match.slots.map { slot ->
                if (slot.slotNumber == slotNumber && !slot.isCompleted) {
                    val currentB = slot.teamBScore ?: 0
                    slot.copy(teamBScore = currentB + 1)
                } else {
                    slot
                }
            }

            val updatedMatch = match.copy(slots = updatedSlots)
            cur.copy(
                match = updatedMatch,
                statusMessage = "Poin Regu Beta bertambah pada Partai #$slotNumber."
            )
        }
    }

    fun refreshBattleStatus() {
        _state.update { cur ->
            val match = cur.match ?: return@update cur
            val wonA = match.teamAWonSlots
            val wonB = match.teamBWonSlots
            val completedCount = match.slots.count { it.isCompleted }

            val summaryMsg = when (match.winningTeamSide) {
                "A" -> "Status diperbarui: ${match.teamA.teamName} mengamankan seri ($wonA-$wonB) • $completedCount/5 slot selesai."
                "B" -> "Status diperbarui: ${match.teamB.teamName} mengamankan seri ($wonB-$wonA) • $completedCount/5 slot selesai."
                else -> "Status diperbarui: Skor seri $wonA-$wonB • $completedCount/5 slot selesai."
            }

            cur.copy(statusMessage = summaryMsg)
        }
    }
}