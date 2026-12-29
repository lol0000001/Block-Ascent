package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.GameMode
import com.example.ui.theme.BlockCoral
import com.example.ui.theme.BlockCyan
import com.example.ui.theme.BlockEmber
import com.example.ui.theme.BlockEmerald
import com.example.ui.theme.BlockGold
import com.example.ui.theme.BlockIce
import com.example.ui.theme.BlockMagenta
import com.example.ui.theme.BlockObsidian
import com.example.ui.theme.BlockOrange
import com.example.ui.theme.BlockViolet

const val GRID_SIZE = 8

enum class BlockColor(val base: Color, val highlight: Color, val shade: Color) {
    CORAL(BlockCoral, Color(0xFFFF9BA4), Color(0xFFC42D42)),
    CYAN(BlockCyan, Color(0xFF8EF0FF), Color(0xFF008EB8)),
    GOLD(BlockGold, Color(0xFFFFE785), Color(0xFFC98700)),
    EMERALD(BlockEmerald, Color(0xFF86F7C8), Color(0xFF0C9963)),
    VIOLET(BlockViolet, Color(0xFFCFA6FF), Color(0xFF6324B8)),
    ORANGE(BlockOrange, Color(0xFFFFBE82), Color(0xFFC7520A)),
    MAGENTA(BlockMagenta, Color(0xFFFF9CE0), Color(0xFFB51B86));

    companion object {
        val playable = entries
    }
}

enum class CellType {
    NORMAL,
    GEM,      // Must collect by clearing its line
    ICE,      // Boss hazard: cracks on first clear, breaks on second
    SHIELD,   // Boss hazard: armored obsidian block (2 hits)
    EMBER     // Boss hazard: counts down; clear for bonus boss damage!
}

data class CellState(
    val color: BlockColor,
    val type: CellType = CellType.NORMAL,
    val hp: Int = 1,
    val countdown: Int = 0,
    val scale: Float = 1f,
    val flash: Float = 0f
) {
    val displayBase: Color
        get() = when (type) {
            CellType.ICE -> BlockIce
            CellType.SHIELD -> BlockObsidian
            CellType.EMBER -> BlockEmber
            else -> color.base
        }

    val displayHighlight: Color
        get() = when (type) {
            CellType.ICE -> Color(0xFFE0FAFF)
            CellType.SHIELD -> Color(0xFF6B628E)
            CellType.EMBER -> Color(0xFFFFA84A)
            else -> color.highlight
        }

    val displayShade: Color
        get() = when (type) {
            CellType.ICE -> Color(0xFF3FAAC9)
            CellType.SHIELD -> Color(0xFF1E1A30)
            CellType.EMBER -> Color(0xFF991B00)
            else -> color.shade
        }
}

data class GridPos(val row: Int, val col: Int)

data class PieceShape(
    val id: String,
    val cells: List<GridPos>,
    val color: BlockColor,
    val width: Int = (cells.maxOfOrNull { it.col } ?: 0) + 1,
    val height: Int = (cells.maxOfOrNull { it.row } ?: 0) + 1,
    val slotId: Long = 0L
)

