package com.example.memoryblock.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memoryblock.model.MemoryCard

@Composable
fun MemoryCardView(card: MemoryCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val faceUp = card.isFaceUp || card.isMatched
    val rotation by animateFloatAsState(if (faceUp) 180f else 0f, tween(350), label = "flip")
    val camera = 12f * LocalDensity.current.density
    val shape = RoundedCornerShape(10.dp)

    BoxWithConstraints(
        modifier = modifier
            .graphicsLayer { rotationY = rotation; cameraDistance = camera }
            .clip(shape)
            .clickable(enabled = !faceUp, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val cellSize = minOf(maxWidth, maxHeight)
        val hiddenFontSize = (cellSize.value * 0.45f).coerceIn(14f, 28f).sp
        val symbolFontSize = (cellSize.value * 0.54f).coerceIn(16f, 34f).sp

        if (rotation <= 90f) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "?",
                    fontSize = hiddenFontSize,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        } else {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .background(if (card.isMatched) Color(0xFFC8E6C9) else Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(card.symbol, fontSize = symbolFontSize)
            }
        }
    }
}