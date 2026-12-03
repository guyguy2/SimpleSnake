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
import com.happypuppy.simplesnake.ui.UiOverlayRenderer

class SimpleSnakeGdxGame(
    private val hapticDriver: HapticDriver = NoOpHapticDriver,
    private val safeInsetsPxProvider: () -> Pair<Float, Float> = { 0f to 0f },
    private val systemReducedMotionProvider: () -> Boolean = { false },
    private val appVersionName: String = BuildConfig.VERSION_NAME,
    private val appVersionCode: Int = BuildConfig.VERSION_CODE,
    private val simFactory: () -> SnakeSimulation = { SnakeEngine() },
    private val storeFactory: () -> PreferencesStore = { AndroidPreferencesStore() },
    private val onRateApp: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
) : ApplicationAdapter() {

    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var font: BitmapFont
    private var fontScaleFactor: Float = 1f

    private lateinit var sim: SnakeSimulation
    private lateinit var repo: GameRepository
    private lateinit var settings: GameSettings
    private lateinit var sprites: SnakeSprites
    private lateinit var boardRenderer: SnakeBoardRenderer
    private lateinit var audio: SnakeAudioController
    private lateinit var inputController: GameInputController
    private lateinit var uiOverlay: UiOverlayRenderer

    private val navigator = SnakeRouteNavigator()
    private val startupSplash = StartupSplashController()
    private val route: ScreenRoute
        get() = navigator.route
    private var isNewBest: Boolean = false
    private var gameOverRecorded: Boolean = false
    private var lastCatchBackKey: Boolean? = null
    private var systemReducedMotion: Boolean = false
    private var firstFrameNotified: Boolean = false

    private val touchWorld = Vector2()
    private val frameEvents = ArrayList<SimEvent>(16)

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
            fontScaleFactor = 0.42f
        } else {
            font = BitmapFont().apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setFixedWidthGlyphs("0123456789")
            }
            fontScaleFactor = 1f
        }

        repo = GameRepository(storeFactory())
        settings = repo.load()
        systemReducedMotion = systemReducedMotionProvider()

        sim = simFactory().apply {
            setSummaryStats(settings.highScore, settings.bestLength)
        }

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
        uiOverlay = UiOverlayRenderer(sprites, fontScaleFactor)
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
                if (route != ScreenRoute.PLAYING || sim.phase != GamePhase.PLAYING) return true
                viewport.unproject(touchWorld.set(screenX.toFloat(), screenY.toFloat()))
                return inputController.onTouchDragged(pointer, touchWorld.x, touchWorld.y)
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (startupSplash.isActive) return true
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
        val (_, safeBottom) = computeSafeWorldInsets()
        inputController.setLayout(viewport.worldWidth, viewport.worldHeight, safeBottom)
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
                for (event in frameEvents) {
                    if (event is SimEvent.GameOver) {
                        recordGameOverIfNeeded(event.finalScore, event.finalLength)
                        inputController.reset()
                    }
                }
            }
            if (sim.phase == GamePhase.GAME_OVER && !gameOverRecorded) {
                recordGameOverIfNeeded(sim.score, sim.segments.size)
                inputController.reset()
            }
        } else {
            frameEvents.clear()
        }

        syncInputEnabled()

        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val (safeTop, safeBottom) = computeSafeWorldInsets()
        val dpadReserve = if (settings.controlMode == ControlMode.DPAD) {
            DPAD_RESERVE_WORLD
        } else {
            SWIPE_RESERVE_WORLD
        }
        val layout: BoardLayout = BoardLayoutCalculator.compute(
            worldW = worldW,
            worldH = worldH,
            safeTop = safeTop,
            safeBottom = safeBottom,
            dpadReserve = dpadReserve,
            gridW = sim.gridWidth,
            gridH = sim.gridHeight,
        )
        inputController.setLayout(worldW, worldH, safeBottom, layout.originY)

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
                isNewBest = isNewBest,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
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
        inputController.reset()
        syncInputEnabled()
        audio.onPause()
    }

    override fun resume() {
        systemReducedMotion = systemReducedMotionProvider()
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
            ScreenRoute.SETTINGS -> navigator.closeSettings()
            ScreenRoute.ABOUT -> navigator.closeAbout()
            ScreenRoute.PLAYING -> when (sim.phase) {
                GamePhase.PLAYING -> {
                    sim.pause()
                    inputController.reset()
                }
                GamePhase.PAUSED -> {
                    sim.resume()
                    inputController.reset()
                }
                GamePhase.GAME_OVER, GamePhase.READY -> {
                    sim.resetToReady()
                    gameOverRecorded = false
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
                isNewBest = false
                gameOverRecorded = false
                boardRenderer.resetEffects()
                sim.startNewGame(settings.difficulty, settings.wallMode)
                navigator.goToPlaying()
                inputController.reset()
            }
            UiAction.ResumeGame -> {
                if (sim.phase == GamePhase.PLAYING) {
                    sim.pause()
                } else {
                    sim.resume()
                }
                inputController.reset()
            }
            UiAction.RestartGame -> {
                isNewBest = false
                gameOverRecorded = false
                boardRenderer.resetEffects()
                sim.startNewGame(settings.difficulty, settings.wallMode)
                navigator.goToPlaying()
                inputController.reset()
            }
            UiAction.OpenSettings -> {
                navigator.openSettings()
            }
            UiAction.CloseSettings -> {
                navigator.closeSettings()
            }
            UiAction.OpenAbout -> {
                navigator.openAbout()
            }
            UiAction.CloseAbout -> {
                navigator.closeAbout()
            }
            UiAction.BackToTitle -> {
                sim.resetToReady()
                gameOverRecorded = false
                navigator.goToTitle()
                inputController.reset()
            }
            UiAction.ToggleSound -> {
                settings = repo.updateSettings { it.copy(soundEnabled = !it.soundEnabled) }
                audio.applySettings(settings)
            }
            UiAction.ToggleMusic -> {
                settings = repo.updateSettings { it.copy(musicEnabled = !it.musicEnabled) }
                audio.applySettings(settings)
            }
            UiAction.ToggleHaptics -> {
                settings = repo.updateSettings { it.copy(hapticsEnabled = !it.hapticsEnabled) }
                audio.applySettings(settings)
            }
            UiAction.ToggleAnimations -> {
                settings = repo.updateSettings { it.copy(animationsEnabled = !it.animationsEnabled) }
            }
            UiAction.CycleSnakeStyle -> {
                settings = repo.updateSettings { it.copy(snakeStyle = it.snakeStyle.next()) }
            }
            UiAction.CycleFoodStyle -> {
                settings = repo.updateSettings { it.copy(foodStyle = it.foodStyle.next()) }
            }
            UiAction.CycleDifficulty -> {
                settings = repo.updateSettings { it.copy(difficulty = it.difficulty.next()) }
            }
            is UiAction.SelectDifficulty -> {
                settings = repo.updateSettings { it.copy(difficulty = action.difficulty) }
            }
            UiAction.ToggleWallMode -> {
                settings = repo.updateSettings { it.copy(wallMode = it.wallMode.toggle()) }
            }
            UiAction.ToggleControlMode -> {
                settings = repo.updateSettings { it.copy(controlMode = it.controlMode.toggle()) }
                inputController.controlMode = settings.controlMode
                inputController.reset()
            }
            UiAction.RateApp -> {
                onRateApp()
            }
        }
        syncInputEnabled()
    }

    private fun syncInputEnabled() {
        inputController.inputEnabled =
            (!startupSplash.isActive && route == ScreenRoute.PLAYING && sim.phase == GamePhase.PLAYING)
        val catchBack = shouldCatchBackKey(route)
        if (lastCatchBackKey != catchBack) {
            Gdx.input?.setCatchKey(Input.Keys.BACK, catchBack)
            lastCatchBackKey = catchBack
        }
    }

    private fun recordGameOverIfNeeded(finalScore: Int, finalLength: Int) {
        if (gameOverRecorded) return
        gameOverRecorded = true
        isNewBest = repo.recordRunResult(finalScore, finalLength)
        settings = repo.load()
        sim.setSummaryStats(settings.highScore, settings.bestLength)
    }

    private fun computeSafeWorldInsets(): Pair<Float, Float> {
        val (providerTopPx, providerBottomPx) = safeInsetsPxProvider()
        val topPx = maxOf(providerTopPx, Gdx.graphics.safeInsetTop.toFloat())
        val bottomPx = maxOf(providerBottomPx, Gdx.graphics.safeInsetBottom.toFloat())
        val screenH = Gdx.graphics.height.coerceAtLeast(1).toFloat()
        val scaleY = viewport.worldHeight / screenH
        return (topPx * scaleY) to (bottomPx * scaleY)
    }

    companion object {
        const val WORLD_BASE_W = 540f
        const val WORLD_BASE_H = 960f
        const val DPAD_RESERVE_WORLD = 168f
        const val SWIPE_RESERVE_WORLD = 20f

        internal fun shouldCatchBackKey(route: ScreenRoute): Boolean = route != ScreenRoute.TITLE

        internal fun playStoreMarketUri(packageName: String): String =
            "market://details?id=$packageName"

        internal fun playStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName"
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
