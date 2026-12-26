package com.happypuppy.simplesnake

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.simplesnake.audio.HapticDriver
import com.happypuppy.simplesnake.audio.NoOpHapticDriver
import com.happypuppy.simplesnake.audio.SnakeAudioController
import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Direction
import com.happypuppy.simplesnake.core.GamePhase
import com.happypuppy.simplesnake.core.SimEvent
import com.happypuppy.simplesnake.core.SnakeEngine
import com.happypuppy.simplesnake.core.SnakeSimulation
import com.happypuppy.simplesnake.data.GameRepository
import com.happypuppy.simplesnake.data.GameSettings
import com.happypuppy.simplesnake.data.PreferencesStore
import com.happypuppy.simplesnake.input.GameInputController
import com.happypuppy.simplesnake.render.BoardLayout
import com.happypuppy.simplesnake.render.BoardLayoutCalculator
import com.happypuppy.simplesnake.render.SnakeBoardRenderer
import com.happypuppy.simplesnake.render.SnakeSprites
import com.happypuppy.simplesnake.ui.GameUiPalette
import com.happypuppy.simplesnake.ui.ScreenRoute
import com.happypuppy.simplesnake.ui.StartupSplashController
import com.happypuppy.simplesnake.ui.UiAction
import com.happypuppy.simplesnake.ui.UiLayoutState
import com.happypuppy.simplesnake.ui.UiOverlayRenderer
import com.happypuppy.simplesnake.ui.UiTypography
import kotlin.math.abs

