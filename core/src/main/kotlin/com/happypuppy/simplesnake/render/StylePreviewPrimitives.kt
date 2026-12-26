package com.happypuppy.simplesnake.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.simplesnake.core.Direction
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.SnakeStyle

/**
 * Shared vector and sprite drawing primitives for Snake and Food styles.
 * Used identically by both the in-game board renderer and UI preview icons.
 */
object StylePreviewPrimitives {

    private val APPLE_DARK = Color.valueOf("DC2626")
    private val APPLE_RED = Color.valueOf("EF4444")
    private val APPLE_GLINT = Color.valueOf("FCA5A5")
    private val STEM_BROWN = Color.valueOf("92400E")
    private val LEAF_GREEN = Color.valueOf("22C55E")

    private val CHERRY_RIM = Color.valueOf("9F1239")
    private val CHERRY_RED = Color.valueOf("E11D48")
    private val CHERRY_GLINT = Color.valueOf("FFE4E6")

    private val GEM_DARK = Color.valueOf("0284C7")
    private val GEM_MID = Color.valueOf("38BDF8")
    private val GEM_LIGHT = Color.valueOf("BAE6FD")

    private val CLASSIC_BORDER = Color.valueOf("15803D")
    private val CLASSIC_BODY = Color.valueOf("22C55E")
    private val CLASSIC_HEAD = Color.valueOf("4ADE80")

    private val PIXEL_BORDER = Color.valueOf("3F6212")
    private val PIXEL_BODY = Color.valueOf("84CC16")
    private val PIXEL_HIGHLIGHT = Color.valueOf("BEF264")

    private val NEON_CYAN = Color.valueOf("22D3EE")
    private val EYE_PUPIL = Color.valueOf("0F172A")

    private val ORB_CORAL = Color.valueOf("FB7185")
    private val ORB_CORAL_AURA = Color(ORB_CORAL.r, ORB_CORAL.g, ORB_CORAL.b, 0.35f)
    private val ORB_CORE = Color.valueOf("FFF1F2")
    private val EYE_SIGNS = intArrayOf(-1, 1)

    fun drawClassicApple(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float) {
        val r = size * 0.28f
        val lobeOffset = size * 0.13f
        val bodyY = cy - size * 0.06f

        // Lower taper + twin upper lobes for an authentic apple silhouette.
        shapes.color = APPLE_DARK
        shapes.circle(cx, bodyY - size * 0.11f, r * 0.90f, 16)
        shapes.color = APPLE_RED
        shapes.circle(cx - lobeOffset, bodyY + size * 0.04f, r, 16)
        shapes.circle(cx + lobeOffset, bodyY + size * 0.04f, r, 16)
        shapes.circle(cx, bodyY - size * 0.04f, r * 0.95f, 16)

        // Glossy specular highlight on top-left lobe.
        shapes.color = APPLE_GLINT
        shapes.circle(cx - lobeOffset - r * 0.25f, bodyY + size * 0.12f, r * 0.28f, 10)

        // Brown stem.
        shapes.color = STEM_BROWN
        val stemThick = (size * 0.075f).coerceAtLeast(1.5f)
        shapes.rectLine(
            cx - size * 0.01f,
            bodyY + size * 0.22f,
            cx + size * 0.06f,
            cy + size * 0.43f,
            stemThick,
        )

        // Crisp green leaf tilted upper-right.
        shapes.color = LEAF_GREEN
        val lx0 = cx + size * 0.03f
        val ly0 = cy + size * 0.31f
        val lx1 = cx + size * 0.30f
        val ly1 = cy + size * 0.42f
        val mx = (lx0 + lx1) * 0.5f
        val my = (ly0 + ly1) * 0.5f
        shapes.triangle(lx0, ly0, mx - size * 0.04f, my + size * 0.09f, lx1, ly1)
        shapes.triangle(lx0, ly0, lx1, ly1, mx + size * 0.05f, my - size * 0.07f)
    }

