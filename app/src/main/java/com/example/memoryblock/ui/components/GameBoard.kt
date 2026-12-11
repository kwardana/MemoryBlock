package com.example.memoryblock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memoryblock.model.GameUiState
import com.example.memoryblock.model.MemoryCard

@Composable
fun GameBoard(
    state: GameUiState,
    onCardClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val columns = state.boardSize.columns
    val rows = state.boardSize.rows
    val spacing = 6.dp

    BoxWithConstraints(modifier = modifier) {
        val cardWidth = (maxWidth - spacing * (columns - 1)) / columns
        val cardHeight = (maxHeight - spacing * (rows - 1)) / rows

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            for (row in 0 until rows) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    for (col in 0 until columns) {
                        val index = row * columns + col
                        val card = state.cards.getOrNull(index)
                        if (card != null) {
                            MemoryCardItem(
                                card = card,
                                isSelected = state.firstSelected == index,
                                onClick = { onCardClick(index) },
                                modifier = Modifier
                                    .width(cardWidth)
                                    .height(cardHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryCardItem(
    card: MemoryCard,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRevealed = card.isFaceUp || card.isMatched
    val containerColor = when {
        card.isMatched -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        isRevealed -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        card.isMatched -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = borderColor
        ),
        shadowElevation = if (isRevealed) 1.dp else 2.dp,
        modifier = modifier.clickable(
            enabled = !card.isMatched && !card.isFaceUp,
            onClick = onClick
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            if (isRevealed) {
                Text(
                    text = card.symbol,
                    fontSize = 24.sp,
                    maxLines = 1
                )
            } else {
                Text(
                    text = "?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}