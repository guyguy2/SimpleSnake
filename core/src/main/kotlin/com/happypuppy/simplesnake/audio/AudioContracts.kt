package com.happypuppy.simplesnake.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.simplesnake.core.SimEvent
import com.happypuppy.simplesnake.data.GameSettings
import kotlin.random.Random

enum class HapticKind {
    TURN,
    FOOD_EATEN,
    BONUS_EATEN,
    SPEED_UP,
    GAME_OVER,
    UI_TAP,
}

interface HapticDriver {
    fun trigger(kind: HapticKind)
}

object NoOpHapticDriver : HapticDriver {
    override fun trigger(kind: HapticKind) = Unit
}

/**
 * Cooldown-throttled retro-neon SFX manager and haptic feedback controller.
 * Loads lightweight PCM WAV assets from assets/sfx/ and handles mute/pause cleanly.
 */
open class SnakeAudioController(
    protected val hapticDriver: HapticDriver,
) : Disposable {
    protected var soundEnabled: Boolean = true
    protected var musicEnabled: Boolean = true
    protected var hapticsEnabled: Boolean = true

    private val sounds = HashMap<String, Sound>(8)
    private val lastPlayedMs = HashMap<String, Long>(8)
    private var bgm: Music? = null
    private var assetsLoaded: Boolean = false
    private var disposed: Boolean = false
    private var lastDesiredMusicPlaying: Boolean? = null

    init {
        ensureLoaded()
    }

    open fun onEvents(events: List<SimEvent>) {
        if (disposed || events.isEmpty()) return
        ensureLoaded()

        for (i in events.indices) {
            when (val event = events[i]) {
                is SimEvent.DirectionChanged -> {
                    playSfx(
                        key = KEY_TURN,
                        volume = 0.24f,
                        pitch = 1f,
                        pitchJitter = 0.04f,
                        cooldownMs = 45L,
                    )
                    triggerHaptic(HapticKind.TURN)
                }

                is SimEvent.FoodEaten -> {
                    val pitch = (0.94f + (event.newLength % 12) * 0.025f).coerceIn(0.90f, 1.30f)
                    playSfx(
                        key = KEY_EAT_FOOD,
                        volume = 0.78f,
                        pitch = pitch,
                        pitchJitter = 0.02f,
                        cooldownMs = 50L,
                    )
                    triggerHaptic(HapticKind.FOOD_EATEN)
                }

                is SimEvent.BonusSpawned -> {
                    playSfx(
                        key = KEY_BONUS_SPAWN,
                        volume = 0.62f,
                        pitch = 1f,
                        pitchJitter = 0f,
                        cooldownMs = 150L,
                    )
                }

                is SimEvent.BonusEaten -> {
                    playSfx(
                        key = KEY_EAT_BONUS,
                        volume = 0.88f,
                        pitch = 1.05f,
                        pitchJitter = 0.02f,
                        cooldownMs = 70L,
                    )
                    triggerHaptic(HapticKind.BONUS_EATEN)
                }

                is SimEvent.SpeedIncreased -> {
                    playSfx(
                        key = KEY_SPEED_UP,
                        volume = 0.70f,
                        pitch = 1f,
                        pitchJitter = 0f,
                        cooldownMs = 200L,
                    )
                    triggerHaptic(HapticKind.SPEED_UP)
                }

                is SimEvent.GameOver -> {
                    playSfx(
                        key = if (event.victory) KEY_EAT_BONUS else KEY_GAME_OVER,
                        volume = 0.88f,
                        pitch = 1f,
                        pitchJitter = 0f,
                        cooldownMs = 200L,
                    )
                    triggerHaptic(HapticKind.GAME_OVER)
                }

                is SimEvent.BonusExpired, is SimEvent.WrappedEdge -> Unit
            }
        }
    }

    open fun applySettings(settings: GameSettings) {
        soundEnabled = settings.soundEnabled
        musicEnabled = settings.musicEnabled
        hapticsEnabled = settings.hapticsEnabled
        lastDesiredMusicPlaying = null
        if (!soundEnabled) {
            stopAllSounds()
        }
        if (!musicEnabled) {
            pauseMusic()
        }
    }

    open fun syncMusic(shouldPlay: Boolean) {
        if (disposed) return
        val desired = musicEnabled && shouldPlay
        if (desired == lastDesiredMusicPlaying) return
        ensureLoaded()
        val music = bgm ?: return
        try {
            if (desired) {
                if (!music.isPlaying) {
                    music.play()
                }
            } else {
                if (music.isPlaying) {
                    music.pause()
                }
            }
            lastDesiredMusicPlaying = desired
        } catch (_: Throwable) {
            lastDesiredMusicPlaying = null
        }
    }

    open fun playUiTap() {
        if (disposed) return
        ensureLoaded()
        playSfx(
            key = KEY_UI_TAP,
            volume = 0.55f,
            pitch = 1f,
            pitchJitter = 0.03f,
            cooldownMs = 40L,
        )
        triggerHaptic(HapticKind.UI_TAP)
    }

    open fun onPause() {
        lastDesiredMusicPlaying = null
        stopAllSounds()
        pauseMusic()
    }

    open fun onResume() {
        lastDesiredMusicPlaying = null
    }

    internal fun setMusicForTesting(music: Music?) {
        bgm = music
        assetsLoaded = true
        lastDesiredMusicPlaying = null
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        lastDesiredMusicPlaying = null
        stopAllSounds()
        try {
            bgm?.stop()
            bgm?.dispose()
        } catch (_: Throwable) {
            // Ignore audio backend teardown exceptions.
        }
        bgm = null
        for (sound in sounds.values) {
            try {
                sound.dispose()
            } catch (_: Throwable) {
                // Ignore audio backend teardown exceptions.
            }
        }
        sounds.clear()
        lastPlayedMs.clear()
    }

    private fun ensureLoaded() {
        if (assetsLoaded || disposed) return
        val files = Gdx.files ?: return
        val audio = Gdx.audio ?: return
        assetsLoaded = true
        for ((key, path) in SFX_PATHS) {
            try {
                val handle = files.internal(path)
                if (handle.exists()) {
                    sounds[key] = audio.newSound(handle)
                }
            } catch (_: Throwable) {
                // Skip unavailable audio handle in non-Android test environments.
            }
        }
        try {
            val musicHandle = files.internal(MUSIC_PATH)
            if (musicHandle.exists()) {
                bgm = audio.newMusic(musicHandle).apply {
                    isLooping = true
                    volume = 0.34f
                }
            }
        } catch (_: Throwable) {
            // Skip unavailable music handle in non-Android test environments.
        }
    }

    private fun playSfx(
        key: String,
        volume: Float,
        pitch: Float,
        pitchJitter: Float,
        cooldownMs: Long,
    ) {
        if (!soundEnabled || disposed) return
        val sound = sounds[key] ?: return
        val now = nowMillis()
        val prev = lastPlayedMs[key] ?: 0L
        if (now - prev < cooldownMs) return
        lastPlayedMs[key] = now

        val jitteredPitch = if (pitchJitter > 0f) {
            pitch + (Random.nextFloat() * 2f - 1f) * pitchJitter
        } else {
            pitch
        }
        try {
            sound.play(volume.coerceIn(0f, 1f), jitteredPitch.coerceIn(0.5f, 2f), 0f)
        } catch (_: Throwable) {
            // Ignore audio playback errors if backend is paused or unavailable.
        }
    }

    private fun triggerHaptic(kind: HapticKind) {
        if (hapticsEnabled) {
            hapticDriver.trigger(kind)
        }
    }

    private fun pauseMusic() {
        try {
            if (bgm?.isPlaying == true) {
                bgm?.pause()
            }
        } catch (_: Throwable) {
            // Ignore pause failures on disposed/paused backend.
        }
    }

    private fun stopAllSounds() {
        for (sound in sounds.values) {
            try {
                sound.stop()
            } catch (_: Throwable) {
                // Ignore stop failures on disposed/paused backend.
            }
        }
    }

    private fun nowMillis(): Long =
        if (Gdx.app != null) TimeUtils.millis() else System.currentTimeMillis()

    companion object {
        private const val KEY_TURN = "turn"
        private const val KEY_EAT_FOOD = "eat_food"
        private const val KEY_EAT_BONUS = "eat_bonus"
        private const val KEY_BONUS_SPAWN = "bonus_spawn"
        private const val KEY_SPEED_UP = "speed_up"
        private const val KEY_GAME_OVER = "game_over"
        private const val KEY_UI_TAP = "ui_tap"
        private const val MUSIC_PATH = "music/neon_snake_theme.wav"

        private val SFX_PATHS = mapOf(
            KEY_TURN to "sfx/turn.wav",
            KEY_EAT_FOOD to "sfx/eat_food.wav",
            KEY_EAT_BONUS to "sfx/eat_bonus.wav",
            KEY_BONUS_SPAWN to "sfx/bonus_spawn.wav",
            KEY_SPEED_UP to "sfx/speed_up.wav",
            KEY_GAME_OVER to "sfx/game_over.wav",
            KEY_UI_TAP to "sfx/ui_tap.wav",
        )
    }
}