    fun drawTwinCherries(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float) {
        val stemThick = (size * 0.065f).coerceAtLeast(1.5f)
        val topX = cx + size * 0.04f
        val topY = cy + size * 0.38f
        val leftX = cx - size * 0.21f
        val leftY = cy - size * 0.17f
        val rightX = cx + size * 0.21f
        val rightY = cy - size * 0.23f

        // Stems & tiny top leaf.
        shapes.color = LEAF_GREEN
        shapes.rectLine(topX, topY, leftX + size * 0.03f, leftY + size * 0.14f, stemThick)
        shapes.rectLine(topX, topY, rightX - size * 0.02f, rightY + size * 0.14f, stemThick)
        shapes.triangle(
            topX,
            topY,
            topX + size * 0.18f,
            topY + size * 0.04f,
            topX + size * 0.08f,
            topY - size * 0.10f,
        )

        // Twin cherries.
        val r = size * 0.22f
        shapes.color = CHERRY_RIM
        shapes.circle(leftX, leftY, r, 16)
        shapes.circle(rightX, rightY, r, 16)

        shapes.color = CHERRY_RED
        shapes.circle(leftX, leftY, r * 0.86f, 16)
        shapes.circle(rightX, rightY, r * 0.86f, 16)

        shapes.color = CHERRY_GLINT
        shapes.circle(leftX - r * 0.32f, leftY + r * 0.30f, r * 0.25f, 10)
        shapes.circle(rightX - r * 0.32f, rightY + r * 0.30f, r * 0.25f, 10)
    }

    fun drawFacetedGem(shapes: ShapeRenderer, cx: Float, cy: Float, size: Float) {
        val halfW = size * 0.38f
        val halfH = size * 0.42f
        val topY = cy + halfH
        val midY = cy + halfH * 0.14f
        val botY = cy - halfH
        val leftX = cx - halfW
        val rightX = cx + halfW
        val innerL = cx - halfW * 0.48f
        val innerR = cx + halfW * 0.48f

        // Lower facets.
        shapes.color = GEM_DARK
        shapes.triangle(leftX, midY, rightX, midY, cx, botY)
        shapes.color = GEM_MID
        shapes.triangle(innerL, midY, innerR, midY, cx, botY)

        // Upper crown facets.
        shapes.color = GEM_MID
        shapes.triangle(leftX, midY, innerL, topY * 0.35f + midY * 0.65f, innerL, midY)
        shapes.triangle(rightX, midY, innerR, midY, innerR, topY * 0.35f + midY * 0.65f)
        shapes.triangle(leftX, midY, cx, topY, innerL, midY)
        shapes.triangle(rightX, midY, innerR, midY, cx, topY)

        shapes.color = GEM_LIGHT
        shapes.triangle(innerL, midY, cx, topY, innerR, midY)

        // Bright center sparkle.
        shapes.color = Color.WHITE
        val gr = size * 0.10f
        shapes.triangle(cx - gr, midY, cx, midY + gr, cx + gr, midY)
        shapes.triangle(cx - gr, midY, cx + gr, midY, cx, midY - gr)
    }