class SimpleSnakeGdxGame(
    private val hapticDriver: HapticDriver = NoOpHapticDriver,
    private val safeInsetsReader: (SafeInsets) -> Unit = { it.set(0f, 0f, 0f, 0f) },
    private val onRefreshSafeInsets: () -> Unit = {},
    private val systemReducedMotionProvider: () -> Boolean = { false },
    private val appVersionName: String = "1.0.0",
    private val appVersionCode: Int = 1,
    private val simFactory: () -> SnakeSimulation = { SnakeEngine() },
    private val storeFactory: () -> PreferencesStore = { GdxPreferencesStore() },
    private val onRateApp: () -> Unit = {},
    private val rateAppSubtitle: String = UiOverlayRenderer.DEFAULT_RATE_APP_SUBTITLE,
    private val onFirstFrameRendered: () -> Unit = {},
    private val onGameplayGestureExclusionChanged: (Boolean) -> Unit = {},
) : ApplicationAdapter() {

    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var font: BitmapFont
    private var fontScaleFactor: Float = 1f

    private lateinit var sim: SnakeSimulation
    private lateinit var repo: GameRepository
    private lateinit var runProgress: RunProgressCoordinator
    private val settings: GameSettings
        get() = runProgress.settings
    private lateinit var sprites: SnakeSprites
    private lateinit var boardRenderer: SnakeBoardRenderer
    private lateinit var audio: SnakeAudioController
    private lateinit var inputController: GameInputController
    private lateinit var uiOverlay: UiOverlayRenderer

    private val navigator = SnakeRouteNavigator()
    private val startupSplash = StartupSplashController()
    private val route: ScreenRoute
        get() = navigator.route
    private var lastCatchBackKey: Boolean? = null
    private var lastGestureExclusionActive: Boolean? = null
    private var systemReducedMotion: Boolean = false
    private var firstFrameNotified: Boolean = false

    private val touchWorld = Vector2()
    private val frameEvents = ArrayList<SimEvent>(16)
    private val safeInsetsPx = SafeInsets()
    private val safeInsetsWorld = SafeInsets()
    private var worldMinTouchTarget: Float = UiLayoutState.MIN_TOUCH_TARGET

    private var cachedBoardLayout: BoardLayout? = null
    private var cachedLayoutWorldW: Float = -1f
    private var cachedLayoutWorldH: Float = -1f
    private var cachedLayoutSafeTop: Float = -1f
    private var cachedLayoutSafeBottom: Float = -1f
    private var cachedLayoutSafeLeft: Float = -1f
    private var cachedLayoutSafeRight: Float = -1f
    private var cachedLayoutDpadReserve: Float = -1f
    private var cachedLayoutGridW: Int = -1
    private var cachedLayoutGridH: Int = -1

    private var settingsDragPointer: Int = -1
    private var settingsDragLastWorldY: Float = 0f
    private var settingsDragTotalDelta: Float = 0f

    override fun create() {
        camera = OrthographicCamera()
        viewport = ExtendViewport(WORLD_BASE_W, WORLD_BASE_H, camera)
        viewport.apply(true)

        batch = SpriteBatch()
        shapes = ShapeRenderer()
        val fontFile = Gdx.files.internal("fonts/arcade_ui.fnt")
        if (fontFile.exists()) {
            font = BitmapFont(fontFile).apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setUseIntegerPositions(false)
                setFixedWidthGlyphs("0123456789")
            }
            fontScaleFactor = UiTypography.ARCADE_FONT_SCALE_FACTOR
        } else {
            font = BitmapFont().apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setFixedWidthGlyphs("0123456789")
            }
            fontScaleFactor = 1f
        }

        repo = GameRepository(storeFactory())
        sim = simFactory()
        runProgress = RunProgressCoordinator(repo, sim)
        systemReducedMotion = systemReducedMotionProvider()
        onRefreshSafeInsets()
        updateMinTouchTarget()

        sprites = SnakeSprites()
        boardRenderer = SnakeBoardRenderer(sprites, fontScaleFactor)
        audio = SnakeAudioController(hapticDriver).apply {
            applySettings(settings)
        }
        inputController = GameInputController(
            onDirection = { dir -> sim.queueDirection(dir) },
        ).apply {
            controlMode = settings.controlMode
        }
        uiOverlay = UiOverlayRenderer(sprites, fontScaleFactor, rateAppSubtitle)
        syncInputEnabled()

        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (startupSplash.isActive) {
                    if (startupSplash.skip()) {
                        audio.playUiTap()
                    }
                    return true
                }
                viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                if (route == ScreenRoute.SETTINGS && uiOverlay.canScrollSettings()) {
                    settingsDragPointer = pointer
                    settingsDragLastWorldY = touchWorld.y
                    settingsDragTotalDelta = 0f
                    return true
                }
                val action = uiOverlay.handleTouchDown(touchWorld.x, touchWorld.y, route, sim)
                if (action != null) {
                    audio.playUiTap()
                    handleUiAction(action)
                    return true
                }
                if (route == ScreenRoute.PLAYING && sim.phase == GamePhase.PLAYING) {
                    return inputController.onTouchDown(pointer, touchWorld.x, touchWorld.y)
                }
                return true
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (startupSplash.isActive) return true
                if (route == ScreenRoute.SETTINGS && pointer == settingsDragPointer && uiOverlay.canScrollSettings()) {
                    viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                    val deltaY = touchWorld.y - settingsDragLastWorldY
                    settingsDragLastWorldY = touchWorld.y
                    settingsDragTotalDelta += abs(deltaY)
                    uiOverlay.scrollSettingsBy(deltaY)
                    return true
                }
                if (route != ScreenRoute.PLAYING || sim.phase != GamePhase.PLAYING) return true
                viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                return inputController.onTouchDragged(pointer, touchWorld.x, touchWorld.y)
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (startupSplash.isActive) return true
                if (route == ScreenRoute.SETTINGS && pointer == settingsDragPointer) {
                    settingsDragPointer = -1
                    if (settingsDragTotalDelta < SETTINGS_SCROLL_SLOP_WORLD) {
                        viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                        val action = uiOverlay.handleTouchDown(touchWorld.x, touchWorld.y, route, sim)
                        if (action != null) {
                            audio.playUiTap()
                            handleUiAction(action)
                        }
                    }
                    settingsDragTotalDelta = 0f
                    return true
                }
                val handled = inputController.onTouchUp(pointer)
                return handled || route != ScreenRoute.PLAYING || sim.phase != GamePhase.PLAYING
            }

            override fun keyDown(keycode: Int): Boolean {
                if (startupSplash.isActive) {
                    if (keycode == Input.Keys.ENTER || keycode == Input.Keys.SPACE) {
                        startupSplash.skip()
                        return true
                    }
                    if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                        return false
                    }
                    return true
                }
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    if (route == ScreenRoute.TITLE) {
                        return false
                    }
                    handleBackPressed()
                    return true
                }
                if (route == ScreenRoute.PLAYING && sim.phase == GamePhase.PLAYING) {
                    val dir = when (keycode) {
                        Input.Keys.UP, Input.Keys.W -> Direction.UP
                        Input.Keys.DOWN, Input.Keys.S -> Direction.DOWN
                        Input.Keys.LEFT, Input.Keys.A -> Direction.LEFT
                        Input.Keys.RIGHT, Input.Keys.D -> Direction.RIGHT
                        else -> null
                    }
                    if (dir != null) {
                        sim.queueDirection(dir)
                        return true
                    }
                }
                return false
            }
        }
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
        onRefreshSafeInsets()
        updateMinTouchTarget()
        updateSafeWorldInsets()
        inputController.setLayout(
            worldW = viewport.worldWidth,
            worldH = viewport.worldHeight,
            safeBottom = safeInsetsWorld.bottom,
            safeLeft = safeInsetsWorld.left,
            safeRight = safeInsetsWorld.right,
        )
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime
        val effectiveReducedMotion = !settings.animationsEnabled || systemReducedMotion
        if (startupSplash.isActive) {
            startupSplash.step(dt, effectiveReducedMotion)
            frameEvents.clear()
        } else if (route == ScreenRoute.PLAYING) {
            sim.stepFrame(dt)
            frameEvents.clear()
            sim.drainEvents(frameEvents)
            if (frameEvents.isNotEmpty()) {
                audio.onEvents(frameEvents)
                for (i in frameEvents.indices) {
                    val event = frameEvents[i]
                    if (event is SimEvent.GameOver) {
                        runProgress.recordGameOverIfNeeded(event.finalScore, event.finalLength)
                        inputController.reset()
                    }
                }
            }
            if (sim.phase == GamePhase.GAME_OVER && !runProgress.gameOverRecorded) {
                runProgress.recordGameOverIfNeeded(sim.score, sim.segments.size)
                inputController.reset()
            }
        } else {
            frameEvents.clear()
        }

        syncInputEnabled()

        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        updateSafeWorldInsets()
        val safeTop = safeInsetsWorld.top
        val safeBottom = safeInsetsWorld.bottom
        val safeLeft = safeInsetsWorld.left
        val safeRight = safeInsetsWorld.right
        val dpadReserve = if (settings.controlMode == ControlMode.DPAD) {
            DPAD_RESERVE_WORLD
        } else {
            SWIPE_RESERVE_WORLD
        }
        val layout = obtainBoardLayout(
            worldW = worldW,
            worldH = worldH,
            safeTop = safeTop,
            safeBottom = safeBottom,
            safeLeft = safeLeft,
            safeRight = safeRight,
            dpadReserve = dpadReserve,
            gridW = sim.gridWidth,
            gridH = sim.gridHeight,
        )
        inputController.setLayout(worldW, worldH, safeBottom, layout.originY, safeLeft, safeRight)

        Gdx.gl.glClearColor(
            GameUiPalette.BG_CANVAS.r,
            GameUiPalette.BG_CANVAS.g,
            GameUiPalette.BG_CANVAS.b,
            1f,
        )
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        camera.position.set(worldW * 0.5f, worldH * 0.5f, 0f)
        camera.update()
        shapes.projectionMatrix = camera.combined
        batch.projectionMatrix = camera.combined

        audio.syncMusic(!startupSplash.isActive && route == ScreenRoute.PLAYING && sim.phase == GamePhase.PLAYING)

        if (!startupSplash.isActive || startupSplash.isRevealingUnderlying) {
            if (route == ScreenRoute.PLAYING) {
                boardRenderer.render(
                    batch = batch,
                    shapes = shapes,
                    font = font,
                    layout = layout,
                    sim = sim,
                    events = frameEvents,
                    dt = dt,
                    reducedMotion = effectiveReducedMotion,
                    worldW = worldW,
                    worldH = worldH,
                    snakeStyle = settings.snakeStyle,
                    foodStyle = settings.foodStyle,
                )

                if (sim.phase == GamePhase.PLAYING) {
                    inputController.drawOverlay(shapes)
                }
            }

            uiOverlay.render(
                batch = batch,
                shapes = shapes,
                font = font,
                layout = layout,
                worldW = worldW,
                worldH = worldH,
                safeTop = safeTop,
                safeBottom = safeBottom,
                route = route,
                sim = sim,
                settings = settings,
                isNewBest = runProgress.isNewBest,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                safeLeft = safeLeft,
                safeRight = safeRight,
                minTouchTarget = worldMinTouchTarget,
            )
        }

        if (startupSplash.isActive) {
            uiOverlay.renderStartupSplash(
                batch = batch,
                shapes = shapes,
                font = font,
                worldW = worldW,
                worldH = worldH,
                safeTop = safeTop,
                safeBottom = safeBottom,
                backdropAlpha = startupSplash.backdropAlpha,
                contentAlpha = startupSplash.contentAlpha,
                contentScale = startupSplash.contentScale,
                progress = startupSplash.progress,
            )
        }

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        if (route == ScreenRoute.PLAYING && sim.phase == GamePhase.PLAYING) {
            sim.pause()
        }
        runProgress.persistInFlightProgressIfNeeded(
            sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.PAUSED,
        )
        inputController.reset()
        syncInputEnabled()
        audio.onPause()
    }

    override fun resume() {
        systemReducedMotion = systemReducedMotionProvider()
        onRefreshSafeInsets()
        audio.onResume()
        inputController.reset()
        syncInputEnabled()
    }

    override fun dispose() {
        uiOverlay.dispose()
        boardRenderer.dispose()
        sprites.dispose()
        audio.dispose()
        font.dispose()
        shapes.dispose()
        batch.dispose()
    }

    private fun handleBackPressed() {
        when (route) {
            ScreenRoute.SETTINGS -> {
                uiOverlay.resetSettingsScroll()
                navigator.closeSettings()
            }
            ScreenRoute.ABOUT -> navigator.closeAbout()
            ScreenRoute.PLAYING -> when (sim.phase) {
                GamePhase.PLAYING -> {
                    sim.pause()
                    runProgress.persistInFlightProgressIfNeeded(true)
                    inputController.reset()
                }
                GamePhase.PAUSED -> {
                    sim.resume()
                    inputController.reset()
                }
                GamePhase.GAME_OVER, GamePhase.READY -> {
                    runProgress.onExitToTitle()
                    navigator.goToTitle()
                    inputController.reset()
                }
            }
            ScreenRoute.TITLE -> Unit
        }
        syncInputEnabled()
    }

    private fun handleUiAction(action: UiAction) {
        when (action) {
            UiAction.StartGame -> {
                runProgress.onRunStarted()
                boardRenderer.resetEffects()
                sim.startNewGame(settings.difficulty, settings.wallMode)
                navigator.goToPlaying()
                inputController.reset()
            }
            UiAction.ResumeGame -> {
                if (sim.phase == GamePhase.PLAYING) {
                    sim.pause()
                    runProgress.persistInFlightProgressIfNeeded(true)
                } else {
                    sim.resume()
                }
                inputController.reset()
            }
            UiAction.RestartGame -> {
                runProgress.persistInFlightProgressIfNeeded(
                    sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.PAUSED,
                )
                runProgress.onRunStarted()
                boardRenderer.resetEffects()
                sim.startNewGame(settings.difficulty, settings.wallMode)
                navigator.goToPlaying()
                inputController.reset()
            }
            UiAction.OpenSettings -> {
                uiOverlay.resetSettingsScroll()
                navigator.openSettings()
            }
            UiAction.CloseSettings -> {
                uiOverlay.resetSettingsScroll()
                navigator.closeSettings()
            }
            UiAction.OpenAbout -> {
                navigator.openAbout()
            }
            UiAction.CloseAbout -> {
                navigator.closeAbout()
            }
            UiAction.BackToTitle -> {
                runProgress.onExitToTitle()
                navigator.goToTitle()
                inputController.reset()
            }
            UiAction.ToggleSound -> {
                val updated = runProgress.updateSettings { it.copy(soundEnabled = !it.soundEnabled) }
                audio.applySettings(updated)
            }
            UiAction.ToggleMusic -> {
                val updated = runProgress.updateSettings { it.copy(musicEnabled = !it.musicEnabled) }
                audio.applySettings(updated)
            }
            UiAction.ToggleHaptics -> {
                val updated = runProgress.updateSettings { it.copy(hapticsEnabled = !it.hapticsEnabled) }
                audio.applySettings(updated)
            }
            UiAction.ToggleAnimations -> {
                runProgress.updateSettings { it.copy(animationsEnabled = !it.animationsEnabled) }
            }
            UiAction.CycleSnakeStyle -> {
                runProgress.updateSettings { it.copy(snakeStyle = it.snakeStyle.next()) }
            }
            UiAction.CycleFoodStyle -> {
                runProgress.updateSettings { it.copy(foodStyle = it.foodStyle.next()) }
            }
            UiAction.CycleDifficulty -> {
                runProgress.updateSettings { it.copy(difficulty = it.difficulty.next()) }
            }
            is UiAction.SelectDifficulty -> {
                runProgress.updateSettings { it.copy(difficulty = action.difficulty) }
            }
            UiAction.ToggleWallMode -> {
                runProgress.updateSettings { it.copy(wallMode = it.wallMode.toggle()) }
            }
            UiAction.ToggleControlMode -> {
                val updated = runProgress.updateSettings { it.copy(controlMode = it.controlMode.toggle()) }
                inputController.controlMode = updated.controlMode
                inputController.reset()
            }
            UiAction.RateApp -> {
                onRateApp()
            }
        }
        syncInputEnabled()
    }

    private fun syncInputEnabled() {
        val gameplayActive =
            (!startupSplash.isActive && route == ScreenRoute.PLAYING && sim.phase == GamePhase.PLAYING)
        inputController.inputEnabled = gameplayActive
        if (lastGestureExclusionActive != gameplayActive) {
            lastGestureExclusionActive = gameplayActive
            onGameplayGestureExclusionChanged(gameplayActive)
        }
        val catchBack = shouldCatchBackKey(route)
        if (lastCatchBackKey != catchBack) {
            Gdx.input?.setCatchKey(Input.Keys.BACK, catchBack)
            lastCatchBackKey = catchBack
        }
    }

    private fun updateSafeWorldInsets() {
        safeInsetsReader(safeInsetsPx)
        val topPx = maxOf(safeInsetsPx.top, Gdx.graphics.safeInsetTop.toFloat())
        val bottomPx = maxOf(safeInsetsPx.bottom, Gdx.graphics.safeInsetBottom.toFloat())
        val leftPx = maxOf(safeInsetsPx.left, Gdx.graphics.safeInsetLeft.toFloat())
        val rightPx = maxOf(safeInsetsPx.right, Gdx.graphics.safeInsetRight.toFloat())
        val screenW = Gdx.graphics.width.coerceAtLeast(1).toFloat()
        val screenH = Gdx.graphics.height.coerceAtLeast(1).toFloat()
        val scaleX = viewport.worldWidth / screenW
        val scaleY = viewport.worldHeight / screenH
        safeInsetsWorld.set(
            top = topPx * scaleY,
            bottom = bottomPx * scaleY,
            left = leftPx * scaleX,
            right = rightPx * scaleX,
        )
    }

    private fun updateMinTouchTarget() {
        val backW = Gdx.graphics?.backBufferWidth?.takeIf { it > 0 } ?: Gdx.graphics?.width ?: 0
        val density = Gdx.graphics?.density ?: 0f
        worldMinTouchTarget = UiLayoutState.minTouchWorldForDisplay(
            worldW = viewport.worldWidth,
            backBufferWidthPx = backW,
            density = density,
        )
    }

    private fun obtainBoardLayout(
        worldW: Float,
        worldH: Float,
        safeTop: Float,
        safeBottom: Float,
        safeLeft: Float,
        safeRight: Float,
        dpadReserve: Float,
        gridW: Int,
        gridH: Int,
    ): BoardLayout {
        val existing = cachedBoardLayout
        if (existing != null &&
            worldW == cachedLayoutWorldW &&
            worldH == cachedLayoutWorldH &&
            safeTop == cachedLayoutSafeTop &&
            safeBottom == cachedLayoutSafeBottom &&
            safeLeft == cachedLayoutSafeLeft &&
            safeRight == cachedLayoutSafeRight &&
            dpadReserve == cachedLayoutDpadReserve &&
            gridW == cachedLayoutGridW &&
            gridH == cachedLayoutGridH
        ) {
            return existing
        }
        val computed = BoardLayoutCalculator.compute(
            worldW = worldW,
            worldH = worldH,
            safeTop = safeTop,
            safeBottom = safeBottom,
            dpadReserve = dpadReserve,
            gridW = gridW,
            gridH = gridH,
            safeLeft = safeLeft,
            safeRight = safeRight,
        )
        cachedBoardLayout = computed
        cachedLayoutWorldW = worldW
        cachedLayoutWorldH = worldH
        cachedLayoutSafeTop = safeTop
        cachedLayoutSafeBottom = safeBottom
        cachedLayoutSafeLeft = safeLeft
        cachedLayoutSafeRight = safeRight
        cachedLayoutDpadReserve = dpadReserve
        cachedLayoutGridW = gridW
        cachedLayoutGridH = gridH
        return computed
    }

    companion object {
        const val WORLD_BASE_W = 540f
        const val WORLD_BASE_H = 960f
        const val DPAD_RESERVE_WORLD = 168f
        const val SWIPE_RESERVE_WORLD = 20f
        private const val SETTINGS_SCROLL_SLOP_WORLD = 12f

        internal fun shouldCatchBackKey(route: ScreenRoute): Boolean = route != ScreenRoute.TITLE
    }
}

