package com.example.memoryblock.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.memoryblock.model.PlayerStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.statsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "memory_block_stats"
)

class StatsRepository(private val context: Context) {

    private object Keys {
        val TOTAL_GAMES = intPreferencesKey("total_games")
        val P1_WINS = intPreferencesKey("p1_wins")
        val P2_WINS = intPreferencesKey("p2_wins")
        val DRAWS = intPreferencesKey("draws")
    }

    val statsFlow: Flow<PlayerStats> = context.statsDataStore.data.map { prefs ->
        PlayerStats(
            totalGames = prefs[Keys.TOTAL_GAMES] ?: 0,
            player1Wins = prefs[Keys.P1_WINS] ?: 0,
            player2Wins = prefs[Keys.P2_WINS] ?: 0,
            draws = prefs[Keys.DRAWS] ?: 0
        )
    }

    suspend fun recordMatchResult(winner: Int?) {
        context.statsDataStore.edit { prefs ->
            val currentTotal = prefs[Keys.TOTAL_GAMES] ?: 0
            val currentP1Wins = prefs[Keys.P1_WINS] ?: 0
            val currentP2Wins = prefs[Keys.P2_WINS] ?: 0
            val currentDraws = prefs[Keys.DRAWS] ?: 0

            prefs[Keys.TOTAL_GAMES] = currentTotal + 1
            when (winner) {
                0 -> prefs[Keys.P1_WINS] = currentP1Wins + 1
                1 -> prefs[Keys.P2_WINS] = currentP2Wins + 1
                else -> prefs[Keys.DRAWS] = currentDraws + 1
            }
        }
    }

    suspend fun resetStats() {
        context.statsDataStore.edit { prefs ->
            prefs[Keys.TOTAL_GAMES] = 0
            prefs[Keys.P1_WINS] = 0
            prefs[Keys.P2_WINS] = 0
            prefs[Keys.DRAWS] = 0
        }
    }
}