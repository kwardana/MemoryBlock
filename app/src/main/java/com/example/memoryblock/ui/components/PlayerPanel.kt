package com.example.memoryblock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PlayerPanel(
    name: String,
    score: Int,
    isActive: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(if (isActive) color.copy(alpha = 0.15f) else Color.White, label = "bg")
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(if (isActive) 3.dp else 1.dp, if (isActive) color else Color.LightGray)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, fontWeight = FontWeight.Bold, color = color)
            Text("$score", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Text("pasangan", fontSize = 12.sp, color = Color.Gray)
            if (isActive) {
                Spacer(Modifier.height(6.dp))
                Surface(shape = RoundedCornerShape(50), color = color) {
                    Text("GILIRAN", Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
