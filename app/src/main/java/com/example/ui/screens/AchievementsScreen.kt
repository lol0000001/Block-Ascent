package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.AchievementDef
import com.example.data.AchievementRarity
import com.example.data.AchievementsCatalog
import com.example.data.PlayerProfile
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OutlineGlow
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AchievementsScreen(
    profile: PlayerProfile,
    modifier: Modifier = Modifier
) {
    var selectedRarity by remember { mutableStateOf<AchievementRarity?>(null) }
    val unlockedIds = remember(profile.achievementIds) { profile.achievementIds.toSet() }
    val unlockedCount = AchievementsCatalog.all.count { it.id in unlockedIds || it.progressOf(profile) >= it.target }
    val totalCount = AchievementsCatalog.all.size

    val filtered = remember(selectedRarity) {
        if (selectedRarity == null) AchievementsCatalog.all
        else AchievementsCatalog.all.filter { it.rarity == selectedRarity }
    }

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
            Text(
                text = "Achievements",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidnightSurface,
                border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = SolarGold, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$unlockedCount / $totalCount Unlocked",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "${(unlockedCount * 100 / totalCount)}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = SolarGold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { unlockedCount.toFloat() / totalCount.toFloat() },
                        color = SolarGold,
                        trackColor = Color.Black.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedRarity == null,
                        onClick = { selectedRarity = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                            selectedLabelColor = NeonCyan
                        )
                    )
                }
                items(AchievementRarity.entries) { rarity ->
                    val tint = rarityColor(rarity)
                    FilterChip(
                        selected = selectedRarity == rarity,
                        onClick = { selectedRarity = rarity },
                        label = { Text(rarity.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tint.copy(alpha = 0.22f),
                            selectedLabelColor = tint
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { def ->
                    val progress = def.progressOf(profile).coerceAtMost(def.target)
                    val isUnlocked = def.id in unlockedIds || progress >= def.target
                    AchievementCard(def = def, progress = progress, unlocked = isUnlocked)
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(
    def: AchievementDef,
    progress: Long,
    unlocked: Boolean
) {
    val tint = rarityColor(def.rarity)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightSurface,
        border = BorderStroke(
            width = if (unlocked) 1.5.dp else 1.dp,
            color = if (unlocked) tint else OutlineGlow.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (unlocked) tint.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForKey(def.iconKey),
                    contentDescription = null,
                    tint = if (unlocked) tint else TextMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = def.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (unlocked) TextPrimary else TextSecondary
                    )
                    Text(
                        text = def.rarity.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
                    )
                }
                Text(
                    text = def.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { (progress.toFloat() / def.target.toFloat()).coerceIn(0f, 1f) },
                        color = if (unlocked) EmeraldMint else tint,
                        trackColor = Color.Black.copy(alpha = 0.35f),
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                    if (unlocked) {
                        Icon(Icons.Rounded.CheckCircle, "Unlocked", tint = EmeraldMint, modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            text = "$progress/${def.target}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

private fun rarityColor(rarity: AchievementRarity): Color = when (rarity) {
    AchievementRarity.BRONZE -> Color(0xFFE09F63)
    AchievementRarity.SILVER -> Color(0xFFD1D9FF)
    AchievementRarity.GOLD -> SolarGold
    AchievementRarity.PRISM -> RoyalViolet
}

private fun iconForKey(key: String): ImageVector = when (key) {
    "star" -> Icons.Rounded.Star
    "bolt" -> Icons.Rounded.Bolt
    "shield" -> Icons.Rounded.Shield
    "crown" -> Icons.Rounded.WorkspacePremium
    "rocket" -> Icons.Rounded.RocketLaunch
    "timer" -> Icons.Rounded.Timer
    "flame" -> Icons.Rounded.LocalFireDepartment
    "grid" -> Icons.Rounded.GridView
    "diamond" -> Icons.Rounded.Diamond
    "layers" -> Icons.Rounded.Layers
    else -> Icons.Rounded.EmojiEvents
}
