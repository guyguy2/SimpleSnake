package com.happypuppy.simplesnake.core

import kotlin.math.min
import kotlin.random.Random

/**
 * Deterministic pure-Kotlin Snake engine with fixed-rate step accumulator,
 * 2-step turn input queue, solid or wrap-around wall rules, progressive speed ramp,
 * and timed golden bonus orbs.
 */
class SnakeEngine(
    override val gridWidth: Int = DEFAULT_GRID_WIDTH,
    override val gridHeight: Int = DEFAULT_GRID_HEIGHT,
    private val random: Random = Random.Default,
) : SnakeSimulation {

    init {
        require(gridWidth >= 6) { "gridWidth must be >= 6, got $gridWidth" }
        require(gridHeight >= 6) { "gridHeight must be >= 6, got $gridHeight" }
    }

    override var phase: GamePhase = GamePhase.READY
        private set

    override var difficulty: Difficulty = Difficulty.NORMAL
        private set

    override var wallMode: WallMode = WallMode.SOLID
        private set

    override var score: Int = 0
        private set

    override var highScore: Int = 0
        private set

    override var bestLength: Int = INITIAL_SNAKE_LENGTH
        private set

    override var foodsEaten: Int = 0
        private set

    override var speedLevel: Int = 1
        private set

    override var stepsPerSec: Float = Difficulty.NORMAL.baseStepsPerSec
        private set

    override var direction: Direction = Direction.UP
        private set

    private val body = ArrayList<GridPoint>(gridWidth * gridHeight)
    private val prevBody = ArrayList<GridPoint>(gridWidth * gridHeight)

    override val segments: List<GridPoint>
        get() = body

    override val previousSegments: List<GridPoint>
        get() = prevBody

    override var stepProgress: Float = 0f
        private set

    override var food: GridPoint? = null
        private set

    override var bonusFood: BonusFoodState? = null
        private set

    override var isVictory: Boolean = false
        private set

    private val turnQueue = ArrayDeque<Direction>(MAX_TURN_QUEUE_SIZE)
    private val pendingEvents = ArrayList<SimEvent>(16)
    private val freeCellsScratch = ArrayList<GridPoint>(gridWidth * gridHeight)

    private var stepAccumulator: Float = 0f
    private var pendingGrowth: Int = 0

    init {
        resetBoardState()
    }

    override fun startNewGame(
        difficulty: Difficulty,
        wallMode: WallMode,
    ) {
        this.difficulty = difficulty
        this.wallMode = wallMode
        score = 0
        foodsEaten = 0
        speedLevel = 1
        stepsPerSec = difficulty.baseStepsPerSec
        isVictory = false
        pendingGrowth = 0
        stepAccumulator = 0f
        stepProgress = 0f
        turnQueue.clear()
        pendingEvents.clear()
        resetBoardState()
        phase = GamePhase.PLAYING
    }

    override fun queueDirection(direction: Direction) {
        if (phase != GamePhase.PLAYING || direction == Direction.NONE) return
        if (turnQueue.size >= MAX_TURN_QUEUE_SIZE) return

        val reference = turnQueue.lastOrNull() ?: this.direction
        if (direction == reference || direction.isOpposite(reference)) return

        turnQueue.addLast(direction)
    }

    override fun stepFrame(dtSeconds: Float) {
        if (phase != GamePhase.PLAYING) return
        val dt = dtSeconds.coerceIn(0f, MAX_FRAME_DT)
        if (dt <= 0f) return

        updateBonusTimer(dt)

        stepAccumulator += dt
        var safetySteps = 0
        while (phase == GamePhase.PLAYING && safetySteps < MAX_STEPS_PER_FRAME) {
            val interval = stepIntervalSeconds()
            if (stepAccumulator < interval) break
            stepAccumulator -= interval
            advanceStep()
            safetySteps++
        }

        stepProgress = if (phase == GamePhase.PLAYING) {
            (stepAccumulator / stepIntervalSeconds()).coerceIn(0f, 1f)
        } else {
            1f
        }
    }

    override fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    override fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    override fun resetToReady() {
        score = 0
        foodsEaten = 0
        speedLevel = 1
        stepsPerSec = difficulty.baseStepsPerSec
        isVictory = false
        pendingGrowth = 0
        stepAccumulator = 0f
        stepProgress = 0f
        turnQueue.clear()
        pendingEvents.clear()
        resetBoardState()
        phase = GamePhase.READY
    }

    override fun setSummaryStats(highScore: Int, bestLength: Int) {
        this.highScore = highScore.coerceAtLeast(0)
        this.bestLength = bestLength.coerceAtLeast(INITIAL_SNAKE_LENGTH)
    }

    override fun drainEvents(out: MutableList<SimEvent>) {
        if (pendingEvents.isEmpty()) return
        out.addAll(pendingEvents)
        pendingEvents.clear()
    }

    internal fun stepIntervalSeconds(): Float = 1f / stepsPerSec.coerceAtLeast(1f)

    internal fun forceFoodForTesting(point: GridPoint?) {
        food = point
    }

    internal fun forceBonusForTesting(bonus: BonusFoodState?) {
        bonusFood = bonus
    }

    private fun resetBoardState() {
        body.clear()
        prevBody.clear()

        val startX = gridWidth / 2
        val startY = (gridHeight / 2 + 2).coerceIn(INITIAL_SNAKE_LENGTH, gridHeight - INITIAL_SNAKE_LENGTH)
        direction = Direction.UP

        for (i in 0 until INITIAL_SNAKE_LENGTH) {
            val seg = GridPoint(startX, (startY + i).coerceIn(0, gridHeight - 1))
            body.add(seg)
            prevBody.add(seg)
        }

        bonusFood = null
        food = spawnFreeCell(exclude = null)
    }

    private fun updateBonusTimer(dt: Float) {
        val active = bonusFood ?: return
        val nextRemaining = active.remainingSec - dt
        if (nextRemaining <= 0f) {
            bonusFood = null
            pendingEvents.add(SimEvent.BonusExpired(active.position))
        } else {
            bonusFood = active.copy(remainingSec = nextRemaining)
        }
    }

    private fun advanceStep() {
        snapshotPreviousBody()

        if (turnQueue.isNotEmpty()) {
            val nextDir = turnQueue.removeFirst()
            if (!nextDir.isOpposite(direction) && nextDir != direction) {
                direction = nextDir
                pendingEvents.add(SimEvent.DirectionChanged(direction))
            }
        }

        val currentHead = body[0]
        val rawX = currentHead.x + direction.dx
        val rawY = currentHead.y + direction.dy

        val nextHead: GridPoint
        var wrapped = false
        if (rawX < 0 || rawX >= gridWidth || rawY < 0 || rawY >= gridHeight) {
            if (wallMode == WallMode.SOLID) {
                triggerGameOver(impactPoint = currentHead, victory = false)
                return
            } else {
                val wx = ((rawX % gridWidth) + gridWidth) % gridWidth
                val wy = ((rawY % gridHeight) + gridHeight) % gridHeight
                nextHead = GridPoint(wx, wy)
                wrapped = true
            }
        } else {
            nextHead = GridPoint(rawX, rawY)
        }

        val eatingRegular = (food != null && nextHead == food)
        val eatingBonus = (bonusFood != null && nextHead == bonusFood!!.position)
        val willGrow = eatingRegular || eatingBonus || pendingGrowth > 0

        // Classic Snake rule: if the snake is NOT growing on this step, the tail vacates its cell.
        val collisionLimit = if (willGrow) body.size else body.size - 1
        for (i in 0 until collisionLimit) {
            if (body[i] == nextHead) {
                triggerGameOver(impactPoint = nextHead, victory = false)
                return
            }
        }

        if (wrapped) {
            pendingEvents.add(SimEvent.WrappedEdge(from = currentHead, to = nextHead))
        }

        // Advance body segments.
        body.add(0, nextHead)
        if (eatingRegular || eatingBonus) {
            // Tail stays in place so the snake grows by 1 cell immediately.
            if (eatingRegular && eatingBonus) {
                pendingGrowth += 1
            }
        } else if (pendingGrowth > 0) {
            pendingGrowth -= 1
        } else {
            body.removeAt(body.size - 1)
        }

        if (body.size > bestLength) {
            bestLength = body.size
        }

        if (eatingBonus) {
            val eaten = bonusFood!!
            bonusFood = null
            score += eaten.points
            if (score > highScore) highScore = score
            pendingEvents.add(
                SimEvent.BonusEaten(
                    position = eaten.position,
                    points = eaten.points,
                    newLength = body.size,
                )
            )
        }

        if (eatingRegular) {
            val eatenPos = food!!
            foodsEaten += 1
            score += difficulty.foodPoints
            if (score > highScore) highScore = score
            pendingEvents.add(
                SimEvent.FoodEaten(
                    position = eatenPos,
                    points = difficulty.foodPoints,
                    newLength = body.size,
                )
            )

            maybeIncreaseSpeed()

            val nextFood = spawnFreeCell(exclude = bonusFood?.position)
            food = nextFood
            if (nextFood == null && bonusFood == null) {
                // Entire playfield filled: full-board victory!
                triggerGameOver(impactPoint = nextHead, victory = true)
                return
            }

            if (foodsEaten % BONUS_SPAWN_EVERY_FOODS == 0 && bonusFood == null) {
                val bonusCell = spawnFreeCell(exclude = food)
                if (bonusCell != null) {
                    bonusFood = BonusFoodState(
                        position = bonusCell,
                        remainingSec = difficulty.bonusDurationSec,
                        totalSec = difficulty.bonusDurationSec,
                        points = difficulty.bonusPoints,
                    )
                    pendingEvents.add(
                        SimEvent.BonusSpawned(
                            position = bonusCell,
                            durationSec = difficulty.bonusDurationSec,
                        )
                    )
                }
            }
        }
    }

    private fun maybeIncreaseSpeed() {
        val targetLevel = 1 + (foodsEaten / FOODS_PER_SPEED_LEVEL)
        if (targetLevel <= speedLevel) return

        val nextRate = min(
            difficulty.maxStepsPerSec,
            difficulty.baseStepsPerSec + (targetLevel - 1) * difficulty.speedStepDelta,
        )
        if (nextRate > stepsPerSec + 0.01f) {
            speedLevel = targetLevel
            stepsPerSec = nextRate
            pendingEvents.add(SimEvent.SpeedIncreased(speedLevel = speedLevel, stepsPerSec = stepsPerSec))
        }
    }

    private fun triggerGameOver(impactPoint: GridPoint, victory: Boolean) {
        phase = GamePhase.GAME_OVER
        isVictory = victory
        if (score > highScore) highScore = score
        if (body.size > bestLength) bestLength = body.size
        pendingEvents.add(
            SimEvent.GameOver(
                impactPoint = impactPoint,
                finalScore = score,
                finalLength = body.size,
                victory = victory,
            )
        )
    }

    private fun snapshotPreviousBody() {
        prevBody.clear()
        for (i in body.indices) {
            prevBody.add(body[i])
        }
    }

    private fun spawnFreeCell(exclude: GridPoint?): GridPoint? {
        freeCellsScratch.clear()
        val occupied = BooleanArray(gridWidth * gridHeight)
        for (i in body.indices) {
            val p = body[i]
            occupied[p.y * gridWidth + p.x] = true
        }
        if (exclude != null && exclude.x in 0 until gridWidth && exclude.y in 0 until gridHeight) {
            occupied[exclude.y * gridWidth + exclude.x] = true
        }

        for (y in 0 until gridHeight) {
            val rowOffset = y * gridWidth
            for (x in 0 until gridWidth) {
                if (!occupied[rowOffset + x]) {
                    freeCellsScratch.add(GridPoint(x, y))
                }
            }
        }

        if (freeCellsScratch.isEmpty()) return null
        return freeCellsScratch[random.nextInt(freeCellsScratch.size)]
    }

    companion object {
        const val DEFAULT_GRID_WIDTH = 18
        const val DEFAULT_GRID_HEIGHT = 28
        const val INITIAL_SNAKE_LENGTH = 4
        const val MAX_TURN_QUEUE_SIZE = 2
        const val BONUS_SPAWN_EVERY_FOODS = 5
        const val FOODS_PER_SPEED_LEVEL = 5
        const val MAX_FRAME_DT = 0.05f
        const val MAX_STEPS_PER_FRAME = 4
    }
}
