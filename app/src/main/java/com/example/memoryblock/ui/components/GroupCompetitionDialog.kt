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
import com.example.memoryblock.model.GroupMatchFixture
import com.example.memoryblock.model.GroupStandingRow
import com.example.memoryblock.viewmodel.GroupCompetitionUiState

@Composable
fun GroupCompetitionDialog(
    uiState: GroupCompetitionUiState,
    onJoinSlot: () -> Unit,
    onFillSlots: () -> Unit,
    onRecordSampleWinA: (GroupMatchFixture) -> Unit,
    onRecordSampleDraw: (GroupMatchFixture) -> Unit,
    onResetSampleGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val comp = uiState.competition
    val isJoined = comp.members.any { it.id == uiState.localPlayer.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = comp.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Cluster: ${uiState.localPlayer.division.title} • Slot ${comp.members.size}/${comp.maxSlots} • Undangan: ${uiState.invites.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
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
                            Text(
                                text = "Aturan: Menang = 2 pts • Seri = 1 pt • Kalah = 0 pt",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Undangan dijadwalkan di luar jam kerja (17:00–21:59 waktu lokal) sesuai cluster skill.",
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onJoinSlot,
                                    enabled = !isJoined && !comp.isFull,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isJoined) "Sudah Gabung" else "Ambil Slot")
                                }
                                OutlinedButton(
                                    onClick = onFillSlots,
                                    enabled = !comp.isFull,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Penuhi (${comp.remainingSlots})")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Klasemen Grup (Top 2 Naik Divisi • #1 Tiket Juara)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                }

                items(uiState.standings, key = { it.playerId }) { row ->
                    StandingRowItem(row = row)
                }

                if (comp.fixtures.isNotEmpty()) {
                    item {
                        Text(
                            text = "Jadwal Pasangan 1/2 Kompetisi (${comp.fixtures.size} Match)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    }

                    items(comp.fixtures.take(8), key = { it.matchId }) { fixture ->
                        FixtureRowItem(
                            fixture = fixture,
                            onWinA = { onRecordSampleWinA(fixture) },
                            onDraw = { onRecordSampleDraw(fixture) }
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onResetSampleGroup) {
                    Text("Reset Grup")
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
private fun StandingRowItem(row: GroupStandingRow) {
    val rewardTag = when {
        row.earnsChampionTicket -> " • 🎟️ Promosi"
        row.isPromoted -> " • ⬆️ Promosi"
        else -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#${row.rank} ${row.nickname}$rewardTag",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (row.isPromoted) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${row.points} pts (${row.wins}M/${row.draws}S/${row.losses}K)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FixtureRowItem(
    fixture: GroupMatchFixture,
    onWinA: () -> Unit,
    onDraw: () -> Unit
) {
    val scoreText = if (fixture.isCompleted) {
        "${fixture.playerAScore} - ${fixture.playerBScore}"
    } else {
        "Belum main"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "R${fixture.roundNumber}: ${fixture.playerAId} vs ${fixture.playerBId}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = scoreText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!fixture.isCompleted) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onWinA) {
                    Text("A Menang", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onDraw) {
                    Text("Seri", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}