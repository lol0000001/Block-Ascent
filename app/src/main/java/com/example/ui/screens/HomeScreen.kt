package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameMode
import com.example.data.LevelRecord
import com.example.data.PlayerProfile
import com.example.game.LevelGenerator
import com.example.ui.components.AvatarBadge
import com.example.ui.components.GameBannerImage
import com.example.ui.components.StarRow
import com.example.ui.components.StatChip
import com.example.ui.theme.AbyssIndigo
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CrimsonBoss
import com.example.ui.theme.ElevatedPlinth
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OnBrightAccent
import com.example.ui.theme.OutlineGlow
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    profile: PlayerProfile,
    levelRecords: Map<Int, LevelRecord>,
    onStartLevel: (level: Int, forceMode: GameMode?) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentLevel = profile.highestLevel.toInt().coerceAtLeast(1)
    val nextBossLevel = ((currentLevel - 1) / 10 + 1) * 10
    val levelsToDisplay = remember(currentLevel) {
        val maxShow = maxOf(60, ((currentLevel / 10) + 2) * 10)
        (1..maxShow).toList()
    }
    val nextBossDelta = (nextBossLevel - currentLevel).coerceAtLeast(0)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top player strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenProfile)
                            .padding(end = 8.dp)
                    ) {
                        AvatarBadge(
                            displayName = profile.displayName,
                            colorHex = profile.avatarColorHex,
                            size = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Level $currentLevel Ascender",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonCyan
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatChip(
                            icon = Icons.Rounded.Star,
                            label = profile.totalStars.toString(),
                            tint = SolarGold
                        )
                        StatChip(
                            icon = Icons.Rounded.Shield,
                            label = profile.bossesDefeated.toString(),
                            tint = CrimsonBoss
                        )
                    }
                }
            }

            // Full-bleed glossy hero card with main Play CTA
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MidnightSurface,
                    border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                    ) {
                        GameBannerImage(
                            resId = R.drawable.img_hero_banner_1798558757660,
                            contentDescription = stringResource(R.string.hero_banner_cd)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            AbyssIndigo.copy(alpha = 0.25f),
                                            AbyssIndigo.copy(alpha = 0.88f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Text(
                                text = "BLOCK ASCENT",
                                style = MaterialTheme.typography.headlineLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (LevelGenerator.modeForLevel(currentLevel) == GameMode.BOSS) {
                                    "BOSS STAGE READY · Defeat the guardian!"
                                } else if (LevelGenerator.modeForLevel(currentLevel) == GameMode.SURVIVAL) {
                                    "TIMED SURVIVAL MILESTONE · Race the clock!"
                                } else {
                                    "$nextBossDelta levels to next Boss Stage (Lv $nextBossLevel)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (LevelGenerator.modeForLevel(currentLevel) == GameMode.BOSS) SolarGold else TextSecondary
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { onStartLevel(currentLevel, null) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = OnBrightAccent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("play_current_level_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "PLAY LEVEL $currentLevel",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }

            // Special Mode Featured Cards: Boss Arena & Timed Survival Blitz
            item {
                Text(
                    text = "Special Challenges",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModeFeatureCard(
                        title = "Boss Stage",
                        subtitle = "Lv $nextBossLevel · Guardian",
                        badge = "EVERY 10",
                        bannerRes = R.drawable.img_boss_citadel_1798558743259,
                        contentDescription = stringResource(R.string.boss_banner_cd),
                        accent = CrimsonBoss,
                        icon = Icons.Rounded.Whatshot,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("boss_challenge_card"),
                        onClick = { onStartLevel(nextBossLevel, GameMode.BOSS) }
                    )
                    ModeFeatureCard(
                        title = "Time Survival",
                        subtitle = "Best: ${profile.bestSurvivalScore}",
                        badge = "EVERY 50",
                        bannerRes = R.drawable.img_survival_storm_1798558742469,
                        contentDescription = stringResource(R.string.survival_banner_cd),
                        accent = NeonCyan,
                        icon = Icons.Rounded.Timer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("survival_challenge_card"),
                        onClick = { onStartLevel(50, GameMode.SURVIVAL) }
                    )
                }
            }

            // Milestone Quick Strip
            item {
                Text(
                    text = "Boss & Survival Milestones",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val milestones = listOf(10, 20, 30, 40, 50, 60, 100)
                    items(milestones) { lvl ->
                        val isSurvival = lvl % 50 == 0
                        val cleared = levelRecords[lvl] != null
                        val unlocked = lvl <= currentLevel || lvl == 10 || lvl == 50
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSurvival) Color(0xFF0E334D) else Color(0xFF3E1834),
                            border = BorderStroke(
                                1.5.dp,
                                when {
                                    cleared -> EmeraldMint
                                    isSurvival -> NeonCyan
                                    else -> CrimsonBoss
                                }.copy(alpha = if (unlocked) 0.9f else 0.35f)
                            ),
                            modifier = Modifier
                                .width(116.dp)
                                .clickable { onStartLevel(lvl, if (isSurvival) GameMode.SURVIVAL else GameMode.BOSS) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (isSurvival) Icons.Rounded.Timer else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (isSurvival) NeonCyan else SolarGold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Lv $lvl",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (isSurvival) "SURVIVAL" else "BOSS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSurvival) NeonCyan else CrimsonBoss
                                )
                            }
                        }
                    }
                }
            }

            // Ascending Level Grid Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ascent Tower",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${profile.totalScore} pts",
                        style = MaterialTheme.typography.labelMedium,
                        color = SolarGold
                    )
                }
            }

            // Rows of 5 level nodes each (clean, spacious, thumb-friendly >= 56dp targets!)
            val rows = levelsToDisplay.chunked(5)
            items(rows) { rowLevels ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowLevels.forEach { lvl ->
                        val record = levelRecords[lvl]
                        val isCurrent = lvl == currentLevel
                        val isUnlocked = lvl <= currentLevel
                        val mode = LevelGenerator.modeForLevel(lvl)
                        LevelNodeCard(
                            level = lvl,
                            mode = mode,
                            stars = record?.stars?.toInt() ?: 0,
                            isCurrent = isCurrent,
                            isUnlocked = isUnlocked,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (isUnlocked || mode != GameMode.STANDARD) {
                                    onStartLevel(lvl, null)
                                }
                            }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ModeFeatureCard(
    title: String,
    subtitle: String,
    badge: String,
    bannerRes: Int,
    contentDescription: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSlate,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier
            .aspectRatio(1.12f)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GameBannerImage(resId = bannerRes, contentDescription = contentDescription)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                AbyssIndigo.copy(alpha = 0.25f),
                                AbyssIndigo.copy(alpha = 0.90f)
                            )
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = OnBrightAccent,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LevelNodeCard(
    level: Int,
    mode: GameMode,
    stars: Int,
    isCurrent: Boolean,
    isUnlocked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        mode == GameMode.SURVIVAL -> Color(0xFF0E3E5C)
        mode == GameMode.BOSS -> Color(0xFF471B37)
        isCurrent -> ElevatedPlinth
        isUnlocked -> MidnightSurface
        else -> AbyssIndigo.copy(alpha = 0.7f)
    }
    val borderColor = when {
        isCurrent -> NeonCyan
        mode == GameMode.SURVIVAL -> NeonCyan.copy(alpha = 0.75f)
        mode == GameMode.BOSS -> SolarGold.copy(alpha = 0.8f)
        isUnlocked && stars > 0 -> EmeraldMint.copy(alpha = 0.65f)
        else -> OutlineGlow.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(
                width = if (isCurrent || mode != GameMode.STANDARD) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag("level_node_$level"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!isUnlocked && mode == GameMode.STANDARD) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Level $level locked",
                    tint = TextMuted.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (mode == GameMode.BOSS) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Boss level",
                            tint = SolarGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                    } else if (mode == GameMode.SURVIVAL) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Survival level",
                            tint = NeonCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    Text(
                        text = level.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrent) NeonCyan else TextPrimary
                    )
                }
            }
            if (stars > 0) {
                StarRow(stars = stars, starSize = 11.dp)
            } else if (mode == GameMode.BOSS) {
                Text(
                    text = "BOSS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold
                )
            } else if (mode == GameMode.SURVIVAL) {
                Text(
                    text = "TIME",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
        }
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(NeonCyan)
            )
        }
    }
}
