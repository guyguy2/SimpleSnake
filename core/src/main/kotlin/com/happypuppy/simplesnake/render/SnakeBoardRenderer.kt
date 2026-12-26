package com.happypuppy.simplesnake.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.simplesnake.core.BonusFoodState
import com.happypuppy.simplesnake.core.Direction
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.GamePhase
import com.happypuppy.simplesnake.core.GridPoint
import com.happypuppy.simplesnake.core.SimEvent
import com.happypuppy.simplesnake.core.SnakeSimulation
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dark-neon playfield and VFX renderer combining 16-bit cyber-arcade sprites and backdrop
 * with neon glow halos, pooled shockwaves, burst particles, floating score popups, and damped camera shake.
 */
class SnakeBoardRenderer(
    private val sprites: SnakeSprites? = null,
    private val fontScaleFactor: Float = 1f,
) : Disposable {

    private var elapsedTime: Float = 0f
    private var bonusSpinAngle: Float = 0f
    private var trauma: Float = 0f
    private var hitStopTimer: Float = 0f
    private var impactFlashAlpha: Float = 0f
    private val impactFlashColor = Color(1f, 0.44f, 0.52f, 0f)
    private var eatRippleProgress: Float = -1f
    internal var shakeOffsetX: Float = 0f
        private set
    internal var shakeOffsetY: Float = 0f
        private set

    private val scratchColor = Color()
    private val scratchColor2 = Color()
    private val glyphLayout = GlyphLayout()

    private val shockwaves = Array(MAX_SHOCKWAVES) { Shockwave() }
    private var nextShockwaveSlot = 0

    private val particles = Array(MAX_PARTICLES) { Particle() }
    private var nextParticleSlot = 0

    private val floatingTexts = Array(MAX_FLOATING_TEXTS) { FloatingText() }
    private var nextTextSlot = 0

    private var segXs = FloatArray(512)
    private var segYs = FloatArray(512)

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        layout: BoardLayout,
        sim: SnakeSimulation,
        events: List<SimEvent>,
        dt: Float,
        reducedMotion: Boolean,
        worldW: Float = 540f,
        worldH: Float = 960f,
        snakeStyle: SnakeStyle = SnakeStyle.CLASSIC,
        foodStyle: FoodStyle = FoodStyle.APPLE,
    ) {
        if (sim.phase != GamePhase.PAUSED && events.isNotEmpty()) {
            ingestEvents(events, layout, reducedMotion)
        }
        advanceFrameEffects(dt, sim.phase, reducedMotion)

        val ox = layout.originX + shakeOffsetX
        val oy = layout.originY + shakeOffsetY

        val useCyberBackdrop = (snakeStyle == SnakeStyle.CYBER || foodStyle == FoodStyle.PLASMA)
        val bgTex = if (useCyberBackdrop) sprites?.bgArena else null
        val hasFoodSprite = foodStyle == FoodStyle.PLASMA && sprites?.foodOrbRegion != null
        val hasBonusSprite = useCyberBackdrop && sprites?.bonusStarRegion != null
        val hasCyberSnakeSprites = snakeStyle == SnakeStyle.CYBER &&
            sprites != null &&
            sprites.snakeHeadRegion != null &&
            sprites.snakeBodyRegion != null &&
            sprites.snakeTailRegion != null

        // 1. Backdrop pass (SpriteBatch): only for Cyber/Plasma themes; clean dark canvas otherwise.
        if (bgTex != null) {
            val scale = max(worldW / bgTex.width.toFloat(), worldH / bgTex.height.toFloat())
            val drawW = bgTex.width * scale
            val drawH = bgTex.height * scale
            batch.begin()
            batch.setColor(0.88f, 0.90f, 0.95f, 1f)
            batch.draw(bgTex, (worldW - drawW) * 0.5f, (worldH - drawH) * 0.5f, drawW, drawH)
            batch.color = Color.WHITE
            batch.end()
        }

        enableAlphaBlend()

        // 2. Dark-neon arena floor + inner bevel border.
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawArenaFloor(shapes, layout, sim.wallMode, ox, oy, hasBackdrop = bgTex != null)
        shapes.end()

        // 3. Crisp minor & major neon grid lines.
        drawGridLines(shapes, layout, ox, oy)

        // 4. Vector entities & under-effects.
        val count = computeSnakeWorldPoints(layout, sim, ox, oy, reducedMotion)
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawShockwaves(shapes, layout, ox, oy)
        sim.food?.let { food ->
            if (hasFoodSprite) {
                if (!reducedMotion) {
                    drawFoodGlow(shapes, layout, food, ox, oy, reducedMotion = false)
                }
            } else {
                drawVectorFood(shapes, layout, food, foodStyle, ox, oy, reducedMotion)
            }
        }
        sim.bonusFood?.let { bonus ->
            if (hasBonusSprite) {
                drawBonusRingAndAura(shapes, layout, bonus, ox, oy, reducedMotion)
            } else {
                drawBonusOrb(shapes, layout, bonus, ox, oy, reducedMotion)
            }
        }
        when (snakeStyle) {
            SnakeStyle.CLASSIC -> drawClassicSnake(shapes, layout, sim, count)
            SnakeStyle.PIXEL -> drawPixelSnake(shapes, layout, sim, count)
            SnakeStyle.NEON -> drawSnake(shapes, layout, sim, count, reducedMotion)
            SnakeStyle.CYBER -> if (hasCyberSnakeSprites) {
                if (!reducedMotion) {
                    drawSnakeUnderGlow(shapes, layout, sim, count, reducedMotion = false)
                }
            } else {
                drawClassicSnake(shapes, layout, sim, count)
            }
        }
        shapes.end()

        // 5. Sprite pass (SpriteBatch) when Cyber snake or Plasma/Cyber collectibles are active.
        if (hasFoodSprite || hasBonusSprite || hasCyberSnakeSprites) {
            batch.begin()
            val food = sim.food
            if (hasFoodSprite && food != null) {
                drawFoodSprite(batch, sprites!!.foodOrbRegion!!, layout, food, ox, oy, reducedMotion)
            }
            val bonus = sim.bonusFood
            if (hasBonusSprite && bonus != null) {
                drawBonusSprite(batch, sprites!!.bonusStarRegion!!, layout, bonus, ox, oy, reducedMotion)
            }
            if (hasCyberSnakeSprites) {
                drawSnakeSprites(batch, sprites!!, layout, sim, count, ox, oy, reducedMotion)
            }
            batch.color = Color.WHITE
            batch.end()
        }

        // 6. Vector over-effects: burst particles, impact flash, and outer neon arena outline.
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawParticles(shapes, ox, oy)
        drawImpactFlash(shapes, layout, ox, oy)
        shapes.end()

        drawArenaOutline(shapes, layout, sim.wallMode, ox, oy, reducedMotion)

        // 7. Floating score / bonus / speed popups.
        drawFloatingTexts(batch, font, ox, oy)

        // Restore GL_BLEND for downstream ShapeRenderer callers (e.g., D-Pad overlay & UI).
        enableAlphaBlend()
    }

    internal fun advanceFrameEffects(dt: Float, phase: GamePhase, reducedMotion: Boolean) {
        if (phase == GamePhase.PAUSED) {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
            return
        }
        val clampedDt = dt.coerceIn(0f, 0.05f)
        elapsedTime += clampedDt

        val effectDt: Float
        if (hitStopTimer > 0f && !reducedMotion) {
            hitStopTimer = (hitStopTimer - clampedDt).coerceAtLeast(0f)
            effectDt = clampedDt * 0.15f
        } else {
            hitStopTimer = 0f
            effectDt = clampedDt
        }

        if (!reducedMotion) {
            bonusSpinAngle += effectDt * 3.8f
            if (bonusSpinAngle > TWO_PI) bonusSpinAngle -= TWO_PI
        } else {
            bonusSpinAngle = 0f
        }
        impactFlashAlpha = (impactFlashAlpha - clampedDt * 2.4f).coerceAtLeast(0f)
        if (eatRippleProgress >= 0f) {
            eatRippleProgress += effectDt * 2.6f
            if (eatRippleProgress > 1.3f) eatRippleProgress = -1f
        }

        stepEffects(effectDt)
        stepShake(clampedDt, reducedMotion)
    }

    internal fun ingestEventsForTesting(
        events: List<SimEvent>,
        layout: BoardLayout,
        reducedMotion: Boolean,
    ) {
        ingestEvents(events, layout, reducedMotion)
    }

    internal fun elapsedTimeForTest(): Float = elapsedTime
    internal fun bonusSpinAngleForTest(): Float = bonusSpinAngle
    internal fun traumaForTest(): Float = trauma
    internal fun hitStopTimerForTest(): Float = hitStopTimer
    internal fun impactFlashAlphaForTest(): Float = impactFlashAlpha
    internal fun eatRippleProgressForTest(): Float = eatRippleProgress
    internal fun activeParticleCountForTest(): Int = particles.count { it.active }
    internal fun activeShockwaveCountForTest(): Int = shockwaves.count { it.active }
    internal fun activeFloatingTextCountForTest(): Int = floatingTexts.count { it.active }

    fun resetEffects() {
        trauma = 0f
        hitStopTimer = 0f
        impactFlashAlpha = 0f
        eatRippleProgress = -1f
        shakeOffsetX = 0f
        shakeOffsetY = 0f
        for (s in shockwaves) s.active = false
        for (p in particles) p.active = false
        for (t in floatingTexts) t.active = false
    }

    override fun dispose() = Unit

    private fun ingestEvents(
        events: List<SimEvent>,
        layout: BoardLayout,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val gh = layout.gridHeight
        for (i in events.indices) {
            when (val event = events[i]) {
                is SimEvent.FoodEaten -> {
                    val cx = (event.position.x + 0.5f) * cs
                    val cy = (gh - 0.5f - event.position.y) * cs
                    if (!reducedMotion) {
                        eatRippleProgress = 0f
                        spawnShockwave(cx, cy, cs * 2.8f, 0.36f, COLOR_ACCENT_CYAN)
                        spawnBurst(
                            localX = cx,
                            localY = cy,
                            count = 18,
                            speed = cs * 7.5f,
                            primaryColor = COLOR_ORB,
                            secondaryColor = COLOR_ACCENT_CYAN,
                        )
                    }
                    spawnFloatingText(
                        text = "+${event.points}",
                        localX = cx.coerceIn(44f, layout.boardWidth - 44f),
                        localY = cy.coerceIn(24f, layout.boardHeight - 28f),
                        scale = 1.08f,
                        color = COLOR_TEXT_CYAN,
                    )
                }

                is SimEvent.BonusSpawned -> {
                    if (!reducedMotion) {
                        val cx = (event.position.x + 0.5f) * cs
                        val cy = (gh - 0.5f - event.position.y) * cs
                        spawnShockwave(cx, cy, cs * 3.4f, 0.44f, COLOR_BONUS)
                        spawnBurst(cx, cy, 14, cs * 6.0f, COLOR_BONUS, COLOR_BONUS_CORE)
                    }
                }

                is SimEvent.BonusEaten -> {
                    val cx = (event.position.x + 0.5f) * cs
                    val cy = (gh - 0.5f - event.position.y) * cs
                    if (!reducedMotion) {
                        eatRippleProgress = 0f
                        spawnShockwave(cx, cy, cs * 4.8f, 0.48f, COLOR_BONUS)
                        spawnBurst(
                            localX = cx,
                            localY = cy,
                            count = 30,
                            speed = cs * 10.5f,
                            primaryColor = COLOR_BONUS,
                            secondaryColor = COLOR_ACCENT_EMERALD,
                        )
                        addTrauma(0.24f)
                    }
                    spawnFloatingText(
                        text = "+${event.points} BONUS!",
                        localX = cx.coerceIn(68f, layout.boardWidth - 68f),
                        localY = cy.coerceIn(28f, layout.boardHeight - 32f),
                        scale = 1.25f,
                        color = COLOR_TEXT_GOLD,
                    )
                }

                is SimEvent.SpeedIncreased -> {
                    spawnFloatingText(
                        text = "SPEED ${event.speedLevel}",
                        localX = layout.boardWidth * 0.5f,
                        localY = layout.boardHeight * 0.72f,
                        scale = 1.18f,
                        color = COLOR_ACCENT_EMERALD,
                    )
                }

                is SimEvent.WrappedEdge -> {
                    if (!reducedMotion) {
                        val toX = (event.to.x + 0.5f) * cs
                        val toY = (gh - 0.5f - event.to.y) * cs
                        spawnShockwave(toX, toY, cs * 1.9f, 0.25f, COLOR_ACCENT_EMERALD)
                    }
                }

                is SimEvent.GameOver -> {
                    if (!reducedMotion) {
                        val ix = (event.impactPoint.x + 0.5f) * cs
                        val iy = (gh - 0.5f - event.impactPoint.y) * cs
                        val primary = if (event.victory) COLOR_ACCENT_EMERALD else COLOR_ORB
                        val secondary = if (event.victory) COLOR_ACCENT_CYAN else COLOR_BONUS
                        spawnShockwave(ix, iy, cs * 5.2f, 0.46f, primary)
                        spawnBurst(
                            localX = ix,
                            localY = iy,
                            count = 34,
                            speed = cs * 11.5f,
                            primaryColor = primary,
                            secondaryColor = secondary,
                        )
                        addTrauma(if (event.victory) 0.40f else 0.76f)
                        hitStopTimer = 0.06f
                        impactFlashColor.set(primary)
                        impactFlashAlpha = 0.34f
                    }
                }

                else -> Unit
            }
        }
    }

    private fun drawArenaFloor(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        wallMode: WallMode,
        ox: Float,
        oy: Float,
        hasBackdrop: Boolean,
    ) {
        // Subtle perimeter wall thickness (matching ZoneCapture's framed dark arena).
        val framePad = 4f
        scratchColor.set(if (wallMode == WallMode.SOLID) COLOR_FRAME_FILL else COLOR_WRAP_FRAME_FILL)
        scratchColor.a = if (hasBackdrop) 0.86f else 1f
        shapes.color = scratchColor
        shapes.rect(ox - framePad, oy - framePad, layout.boardWidth + framePad * 2f, layout.boardHeight + framePad * 2f)

        scratchColor.set(COLOR_ARENA_BG)
        scratchColor.a = if (hasBackdrop) 0.78f else 1f
        shapes.color = scratchColor
        shapes.rect(ox, oy, layout.boardWidth, layout.boardHeight)
    }

    private fun drawGridLines(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        ox: Float,
        oy: Float,
    ) {
        val cs = layout.cellSize
        shapes.begin(ShapeRenderer.ShapeType.Line)

        // Minor 1-cell grid lines.
        shapes.color = COLOR_GRID_MINOR
        for (gx in 1 until layout.gridWidth) {
            if (gx % 4 == 0) continue
            val lx = ox + gx * cs
            shapes.line(lx, oy, lx, oy + layout.boardHeight)
        }
        for (gy in 1 until layout.gridHeight) {
            if (gy % 4 == 0) continue
            val ly = oy + (layout.gridHeight - gy) * cs
            shapes.line(ox, ly, ox + layout.boardWidth, ly)
        }

        // Major 4-cell grid lines (ZoneCapture structural aesthetic).
        shapes.color = COLOR_GRID_MAJOR
        var gx = 4
        while (gx < layout.gridWidth) {
            val lx = ox + gx * cs
            shapes.line(lx, oy, lx, oy + layout.boardHeight)
            gx += 4
        }
        var gy = 4
        while (gy < layout.gridHeight) {
            val ly = oy + (layout.gridHeight - gy) * cs
            shapes.line(ox, ly, ox + layout.boardWidth, ly)
            gy += 4
        }

        shapes.end()
    }

    private fun drawVectorFood(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        food: GridPoint,
        foodStyle: FoodStyle,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val fx = ox + (food.x + 0.5f) * cs
        val fy = oy + (layout.gridHeight - 0.5f - food.y) * cs
        val pulse = if (reducedMotion) 1f else 0.94f + 0.09f * sin(elapsedTime * 6.5f)

        when (foodStyle) {
            FoodStyle.APPLE, FoodStyle.PLASMA -> StylePreviewPrimitives.drawClassicApple(shapes, fx, fy, cs * 0.88f * pulse)
            FoodStyle.CHERRY -> StylePreviewPrimitives.drawTwinCherries(shapes, fx, fy, cs * 0.90f * pulse)
            FoodStyle.GEM -> StylePreviewPrimitives.drawFacetedGem(shapes, fx, fy, cs * 0.86f * pulse)
            FoodStyle.ORB -> drawFoodOrb(shapes, layout, food, ox, oy, reducedMotion)
        }
    }

    private fun drawFoodGlow(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        food: GridPoint,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val fx = ox + (food.x + 0.5f) * cs
        val fy = oy + (layout.gridHeight - 0.5f - food.y) * cs
        val pulse = if (reducedMotion) 1f else 0.92f + 0.11f * sin(elapsedTime * 6.5f)
        val r = cs * 0.36f * pulse

        scratchColor.set(COLOR_ORB)
        scratchColor.a = 0.24f
        shapes.color = scratchColor
        shapes.circle(fx, fy, r * 2.0f, 20)

        scratchColor.a = 0.40f
        shapes.color = scratchColor
        shapes.circle(fx, fy, r * 1.35f, 18)
    }

    private fun drawFoodSprite(
        batch: SpriteBatch,
        region: TextureRegion,
        layout: BoardLayout,
        food: GridPoint,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val fx = ox + (food.x + 0.5f) * cs
        val fy = oy + (layout.gridHeight - 0.5f - food.y) * cs
        val pulse = if (reducedMotion) 1f else 0.94f + 0.08f * sin(elapsedTime * 6.5f)
        val size = cs * 1.14f * pulse
        val aspect = region.regionWidth.toFloat() / region.regionHeight.toFloat().coerceAtLeast(1f)
        val drawH = size
        val drawW = drawH * aspect
        batch.color = Color.WHITE
        batch.draw(
            region,
            fx - drawW * 0.5f,
            fy - drawH * 0.5f,
            drawW * 0.5f,
            drawH * 0.5f,
            drawW,
            drawH,
            1f,
            1f,
            0f,
        )
    }

    private fun drawFoodOrb(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        food: GridPoint,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val fx = ox + (food.x + 0.5f) * cs
        val fy = oy + (layout.gridHeight - 0.5f - food.y) * cs
        val pulse = if (reducedMotion) 1f else 0.92f + 0.11f * sin(elapsedTime * 6.5f)
        val r = cs * 0.34f * pulse

        // Outer neon coral aura (identical feel to ZoneCapture orbs).
        scratchColor.set(COLOR_ORB)
        if (!reducedMotion) {
            scratchColor.a = 0.20f
            shapes.color = scratchColor
            shapes.circle(fx, fy, r * 1.95f, 20)

            scratchColor.a = 0.45f
            shapes.color = scratchColor
            shapes.circle(fx, fy, r * 1.32f, 18)
        } else {
            scratchColor.a = 0.30f
            shapes.color = scratchColor
            shapes.circle(fx, fy, r * 1.38f, 18)
        }

        // Solid coral orb + bright hot center.
        shapes.color = COLOR_ORB
        shapes.circle(fx, fy, r, 18)

        shapes.color = COLOR_ORB_CORE
        shapes.circle(fx, fy, r * 0.44f, 14)
    }

    private fun drawBonusRingAndAura(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        bonus: BonusFoodState,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val bx = ox + (bonus.position.x + 0.5f) * cs
        val by = oy + (layout.gridHeight - 0.5f - bonus.position.y) * cs
        val frac = bonus.fractionRemaining
        val urgencyPulse = if (!reducedMotion && frac < 0.30f) {
            0.78f + 0.25f * sin(elapsedTime * 18f)
        } else {
            1f
        }
        val er = cs * 0.38f * urgencyPulse

        val ringR = cs * 0.58f
        val ringSegments = 24
        val activeSegs = (ringSegments * frac).toInt().coerceIn(1, ringSegments)
        scratchColor.set(COLOR_BONUS).lerp(COLOR_ORB, (1f - frac) * 0.55f)
        scratchColor.a = 0.78f
        shapes.color = scratchColor
        val ringThick = (cs * 0.09f).coerceAtLeast(2f)
        for (k in 0 until activeSegs) {
            val a1 = HALF_PI - k * (TWO_PI / ringSegments)
            val a2 = HALF_PI - (k + 1) * (TWO_PI / ringSegments)
            shapes.rectLine(
                bx + cos(a1) * ringR,
                by + sin(a1) * ringR,
                bx + cos(a2) * ringR,
                by + sin(a2) * ringR,
                ringThick,
            )
        }

        scratchColor.set(COLOR_BONUS)
        scratchColor.a = 0.26f
        shapes.color = scratchColor
        shapes.circle(bx, by, er * 1.78f, 18)
    }

    private fun drawBonusSprite(
        batch: SpriteBatch,
        region: TextureRegion,
        layout: BoardLayout,
        bonus: BonusFoodState,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val bx = ox + (bonus.position.x + 0.5f) * cs
        val by = oy + (layout.gridHeight - 0.5f - bonus.position.y) * cs
        val frac = bonus.fractionRemaining
        val urgencyPulse = if (!reducedMotion && frac < 0.30f) {
            0.84f + 0.20f * sin(elapsedTime * 18f)
        } else {
            1f
        }
        val drawH = cs * 1.24f * urgencyPulse
        val aspect = region.regionWidth.toFloat() / region.regionHeight.toFloat().coerceAtLeast(1f)
        val drawW = drawH * aspect
        val rotDeg = if (reducedMotion) 0f else Math.toDegrees(bonusSpinAngle.toDouble()).toFloat()
        batch.color = Color.WHITE
        batch.draw(
            region,
            bx - drawW * 0.5f,
            by - drawH * 0.5f,
            drawW * 0.5f,
            drawH * 0.5f,
            drawW,
            drawH,
            1f,
            1f,
            rotDeg,
        )
    }

    private fun drawBonusOrb(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        bonus: BonusFoodState,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val cs = layout.cellSize
        val bx = ox + (bonus.position.x + 0.5f) * cs
        val by = oy + (layout.gridHeight - 0.5f - bonus.position.y) * cs
        val frac = bonus.fractionRemaining
        val urgencyPulse = if (!reducedMotion && frac < 0.30f) {
            0.78f + 0.25f * sin(elapsedTime * 18f)
        } else {
            1f
        }
        val er = cs * 0.38f * urgencyPulse

        // Radial countdown ring around the bonus orb.
        val ringR = cs * 0.56f
        val ringSegments = 24
        val activeSegs = (ringSegments * frac).toInt().coerceIn(1, ringSegments)
        scratchColor.set(COLOR_BONUS).lerp(COLOR_ORB, (1f - frac) * 0.55f)
        scratchColor.a = 0.72f
        shapes.color = scratchColor
        val ringThick = (cs * 0.09f).coerceAtLeast(2f)
        for (k in 0 until activeSegs) {
            val a1 = HALF_PI - k * (TWO_PI / ringSegments)
            val a2 = HALF_PI - (k + 1) * (TWO_PI / ringSegments)
            shapes.rectLine(
                bx + cos(a1) * ringR,
                by + sin(a1) * ringR,
                bx + cos(a2) * ringR,
                by + sin(a2) * ringR,
                ringThick,
            )
        }

        // Outer amber aura (only subtle when animations are off).
        scratchColor.set(COLOR_BONUS)
        scratchColor.a = if (reducedMotion) 0.14f else 0.24f
        shapes.color = scratchColor
        shapes.circle(bx, by, er * (if (reducedMotion) 1.40f else 1.72f), 18)

        val baseAngle = if (reducedMotion) 0f else bonusSpinAngle
        val outerR = er * 1.32f
        val innerR = er * 0.54f

        // 6 rotating golden star spikes.
        shapes.color = COLOR_BONUS
        for (k in 0 until 6) {
            val a = baseAngle + k * (TWO_PI / 6f)
            val tipX = bx + cos(a) * outerR
            val tipY = by + sin(a) * outerR
            val leftX = bx + cos(a - 0.36f) * innerR
            val leftY = by + sin(a - 0.36f) * innerR
            val rightX = bx + cos(a + 0.36f) * innerR
            val rightY = by + sin(a + 0.36f) * innerR
            shapes.triangle(tipX, tipY, leftX, leftY, rightX, rightY)
        }

        // Counter-rotating bright gold diamond core.
        val coreAngle = -baseAngle * 0.7f
        val coreR = er * 0.70f
        val ax = bx + cos(coreAngle) * coreR
        val ay = by + sin(coreAngle) * coreR
        val cx = bx + cos(coreAngle + HALF_PI) * coreR
        val cy = by + sin(coreAngle + HALF_PI) * coreR
        val dx = bx - cos(coreAngle) * coreR
        val dy = by - sin(coreAngle) * coreR
        val ex = bx - cos(coreAngle + HALF_PI) * coreR
        val ey = by - sin(coreAngle + HALF_PI) * coreR
        shapes.color = COLOR_BONUS_CORE
        shapes.triangle(ax, ay, cx, cy, dx, dy)
        shapes.triangle(ax, ay, dx, dy, ex, ey)

        shapes.color = Color.WHITE
        shapes.circle(bx, by, er * 0.26f, 10)
    }

    private fun computeSnakeWorldPoints(
        layout: BoardLayout,
        sim: SnakeSimulation,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ): Int {
        val segs = sim.segments
        val count = segs.size
        if (count == 0) return 0
        if (count > segXs.size) {
            segXs = FloatArray(count)
            segYs = FloatArray(count)
        }

        val prev = sim.previousSegments
        val interp = if (reducedMotion || sim.phase != GamePhase.PLAYING || prev.size < 2) {
            1f
        } else {
            sim.stepProgress.coerceIn(0f, 1f)
        }

        val cs = layout.cellSize
        val gh = layout.gridHeight
        for (i in 0 until count) {
            val cur = segs[i]
            val p = if (i < prev.size) prev[i] else cur
            val dx = cur.x - p.x
            val dy = cur.y - p.y
            val canInterp = abs(dx) <= 1 && abs(dy) <= 1 && (i == 0 || i == count - 1)
            val gx = if (canInterp) p.x + dx * interp else cur.x.toFloat()
            val gy = if (canInterp) p.y + dy * interp else cur.y.toFloat()
            segXs[i] = ox + (gx + 0.5f) * cs
            segYs[i] = oy + (gh - 0.5f - gy) * cs
        }
        return count
    }

    private fun drawClassicSnake(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        sim: SnakeSimulation,
        count: Int,
    ) {
        if (count <= 0) return
        val segs = sim.segments
        val cs = layout.cellSize

        // Crisp darker green outline pass.
        shapes.color = COLOR_CLASSIC_BORDER
        for (i in count - 1 downTo 0) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.22f
            val w = cs * 0.74f * taper
            shapes.circle(segXs[i], segYs[i], w * 0.5f, 14)
            if (i + 1 < count && isAdjacent(segs[i], segs[i + 1])) {
                shapes.rectLine(segXs[i], segYs[i], segXs[i + 1], segYs[i + 1], w)
            }
        }

        // Solid emerald green body fill pass.
        shapes.color = COLOR_CLASSIC_BODY
        for (i in count - 1 downTo 0) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.22f
            val w = cs * 0.60f * taper
            shapes.circle(segXs[i], segYs[i], w * 0.5f, 14)
            if (i + 1 < count && isAdjacent(segs[i], segs[i + 1])) {
                shapes.rectLine(segXs[i], segYs[i], segXs[i + 1], segYs[i + 1], w)
            }
        }

        // Friendly rounded head with directional eyes.
        StylePreviewPrimitives.drawClassicSnakeHead(shapes, segXs[0], segYs[0], cs * 0.94f, sim.direction)
    }

    private fun drawPixelSnake(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        sim: SnakeSimulation,
        count: Int,
    ) {
        if (count <= 0) return
        val cs = layout.cellSize
        val outer = cs * 0.84f
        val inner = cs * 0.68f
        val bevel = (inner * 0.16f).coerceAtLeast(1.8f)

        for (i in count - 1 downTo 1) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.18f
            val o = outer * taper
            val inn = inner * taper
            val cx = segXs[i]
            val cy = segYs[i]

            shapes.color = COLOR_PIXEL_BORDER
            shapes.rect(cx - o * 0.5f, cy - o * 0.5f, o, o)
            shapes.color = COLOR_PIXEL_BODY
            shapes.rect(cx - inn * 0.5f, cy - inn * 0.5f, inn, inn)
            shapes.color = COLOR_PIXEL_HIGHLIGHT
            shapes.rect(cx - inn * 0.5f, cy + inn * 0.5f - bevel, inn, bevel)
        }

        StylePreviewPrimitives.drawPixelSnakeHead(shapes, segXs[0], segYs[0], cs * 0.96f, sim.direction)
    }

    private fun drawSnakeUnderGlow(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        sim: SnakeSimulation,
        count: Int,
        reducedMotion: Boolean,
    ) {
        if (count <= 0) return
        val segs = sim.segments
        val cs = layout.cellSize
        val pulse = if (reducedMotion) 0.90f else 0.84f + 0.16f * sin(elapsedTime * 7.5f)

        for (i in 0 until count) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.34f
            val rippleBoost = computeRippleBoost(t)
            val w = cs * (0.70f + rippleBoost * 0.12f) * taper
            val r = w * 0.5f

            scratchColor.set(COLOR_ACCENT_CYAN).lerp(COLOR_ACCENT_EMERALD, t * 0.85f)
            scratchColor.a = 0.32f * pulse
            shapes.color = scratchColor
            shapes.circle(segXs[i], segYs[i], r, 12)

            if (i + 1 < count && isAdjacent(segs[i], segs[i + 1])) {
                shapes.rectLine(segXs[i], segYs[i], segXs[i + 1], segYs[i + 1], w * 0.86f)
            }
        }
    }

    private fun drawSnakeSprites(
        batch: SpriteBatch,
        sprites: SnakeSprites,
        layout: BoardLayout,
        sim: SnakeSimulation,
        count: Int,
        @Suppress("UNUSED_PARAMETER") ox: Float,
        @Suppress("UNUSED_PARAMETER") oy: Float,
        @Suppress("UNUSED_PARAMETER") reducedMotion: Boolean,
    ) {
        if (count <= 0) return
        val segs = sim.segments
        val cs = layout.cellSize
        val headRegion = sprites.snakeHeadRegion ?: return
        val bodyRegion = sprites.snakeBodyRegion ?: return
        val tailRegion = sprites.snakeTailRegion ?: return

        // Draw tail -> body -> head so head and forward segments overlap naturally.
        for (i in count - 1 downTo 1) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val rippleBoost = computeRippleBoost(t)
            val taper = 1f - t * 0.24f

            if (i == count - 1) {
                val angleDeg = normalizedNeighborAngleDeg(from = segs[i], to = segs[i - 1])
                val drawH = cs * 0.94f
                val aspect = tailRegion.regionWidth.toFloat() / tailRegion.regionHeight.toFloat().coerceAtLeast(1f)
                val drawW = drawH * aspect
                batch.color = Color.WHITE
                batch.draw(
                    tailRegion,
                    segXs[i] - drawW * 0.5f,
                    segYs[i] - drawH * 0.5f,
                    drawW * 0.5f,
                    drawH * 0.5f,
                    drawW,
                    drawH,
                    1f,
                    1f,
                    angleDeg,
                )
            } else {
                val angleDeg = normalizedNeighborAngleDeg(from = segs[i], to = segs[i - 1])
                val drawH = cs * (0.96f + rippleBoost * 0.18f) * taper
                val aspect = bodyRegion.regionWidth.toFloat() / bodyRegion.regionHeight.toFloat().coerceAtLeast(1f)
                val drawW = drawH * aspect
                if (rippleBoost > 0.05f) {
                    val tint = 1f + rippleBoost * 0.15f
                    batch.setColor(tint.coerceAtMost(1f), 1f, 1f, 1f)
                } else {
                    batch.color = Color.WHITE
                }
                batch.draw(
                    bodyRegion,
                    segXs[i] - drawW * 0.5f,
                    segYs[i] - drawH * 0.5f,
                    drawW * 0.5f,
                    drawH * 0.5f,
                    drawW,
                    drawH,
                    1f,
                    1f,
                    angleDeg,
                )
            }
        }

        // Head sprite (index 0) rotated by active heading.
        val headAngle = when (sim.direction) {
            Direction.UP, Direction.NONE -> 0f
            Direction.LEFT -> 90f
            Direction.DOWN -> 180f
            Direction.RIGHT -> 270f
        }
        val headH = cs * 1.28f
        val headAspect = headRegion.regionWidth.toFloat() / headRegion.regionHeight.toFloat().coerceAtLeast(1f)
        val headW = headH * headAspect
        batch.color = Color.WHITE
        batch.draw(
            headRegion,
            segXs[0] - headW * 0.5f,
            segYs[0] - headH * 0.5f,
            headW * 0.5f,
            headH * 0.5f,
            headW,
            headH,
            1f,
            1f,
            headAngle,
        )
    }

    private fun normalizedNeighborAngleDeg(from: GridPoint, to: GridPoint): Float {
        val rawDx = to.x - from.x
        val rawDy = to.y - from.y
        val dx = when {
            rawDx > 1 -> -1
            rawDx < -1 -> 1
            else -> rawDx
        }
        val dy = when {
            rawDy > 1 -> -1
            rawDy < -1 -> 1
            else -> rawDy
        }
        // Grid Y increases downward; world Y increases upward.
        val wx = dx.toFloat()
        val wy = -dy.toFloat()
        if (wx == 0f && wy == 0f) return 0f
        return Math.toDegrees(atan2(wy.toDouble(), wx.toDouble())).toFloat() - 90f
    }

    private fun drawSnake(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        sim: SnakeSimulation,
        count: Int,
        reducedMotion: Boolean,
    ) {
        if (count <= 0) return
        val segs = sim.segments
        val cs = layout.cellSize
        val pulse = if (reducedMotion) 0.90f else 0.84f + 0.16f * sin(elapsedTime * 7.5f)

        // Pass 1: Soft outer neon cyan aura ribbon.
        for (i in 0 until count) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.36f
            val w = cs * 0.84f * taper
            val r = w * 0.5f

            scratchColor.set(COLOR_ACCENT_CYAN).lerp(COLOR_SNAKE_TAIL_GLOW, t)
            scratchColor.a = 0.26f * pulse
            shapes.color = scratchColor
            shapes.circle(segXs[i], segYs[i], r, 12)

            if (i + 1 < count && isAdjacent(segs[i], segs[i + 1])) {
                shapes.rectLine(segXs[i], segYs[i], segXs[i + 1], segYs[i + 1], w)
            }
        }

        // Pass 2: Main vibrant neon body (cyan head transitioning smoothly into emerald-cyan body).
        for (i in 0 until count) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.34f
            val rippleBoost = computeRippleBoost(t)
            val w = cs * (0.62f + rippleBoost * 0.14f) * taper
            val r = w * 0.5f

            scratchColor.set(COLOR_ACCENT_CYAN).lerp(COLOR_ACCENT_EMERALD, t * 0.85f)
            if (rippleBoost > 0.05f) {
                scratchColor.lerp(Color.WHITE, rippleBoost * 0.45f)
            }
            scratchColor.a = 0.96f
            shapes.color = scratchColor
            shapes.circle(segXs[i], segYs[i], r, 12)

            if (i + 1 < count && isAdjacent(segs[i], segs[i + 1])) {
                shapes.rectLine(segXs[i], segYs[i], segXs[i + 1], segYs[i + 1], w)
            }
        }

        // Pass 3: Hot bright inner energy core (matching ZoneCapture's active trail core).
        for (i in 0 until count) {
            val t = if (count > 1) i.toFloat() / (count - 1).toFloat() else 0f
            val taper = 1f - t * 0.40f
            val w = cs * 0.24f * taper
            val r = w * 0.5f

            scratchColor2.set(COLOR_SNAKE_CORE).lerp(COLOR_TEXT_CYAN, t)
            scratchColor2.a = 0.92f
            shapes.color = scratchColor2
            shapes.circle(segXs[i], segYs[i], r, 10)

            if (i + 1 < count && isAdjacent(segs[i], segs[i + 1])) {
                shapes.rectLine(segXs[i], segYs[i], segXs[i + 1], segYs[i + 1], w)
            }
        }

        // Pass 4: Crisp ZoneCapture-style directional chevron head on top of segment 0.
        drawSnakeHead(shapes, segXs[0], segYs[0], cs, sim.direction, reducedMotion)
    }

    private fun drawSnakeHead(
        shapes: ShapeRenderer,
        px: Float,
        py: Float,
        cs: Float,
        dir: Direction,
        reducedMotion: Boolean,
    ) {
        val r = cs * 0.48f
        val pulse = if (reducedMotion) 1f else 0.94f + 0.10f * sin(elapsedTime * 8f)

        // Glowing cyan head halo.
        scratchColor.set(COLOR_ACCENT_CYAN)
        scratchColor.a = 0.30f
        shapes.color = scratchColor
        shapes.circle(px, py, r * 1.50f * pulse, 16)

        val resolvedDir = if (dir == Direction.NONE) Direction.UP else dir
        val fx = resolvedDir.dx.toFloat()
        val fy = -resolvedDir.dy.toFloat()
        val perpX = -fy
        val perpY = fx

        // Outer neon cyan chevron.
        val tipX = px + fx * r * 1.24f
        val tipY = py + fy * r * 1.24f
        val leftX = px - fx * r * 0.80f + perpX * r * 0.94f
        val leftY = py - fy * r * 0.80f + perpY * r * 0.94f
        val rightX = px - fx * r * 0.80f - perpX * r * 0.94f
        val rightY = py - fy * r * 0.80f - perpY * r * 0.94f
        val notchX = px - fx * r * 0.28f
        val notchY = py - fy * r * 0.28f

        shapes.color = COLOR_ACCENT_CYAN
        shapes.triangle(tipX, tipY, leftX, leftY, notchX, notchY)
        shapes.triangle(tipX, tipY, notchX, notchY, rightX, rightY)

        // Bright white inner chevron core.
        val ir = r * 0.64f
        val iTipX = px + fx * ir * 1.15f
        val iTipY = py + fy * ir * 1.15f
        val iLeftX = px - fx * ir * 0.68f + perpX * ir * 0.78f
        val iLeftY = py - fy * ir * 0.68f + perpY * ir * 0.78f
        val iRightX = px - fx * ir * 0.68f - perpX * ir * 0.78f
        val iRightY = py - fy * ir * 0.68f - perpY * ir * 0.78f
        val iNotchX = px - fx * ir * 0.24f
        val iNotchY = py - fy * ir * 0.24f

        shapes.color = COLOR_PLAYER
        shapes.triangle(iTipX, iTipY, iLeftX, iLeftY, iNotchX, iNotchY)
        shapes.triangle(iTipX, iTipY, iNotchX, iNotchY, iRightX, iRightY)
    }

    private fun drawArenaOutline(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        wallMode: WallMode,
        ox: Float,
        oy: Float,
        reducedMotion: Boolean,
    ) {
        val bw = layout.boardWidth
        val bh = layout.boardHeight

        shapes.begin(ShapeRenderer.ShapeType.Line)
        if (wallMode == WallMode.SOLID) {
            // Outer glow border + crisp inner neon cyan frame (exact ZoneCapture look).
            scratchColor.set(COLOR_BORDER_OUTLINE)
            scratchColor.a = 0.38f
            shapes.color = scratchColor
            shapes.rect(ox - 2f, oy - 2f, bw + 4f, bh + 4f)

            scratchColor.a = 0.95f
            shapes.color = scratchColor
            shapes.rect(ox, oy, bw, bh)
        } else {
            // Wrap-around portal indicator: dashed emerald-cyan edge segments.
            val pulse = if (reducedMotion) 0.85f else 0.72f + 0.24f * sin(elapsedTime * 5f)
            scratchColor.set(COLOR_ACCENT_EMERALD)
            scratchColor.a = pulse
            shapes.color = scratchColor

            val dashLen = 16f
            val gapLen = 10f
            val step = dashLen + gapLen
            var x = 0f
            while (x < bw) {
                val endX = (x + dashLen).coerceAtMost(bw)
                shapes.line(ox + x, oy, ox + endX, oy)
                shapes.line(ox + x, oy + bh, ox + endX, oy + bh)
                x += step
            }
            var y = 0f
            while (y < bh) {
                val endY = (y + dashLen).coerceAtMost(bh)
                shapes.line(ox, oy + y, ox, oy + endY)
                shapes.line(ox + bw, oy + y, ox + bw, oy + endY)
                y += step
            }
        }
        shapes.end()
    }

    private fun drawShockwaves(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        ox: Float,
        oy: Float,
    ) {
        for (i in shockwaves.indices) {
            val s = shockwaves[i]
            if (!s.active) continue
            val t = (s.age / s.duration).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t)
            val rad = s.maxRadius * eased
            val alpha = (1f - t) * 0.38f
            if (alpha <= 0.01f || rad <= 1f) continue

            scratchColor.set(s.color)
            scratchColor.a = alpha
            shapes.color = scratchColor
            val thickness = (layout.cellSize * 0.22f) * (1f - t * 0.5f)
            val segments = 24
            for (k in 0 until segments) {
                val a1 = k * (TWO_PI / segments)
                val a2 = (k + 1) * (TWO_PI / segments)
                shapes.rectLine(
                    ox + s.localX + cos(a1) * rad,
                    oy + s.localY + sin(a1) * rad,
                    ox + s.localX + cos(a2) * rad,
                    oy + s.localY + sin(a2) * rad,
                    thickness,
                )
            }
        }
    }

    private fun drawParticles(shapes: ShapeRenderer, ox: Float, oy: Float) {
        for (i in particles.indices) {
            val p = particles[i]
            if (!p.active) continue
            val alpha = (1f - p.age / p.duration).coerceIn(0f, 1f)
            scratchColor.set(p.color)
            scratchColor.a = alpha
            shapes.color = scratchColor
            val size = p.size * (0.4f + 0.6f * alpha)
            shapes.circle(ox + p.x, oy + p.y, size, 8)
        }
    }

    private fun drawImpactFlash(
        shapes: ShapeRenderer,
        layout: BoardLayout,
        ox: Float,
        oy: Float,
    ) {
        if (impactFlashAlpha <= 0.01f) return
        scratchColor.set(impactFlashColor)
        scratchColor.a = impactFlashAlpha
        shapes.color = scratchColor
        shapes.rect(ox, oy, layout.boardWidth, layout.boardHeight)
    }

    private fun drawFloatingTexts(
        batch: SpriteBatch,
        font: BitmapFont,
        ox: Float,
        oy: Float,
    ) {
        var anyActive = false
        for (i in floatingTexts.indices) {
            if (floatingTexts[i].active) {
                anyActive = true
                break
            }
        }
        if (!anyActive) return

        val prevScaleX = font.data.scaleX
        val prevScaleY = font.data.scaleY
        scratchColor2.set(font.color)

        batch.begin()
        for (i in floatingTexts.indices) {
            val ft = floatingTexts[i]
            if (!ft.active) continue
            val t = (ft.age / ft.duration).coerceIn(0f, 1f)
            val alpha = if (t < 0.7f) 1f else (1f - (t - 0.7f) / 0.3f).coerceIn(0f, 1f)

            font.data.setScale(ft.scale * fontScaleFactor)
            glyphLayout.setText(font, ft.text)
            val tx = ox + ft.x - glyphLayout.width * 0.5f
            val ty = oy + ft.y + glyphLayout.height * 0.5f

            font.setColor(0.03f, 0.05f, 0.10f, alpha * 0.85f)
            font.draw(batch, glyphLayout, tx + 1.5f, ty - 1.5f)

            font.setColor(ft.color.r, ft.color.g, ft.color.b, alpha)
            font.draw(batch, glyphLayout, tx, ty)
        }
        batch.end()

        font.data.setScale(prevScaleX, prevScaleY)
        font.color = scratchColor2
    }

    private fun computeRippleBoost(segmentFraction: Float): Float {
        if (eatRippleProgress < 0f) return 0f
        val dist = abs(segmentFraction - eatRippleProgress)
        return (1f - dist / 0.22f).coerceIn(0f, 1f)
    }

    private fun isAdjacent(a: GridPoint, b: GridPoint): Boolean =
        abs(a.x - b.x) + abs(a.y - b.y) == 1

    private fun stepEffects(dt: Float) {
        for (i in shockwaves.indices) {
            val s = shockwaves[i]
            if (!s.active) continue
            s.age += dt
            if (s.age >= s.duration) s.active = false
        }

        val damp = 0.08f.pow(dt)
        for (i in particles.indices) {
            val p = particles[i]
            if (!p.active) continue
            p.age += dt
            if (p.age >= p.duration) {
                p.active = false
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= damp
                p.vy *= damp
            }
        }

        for (i in floatingTexts.indices) {
            val ft = floatingTexts[i]
            if (!ft.active) continue
            ft.age += dt
            if (ft.age >= ft.duration) {
                ft.active = false
            } else {
                ft.y += ft.vy * dt
            }
        }
    }

    private fun spawnShockwave(
        localX: Float,
        localY: Float,
        maxRadius: Float,
        duration: Float,
        color: Color,
    ) {
        val s = shockwaves[nextShockwaveSlot]
        nextShockwaveSlot = (nextShockwaveSlot + 1) % shockwaves.size
        s.localX = localX
        s.localY = localY
        s.maxRadius = maxRadius
        s.age = 0f
        s.duration = duration
        s.color.set(color)
        s.active = true
    }

    private fun spawnBurst(
        localX: Float,
        localY: Float,
        count: Int,
        speed: Float,
        primaryColor: Color,
        secondaryColor: Color,
    ) {
        for (i in 0 until count) {
            val p = particles[nextParticleSlot]
            nextParticleSlot = (nextParticleSlot + 1) % particles.size
            val angle = Random.nextFloat() * TWO_PI
            val spd = speed * (0.35f + Random.nextFloat() * 0.75f)
            p.x = localX
            p.y = localY
            p.vx = cos(angle) * spd
            p.vy = sin(angle) * spd
            p.age = 0f
            p.duration = 0.28f + Random.nextFloat() * 0.30f
            p.size = 2.4f + Random.nextFloat() * 2.8f
            p.color.set(if (i % 2 == 0) primaryColor else secondaryColor)
            p.active = true
        }
    }

    private fun spawnFloatingText(
        text: String,
        localX: Float,
        localY: Float,
        scale: Float,
        color: Color,
    ) {
        val ft = floatingTexts[nextTextSlot]
        nextTextSlot = (nextTextSlot + 1) % floatingTexts.size
        ft.text = text
        ft.x = localX
        ft.y = localY
        ft.vy = 28f
        ft.age = 0f
        ft.duration = 0.90f
        ft.scale = scale
        ft.color.set(color)
        ft.active = true
    }

    private fun addTrauma(amount: Float) {
        trauma = (trauma + amount).coerceIn(0f, 1f)
    }

    private fun stepShake(dt: Float, reducedMotion: Boolean) {
        if (reducedMotion || trauma <= 0f) {
            trauma = 0f
            shakeOffsetX = 0f
            shakeOffsetY = 0f
            return
        }
        trauma = (trauma - 2.6f * dt).coerceAtLeast(0f)
        val mag = trauma * trauma * MAX_SHAKE_OFFSET
        shakeOffsetX = (Random.nextFloat() * 2f - 1f) * mag
        shakeOffsetY = (Random.nextFloat() * 2f - 1f) * mag
    }

    private fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private class Shockwave {
        var localX = 0f
        var localY = 0f
        var maxRadius = 40f
        var age = 0f
        var duration = 0.40f
        val color = Color(1f, 1f, 1f, 1f)
        var active = false
    }

    private class Particle {
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var age = 0f
        var duration = 0.42f
        var size = 3f
        val color = Color(1f, 1f, 1f, 1f)
        var active = false
    }

    private class FloatingText {
        var text = ""
        var x = 0f
        var y = 0f
        var vy = 26f
        var age = 0f
        var duration = 0.90f
        var scale = 1f
        val color = Color(1f, 1f, 1f, 1f)
        var active = false
    }

    companion object {
        private const val MAX_SHOCKWAVES = 10
        private const val MAX_PARTICLES = 160
        private const val MAX_FLOATING_TEXTS = 12
        private const val MAX_SHAKE_OFFSET = 10f
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val HALF_PI = (PI * 0.5).toFloat()

        // Shared ZoneCapture dark-neon color palette.
        private val COLOR_ARENA_BG = Color.valueOf("0B1020")
        private val COLOR_FRAME_FILL = Color.valueOf("157B9D")
        private val COLOR_WRAP_FRAME_FILL = Color.valueOf("0F5A52")
        private val COLOR_GRID_MINOR = Color(0.11f, 0.17f, 0.29f, 0.20f)
        private val COLOR_GRID_MAJOR = Color(0.14f, 0.22f, 0.36f, 0.34f)
        private val COLOR_BORDER_OUTLINE = Color.valueOf("22D3EE")
        private val COLOR_ACCENT_CYAN = Color.valueOf("22D3EE")
        private val COLOR_ACCENT_EMERALD = Color.valueOf("34D399")
        private val COLOR_SNAKE_TAIL_GLOW = Color.valueOf("0E7490")
        private val COLOR_SNAKE_CORE = Color.valueOf("A7F3D0")
        private val COLOR_ORB = Color.valueOf("FB7185")
        private val COLOR_ORB_CORE = Color.valueOf("FFF1F2")
        private val COLOR_BONUS = Color.valueOf("F59E0B")
        private val COLOR_BONUS_CORE = Color.valueOf("FDE68A")
        private val COLOR_PLAYER = Color.valueOf("F8FAFC")
        private val COLOR_TEXT_CYAN = Color.valueOf("67E8F9")
        private val COLOR_TEXT_GOLD = Color.valueOf("FDE047")
        private val COLOR_CLASSIC_BORDER = Color.valueOf("15803D")
        private val COLOR_CLASSIC_BODY = Color.valueOf("22C55E")
        private val COLOR_PIXEL_BORDER = Color.valueOf("3F6212")
        private val COLOR_PIXEL_BODY = Color.valueOf("84CC16")
        private val COLOR_PIXEL_HIGHLIGHT = Color.valueOf("BEF264")
    }
}
