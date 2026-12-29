package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.game.CellState
import com.example.game.CellType
import com.example.game.GRID_SIZE
import com.example.game.GameSnapshot
import com.example.game.GridPos
import com.example.game.PieceShape
import com.example.ui.theme.CrimsonBoss
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import kotlin.math.cos
import kotlin.math.sin

fun DrawScope.draw3DCube(
    topLeft: Offset,
    cellSize: Float,
    base: Color,
    highlight: Color,
    shade: Color,
    alpha: Float = 1f,
    scale: Float = 1f,
    flash: Float = 0f,
    depthRatio: Float = 0.14f,
    cellType: CellType = CellType.NORMAL,
    hp: Int = 1,
    countdown: Int = 0
) {
    val gap = cellSize * 0.06f
    val rawSize = (cellSize - gap * 2f) * scale
    val cx = topLeft.x + cellSize / 2f
    val cy = topLeft.y + cellSize / 2f
    val x = cx - rawSize / 2f
    val y = cy - rawSize / 2f
    val r = rawSize * 0.18f
    val depth = rawSize * depthRatio

    // 1. Contact shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.32f * alpha),
        topLeft = Offset(x + depth * 0.25f, y + depth * 1.15f),
        size = Size(rawSize, rawSize * 0.94f),
        cornerRadius = CornerRadius(r, r)
    )

    // 2. Extruded lower 3D front face (gives tactile raised height!)
    drawRoundRect(
        color = shade.copy(alpha = alpha),
        topLeft = Offset(x, y + depth * 0.62f),
        size = Size(rawSize, rawSize - depth * 0.2f),
        cornerRadius = CornerRadius(r, r)
    )

    // 3. Top main glossy face
    val topRectSize = Size(rawSize, rawSize - depth * 0.65f)
    val faceBrush = Brush.linearGradient(
        colors = listOf(highlight.copy(alpha = alpha), base.copy(alpha = alpha), shade.copy(alpha = alpha)),
        start = Offset(x, y),
        end = Offset(x + rawSize, y + topRectSize.height)
    )
    drawRoundRect(
        brush = faceBrush,
        topLeft = Offset(x, y),
        size = topRectSize,
        cornerRadius = CornerRadius(r, r)
    )

    // 4. Inner raised bevel plate
    val pad = rawSize * 0.11f
    drawRoundRect(
        color = Color.White.copy(alpha = 0.17f * alpha),
        topLeft = Offset(x + pad, y + pad * 0.85f),
        size = Size(rawSize - pad * 2f, topRectSize.height - pad * 1.7f),
        cornerRadius = CornerRadius(r * 0.65f, r * 0.65f)
    )

    // 5. Diagonal glass specular glint on top-left corner
    val glint = Path().apply {
        moveTo(x + r * 0.8f, y + rawSize * 0.08f)
        lineTo(x + rawSize * 0.52f, y + rawSize * 0.08f)
        lineTo(x + rawSize * 0.12f, y + rawSize * 0.42f)
        lineTo(x + rawSize * 0.08f, y + rawSize * 0.22f)
        close()
    }
    drawPath(glint, color = Color.White.copy(alpha = 0.34f * alpha))

    // 6. Crisp rim highlight
    drawRoundRect(
        color = Color.White.copy(alpha = 0.26f * alpha),
        topLeft = Offset(x + 1f, y + 1f),
        size = Size(topRectSize.width - 2f, topRectSize.height - 2f),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = 1.4f)
    )

    // 7. Special block iconography
    when (cellType) {
        CellType.GEM -> {
            val gcx = x + rawSize / 2f
            val gcy = y + topRectSize.height / 2f
            val gw = rawSize * 0.24f
            val gh = topRectSize.height * 0.30f
            val diamond = Path().apply {
                moveTo(gcx, gcy - gh)
                lineTo(gcx + gw, gcy)
                lineTo(gcx, gcy + gh)
                lineTo(gcx - gw, gcy)
                close()
            }
            drawPath(diamond, color = Color.White.copy(alpha = 0.92f * alpha))
            drawPath(
                diamond,
                color = SolarGold.copy(alpha = alpha),
                style = Stroke(width = rawSize * 0.055f)
            )
            drawCircle(
                color = NeonCyan.copy(alpha = 0.9f * alpha),
                radius = gw * 0.36f,
                center = Offset(gcx, gcy)
            )
        }
        CellType.ICE -> {
            // Frost diagonal cracks
            drawLine(
                color = Color.White.copy(alpha = 0.85f * alpha),
                start = Offset(x + rawSize * 0.2f, y + rawSize * 0.2f),
                end = Offset(x + rawSize * 0.72f, y + topRectSize.height * 0.68f),
                strokeWidth = if (hp == 1) 3.2f else 2f
            )
            if (hp == 1) {
                drawLine(
                    color = Color.White.copy(alpha = 0.95f * alpha),
                    start = Offset(x + rawSize * 0.76f, y + rawSize * 0.22f),
                    end = Offset(x + rawSize * 0.28f, y + topRectSize.height * 0.78f),
                    strokeWidth = 3f
                )
            }
        }
        CellType.SHIELD -> {
            // Metallic armored corner rivets & shield stroke
            val shieldStroke = if (hp >= 2) SolarGold else Color(0xFFB3A9D8)
            drawRoundRect(
                color = shieldStroke.copy(alpha = 0.9f * alpha),
                topLeft = Offset(x + rawSize * 0.16f, y + topRectSize.height * 0.16f),
                size = Size(rawSize * 0.68f, topRectSize.height * 0.68f),
                cornerRadius = CornerRadius(r * 0.45f, r * 0.45f),
                style = Stroke(width = rawSize * 0.07f)
            )
            drawCircle(
                color = shieldStroke.copy(alpha = alpha),
                radius = rawSize * 0.09f,
                center = Offset(x + rawSize * 0.5f, y + topRectSize.height * 0.5f)
            )
        }
        CellType.EMBER -> {
            drawCircle(
                color = SolarGold.copy(alpha = 0.95f * alpha),
                radius = rawSize * 0.26f,
                center = Offset(x + rawSize / 2f, y + topRectSize.height / 2f)
            )
            drawContext.canvas.nativeCanvas.apply {
                val p = Paint().apply {
                    color = Color(0xFF3A0600).toArgb()
                    textSize = rawSize * 0.42f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                val baseline = y + topRectSize.height / 2f - (p.descent() + p.ascent()) / 2f
                drawText(countdown.coerceAtLeast(1).toString(), x + rawSize / 2f, baseline, p)
            }
        }
        CellType.NORMAL -> Unit
    }

    if (flash > 0f) {
        drawRoundRect(
            color = Color.White.copy(alpha = (flash * 0.65f).coerceIn(0f, 1f)),
            topLeft = Offset(x, y),
            size = topRectSize,
            cornerRadius = CornerRadius(r, r)
        )
    }
}