/**
 * Pure-Kotlin coordinator keeping [GameRepository] and [SnakeSimulation] high scores
 * synchronized across mid-run pause, restart, main-menu exit, and game over.
 */
internal class RunProgressCoordinator(
    private val repo: GameRepository,
    private val sim: SnakeSimulation,
) {
    var settings: GameSettings = repo.load()
        private set
    var isNewBest: Boolean = false
        private set
    var gameOverRecorded: Boolean = false
        private set
    private var runBaselineHighScore: Int = settings.highScore

    init {
        sim.setSummaryStats(settings.highScore, settings.bestLength)
    }

    fun onRunStarted() {
        runBaselineHighScore = settings.highScore
        isNewBest = false
        gameOverRecorded = false
        sim.setSummaryStats(settings.highScore, settings.bestLength)
    }

    fun persistInFlightProgressIfNeeded(inActiveOrPausedRun: Boolean) {
        if (!inActiveOrPausedRun || gameOverRecorded) return
        val score = sim.score
        val length = sim.segments.size
        if (score > 0 || length > settings.bestLength) {
            repo.recordRunResult(score, length)
            settings = repo.load()
            sim.setSummaryStats(settings.highScore, settings.bestLength)
        }
    }

    fun recordGameOverIfNeeded(finalScore: Int, finalLength: Int) {
        if (gameOverRecorded) return
        gameOverRecorded = true
        repo.recordRunResult(finalScore, finalLength)
        isNewBest = finalScore > runBaselineHighScore
        settings = repo.load()
        sim.setSummaryStats(settings.highScore, settings.bestLength)
    }

    fun onExitToTitle() {
        persistInFlightProgressIfNeeded(
            sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.PAUSED,
        )
        sim.resetToReady()
        gameOverRecorded = false
        sim.setSummaryStats(settings.highScore, settings.bestLength)
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings): GameSettings {
        settings = repo.updateSettings(transform)
        return settings
    }
}

internal class SnakeRouteNavigator(
    initialRoute: ScreenRoute = ScreenRoute.TITLE,
) {
    var route: ScreenRoute = initialRoute
        private set
    var previousRouteBeforeSettings: ScreenRoute = ScreenRoute.TITLE
        private set
    var previousRouteBeforeAbout: ScreenRoute = ScreenRoute.TITLE
        private set

    fun goToTitle() {
        route = ScreenRoute.TITLE
    }

    fun goToPlaying() {
        route = ScreenRoute.PLAYING
    }

    fun openSettings() {
        if (route == ScreenRoute.TITLE || route == ScreenRoute.PLAYING) {
            previousRouteBeforeSettings = route
        }
        route = ScreenRoute.SETTINGS
    }

    fun closeSettings() {
        route = previousRouteBeforeSettings
    }

    fun openAbout() {
        if (route != ScreenRoute.ABOUT) {
            previousRouteBeforeAbout = route
        }
        route = ScreenRoute.ABOUT
    }

    fun closeAbout() {
        route = previousRouteBeforeAbout
    }
}
