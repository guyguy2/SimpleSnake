package com.happypuppy.simplesnake.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SnakeEngineTest {

    private fun advanceOneStep(engine: SnakeEngine, events: MutableList<SimEvent> = mutableListOf()): List<SimEvent> {
        val interval = engine.stepIntervalSeconds()
        var remaining = interval + 0.002f
        while (remaining > 0f && engine.phase == GamePhase.PLAYING) {
            val dt = minOf(remaining, 0.02f)
            engine.stepFrame(dt)
            remaining -= dt
        }
        engine.drainEvents(events)
        return events
    }

    @Test
    fun startNewGame_initializesCenteredSnakeAndValidFood() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(42))
        engine.startNewGame(Difficulty.NORMAL, WallMode.SOLID)

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(SnakeEngine.INITIAL_SNAKE_LENGTH, engine.segments.size)
        assertEquals(Direction.UP, engine.direction)
        assertEquals(0, engine.score)
        assertEquals(1, engine.speedLevel)
        assertNotNull(engine.food)
        assertFalse(engine.food in engine.segments)
        assertNull(engine.bonusFood)
    }

    @Test
    fun stepAdvancesHeadUpwardAndPreservesLength() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(7))
        engine.startNewGame(Difficulty.NORMAL, WallMode.SOLID)
        engine.forceFoodForTesting(GridPoint(0, 0))
        val initialHead = engine.segments.first()

        advanceOneStep(engine)

        assertEquals(GridPoint(initialHead.x, initialHead.y - 1), engine.segments.first())
        assertEquals(SnakeEngine.INITIAL_SNAKE_LENGTH, engine.segments.size)
    }

    @Test
    fun turnQueueRejectsOppositeDirectionAndSupportsTwoStepUTurn() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(11))
        engine.startNewGame(Difficulty.NORMAL, WallMode.SOLID)
        engine.forceFoodForTesting(GridPoint(0, 0))

        // Currently moving UP: DOWN must be ignored.
        engine.queueDirection(Direction.DOWN)
        advanceOneStep(engine)
        assertEquals(Direction.UP, engine.direction)

        // Rapid U-turn: RIGHT then DOWN queued within a single tick.
        engine.queueDirection(Direction.RIGHT)
        engine.queueDirection(Direction.DOWN)
        // Third queued turn is dropped because queue cap is 2.
        engine.queueDirection(Direction.LEFT)

        val headBefore = engine.segments.first()
        advanceOneStep(engine)
        assertEquals(Direction.RIGHT, engine.direction)
        assertEquals(GridPoint(headBefore.x + 1, headBefore.y), engine.segments.first())

        advanceOneStep(engine)
        assertEquals(Direction.DOWN, engine.direction)
        assertEquals(GridPoint(headBefore.x + 1, headBefore.y + 1), engine.segments.first())

        // Third step continues DOWN since LEFT was dropped beyond cap 2.
        advanceOneStep(engine)
        assertEquals(Direction.DOWN, engine.direction)
    }

    @Test
    fun eatingFoodGrowsSnakeScoresPointsAndSpawnsNewFood() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(99))
        engine.startNewGame(Difficulty.NORMAL, WallMode.SOLID)
        val head = engine.segments.first()
        val foodPos = GridPoint(head.x, head.y - 1)
        engine.forceFoodForTesting(foodPos)

        val events = advanceOneStep(engine)

        assertEquals(SnakeEngine.INITIAL_SNAKE_LENGTH + 1, engine.segments.size)
        assertEquals(Difficulty.NORMAL.foodPoints, engine.score)
        assertEquals(1, engine.foodsEaten)
        assertTrue(events.any { it is SimEvent.FoodEaten && it.position == foodPos })
        assertNotNull(engine.food)
        assertFalse(engine.food in engine.segments)
    }

    @Test
    fun solidWallCollisionEndsGame() {
        val engine = SnakeEngine(gridWidth = 10, gridHeight = 10, random = Random(5))
        engine.startNewGame(Difficulty.HARD, WallMode.SOLID)
        engine.forceFoodForTesting(GridPoint(0, 9))

        var steps = 0
        val events = mutableListOf<SimEvent>()
        while (engine.phase == GamePhase.PLAYING && steps < 20) {
            advanceOneStep(engine, events)
            steps++
        }

        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertFalse(engine.isVictory)
        assertTrue(events.any { it is SimEvent.GameOver && !it.victory })
    }

    @Test
    fun wrapWallModeTeleportsAcrossTopEdgeWithoutEndingGame() {
        val engine = SnakeEngine(gridWidth = 10, gridHeight = 10, random = Random(5))
        engine.startNewGame(Difficulty.NORMAL, WallMode.WRAP)
        engine.forceFoodForTesting(GridPoint(0, 9))

        val events = mutableListOf<SimEvent>()
        var wrapped = false
        var steps = 0
        while (steps < 15 && !wrapped) {
            advanceOneStep(engine, events)
            wrapped = events.any { it is SimEvent.WrappedEdge }
            steps++
        }

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue("Expected snake to wrap across top edge", wrapped)
        val wrapEvent = events.filterIsInstance<SimEvent.WrappedEdge>().first()
        assertEquals(0, wrapEvent.from.y)
        assertEquals(9, wrapEvent.to.y)
    }

    @Test
    fun selfCollisionEndsGame() {
        val engine = SnakeEngine(gridWidth = 14, gridHeight = 14, random = Random(3))
        engine.startNewGame(Difficulty.EASY, WallMode.SOLID)

        // Grow snake to length 6 so a tight loop hits its own body.
        repeat(2) {
            val h = engine.segments.first()
            engine.forceFoodForTesting(GridPoint(h.x, h.y - 1))
            advanceOneStep(engine)
        }
        engine.forceFoodForTesting(GridPoint(0, 0))
        assertEquals(6, engine.segments.size)

        // Turn RIGHT -> DOWN -> LEFT directly into body column.
        engine.queueDirection(Direction.RIGHT)
        advanceOneStep(engine)
        engine.queueDirection(Direction.DOWN)
        advanceOneStep(engine)
        engine.queueDirection(Direction.LEFT)
        val events = advanceOneStep(engine)

        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertTrue(events.any { it is SimEvent.GameOver && !it.victory })
    }

    @Test
    fun movingIntoVacatingTailOnNonGrowthStepIsAllowed() {
        val engine = SnakeEngine(gridWidth = 12, gridHeight = 12, random = Random(12))
        engine.startNewGame(Difficulty.EASY, WallMode.SOLID)
        engine.forceFoodForTesting(GridPoint(0, 0))
        // Length 4: turning RIGHT -> DOWN -> LEFT puts head into the exact cell tail just left.
        engine.queueDirection(Direction.RIGHT)
        advanceOneStep(engine)
        engine.queueDirection(Direction.DOWN)
        advanceOneStep(engine)
        engine.queueDirection(Direction.LEFT)
        advanceOneStep(engine)

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(4, engine.segments.size)
        assertEquals(4, engine.segments.toSet().size)
    }

    @Test
    fun bonusOrbSpawnsEveryFiveFoodsAndIncreasesSpeed() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(21))
        engine.startNewGame(Difficulty.NORMAL, WallMode.SOLID)
        val baseSpeed = engine.stepsPerSec
        val events = mutableListOf<SimEvent>()

        repeat(SnakeEngine.BONUS_SPAWN_EVERY_FOODS) {
            val h = engine.segments.first()
            engine.forceFoodForTesting(GridPoint(h.x, h.y - 1))
            advanceOneStep(engine, events)
        }

        assertNotNull("Bonus food should spawn after 5 regular foods", engine.bonusFood)
        assertTrue(events.any { it is SimEvent.BonusSpawned })
        assertTrue(events.any { it is SimEvent.SpeedIncreased })
        assertTrue(engine.stepsPerSec > baseSpeed)
        assertEquals(2, engine.speedLevel)
    }

    @Test
    fun eatingBonusOrbAwardsBonusPointsAndGrowsSnake() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(33))
        engine.startNewGame(Difficulty.HARD, WallMode.SOLID)
        engine.forceFoodForTesting(GridPoint(0, 0))
        val h = engine.segments.first()
        val bonusPos = GridPoint(h.x, h.y - 1)
        engine.forceBonusForTesting(
            BonusFoodState(
                position = bonusPos,
                remainingSec = 5f,
                totalSec = 5f,
                points = Difficulty.HARD.bonusPoints,
            )
        )

        val events = advanceOneStep(engine)

        assertNull(engine.bonusFood)
        assertEquals(Difficulty.HARD.bonusPoints, engine.score)
        assertEquals(SnakeEngine.INITIAL_SNAKE_LENGTH + 1, engine.segments.size)
        assertTrue(events.any { it is SimEvent.BonusEaten && it.points == Difficulty.HARD.bonusPoints })
    }

    @Test
    fun bonusOrbExpiresWhenTimerRunsOut() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(44))
        engine.startNewGame(Difficulty.EASY, WallMode.WRAP)
        engine.forceFoodForTesting(GridPoint(0, 0))
        val bonusPos = GridPoint(2, 2)
        engine.forceBonusForTesting(
            BonusFoodState(
                position = bonusPos,
                remainingSec = 0.03f,
                totalSec = 5f,
                points = 40,
            )
        )

        engine.stepFrame(0.04f)
        val events = mutableListOf<SimEvent>()
        engine.drainEvents(events)

        assertNull(engine.bonusFood)
        assertTrue(events.any { it is SimEvent.BonusExpired && it.position == bonusPos })
    }

    @Test
    fun pauseAndResumeFreezeAndRestoreSimulation() {
        val engine = SnakeEngine(gridWidth = 18, gridHeight = 28, random = Random(1))
        engine.startNewGame(Difficulty.NORMAL, WallMode.SOLID)
        val before = engine.segments.toList()

        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        repeat(20) { engine.stepFrame(0.03f) }
        assertEquals(before, engine.segments)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        advanceOneStep(engine)
        assertNotEquals(before.first(), engine.segments.first())
    }
}
