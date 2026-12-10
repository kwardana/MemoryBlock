package com.example.memoryblock.network

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.memoryblock.model.LeaderboardEntry
import com.example.memoryblock.model.LeaderboardUiModel
import com.example.memoryblock.model.PlayerStats
import com.example.memoryblock.model.buildLeaderboard
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume

private val Context.deviceIdentityDataStore by preferencesDataStore(name = "memoryblock_device_id")

class LeaderboardRepository(
    private val context: Context,
    database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val leaderboardRef = database.getReference("leaderboard")
    private val deviceIdKey = stringPreferencesKey("device_uuid")

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.deviceIdentityDataStore.data.first()
        val existing = prefs[deviceIdKey]
        if (!existing.isNullOrBlank()) return existing

        val newId = UUID.randomUUID().toString()
        context.deviceIdentityDataStore.edit { it[deviceIdKey] = newId }
        return newId
    }

    suspend fun recordOnlineMatchResult(
        localPlayerIndex: Int,
        winnerIndex: Int?,
        playerLabel: String = "Pemain HP Ini"
    ) {
        val deviceId = getOrCreateDeviceId()
        val userRef = leaderboardRef.child(deviceId)

        val currentSnap = suspendCancellableCoroutine<DataSnapshot?> { cont ->
            userRef.get()
                .addOnSuccessListener { snap -> if (cont.isActive) cont.resume(snap) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }

        val oldPlayed = currentSnap?.child("played")?.getValue(Int::class.java) ?: 0
        val oldWins = currentSnap?.child("wins")?.getValue(Int::class.java) ?: 0
        val oldDraws = currentSnap?.child("draws")?.getValue(Int::class.java) ?: 0

        val isWin = winnerIndex != null && winnerIndex == localPlayerIndex
        val isDraw = winnerIndex == null

        val payload = mapOf(
            "id" to deviceId,
            "name" to playerLabel,
            "played" to oldPlayed + 1,
            "wins" to oldWins + if (isWin) 1 else 0,
            "draws" to oldDraws + if (isDraw) 1 else 0
        )

        suspendCancellableCoroutine<Unit> { cont ->
            userRef.setValue(payload)
                .addOnCompleteListener { if (cont.isActive) cont.resume(Unit) }
        }
    }

    fun observeLeaderboard(fallbackStats: PlayerStats): Flow<LeaderboardUiModel> = callbackFlow {
        val deviceId = getOrCreateDeviceId()

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val entries = mutableListOf<LeaderboardEntry>()
                for (child in snapshot.children) {
                    val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
                    if (id.isBlank()) continue
                    val name = child.child("name").getValue(String::class.java) ?: "Pemain"
                    val played = child.child("played").getValue(Int::class.java) ?: 0
                    val wins = child.child("wins").getValue(Int::class.java) ?: 0
                    val draws = child.child("draws").getValue(Int::class.java) ?: 0

                    entries += LeaderboardEntry(
                        id = id,
                        name = name,
                        played = played,
                        wins = wins,
                        draws = draws,
                        isCurrentDevice = id == deviceId
                    )
                }

                if (entries.isEmpty()) {
                    entries += LeaderboardEntry(
                        id = deviceId,
                        name = "HP Ini",
                        played = fallbackStats.totalGames,
                        wins = fallbackStats.player1Wins,
                        draws = fallbackStats.draws,
                        isCurrentDevice = true
                    )
                }

                trySend(buildLeaderboard(entries = entries, limit = 10))
            }

            override fun onCancelled(error: DatabaseError) {
                val fallbackEntries = listOf(
                    LeaderboardEntry(
                        id = deviceId,
                        name = "HP Ini",
                        played = fallbackStats.totalGames,
                        wins = fallbackStats.player1Wins,
                        draws = fallbackStats.draws,
                        isCurrentDevice = true
                    )
                )
                trySend(buildLeaderboard(entries = fallbackEntries, limit = 10))
            }
        }

        leaderboardRef.addValueEventListener(listener)
        awaitClose { leaderboardRef.removeEventListener(listener) }
    }
}