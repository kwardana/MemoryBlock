package com.example.memoryblock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Player1Color = Color(0xFF1E88E5)
val Player2Color = Color(0xFFE53935)

private val Colors = lightColorScheme(
    primary = Color(0xFF5E35B1),
    secondary = Color(0xFF00897B),
    background = Color(0xFFF5F3FA),
    surface = Color.White
)

@Composable
fun MemoryBlockTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, content = content)
