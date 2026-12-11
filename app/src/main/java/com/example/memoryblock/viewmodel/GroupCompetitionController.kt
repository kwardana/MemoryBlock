package com.example.memoryblock.viewmodel

import com.example.memoryblock.model.CompetitionEngine
import com.example.memoryblock.model.CompetitionInvite
import com.example.memoryblock.model.CompetitionPlayer
import com.example.memoryblock.model.GroupCompetition
import com.example.memoryblock.model.GroupMatchFixture
import com.example.memoryblock.model.GroupStandingRow
import com.example.memoryblock.model.InviteStatus
import com.example.memoryblock.model.PlayerStats
import com.example.memoryblock.model.SkillDivision
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GroupCompetitionUiState(
    val localPlayer: CompetitionPlayer = CompetitionPlayer(
        id = "local_player",
        nickname = "Pemain_0000",
        skillScore = 50.0,
        division = SkillDivision.SILVER,
        utcOffsetHours = 7
    ),
    val competition: GroupCompetition = GroupCompetition(
        groupId = "grp_silver_01",
        title = "Kompetisi Grup Silver #01",
        division = SkillDivision.SILVER,
        maxSlots = 10,
        invitePoolSize = 30,
        isHalfCompetition = true
    ),
    val invites: List<CompetitionInvite> = emptyList(),
    val standings: List<GroupStandingRow> = emptyList(),
    val statusMessage: String? = null
)

class GroupCompetitionController {

    private val _state = MutableStateFlow(GroupCompetitionUiState())
    val state: StateFlow<GroupCompetitionUiState> = _state.asStateFlow()

    init {
        initializeSampleCompetition()
    }

    fun syncLocalPlayer(
        nickname: String,
        stats: PlayerStats,
        bestStreak: Int,
        utcOffsetHours: Int = 7
    ) {
        val score = CompetitionEngine.calculateSkillScore(stats, bestStreak)
        val division = CompetitionEngine.resolveDivision(score)
        _state.update { cur ->
            val updatedLocal = cur.localPlayer.copy(
                nickname = nickname,
                skillScore = score,
                division = division,
                utcOffsetHours = utcOffsetHours
            )
            val updatedMembers = cur.competition.members.map { member ->
                if (member.id == updatedLocal.id) updatedLocal else member
            }
            val updatedComp = cur.competition.copy(
                division = division,
                members = updatedMembers
            )
            cur.copy(
                localPlayer = updatedLocal,
                competition = updatedComp,
                standings = CompetitionEngine.computeStandings(updatedMembers, updatedComp.fixtures)
            )
        }
    }

    fun initializeSampleCompetition(
        utcHourNow: Int = 12,
        ignoreTimeWindowForPreview: Boolean = true
    ) {
        val cur = _state.value
        val targetDiv = cur.localPlayer.division
        val candidatePool = buildSampleCandidates(targetDiv, cur.localPlayer)

        // Jika di luar jendela 17:00-21:59 dan sedang preview, pakai jam 18:00 WIB sebagai simulasi sore/malam
        val effectiveUtcHour = if (ignoreTimeWindowForPreview) {
            val localHour = CompetitionEngine.toLocalHour(utcHourNow, cur.localPlayer.utcOffsetHours)
            if (CompetitionEngine.isEligibleForEveningInvite(localHour)) {
                utcHourNow
            } else {
                (18 - cur.localPlayer.utcOffsetHours + 24) % 24
            }
        } else {
            utcHourNow
        }

        val generatedInvites = CompetitionEngine.selectInviteCandidates(
            candidates = candidatePool,
            targetDivision = targetDiv,
            utcHourNow = effectiveUtcHour,
            invitePoolLimit = cur.competition.invitePoolSize
        )

        // Isi awal 4 slot pertama agar rebutan sisa 6 slot terasa langsung
        val initialMembers = candidatePool.take(4)
        val initialInvites = generatedInvites.mapIndexed { index, inv ->
            if (index < 4) inv.copy(status = InviteStatus.ACCEPTED) else inv
        }

        val newComp = GroupCompetition(
            groupId = "grp_${targetDiv.name.lowercase()}_01",
            title = "Kompetisi ${targetDiv.title} (1/2 Liga)",
            division = targetDiv,
            maxSlots = 10,
            invitePoolSize = 30,
            members = initialMembers,
            fixtures = emptyList(),
            isHalfCompetition = true
        )

        _state.update {
            it.copy(
                competition = newComp,
                invites = initialInvites,
                standings = CompetitionEngine.computeStandings(initialMembers, emptyList()),
                statusMessage = "Undangan dikirim ke ${initialInvites.size} pemain cluster ${targetDiv.title}. Sisa ${newComp.remainingSlots} slot."
            )
        }
    }