@Composable
fun BlockBoardCanvas(
    snapshot: GameSnapshot,
    hoverAnchor: GridPos?,
    hoverPiece: PieceShape?,
    hoverValid: Boolean,
    previewRows: Set<Int>,
    previewCols: Set<Int>,
    bombHover: GridPos?,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val boardPx = minOf(size.width, size.height)
        val shakeX = if (snapshot.shakeIntensity > 0f) {
            sin(snapshot.shakeIntensity * 42f) * snapshot.shakeIntensity * 9f
        } else 0f
        val shakeY = if (snapshot.shakeIntensity > 0f) {
            cos(snapshot.shakeIntensity * 37f) * snapshot.shakeIntensity * 6f
        } else 0f

        val boardLeft = (size.width - boardPx) / 2f + shakeX
        val boardTop = (size.height - boardPx) / 2f + shakeY
        val innerPad = boardPx * 0.032f
        val gridPx = boardPx - innerPad * 2f
        val cellPx = gridPx / GRID_SIZE
        val deckCorner = CornerRadius(boardPx * 0.06f, boardPx * 0.06f)

        // Thick 3D floating board deck plinth
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(boardLeft + 2f, boardTop + boardPx * 0.045f),
            size = Size(boardPx, boardPx),
            cornerRadius = deckCorner
        )
        drawRoundRect(
            color = Color(0xFF0A1030),
            topLeft = Offset(boardLeft, boardTop + boardPx * 0.022f),
            size = Size(boardPx, boardPx),
            cornerRadius = deckCorner
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1A2557), Color(0xFF10173A))
            ),
            topLeft = Offset(boardLeft, boardTop),
            size = Size(boardPx, boardPx),
            cornerRadius = deckCorner
        )
        drawRoundRect(
            color = accentColor.copy(alpha = 0.42f),
            topLeft = Offset(boardLeft, boardTop),
            size = Size(boardPx, boardPx),
            cornerRadius = deckCorner,
            style = Stroke(width = 3f)
        )

        val gridLeft = boardLeft + innerPad
        val gridTop = boardTop + innerPad

        // Draw recessed 3D empty wells
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                val cellX = gridLeft + c * cellPx
                val cellY = gridTop + r * cellPx
                val gap = cellPx * 0.07f
                val isPreviewClear = r in previewRows || c in previewCols
                val isBombArea = bombHover != null &&
                    kotlin.math.abs(r - bombHover.row) <= 1 &&
                    kotlin.math.abs(c - bombHover.col) <= 1

                drawRoundRect(
                    color = Color(0xFF0B112D),
                    topLeft = Offset(cellX + gap, cellY + gap),
                    size = Size(cellPx - gap * 2f, cellPx - gap * 2f),
                    cornerRadius = CornerRadius(cellPx * 0.16f, cellPx * 0.16f)
                )
                if (isPreviewClear) {
                    drawRoundRect(
                        color = SolarGold.copy(alpha = 0.25f),
                        topLeft = Offset(cellX + gap, cellY + gap),
                        size = Size(cellPx - gap * 2f, cellPx - gap * 2f),
                        cornerRadius = CornerRadius(cellPx * 0.16f, cellPx * 0.16f)
                    )
                }
                if (isBombArea) {
                    drawRoundRect(
                        color = CrimsonBoss.copy(alpha = 0.36f),
                        topLeft = Offset(cellX + gap, cellY + gap),
                        size = Size(cellPx - gap * 2f, cellPx - gap * 2f),
                        cornerRadius = CornerRadius(cellPx * 0.16f, cellPx * 0.16f),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }

        // Draw placed 3D blocks
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                val cell = snapshot.board[r][c] ?: continue
                val willBlast = r in previewRows || c in previewCols
                draw3DCube(
                    topLeft = Offset(gridLeft + c * cellPx, gridTop + r * cellPx),
                    cellSize = cellPx,
                    base = if (willBlast) SolarGold else cell.displayBase,
                    highlight = if (willBlast) Color(0xFFFFF4B8) else cell.displayHighlight,
                    shade = if (willBlast) Color(0xFFD68900) else cell.displayShade,
                    scale = cell.scale,
                    flash = cell.flash,
                    cellType = cell.type,
                    hp = cell.hp,
                    countdown = cell.countdown
                )
            }
        }

        // Draw hover ghost preview while dragging
        if (hoverAnchor != null && hoverPiece != null) {
            for (offset in hoverPiece.cells) {
                val r = hoverAnchor.row + offset.row
                val c = hoverAnchor.col + offset.col
                if (r in 0 until GRID_SIZE && c in 0 until GRID_SIZE) {
                    draw3DCube(
                        topLeft = Offset(gridLeft + c * cellPx, gridTop + r * cellPx),
                        cellSize = cellPx,
                        base = if (hoverValid) hoverPiece.color.base else CrimsonBoss,
                        highlight = if (hoverValid) hoverPiece.color.highlight else Color(0xFFFF8EA8),
                        shade = if (hoverValid) hoverPiece.color.shade else Color(0xFF8C0025),
                        alpha = if (hoverValid) 0.62f else 0.35f,
                        depthRatio = 0.08f
                    )
                }
            }
        }

        // Clearing line energy flash beams
        for (flash in snapshot.clearingFlashes) {
            val alpha = (flash.life * 0.72f).coerceIn(0f, 1f)
            if (flash.row != null) {
                drawRoundRect(
                    color = flash.color.copy(alpha = alpha),
                    topLeft = Offset(gridLeft, gridTop + flash.row * cellPx),
                    size = Size(gridPx, cellPx),
                    cornerRadius = CornerRadius(cellPx * 0.2f, cellPx * 0.2f)
                )
            }
            if (flash.col != null) {
                drawRoundRect(
                    color = flash.color.copy(alpha = alpha),
                    topLeft = Offset(gridLeft + flash.col * cellPx, gridTop),
                    size = Size(cellPx, gridPx),
                    cornerRadius = CornerRadius(cellPx * 0.2f, cellPx * 0.2f)
                )
            }
        }

        // Flying 3D cube shard particles
        for (p in snapshot.particles) {
            val px = gridLeft + p.x * cellPx
            val py = gridTop + p.y * cellPx
            val ps = p.size * cellPx * p.life.coerceAtLeast(0.25f)
            rotate(degrees = p.rotation, pivot = Offset(px, py)) {
                drawRoundRect(
                    color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                    topLeft = Offset(px - ps / 2f, py - ps / 2f),
                    size = Size(ps, ps),
                    cornerRadius = CornerRadius(ps * 0.2f, ps * 0.2f)
                )
            }
        }

        // Crisp floating score & combo popups
        for (ft in snapshot.floatingTexts) {
            val fx = gridLeft + ft.x * cellPx
            val fy = gridTop + ft.y * cellPx
            val alpha = (ft.life * 1.4f).coerceIn(0f, 1f)
            drawContext.canvas.nativeCanvas.apply {
                val strokePaint = Paint().apply {
                    color = Color.Black.copy(alpha = alpha * 0.8f).toArgb()
                    textSize = cellPx * 0.44f * ft.scale
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    style = Paint.Style.STROKE
                    strokeWidth = 7f
                    isAntiAlias = true
                }
                val fillPaint = Paint().apply {
                    color = ft.color.copy(alpha = alpha).toArgb()
                    textSize = cellPx * 0.44f * ft.scale
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                drawText(ft.text, fx, fy, strokePaint)
                drawText(ft.text, fx, fy, fillPaint)
            }
        }
    }
}

@Composable
fun MiniPieceCanvas(
    piece: PieceShape,
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    Canvas(modifier = modifier) {
        val maxDim = maxOf(piece.width, piece.height, 3).toFloat()
        val cellSize = minOf(size.width, size.height) / maxDim
        val drawW = piece.width * cellSize
        val drawH = piece.height * cellSize
        val startX = (size.width - drawW) / 2f
        val startY = (size.height - drawH) / 2f
        for (cell in piece.cells) {
            draw3DCube(
                topLeft = Offset(startX + cell.col * cellSize, startY + cell.row * cellSize),
                cellSize = cellSize,
                base = piece.color.base,
                highlight = piece.color.highlight,
                shade = piece.color.shade,
                alpha = alpha,
                depthRatio = 0.14f
            )
        }
    }
}
