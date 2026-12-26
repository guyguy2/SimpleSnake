package com.happypuppy.simplesnake.data

import com.happypuppy.simplesnake.RunProgressCoordinator
import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.GridPoint
import com.happypuppy.simplesnake.core.SnakeEngine
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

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

    private fun eatFoods(engine: SnakeEngine, count: Int) {
        repeat(count) {
            val head = engine.segments.first()
            engine.forceFoodForTesting(GridPoint(head.x, head.y - 1))
            var rem = engine.stepIntervalSeconds() + 0.002f
            while (rem > 0f) {
                val dt = minOf(rem, 0.02f)
                engine.stepFrame(dt)
                rem -= dt
            }
        }
    }

    @Test
    fun midRunPauseExitAndRestartPersistHighScoreWithoutDriftOrFalseNewBest() {
        val store = FakePreferencesStore()
        val repo = GameRepository(store)
        repo.recordRunResult(score = 30, length = 6)

        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(17))
        val coordinator = RunProgressCoordinator(repo, engine)

        // Start a run from baseline 30 and reach score 60 (4 foods on Normal = 4 * 15).
        coordinator.onRunStarted()
        engine.startNewGame(Difficulty.NORMAL, WallMode.WRAP)
        eatFoods(engine, 4)
        assertEquals(60, engine.score)

        // Pause -> Main Menu: must persist 60 so Title/HUD/repo stay in sync.
        engine.pause()
        coordinator.onExitToTitle()
        assertEquals(60, repo.load().highScore)
        assertEquals(60, coordinator.settings.highScore)
        assertEquals(60, engine.highScore)

        // Next run crashes at 45 (< 60): must NOT overwrite high score down or show NEW BEST.
        coordinator.onRunStarted()
        engine.startNewGame(Difficulty.NORMAL, WallMode.WRAP)
        eatFoods(engine, 3)
        assertEquals(45, engine.score)
        coordinator.recordGameOverIfNeeded(engine.score, engine.segments.size)
        assertEquals(60, repo.load().highScore)
        assertEquals(60, engine.highScore)
        assertFalse(coordinator.isNewBest)

        // New run reaches 90, pauses mid-run (persisted on pause), then resumes and ends at 90:
        // NEW BEST! badge must still be true because 90 > run baseline 60.
        coordinator.onRunStarted()
        engine.startNewGame(Difficulty.NORMAL, WallMode.WRAP)
        eatFoods(engine, 6)
        assertEquals(90, engine.score)
        engine.pause()
        coordinator.persistInFlightProgressIfNeeded(true)
        assertEquals(90, repo.load().highScore)
        assertEquals(90, coordinator.settings.highScore)

        engine.resume()
        coordinator.recordGameOverIfNeeded(engine.score, engine.segments.size)
        assertTrue(coordinator.isNewBest)
        assertEquals(90, repo.load().highScore)

        // Another run reaches 105, pauses, and restarts: 105 is persisted before restarting,
        // so crashing at 75 on the restarted run keeps 105 and isNewBest == false.
        coordinator.onRunStarted()
        engine.startNewGame(Difficulty.NORMAL, WallMode.WRAP)
        eatFoods(engine, 7)
        assertEquals(105, engine.score)
        engine.pause()
        coordinator.persistInFlightProgressIfNeeded(true)
        coordinator.onRunStarted()
        engine.startNewGame(Difficulty.NORMAL, WallMode.WRAP)
        eatFoods(engine, 5)
        assertEquals(75, engine.score)
        coordinator.recordGameOverIfNeeded(engine.score, engine.segments.size)
        assertEquals(105, repo.load().highScore)
        assertEquals(105, engine.highScore)
        assertFalse(coordinator.isNewBest)
    }
}