object PieceCatalog {
    private val templates: List<Pair<String, List<Pair<Int, Int>>>> = listOf(
        "dot" to listOf(0 to 0),
        "domino_h" to listOf(0 to 0, 0 to 1),
        "domino_v" to listOf(0 to 0, 1 to 0),
        "tri_h" to listOf(0 to 0, 0 to 1, 0 to 2),
        "tri_v" to listOf(0 to 0, 1 to 0, 2 to 0),
        "corner_tl" to listOf(0 to 0, 0 to 1, 1 to 0),
        "corner_tr" to listOf(0 to 0, 0 to 1, 1 to 1),
        "corner_bl" to listOf(0 to 0, 1 to 0, 1 to 1),
        "corner_br" to listOf(0 to 1, 1 to 0, 1 to 1),
        "square_2" to listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1),
        "bar_4h" to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),
        "bar_4v" to listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0),
        "l_shape_a" to listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1),
        "l_shape_b" to listOf(0 to 1, 1 to 1, 2 to 0, 2 to 1),
        "l_shape_c" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0),
        "l_shape_d" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 2),
        "t_up" to listOf(0 to 1, 1 to 0, 1 to 1, 1 to 2),
        "t_down" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1),
        "z_h" to listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2),
        "s_h" to listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1),
        "big_corner" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0, 2 to 0),
        "bar_5h" to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4),
        "bar_5v" to listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0),
        "square_3" to listOf(
            0 to 0, 0 to 1, 0 to 2,
            1 to 0, 1 to 1, 1 to 2,
            2 to 0, 2 to 1, 2 to 2
        ),
        "plus" to listOf(0 to 1, 1 to 0, 1 to 1, 1 to 2, 2 to 1)
    )

    private val smallIds = setOf("dot", "domino_h", "domino_v", "tri_h", "tri_v", "corner_tl", "corner_tr", "corner_bl", "corner_br", "square_2")

    fun randomPiece(slotId: Long, preferSmall: Boolean = false, random: kotlin.random.Random): PieceShape {
        val pool = if (preferSmall) {
            templates.filter { it.first in smallIds }
        } else {
            templates
        }
        val (id, coords) = pool[random.nextInt(pool.size)]
        val color = BlockColor.playable[random.nextInt(BlockColor.playable.size)]
        return PieceShape(
            id = id,
            cells = coords.map { GridPos(it.first, it.second) },
            color = color,
            slotId = slotId
        )
    }

    fun allTemplates(): List<PieceShape> = templates.mapIndexed { idx, (id, coords) ->
        PieceShape(
            id = id,
            cells = coords.map { GridPos(it.first, it.second) },
            color = BlockColor.playable[idx % BlockColor.playable.size],
            slotId = idx.toLong()
        )
    }
}

enum class BossType(
    val title: String,
    val subtitle: String,
    val attackInterval: Int,
    val accentHex: Long
) {
    OBSIDIAN_WARDEN(
        title = "Obsidian Warden",
        subtitle = "Freezes 2 blocks into Ice every 4 moves",
        attackInterval = 4,
        accentHex = 0xFF22E4FF
    ),
    MAGMA_GOLEM(
        title = "Magma Golem",
        subtitle = "Drops Ember Cores — clear them to blast boss!",
        attackInterval = 4,
        accentHex = 0xFFFF6D00
    ),
    STORM_PRISM(
        title = "Storm Prism",
        subtitle = "Spawns armored Shield blocks every 4 moves",
        attackInterval = 4,
        accentHex = 0xFFD946EF
    ),
    CHRONO_TITAN(
        title = "Chrono Titan",
        subtitle = "Mixed Ice, Ember & Shield siege!",
        attackInterval = 3,
        accentHex = 0xFFFFCA28
    )
}

data class LevelConfig(
    val level: Int,
    val mode: GameMode,
    val title: String,
    val targetScore: Int,
    val targetGems: Int,
    val bossType: BossType? = null,
    val bossMaxHp: Int = 0,
    val survivalSeconds: Int = 0,
    val initialBoard: List<List<CellState?>>,
    val starThresholds: Triple<Int, Int, Int>
)

data class Particle(
    val id: Long,
    val x: Float,      // Normalized board space [0..8]
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val life: Float,   // 1f -> 0f
    val rotation: Float,
    val spin: Float
)

data class FloatingText(
    val id: Long,
    val text: String,
    val x: Float,      // Normalized board space [0..8]
    val y: Float,
    val color: Color,
    val scale: Float = 1f,
    val life: Float = 1f
)

data class ClearingFlash(
    val id: Long,
    val row: Int? = null,
    val col: Int? = null,
    val color: Color,
    val life: Float = 1f
)

data class GameSnapshot(
    val config: LevelConfig,
    val board: List<List<CellState?>>,
    val tray: List<PieceShape?>,
    val score: Int = 0,
    val movesMade: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val blocksCleared: Int = 0,
    val linesCleared: Int = 0,
    val gemsCollected: Int = 0,
    val bossHp: Int = 0,
    val movesUntilBossAttack: Int = 0,
    val survivalTimeLeftSec: Float = 0f,
    val survivalElapsedSec: Float = 0f,
    val bombCharge: Int = 0,          // 0..100; at 100 can unleash 3x3 Ascent Bomb
    val bombArmed: Boolean = false,
    val status: PlayStatus = PlayStatus.ACTIVE,
    val starsEarned: Int = 0,
    val lastBossBanner: String? = null,
    val shakeIntensity: Float = 0f,
    val particles: List<Particle> = emptyList(),
    val floatingTexts: List<FloatingText> = emptyList(),
    val clearingFlashes: List<ClearingFlash> = emptyList()
)

enum class PlayStatus {
    ACTIVE,
    PAUSED,
    VICTORY,
    GAME_OVER
}
