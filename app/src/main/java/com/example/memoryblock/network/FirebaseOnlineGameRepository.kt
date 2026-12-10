package com.example.memoryblock.network

import com.example.memoryblock.model.BoardSize
import com.example.memoryblock.model.MemoryCard
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.random.Random

class FirebaseOnlineGameRepository(
    database: FirebaseDatabase = FirebaseDatabase.getInstance()
) : OnlineGameRepository {

    private val roomsRef = database.getReference("rooms")

    override suspend fun createRoom(
        boardSize: BoardSize,
        initialCards: List<MemoryCard>
    ): Result<String> {
        val code = generateRoomCode()
        val roomState = OnlineRoomState(
            roomCode = code,
            boardSize = boardSize,
            cards = initialCards,
            currentPlayer = 0,
            scores = listOf(0, 0),
            firstSelected = null,
            isInputLocked = false,
            isGameOver = false,
            playerCount = 1
        )
        return setRoomValue(code, roomState.toFirebaseMap()).map { code }
    }

    override suspend fun joinRoom(roomCode: String): Result<OnlineRoomState> {
        val cleanCode = roomCode.trim().uppercase()
        val snapshot = getRoomSnapshot(cleanCode).getOrElse { return Result.failure(it) }

        if (!snapshot.exists()) {
            return Result.failure(IllegalStateException("Room $cleanCode tidak ditemukan."))
        }

        val currentState = snapshot.toOnlineRoomState(cleanCode)
        if (currentState.playerCount >= 2) {
            return Result.failure(IllegalStateException("Room $cleanCode sudah penuh (2/2 pemain)."))
        }

        val updatedState = currentState.copy(playerCount = 2)
        return setRoomValue(cleanCode, updatedState.toFirebaseMap()).map { updatedState }
    }

    override fun observeRoom(roomCode: String): Flow<OnlineRoomState> = callbackFlow {
        val cleanCode = roomCode.trim().uppercase()
        val roomRef = roomsRef.child(cleanCode)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    trySend(snapshot.toOnlineRoomState(cleanCode))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        roomRef.addValueEventListener(listener)
        awaitClose { roomRef.removeEventListener(listener) }
    }

    override suspend fun pushState(state: OnlineRoomState) {
        if (state.roomCode.isBlank()) return
        setRoomValue(state.roomCode.trim().uppercase(), state.toFirebaseMap())
    }

    override suspend fun leaveRoom(roomCode: String) {
        if (roomCode.isBlank()) return
        val cleanCode = roomCode.trim().uppercase()
        suspendCancellableCoroutine { cont ->
            roomsRef.child(cleanCode).removeValue { _, _ ->
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private suspend fun getRoomSnapshot(code: String): Result<DataSnapshot> =
        suspendCancellableCoroutine { cont ->
            roomsRef.child(code).get()
                .addOnSuccessListener { snap ->
                    if (cont.isActive) cont.resume(Result.success(snap))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }

    private suspend fun setRoomValue(code: String, payload: Map<String, Any?>): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            roomsRef.child(code).setValue(payload)
                .addOnSuccessListener {
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }

    private fun generateRoomCode(length: Int = 6): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(length) {
            repeat(length) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    private fun OnlineRoomState.toFirebaseMap(): Map<String, Any?> = mapOf(
        "roomCode" to roomCode,
        "boardSize" to boardSize.name,
        "currentPlayer" to currentPlayer,
        "scores" to scores,
        "firstSelected" to firstSelected,
        "isInputLocked" to isInputLocked,
        "isGameOver" to isGameOver,
        "playerCount" to playerCount,
        "cards" to cards.map { card ->
            mapOf(
                "id" to card.id,
                "symbol" to card.symbol,
                "isFaceUp" to card.isFaceUp,
                "isMatched" to card.isMatched
            )
        }
    )

    private fun DataSnapshot.toOnlineRoomState(fallbackCode: String): OnlineRoomState {
        val sizeName = child("boardSize").getValue(String::class.java)
        val parsedSize = BoardSize.entries.firstOrNull { it.name == sizeName } ?: BoardSize.S4X6

        val currentPlayerVal = child("currentPlayer").getValue(Int::class.java) ?: 0
        val p0Score = child("scores").child("0").getValue(Int::class.java) ?: 0
        val p1Score = child("scores").child("1").getValue(Int::class.java) ?: 0
        val firstSel = child("firstSelected").getValue(Int::class.java)
        val locked = child("isInputLocked").getValue(Boolean::class.java) ?: false
        val gameOver = child("isGameOver").getValue(Boolean::class.java) ?: false
        val pCount = child("playerCount").getValue(Int::class.java) ?: 1

        val parsedCards = child("cards").children.mapIndexedNotNull { idx, cardSnap ->
            val symbol = cardSnap.child("symbol").getValue(String::class.java) ?: return@mapIndexedNotNull null
            val id = cardSnap.child("id").getValue(Int::class.java) ?: idx
            val faceUp = cardSnap.child("isFaceUp").getValue(Boolean::class.java) ?: false
            val matched = cardSnap.child("isMatched").getValue(Boolean::class.java) ?: false
            MemoryCard(
                id = id,
                symbol = symbol,
                isFaceUp = faceUp,
                isMatched = matched
            )
        }

        return OnlineRoomState(
            roomCode = child("roomCode").getValue(String::class.java) ?: fallbackCode,
            boardSize = parsedSize,
            cards = parsedCards,
            currentPlayer = currentPlayerVal,
            scores = listOf(p0Score, p1Score),
            firstSelected = firstSel,
            isInputLocked = locked,
            isGameOver = gameOver,
            playerCount = pCount
        )
    }
}