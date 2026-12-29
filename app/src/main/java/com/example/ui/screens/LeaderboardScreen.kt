package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LeaderboardBoard
import com.example.data.LeaderboardEntry
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CrimsonBoss
import com.example.ui.theme.ElevatedPlinth
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OnBrightAccent
import com.example.ui.theme.OutlineGlow
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LeaderboardScreen(
    profile: PlayerProfile,
    ascentState: UiState<List<LeaderboardEntry>>,
    survivalState: UiState<List<LeaderboardEntry>>,
    onAddFriendCode: (String) -> Unit,
    onCopiedFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedBoard by remember { mutableStateOf(LeaderboardBoard.ASCENT) }
    var friendsOnly by remember { mutableStateOf(false) }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var friendCodeInput by remember { mutableStateOf("") }

    val activeState = if (selectedBoard == LeaderboardBoard.ASCENT) ascentState else survivalState

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Leaderboards",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Button(
                    onClick = { showAddFriendDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarGold,
                        contentColor = OnBrightAccent
                    ),
                    modifier = Modifier.testTag("add_friend_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Friend", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Friend Code quick share bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightSurface,
                border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "YOUR FRIEND CODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = profile.friendCode,
                            style = MaterialTheme.typography.titleLarge,
                            color = NeonCyan
                        )
                    }
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Block Ascent Code", profile.friendCode))
                            onCopiedFeedback("Friend code ${profile.friendCode} copied!")
                        },
                        modifier = Modifier.testTag("copy_friend_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy friend code",
                            tint = NeonCyan
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            TabRow(
                selectedTabIndex = selectedBoard.ordinal,
                containerColor = MidnightSurface,
                contentColor = NeonCyan,
                indicator = { positions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(positions[selectedBoard.ordinal]),
                        color = if (selectedBoard == LeaderboardBoard.ASCENT) SolarGold else NeonCyan
                    )
                },
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedBoard == LeaderboardBoard.ASCENT,
                    onClick = { selectedBoard = LeaderboardBoard.ASCENT },
                    text = { Text("Ascent", style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("leaderboard_tab_ascent")
                )
                Tab(
                    selected = selectedBoard == LeaderboardBoard.SURVIVAL,
                    onClick = { selectedBoard = LeaderboardBoard.SURVIVAL },
                    text = { Text("Survival", style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("leaderboard_tab_survival")
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !friendsOnly,
                    onClick = { friendsOnly = false },
                    label = { Text("Global") },
                    leadingIcon = { Icon(Icons.Rounded.Public, null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                        selectedLabelColor = NeonCyan,
                        selectedLeadingIconColor = NeonCyan
                    )
                )
                FilterChip(
                    selected = friendsOnly,
                    onClick = { friendsOnly = true },
                    label = { Text("Friends (${profile.friendCodes.size})") },
                    leadingIcon = { Icon(Icons.Rounded.Group, null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SolarGold.copy(alpha = 0.2f),
                        selectedLabelColor = SolarGold,
                        selectedLeadingIconColor = SolarGold
                    )
                )
            }

            Spacer(Modifier.height(10.dp))

            when (activeState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = activeState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = CrimsonBoss
                        )
                    }
                }
                is UiState.Success -> {
                    val myFriendSet = remember(profile.friendCodes, profile.friendCode) {
                        (profile.friendCodes + profile.friendCode).map { it.uppercase() }.toSet()
                    }
                    val entries = if (friendsOnly) {
                        activeState.data.filter { it.friendCode.uppercase() in myFriendSet }
                    } else {
                        activeState.data
                    }

                    if (entries.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MidnightSurface,
                            border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = SolarGold,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (friendsOnly) "No friend scores yet" else "Be the first on this board!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (friendsOnly) {
                                        "Share your code ${profile.friendCode} or add friends to compete."
                                    } else {
                                        "Play a match to claim the #1 crown."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(entries, key = { _, e -> e.docId.ifBlank { "${e.userId}_${e.board}" } }) { idx, entry ->
                                val rank = idx + 1
                                val isMe = entry.userId == profile.userId
                                LeaderboardRowCard(rank = rank, entry = entry, isMe = isMe)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddFriendDialog) {
        AlertDialog(
            onDismissRequest = { showAddFriendDialog = false },
            containerColor = CardSlate,
            title = { Text("Add Friend Code", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your friend's 6-character code to follow them on the Friends tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = friendCodeInput,
                        onValueChange = { friendCodeInput = it.uppercase().take(12) },
                        singleLine = true,
                        label = { Text("Friend Code") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friend_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddFriendCode(friendCodeInput)
                        friendCodeInput = ""
                        showAddFriendDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = OnBrightAccent),
                    modifier = Modifier.testTag("confirm_add_friend_button")
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFriendDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    entry: LeaderboardEntry,
    isMe: Boolean
) {
    val rankColor = when (rank) {
        1 -> SolarGold
        2 -> Color(0xFFD1D9FF)
        3 -> Color(0xFFE09F63)
        else -> TextMuted
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isMe) ElevatedPlinth else MidnightSurface,
        border = BorderStroke(
            width = if (isMe || rank == 1) 1.5.dp else 1.dp,
            color = when {
                isMe -> NeonCyan
                rank == 1 -> SolarGold
                else -> OutlineGlow.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(34.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = rankColor
                )
            }
            Spacer(Modifier.width(8.dp))
            AvatarBadge(
                displayName = entry.displayName,
                colorHex = entry.avatarColorHex,
                size = 40.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Lv ${entry.highestLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Shield, null, tint = CrimsonBoss, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "${entry.bossesDefeated}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Text(
                text = entry.score.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = if (rank == 1) SolarGold else NeonCyan
            )
        }
    }
}
