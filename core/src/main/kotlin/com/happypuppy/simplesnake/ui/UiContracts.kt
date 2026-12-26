package com.happypuppy.simplesnake.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.HdpiUtils
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.Direction
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.GamePhase
import com.happypuppy.simplesnake.core.SnakeSimulation
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode
import com.happypuppy.simplesnake.data.GameSettings
import com.happypuppy.simplesnake.render.BoardLayout
import com.happypuppy.simplesnake.render.SnakeSprites
import com.happypuppy.simplesnake.render.StylePreviewPrimitives
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

enum class ScreenRoute {
    TITLE,
    PLAYING,
    SETTINGS,
    ABOUT,
}

sealed interface UiAction {
    data object StartGame : UiAction
    data object ResumeGame : UiAction
    data object RestartGame : UiAction
    data object OpenSettings : UiAction
    data object CloseSettings : UiAction
    data object OpenAbout : UiAction
    data object CloseAbout : UiAction
    data object BackToTitle : UiAction
    data object ToggleSound : UiAction
    data object ToggleMusic : UiAction
    data object ToggleHaptics : UiAction
    data object ToggleAnimations : UiAction
    data object CycleSnakeStyle : UiAction
    data object CycleFoodStyle : UiAction
    data object CycleDifficulty : UiAction
    data class SelectDifficulty(val difficulty: Difficulty) : UiAction
    data object ToggleWallMode : UiAction
    data object ToggleControlMode : UiAction
    data object RateApp : UiAction
}

object GameUiPalette {
    val BG_CANVAS: Color = Color.valueOf("0B1020")
    val SURFACE_HUD: Color = Color(0.067f, 0.094f, 0.173f, 0.95f)
    val SURFACE_CARD: Color = Color.valueOf("11182C")
    val SURFACE_ELEVATED: Color = Color.valueOf("18223D")
    val BORDER_SUBTLE: Color = Color.valueOf("2B3A5C")
    val SCRIM_MODAL: Color = Color(0.027f, 0.043f, 0.086f, 0.72f)

    val TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
    val TEXT_SECONDARY: Color = Color.valueOf("94A3B8")

    val ACCENT_PRIMARY: Color = Color.valueOf("22D3EE")
    val ACCENT_WARN: Color = Color.valueOf("F59E0B")
    val ACCENT_DANGER: Color = Color.valueOf("FB7185")
    val ACCENT_SUCCESS: Color = Color.valueOf("34D399")

    val SUCCESS_TINT: Color = Color.valueOf("0F2A2B")
    val PRIMARY_TINT: Color = Color.valueOf("0D2638")
    val SCRIM_CYBER_BACKDROP: Color = Color(0.043f, 0.063f, 0.125f, 0.62f)
}

data class HitRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h
}

object GameUiPrimitives {
    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        if (w <= 0f || h <= 0f) return
        shapes.color = color
        // Non-overlapping tessellation so translucent fills blend once everywhere (no end-cap seams).
        shapeSink.shapes = shapes
        try {
            RoundedRectGeometry.emit(x, y, w, h, radius, shapeSink)
        } finally {
            shapeSink.shapes = null
        }
    }

    private class ShapeRendererSink : RoundedRectSink {
        var shapes: ShapeRenderer? = null

        override fun rect(x1: Float, y1: Float, x2: Float, y2: Float) {
            shapes?.rect(x1, y1, x2 - x1, y2 - y1)
        }

        override fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            shapes?.triangle(x1, y1, x2, y2, x3, y3)
        }
    }

    private val shapeSink = ShapeRendererSink()

    fun drawRoundedRectBordered(
        shapes: ShapeRenderer,
        rect: HitRect,
        radius: Float,
        fill: Color,
        border: Color,
        borderWidth: Float = 1.5f,
    ) {
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, border)
        val inset = borderWidth
        val innerW = (rect.w - inset * 2f).coerceAtLeast(1f)
        val innerH = (rect.h - inset * 2f).coerceAtLeast(1f)
        val innerR = (radius - inset).coerceAtLeast(1f)
        if (fill.a < 0.9f) {
            drawRoundedRectFilled(
                shapes,
                rect.x + inset,
                rect.y + inset,
                innerW,
                innerH,
                innerR,
                GameUiPalette.BG_CANVAS,
            )
        }
        drawRoundedRectFilled(
            shapes,
            rect.x + inset,
            rect.y + inset,
            innerW,
            innerH,
            innerR,
            fill,
        )
    }

    fun drawModalBackdropAndCard(
        shapes: ShapeRenderer,
        worldW: Float,
        worldH: Float,
        card: HitRect,
        accentBorder: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(0f, 0f, worldW, worldH)
        drawRoundedRectFilled(shapes, card.x - 2f, card.y - 2f, card.w + 4f, card.h + 4f, 18f, accentBorder)
        drawRoundedRectFilled(shapes, card.x, card.y, card.w, card.h, 16f, GameUiPalette.SURFACE_CARD)
        shapes.end()
    }

    fun drawButtonFilled(
        shapes: ShapeRenderer,
        rect: HitRect,
        bg: Color,
        radius: Float = 12f,
    ) {
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, bg)
    }

    fun drawSwitchControl(
        shapes: ShapeRenderer,
        rightX: Float,
        centerY: Float,
        checked: Boolean,
        accent: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        val trackW = 50f
        val trackH = 28f
        val trackX = rightX - trackW
        val trackY = centerY - trackH * 0.5f
        if (checked) {
            drawRoundedRectFilled(shapes, trackX, trackY, trackW, trackH, trackH * 0.5f, accent)
            shapes.color = GameUiPalette.BG_CANVAS
            shapes.circle(trackX + trackW - 14f, centerY, 10f, 20)
        } else {
            drawRoundedRectFilled(shapes, trackX, trackY, trackW, trackH, trackH * 0.5f, GameUiPalette.BORDER_SUBTLE)
            drawRoundedRectFilled(
                shapes,
                trackX + 1.5f,
                trackY + 1.5f,
                trackW - 3f,
                trackH - 3f,
                (trackH - 3f) * 0.5f,
                GameUiPalette.SURFACE_ELEVATED,
            )
            shapes.color = GameUiPalette.TEXT_SECONDARY
            shapes.circle(trackX + 14f, centerY, 9f, 20)
        }
    }

    private const val DEG_TO_RAD = (PI / 180.0).toFloat()
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    fun drawBackArrowIcon(
        shapes: ShapeRenderer,
        centerX: Float,
        centerY: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.rect(centerX - 8f * scale, centerY - 1.5f * scale, 18f * scale, 3f * scale)
        shapes.triangle(
            centerX - 10f * scale, centerY,
            centerX - 1f * scale, centerY + 8f * scale,
            centerX - 1f * scale, centerY - 8f * scale,
        )
    }

    fun drawSpeakerIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = 48f, endDeg = -48f, segments = 8)
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = 52f, endDeg = -52f, segments = 10)
        } else {
            shapes.color = GameUiPalette.ACCENT_DANGER
            drawThickLine(shapes, cx + 3.6f * scale, cy - 4.2f * scale, cx + 9.6f * scale, cy + 4.2f * scale, 2.3f * scale)
            drawThickLine(shapes, cx + 3.6f * scale, cy + 4.2f * scale, cx + 9.6f * scale, cy - 4.2f * scale, 2.3f * scale)
        }
    }

    fun drawMusicNoteIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            shapes.color = GameUiPalette.ACCENT_DANGER
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.5f * scale, 2.5f * scale)
        }
    }

    fun drawHapticsIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        if (!muted) {
            shapes.color = color
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            shapes.color = GameUiPalette.ACCENT_DANGER
            drawThickLine(shapes, cx - 8.8f * scale, cy - 8.0f * scale, cx + 8.8f * scale, cy + 8.0f * scale, 2.5f * scale)
        }
    }

    fun drawSettingsGearIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val innerR = 6.8f * scale
        val outerR = 11.4f * scale
        val halfW = 2.2f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 8.4f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 3.8f * scale, 16)
    }

    fun drawInfoIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.circle(cx, cy, 10.8f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 8.6f * scale, 20)
        shapes.color = color
        shapes.circle(cx, cy + 4.4f * scale, 1.7f * scale, 12)
        drawRoundedRectFilled(
            shapes,
            cx - 1.5f * scale,
            cy - 5.8f * scale,
            3.0f * scale,
            7.8f * scale,
            1.3f * scale,
            color,
        )
    }

    fun drawRestartIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val rMid = 9.2f * scale
        val halfThick = 1.9f * scale
        shapes.color = color
        drawArcStroke(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = -20f, endDeg = -310f, segments = 20)
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 50f, tipLen = 6.2f * scale, backLen = 1.4f * scale, barbHalfW = 5.2f * scale)
    }

    fun drawHomeIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.triangle(
            cx - 11.8f * scale, cy + 0.6f * scale,
            cx + 11.8f * scale, cy + 0.6f * scale,
            cx, cy + 10.8f * scale,
        )
        drawRoundedRectFilled(
            shapes,
            cx - 8.4f * scale,
            cy - 9.8f * scale,
            16.8f * scale,
            11.2f * scale,
            1.8f * scale,
            color,
        )
        drawRoundedRectFilled(
            shapes,
            cx - 2.8f * scale,
            cy - 10.0f * scale,
            5.6f * scale,
            6.8f * scale,
            1.2f * scale,
            bgCutout,
        )
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        val startRad = startDeg * DEG_TO_RAD
        var prevCos = cos(startRad)
        var prevSin = sin(startRad)
        for (i in 1..segments) {
            val nextRad = (startDeg + step * i) * DEG_TO_RAD
            val nextCos = cos(nextRad)
            val nextSin = sin(nextRad)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }

    fun drawChevronRightIcon(shapes: ShapeRenderer, centerX: Float, centerY: Float, color: Color) {
        shapes.color = color
        shapes.triangle(
            centerX + 5f, centerY,
            centerX - 4f, centerY + 7f,
            centerX - 4f, centerY - 7f,
        )
    }

    fun drawStarIcon(shapes: ShapeRenderer, centerX: Float, centerY: Float, outerRadius: Float, color: Color) {
        shapes.color = color
        val innerRadius = outerRadius * 0.44f
        val step = (Math.PI / 5.0).toFloat()
        val startAngle = (Math.PI / 2.0).toFloat()
        for (i in 0 until 5) {
            val outerAngle = startAngle + i * 2f * step
            val leftInnerAngle = outerAngle - step
            val rightInnerAngle = outerAngle + step
            val ox = centerX + cos(outerAngle) * outerRadius
            val oy = centerY + sin(outerAngle) * outerRadius
            val lx = centerX + cos(leftInnerAngle) * innerRadius
            val ly = centerY + sin(leftInnerAngle) * innerRadius
            val rx = centerX + cos(rightInnerAngle) * innerRadius
            val ry = centerY + sin(rightInnerAngle) * innerRadius
            shapes.triangle(centerX, centerY, lx, ly, ox, oy)
            shapes.triangle(centerX, centerY, ox, oy, rx, ry)
        }
    }

    fun drawPauseBarsIcon(shapes: ShapeRenderer, centerX: Float, centerY: Float, color: Color) {
        shapes.color = color
        shapes.rect(centerX - 7f, centerY - 9f, 5f, 18f)
        shapes.rect(centerX + 2f, centerY - 9f, 5f, 18f)
    }

    fun drawShieldIcon(shapes: ShapeRenderer, centerX: Float, centerY: Float, color: Color) {
        shapes.color = color
        shapes.rect(centerX - 6f, centerY - 1f, 12f, 8f)
        shapes.triangle(centerX - 6f, centerY - 1f, centerX + 6f, centerY - 1f, centerX, centerY - 8f)
    }

    /**
     * ZoneCapture-styled neon rounded square emblem featuring a glowing emerald-cyan
     * snake path, white head chevron, and coral food orb.
     */
    fun drawBrandEmblem(shapes: ShapeRenderer, centerX: Float, centerY: Float, size: Float) {
        val half = size * 0.5f
        val x = centerX - half
        val y = centerY - half
        drawRoundedRectFilled(shapes, x, y, size, size, size * 0.25f, GameUiPalette.ACCENT_PRIMARY)
        drawRoundedRectFilled(shapes, x + 3f, y + 3f, size - 6f, size - 6f, size * 0.20f, GameUiPalette.BG_CANVAS)

        val p1x = centerX - size * 0.24f
        val p1y = centerY - size * 0.20f
        val p2x = centerX
        val p2y = centerY - size * 0.20f
        val p3x = centerX
        val p3y = centerY + size * 0.14f
        val p4x = centerX + size * 0.20f
        val p4y = centerY + size * 0.14f
        val thick = size * 0.11f

        // Coiled neon snake path.
        shapes.color = GameUiPalette.ACCENT_SUCCESS
        shapes.rectLine(p1x, p1y, p2x, p2y, thick)
        shapes.rectLine(p2x, p2y, p3x, p3y, thick)
        shapes.rectLine(p3x, p3y, p4x, p4y, thick)
        shapes.circle(p1x, p1y, thick * 0.5f, 12)
        shapes.circle(p2x, p2y, thick * 0.5f, 12)
        shapes.circle(p3x, p3y, thick * 0.5f, 12)
        shapes.circle(p4x, p4y, thick * 0.5f, 12)

        // Bright white head chevron pointing right.
        shapes.color = GameUiPalette.TEXT_PRIMARY
        val hs = size * 0.11f
        shapes.triangle(
            p4x + hs * 1.1f, p4y,
            p4x - hs * 0.6f, p4y + hs * 0.85f,
            p4x - hs * 0.6f, p4y - hs * 0.85f,
        )

        // Glowing coral food orb in bottom-right corner.
        val fx = centerX + size * 0.22f
        val fy = centerY - size * 0.20f
        shapes.color = GameUiPalette.ACCENT_DANGER
        shapes.circle(fx, fy, size * 0.095f, 16)
        shapes.color = Color.WHITE
        shapes.circle(fx, fy, size * 0.038f, 10)
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        leftX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, leftX, centerY + layout.height * 0.5f)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, rightX - layout.width, centerY + layout.height * 0.5f)
    }
}

