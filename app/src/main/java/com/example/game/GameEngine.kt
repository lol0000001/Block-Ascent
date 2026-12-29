package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.GameMode
import com.example.ui.theme.CrimsonBoss
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(private val random: Random = Random.Default) {
    private var nextEntityId = 1L

    fun createInitialSnapshot(config: LevelConfig): GameSnapshot {
        val tray = generateTray(config.initialBoard, forceFair = true)
        return GameSnapshot(
            config = config,
            board = config.initialBoard.map { it.toList() },
            tray = tray,
            bossHp = config.bossMaxHp,
            movesUntilBossAttack = config.bossType?.attackInterval ?: 0,
            survivalTimeLeftSec = config.survivalSeconds.toFloat(),
            bombCharge = 35 // Start partially charged so players discover the Ascent Bomb quickly
        )
    }

    fun canPlace(board: List<List<CellState?>>, piece: PieceShape, anchorRow: Int, anchorCol: Int): Boolean {
        for (cell in piece.cells) {
            val r = anchorRow + cell.row
            val c = anchorCol + cell.col
            if (r !in 0 until GRID_SIZE || c !in 0 until GRID_SIZE) return false
            if (board[r][c] != null) return false
        }
        return true
    }

    fun hasAnyValidMove(board: List<List<CellState?>>, tray: List<PieceShape?>): Boolean {
        for (piece in tray) {
            if (piece == null) continue
            for (r in 0 until GRID_SIZE) {
                for (c in 0 until GRID_SIZE) {
                    if (canPlace(board, piece, r, c)) return true
                }
            }
        }
        return false
    }

    /**
     * Returns pair of (fullRows, fullCols) that WOULD complete if [piece] is placed at anchor.
     * Used for glowing live preview while dragging!
     */
    fun previewClearingLines(
        board: List<List<CellState?>>,
        piece: PieceShape,
        anchorRow: Int,
        anchorCol: Int
    ): Pair<Set<Int>, Set<Int>> {
        if (!canPlace(board, piece, anchorRow, anchorCol)) return emptySet<Int>() to emptySet()
        val temp = Array(GRID_SIZE) { r -> Array(GRID_SIZE) { c -> board[r][c] != null } }
        for (cell in piece.cells) {
            temp[anchorRow + cell.row][anchorCol + cell.col] = true
        }
        val rows = (0 until GRID_SIZE).filter { r -> (0 until GRID_SIZE).all { c -> temp[r][c] } }.toSet()
        val cols = (0 until GRID_SIZE).filter { c -> (0 until GRID_SIZE).all { r -> temp[r][c] } }.toSet()
        return rows to cols
    }

    data class PlacementOutcome(
        val snapshot: GameSnapshot,
        val linesClearedNow: Int,
        val bossDamaged: Int,
        val bombReadyNow: Boolean,
        val bossAttackedNow: Boolean
    )

    fun placePiece(
        current: GameSnapshot,
        trayIndex: Int,
        anchorRow: Int,
        anchorCol: Int
    ): PlacementOutcome? {
        if (current.status != PlayStatus.ACTIVE) return null
        val piece = current.tray.getOrNull(trayIndex) ?: return null
        if (!canPlace(current.board, piece, anchorRow, anchorCol)) return null

        val grid = current.board.map { it.toMutableList() }.toMutableList()
        for (cell in piece.cells) {
            grid[anchorRow + cell.row][anchorCol + cell.col] = CellState(
                color = piece.color,
                type = CellType.NORMAL,
                scale = 1.18f
            )
        }

        val fullRows = (0 until GRID_SIZE).filter { r -> (0 until GRID_SIZE).all { c -> grid[r][c] != null } }
        val fullCols = (0 until GRID_SIZE).filter { c -> (0 until GRID_SIZE).all { r -> grid[r][c] != null } }
        val linesCount = fullRows.size + fullCols.size

        val toClear = mutableSetOf<GridPos>()
        for (r in fullRows) for (c in 0 until GRID_SIZE) toClear.add(GridPos(r, c))
        for (c in fullCols) for (r in 0 until GRID_SIZE) toClear.add(GridPos(r, c))

        val particles = current.particles.toMutableList()
        val floatingTexts = current.floatingTexts.toMutableList()
        val flashes = current.clearingFlashes.toMutableList()

        for (r in fullRows) {
            flashes.add(ClearingFlash(id = nextEntityId++, row = r, color = piece.color.highlight))
        }
        for (c in fullCols) {
            flashes.add(ClearingFlash(id = nextEntityId++, col = c, color = piece.color.highlight))
        }

        var clearedCellsCount = 0
        var gemsNow = 0
        var emberBonusDamage = 0
        for (pos in toClear) {
            val existing = grid[pos.row][pos.col] ?: continue
            spawnShardBurst(particles, pos.col + 0.5f, pos.row + 0.5f, existing.displayBase)
            when (existing.type) {
                CellType.ICE, CellType.SHIELD -> {
                    if (existing.hp > 1) {
                        grid[pos.row][pos.col] = existing.copy(hp = existing.hp - 1, flash = 1f)
                        clearedCellsCount++
                    } else {
                        grid[pos.row][pos.col] = null
                        clearedCellsCount++
                    }
                }
                CellType.GEM -> {
                    gemsNow++
                    clearedCellsCount++
                    grid[pos.row][pos.col] = null
                }
                CellType.EMBER -> {
                    emberBonusDamage += 12
                    clearedCellsCount++
                    grid[pos.row][pos.col] = null
                }
                CellType.NORMAL -> {
                    clearedCellsCount++
                    grid[pos.row][pos.col] = null
                }
            }
        }

        val newCombo = if (linesCount > 0) current.combo + 1 else 0
        val newMaxCombo = maxOf(current.maxCombo, newCombo)
        val placementPoints = piece.cells.size * 10
        val survivalMult = if (current.config.mode == GameMode.SURVIVAL) {
            1f + (current.survivalElapsedSec / 25f).coerceAtMost(3f)
        } else {
            1f
        }
        val linePoints = if (linesCount > 0) {
            val base = when (linesCount) {
                1 -> 100
                2 -> 250
                3 -> 450
                else -> linesCount * 200
            }
            val comboBoost = 1f + (newCombo - 1) * 0.45f
            (base * comboBoost * survivalMult).toInt()
        } else 0
        val totalGain = placementPoints + linePoints + gemsNow * 35

        val centerCol = anchorCol + piece.width / 2f
        val centerRow = anchorRow + piece.height / 2f
        if (linesCount > 0) {
            val label = buildString {
                append("+$totalGain")
                if (newCombo >= 2) append(" · ${newCombo}x!")
                else if (linesCount >= 2) append(" · ${linesCount} LINES!")
            }
            floatingTexts.add(
                FloatingText(
                    id = nextEntityId++,
                    text = label,
                    x = centerCol.coerceIn(1.5f, GRID_SIZE - 1.5f),
                    y = centerRow.coerceIn(1f, GRID_SIZE - 1f),
                    color = if (newCombo >= 2) SolarGold else NeonCyan,
                    scale = if (linesCount >= 2 || newCombo >= 2) 1.35f else 1.05f
                )
            )
        } else {
            floatingTexts.add(
                FloatingText(
                    id = nextEntityId++,
                    text = "+$placementPoints",
                    x = centerCol.coerceIn(1f, GRID_SIZE - 1f),
                    y = centerRow.coerceIn(1f, GRID_SIZE - 1f),
                    color = Color.White.copy(alpha = 0.85f),
                    scale = 0.82f
                )
            )
        }

        // Boss damage & countdown
        var bossHp = current.bossHp
        var bossDamaged = 0
        var bossMovesLeft = current.movesUntilBossAttack
        var bossBanner: String? = null
        var bossAttacked = false
        if (current.config.mode == GameMode.BOSS && current.config.bossType != null) {
            if (linesCount > 0) {
                val baseDmg = linesCount * 20 + (newCombo - 1).coerceAtLeast(0) * 14 + emberBonusDamage
                bossDamaged = baseDmg
                bossHp = (bossHp - baseDmg).coerceAtLeast(0)
                floatingTexts.add(
                    FloatingText(
                        id = nextEntityId++,
                        text = "BOSS -$baseDmg HP",
                        x = 4f,
                        y = 0.9f,
                        color = CrimsonBoss,
                        scale = 1.25f
                    )
                )
            }
            // Tick ember countdowns
            for (r in 0 until GRID_SIZE) {
                for (c in 0 until GRID_SIZE) {
                    val cell = grid[r][c]
                    if (cell != null && cell.type == CellType.EMBER) {
                        if (cell.countdown <= 1) {
                            grid[r][c] = cell.copy(type = CellType.SHIELD, hp = 2, countdown = 0, flash = 1f)
                        } else {
                            grid[r][c] = cell.copy(countdown = cell.countdown - 1)
                        }
                    }
                }
            }

            if (bossHp > 0) {
                bossMovesLeft--
                if (bossMovesLeft <= 0) {
                    bossAttacked = true
                    bossBanner = applyBossAttack(grid, current.config.bossType, particles)
                    bossMovesLeft = current.config.bossType.attackInterval
                }
            }
        }

        // Survival bonus seconds
        var survivalLeft = current.survivalTimeLeftSec
        if (current.config.mode == GameMode.SURVIVAL && linesCount > 0) {
            val bonusSec = when {
                linesCount >= 3 || newCombo >= 3 -> 16f
                linesCount == 2 || newCombo == 2 -> 10f
                else -> 6f
            }
            survivalLeft = (survivalLeft + bonusSec).coerceAtMost(120f)
            floatingTexts.add(
                FloatingText(
                    id = nextEntityId++,
                    text = "+${bonusSec.toInt()}s",
                    x = 4f,
                    y = 1.2f,
                    color = NeonCyan,
                    scale = 1.2f
                )
            )
        }

        val prevBomb = current.bombCharge
        val newBomb = (prevBomb + linesCount * 22 + piece.cells.size * 2).coerceAtMost(100)
        val bombReadyNow = prevBomb < 100 && newBomb >= 100

        // Refresh tray when all 3 placed
        val mutableTray = current.tray.toMutableList()
        mutableTray[trayIndex] = null
        val finalTray = if (mutableTray.all { it == null }) {
            generateTray(grid.map { it.toList() }, forceFair = true)
        } else {
            mutableTray.toList()
        }

        val newScore = current.score + totalGain
        val newGems = current.gemsCollected + gemsNow
        val newMoves = current.movesMade + 1
        val newBlocksTotal = current.blocksCleared + clearedCellsCount
        val newLinesTotal = current.linesCleared + linesCount
        val shake = if (linesCount >= 2 || bossDamaged >= 30) 1.0f else if (linesCount == 1) 0.45f else 0f

        // Check victory / defeat conditions
        val won = when (current.config.mode) {
            GameMode.STANDARD -> newScore >= current.config.targetScore && newGems >= current.config.targetGems
            GameMode.BOSS -> bossHp <= 0
            GameMode.SURVIVAL -> false // Survival plays until clock expires
        }
        val boardFull = !hasAnyValidMove(grid, finalTray)
        val finalStatus = when {
            won -> PlayStatus.VICTORY
            boardFull && newBomb < 100 -> PlayStatus.GAME_OVER
            else -> PlayStatus.ACTIVE
        }
        val stars = if (finalStatus == PlayStatus.VICTORY) {
            computeStars(newScore, current.config.starThresholds)
        } else 0

        val updated = current.copy(
            board = grid.map { it.toList() },
            tray = finalTray,
            score = newScore,
            movesMade = newMoves,
            combo = newCombo,
            maxCombo = newMaxCombo,
            blocksCleared = newBlocksTotal,
            linesCleared = newLinesTotal,
            gemsCollected = newGems,
            bossHp = bossHp,
            movesUntilBossAttack = bossMovesLeft,
            survivalTimeLeftSec = survivalLeft,
            bombCharge = newBomb,
            bombArmed = false,
            status = finalStatus,
            starsEarned = stars,
            lastBossBanner = bossBanner,
            shakeIntensity = shake,
            particles = particles.takeLast(140),
            floatingTexts = floatingTexts.takeLast(12),
            clearingFlashes = flashes.takeLast(12)
        )
        return PlacementOutcome(
            snapshot = updated,
            linesClearedNow = linesCount,
            bossDamaged = bossDamaged,
            bombReadyNow = bombReadyNow,
            bossAttackedNow = bossAttacked
        )
    }

    fun detonateBomb(current: GameSnapshot, centerRow: Int, centerCol: Int): GameSnapshot {
        if (current.status != PlayStatus.ACTIVE || current.bombCharge < 100) return current
        val grid = current.board.map { it.toMutableList() }.toMutableList()
        val particles = current.particles.toMutableList()
        val texts = current.floatingTexts.toMutableList()
        var cleared = 0
        var gems = 0
        for (dr in -1..1) {
            for (dc in -1..1) {
                val r = centerRow + dr
                val c = centerCol + dc
                if (r in 0 until GRID_SIZE && c in 0 until GRID_SIZE) {
                    val cell = grid[r][c]
                    if (cell != null) {
                        if (cell.type == CellType.GEM) gems++
                        spawnShardBurst(particles, c + 0.5f, r + 0.5f, cell.displayBase, count = 8)
                        grid[r][c] = null
                        cleared++
                    } else {
                        spawnShardBurst(particles, c + 0.5f, r + 0.5f, SolarGold, count = 3)
                    }
                }
            }
        }
        val gain = cleared * 30
        val bossDamage = if (current.config.mode == GameMode.BOSS) 25 else 0
        val newBossHp = (current.bossHp - bossDamage).coerceAtLeast(0)
        texts.add(
            FloatingText(
                id = nextEntityId++,
                text = if (bossDamage > 0) "BOOM! -$bossDamage HP" else "BLAST! +$gain",
                x = centerCol + 0.5f,
                y = centerRow + 0.5f,
                color = SolarGold,
                scale = 1.35f
            )
        )
        val won = current.config.mode == GameMode.BOSS && newBossHp <= 0 ||
            (current.config.mode == GameMode.STANDARD && current.score + gain >= current.config.targetScore && current.gemsCollected + gems >= current.config.targetGems)
        return current.copy(
            board = grid.map { it.toList() },
            score = current.score + gain,
            blocksCleared = current.blocksCleared + cleared,
            gemsCollected = current.gemsCollected + gems,
            bossHp = newBossHp,
            bombCharge = 0,
            bombArmed = false,
            status = if (won) PlayStatus.VICTORY else PlayStatus.ACTIVE,
            starsEarned = if (won) computeStars(current.score + gain, current.config.starThresholds) else 0,
            shakeIntensity = 1.2f,
            particles = particles.takeLast(140),
            floatingTexts = texts.takeLast(12)
        )
    }

    private fun applyBossAttack(
        grid: MutableList<MutableList<CellState?>>,
        bossType: BossType,
        particles: MutableList<Particle>
    ): String {
        val targetType = when (bossType) {
            BossType.OBSIDIAN_WARDEN -> CellType.ICE
            BossType.MAGMA_GOLEM -> CellType.EMBER
            BossType.STORM_PRISM -> CellType.SHIELD
            BossType.CHRONO_TITAN -> if (random.nextBoolean()) CellType.ICE else CellType.EMBER
        }
        val empties = mutableListOf<GridPos>()
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (grid[r][c] == null) empties.add(GridPos(r, c))
            }
        }
        empties.shuffle(random)
        val count = minOf(2, empties.size)
        for (i in 0 until count) {
            val pos = empties[i]
            grid[pos.row][pos.col] = CellState(
                color = BlockColor.CORAL,
                type = targetType,
                hp = if (targetType == CellType.EMBER) 1 else 2,
                countdown = if (targetType == CellType.EMBER) 5 else 0,
                scale = 1.25f,
                flash = 1f
            )
            spawnShardBurst(particles, pos.col + 0.5f, pos.row + 0.5f, CrimsonBoss, count = 7)
        }
        return when (targetType) {
            CellType.ICE -> "${bossType.title} froze $count tiles!"
            CellType.EMBER -> "${bossType.title} dropped $count Ember Cores!"
            CellType.SHIELD -> "${bossType.title} raised $count Shield blocks!"
            else -> "${bossType.title} struck!"
        }
    }

    fun generateTray(board: List<List<CellState?>>, forceFair: Boolean): List<PieceShape?> {
        val occupancy = board.sumOf { row -> row.count { it != null } }
        val crowded = occupancy > 38
        val list = MutableList<PieceShape?>(3) { idx ->
            PieceCatalog.randomPiece(
                slotId = nextEntityId++,
                preferSmall = crowded && idx == 0,
                random = random
            )
        }
        // Guarantee at least one playable piece on generation
        if (forceFair && !hasAnyValidMove(board, list)) {
            list[0] = PieceCatalog.randomPiece(nextEntityId++, preferSmall = true, random = random)
            if (!hasAnyValidMove(board, list)) {
                list[0] = PieceShape(
                    id = "dot",
                    cells = listOf(GridPos(0, 0)),
                    color = BlockColor.CYAN,
                    slotId = nextEntityId++
                )
            }
        }
        return list
    }

    fun stepVisuals(current: GameSnapshot, dt: Float): GameSnapshot {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val newParticles = current.particles.mapNotNull { p ->
            val life = p.life - clampedDt * 1.45f
            if (life <= 0f) null
            else p.copy(
                x = p.x + p.vx * clampedDt,
                y = p.y + p.vy * clampedDt,
                vy = p.vy + 7.5f * clampedDt,
                rotation = p.rotation + p.spin * clampedDt,
                life = life
            )
        }
        val newTexts = current.floatingTexts.mapNotNull { t ->
            val life = t.life - clampedDt * 0.9f
            if (life <= 0f) null
            else t.copy(y = t.y - 1.1f * clampedDt, life = life)
        }
        val newFlashes = current.clearingFlashes.mapNotNull { f ->
            val life = f.life - clampedDt * 2.8f
            if (life <= 0f) null else f.copy(life = life)
        }

        // Smooth block spring settle back to scale 1f
        var boardChanged = false
        val newBoard = current.board.map { row ->
            row.map { cell ->
                if (cell == null) null
                else if (cell.scale != 1f || cell.flash > 0f) {
                    boardChanged = true
                    val nextScale = cell.scale + (1f - cell.scale) * (clampedDt * 12f).coerceAtMost(1f)
                    val nextFlash = (cell.flash - clampedDt * 3f).coerceAtLeast(0f)
                    cell.copy(
                        scale = if (kotlin.math.abs(nextScale - 1f) < 0.005f) 1f else nextScale,
                        flash = nextFlash
                    )
                } else cell
            }
        }

        var survivalLeft = current.survivalTimeLeftSec
        var survivalElapsed = current.survivalElapsedSec
        var status = current.status
        var stars = current.starsEarned
        if (current.config.mode == GameMode.SURVIVAL && status == PlayStatus.ACTIVE) {
            survivalElapsed += clampedDt
            survivalLeft = (survivalLeft - clampedDt).coerceAtLeast(0f)
            if (survivalLeft <= 0f) {
                status = PlayStatus.VICTORY
                stars = computeStars(current.score, current.config.starThresholds)
            }
        }

        val shake = (current.shakeIntensity - clampedDt * 3.8f).coerceAtLeast(0f)
        return current.copy(
            board = if (boardChanged) newBoard else current.board,
            particles = newParticles,
            floatingTexts = newTexts,
            clearingFlashes = newFlashes,
            shakeIntensity = shake,
            survivalTimeLeftSec = survivalLeft,
            survivalElapsedSec = survivalElapsed,
            status = status,
            starsEarned = stars
        )
    }

    private fun spawnShardBurst(
        target: MutableList<Particle>,
        cx: Float,
        cy: Float,
        color: Color,
        count: Int = 5
    ) {
        repeat(count) {
            val angle = random.nextFloat() * Math.PI.toFloat() * 2f
            val speed = 1.6f + random.nextFloat() * 4.2f
            target.add(
                Particle(
                    id = nextEntityId++,
                    x = cx,
                    y = cy,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 2.2f,
                    size = 0.14f + random.nextFloat() * 0.16f,
                    color = color,
                    life = 0.85f + random.nextFloat() * 0.35f,
                    rotation = random.nextFloat() * 360f,
                    spin = (random.nextFloat() - 0.5f) * 380f
                )
            )
        }
    }

    private fun computeStars(score: Int, thresholds: Triple<Int, Int, Int>): Int = when {
        score >= thresholds.third -> 3
        score >= thresholds.second -> 2
        score >= thresholds.first -> 1
        else -> 1
    }
}
