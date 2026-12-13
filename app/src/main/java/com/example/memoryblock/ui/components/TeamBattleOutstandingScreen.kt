package com.example.memoryblock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.memoryblock.model.ParallelDuelSlot
import com.example.memoryblock.viewmodel.TeamBattleUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamBattleOutstandingScreen(
    uiState: TeamBattleUiState,
    activeSlotTurnSeconds: Int = 15,
    onSwapOrder: (Int, Int) -> Unit,
    onLockLineup: () -> Unit,
    onAddPointA: (Int) -> Unit,
    onAddPointB: (Int) -> Unit,
    onRecordWinA: (Int) -> Unit,
    onRecordWinB: (Int) -> Unit,
    onRefreshStatus: () -> Unit,
    onResetBattle: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val match = uiState.match
    val teamA = match?.teamA
    val teamB = match?.teamB
    val wonA = match?.teamAWonSlots ?: 0
    val wonB = match?.teamBWonSlots ?: 0
    val isLocked = teamA?.isLineupLocked == true && teamB?.isLineupLocked == true

    val seriesBannerText = when {
        wonA >= 3 -> "🏆 ${teamA?.teamName ?: "Regu Alpha"} memenangkan seri ($wonA-$wonB)!"
        wonB >= 3 -> "🏆 ${teamB?.teamName ?: "Regu Beta"} memenangkan seri ($wonB-$wonA)!"
        wonA == 2 && wonB < 2 -> "⚡ MATCH SERIES POINT: 1 kemenangan lagi untuk ${teamA?.teamName ?: "Regu Alpha"}!"
        wonB == 2 && wonA < 2 -> "⚡ MATCH SERIES POINT: 1 kemenangan lagi untuk ${teamB?.teamName ?: "Regu Beta"}!"
        wonA == 2 && wonB == 2 -> "🔥 PENENTUAN TERAKHIR (2-2): Pemenang slot penentu mengunci seri!"
        else -> "Target: Menang 3 dari 5 partai paralel untuk mengunci seri."
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "MemoryBlock • Team Battle 5v5",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Match Overview / Outstanding Position",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "TEAM BATTLE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Skor Seri Utama + Banner Series Point
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF1565C0), Color(0xFFC62828))
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = teamA?.teamName ?: "REGU ALPHA",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Cap: ${teamA?.captain?.nickname ?: "-"}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.35f)
                                ) {
                                    Text(
                                        text = "$wonA  -  $wonB",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = teamB?.teamName ?: "REGU BETA",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Cap: ${teamB?.captain?.nickname ?: "-"}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = seriesBannerText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        uiState.statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Kontrol Lineup Blind (Sebelum Dikunci)
            if (!isLocked && teamA != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Susunan Blind Captain (Belum Terkunci)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Button(
                                    onClick = onLockLineup,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .padding(end = 4.dp)
                                    )
                                    Text("Kunci Lineup", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            teamA.orderedMembers().forEach { slotMember ->
                                val idx = slotMember.lineupOrder - 1
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val capTag = if (slotMember.isCaptain) " 👑" else ""
                                    Text(
                                        text = "#${slotMember.lineupOrder} ${slotMember.player.nickname}$capTag • Skill ${slotMember.player.skillScore.toInt()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (slotMember.isCaptain) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { onSwapOrder(idx, idx - 1) },
                                        enabled = idx > 0,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Naik", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Judul Daftar 5 Slot Paralel
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Outstanding Positions & 5 Partai Paralel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Slot selesai vs masih berjalan (gunakan tombol simulasi di bawah untuk menguji alur).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                }
            }

            // 5 Partai Paralel
            val slots = match?.slots.orEmpty()
            items(slots, key = { it.slotNumber }) { duel ->
                OutstandingDuelCard(
                    duel = duel,
                    isMatchLocked = isLocked,
                    turnSecondsLeft = activeSlotTurnSeconds,
                    onAddPointA = { onAddPointA(duel.slotNumber) },
                    onAddPointB = { onAddPointB(duel.slotNumber) },
                    onWinA = { onRecordWinA(duel.slotNumber) },
                    onWinB = { onRecordWinB(duel.slotNumber) }
                )
            }

            // Ringkasan Captain Kedua Regu
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Team Captain Summary",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            CaptainInfoChip(
                                roleLabel = "Captain Alpha",
                                nickname = teamA?.captain?.nickname ?: "-",
                                modifier = Modifier.weight(1f)
                            )
                            CaptainInfoChip(
                                roleLabel = "Captain Beta",
                                nickname = teamB?.captain?.nickname ?: "-",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Tombol Aksi Bawah
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 4.dp)
                        )
                        Text("Refresh Status")
                    }
                    Button(
                        onClick = onResetBattle,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Seri Baru")
                    }
                }
            }
        }
    }
}

@Composable
private fun OutstandingDuelCard(
    duel: ParallelDuelSlot,
    isMatchLocked: Boolean,
    turnSecondsLeft: Int,
    onAddPointA: () -> Unit,
    onAddPointB: () -> Unit,
    onWinA: () -> Unit,
    onWinB: () -> Unit
) {
    val statusBadgeText = when {
        duel.isCompleted -> "COMPLETED"
        isMatchLocked -> "IN PROGRESS"
        else -> "MENUNGGU LOCK"
    }
    val statusContainerColor = when {
        duel.isCompleted -> Color(0xFFE8F5E9)
        isMatchLocked -> Color(0xFFE3F2FD)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusTextColor = when {
        duel.isCompleted -> Color(0xFF1B5E20)
        isMatchLocked -> Color(0xFF0D47A1)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val outcomeLabel = when {
        !duel.isCompleted -> "Skor berjalan: Alpha ${duel.teamAScore} - ${duel.teamBScore} Beta"
        duel.winnerTeamId == "A" -> "Pemenang: Regu Alpha (${duel.teamAScore}-${duel.teamBScore})"
        duel.winnerTeamId == "B" -> "Pemenang: Regu Beta (${duel.teamAScore}-${duel.teamBScore})"
        else -> "Hasil: Seri (${duel.teamAScore}-${duel.teamBScore})"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (!duel.isCompleted && isMatchLocked) 1.5.dp else 1.dp,
            color = if (!duel.isCompleted && isMatchLocked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${duel.slotNumber}  ${duel.teamAPlayerName} vs ${duel.teamBPlayerName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusContainerColor
                ) {
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTextColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = outcomeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                if (!duel.isCompleted && isMatchLocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "00:%02d", turnSecondsLeft.coerceAtLeast(0)),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (isMatchLocked && !duel.isCompleted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onAddPointA,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("+1 A", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onAddPointB,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("+1 B", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = onWinA,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Menang A", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = onWinB,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Menang B", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptainInfoChip(
    roleLabel: String,
    nickname: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
        ) {
            Text(
                text = "👑",
                style = MaterialTheme.typography.labelMedium
            )
        }
        Column {
            Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = nickname,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}