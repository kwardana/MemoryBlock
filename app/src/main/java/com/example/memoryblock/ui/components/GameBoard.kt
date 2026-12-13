package com.example.memoryblock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
    val columns = state.boardSize.columns.coerceAtLeast(1)
    val rows = state.boardSize.rows.coerceAtLeast(1)
    val spacing = if (rows >= 8 || columns >= 6) 2.dp else 4.dp

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
    ) {
        val widthBasedSize = (maxWidth - spacing * (columns - 1)) / columns
        val heightBasedSize = (maxHeight - spacing * (rows - 1)) / rows

        // Memaksa bentuk bujur sangkar (1:1) agar seluruh baris muat dalam 1 layar
        val squareSize: Dp = minOf(widthBasedSize, heightBasedSize).coerceAtLeast(1.dp)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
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
                                cardSize = squareSize,
                                onClick = { onCardClick(index) }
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
    cardSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRevealed = card.isFaceUp || card.isMatched
    val containerColor = when {
        card.isMatched -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        isRevealed -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        card.isMatched -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val cornerRadius = if (cardSize < 34.dp) 5.dp else 8.dp
    val symbolFontSize = when {
        cardSize < 26.dp -> 10.sp
        cardSize < 34.dp -> 12.sp
        cardSize < 46.dp -> 16.sp
        cardSize < 60.dp -> 20.sp
        else -> 24.sp
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(
            width = if (isSelected) 1.75.dp else 0.75.dp,
            color = borderColor
        ),
        shadowElevation = when {
            card.isMatched -> 0.dp
            isSelected -> 2.dp
            isRevealed -> 1.dp
            else -> 1.5.dp
        },
        modifier = modifier
            .size(cardSize)
            .clickable(
                enabled = !card.isMatched && !card.isFaceUp,
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
        ) {
            if (isRevealed) {
                Text(
                    text = card.symbol,
                    fontSize = symbolFontSize,
                    lineHeight = symbolFontSize,
                    fontWeight = if (card.isMatched) FontWeight.Normal else FontWeight.Medium,
                    color = if (card.isMatched) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Text(
                    text = "?",
                    fontSize = symbolFontSize,
                    lineHeight = symbolFontSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
