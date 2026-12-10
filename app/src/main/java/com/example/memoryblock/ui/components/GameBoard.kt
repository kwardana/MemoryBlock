package com.example.memoryblock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.memoryblock.model.GameUiState

@Composable
fun GameBoard(
    state: GameUiState,
    onCardClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stretchToFillBoard: Boolean = false
) {
    val cols = state.boardSize.columns
    val rows = state.boardSize.rows
    val gap = when {
        cols >= 6 -> 3.dp
        cols >= 5 -> 4.dp
        else -> 6.dp
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val availableWidth = (maxWidth - gap * (cols - 1)).coerceAtLeast(0.dp)
        val availableHeight = (maxHeight - gap * (rows - 1)).coerceAtLeast(0.dp)

        val cellWidth: Dp
        val cellHeight: Dp

        if (stretchToFillBoard) {
            cellWidth = availableWidth / cols
            cellHeight = availableHeight / rows
        } else {
            val squareSize: Dp = minOf(availableWidth / cols, availableHeight / rows)
            cellWidth = squareSize
            cellHeight = squareSize
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            repeat(rows) { r ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(cols) { c ->
                        val index = r * cols + c
                        val card = state.cards.getOrNull(index)
                        if (card != null) {
                            MemoryCardView(
                                card = card,
                                onClick = { onCardClick(index) },
                                modifier = Modifier
                                    .width(cellWidth)
                                    .height(cellHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}