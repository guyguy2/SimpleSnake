package com.happypuppy.simplesnake.core

/**
 * Pure-Kotlin simulation contract for Simple Snake.
 * Free of any Android or libGDX dependencies for deterministic JVM testing.
 */
interface SnakeSimulation {
    val gridWidth: Int
    val gridHeight: Int
    val phase: GamePhase
    val difficulty: Difficulty
    val wallMode: WallMode
    val score: Int
    val highScore: Int
    val bestLength: Int
    val foodsEaten: Int
    val speedLevel: Int
    val stepsPerSec: Float
    val direction: Direction
    val segments: List<GridPoint>
    val previousSegments: List<GridPoint>
    val stepProgress: Float
    val food: GridPoint?
    val bonusFood: BonusFoodState?
    val isVictory: Boolean

    fun startNewGame(
        difficulty: Difficulty = Difficulty.NORMAL,
        wallMode: WallMode = WallMode.SOLID,
    )

    fun queueDirection(direction: Direction)

    fun stepFrame(dtSeconds: Float)

    fun pause()

    fun resume()

    fun resetToReady()

    fun setSummaryStats(highScore: Int, bestLength: Int)

    fun drainEvents(out: MutableList<SimEvent>)
}