/**
 * HappyPuppyApps Option A dark-neon UI overlay renderer matching ZoneCapture's visual system.
 */
class UiOverlayRenderer(
    private val sprites: SnakeSprites? = null,
    private val fontScaleFactor: Float = 1f,
    private val rateAppSubtitle: String = DEFAULT_RATE_APP_SUBTITLE,
) : Disposable {
    private val glyphLayout = GlyphLayout()
    private val uiLayout = UiLayoutState()
    private val scratchColor = Color()
    private val scratchAccent = Color()
    private val scratchSuccess = Color()
    private val scratchTextPrimary = Color()
    private val scratchTextSecondary = Color()

    private var hasComputedLayout: Boolean = false
    private var lastWorldW: Float = -1f
    private var lastWorldH: Float = -1f
    private var lastSafeTop: Float = -1f
    private var lastSafeBottom: Float = -1f
    private var lastSafeLeft: Float = -1f
    private var lastSafeRight: Float = -1f
    private var lastMinTouchTarget: Float = -1f
    private var configuredFont: BitmapFont? = null

    private var settingsScrollY: Float = 0f

    // Cached HUD strings to eliminate per-frame allocations during 60-120 Hz gameplay.
    private var cachedScoreInt: Int = Int.MIN_VALUE
    private var cachedScoreText: String = "0"
    private var cachedLenInt: Int = Int.MIN_VALUE
    private var cachedLenText: String = "LEN 4"
    private var cachedBestInt: Int = Int.MIN_VALUE
    private var cachedBestText: String = "0"
    private var cachedSpeedInt: Int = Int.MIN_VALUE
    private var cachedSpeedText: String = "LVL 1"
    private var cachedBonusPointsInt: Int = Int.MIN_VALUE
    private var cachedBonusPointsText: String = "+0"

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        @Suppress("UNUSED_PARAMETER") layout: BoardLayout,
        worldW: Float,
        worldH: Float,
        safeTop: Float,
        safeBottom: Float,
        route: ScreenRoute,
        sim: SnakeSimulation,
        settings: GameSettings,
        isNewBest: Boolean,
        appVersionName: String,
        appVersionCode: Int,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
        minTouchTarget: Float = UiLayoutState.MIN_TOUCH_TARGET,
    ) {
        ensureFontTabularDigits(font)
        ensureLayout(worldW, worldH, safeTop, safeBottom, safeLeft, safeRight, minTouchTarget)

        when (route) {
            ScreenRoute.TITLE -> renderTitle(batch, shapes, font, settings)
            ScreenRoute.PLAYING -> {
                renderPlayingHud(batch, shapes, font, sim, settings)
                when (sim.phase) {
                    GamePhase.PAUSED -> renderPauseModal(batch, shapes, font, sim)
                    GamePhase.GAME_OVER -> renderGameOverModal(batch, shapes, font, sim, settings, isNewBest)
                    GamePhase.PLAYING, GamePhase.READY -> Unit
                }
            }
            ScreenRoute.SETTINGS -> renderSettings(batch, shapes, font, settings, appVersionName, appVersionCode)
            ScreenRoute.ABOUT -> renderAbout(batch, shapes, font, settings, appVersionName, appVersionCode)
        }

        font.data.setScale(1f)
        font.color = Color.WHITE
    }

    fun handleTouchDown(
        worldX: Float,
        worldY: Float,
        route: ScreenRoute,
        sim: SnakeSimulation,
    ): UiAction? {
        return routeTouchDown(uiLayout, worldX, worldY, route, sim.phase, settingsScrollY)
    }

    fun canScrollSettings(): Boolean = uiLayout.settingsMaxScroll > 0f

    fun scrollSettingsBy(deltaWorldY: Float) {
        if (uiLayout.settingsMaxScroll <= 0f) {
            settingsScrollY = 0f
            return
        }
        settingsScrollY = (settingsScrollY + deltaWorldY).coerceIn(0f, uiLayout.settingsMaxScroll)
    }

    fun resetSettingsScroll() {
        settingsScrollY = 0f
    }

    override fun dispose() = Unit

    fun renderStartupSplash(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        worldW: Float,
        worldH: Float,
        safeTop: Float,
        safeBottom: Float,
        backdropAlpha: Float,
        contentAlpha: Float,
        contentScale: Float,
        progress: Float,
    ) {
        val bgAlpha = backdropAlpha.coerceIn(0f, 1f)
        val fgAlpha = contentAlpha.coerceIn(0f, 1f)
        if (bgAlpha <= 0.001f && fgAlpha <= 0.001f) return

        ensureFontTabularDigits(font)

        val cx = worldW * 0.5f
        val topEdge = worldH - safeTop - 24f
        val bottomEdge = safeBottom + 24f
        val cy = bottomEdge + (topEdge - bottomEdge) * 0.5f
        val scale = contentScale.coerceIn(0.85f, 1.05f)

        val mascotY = cy + 124f
        val studioTitleY = cy + 16f
        val presentsY = cy - 16f
        val dividerY = cy - 48f
        val emblemY = cy - 108f
        val gameTitleY = cy - 168f
        val taglineY = cy - 202f
        val barW = (worldW * 0.42f).coerceIn(160f, 220f)
        val barH = 4f
        val barY = safeBottom + 78f
        val skipHintY = safeBottom + 48f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Full-screen dark canvas backdrop (stays opaque until foreground clears, then fades cleanly).
        if (bgAlpha > 0.001f) {
            scratchColor.set(GameUiPalette.BG_CANVAS).apply { a = bgAlpha }
            shapes.color = scratchColor
            shapes.rect(0f, 0f, worldW, worldH)
        }

        if (fgAlpha > 0.001f) {
            // Subtle ambient cyan/emerald halos behind the studio mascot.
            scratchAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = 0.06f * fgAlpha }
            shapes.color = scratchAccent
            shapes.circle(cx, mascotY, 128f * scale, 36)
            scratchSuccess.set(GameUiPalette.ACCENT_SUCCESS).apply { a = 0.11f * fgAlpha }
            shapes.color = scratchSuccess
            shapes.circle(cx, mascotY, 88f * scale, 32)

            // Accent divider pill between studio branding and game identity.
            scratchAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = 0.72f * fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - 28f,
                y = dividerY - 1.5f,
                w = 56f,
                h = 3f,
                radius = 1.5f,
                color = scratchAccent,
            )

            // Simple Snake neon emblem (coiled emerald snake + head chevron + coral food orb).
            val emblemSize = 54f * scale
            val half = emblemSize * 0.5f
            val ex = cx - half
            val ey = emblemY - half
            scratchAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(shapes, ex, ey, emblemSize, emblemSize, emblemSize * 0.25f, scratchAccent)
            scratchColor.set(GameUiPalette.BG_CANVAS).apply { a = fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(shapes, ex + 3f, ey + 3f, emblemSize - 6f, emblemSize - 6f, emblemSize * 0.20f, scratchColor)

            val p1x = cx - emblemSize * 0.24f
            val p1y = emblemY - emblemSize * 0.20f
            val p2x = cx
            val p2y = emblemY - emblemSize * 0.20f
            val p3x = cx
            val p3y = emblemY + emblemSize * 0.14f
            val p4x = cx + emblemSize * 0.20f
            val p4y = emblemY + emblemSize * 0.14f
            val thick = emblemSize * 0.11f

            scratchSuccess.set(GameUiPalette.ACCENT_SUCCESS).apply { a = fgAlpha }
            shapes.color = scratchSuccess
            shapes.rectLine(p1x, p1y, p2x, p2y, thick)
            shapes.rectLine(p2x, p2y, p3x, p3y, thick)
            shapes.rectLine(p3x, p3y, p4x, p4y, thick)
            shapes.circle(p1x, p1y, thick * 0.5f, 12)
            shapes.circle(p2x, p2y, thick * 0.5f, 12)
            shapes.circle(p3x, p3y, thick * 0.5f, 12)
            shapes.circle(p4x, p4y, thick * 0.5f, 12)

            scratchTextPrimary.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
            shapes.color = scratchTextPrimary
            val hs = emblemSize * 0.11f
            shapes.triangle(
                p4x + hs * 1.1f, p4y,
                p4x - hs * 0.6f, p4y + hs * 0.85f,
                p4x - hs * 0.6f, p4y - hs * 0.85f,
            )

            val fx = cx + emblemSize * 0.22f
            val fy = emblemY - emblemSize * 0.20f
            scratchColor.set(GameUiPalette.ACCENT_DANGER).apply { a = fgAlpha }
            shapes.color = scratchColor
            shapes.circle(fx, fy, emblemSize * 0.095f, 16)
            scratchColor.set(1f, 1f, 1f, fgAlpha)
            shapes.color = scratchColor
            shapes.circle(fx, fy, emblemSize * 0.038f, 10)

            // Sleek bottom progress track + fill.
            scratchColor.set(GameUiPalette.SURFACE_ELEVATED).apply { a = fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - barW * 0.5f,
                y = barY,
                w = barW,
                h = barH,
                radius = barH * 0.5f,
                color = scratchColor,
            )
            val fillW = (barW * progress.coerceIn(0f, 1f)).coerceAtLeast(if (progress > 0f) barH else 0f)
            if (fillW > 0f) {
                scratchAccent.set(GameUiPalette.ACCENT_PRIMARY).apply { a = fgAlpha }
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes = shapes,
                    x = cx - barW * 0.5f,
                    y = barY,
                    w = fillW,
                    h = barH,
                    radius = barH * 0.5f,
                    color = scratchAccent,
                )
            }
        }
        shapes.end()

        if (fgAlpha <= 0.001f) return

        val logoTexture = sprites?.happyPuppyLogo
        scratchTextPrimary.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
        scratchTextSecondary.set(GameUiPalette.TEXT_SECONDARY).apply { a = fgAlpha }

        batch.begin()
        if (logoTexture != null) {
            val aspect = logoTexture.width.toFloat() / logoTexture.height.coerceAtLeast(1).toFloat()
            val drawW = 216f * scale
            val drawH = drawW / aspect
            batch.setColor(1f, 1f, 1f, fgAlpha)
            batch.draw(logoTexture, cx - drawW * 0.5f, mascotY - drawH * 0.5f, drawW, drawH)
            batch.setColor(1f, 1f, 1f, 1f)
        }

        drawCenteredText(
            batch, font, "HAPPY PUPPY APPS", cx, studioTitleY, UiTypography.SPLASH_STUDIO_TITLE, scratchTextPrimary,
        )
        drawCenteredText(
            batch, font, "PRESENTS", cx, presentsY, UiTypography.SPLASH_PRESENTS, scratchTextSecondary,
        )
        drawCenteredText(
            batch, font, "SIMPLE SNAKE", cx, gameTitleY, UiTypography.SPLASH_GAME_NAME, scratchTextPrimary,
        )
        drawCenteredText(
            batch, font, "GROW LONG. DON'T CRASH.", cx, taglineY, UiTypography.SPLASH_TAGLINE, scratchTextSecondary,
        )
        drawCenteredText(
            batch, font, "TAP TO SKIP", cx, skipHintY, UiTypography.SPLASH_SKIP_HINT, scratchTextSecondary,
        )
        batch.end()

        font.data.setScale(1f)
        font.color = Color.WHITE
    }

    private fun ensureFontTabularDigits(font: BitmapFont) {
        if (configuredFont !== font) {
            font.setFixedWidthGlyphs("0123456789")
            configuredFont = font
        }
    }

    private fun ensureLayout(
        worldW: Float,
        worldH: Float,
        safeTop: Float,
        safeBottom: Float,
        safeLeft: Float,
        safeRight: Float,
        minTouchTarget: Float,
    ) {
        if (!hasComputedLayout ||
            worldW != lastWorldW ||
            worldH != lastWorldH ||
            safeTop != lastSafeTop ||
            safeBottom != lastSafeBottom ||
            safeLeft != lastSafeLeft ||
            safeRight != lastSafeRight ||
            minTouchTarget != lastMinTouchTarget
        ) {
            uiLayout.recompute(worldW, worldH, safeTop, safeBottom, safeLeft, safeRight, minTouchTarget)
            settingsScrollY = settingsScrollY.coerceIn(0f, uiLayout.settingsMaxScroll)
            hasComputedLayout = true
            lastWorldW = worldW
            lastWorldH = worldH
            lastSafeTop = safeTop
            lastSafeBottom = safeBottom
            lastSafeLeft = safeLeft
            lastSafeRight = safeRight
            lastMinTouchTarget = minTouchTarget
        }
    }

    private fun renderTitle(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        settings: GameSettings,
    ) {
        val worldW = uiLayout.worldW
        val worldH = uiLayout.worldH
        val cx = uiLayout.titleCenterX
        val cy = uiLayout.titleCenterY
        val summary = uiLayout.titleSummaryCard
        val diffRect = uiLayout.titleDifficultyRect

        val useCyberBackdrop = settings.snakeStyle == SnakeStyle.CYBER || settings.foodStyle == FoodStyle.PLASMA
        val bgTex = if (useCyberBackdrop) sprites?.bgArena else null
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

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = if (bgTex != null) {
            GameUiPalette.SCRIM_CYBER_BACKDROP
        } else {
            GameUiPalette.BG_CANVAS
        }
        shapes.rect(0f, 0f, worldW, worldH)

        // Hero Emblem with live Snake + Food style preview.
        val heroX = cx
        val heroY = cy + 252f
        val heroSize = 64f
        val heroBorder = StylePreviewPrimitives.snakeBodyColorForPreview(settings.snakeStyle)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, heroX - heroSize * 0.5f, heroY - heroSize * 0.5f, heroSize, heroSize, heroSize * 0.25f, heroBorder
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, heroX - heroSize * 0.5f + 3f, heroY - heroSize * 0.5f + 3f, heroSize - 6f, heroSize - 6f, heroSize * 0.20f, GameUiPalette.BG_CANVAS
        )
        StylePreviewPrimitives.drawSnakeHeadPreviewShapes(
            shapes, sprites, settings.snakeStyle, heroX - 11f, heroY + 7f, 24f, Direction.RIGHT
        )
        StylePreviewPrimitives.drawFoodPreviewShapes(
            shapes, sprites, settings.foodStyle, heroX + 12f, heroY - 9f, 22f
        )

        // High Score & Best Length Summary Card.
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            summary,
            16f,
            GameUiPalette.SURFACE_CARD,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(summary.x + summary.w * 0.5f - 0.75f, summary.y + 16f, 1.5f, summary.h - 32f)

        // Difficulty 3-segment selector pill.
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            diffRect,
            12f,
            GameUiPalette.SURFACE_CARD,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        val segPad = 4f
        val segW = (diffRect.w - segPad * 4f) / 3f
        val segH = diffRect.h - segPad * 2f
        val activeIdx = when (settings.difficulty) {
            Difficulty.EASY -> 0
            Difficulty.NORMAL -> 1
            Difficulty.HARD -> 2
        }
        val activeSegX = diffRect.x + segPad + activeIdx * (segW + segPad)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            activeSegX,
            diffRect.y + segPad,
            segW,
            segH,
            9f,
            difficultyAccent(settings.difficulty),
        )

        // Snake Style & Apple Style quick-selector pills.
        val snakeBtn = uiLayout.titleSnakeStyleRect
        val foodBtn = uiLayout.titleFoodStyleRect
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            snakeBtn,
            12f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            foodBtn,
            12f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        StylePreviewPrimitives.drawSnakeHeadPreviewShapes(
            shapes, sprites, settings.snakeStyle, snakeBtn.x + 24f, snakeBtn.y + snakeBtn.h * 0.5f, 24f, Direction.RIGHT
        )
        StylePreviewPrimitives.drawFoodPreviewShapes(
            shapes, sprites, settings.foodStyle, foodBtn.x + 24f, foodBtn.y + foodBtn.h * 0.5f, 24f
        )

        // Primary PLAY CTA & secondary buttons.
        GameUiPrimitives.drawButtonFilled(shapes, uiLayout.titlePlayRect, GameUiPalette.ACCENT_PRIMARY, 14f)
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            uiLayout.titleSettingsRect,
            12f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        val settingsPairLeft = iconLabelStartX(font, "SETTINGS", uiLayout.titleSettingsRect, UiTypography.TITLE_SECONDARY_BUTTON, 20f, 8f)
        GameUiPrimitives.drawSettingsGearIcon(
            shapes,
            settingsPairLeft + 10f,
            uiLayout.titleSettingsRect.y + uiLayout.titleSettingsRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            0.84f,
        )
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            uiLayout.titleAboutRect,
            12f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        val aboutPairLeft = iconLabelStartX(font, "ABOUT", uiLayout.titleAboutRect, UiTypography.TITLE_SECONDARY_BUTTON, 20f, 8f)
        GameUiPrimitives.drawInfoIcon(
            shapes,
            aboutPairLeft + 10f,
            uiLayout.titleAboutRect.y + uiLayout.titleAboutRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            0.86f,
        )
        shapes.end()

        batch.begin()
        StylePreviewPrimitives.drawSnakeHeadPreviewSprite(
            batch, sprites, settings.snakeStyle, heroX - 11f, heroY + 7f, 24f, 270f
        )
        StylePreviewPrimitives.drawFoodPreviewSprite(
            batch, sprites, settings.foodStyle, heroX + 12f, heroY - 9f, 22f
        )
        StylePreviewPrimitives.drawSnakeHeadPreviewSprite(
            batch, sprites, settings.snakeStyle, snakeBtn.x + 24f, snakeBtn.y + snakeBtn.h * 0.5f, 24f, 270f
        )
        StylePreviewPrimitives.drawFoodPreviewSprite(
            batch, sprites, settings.foodStyle, foodBtn.x + 24f, foodBtn.y + foodBtn.h * 0.5f, 24f
        )

        drawCenteredText(
            batch, font, "SIMPLE SNAKE", cx, cy + 194f, UiTypography.TITLE_GAME_NAME, GameUiPalette.TEXT_PRIMARY
        )
        drawCenteredText(
            batch, font, "GROW LONG. DON'T CRASH.", cx, cy + 156f, UiTypography.TITLE_TAGLINE, GameUiPalette.TEXT_SECONDARY
        )

        val leftColX = summary.x + summary.w * 0.25f
        val rightColX = summary.x + summary.w * 0.75f
        drawCenteredText(
            batch, font, "HIGH SCORE", leftColX, summary.y + summary.h - 24f, UiTypography.TITLE_SUMMARY_LABEL, GameUiPalette.TEXT_SECONDARY
        )
        drawCenteredText(
            batch, font, "${settings.highScore}", leftColX, summary.y + 30f, UiTypography.TITLE_SUMMARY_VALUE, GameUiPalette.ACCENT_PRIMARY
        )
        drawCenteredText(
            batch, font, "BEST LENGTH", rightColX, summary.y + summary.h - 24f, UiTypography.TITLE_SUMMARY_LABEL, GameUiPalette.TEXT_SECONDARY
        )
        drawCenteredText(
            batch, font, "${settings.bestLength}", rightColX, summary.y + 30f, UiTypography.TITLE_SUMMARY_VALUE, GameUiPalette.ACCENT_SUCCESS
        )

        val segCenterY = diffRect.y + diffRect.h * 0.5f
        drawDifficultySegmentLabel(batch, font, "EASY", diffRect.x + segPad + segW * 0.5f, segCenterY, settings.difficulty == Difficulty.EASY)
        drawDifficultySegmentLabel(batch, font, "NORMAL", diffRect.x + segPad * 2f + segW * 1.5f, segCenterY, settings.difficulty == Difficulty.NORMAL)
        drawDifficultySegmentLabel(batch, font, "HARD", diffRect.x + segPad * 3f + segW * 2.5f, segCenterY, settings.difficulty == Difficulty.HARD)

        drawLeftText(
            batch,
            font,
            "SNAKE: ${settings.snakeStyle.displayName.uppercase()}",
            snakeBtn.x + 44f,
            snakeBtn.y + snakeBtn.h * 0.5f,
            UiTypography.TITLE_STYLE_PILL,
            GameUiPalette.TEXT_PRIMARY,
        )
        drawLeftText(
            batch,
            font,
            "APPLE: ${settings.foodStyle.displayName.uppercase()}",
            foodBtn.x + 44f,
            foodBtn.y + foodBtn.h * 0.5f,
            UiTypography.TITLE_STYLE_PILL,
            GameUiPalette.TEXT_PRIMARY,
        )

        drawButtonText(batch, font, "PLAY", uiLayout.titlePlayRect, UiTypography.TITLE_PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        drawLeftText(batch, font, "SETTINGS", settingsPairLeft + 28f, uiLayout.titleSettingsRect.y + uiLayout.titleSettingsRect.h * 0.5f, UiTypography.TITLE_SECONDARY_BUTTON, GameUiPalette.TEXT_PRIMARY)
        drawLeftText(batch, font, "ABOUT", aboutPairLeft + 28f, uiLayout.titleAboutRect.y + uiLayout.titleAboutRect.h * 0.5f, UiTypography.TITLE_SECONDARY_BUTTON, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun drawDifficultySegmentLabel(
        batch: SpriteBatch,
        font: BitmapFont,
        label: String,
        cx: Float,
        cy: Float,
        selected: Boolean,
    ) {
        drawCenteredText(
            batch,
            font,
            label,
            cx,
            cy,
            UiTypography.TITLE_DIFFICULTY_PILL,
            if (selected) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY,
        )
    }

    private fun renderPlayingHud(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        sim: SnakeSimulation,
        settings: GameSettings,
    ) {
        val hud = uiLayout.hudRect
        val pauseBtn = uiLayout.hudPauseRect
        val bonusBar = uiLayout.hudBonusBarRect
        val worldW = uiLayout.worldW
        val safeTop = uiLayout.safeTop
        val bonus = sim.bonusFood

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, hud.y, worldW, hud.h + safeTop)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, hud.y, worldW, 1.5f)

        // Wall mode subtle pill badge next to LEN.
        val wallBadge = uiLayout.hudWallBadgeRect
        val wallAccent = if (sim.wallMode == WallMode.SOLID) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_SUCCESS
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            wallBadge,
            wallBadge.h * 0.5f,
            GameUiPalette.SURFACE_ELEVATED,
            wallAccent,
            1f,
        )

        // Bonus countdown bar (or speed meter when no bonus is active).
        if (bonus != null) {
            GameUiPrimitives.drawRoundedRectBordered(
                shapes,
                bonusBar,
                6f,
                GameUiPalette.SURFACE_ELEVATED,
                GameUiPalette.BORDER_SUBTLE,
                1f,
            )
            val fillW = (bonusBar.w - 4f) * bonus.fractionRemaining
            if (fillW > 2f) {
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes,
                    bonusBar.x + 2f,
                    bonusBar.y + 2f,
                    fillW,
                    bonusBar.h - 4f,
                    4f,
                    GameUiPalette.ACCENT_WARN,
                )
            }
        }

        // Pause button (>= 48dp hit rect; visual chrome capped at 60u for clean HUD framing).
        val pauseVisualSize = pauseBtn.w.coerceAtMost(60f)
        val pauseInset = (pauseBtn.w - pauseVisualSize) * 0.5f
        if (pauseInset > 0.5f) {
            val vx = pauseBtn.x + pauseInset
            val vy = pauseBtn.y + (pauseBtn.h - pauseVisualSize) * 0.5f
            GameUiPrimitives.drawRoundedRectFilled(shapes, vx, vy, pauseVisualSize, pauseVisualSize, 12f, GameUiPalette.BORDER_SUBTLE)
            GameUiPrimitives.drawRoundedRectFilled(
                shapes,
                vx + 1.5f,
                vy + 1.5f,
                pauseVisualSize - 3f,
                pauseVisualSize - 3f,
                10.5f,
                GameUiPalette.SURFACE_ELEVATED,
            )
        } else {
            GameUiPrimitives.drawRoundedRectBordered(
                shapes,
                pauseBtn,
                12f,
                GameUiPalette.SURFACE_ELEVATED,
                GameUiPalette.BORDER_SUBTLE,
                1.5f,
            )
        }
        GameUiPrimitives.drawPauseBarsIcon(
            shapes,
            pauseBtn.x + pauseBtn.w * 0.5f,
            pauseBtn.y + pauseBtn.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
        )
        shapes.end()

        val scoreNow = sim.score
        if (scoreNow != cachedScoreInt) {
            cachedScoreInt = scoreNow
            cachedScoreText = scoreNow.toString()
        }
        val lenNow = sim.segments.size
        if (lenNow != cachedLenInt) {
            cachedLenInt = lenNow
            cachedLenText = "LEN $lenNow"
        }
        val bestScore = maxOf(sim.highScore, settings.highScore, scoreNow)
        if (bestScore != cachedBestInt) {
            cachedBestInt = bestScore
            cachedBestText = bestScore.toString()
        }
        val speedNow = sim.speedLevel
        if (speedNow != cachedSpeedInt) {
            cachedSpeedInt = speedNow
            cachedSpeedText = "LVL $speedNow"
        }
        val wallBadgeLabel = if (sim.wallMode == WallMode.SOLID) "SOLID" else "WRAP"

        batch.begin()
        val topRowY = hud.y + UiLayoutState.HUD_TOP_ROW_OFFSET_Y
        val bottomRowY = hud.y + UiLayoutState.HUD_BOTTOM_ROW_OFFSET_Y
        drawLeftText(
            batch, font, "SCORE", uiLayout.hudLeftContentX, topRowY, UiTypography.HUD_LABEL, GameUiPalette.TEXT_SECONDARY
        )
        drawLeftText(
            batch, font, cachedScoreText, uiLayout.hudScoreValueX, topRowY, UiTypography.HUD_SCORE_VALUE, GameUiPalette.TEXT_PRIMARY
        )
        drawLeftText(
            batch, font, cachedLenText, uiLayout.hudLeftContentX, bottomRowY, UiTypography.HUD_LENGTH_VALUE, GameUiPalette.ACCENT_PRIMARY
        )
        drawCenteredText(
            batch,
            font,
            wallBadgeLabel,
            wallBadge.x + wallBadge.w * 0.5f,
            wallBadge.y + wallBadge.h * 0.5f,
            UiTypography.HUD_WALL_BADGE,
            wallAccent,
        )

        if (bonus != null) {
            if (bonus.points != cachedBonusPointsInt) {
                cachedBonusPointsInt = bonus.points
                cachedBonusPointsText = "+${bonus.points}"
            }
            drawLeftText(
                batch, font, "BONUS", bonusBar.x, hud.y + 50f, UiTypography.HUD_BONUS_LABEL, GameUiPalette.ACCENT_WARN
            )
            drawRightText(
                batch,
                font,
                cachedBonusPointsText,
                bonusBar.x + bonusBar.w,
                hud.y + 50f,
                UiTypography.HUD_BONUS_POINTS,
                GameUiPalette.ACCENT_WARN,
            )
        } else {
            drawLeftText(
                batch, font, "BEST", bonusBar.x, topRowY, UiTypography.HUD_LABEL, GameUiPalette.TEXT_SECONDARY
            )
            drawRightText(
                batch,
                font,
                cachedBestText,
                bonusBar.x + bonusBar.w,
                topRowY,
                UiTypography.HUD_BEST_VALUE,
                GameUiPalette.ACCENT_PRIMARY,
            )
            drawLeftText(
                batch, font, "SPEED", bonusBar.x, bottomRowY, UiTypography.HUD_LABEL, GameUiPalette.TEXT_SECONDARY
            )
            drawRightText(
                batch,
                font,
                cachedSpeedText,
                bonusBar.x + bonusBar.w,
                bottomRowY,
                UiTypography.HUD_SPEED_VALUE,
                GameUiPalette.ACCENT_SUCCESS,
            )
        }
        batch.end()
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        sim: SnakeSimulation,
    ) {
        val card = uiLayout.pauseCard
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            uiLayout.worldW,
            uiLayout.worldH,
            card,
            GameUiPalette.ACCENT_PRIMARY,
        )

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, uiLayout.pauseResumeRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, uiLayout.pauseRestartRect, 12f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1.5f
        )
        val restartLeft = iconLabelStartX(font, "RESTART", uiLayout.pauseRestartRect, UiTypography.MODAL_SECONDARY_BUTTON, 20f, 10f)
        GameUiPrimitives.drawRestartIcon(
            shapes,
            restartLeft + 10f,
            uiLayout.pauseRestartRect.y + uiLayout.pauseRestartRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            0.88f,
        )
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, uiLayout.pauseSettingsRect, 12f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1.5f
        )
        val settingsLeft = iconLabelStartX(font, "SETTINGS", uiLayout.pauseSettingsRect, UiTypography.MODAL_SECONDARY_BUTTON, 20f, 10f)
        GameUiPrimitives.drawSettingsGearIcon(
            shapes,
            settingsLeft + 10f,
            uiLayout.pauseSettingsRect.y + uiLayout.pauseSettingsRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            0.86f,
        )
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, uiLayout.pauseMainMenuRect, 12f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1.5f
        )
        val mainMenuLeft = iconLabelStartX(font, "MAIN MENU", uiLayout.pauseMainMenuRect, UiTypography.MODAL_SECONDARY_BUTTON, 20f, 10f)
        GameUiPrimitives.drawHomeIcon(
            shapes,
            mainMenuLeft + 10f,
            uiLayout.pauseMainMenuRect.y + uiLayout.pauseMainMenuRect.h * 0.5f,
            GameUiPalette.TEXT_SECONDARY,
            GameUiPalette.SURFACE_ELEVATED,
            0.86f,
        )
        shapes.end()

        batch.begin()
        val cx = card.x + card.w * 0.5f
        drawCenteredText(
            batch, font, "PAUSED", cx, card.y + card.h - 38f, UiTypography.MODAL_TITLE, GameUiPalette.TEXT_PRIMARY
        )
        drawCenteredText(
            batch,
            font,
            "SCORE ${sim.score} - LEN ${sim.segments.size} - ${sim.wallMode.displayName.uppercase()}",
            cx,
            card.y + card.h - 68f,
            UiTypography.MODAL_SUBTITLE,
            GameUiPalette.TEXT_SECONDARY,
        )
        drawButtonText(batch, font, "RESUME", uiLayout.pauseResumeRect, UiTypography.MODAL_PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        drawLeftText(batch, font, "RESTART", restartLeft + 30f, uiLayout.pauseRestartRect.y + uiLayout.pauseRestartRect.h * 0.5f, UiTypography.MODAL_SECONDARY_BUTTON, GameUiPalette.TEXT_PRIMARY)
        drawLeftText(batch, font, "SETTINGS", settingsLeft + 30f, uiLayout.pauseSettingsRect.y + uiLayout.pauseSettingsRect.h * 0.5f, UiTypography.MODAL_SECONDARY_BUTTON, GameUiPalette.TEXT_PRIMARY)
        drawLeftText(batch, font, "MAIN MENU", mainMenuLeft + 30f, uiLayout.pauseMainMenuRect.y + uiLayout.pauseMainMenuRect.h * 0.5f, UiTypography.MODAL_SECONDARY_BUTTON, GameUiPalette.TEXT_SECONDARY)
        batch.end()
    }

    private fun renderGameOverModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        sim: SnakeSimulation,
        settings: GameSettings,
        isNewBest: Boolean,
    ) {
        val card = uiLayout.gameOverCard
        val stats = uiLayout.gameOverStatsRect
        val border = when {
            sim.isVictory -> GameUiPalette.ACCENT_SUCCESS
            isNewBest -> GameUiPalette.ACCENT_WARN
            else -> GameUiPalette.ACCENT_DANGER
        }

        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            uiLayout.worldW,
            uiLayout.worldH,
            card,
            border,
        )

        val cx = card.x + card.w * 0.5f
        val badgeRect = uiLayout.gameOverBadgeRect

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        if (isNewBest) {
            GameUiPrimitives.drawRoundedRectFilled(
                shapes, badgeRect.x, badgeRect.y, badgeRect.w, badgeRect.h, badgeRect.h * 0.5f, GameUiPalette.ACCENT_WARN
            )
        }
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, stats, 12f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1.5f
        )
        GameUiPrimitives.drawButtonFilled(shapes, uiLayout.gameOverPlayAgainRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, uiLayout.gameOverMainMenuRect, 12f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1.5f
        )
        val mainMenuLeft = iconLabelStartX(font, "MAIN MENU", uiLayout.gameOverMainMenuRect, UiTypography.MODAL_SECONDARY_BUTTON, 20f, 10f)
        GameUiPrimitives.drawHomeIcon(
            shapes,
            mainMenuLeft + 10f,
            uiLayout.gameOverMainMenuRect.y + uiLayout.gameOverMainMenuRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            0.86f,
        )
        shapes.end()

        val bestScore = maxOf(sim.highScore, settings.highScore, sim.score)
        val bestLen = maxOf(sim.bestLength, settings.bestLength, sim.segments.size)

        batch.begin()
        drawCenteredText(
            batch,
            font,
            if (sim.isVictory) "ARENA CLEARED!" else "GAME OVER",
            cx,
            card.y + card.h - 38f,
            UiTypography.MODAL_TITLE,
            if (sim.isVictory) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_DANGER,
        )
        if (isNewBest) {
            drawCenteredText(
                batch, font, "NEW BEST!", cx, badgeRect.y + badgeRect.h * 0.5f, UiTypography.GAME_OVER_BADGE, GameUiPalette.BG_CANVAS
            )
        } else {
            drawCenteredText(
                batch, font, "RUN COMPLETE", cx, badgeRect.y + badgeRect.h * 0.5f, UiTypography.GAME_OVER_STATUS, GameUiPalette.TEXT_SECONDARY
            )
        }

        drawLeftText(
            batch, font, "FINAL SCORE", stats.x + 16f, stats.y + stats.h - 26f, UiTypography.GAME_OVER_STAT_LABEL, GameUiPalette.TEXT_SECONDARY
        )
        drawRightText(
            batch, font, "${sim.score}", stats.x + stats.w - 16f, stats.y + stats.h - 26f, UiTypography.GAME_OVER_STAT_VALUE_PRIMARY, GameUiPalette.TEXT_PRIMARY
        )

        drawLeftText(
            batch, font, "BEST HIGH SCORE", stats.x + 16f, stats.y + stats.h * 0.5f, UiTypography.GAME_OVER_STAT_LABEL, GameUiPalette.TEXT_SECONDARY
        )
        drawRightText(
            batch,
            font,
            "$bestScore",
            stats.x + stats.w - 16f,
            stats.y + stats.h * 0.5f,
            UiTypography.GAME_OVER_STAT_VALUE_SECONDARY,
            if (isNewBest) GameUiPalette.ACCENT_WARN else GameUiPalette.ACCENT_PRIMARY,
        )

        drawLeftText(
            batch, font, "SNAKE LENGTH", stats.x + 16f, stats.y + 26f, UiTypography.GAME_OVER_STAT_LABEL, GameUiPalette.TEXT_SECONDARY
        )
        drawRightText(
            batch,
            font,
            "${sim.segments.size} (BEST $bestLen)",
            stats.x + stats.w - 16f,
            stats.y + 26f,
            UiTypography.GAME_OVER_STAT_VALUE_LENGTH,
            GameUiPalette.ACCENT_SUCCESS,
        )

        drawButtonText(batch, font, "PLAY AGAIN", uiLayout.gameOverPlayAgainRect, UiTypography.MODAL_PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        drawLeftText(batch, font, "MAIN MENU", mainMenuLeft + 30f, uiLayout.gameOverMainMenuRect.y + uiLayout.gameOverMainMenuRect.h * 0.5f, UiTypography.MODAL_SECONDARY_BUTTON, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderSettings(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        settings: GameSettings,
        appVersionName: String,
        appVersionCode: Int,
    ) {
        val worldW = uiLayout.worldW
        val worldH = uiLayout.worldH
        val topBar = uiLayout.topBarRect
        val backBtn = uiLayout.subscreenBackRect

        val useCyberBackdrop = settings.snakeStyle == SnakeStyle.CYBER || settings.foodStyle == FoodStyle.PLASMA
        val bgTex = if (useCyberBackdrop) sprites?.bgArena else null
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

        val scrollOffset = if (uiLayout.settingsMaxScroll > 0f) settingsScrollY else 0f
        val useScrollClip = uiLayout.settingsMaxScroll > 0f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = if (bgTex != null) {
            GameUiPalette.SCRIM_CYBER_BACKDROP
        } else {
            GameUiPalette.BG_CANVAS
        }
        shapes.rect(0f, 0f, worldW, worldH)
        shapes.end()

        if (useScrollClip) {
            enableSettingsScrollScissor(worldW, worldH)
            shapes.transformMatrix.setToTranslation(0f, scrollOffset, 0f)
            shapes.updateMatrices()
        }

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Option A Grouped Cards.
        drawSettingsCardWithDividers(shapes, uiLayout.settingsAudioCard, rowCount = 3)
        drawSettingsCardWithDividers(shapes, uiLayout.settingsAppearanceCard, rowCount = 3)
        drawSettingsCardWithDividers(shapes, uiLayout.settingsGameplayCard, rowCount = 3)
        drawSettingsCardWithDividers(shapes, uiLayout.settingsSupportCard, rowCount = 2)

        // Audio & Feedback leading icons (on/off + muted slash) and switches.
        val soundRow = uiLayout.settingsSoundRow
        val soundCy = soundRow.y + soundRow.h * 0.5f
        GameUiPrimitives.drawSpeakerIcon(
            shapes,
            soundRow.x + UiLayoutState.SETTINGS_ICON_CENTER_OFFSET_X,
            soundCy,
            if (settings.soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            muted = !settings.soundEnabled,
            scale = 0.96f,
        )
        GameUiPrimitives.drawSwitchControl(
            shapes,
            soundRow.x + soundRow.w - 16f,
            soundCy,
            settings.soundEnabled,
        )
        val musicRow = uiLayout.settingsMusicRow
        val musicCy = musicRow.y + musicRow.h * 0.5f
        GameUiPrimitives.drawMusicNoteIcon(
            shapes,
            musicRow.x + UiLayoutState.SETTINGS_ICON_CENTER_OFFSET_X,
            musicCy,
            if (settings.musicEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            muted = !settings.musicEnabled,
            scale = 0.96f,
        )
        GameUiPrimitives.drawSwitchControl(
            shapes,
            musicRow.x + musicRow.w - 16f,
            musicCy,
            settings.musicEnabled,
        )
        val hapticsRow = uiLayout.settingsHapticsRow
        val hapticsCy = hapticsRow.y + hapticsRow.h * 0.5f
        GameUiPrimitives.drawHapticsIcon(
            shapes,
            hapticsRow.x + UiLayoutState.SETTINGS_ICON_CENTER_OFFSET_X,
            hapticsCy,
            if (settings.hapticsEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            GameUiPalette.SURFACE_CARD,
            muted = !settings.hapticsEnabled,
            scale = 0.96f,
        )
        GameUiPrimitives.drawSwitchControl(
            shapes,
            hapticsRow.x + hapticsRow.w - 16f,
            hapticsCy,
            settings.hapticsEnabled,
        )

        // Appearance: Snake Style preview + pill, Apple Style preview + pill, Animations switch.
        val snakeRow = uiLayout.settingsSnakeStyleRow
        val snakePill = uiLayout.settingsSnakeStylePill
        val snakePreviewCx = snakePill.x - 24f
        val snakePreviewCy = snakeRow.y + snakeRow.h * 0.5f
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, snakePill, snakePill.h * 0.5f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1f
        )
        StylePreviewPrimitives.drawSnakeHeadPreviewShapes(
            shapes, sprites, settings.snakeStyle, snakePreviewCx, snakePreviewCy, 26f, Direction.RIGHT
        )

        val foodRow = uiLayout.settingsFoodStyleRow
        val foodPill = uiLayout.settingsFoodStylePill
        val foodPreviewCx = foodPill.x - 24f
        val foodPreviewCy = foodRow.y + foodRow.h * 0.5f
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, foodPill, foodPill.h * 0.5f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1f
        )
        StylePreviewPrimitives.drawFoodPreviewShapes(
            shapes, sprites, settings.foodStyle, foodPreviewCx, foodPreviewCy, 26f
        )

        GameUiPrimitives.drawSwitchControl(
            shapes,
            uiLayout.settingsAnimationsRow.x + uiLayout.settingsAnimationsRow.w - 16f,
            uiLayout.settingsAnimationsRow.y + uiLayout.settingsAnimationsRow.h * 0.5f,
            settings.animationsEnabled,
        )

        // Difficulty pill badge.
        val diffRow = uiLayout.settingsDifficultyRow
        val diffPill = uiLayout.settingsDifficultyPill
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, diffPill.x, diffPill.y, diffPill.w, diffPill.h, diffPill.h * 0.5f, difficultyAccent(settings.difficulty)
        )

        // Wall Mode segmented toggle pill [ SOLID | WRAP ].
        val wallRow = uiLayout.settingsWallModeRow
        val wallBox = uiLayout.settingsWallToggle
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, wallBox, wallBox.h * 0.5f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1f
        )
        val halfWallW = (wallBox.w - 6f) * 0.5f
        val activeWallX = if (settings.wallMode == WallMode.SOLID) wallBox.x + 3f else wallBox.x + 3f + halfWallW
        val wallAccent = if (settings.wallMode == WallMode.SOLID) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.ACCENT_SUCCESS
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, activeWallX, wallBox.y + 3f, halfWallW, wallBox.h - 6f, (wallBox.h - 6f) * 0.5f, wallAccent
        )

        // Control Mode segmented toggle pill [ SWIPE | D-PAD ].
        val ctrlRow = uiLayout.settingsControlModeRow
        val ctrlBox = uiLayout.settingsControlToggle
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, ctrlBox, ctrlBox.h * 0.5f, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 1f
        )
        val halfCtrlW = (ctrlBox.w - 6f) * 0.5f
        val activeCtrlX = if (settings.controlMode == ControlMode.SWIPE) ctrlBox.x + 3f else ctrlBox.x + 3f + halfCtrlW
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, activeCtrlX, ctrlBox.y + 3f, halfCtrlW, ctrlBox.h - 6f, (ctrlBox.h - 6f) * 0.5f, GameUiPalette.ACCENT_PRIMARY
        )

        // Rate Us star + trailing chevron.
        val rateRow = uiLayout.settingsRateRow
        val rateCenterY = rateRow.y + rateRow.h * 0.5f
        GameUiPrimitives.drawStarIcon(
            shapes,
            rateRow.x + rateRow.w - 44f,
            rateCenterY,
            9f,
            GameUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawChevronRightIcon(
            shapes,
            rateRow.x + rateRow.w - 22f,
            rateCenterY,
            GameUiPalette.TEXT_SECONDARY,
        )

        // About trailing chevron.
        val aboutRow = uiLayout.settingsAboutRow
        GameUiPrimitives.drawChevronRightIcon(
            shapes,
            aboutRow.x + aboutRow.w - 22f,
            aboutRow.y + aboutRow.h * 0.5f,
            GameUiPalette.TEXT_SECONDARY,
        )
        shapes.end()

        if (useScrollClip) {
            shapes.transformMatrix.idt()
            shapes.updateMatrices()
            batch.transformMatrix.setToTranslation(0f, scrollOffset, 0f)
        }

        batch.begin()
        StylePreviewPrimitives.drawSnakeHeadPreviewSprite(
            batch, sprites, settings.snakeStyle, snakePreviewCx, snakePreviewCy, 26f, 270f
        )
        StylePreviewPrimitives.drawFoodPreviewSprite(
            batch, sprites, settings.foodStyle, foodPreviewCx, foodPreviewCy, 26f
        )

        drawSectionHeader(batch, font, "AUDIO & FEEDBACK", uiLayout.settingsAudioCard.x + 4f, uiLayout.settingsAudioHeaderY)
        drawSectionHeader(batch, font, "APPEARANCE", uiLayout.settingsAppearanceCard.x + 4f, uiLayout.settingsAppearanceHeaderY)
        drawSectionHeader(batch, font, "GAMEPLAY", uiLayout.settingsGameplayCard.x + 4f, uiLayout.settingsGameplayHeaderY)
        drawSectionHeader(batch, font, "SUPPORT", uiLayout.settingsSupportCard.x + 4f, uiLayout.settingsSupportHeaderY)

        drawSettingRowText(batch, font, uiLayout.settingsSoundRow, "Sound Effects", "Arcade SFX", UiLayoutState.SETTINGS_ICON_TEXT_OFFSET_X)
        drawSettingRowText(batch, font, uiLayout.settingsMusicRow, "Arcade Music", "Looping synthwave soundtrack", UiLayoutState.SETTINGS_ICON_TEXT_OFFSET_X)
        drawSettingRowText(batch, font, uiLayout.settingsHapticsRow, "Haptic Feedback", "Tactile eat & crash", UiLayoutState.SETTINGS_ICON_TEXT_OFFSET_X)

        drawSettingRowText(batch, font, snakeRow, "Snake Style", settings.snakeStyle.subtitle)
        drawCenteredText(
            batch,
            font,
            settings.snakeStyle.displayName.uppercase(),
            snakePill.x + snakePill.w * 0.5f,
            snakePill.y + snakePill.h * 0.5f,
            UiTypography.SETTINGS_STYLE_PILL,
            GameUiPalette.TEXT_PRIMARY,
        )

        drawSettingRowText(batch, font, foodRow, "Apple Style", settings.foodStyle.subtitle)
        drawCenteredText(
            batch,
            font,
            settings.foodStyle.displayName.uppercase(),
            foodPill.x + foodPill.w * 0.5f,
            foodPill.y + foodPill.h * 0.5f,
            UiTypography.SETTINGS_STYLE_PILL,
            GameUiPalette.TEXT_PRIMARY,
        )

        drawSettingRowText(
            batch,
            font,
            uiLayout.settingsAnimationsRow,
            "Animations",
            if (settings.animationsEnabled) "Pulses, bursts & shake" else "Simple & calm (minimal)",
        )

        drawSettingRowText(batch, font, diffRow, "Difficulty", "Base speed & score")
        drawCenteredText(
            batch,
            font,
            settings.difficulty.displayName.uppercase(),
            diffPill.x + diffPill.w * 0.5f,
            diffPill.y + diffPill.h * 0.5f,
            UiTypography.SETTINGS_DIFFICULTY_PILL,
            GameUiPalette.BG_CANVAS,
        )

        drawSettingRowText(
            batch,
            font,
            wallRow,
            "Arena Walls",
            if (settings.wallMode == WallMode.SOLID) "Solid border" else "Wrap-around edges",
        )
        drawCenteredText(
            batch,
            font,
            "SOLID",
            wallBox.x + 3f + halfWallW * 0.5f,
            wallBox.y + wallBox.h * 0.5f,
            UiTypography.SETTINGS_SEGMENTED_TOGGLE,
            if (settings.wallMode == WallMode.SOLID) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY,
        )
        drawCenteredText(
            batch,
            font,
            "WRAP",
            wallBox.x + 3f + halfWallW * 1.5f,
            wallBox.y + wallBox.h * 0.5f,
            UiTypography.SETTINGS_SEGMENTED_TOGGLE,
            if (settings.wallMode == WallMode.WRAP) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY,
        )

        drawSettingRowText(
            batch,
            font,
            ctrlRow,
            "Control Mode",
            if (settings.controlMode == ControlMode.SWIPE) "Swipe anywhere" else "Bottom touch pad",
        )
        drawCenteredText(
            batch,
            font,
            "SWIPE",
            ctrlBox.x + 3f + halfCtrlW * 0.5f,
            ctrlBox.y + ctrlBox.h * 0.5f,
            UiTypography.SETTINGS_SEGMENTED_TOGGLE,
            if (settings.controlMode == ControlMode.SWIPE) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY,
        )
        drawCenteredText(
            batch,
            font,
            "D-PAD",
            ctrlBox.x + 3f + halfCtrlW * 1.5f,
            ctrlBox.y + ctrlBox.h * 0.5f,
            UiTypography.SETTINGS_SEGMENTED_TOGGLE,
            if (settings.controlMode == ControlMode.DPAD) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_SECONDARY,
        )

        drawSettingRowText(batch, font, rateRow, "Rate Us", rateAppSubtitle)
        drawSettingRowText(batch, font, aboutRow, "About Simple Snake", "Version $appVersionName ($appVersionCode)")
        batch.end()

        if (useScrollClip) {
            batch.transformMatrix.idt()
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        }

        // Fixed Top AppBar & Bottom Back button rendered unclipped over scrolled cards.
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, topBar.y, worldW, topBar.h + uiLayout.safeTop)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, topBar.y, worldW, 1.5f)
        GameUiPrimitives.drawBackArrowIcon(
            shapes,
            backBtn.x + backBtn.w * 0.5f,
            backBtn.y + backBtn.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            uiLayout.settingsBottomBackRect,
            12f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        val settingsBackLeft = iconLabelStartX(font, "BACK", uiLayout.settingsBottomBackRect, UiTypography.SUBSCREEN_BACK_BUTTON, 18f, 8f)
        GameUiPrimitives.drawBackArrowIcon(
            shapes,
            settingsBackLeft + 9f,
            uiLayout.settingsBottomBackRect.y + uiLayout.settingsBottomBackRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            0.85f,
        )
        shapes.end()

        batch.begin()
        drawLeftText(
            batch, font, "SETTINGS", backBtn.x + backBtn.w + 8f, topBar.y + topBar.h * 0.5f, UiTypography.SUBSCREEN_TITLE, GameUiPalette.TEXT_PRIMARY
        )
        drawLeftText(batch, font, "BACK", settingsBackLeft + 26f, uiLayout.settingsBottomBackRect.y + uiLayout.settingsBottomBackRect.h * 0.5f, UiTypography.SUBSCREEN_BACK_BUTTON, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun enableSettingsScrollScissor(worldW: Float, worldH: Float) {
        val screenW = Gdx.graphics?.width ?: return
        val screenH = Gdx.graphics?.height ?: return
        if (screenW <= 0 || screenH <= 0 || worldW <= 0f || worldH <= 0f) return
        val sy = (uiLayout.settingsScrollBottomY / worldH * screenH).toInt().coerceIn(0, screenH)
        val topPx = (uiLayout.settingsScrollTopY / worldH * screenH).toInt().coerceIn(sy, screenH)
        val sh = (topPx - sy).coerceAtLeast(1)
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        HdpiUtils.glScissor(0, sy, screenW, sh)
    }

    private fun renderAbout(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        font: BitmapFont,
        settings: GameSettings,
        appVersionName: String,
        appVersionCode: Int,
    ) {
        val worldW = uiLayout.worldW
        val worldH = uiLayout.worldH
        val cx = uiLayout.aboutCenterX
        val topBar = uiLayout.topBarRect
        val backBtn = uiLayout.subscreenBackRect
        val infoCard = uiLayout.aboutInfoCard

        val useCyberBackdrop = settings.snakeStyle == SnakeStyle.CYBER || settings.foodStyle == FoodStyle.PLASMA
        val bgTex = if (useCyberBackdrop) sprites?.bgArena else null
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

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = if (bgTex != null) {
            GameUiPalette.SCRIM_CYBER_BACKDROP
        } else {
            GameUiPalette.BG_CANVAS
        }
        shapes.rect(0f, 0f, worldW, worldH)

        // Flat Top AppBar.
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(0f, topBar.y, worldW, topBar.h + uiLayout.safeTop)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(0f, topBar.y, worldW, 1.5f)
        GameUiPrimitives.drawBackArrowIcon(
            shapes,
            backBtn.x + backBtn.w * 0.5f,
            backBtn.y + backBtn.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
        )

        // Hero Emblem.
        GameUiPrimitives.drawBrandEmblem(shapes, cx, uiLayout.aboutEmblemCenterY, 64f)

        // Version Pill.
        val verPill = uiLayout.aboutVersionPill
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            verPill,
            verPill.h * 0.5f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1f,
        )

        // Trust Pill.
        val trustPill = uiLayout.aboutTrustPill
        val trustText = "Offline - Ad-free - No data collected"
        val baseTrustScale = UiTypography.ABOUT_TRUST
        font.data.setScale(baseTrustScale * fontScaleFactor)
        glyphLayout.setText(font, trustText)
        val maxTrustW = trustPill.w - 44f
        val trustScale = if (glyphLayout.width > maxTrustW && glyphLayout.width > 0f) {
            baseTrustScale * (maxTrustW / glyphLayout.width)
        } else {
            baseTrustScale
        }
        font.data.setScale(trustScale * fontScaleFactor)
        glyphLayout.setText(font, trustText)
        val shieldWidth = 12f
        val shieldGap = 8f
        val trustGroupW = shieldWidth + shieldGap + glyphLayout.width
        val shieldCenterX = cx - trustGroupW * 0.5f + shieldWidth * 0.5f
        val trustTextCenterX = shieldCenterX + shieldWidth * 0.5f + shieldGap + glyphLayout.width * 0.5f

        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            trustPill,
            trustPill.h * 0.5f,
            GameUiPalette.SUCCESS_TINT,
            GameUiPalette.ACCENT_SUCCESS,
            1f,
        )
        GameUiPrimitives.drawShieldIcon(
            shapes,
            shieldCenterX,
            trustPill.y + trustPill.h * 0.5f,
            GameUiPalette.ACCENT_SUCCESS,
        )

        // Info Card (2 rows).
        drawSettingsCardWithDividers(shapes, infoCard, rowCount = 2)

        // Bottom Back button.
        GameUiPrimitives.drawRoundedRectBordered(
            shapes,
            uiLayout.aboutBottomBackRect,
            12f,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            1.5f,
        )
        val aboutBackLeft = iconLabelStartX(font, "BACK", uiLayout.aboutBottomBackRect, UiTypography.SUBSCREEN_BACK_BUTTON, 18f, 8f)
        GameUiPrimitives.drawBackArrowIcon(
            shapes,
            aboutBackLeft + 9f,
            uiLayout.aboutBottomBackRect.y + uiLayout.aboutBottomBackRect.h * 0.5f,
            GameUiPalette.TEXT_PRIMARY,
            0.85f,
        )
        shapes.end()

        batch.begin()
        drawLeftText(
            batch, font, "ABOUT", backBtn.x + backBtn.w + 8f, topBar.y + topBar.h * 0.5f, UiTypography.SUBSCREEN_TITLE, GameUiPalette.TEXT_PRIMARY
        )

        drawCenteredText(
            batch, font, "Simple Snake", cx, uiLayout.aboutTitleY, UiTypography.ABOUT_APP_NAME, GameUiPalette.TEXT_PRIMARY
        )
        drawCenteredText(
            batch, font, "v$appVersionName ($appVersionCode)", cx, verPill.y + verPill.h * 0.5f, UiTypography.ABOUT_VERSION, GameUiPalette.TEXT_PRIMARY
        )
        drawCenteredText(
            batch, font, "Classic arcade snake in dark-neon style.", cx, uiLayout.aboutTaglineY, UiTypography.ABOUT_TAGLINE, GameUiPalette.TEXT_SECONDARY
        )
        drawCenteredText(
            batch, font, trustText, trustTextCenterX, trustPill.y + trustPill.h * 0.5f, trustScale, GameUiPalette.ACCENT_SUCCESS
        )

        drawSettingRowText(batch, font, uiLayout.aboutInfoRow1, "Controls", "Swipe anywhere or bottom D-pad in Settings")
        drawSettingRowText(batch, font, uiLayout.aboutInfoRow2, "Arcade Loop", "60 FPS smooth neon snake - Zero tracking")

        drawLeftText(batch, font, "BACK", aboutBackLeft + 26f, uiLayout.aboutBottomBackRect.y + uiLayout.aboutBottomBackRect.h * 0.5f, UiTypography.SUBSCREEN_BACK_BUTTON, GameUiPalette.TEXT_PRIMARY)

        val logo = sprites?.happyPuppyLogo
        if (logo != null) {
            val logoRect = uiLayout.aboutColophonLogoRect
            val logoH = logoRect.h
            val logoW = logoH * (logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f))
            batch.color = Color.WHITE
            batch.draw(logo, cx - logoW * 0.5f, logoRect.y, logoW, logoH)
        }
        drawCenteredText(
            batch, font, "Happy Puppy Apps", cx, uiLayout.aboutStudioY, UiTypography.ABOUT_STUDIO, GameUiPalette.TEXT_PRIMARY
        )
        drawCenteredText(
            batch, font, "(c) 2026 Happy Puppy Apps", cx, uiLayout.aboutCopyrightY, UiTypography.ABOUT_COPYRIGHT, GameUiPalette.TEXT_SECONDARY
        )
        batch.end()
    }

    private fun drawSettingsCardWithDividers(shapes: ShapeRenderer, card: HitRect, rowCount: Int) {
        GameUiPrimitives.drawRoundedRectBordered(
            shapes, card, 16f, GameUiPalette.SURFACE_CARD, GameUiPalette.BORDER_SUBTLE, 1.5f
        )
        if (rowCount > 1) {
            shapes.color = GameUiPalette.BORDER_SUBTLE
            val step = card.h / rowCount.toFloat()
            for (i in 1 until rowCount) {
                shapes.rect(card.x + 16f, card.y + step * i - 0.5f, card.w - 32f, 1f)
            }
        }
    }

    private fun drawSectionHeader(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        leftX: Float,
        centerY: Float,
    ) {
        drawLeftText(
            batch, font, text, leftX, centerY, UiTypography.SETTINGS_SECTION_HEADER, GameUiPalette.ACCENT_PRIMARY
        )
    }

    private fun drawSettingRowText(
        batch: SpriteBatch,
        font: BitmapFont,
        row: HitRect,
        title: String,
        subtitle: String,
        leftPadding: Float = 16f,
    ) {
        val centerY = row.y + row.h * 0.5f
        val verticalOffset = UiTypography.settingRowLineOffset(row.h)
        drawLeftText(
            batch, font, title, row.x + leftPadding, centerY + verticalOffset, UiTypography.SETTINGS_ROW_TITLE, GameUiPalette.TEXT_PRIMARY
        )
        drawLeftText(
            batch, font, subtitle, row.x + leftPadding, centerY - verticalOffset, UiTypography.SETTINGS_ROW_SUBTITLE, GameUiPalette.TEXT_SECONDARY
        )
    }

    private fun iconLabelStartX(
        font: BitmapFont,
        label: String,
        rect: HitRect,
        scale: Float,
        iconW: Float,
        gap: Float,
    ): Float {
        font.data.setScale(scale * fontScaleFactor)
        glyphLayout.setText(font, label)
        val groupW = iconW + gap + glyphLayout.width
        return rect.x + (rect.w - groupW) * 0.5f
    }

    private fun drawButtonText(
        batch: SpriteBatch,
        font: BitmapFont,
        label: String,
        rect: HitRect,
        scale: Float,
        color: Color,
    ) {
        drawCenteredText(
            batch,
            font,
            label,
            rect.x + rect.w * 0.5f,
            rect.y + rect.h * 0.5f,
            scale,
            color,
        )
    }

    private fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        GameUiPrimitives.drawCenteredText(
            batch, font, glyphLayout, text, centerX, centerY, scale * fontScaleFactor, color
        )
    }

    private fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        leftX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        GameUiPrimitives.drawLeftText(
            batch, font, glyphLayout, text, leftX, centerY, scale * fontScaleFactor, color
        )
    }

    private fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        GameUiPrimitives.drawRightText(
            batch, font, glyphLayout, text, rightX, centerY, scale * fontScaleFactor, color
        )
    }

    private fun difficultyAccent(difficulty: Difficulty): Color = when (difficulty) {
        Difficulty.EASY -> GameUiPalette.ACCENT_SUCCESS
        Difficulty.NORMAL -> GameUiPalette.ACCENT_PRIMARY
        Difficulty.HARD -> GameUiPalette.ACCENT_WARN
    }

    companion object {
        const val DEFAULT_RATE_APP_SUBTITLE: String = "Rate Simple Snake on Google Play"
    }
}
