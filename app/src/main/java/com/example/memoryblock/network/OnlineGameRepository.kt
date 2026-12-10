package com.example.memoryblock.network

import com.example.memoryblock.model.BoardSize
import com.example.memoryblock.model.MemoryCard
import kotlinx.coroutines.flow.Flow

data class OnlineRoomState(
    val roomCode: String = "",
    val boardSize: BoardSize = BoardSize.S4X6,
    val cards: List<MemoryCard> = emptyList(),
    val currentPlayer: Int = 0,
    val scores: List<Int> = listOf(0, 0),
    val firstSelected: Int? = null,
    val isInputLocked: Boolean = false,
    val isGameOver: Boolean = false,
    val playerCount: Int = 1
)

interface OnlineGameRepository {
    suspend fun createRoom(boardSize: BoardSize, initialCards: List<MemoryCard>): Result<String>
    suspend fun joinRoom(roomCode: String): Result<OnlineRoomState>
    fun observeRoom(roomCode: String): Flow<OnlineRoomState>
    suspend fun pushState(state: OnlineRoomState)
    suspend fun leaveRoom(roomCode: String)
}