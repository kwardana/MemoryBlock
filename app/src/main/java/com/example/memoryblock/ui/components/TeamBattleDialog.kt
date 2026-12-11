package com.example.memoryblock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.memoryblock.model.ParallelDuelSlot
import com.example.memoryblock.model.TeamMemberSlot
import com.example.memoryblock.viewmodel.TeamBattleUiState

@Composable
fun TeamBattleDialog(
    uiState: TeamBattleUiState,
    onSwapOrder: (Int, Int) -> Unit,
    onLockLineup: () -> Unit,
    onRecordWinA: (Int) -> Unit,
    onRecordWinB: (Int) -> Unit,
    onResetBattle: () -> Unit,
    onDismiss: () -> Unit
) {
    val match = uiState.match
    val teamA = match?.teamA
    val teamB = match?.teamB
    val isLocked = teamA?.isLineupLocked == true && teamB?.isLineupLocked == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Group vs Group (5v5 Paralel)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${teamA?.teamName ?: "Regu A"} ${match?.teamAWonSlots ?: 0} - ${match?.teamBWonSlots ?: 0} ${teamB?.teamName ?: "Regu B"} (Target 3/5)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val capA = teamA?.captain?.nickname ?: "-"
                            val capB = teamB?.captain?.nickname ?: "-"
                            Text(
                                text = "Captain: $capA (Alpha) • $capB (Beta)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isLocked) {
                                    "Lineup terkunci. 5 partai paralel berjalan bersamaan."
                                } else {
                                    "Atur urutan tampil sebelum dikunci. Susunan lawan disembunyikan (blind)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            uiState.statusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = onLockLineup,
                                enabled = !isLocked,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isLocked) "Lineup Sudah Terkunci" else "Kunci Urutan (Blind)")
                            }
                        }
                    }
                }

                if (!isLocked && teamA != null) {
                    val orderedSlots = teamA.orderedMembers()
                    item {
                        Text(
                            text = "Urutan Regu Alpha (Captain Atur Posisi)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    }

                    items(orderedSlots, key = { it.player.id }) { slotItem ->
                        LineupOrderRow(
                            slotItem = slotItem,
                            canMoveUp = slotItem.lineupOrder > 1,
                            onMoveUp = {
                                val idx = slotItem.lineupOrder - 1
                                onSwapOrder(idx, idx - 1)
                            }
                        )
                    }
                }

                val parallelSlots = match?.slots.orEmpty()
                if (parallelSlots.isNotEmpty()) {
                    item {
                        Text(
                            text = "5 Partai Paralel (Slot #1 - #5)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    }

                    items(parallelSlots, key = { it.slotNumber }) { duel ->
                        ParallelSlotRow(
                            duel = duel,
                            canPlay = isLocked,
                            onWinA = { onRecordWinA(duel.slotNumber) },
                            onWinB = { onRecordWinB(duel.slotNumber) }
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onResetBattle) {
                    Text("Seri Baru")
                }
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Selesai")
            }
        }
    )
}

@Composable
private fun LineupOrderRow(
    slotItem: TeamMemberSlot,
    canMoveUp: Boolean,
    onMoveUp: () -> Unit
) {
    val capBadge = if (slotItem.isCaptain) " 👑" else ""
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#${slotItem.lineupOrder} ${slotItem.player.nickname}$capBadge (${slotItem.player.skillScore.toInt()})",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (slotItem.isCaptain) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = onMoveUp,
            enabled = canMoveUp
        ) {
            Text("Naik", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ParallelSlotRow(
    duel: ParallelDuelSlot,
    canPlay: Boolean,
    onWinA: () -> Unit,
    onWinB: () -> Unit
) {
    val resultLabel = when {
        !duel.isCompleted -> "Menunggu"
        duel.winnerTeamId == "A" -> "Alpha Menang (${duel.teamAScore}-${duel.teamBScore})"
        duel.winnerTeamId == "B" -> "Beta Menang (${duel.teamAScore}-${duel.teamBScore})"
        else -> "Seri (${duel.teamAScore}-${duel.teamBScore})"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Slot #${duel.slotNumber}: ${duel.teamAPlayerName} vs ${duel.teamBPlayerName}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = resultLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (canPlay && !duel.isCompleted) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onWinA) {
                    Text("A", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onWinB) {
                    Text("B", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}