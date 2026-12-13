package com.example.memoryblock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ActiveToolbarMenu {
    NONE,
    SINGLE_DEVICE,
    MULTIPLAYER_COMPETITION
}

enum class HierarchySubAction {
    SINGLE_PLAYER,
    DUAL_PLAYER,
    DUAL_PLAYER_ONLINE,
    COMPETITION,
    TEAM_BATTLE
}

val MATRIX_OPTIONS: List<Pair<Int, Int>> = listOf(
    6 to 6,
    6 to 7,
    6 to 8
)

@Composable
fun CompactTopBar(
    activeMenu: ActiveToolbarMenu,
    isSingleDeviceActive: Boolean,
    isMultiplayerCompetitionActive: Boolean,
    roomCode: String?,
    onToggleSingleDevice: () -> Unit,
    onToggleMultiplayerCompetition: () -> Unit,
    onDismissMenu: () -> Unit,
    onSelectHierarchyOption: (action: HierarchySubAction, cols: Int, rows: Int) -> Unit,
    onOpenOutstanding: () -> Unit,
    onOpenOnlineRoom: () -> Unit,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onOpenStats: () -> Unit,
    canReset: Boolean = true,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "MemoryBlock",
            fontSize = 14.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                ToolbarIconTile(
                    selected = activeMenu == ActiveToolbarMenu.SINGLE_DEVICE,
                    highlighted = isSingleDeviceActive,
                    contentDescription = "Single Device",
                    onClick = onToggleSingleDevice,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (activeMenu == ActiveToolbarMenu.SINGLE_DEVICE) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = onDismissMenu,
                        modifier = Modifier.widthIn(min = 240.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Smartphone,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "SINGLE DEVICE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            GridChoiceGroup(
                                title = "single player",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.SINGLE_PLAYER, c, r)
                                }
                            )

                            GridChoiceGroup(
                                title = "dual player",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.DUAL_PLAYER, c, r)
                                }
                            )
                        }
                    }
                }
            }

            Box {
                ToolbarIconTile(
                    selected = activeMenu == ActiveToolbarMenu.MULTIPLAYER_COMPETITION,
                    highlighted = isMultiplayerCompetitionActive,
                    showStatusDot = !roomCode.isNullOrBlank(),
                    contentDescription = "Multiplayer & Kompetisi",
                    onClick = onToggleMultiplayerCompetition,
                    modifier = Modifier
                        .width(42.dp)
                        .height(30.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                if (activeMenu == ActiveToolbarMenu.MULTIPLAYER_COMPETITION) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = onDismissMenu,
                        modifier = Modifier.widthIn(min = 255.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Groups,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "MULTIPLAYER & COMPETITION",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            GridChoiceGroup(
                                title = "dual player online",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.DUAL_PLAYER_ONLINE, c, r)
                                }
                            )

                            GridChoiceGroup(
                                title = "Competition",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.COMPETITION, c, r)
                                }
                            )

                            GridChoiceGroup(
                                title = "Team Battle",
                                sizes = MATRIX_OPTIONS,
                                onPick = { c, r ->
                                    onSelectHierarchyOption(HierarchySubAction.TEAM_BATTLE, c, r)
                                }
                            )

                            HorizontalDivider()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenOutstanding)
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Leaderboard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Outstanding Position (5v5)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (roomCode != null) {
                                TextButton(
                                    onClick = onOpenOnlineRoom,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text(
                                        text = "Atur Room ($roomCode)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ToolbarIconTile(
                selected = false,
                highlighted = false,
                contentDescription = if (isMuted) "Nyalakan suara" else "Bisukan suara",
                onClick = onToggleMute,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }

            ToolbarIconTile(
                selected = false,
                highlighted = false,
                contentDescription = "Statistik",
                onClick = onOpenStats,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }

            ToolbarIconTile(
                selected = false,
                highlighted = false,
                enabled = canReset,
                contentDescription = if (canReset) "Restart" else "Restart tidak tersedia",
                onClick = onRestart,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = if (canReset) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolbarIconTile(
    selected: Boolean,
    highlighted: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showStatusDot: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.secondaryContainer
        highlighted -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        selected || highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Box(modifier = modifier) {
        Surface(
            shape = shape,
            color = bgColor,
            border = BorderStroke(if (selected || highlighted) 1.25.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .clickable(enabled = enabled, onClick = onClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                content()
            }
        }

        if (showStatusDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2E7D32))
            )
        }
    }
}

@Composable
private fun GridChoiceGroup(
    title: String,
    sizes: List<Pair<Int, Int>>,
    onPick: (cols: Int, rows: Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            sizes.forEach { (cols, rows) ->
                OutlinedButton(
                    onClick = { onPick(cols, rows) },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                ) {
                    Text(
                        text = "$cols x $rows",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}