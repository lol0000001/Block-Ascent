package com.example.game

import com.example.data.GameMode
import kotlin.random.Random

object LevelGenerator {
    private val standardTitles = listOf(
        "Crystal Terrace", "Sunbeam Steps", "Cobalt Arch", "Mint Spire",
        "Prism Bridge", "Aurora Shelf", "Amber Vault", "Starlight Lift",
        "Skyline Drop"
    )

    fun modeForLevel(level: Int): GameMode = when {
        level > 0 && level % 50 == 0 -> GameMode.SURVIVAL
        level > 0 && level % 10 == 0 -> GameMode.BOSS
        else -> GameMode.STANDARD
    }

    fun generate(level: Int, forceMode: GameMode? = null): LevelConfig {
        val safeLevel = level.coerceAtLeast(1)
        val mode = forceMode ?: modeForLevel(safeLevel)
        val rng = Random(safeLevel * 7919L + mode.ordinal * 31L)
        val board = MutableList(GRID_SIZE) { MutableList<CellState?>(GRID_SIZE) { null } }

        return when (mode) {
            GameMode.SURVIVAL -> buildSurvival(safeLevel, board, rng)
            GameMode.BOSS -> buildBoss(safeLevel, board, rng)
            GameMode.STANDARD -> buildStandard(safeLevel, board, rng)
        }
    }

    private fun buildStandard(
        level: Int,
        board: MutableList<MutableList<CellState?>>,
        rng: Random
    ): LevelConfig {
        val biomeIdx = (level - 1) % standardTitles.size
        val targetScore = 320 + (level - 1) * 140
        val targetGems = if (level == 1) 3 else (3 + (level / 3)).coerceAtMost(10)

        // Seed aesthetic symmetric starter clusters leaving plenty of clearable space
        val seedPatternCount = (6 + (level % 6) * 2).coerceAtMost(18)
        val palette = BlockColor.playable
        var placed = 0
        var attempts = 0
        while (placed < seedPatternCount && attempts < 120) {
            attempts++
            val r = rng.nextInt(GRID_SIZE)
            val c = rng.nextInt(GRID_SIZE)
            if (board[r][c] == null) {
                val color = palette[(r + c + level) % palette.size]
                board[r][c] = CellState(color = color, type = CellType.NORMAL)
                placed++
            }
        }

        // Embed glowing Gem blocks to collect
        var gemsPlaced = 0
        attempts = 0
        while (gemsPlaced < targetGems && attempts < 120) {
            attempts++
            val r = rng.nextInt(1, GRID_SIZE - 1)
            val c = rng.nextInt(1, GRID_SIZE - 1)
            val current = board[r][c]
            if (current == null || current.type != CellType.GEM) {
                val color = palette[(gemsPlaced + level) % palette.size]
                board[r][c] = CellState(color = color, type = CellType.GEM)
                gemsPlaced++
            }
        }

        // Ensure no row or column starts completely full
        preventPrefilledLines(board)

        val star1 = targetScore
        val star2 = (targetScore * 1.45f).toInt()
        val star3 = (targetScore * 2.0f).toInt()
        return LevelConfig(
            level = level,
            mode = GameMode.STANDARD,
            title = "Lv $level · ${standardTitles[biomeIdx]}",
            targetScore = targetScore,
            targetGems = targetGems,
            initialBoard = board.map { it.toList() },
            starThresholds = Triple(star1, star2, star3)
        )
    }

    private fun buildBoss(
        level: Int,
        board: MutableList<MutableList<CellState?>>,
        rng: Random
    ): LevelConfig {
        val bossTier = (level / 10).coerceAtLeast(1)
        val bossType = BossType.entries[(bossTier - 1) % BossType.entries.size]
        val bossMaxHp = 110 + (bossTier - 1) * 55

        // Build an iconic Boss Citadel frame with central glowing hazards
        val centerHazard = when (bossType) {
            BossType.OBSIDIAN_WARDEN -> CellType.ICE
            BossType.MAGMA_GOLEM -> CellType.EMBER
            BossType.STORM_PRISM -> CellType.SHIELD
            BossType.CHRONO_TITAN -> CellType.SHIELD
        }
        val corners = listOf(2 to 2, 2 to 5, 5 to 2, 5 to 5)
        for ((r, c) in corners) {
            board[r][c] = CellState(
                color = BlockColor.CORAL,
                type = centerHazard,
                hp = if (centerHazard == CellType.NORMAL) 1 else 2,
                countdown = if (centerHazard == CellType.EMBER) 6 else 0
            )
        }
        // Decorative guardian wings
        val wingCoords = listOf(1 to 3, 1 to 4, 6 to 3, 6 to 4, 3 to 1, 4 to 1, 3 to 6, 4 to 6)
        for ((idx, rc) in wingCoords.withIndex()) {
            if (rng.nextFloat() < 0.75f) {
                board[rc.first][rc.second] = CellState(
                    color = BlockColor.playable[(idx + bossTier) % BlockColor.playable.size],
                    type = CellType.NORMAL
                )
            }
        }
        preventPrefilledLines(board)

        val star1 = 600 + bossTier * 200
        val star2 = 1100 + bossTier * 300
        val star3 = 1800 + bossTier * 450
        return LevelConfig(
            level = level,
            mode = GameMode.BOSS,
            title = "Lv $level · ${bossType.title}",
            targetScore = star1,
            targetGems = 0,
            bossType = bossType,
            bossMaxHp = bossMaxHp,
            initialBoard = board.map { it.toList() },
            starThresholds = Triple(star1, star2, star3)
        )
    }

    private fun buildSurvival(
        level: Int,
        board: MutableList<MutableList<CellState?>>,
        rng: Random
    ): LevelConfig {
        val baseSeconds = 90
        // Light diagonal sparkle layout so players immediately chase fast combos!
        val palette = BlockColor.playable
        for (i in 1..6) {
            if (rng.nextFloat() < 0.7f) {
                board[i][i] = CellState(color = palette[i % palette.size], type = CellType.NORMAL)
            }
            if (rng.nextFloat() < 0.5f && i != GRID_SIZE - 1 - i) {
                board[i][GRID_SIZE - 1 - i] = CellState(
                    color = palette[(i + 2) % palette.size],
                    type = CellType.GEM
                )
            }
        }
        preventPrefilledLines(board)

        return LevelConfig(
            level = level,
            mode = GameMode.SURVIVAL,
            title = if (level % 50 == 0) "Lv $level · Time Storm" else "Survival Blitz",
            targetScore = 1000,
            targetGems = 0,
            survivalSeconds = baseSeconds,
            initialBoard = board.map { it.toList() },
            starThresholds = Triple(800, 1800, 3200)
        )
    }

    private fun preventPrefilledLines(board: MutableList<MutableList<CellState?>>) {
        for (r in 0 until GRID_SIZE) {
            if (board[r].all { it != null }) {
                board[r][GRID_SIZE / 2] = null
            }
        }
        for (c in 0 until GRID_SIZE) {
            if ((0 until GRID_SIZE).all { board[it][c] != null }) {
                board[GRID_SIZE / 2][c] = null
            }
        }
    }
}
