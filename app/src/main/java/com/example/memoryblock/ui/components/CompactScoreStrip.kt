package com.example.memoryblock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.memoryblock.ui.theme.Player1Color
import com.example.memoryblock.ui.theme.Player2Color
import java.util.Locale

@Composable
fun CompactScoreStrip(
    isSinglePlayer: Boolean,
    player1Score: Int,
    player2Score: Int,
    isPlayer1Active: Boolean,
    isPlayer2Active: Boolean,
    pairsLeft: Int,
    currentStreak: Int,
    turnSecondsLeft: Int,
    formattedTime: String,
    isGameOver: Boolean,
    modifier: Modifier = Modifier
) {
    val isLowTime = !isGameOver && turnSecondsLeft <= 5
    val turnLabel = String.format(Locale.US, "%02ds", turnSecondsLeft.coerceAtLeast(0))
    val turnText = when {
        isGameOver -> "Selesai • $formattedTime"
        isSinglePlayer -> "Single • $turnLabel • $formattedTime"
        isPlayer1Active -> "P1 • $turnLabel • $formattedTime"
        isPlayer2Active -> "P2 • $turnLabel • $formattedTime"
        else -> "Sisa $pairsLeft • $formattedTime"
    }

    val p1 = player1Score.coerceAtLeast(0)
    val p2 = player2Score.coerceAtLeast(0)
    val totalScore = p1 + p2

    val targetBlueFraction = when {
        totalScore == 0 -> 0.5f
        else -> p1.toFloat() / totalScore.toFloat()
    }.coerceIn(0f, 1f)

    val animatedBlueFraction by animateFloatAsState(
        targetValue = targetBlueFraction,
        label = "scoreBarBlueFraction"
    )
    val animatedRedFraction = (1f - animatedBlueFraction).coerceAtLeast(0f)

    val timerBorderColor by animateColorAsState(
        targetValue = if (isLowTime) Color(0xFFFF9800) else Color(0xFF2E2936),
        label = "timerBarBorderColor"
    )
    val timerTextColor by animateColorAsState(
        targetValue = if (isLowTime) Color(0xFFFFE082) else Color.White,
        label = "timerBarTextColor"
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isSinglePlayer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactPlayerBadge(
                        label = "P1",
                        score = p1,
                        isActive = !isGameOver,
                        color = Player1Color
                    )
                    Text(
                        text = "Sisa $pairsLeft • $formattedTime",
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isPlayer1Active) Color(0xFF1C1F26) else Color.LightGray.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, Color(0xFF1C1F26)),
                        modifier = Modifier.size(8.dp)
                    ) {}

                    CompactPlayerBadge(
                        label = "P1",
                        score = p1,
                        isActive = isPlayer1Active,
                        color = Player1Color,
                        modifier = Modifier.weight(1f)
                    )

                    CompactPlayerBadge(
                        label = "P2",
                        score = p2,
                        isActive = isPlayer2Active,
                        color = Player2Color,
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (isPlayer2Active) Color(0xFFFBC02D) else Color.LightGray.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, Color(0xFF5D4037)),
                        modifier = Modifier.size(8.dp)
                    ) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141118))
                    .border(
                        width = if (isLowTime) 1.5.dp else 1.dp,
                        color = timerBorderColor,
                        shape = CircleShape
                    )
            ) {
                if (isSinglePlayer) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Player1Color)
                    )
                } else if (totalScore == 0) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Player1Color.copy(alpha = 0.55f))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Player2Color.copy(alpha = 0.55f))
                        )
                    }
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (animatedBlueFraction > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .weight(animatedBlueFraction)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Player1Color.copy(alpha = 0.88f),
                                                Player1Color
                                            )
                                        )
                                    )
                            )
                        }
                        if (animatedRedFraction > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .weight(animatedRedFraction)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Player2Color,
                                                Player2Color.copy(alpha = 0.88f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }

                Text(
                    text = turnText,
                    color = timerTextColor,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (isLowTime) FontWeight.ExtraBold else FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 36.dp)
                )

                if (!isGameOver && currentStreak >= 2) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFF9800),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 3.dp)
                    ) {
                        Text(
                            text = "${currentStreak}x",
                            color = Color.White,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPlayerBadge(
    label: String,
    score: Int,
    isActive: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isActive) color else color.copy(alpha = 0.68f),
        border = BorderStroke(
            width = if (isActive) 1.dp else 0.75.dp,
            color = if (isActive) Color.White else color.copy(alpha = 0.4f)
        ),
        shadowElevation = if (isActive) 1.dp else 0.dp,
        modifier = modifier.height(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
            Text(
                text = score.toString().padStart(2, '0'),
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
        }
    }
}