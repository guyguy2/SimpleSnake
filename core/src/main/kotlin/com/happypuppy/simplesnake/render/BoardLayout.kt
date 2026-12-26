package com.happypuppy.simplesnake.render

import com.happypuppy.simplesnake.core.SnakeEngine
import kotlin.math.min

/**
 * Framed playfield bounds in libGDX Y-up virtual world coordinates.
 * Maps top-left core grid coordinates (gx, gy) to Y-up screen/world coordinates.
 */
data class BoardLayout(
    val originX: Float,
    val originY: Float,
    val cellSize: Float,
    val boardWidth: Float,
    val boardHeight: Float,
    val gridWidth: Int,
    val gridHeight: Int,
) {
    fun cellLeftX(gx: Int): Float = originX + gx * cellSize

    fun cellBottomY(gy: Int): Float = originY + (gridHeight - 1 - gy) * cellSize

    fun cellCenterX(gx: Int): Float = originX + (gx + 0.5f) * cellSize

    fun cellCenterY(gy: Int): Float = originY + (gridHeight - 0.5f - gy) * cellSize
}

object BoardLayoutCalculator {
    const val TOP_HUD_HEIGHT = 72f
    const val HUD_BOARD_GAP = 12f
    const val SIDE_PADDING = 12f
    const val BOTTOM_PADDING = 12f

    fun compute(
        worldW: Float,
        worldH: Float,
        safeTop: Float,
        safeBottom: Float,
        dpadReserve: Float,
        gridW: Int = SnakeEngine.DEFAULT_GRID_WIDTH,
        gridH: Int = SnakeEngine.DEFAULT_GRID_HEIGHT,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
    ): BoardLayout {
        val topLimit = worldH - safeTop - TOP_HUD_HEIGHT - HUD_BOARD_GAP
        val bottomLimit = safeBottom + dpadReserve + BOTTOM_PADDING
        val leftLimit = safeLeft.coerceAtLeast(0f) + SIDE_PADDING
        val rightLimit = worldW - safeRight.coerceAtLeast(0f) - SIDE_PADDING
        val availW = (rightLimit - leftLimit).coerceAtLeast(120f)
        val availH = (topLimit - bottomLimit).coerceAtLeast(180f)

        val cellSize = min(availW / gridW.toFloat(), availH / gridH.toFloat())
        val boardWidth = cellSize * gridW
        val boardHeight = cellSize * gridH
        val originX = leftLimit + (availW - boardWidth) * 0.5f
        val originY = bottomLimit + (availH - boardHeight) * 0.5f

        return BoardLayout(
            originX = originX,
            originY = originY,
            cellSize = cellSize,
            boardWidth = boardWidth,
            boardHeight = boardHeight,
            gridWidth = gridW,
            gridHeight = gridH,
        )
    }
}
