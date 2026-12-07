package com.happypuppy.simplesnake.core

data class GridPoint(
    val x: Int,
    val y: Int,
)

enum class Direction(val dx: Int, val dy: Int) {
    NONE(0, 0),
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: Direction): Boolean = when (this) {
        UP -> other == DOWN
        DOWN -> other == UP
        LEFT -> other == RIGHT
        RIGHT -> other == LEFT
        NONE -> false
    }
}

enum class Difficulty(
    val id: Int,
    val displayName: String,
    val baseStepsPerSec: Float,
    val maxStepsPerSec: Float,
    val speedStepDelta: Float,
    val foodPoints: Int,
    val bonusPoints: Int,
    val bonusDurationSec: Float,
) {
    EASY(
        id = 0,
        displayName = "Easy",
        baseStepsPerSec = 6.2f,
        maxStepsPerSec = 10.4f,
        speedStepDelta = 0.35f,
        foodPoints = 10,
        bonusPoints = 40,
        bonusDurationSec = 8.5f,
    ),
    NORMAL(
        id = 1,
        displayName = "Normal",
        baseStepsPerSec = 8.2f,
        maxStepsPerSec = 13.6f,
        speedStepDelta = 0.45f,
        foodPoints = 15,
        bonusPoints = 60,
        bonusDurationSec = 7.5f,
    ),
    HARD(
        id = 2,
        displayName = "Hard",
        baseStepsPerSec = 10.6f,
        maxStepsPerSec = 16.8f,
        speedStepDelta = 0.55f,
        foodPoints = 20,
        bonusPoints = 85,
        bonusDurationSec = 6.5f,
    );

    fun next(): Difficulty = when (this) {
        EASY -> NORMAL
        NORMAL -> HARD
        HARD -> EASY
    }

    companion object {
        fun fromId(id: Int): Difficulty = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class WallMode(val id: Int, val displayName: String) {
    SOLID(0, "Solid"),
    WRAP(1, "Wrap");

    fun toggle(): WallMode = if (this == SOLID) WRAP else SOLID

    companion object {
        fun fromId(id: Int): WallMode = entries.firstOrNull { it.id == id } ?: SOLID
    }
}

enum class ControlMode(val id: Int, val displayName: String) {
    SWIPE(0, "Swipe"),
    DPAD(1, "D-Pad");

    fun toggle(): ControlMode = if (this == SWIPE) DPAD else SWIPE

    companion object {
        fun fromId(id: Int): ControlMode = entries.firstOrNull { it.id == id } ?: SWIPE
    }
}

enum class SnakeStyle(val id: Int, val displayName: String, val subtitle: String) {
    CLASSIC(0, "Classic", "Clean emerald snake"),
    PIXEL(1, "Pixel", "Retro 8-bit square blocks"),
    NEON(2, "Neon", "Glowing cyan ribbon"),
    CYBER(3, "Cyber", "16-bit armored serpent");

    fun next(): SnakeStyle = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: Int): SnakeStyle = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class FoodStyle(val id: Int, val displayName: String, val subtitle: String) {
    APPLE(0, "Apple", "Classic red apple"),
    CHERRY(1, "Cherry", "Retro twin cherries"),
    GEM(2, "Gem", "Faceted arcade crystal"),
    ORB(3, "Orb", "Glowing coral energy orb"),
    PLASMA(4, "Plasma", "16-bit plasma apple");

    fun next(): FoodStyle = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: Int): FoodStyle = entries.firstOrNull { it.id == id } ?: APPLE
    }
}

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    GAME_OVER,
}

data class BonusFoodState(
    val position: GridPoint,
    val remainingSec: Float,
    val totalSec: Float,
    val points: Int,
) {
    val fractionRemaining: Float
        get() = if (totalSec > 0f) (remainingSec / totalSec).coerceIn(0f, 1f) else 0f
}

sealed interface SimEvent {
    data class DirectionChanged(val direction: Direction) : SimEvent
    data class FoodEaten(
        val position: GridPoint,
        val points: Int,
        val newLength: Int,
    ) : SimEvent
    data class BonusSpawned(
        val position: GridPoint,
        val durationSec: Float,
    ) : SimEvent
    data class BonusEaten(
        val position: GridPoint,
        val points: Int,
        val newLength: Int,
    ) : SimEvent
    data class BonusExpired(val position: GridPoint) : SimEvent
    data class SpeedIncreased(
        val speedLevel: Int,
        val stepsPerSec: Float,
    ) : SimEvent
    data class WrappedEdge(
        val from: GridPoint,
        val to: GridPoint,
    ) : SimEvent
    data class GameOver(
        val impactPoint: GridPoint,
        val finalScore: Int,
        val finalLength: Int,
        val victory: Boolean,
    ) : SimEvent
}
