package com.example.memoryblock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.memoryblock.model.LeaderboardUiModel
import com.example.memoryblock.model.RankedPlayer
import java.util.Locale

private val DialogContainerColor = Color(0xFFF4EFF9)
private val RowSurfaceColor = Color(0xFFECE7F2)
private val RowBorderColor = Color(0xFFD6CEE2)
private val HighlightSurfaceColor = Color(0xFFE5DCF5)
private val AccentPurple = Color(0xFF5E35B1)
private val PrimaryInk = Color(0xFF1D1924)
private val SecondaryInk = Color(0xFF5A5266)

@Composable
fun LeaderboardDialog(
    leaderboard: LeaderboardUiModel,
    currentNickname: String = "",
    onUpdateNickname: (String) -> Unit = {},
    onPlayAgain: () -> Unit,
    onOk: () -> Unit
) {
    var showEditNickname by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onOk) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = DialogContainerColor,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Leaderboard Online",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryInk
                        )
                        if (currentNickname.isNotBlank()) {
                            Text(
                                text = "Nama kamu: $currentNickname",
                                style = MaterialTheme.typography.labelMedium,
                                color = SecondaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    TextButton(
                        onClick = { showEditNickname = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Ubah nickname",
                            tint = AccentPurple,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 2.dp)
                        )
                        Text(
                            text = "Ganti Nama",
                            color = AccentPurple,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (leaderboard.topTen.isEmpty()) {
                    Text(
                        text = "Belum ada data peringkat pertandingan online.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryInk,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(leaderboard.topTen, key = { it.entry.id }) { item ->
                            LeaderboardRow(
                                ranked = item,
                                highlightDevice = item.entry.isCurrentDevice,
                                onEditClick = if (item.entry.isCurrentDevice) {
                                    { showEditNickname = true }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }

                val devicePlayer = leaderboard.currentDevicePlayer
                if (devicePlayer != null && !leaderboard.isCurrentDeviceInTopTen) {
                    HorizontalDivider(color = RowBorderColor)
                    Text(
                        text = "Peringkat HP Ini",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentPurple
                    )
                    LeaderboardRow(
                        ranked = devicePlayer,
                        highlightDevice = true,
                        onEditClick = { showEditNickname = true }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPlayAgain,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color(0xFF9E94AD)),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "Main Lagi",
                            color = AccentPurple,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = onOk,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentPurple,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "OK",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showEditNickname) {
        NicknameEditDialog(
            initialNickname = currentNickname.ifBlank {
                leaderboard.currentDevicePlayer?.entry?.name ?: "Pemain_0000"
            },
            onDismiss = { showEditNickname = false },
            onSave = { newNick ->
                onUpdateNickname(newNick)
                showEditNickname = false
            }
        )
    }
}

@Composable
private fun NicknameEditDialog(
    initialNickname: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember(initialNickname) { mutableStateOf(initialNickname) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Nickname Pemain",
                fontWeight = FontWeight.Bold,
                color = PrimaryInk
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Opsional (3–16 karakter). Kosongkan atau simpan untuk memakai nama otomatis/tersimpan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryInk
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(16) },
                    label = { Text("Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = SecondaryInk)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentPurple,
                    contentColor = Color.White
                )
            ) {
                Text("Simpan")
            }
        }
    )
}

@Composable
private fun LeaderboardRow(
    ranked: RankedPlayer,
    highlightDevice: Boolean,
    onEditClick: (() -> Unit)?
) {
    val winRateText = String.format(Locale.US, "%.1f%%", ranked.entry.effectiveWinRate)
    val rawRateText = String.format(Locale.US, "%.0f%%", ranked.entry.rawWinRate)
    val displayName = if (highlightDevice && !ranked.entry.name.contains("HP Ini", ignoreCase = true)) {
        "${ranked.entry.name} (HP Ini)"
    } else {
        ranked.entry.name
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlightDevice) HighlightSurfaceColor else RowSurfaceColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlightDevice) AccentPurple.copy(alpha = 0.55f) else RowBorderColor
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "#${ranked.rank}",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryInk,
                modifier = Modifier.width(34.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (onEditClick != null) {
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit nickname",
                                tint = AccentPurple,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${ranked.entry.wins}M / ${ranked.entry.played} Main • WR asli $rawRateText",
                    fontSize = 12.sp,
                    color = SecondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = winRateText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AccentPurple
            )
        }
    }
}