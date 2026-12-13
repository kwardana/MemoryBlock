package com.example.memoryblock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.memoryblock.model.PlayerStats
import java.util.Locale

@Composable
fun OnlineRoomDialog(
    currentRoomCode: String?,
    isConnecting: Boolean,
    statusMessage: String?,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(currentRoomCode) { mutableStateOf(false) }
    var inputCode by remember(currentRoomCode) { mutableStateOf(currentRoomCode ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Multiplayer Online") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Buat room baru atau masukkan kode room untuk bermain dengan P2 lewat internet.")
                OutlinedTextField(
                    value = inputCode,
                    onValueChange = { inputCode = it.uppercase() },
                    label = { Text("Kode Room") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!currentRoomCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Room aktif: $currentRoomCode",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(currentRoomCode))
                                copied = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(if (copied) "Tersalin" else "Salin Kode")
                        }
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    Text(statusMessage, style = MaterialTheme.typography.bodySmall)
                }
                if (isConnecting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("Tutup") }
                TextButton(onClick = onCreateRoom, enabled = !isConnecting) { Text("Buat Room") }
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoinRoom(inputCode) },
                enabled = !isConnecting && inputCode.isNotBlank()
            ) {
                Text("Gabung")
            }
        }
    )
}

@Composable
fun StatsDialog(
    stats: PlayerStats,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val p1Rate = String.format(Locale.US, "%.1f%%", stats.player1WinRate)
    val p2Rate = String.format(Locale.US, "%.1f%%", stats.player2WinRate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Statistik Permainan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Total pertandingan: ${stats.totalGames}", fontWeight = FontWeight.SemiBold)
                HorizontalDivider()
                Text("P1 menang: ${stats.player1Wins} ($p1Rate)")
                Text("P2 menang: ${stats.player2Wins} ($p2Rate)")
                Text("Seri: ${stats.draws}")
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) { Text("Reset") }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Tutup") }
        }
    )
}