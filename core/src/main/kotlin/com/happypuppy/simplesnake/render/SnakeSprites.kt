package com.happypuppy.simplesnake.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable

/**
 * Loads and owns all 16-bit cyber-neon sprites, arena backdrop, and studio badge textures.
 * Pre-builds TextureRegions so per-frame render() passes perform zero heap allocations.
 */
class SnakeSprites : Disposable {
    val bgArena: Texture? = load("sprites/bg_arena.png")
    val snakeHead: Texture? = load("sprites/snake_head.png")
    val snakeBody: Texture? = load("sprites/snake_body.png")
    val snakeTail: Texture? = load("sprites/snake_tail.png")
    val foodOrb: Texture? = load("sprites/food_orb.png")
    val bonusStar: Texture? = load("sprites/bonus_star.png")
    val happyPuppyLogo: Texture? = load("images/happy_puppy_logo.png")

    val snakeHeadRegion: TextureRegion? = snakeHead?.let { TextureRegion(it) }
    val snakeBodyRegion: TextureRegion? = snakeBody?.let { TextureRegion(it) }
    val snakeTailRegion: TextureRegion? = snakeTail?.let { TextureRegion(it) }
    val foodOrbRegion: TextureRegion? = foodOrb?.let { TextureRegion(it) }
    val bonusStarRegion: TextureRegion? = bonusStar?.let { TextureRegion(it) }

    private fun load(path: String): Texture? {
        val files = Gdx.files ?: return null
        val file = files.internal(path)
        if (!file.exists()) return null
        return Texture(file).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
    }

    override fun dispose() {
        bgArena?.dispose()
        snakeHead?.dispose()
        snakeBody?.dispose()
        snakeTail?.dispose()
        foodOrb?.dispose()
        bonusStar?.dispose()
        happyPuppyLogo?.dispose()
    }
}
