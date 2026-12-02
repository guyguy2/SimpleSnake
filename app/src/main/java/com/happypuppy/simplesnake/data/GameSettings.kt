package com.happypuppy.simplesnake.data

import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.SnakeEngine
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode

interface PreferencesStore {
    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun flush()
}

data class GameSettings(
    val highScore: Int = 0,
    val bestLength: Int = SnakeEngine.INITIAL_SNAKE_LENGTH,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val animationsEnabled: Boolean = false,
    val snakeStyle: SnakeStyle = SnakeStyle.CLASSIC,
    val foodStyle: FoodStyle = FoodStyle.APPLE,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val wallMode: WallMode = WallMode.SOLID,
    val controlMode: ControlMode = ControlMode.SWIPE,
) {
    val reducedMotion: Boolean
        get() = !animationsEnabled
}
