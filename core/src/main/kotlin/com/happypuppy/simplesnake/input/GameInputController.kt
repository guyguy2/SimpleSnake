package com.happypuppy.simplesnake.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Direction
import com.happypuppy.simplesnake.ui.GameUiPalette
import com.happypuppy.simplesnake.ui.GameUiPrimitives
import com.happypuppy.simplesnake.ui.HitRect
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Dual-mode input controller matching ZoneCapture:
 * 1. Swipe-anywhere steering with dp-scaled threshold and instant drag-origin reset
 *    so rapid continuous turns (UP -> RIGHT -> DOWN) queue smoothly into the 2-step buffer.
 * 2. Bottom touch-pad mode (ControlMode.DPAD): full-width bottom pad below the arena
 *    with a responsive centered neon D-pad graphic.
 */
class GameInputController(
    private val onDirection: (Direction) -> Unit,
    private val densityProvider: () -> Float = { Gdx.graphics.density },
    private val backBufferWidthProvider: () -> Int = {
        Gdx.graphics?.backBufferWidth?.takeIf { it > 0 } ?: Gdx.graphics?.width ?: 0
    },
) {
    var controlMode: ControlMode = ControlMode.SWIPE
        set(value) {
            if (field != value) {
                field = value
                reset()
            }
        }

    var inputEnabled: Boolean = false

    private var activePointer: Int = -1
    private var anchorX: Float = 0f
    private var anchorY: Float = 0f

    private var knobOffsetX: Float = 0f
    private var knobOffsetY: Float = 0f
    private var activeDpadDirection: Direction = Direction.NONE

    private var worldWidth: Float = 540f
    private var worldHeight: Float = 960f
    private var safeBottomInset: Float = 0f
    private var safeLeftInset: Float = 0f
    private var safeRightInset: Float = 0f
    private var bottomZoneTopY: Float = DEFAULT_BOTTOM_ZONE_HEIGHT
    private var cachedBottomPadBounds: HitRect = HitRect(0f, 0f, 0f, 0f)
    private var cachedDpadCenterX: Float = 270f
    private var cachedDpadCenterY: Float = 90f

    init {
        recomputePadGeometry()
    }

    fun setLayout(
        worldW: Float,
        worldH: Float,
        safeBottom: Float,
        bottomZoneTopY: Float = safeBottom + DEFAULT_BOTTOM_ZONE_HEIGHT,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
    ) {
        val clampedW = worldW.coerceAtLeast(1f)
        val clampedH = worldH.coerceAtLeast(1f)
        val clampedBottom = safeBottom.coerceAtLeast(0f)
        val clampedLeft = safeLeft.coerceAtLeast(0f)
        val clampedRight = safeRight.coerceAtLeast(0f)
        val minTop = clampedBottom + DPAD_RADIUS * 2f + 16f
        val maxTop = (clampedH * 0.45f).coerceAtLeast(minTop)
        val clampedZoneTop = bottomZoneTopY.coerceIn(minTop, maxTop)
        if (clampedW == worldWidth &&
            clampedH == worldHeight &&
            clampedBottom == safeBottomInset &&
            clampedLeft == safeLeftInset &&
            clampedRight == safeRightInset &&
            clampedZoneTop == this.bottomZoneTopY
        ) {
            return
        }
        worldWidth = clampedW
        worldHeight = clampedH
        safeBottomInset = clampedBottom
        safeLeftInset = clampedLeft
        safeRightInset = clampedRight
        this.bottomZoneTopY = clampedZoneTop
        recomputePadGeometry()
    }

    private fun recomputePadGeometry() {
        val padX = safeLeftInset + BOTTOM_PAD_SIDE_MARGIN
        val padY = safeBottomInset + BOTTOM_PAD_MARGIN_BOTTOM
        val padH = (bottomZoneTopY - padY - BOTTOM_PAD_MARGIN_TOP).coerceAtLeast(DPAD_RADIUS * 2f)
        val padW = (worldWidth - safeLeftInset - safeRightInset - BOTTOM_PAD_SIDE_MARGIN * 2f)
            .coerceAtLeast(DPAD_RADIUS * 2f)
        cachedBottomPadBounds = HitRect(padX, padY, padW, padH)
        cachedDpadCenterX = padX + padW * 0.5f
        cachedDpadCenterY = (padY + padH * 0.5f).coerceAtMost(worldHeight * 0.45f)
    }

    fun reset() {
        activePointer = -1
        anchorX = 0f
        anchorY = 0f
        knobOffsetX = 0f
        knobOffsetY = 0f
        activeDpadDirection = Direction.NONE
    }

    fun swipeThresholdWorld(): Float {
        val density = densityProvider().let { if (it.isFinite()) it else 2f }.coerceIn(0.75f, 4.5f)
        val physicalWidthPx = backBufferWidthProvider()
        return if (physicalWidthPx > 0) {
            val pxToWorld = worldWidth / physicalWidthPx.toFloat()
            (density * SWIPE_THRESHOLD_DP * pxToWorld).coerceIn(MIN_WORLD_SWIPE_THRESHOLD, MAX_WORLD_SWIPE_THRESHOLD)
        } else {
            (density * SWIPE_THRESHOLD_DP).coerceIn(MIN_WORLD_SWIPE_THRESHOLD, 48f)
        }
    }

    fun bottomPadBounds(): HitRect = cachedBottomPadBounds

    fun dpadCenter(): Pair<Float, Float> = cachedDpadCenterX to cachedDpadCenterY

    fun activeDirection(): Direction = activeDpadDirection

    fun knobOffset(): Pair<Float, Float> = knobOffsetX to knobOffsetY

    fun onTouchDown(pointer: Int, worldX: Float, worldY: Float): Boolean {
        if (!inputEnabled) return false
        if (activePointer != -1) return false

        return when (controlMode) {
            ControlMode.SWIPE -> {
                activePointer = pointer
                anchorX = worldX
                anchorY = worldY
                true
            }
            ControlMode.DPAD -> {
                if (worldY <= bottomZoneTopY) {
                    activePointer = pointer
                    anchorX = worldX
                    anchorY = worldY
                    knobOffsetX = 0f
                    knobOffsetY = 0f
                    activeDpadDirection = Direction.NONE
                    // Also allow quick tap directly on a cardinal arm of the D-pad.
                    val tapDx = worldX - cachedDpadCenterX
                    val tapDy = worldY - cachedDpadCenterY
                    val dist = hypot(tapDx, tapDy)
                    if (dist >= DPAD_RADIUS * DPAD_DEADZONE && dist <= DPAD_RADIUS * 1.15f) {
                        val dir = cardinalFromDelta(tapDx, tapDy)
                        activeDpadDirection = dir
                        onDirection(dir)
                        applyKnobForDirection(dir, liveDx = 0f, liveDy = 0f, threshold = swipeThresholdWorld())
                    }
                    true
                } else {
                    false
                }
            }
        }
    }

    fun onTouchDragged(pointer: Int, worldX: Float, worldY: Float): Boolean {
        if (!inputEnabled || pointer != activePointer) return false

        return when (controlMode) {
            ControlMode.SWIPE -> handleSwipeDrag(worldX, worldY)
            ControlMode.DPAD -> handleBottomPadSwipe(worldX, worldY)
        }
    }

    fun onTouchUp(pointer: Int): Boolean {
        if (pointer != activePointer) return false
        activePointer = -1
        knobOffsetX = 0f
        knobOffsetY = 0f
        activeDpadDirection = Direction.NONE
        return true
    }

    fun drawOverlay(shapes: ShapeRenderer) {
        if (controlMode != ControlMode.DPAD) return

        val pad = cachedBottomPadBounds
        val cx = cachedDpadCenterX
        val cy = cachedDpadCenterY
        val isActive = activePointer != -1
        val primary = GameUiPalette.ACCENT_PRIMARY
        val hud = GameUiPalette.SURFACE_HUD
        val elevated = GameUiPalette.SURFACE_ELEVATED
        val subtle = GameUiPalette.BORDER_SUBTLE

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        val padBorderColor = if (isActive) primary else subtle
        val padFillColor = if (isActive) PAD_FILL_ACTIVE else PAD_FILL_IDLE
        GameUiPrimitives.drawRoundedRectFilled(
            shapes = shapes,
            x = pad.x,
            y = pad.y,
            w = pad.w,
            h = pad.h,
            radius = 20f,
            color = padBorderColor,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes = shapes,
            x = pad.x + 1.5f,
            y = pad.y + 1.5f,
            w = (pad.w - 3f).coerceAtLeast(1f),
            h = (pad.h - 3f).coerceAtLeast(1f),
            radius = 18.5f,
            color = padFillColor,
        )

        // Outer centered D-pad disc.
        shapes.setColor(hud.r, hud.g, hud.b, 0.82f)
        shapes.circle(cx, cy, DPAD_RADIUS, 36)

        // Inner cross arms.
        shapes.setColor(elevated.r, elevated.g, elevated.b, 0.90f)
        shapes.rect(cx - 10f, cy - DPAD_RADIUS * 0.72f, 20f, DPAD_RADIUS * 1.44f)
        shapes.rect(cx - DPAD_RADIUS * 0.72f, cy - 10f, DPAD_RADIUS * 1.44f, 20f)

        // Cardinal chevrons.
        drawCardinalChevron(shapes, cx, cy + DPAD_RADIUS * 0.64f, Direction.UP, activeDpadDirection == Direction.UP, primary, subtle)
        drawCardinalChevron(shapes, cx, cy - DPAD_RADIUS * 0.64f, Direction.DOWN, activeDpadDirection == Direction.DOWN, primary, subtle)
        drawCardinalChevron(shapes, cx - DPAD_RADIUS * 0.64f, cy, Direction.LEFT, activeDpadDirection == Direction.LEFT, primary, subtle)
        drawCardinalChevron(shapes, cx + DPAD_RADIUS * 0.64f, cy, Direction.RIGHT, activeDpadDirection == Direction.RIGHT, primary, subtle)

        // Responsive thumb knob.
        shapes.setColor(primary.r, primary.g, primary.b, if (isActive) 0.90f else 0.52f)
        shapes.circle(cx + knobOffsetX, cy + knobOffsetY, KNOB_RADIUS, 28)

        shapes.end()

        shapes.begin(ShapeRenderer.ShapeType.Line)
        shapes.setColor(primary.r, primary.g, primary.b, if (isActive) 0.90f else 0.55f)
        shapes.circle(cx, cy, DPAD_RADIUS, 36)
        shapes.setColor(subtle.r, subtle.g, subtle.b, 0.55f)
        shapes.circle(cx, cy, DPAD_RADIUS * DPAD_DEADZONE, 24)
        shapes.end()
    }

    private fun handleSwipeDrag(worldX: Float, worldY: Float): Boolean {
        val threshold = swipeThresholdWorld()
        val dx = worldX - anchorX
        val dy = worldY - anchorY
        if (abs(dx) < threshold && abs(dy) < threshold) return false

        val dir = cardinalFromDelta(dx, dy)
        onDirection(dir)
        anchorX = worldX
        anchorY = worldY
        return true
    }

    private fun handleBottomPadSwipe(worldX: Float, worldY: Float): Boolean {
        val threshold = swipeThresholdWorld()
        val dx = worldX - anchorX
        val dy = worldY - anchorY

        if (abs(dx) >= threshold || abs(dy) >= threshold) {
            val dir = cardinalFromDelta(dx, dy)
            activeDpadDirection = dir
            onDirection(dir)
            anchorX = worldX
            anchorY = worldY
            applyKnobForDirection(dir, liveDx = 0f, liveDy = 0f, threshold = threshold)
            return true
        }

        if (activeDpadDirection == Direction.NONE) {
            val scale = (DPAD_RADIUS * 0.55f) / threshold.coerceAtLeast(1f)
            setClampedKnob(dx * scale, dy * scale, DPAD_RADIUS * 0.55f)
        } else {
            applyKnobForDirection(activeDpadDirection, liveDx = dx, liveDy = dy, threshold = threshold)
        }
        return true
    }

    private fun cardinalFromDelta(dx: Float, dy: Float): Direction =
        if (abs(dx) >= abs(dy)) {
            if (dx > 0f) Direction.RIGHT else Direction.LEFT
        } else {
            if (dy > 0f) Direction.UP else Direction.DOWN
        }

    private fun applyKnobForDirection(
        dir: Direction,
        liveDx: Float,
        liveDy: Float,
        threshold: Float,
    ) {
        val baseMag = DPAD_RADIUS * 0.68f
        val baseX: Float
        val baseY: Float
        when (dir) {
            Direction.UP -> {
                baseX = 0f
                baseY = baseMag
            }
            Direction.DOWN -> {
                baseX = 0f
                baseY = -baseMag
            }
            Direction.LEFT -> {
                baseX = -baseMag
                baseY = 0f
            }
            Direction.RIGHT -> {
                baseX = baseMag
                baseY = 0f
            }
            Direction.NONE -> {
                baseX = 0f
                baseY = 0f
            }
        }
        val nudgeScale = (DPAD_RADIUS * 0.25f) / threshold.coerceAtLeast(1f)
        setClampedKnob(baseX + liveDx * nudgeScale, baseY + liveDy * nudgeScale, DPAD_RADIUS)
    }

    private fun setClampedKnob(x: Float, y: Float, maxRadius: Float) {
        val len = hypot(x, y)
        if (len > maxRadius && len > 0f) {
            val scale = maxRadius / len
            knobOffsetX = x * scale
            knobOffsetY = y * scale
        } else {
            knobOffsetX = x
            knobOffsetY = y
        }
    }

    private fun drawCardinalChevron(
        shapes: ShapeRenderer,
        tipCenterX: Float,
        tipCenterY: Float,
        dir: Direction,
        active: Boolean,
        primary: Color,
        subtle: Color,
    ) {
        val c = if (active) primary else subtle
        shapes.setColor(c.r, c.g, c.b, if (active) 0.95f else 0.70f)
        val s = 9f
        when (dir) {
            Direction.UP -> shapes.triangle(
                tipCenterX, tipCenterY + s,
                tipCenterX - s, tipCenterY - s * 0.6f,
                tipCenterX + s, tipCenterY - s * 0.6f,
            )
            Direction.DOWN -> shapes.triangle(
                tipCenterX, tipCenterY - s,
                tipCenterX - s, tipCenterY + s * 0.6f,
                tipCenterX + s, tipCenterY + s * 0.6f,
            )
            Direction.LEFT -> shapes.triangle(
                tipCenterX - s, tipCenterY,
                tipCenterX + s * 0.6f, tipCenterY + s,
                tipCenterX + s * 0.6f, tipCenterY - s,
            )
            Direction.RIGHT -> shapes.triangle(
                tipCenterX + s, tipCenterY,
                tipCenterX - s * 0.6f, tipCenterY + s,
                tipCenterX - s * 0.6f, tipCenterY - s,
            )
            Direction.NONE -> Unit
        }
    }

    companion object {
        const val SWIPE_THRESHOLD_DP = 14f
        const val MIN_WORLD_SWIPE_THRESHOLD = 14f
        const val MAX_WORLD_SWIPE_THRESHOLD = 36f

        const val DPAD_RADIUS = 66f
        const val KNOB_RADIUS = 26f
        const val DPAD_DEADZONE = 0.22f
        const val DEFAULT_BOTTOM_ZONE_HEIGHT = 180f
        const val BOTTOM_PAD_SIDE_MARGIN = 12f
        const val BOTTOM_PAD_MARGIN_BOTTOM = 8f
        const val BOTTOM_PAD_MARGIN_TOP = 10f

        private val PAD_FILL_IDLE = Color(0.055f, 0.082f, 0.153f, 1f)
        private val PAD_FILL_ACTIVE = Color(0.082f, 0.122f, 0.220f, 1f)
    }
}
