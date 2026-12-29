package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GameMode {
    STANDARD,
    BOSS,
    SURVIVAL;

    companion object {
        fun fromRaw(raw: String?): GameMode =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class LeaderboardBoard {
    ASCENT,
    SURVIVAL;

    companion object {
        fun fromRaw(raw: String?): LeaderboardBoard =
            entries.firstOrNull { it.name == raw } ?: ASCENT
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String = "Ascender",
    val friendCode: String = "ASCENT",
    val avatarColorHex: String = "#1CD8FF",
    val highestLevel: Long = 1L,
    val totalScore: Long = 0L,
    val bestSurvivalScore: Long = 0L,
    val bestCombo: Long = 0L,
    val bossesDefeated: Long = 0L,
    val blocksCleared: Long = 0L,
    val linesCleared: Long = 0L,
    val totalStars: Long = 0L,
    val achievementIds: List<String> = emptyList(),
    val friendCodes: List<String> = emptyList(),
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LevelRecord(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val level: Long = 1L,
    val stars: Long = 0L,
    val bestScore: Long = 0L,
    val clearedCount: Long = 0L,
    val mode: String = GameMode.STANDARD.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String = "Ascender",
    val friendCode: String = "ASCENT",
    val avatarColorHex: String = "#1CD8FF",
    val board: String = LeaderboardBoard.ASCENT.name,
    val score: Long = 0L,
    val highestLevel: Long = 1L,
    val bossesDefeated: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AchievementRarity(val label: String) {
    BRONZE("Bronze"),
    SILVER("Silver"),
    GOLD("Gold"),
    PRISM("Prism")
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val rarity: AchievementRarity,
    val target: Long,
    val progressOf: (PlayerProfile) -> Long,
    val iconKey: String
)

object AchievementsCatalog {
    val all: List<AchievementDef> = listOf(
        AchievementDef(
            id = "first_ascent",
            title = "First Ascent",
            description = "Clear Level 1 and start your climb.",
            rarity = AchievementRarity.BRONZE,
            target = 2L,
            progressOf = { it.highestLevel },
            iconKey = "star"
        ),
        AchievementDef(
            id = "level_10_climber",
            title = "Gate Breaker",
            description = "Reach Level 10 and face your first boss.",
            rarity = AchievementRarity.BRONZE,
            target = 10L,
            progressOf = { it.highestLevel },
            iconKey = "bolt"
        ),
        AchievementDef(
            id = "boss_slayer",
            title = "Boss Slayer",
            description = "Defeat your first Boss guardian.",
            rarity = AchievementRarity.SILVER,
            target = 1L,
            progressOf = { it.bossesDefeated },
            iconKey = "shield"
        ),
        AchievementDef(
            id = "titan_breaker",
            title = "Titan Breaker",
            description = "Defeat 5 unique Boss stages.",
            rarity = AchievementRarity.GOLD,
            target = 5L,
            progressOf = { it.bossesDefeated },
            iconKey = "crown"
        ),
        AchievementDef(
            id = "level_25",
            title = "Sky Climber",
            description = "Ascend past Level 25.",
            rarity = AchievementRarity.SILVER,
            target = 26L,
            progressOf = { it.highestLevel },
            iconKey = "rocket"
        ),
        AchievementDef(
            id = "survival_unlocked",
            title = "Time Runner",
            description = "Reach Level 50 Timed Survival milestone.",
            rarity = AchievementRarity.PRISM,
            target = 50L,
            progressOf = { it.highestLevel },
            iconKey = "timer"
        ),
        AchievementDef(
            id = "combo_spark",
            title = "Combo Spark",
            description = "Hit a 3x line blast combo streak.",
            rarity = AchievementRarity.BRONZE,
            target = 3L,
            progressOf = { it.bestCombo },
            iconKey = "flame"
        ),
        AchievementDef(
            id = "combo_master",
            title = "Combo Sovereign",
            description = "Chain a blazing 6x combo streak.",
            rarity = AchievementRarity.GOLD,
            target = 6L,
            progressOf = { it.bestCombo },
            iconKey = "flame"
        ),
        AchievementDef(
            id = "cube_crusher_100",
            title = "Cube Crusher",
            description = "Blast 100 glowing 3D blocks.",
            rarity = AchievementRarity.BRONZE,
            target = 100L,
            progressOf = { it.blocksCleared },
            iconKey = "grid"
        ),
        AchievementDef(
            id = "cube_crusher_1000",
            title = "Architect of Ruin",
            description = "Blast 1,000 glowing 3D blocks.",
            rarity = AchievementRarity.SILVER,
            target = 1000L,
            progressOf = { it.blocksCleared },
            iconKey = "grid"
        ),
        AchievementDef(
            id = "cube_crusher_5000",
            title = "Nebula Shatterer",
            description = "Blast 5,000 glowing 3D blocks.",
            rarity = AchievementRarity.PRISM,
            target = 5000L,
            progressOf = { it.blocksCleared },
            iconKey = "diamond"
        ),
        AchievementDef(
            id = "lines_50",
            title = "Line Weaver",
            description = "Clear 50 rows or columns.",
            rarity = AchievementRarity.BRONZE,
            target = 50L,
            progressOf = { it.linesCleared },
            iconKey = "layers"
        ),
        AchievementDef(
            id = "score_5k",
            title = "Point Surge",
            description = "Reach 5,000 cumulative Ascent score.",
            rarity = AchievementRarity.SILVER,
            target = 5000L,
            progressOf = { it.totalScore },
            iconKey = "trophy"
        ),
        AchievementDef(
            id = "score_25k",
            title = "Apex Legend",
            description = "Reach 25,000 cumulative Ascent score.",
            rarity = AchievementRarity.GOLD,
            target = 25000L,
            progressOf = { it.totalScore },
            iconKey = "trophy"
        ),
        AchievementDef(
            id = "survival_1k",
            title = "Clock Defier",
            description = "Score 1,000+ in Timed Survival.",
            rarity = AchievementRarity.SILVER,
            target = 1000L,
            progressOf = { it.bestSurvivalScore },
            iconKey = "timer"
        ),
        AchievementDef(
            id = "star_collector",
            title = "Starlight Hoarder",
            description = "Earn 30 total stars across levels.",
            rarity = AchievementRarity.GOLD,
            target = 30L,
            progressOf = { it.totalStars },
            iconKey = "star"
        )
    )

    fun evaluateNewUnlocks(profile: PlayerProfile): List<AchievementDef> {
        val unlocked = profile.achievementIds.toSet()
        return all.filter { def ->
            def.id !in unlocked && def.progressOf(profile) >= def.target
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
