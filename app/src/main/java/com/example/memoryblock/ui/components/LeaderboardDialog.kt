package com.example.memoryblock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    onPlayAgain: () -> Unit,
    onOk: () -> Unit
) {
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
                Text(
                    text = "Leaderboard Online",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryInk
                )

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
                                highlightDevice = item.entry.isCurrentDevice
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
                        highlightDevice = true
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
}

@Composable
private fun LeaderboardRow(
    ranked: RankedPlayer,
    highlightDevice: Boolean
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
                Text(
                    text = displayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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