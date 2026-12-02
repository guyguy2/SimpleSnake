package com.happypuppy.simplesnake.data

import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.SnakeEngine
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode

/**
 * Corruption-safe settings and high-score repository.
 * Isolates per-key read failures so one corrupted preference never wipes valid
 * high-score or settings fields, and enforces monotonic score/length updates.
 */
class GameRepository(
    private val store: PreferencesStore,
) {
    private val lock = Any()

    fun load(): GameSettings = synchronized(lock) {
        GameSettings(
            highScore = safeGetInt(KEY_HIGH_SCORE, 0).coerceAtLeast(0),
            bestLength = safeGetInt(KEY_BEST_LENGTH, SnakeEngine.INITIAL_SNAKE_LENGTH)
                .coerceAtLeast(SnakeEngine.INITIAL_SNAKE_LENGTH),
            soundEnabled = safeGetBoolean(KEY_SOUND_ENABLED, true),
            musicEnabled = safeGetBoolean(KEY_MUSIC_ENABLED, true),
            hapticsEnabled = safeGetBoolean(KEY_HAPTICS_ENABLED, true),
            animationsEnabled = safeGetBoolean(KEY_ANIMATIONS_ENABLED, false),
            snakeStyle = SnakeStyle.fromId(safeGetInt(KEY_SNAKE_STYLE, SnakeStyle.CLASSIC.id)),
            foodStyle = FoodStyle.fromId(safeGetInt(KEY_FOOD_STYLE, FoodStyle.APPLE.id)),
            difficulty = Difficulty.fromId(safeGetInt(KEY_DIFFICULTY, Difficulty.NORMAL.id)),
            wallMode = WallMode.fromId(safeGetInt(KEY_WALL_MODE, WallMode.SOLID.id)),
            controlMode = ControlMode.fromId(safeGetInt(KEY_CONTROL_MODE, ControlMode.SWIPE.id)),
        )
    }

    fun recordRunResult(score: Int, length: Int): Boolean = synchronized(lock) {
        val current = load()
        val safeScore = score.coerceAtLeast(0)
        val safeLength = length.coerceAtLeast(SnakeEngine.INITIAL_SNAKE_LENGTH)
        val isNewBest = safeScore > current.highScore
        val nextHighScore = maxOf(current.highScore, safeScore)
        val nextBestLength = maxOf(current.bestLength, safeLength)
        if (nextHighScore != current.highScore || nextBestLength != current.bestLength) {
            save(
                current.copy(
                    highScore = nextHighScore,
                    bestLength = nextBestLength,
                )
            )
        }
        isNewBest
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings): GameSettings = synchronized(lock) {
        val current = load()
        val updated = transform(current).let { s ->
            s.copy(
                highScore = s.highScore.coerceAtLeast(0),
                bestLength = s.bestLength.coerceAtLeast(SnakeEngine.INITIAL_SNAKE_LENGTH),
            )
        }
        save(updated)
        updated
    }

    private fun safeGetInt(key: String, defaultValue: Int): Int {
        return try {
            store.getInt(key, defaultValue)
        } catch (_: Throwable) {
            defaultValue
        }
    }

    private fun safeGetBoolean(key: String, defaultValue: Boolean): Boolean {
        return try {
            store.getBoolean(key, defaultValue)
        } catch (_: Throwable) {
            defaultValue
        }
    }

    private fun save(settings: GameSettings) {
        try {
            store.putInt(KEY_HIGH_SCORE, settings.highScore)
            store.putInt(KEY_BEST_LENGTH, settings.bestLength)
            store.putBoolean(KEY_SOUND_ENABLED, settings.soundEnabled)
            store.putBoolean(KEY_MUSIC_ENABLED, settings.musicEnabled)
            store.putBoolean(KEY_HAPTICS_ENABLED, settings.hapticsEnabled)
            store.putBoolean(KEY_ANIMATIONS_ENABLED, settings.animationsEnabled)
            store.putInt(KEY_SNAKE_STYLE, settings.snakeStyle.id)
            store.putInt(KEY_FOOD_STYLE, settings.foodStyle.id)
            store.putInt(KEY_DIFFICULTY, settings.difficulty.id)
            store.putInt(KEY_WALL_MODE, settings.wallMode.id)
            store.putInt(KEY_CONTROL_MODE, settings.controlMode.id)
            store.flush()
        } catch (_: Throwable) {
            // Preserve gameplay resilience if underlying storage fails.
        }
    }

    companion object {
        const val KEY_HIGH_SCORE = "high_score"
        const val KEY_BEST_LENGTH = "best_length"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_MUSIC_ENABLED = "music_enabled"
        const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        const val KEY_ANIMATIONS_ENABLED = "animations_enabled"
        const val KEY_SNAKE_STYLE = "snake_style"
        const val KEY_FOOD_STYLE = "food_style"
        const val KEY_DIFFICULTY = "difficulty"
        const val KEY_WALL_MODE = "wall_mode"
        const val KEY_CONTROL_MODE = "control_mode"
    }
}