    fun acceptLocalInvite() {
        _state.update { cur ->
            val comp = cur.competition
            if (comp.isFull) {
                return@update cur.copy(
                    statusMessage = "Slot grup sudah penuh (${comp.maxSlots}/${comp.maxSlots}). Coba grup berikutnya."
                )
            }
            val alreadyJoined = comp.members.any { it.id == cur.localPlayer.id }
            if (alreadyJoined) {
                return@update cur.copy(
                    statusMessage = "Kamu sudah terdaftar di grup ini."
                )
            }

            val updatedMembers = comp.members + cur.localPlayer
            val updatedInvites = cur.invites.map { inv ->
                if (inv.targetPlayerId == cur.localPlayer.id) {
                    inv.copy(status = InviteStatus.ACCEPTED)
                } else {
                    inv
                }
            }

            val fixtures = if (updatedMembers.size >= 2) {
                CompetitionEngine.generateGroupFixtures(
                    members = updatedMembers,
                    isHalfCompetition = comp.isHalfCompetition
                )
            } else {
                emptyList()
            }

            val updatedComp = comp.copy(
                members = updatedMembers,
                fixtures = fixtures
            )

            cur.copy(
                competition = updatedComp,
                invites = updatedInvites,
                standings = CompetitionEngine.computeStandings(updatedMembers, fixtures),
                statusMessage = "Bergabung ke grup (${updatedMembers.size}/${comp.maxSlots} pemain). Jadwal 1/2 kompetisi siap: ${fixtures.size} match."
            )
        }
    }

    fun fillRemainingSlotsAutomatically() {
        _state.update { cur ->
            val comp = cur.competition
            if (comp.isFull) {
                return@update cur.copy(statusMessage = "Semua ${comp.maxSlots} slot grup sudah terisi.")
            }

            val existingIds = comp.members.map { it.id }.toSet()
            val extraPool = buildSampleCandidates(comp.division, cur.localPlayer)
                .filterNot { it.id in existingIds }

            val needed = comp.remainingSlots
            val addedMembers = extraPool.take(needed)
            val finalMembers = comp.members + addedMembers

            val fixtures = CompetitionEngine.generateGroupFixtures(
                members = finalMembers,
                isHalfCompetition = comp.isHalfCompetition
            )

            val updatedComp = comp.copy(
                members = finalMembers,
                fixtures = fixtures
            )

            cur.copy(
                competition = updatedComp,
                standings = CompetitionEngine.computeStandings(finalMembers, fixtures),
                statusMessage = "Grup penuh (${finalMembers.size}/${comp.maxSlots}). ${fixtures.size} jadwal 1/2 kompetisi terbentuk."
            )
        }
    }

    fun recordMatchResult(matchId: String, scoreA: Int, scoreB: Int) {
        _state.update { cur ->
            val comp = cur.competition
            val updatedFixtures: List<GroupMatchFixture> = comp.fixtures.map { fixture ->
                if (fixture.matchId == matchId) {
                    fixture.copy(
                        playerAScore = scoreA.coerceAtLeast(0),
                        playerBScore = scoreB.coerceAtLeast(0)
                    )
                } else {
                    fixture
                }
            }

            val newStandings = CompetitionEngine.computeStandings(comp.members, updatedFixtures)
            val updatedMembers = comp.members.map { member ->
                val row = newStandings.firstOrNull { it.playerId == member.id }
                if (row != null && row.earnsChampionTicket) {
                    member.copy(hasChampionTicket = true)
                } else {
                    member
                }
            }

            val updatedComp = comp.copy(
                members = updatedMembers,
                fixtures = updatedFixtures
            )

            cur.copy(
                competition = updatedComp,
                standings = newStandings,
                statusMessage = "Hasil match diperbarui (Menang = 2 pts, Seri = 1 pt, Kalah = 0 pt)."
            )
        }
    }

    private fun buildSampleCandidates(
        division: SkillDivision,
        localPlayer: CompetitionPlayer
    ): List<CompetitionPlayer> {
        val baseNames = listOf(
            "Raka_99", "Nadia_K", "Bima_ID", "Salsa_M", "Dimas_R",
            "Tari_A", "Fajar_W", "Lala_P", "Yoga_S", "Mira_D",
            "Ardi_N", "Citra_L", "Doni_P", "Eka_S", "Gilang_R",
            "Hana_M", "Irfan_K", "Joko_W", "Keisha_A", "Lutfi_B",
            "Maya_T", "Naufal_H", "Oki_D", "Putri_S", "Qori_N",
            "Reza_F", "Sinta_E", "Tegar_M", "Ulya_R", "Vino_K"
        )
        val baseScore = when (division) {
            SkillDivision.BRONZE -> 30.0
            SkillDivision.SILVER -> 55.0
            SkillDivision.GOLD -> 72.0
            SkillDivision.MASTER -> 88.0
        }
        return baseNames.mapIndexed { idx, name ->
            CompetitionPlayer(
                id = if (idx == 0) localPlayer.id else "p_${idx + 1}",
                nickname = if (idx == 0) localPlayer.nickname else name,
                skillScore = (baseScore + ((idx % 5) - 2) * 2.0).coerceIn(0.0, 100.0),
                division = division,
                utcOffsetHours = 7,
                hasChampionTicket = idx == 1,
                championBadges = if (idx == 1) 1 else 0
            )
        }
    }
}