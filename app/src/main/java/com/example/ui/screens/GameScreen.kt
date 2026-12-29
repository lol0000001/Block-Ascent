package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.AchievementDef
import com.example.data.GameMode
import com.example.game.GRID_SIZE
import com.example.game.GameSnapshot
import com.example.game.GridPos
import com.example.game.PlayStatus
import com.example.ui.components.BlockBoardCanvas
import com.example.ui.components.MiniPieceCanvas
import com.example.ui.components.StarRow
import com.example.ui.theme.AbyssIndigo
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CrimsonBoss
import com.example.ui.theme.DeepTwilight
import com.example.ui.theme.ElevatedPlinth
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OnBrightAccent
import com.example.ui.theme.OutlineGlow
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    gameViewModel: GameViewModel,
    recentUnlocks: List<AchievementDef>,
    onExitToHome: () -> Unit,
    onPlayNextLevel: (Int) -> Unit,
    onDismissUnlocks: () -> Unit
) {
    val snapshot by gameViewModel.snapshot.collectAsState()
    val view = LocalView.current
    val density = LocalDensity.current

    var boardBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var draggingTrayIndex by remember { mutableStateOf<Int?>(null) }
    var selectedTrayIndex by remember { mutableStateOf<Int?>(null) }
    var dragPointerInRoot by remember { mutableStateOf(Offset.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var bombHoverPos by remember { mutableStateOf<GridPos?>(null) }

    val fingerLiftPx = with(density) { 82.dp.toPx() }
    val mode = snapshot.config.mode
    val accentColor = when (mode) {
        GameMode.BOSS -> CrimsonBoss
        GameMode.SURVIVAL -> NeonCyan
        GameMode.STANDARD -> SolarGold
    }

    // Auto-clear boss attack banner after 2.2s
    LaunchedEffect(snapshot.lastBossBanner) {
        if (snapshot.lastBossBanner != null) {
            delay(2200L)
            gameViewModel.dismissBossBanner()
        }
    }

    BackHandler {
        when (snapshot.status) {
            PlayStatus.ACTIVE -> gameViewModel.pauseGame()
            PlayStatus.PAUSED -> gameViewModel.resumeGame()
            else -> {
                onDismissUnlocks()
                onExitToHome()
            }
        }
    }

    fun pointerToAnchor(pointerRoot: Offset, trayIdx: Int): GridPos? {
        val piece = snapshot.tray.getOrNull(trayIdx) ?: return null
        if (boardBoundsInRoot.width <= 0f || boardBoundsInRoot.height <= 0f) return null
        val boardPx = minOf(boardBoundsInRoot.width, boardBoundsInRoot.height)
        val innerPad = boardPx * 0.032f
        val gridPx = boardPx - innerPad * 2f
        val cellPx = gridPx / GRID_SIZE
        val gridLeft = boardBoundsInRoot.left + (boardBoundsInRoot.width - boardPx) / 2f + innerPad
        val gridTop = boardBoundsInRoot.top + (boardBoundsInRoot.height - boardPx) / 2f + innerPad

        val lifted = Offset(pointerRoot.x, pointerRoot.y - fingerLiftPx)
        val colFloat = (lifted.x - gridLeft) / cellPx - piece.width / 2f
        val rowFloat = (lifted.y - gridTop) / cellPx - piece.height / 2f
        val anchorCol = colFloat.roundToInt()
        val anchorRow = rowFloat.roundToInt()
        if (anchorRow < -1 || anchorRow >= GRID_SIZE + 1 || anchorCol < -1 || anchorCol >= GRID_SIZE + 1) {
            return null
        }
        return GridPos(anchorRow, anchorCol)
    }

    fun boardTapToCell(localOffset: Offset, boxWidth: Float, boxHeight: Float): GridPos? {
        val boardPx = minOf(boxWidth, boxHeight)
        if (boardPx <= 0f) return null
        val innerPad = boardPx * 0.032f
        val gridPx = boardPx - innerPad * 2f
        val cellPx = gridPx / GRID_SIZE
        val gridLeft = (boxWidth - boardPx) / 2f + innerPad
        val gridTop = (boxHeight - boardPx) / 2f + innerPad
        val col = ((localOffset.x - gridLeft) / cellPx).toInt()
        val row = ((localOffset.y - gridTop) / cellPx).toInt()
        return if (row in 0 until GRID_SIZE && col in 0 until GRID_SIZE) GridPos(row, col) else null
    }

    val hoverAnchor = draggingTrayIndex?.let { pointerToAnchor(dragPointerInRoot, it) }
    val hoverPiece = draggingTrayIndex?.let { snapshot.tray.getOrNull(it) }
    val hoverValid = if (draggingTrayIndex != null && hoverAnchor != null) {
        gameViewModel.canPlace(draggingTrayIndex!!, hoverAnchor.row, hoverAnchor.col)
    } else false
    val (previewRows, previewCols) = if (draggingTrayIndex != null && hoverAnchor != null && hoverValid) {
        gameViewModel.previewClearingLines(draggingTrayIndex!!, hoverAnchor.row, hoverAnchor.col)
    } else emptySet<Int>() to emptySet()

    val bgGradient = when (mode) {
        GameMode.BOSS -> Brush.verticalGradient(listOf(Color(0xFF2B0E24), Color(0xFF150B29), AbyssIndigo))
        GameMode.SURVIVAL -> Brush.verticalGradient(listOf(Color(0xFF0A2945), Color(0xFF0E173A), AbyssIndigo))
        GameMode.STANDARD -> Brush.verticalGradient(listOf(DeepTwilight, Color(0xFF161C48), AbyssIndigo))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient)
            .onGloballyPositioned { coords ->
                rootOrigin = coords.boundsInRoot().topLeft
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Game Header
            GameHeaderBar(
                snapshot = snapshot,
                accentColor = accentColor,
                onPause = { gameViewModel.pauseGame() }
            )

            Spacer(Modifier.height(8.dp))

            // Boss / Survival / Standard dynamic status strip
            ModeStatusPanel(snapshot = snapshot)

            Spacer(Modifier.height(6.dp))

            // Boss attack toast banner
            AnimatedVisibility(
                visible = snapshot.lastBossBanner != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonBoss.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, CrimsonBoss),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Text(
                        text = snapshot.lastBossBanner.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 12.dp)
                    )
                }
            }

            // Centerpiece 3D Block Board Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .onGloballyPositioned { coords ->
                            boardBoundsInRoot = coords.boundsInRoot()
                        }
                        .pointerInput(snapshot.bombArmed, selectedTrayIndex, snapshot.status) {
                            detectTapGestures { offset ->
                                val cell = boardTapToCell(offset, size.width.toFloat(), size.height.toFloat())
                                    ?: return@detectTapGestures
                                if (snapshot.bombArmed) {
                                    bombHoverPos = cell
                                    gameViewModel.detonateBombAt(cell.row, cell.col)
                                    bombHoverPos = null
                                    if (gameViewModel.hapticsEnabled) {
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    }
                                } else if (selectedTrayIndex != null) {
                                    val idx = selectedTrayIndex!!
                                    val piece = snapshot.tray.getOrNull(idx)
                                    if (piece != null) {
                                        val r = (cell.row - piece.height / 2).coerceIn(0, GRID_SIZE - 1)
                                        val c = (cell.col - piece.width / 2).coerceIn(0, GRID_SIZE - 1)
                                        if (gameViewModel.placePiece(idx, r, c)) {
                                            selectedTrayIndex = null
                                            if (gameViewModel.hapticsEnabled) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .testTag("game_board_canvas")
                ) {
                    BlockBoardCanvas(
                        snapshot = snapshot,
                        hoverAnchor = hoverAnchor,
                        hoverPiece = hoverPiece,
                        hoverValid = hoverValid,
                        previewRows = previewRows,
                        previewCols = previewCols,
                        bombHover = bombHoverPos,
                        accentColor = accentColor
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Ascent Bomb Power-Up Charge + Hint Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            snapshot.bombArmed -> "Tap any tile to blast 3×3!"
                            selectedTrayIndex != null -> "Tap board to place or drag piece"
                            else -> "Drag blocks onto the 3D board"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (snapshot.bombArmed) SolarGold else TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(10.dp))
                val bombReady = snapshot.bombCharge >= 100
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        snapshot.bombArmed -> CrimsonBoss
                        bombReady -> SolarGold
                        else -> ElevatedPlinth
                    },
                    border = BorderStroke(
                        1.5.dp,
                        if (bombReady) Color.White.copy(alpha = 0.65f) else OutlineGlow.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(enabled = bombReady) { gameViewModel.toggleBombArmed() }
                        .testTag("ascent_bomb_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Ascent Bomb power-up",
                            tint = if (bombReady && !snapshot.bombArmed) OnBrightAccent else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (snapshot.bombArmed) "ARMED" else if (bombReady) "BOMB" else "${snapshot.bombCharge}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (bombReady && !snapshot.bombArmed) OnBrightAccent else Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom 3-Slot Draggable Piece Tray
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MidnightSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    snapshot.tray.forEachIndexed { idx, piece ->
                        val isDragged = draggingTrayIndex == idx
                        val isSelected = selectedTrayIndex == idx
                        var slotOrigin by remember { mutableStateOf(Offset.Zero) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (isSelected) NeonCyan.copy(alpha = 0.16f)
                                    else Color(0xFF0E1535).copy(alpha = 0.8f)
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) NeonCyan else OutlineGlow.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .onGloballyPositioned { coords ->
                                    slotOrigin = coords.boundsInRoot().topLeft
                                }
                                .pointerInput(piece?.slotId, snapshot.status, snapshot.bombArmed) {
                                    if (piece == null || snapshot.status != PlayStatus.ACTIVE) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            selectedTrayIndex = null
                                            draggingTrayIndex = idx
                                            dragPointerInRoot = slotOrigin + startOffset
                                            gameViewModel.soundEngine.playPickup()
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            dragPointerInRoot = slotOrigin + change.position
                                        },
                                        onDragEnd = {
                                            val anchor = pointerToAnchor(dragPointerInRoot, idx)
                                            if (anchor != null && gameViewModel.placePiece(idx, anchor.row, anchor.col)) {
                                                if (gameViewModel.hapticsEnabled) {
                                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                                }
                                            }
                                            draggingTrayIndex = null
                                        },
                                        onDragCancel = {
                                            draggingTrayIndex = null
                                        }
                                    )
                                }
                                .clickable(enabled = piece != null && snapshot.status == PlayStatus.ACTIVE) {
                                    selectedTrayIndex = if (selectedTrayIndex == idx) null else idx
                                    gameViewModel.soundEngine.playPickup()
                                }
                                .testTag("tray_slot_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != null) {
                                MiniPieceCanvas(
                                    piece = piece,
                                    alpha = if (isDragged) 0.25f else 1f,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
        }

        // Floating dragged 3D piece above user's finger for razor-sharp visibility!
        val activeDragIdx = draggingTrayIndex
        val activeDragPiece = activeDragIdx?.let { snapshot.tray.getOrNull(it) }
        if (activeDragPiece != null) {
            val floatSizePx = with(density) { 108.dp.toPx() }
            val drawOffset = Offset(
                x = dragPointerInRoot.x - rootOrigin.x - floatSizePx / 2f,
                y = dragPointerInRoot.y - rootOrigin.y - fingerLiftPx - floatSizePx / 2f
            )
            MiniPieceCanvas(
                piece = activeDragPiece,
                alpha = 0.96f,
                modifier = Modifier
                    .offset { IntOffset(drawOffset.x.roundToInt(), drawOffset.y.roundToInt()) }
                    .size(108.dp)
            )
        }

        // Modals for Pause / Victory / Game Over
        when (snapshot.status) {
            PlayStatus.PAUSED -> PauseOverlay(
                levelTitle = snapshot.config.title,
                onResume = { gameViewModel.resumeGame() },
                onRestart = { gameViewModel.restartLevel() },
                onExit = {
                    onDismissUnlocks()
                    onExitToHome()
                }
            )
            PlayStatus.VICTORY -> ResultOverlay(
                won = true,
                snapshot = snapshot,
                recentUnlocks = recentUnlocks,
                onNextLevel = {
                    onDismissUnlocks()
                    onPlayNextLevel(snapshot.config.level + 1)
                },
                onReplay = {
                    onDismissUnlocks()
                    gameViewModel.restartLevel()
                },
                onHome = {
                    onDismissUnlocks()
                    onExitToHome()
                }
            )
            PlayStatus.GAME_OVER -> ResultOverlay(
                won = false,
                snapshot = snapshot,
                recentUnlocks = recentUnlocks,
                onNextLevel = {},
                onReplay = {
                    onDismissUnlocks()
                    gameViewModel.restartLevel()
                },
                onHome = {
                    onDismissUnlocks()
                    onExitToHome()
                }
            )
            PlayStatus.ACTIVE -> Unit
        }
    }
}

@Composable
private fun GameHeaderBar(
    snapshot: GameSnapshot,
    accentColor: Color,
    onPause: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onPause,
            modifier = Modifier
                .clip(CircleShape)
                .background(MidnightSurface)
                .border(1.dp, OutlineGlow.copy(alpha = 0.5f), CircleShape)
                .testTag("pause_game_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Pause,
                contentDescription = "Pause game",
                tint = TextPrimary
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = snapshot.config.title,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor
            )
            Text(
                text = "${snapshot.score} pts",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (snapshot.combo >= 2) SolarGold else MidnightSurface,
            border = BorderStroke(1.dp, if (snapshot.combo >= 2) Color.White else OutlineGlow.copy(alpha = 0.45f))
        ) {
            Text(
                text = if (snapshot.combo >= 2) "${snapshot.combo}x!" else "M:${snapshot.movesMade}",
                style = MaterialTheme.typography.labelMedium,
                color = if (snapshot.combo >= 2) OnBrightAccent else TextSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun ModeStatusPanel(snapshot: GameSnapshot) {
    when (snapshot.config.mode) {
        GameMode.BOSS -> {
            val maxHp = snapshot.config.bossMaxHp.coerceAtLeast(1)
            val hpFrac = (snapshot.bossHp.toFloat() / maxHp).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF39122B),
                border = BorderStroke(1.5.dp, CrimsonBoss.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Whatshot,
                                contentDescription = null,
                                tint = CrimsonBoss,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = snapshot.config.bossType?.title ?: "Boss",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "${snapshot.bossHp} / $maxHp HP  ·  Atk in ${snapshot.movesUntilBossAttack}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SolarGold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { hpFrac },
                        color = CrimsonBoss,
                        trackColor = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }
        }
        GameMode.SURVIVAL -> {
            val maxSec = snapshot.config.survivalSeconds.coerceAtLeast(1).toFloat()
            val secLeft = snapshot.survivalTimeLeftSec.toInt()
            val urgent = secLeft <= 15
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (urgent) Color(0xFF4F132A) else Color(0xFF0C314E),
                border = BorderStroke(1.5.dp, if (urgent) CrimsonBoss else NeonCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (urgent) CrimsonBoss else NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "TIMED SURVIVAL",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "${secLeft}s",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (urgent) CrimsonBoss else SolarGold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (snapshot.survivalTimeLeftSec / maxSec).coerceIn(0f, 1f) },
                        color = if (urgent) CrimsonBoss else NeonCyan,
                        trackColor = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }
        }
        GameMode.STANDARD -> {
            val scoreFrac = (snapshot.score.toFloat() / snapshot.config.targetScore.coerceAtLeast(1)).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightSurface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, OutlineGlow.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Goal: ${snapshot.score} / ${snapshot.config.targetScore}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Diamond,
                                contentDescription = "Gems collected",
                                tint = if (snapshot.gemsCollected >= snapshot.config.targetGems) EmeraldMint else NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${snapshot.gemsCollected}/${snapshot.config.targetGems}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (snapshot.gemsCollected >= snapshot.config.targetGems) EmeraldMint else SolarGold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { scoreFrac },
                        color = EmeraldMint,
                        trackColor = Color.Black.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    levelTitle: String,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CardSlate,
            border = BorderStroke(1.5.dp, OutlineGlow),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Paused",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = levelTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = OnBrightAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_game_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Resume", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = SolarGold)
                    Spacer(Modifier.width(6.dp))
                    Text("Restart Level", color = SolarGold)
                }
                OutlinedButton(
                    onClick = onExit,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Home, null, tint = TextSecondary)
                    Spacer(Modifier.width(6.dp))
                    Text("Back to Map", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ResultOverlay(
    won: Boolean,
    snapshot: GameSnapshot,
    recentUnlocks: List<AchievementDef>,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CardSlate,
            border = BorderStroke(2.dp, if (won) SolarGold else CrimsonBoss),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (won) Icons.Rounded.Shield else Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (won) SolarGold else CrimsonBoss,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = when {
                        won && snapshot.config.mode == GameMode.BOSS -> "BOSS DEFEATED!"
                        won && snapshot.config.mode == GameMode.SURVIVAL -> "TIME'S UP!"
                        won -> "LEVEL CLEAR!"
                        else -> "OUT OF MOVES"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (won) SolarGold else CrimsonBoss,
                    textAlign = TextAlign.Center
                )
                if (won) {
                    StarRow(stars = snapshot.starsEarned, starSize = 32.dp)
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniResultStat("Score", snapshot.score.toString(), NeonCyan)
                    MiniResultStat("Lines", snapshot.linesCleared.toString(), EmeraldMint)
                    MiniResultStat("Max Combo", "${snapshot.maxCombo}x", SolarGold)
                }

                if (recentUnlocks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SolarGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SolarGold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Badge Unlocked: ${recentUnlocks.joinToString { it.title }}",
                            style = MaterialTheme.typography.labelLarge,
                            color = SolarGold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                if (won && snapshot.config.mode != GameMode.SURVIVAL) {
                    Button(
                        onClick = onNextLevel,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = OnBrightAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("next_level_button")
                    ) {
                        Text("Next Level ${snapshot.config.level + 1}", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    Button(
                        onClick = onReplay,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = OnBrightAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("retry_level_button")
                    ) {
                        Text(if (won) "Play Again" else "Retry", style = MaterialTheme.typography.titleMedium)
                    }
                }

                OutlinedButton(
                    onClick = onHome,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("result_home_button")
                ) {
                    Text("Ascent Map", color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun MiniResultStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