    fun drawClassicSnakeHead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        size: Float,
        dir: Direction = Direction.RIGHT,
    ) {
        val resolved = if (dir == Direction.NONE) Direction.UP else dir
        val fx = resolved.dx.toFloat()
        val fy = -resolved.dy.toFloat()
        val px = -fy
        val py = fx

        val outerR = size * 0.44f
        val innerR = size * 0.36f
        shapes.color = CLASSIC_BORDER
        shapes.circle(cx, cy, outerR, 18)
        shapes.color = CLASSIC_HEAD
        shapes.circle(cx, cy, innerR, 16)

        val eyeFwd = outerR * 0.34f
        val eyeSide = outerR * 0.42f
        val eyeR = (size * 0.095f).coerceAtLeast(1.8f)
        val pupilR = (eyeR * 0.54f).coerceAtLeast(1.1f)
        val pupilFwd = eyeR * 0.25f

        for (sign in EYE_SIGNS) {
            val ex = cx + fx * eyeFwd + px * eyeSide * sign
            val ey = cy + fy * eyeFwd + py * eyeSide * sign
            shapes.color = Color.WHITE
            shapes.circle(ex, ey, eyeR, 10)
            shapes.color = EYE_PUPIL
            shapes.circle(ex + fx * pupilFwd, ey + fy * pupilFwd, pupilR, 8)
        }
    }

    fun drawPixelSnakeHead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        size: Float,
        dir: Direction = Direction.RIGHT,
    ) {
        val resolved = if (dir == Direction.NONE) Direction.UP else dir
        val fx = resolved.dx.toFloat()
        val fy = -resolved.dy.toFloat()
        val px = -fy
        val py = fx

        val outer = size * 0.88f
        val inner = size * 0.72f
        shapes.color = PIXEL_BORDER
        shapes.rect(cx - outer * 0.5f, cy - outer * 0.5f, outer, outer)
        shapes.color = PIXEL_BODY
        shapes.rect(cx - inner * 0.5f, cy - inner * 0.5f, inner, inner)

        // Crisp 8-bit top-left bevel highlight.
        shapes.color = PIXEL_HIGHLIGHT
        val strip = (inner * 0.16f).coerceAtLeast(2f)
        shapes.rect(cx - inner * 0.5f, cy + inner * 0.5f - strip, inner, strip)

        val eyeFwd = inner * 0.22f
        val eyeSide = inner * 0.22f
        val eyeSize = (size * 0.15f).coerceAtLeast(2.5f)
        val pupilSize = (eyeSize * 0.55f).coerceAtLeast(1.5f)

        for (sign in EYE_SIGNS) {
            val ex = cx + fx * eyeFwd + px * eyeSide * sign
            val ey = cy + fy * eyeFwd + py * eyeSide * sign
            shapes.color = Color.WHITE
            shapes.rect(ex - eyeSize * 0.5f, ey - eyeSize * 0.5f, eyeSize, eyeSize)
            shapes.color = EYE_PUPIL
            shapes.rect(
                ex + fx * eyeSize * 0.15f - pupilSize * 0.5f,
                ey + fy * eyeSize * 0.15f - pupilSize * 0.5f,
                pupilSize,
                pupilSize,
            )
        }
    }

    fun drawNeonSnakeHead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        size: Float,
        dir: Direction = Direction.RIGHT,
    ) {
        val resolved = if (dir == Direction.NONE) Direction.UP else dir
        val fx = resolved.dx.toFloat()
        val fy = -resolved.dy.toFloat()
        val perpX = -fy
        val perpY = fx
        val r = size * 0.44f

        shapes.color = NEON_CYAN
        shapes.triangle(
            cx + fx * r * 1.15f, cy + fy * r * 1.15f,
            cx - fx * r * 0.80f + perpX * r * 0.92f, cy - fy * r * 0.80f + perpY * r * 0.92f,
            cx - fx * r * 0.28f, cy - fy * r * 0.28f,
        )
        shapes.triangle(
            cx + fx * r * 1.15f, cy + fy * r * 1.15f,
            cx - fx * r * 0.28f, cy - fy * r * 0.28f,
            cx - fx * r * 0.80f - perpX * r * 0.92f, cy - fy * r * 0.80f - perpY * r * 0.92f,
        )

        val ir = r * 0.60f
        shapes.color = Color.WHITE
        shapes.triangle(
            cx + fx * ir * 1.10f, cy + fy * ir * 1.10f,
            cx - fx * ir * 0.65f + perpX * ir * 0.76f, cy - fy * ir * 0.65f + perpY * ir * 0.76f,
            cx - fx * ir * 0.22f, cy - fy * ir * 0.22f,
        )
        shapes.triangle(
            cx + fx * ir * 1.10f, cy + fy * ir * 1.10f,
            cx - fx * ir * 0.22f, cy - fy * ir * 0.22f,
            cx - fx * ir * 0.65f - perpX * ir * 0.76f, cy - fy * ir * 0.65f - perpY * ir * 0.76f,
        )
    }

    fun drawSnakeHeadPreviewShapes(
        shapes: ShapeRenderer,
        sprites: SnakeSprites?,
        style: SnakeStyle,
        cx: Float,
        cy: Float,
        size: Float,
        dir: Direction = Direction.RIGHT,
    ) {
        when (style) {
            SnakeStyle.CLASSIC -> drawClassicSnakeHead(shapes, cx, cy, size, dir)
            SnakeStyle.PIXEL -> drawPixelSnakeHead(shapes, cx, cy, size, dir)
            SnakeStyle.NEON -> drawNeonSnakeHead(shapes, cx, cy, size, dir)
            SnakeStyle.CYBER -> if (sprites?.snakeHeadRegion == null) {
                drawClassicSnakeHead(shapes, cx, cy, size, dir)
            }
        }
    }

    fun drawSnakeHeadPreviewSprite(
        batch: SpriteBatch,
        sprites: SnakeSprites?,
        style: SnakeStyle,
        cx: Float,
        cy: Float,
        size: Float,
        angleDeg: Float = 270f,
    ) {
        if (style != SnakeStyle.CYBER) return
        val region = sprites?.snakeHeadRegion ?: return
        val drawH = size * 1.04f
        val aspect = region.regionWidth.toFloat() / region.regionHeight.toFloat().coerceAtLeast(1f)
        val drawW = drawH * aspect
        batch.color = Color.WHITE
        batch.draw(
            region,
            cx - drawW * 0.5f,
            cy - drawH * 0.5f,
            drawW * 0.5f,
            drawH * 0.5f,
            drawW,
            drawH,
            1f,
            1f,
            angleDeg,
        )
    }

    fun drawFoodPreviewShapes(
        shapes: ShapeRenderer,
        sprites: SnakeSprites?,
        style: FoodStyle,
        cx: Float,
        cy: Float,
        size: Float,
    ) {
        when (style) {
            FoodStyle.APPLE -> drawClassicApple(shapes, cx, cy, size)
            FoodStyle.CHERRY -> drawTwinCherries(shapes, cx, cy, size)
            FoodStyle.GEM -> drawFacetedGem(shapes, cx, cy, size)
            FoodStyle.ORB -> {
                val r = size * 0.34f
                shapes.color = ORB_CORAL_AURA
                shapes.circle(cx, cy, r * 1.38f, 16)
                shapes.color = ORB_CORAL
                shapes.circle(cx, cy, r, 16)
                shapes.color = ORB_CORE
                shapes.circle(cx, cy, r * 0.44f, 12)
            }
            FoodStyle.PLASMA -> if (sprites?.foodOrbRegion == null) {
                drawClassicApple(shapes, cx, cy, size)
            }
        }
    }

    fun drawFoodPreviewSprite(
        batch: SpriteBatch,
        sprites: SnakeSprites?,
        style: FoodStyle,
        cx: Float,
        cy: Float,
        size: Float,
    ) {
        if (style != FoodStyle.PLASMA) return
        val region = sprites?.foodOrbRegion ?: return
        val drawH = size * 0.94f
        val aspect = region.regionWidth.toFloat() / region.regionHeight.toFloat().coerceAtLeast(1f)
        val drawW = drawH * aspect
        batch.color = Color.WHITE
        batch.draw(
            region,
            cx - drawW * 0.5f,
            cy - drawH * 0.5f,
            drawW * 0.5f,
            drawH * 0.5f,
            drawW,
            drawH,
            1f,
            1f,
            0f,
        )
    }

    fun snakeBodyColorForPreview(style: SnakeStyle): Color = when (style) {
        SnakeStyle.CLASSIC -> CLASSIC_BODY
        SnakeStyle.PIXEL -> PIXEL_BODY
        SnakeStyle.NEON -> NEON_CYAN
        SnakeStyle.CYBER -> CLASSIC_HEAD
    }
}
