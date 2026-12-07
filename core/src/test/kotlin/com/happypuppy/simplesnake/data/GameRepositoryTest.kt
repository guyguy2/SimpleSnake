package com.happypuppy.simplesnake.data

import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.SnakeEngine
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRepositoryTest {

    private class FakePreferencesStore(
        private val failReadKey: String? = null,
    ) : PreferencesStore {
        private val ints = HashMap<String, Int>()
        private val bools = HashMap<String, Boolean>()
        var flushCount = 0

        override fun getInt(key: String, defaultValue: Int): Int {
            if (key == failReadKey) error("Corrupted int key: $key")
            return ints[key] ?: defaultValue
        }

        override fun putInt(key: String, value: Int) {
            ints[key] = value
        }

        override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
            if (key == failReadKey) error("Corrupted bool key: $key")
            return bools[key] ?: defaultValue
        }

        override fun putBoolean(key: String, value: Boolean) {
            bools[key] = value
        }

        override fun flush() {
            flushCount++
        }
    }

    @Test
    fun defaultsAreSensibleAndPersistedUpdatesRoundTrip() {
        val store = FakePreferencesStore()
        val repo = GameRepository(store)

        val initial = repo.load()
        assertEquals(0, initial.highScore)
        assertEquals(SnakeEngine.INITIAL_SNAKE_LENGTH, initial.bestLength)
        assertTrue(initial.soundEnabled)
        assertTrue(initial.musicEnabled)
        assertTrue(initial.hapticsEnabled)
        assertTrue(initial.animationsEnabled)
        assertFalse(initial.reducedMotion)
        assertEquals(SnakeStyle.CLASSIC, initial.snakeStyle)
        assertEquals(FoodStyle.APPLE, initial.foodStyle)
        assertEquals(Difficulty.NORMAL, initial.difficulty)
        assertEquals(WallMode.SOLID, initial.wallMode)
        assertEquals(ControlMode.SWIPE, initial.controlMode)

        repo.updateSettings {
            it.copy(
                soundEnabled = false,
                musicEnabled = false,
                animationsEnabled = false,
                snakeStyle = SnakeStyle.PIXEL,
                foodStyle = FoodStyle.CHERRY,
                difficulty = Difficulty.HARD,
                wallMode = WallMode.WRAP,
                controlMode = ControlMode.DPAD,
            )
        }

        val reloaded = repo.load()
        assertFalse(reloaded.soundEnabled)
        assertFalse(reloaded.musicEnabled)
        assertFalse(reloaded.animationsEnabled)
        assertTrue(reloaded.reducedMotion)
        assertEquals(SnakeStyle.PIXEL, reloaded.snakeStyle)
        assertEquals(FoodStyle.CHERRY, reloaded.foodStyle)
        assertEquals(Difficulty.HARD, reloaded.difficulty)
        assertEquals(WallMode.WRAP, reloaded.wallMode)
        assertEquals(ControlMode.DPAD, reloaded.controlMode)
        assertTrue(store.flushCount > 0)
    }

    @Test
    fun recordRunResultEnforcesMonotonicHighScoreAndBestLength() {
        val repo = GameRepository(FakePreferencesStore())

        assertTrue(repo.recordRunResult(score = 150, length = 14))
        assertEquals(150, repo.load().highScore)
        assertEquals(14, repo.load().bestLength)

        // Lower score, higher length: not new best score, but updates best length.
        assertFalse(repo.recordRunResult(score = 90, length = 18))
        assertEquals(150, repo.load().highScore)
        assertEquals(18, repo.load().bestLength)

        // Higher score: returns true.
        assertTrue(repo.recordRunResult(score = 220, length = 16))
        assertEquals(220, repo.load().highScore)
        assertEquals(18, repo.load().bestLength)
    }

    @Test
    fun corruptedKeyFallsBackWithoutWipingOtherValidFields() {
        val store = FakePreferencesStore(failReadKey = GameRepository.KEY_WALL_MODE)
        store.putInt(GameRepository.KEY_HIGH_SCORE, 480)
        store.putInt(GameRepository.KEY_BEST_LENGTH, 25)
        val repo = GameRepository(store)

        val loaded = repo.load()
        assertEquals(480, loaded.highScore)
        assertEquals(25, loaded.bestLength)
        assertEquals(WallMode.SOLID, loaded.wallMode)
    }

    @Test
    fun corruptedMusicKeyFallsBackToEnabledWithoutWipingOtherFields() {
        val store = FakePreferencesStore(failReadKey = GameRepository.KEY_MUSIC_ENABLED)
        store.putInt(GameRepository.KEY_HIGH_SCORE, 320)
        store.putBoolean(GameRepository.KEY_SOUND_ENABLED, false)
        val repo = GameRepository(store)

        val loaded = repo.load()
        assertEquals(320, loaded.highScore)
        assertFalse(loaded.soundEnabled)
        assertTrue(loaded.musicEnabled)
    }

    @Test
    fun corruptedAppearanceKeysFallBackToSimpleDefaults() {
        val storeSnake = FakePreferencesStore(failReadKey = GameRepository.KEY_SNAKE_STYLE)
        storeSnake.putInt(GameRepository.KEY_FOOD_STYLE, FoodStyle.GEM.id)
        val loadedSnake = GameRepository(storeSnake).load()
        assertEquals(SnakeStyle.CLASSIC, loadedSnake.snakeStyle)
        assertEquals(FoodStyle.GEM, loadedSnake.foodStyle)

        val storeFood = FakePreferencesStore(failReadKey = GameRepository.KEY_FOOD_STYLE)
        storeFood.putInt(GameRepository.KEY_SNAKE_STYLE, SnakeStyle.NEON.id)
        val loadedFood = GameRepository(storeFood).load()
        assertEquals(SnakeStyle.NEON, loadedFood.snakeStyle)
        assertEquals(FoodStyle.APPLE, loadedFood.foodStyle)

        val storeAnim = FakePreferencesStore(failReadKey = GameRepository.KEY_ANIMATIONS_ENABLED)
        storeAnim.putInt(GameRepository.KEY_SNAKE_STYLE, SnakeStyle.CYBER.id)
        val loadedAnim = GameRepository(storeAnim).load()
        assertEquals(SnakeStyle.CYBER, loadedAnim.snakeStyle)
        assertTrue(loadedAnim.animationsEnabled)
        assertFalse(loadedAnim.reducedMotion)
    }
}
