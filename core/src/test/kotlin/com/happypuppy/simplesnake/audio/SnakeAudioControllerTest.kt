package com.happypuppy.simplesnake.audio

import com.badlogic.gdx.audio.Music
import com.happypuppy.simplesnake.data.GameSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnakeAudioControllerTest {

    private class FakeMusic : Music {
        private var playing = false
        private var looping = false
        private var vol = 1f
        var isPlayingCalls = 0
        var playCalls = 0
        var pauseCalls = 0

        override fun play() {
            playCalls++
            playing = true
        }

        override fun pause() {
            pauseCalls++
            playing = false
        }

        override fun stop() {
            playing = false
        }

        override fun isPlaying(): Boolean {
            isPlayingCalls++
            return playing
        }

        override fun setLooping(isLooping: Boolean) {
            looping = isLooping
        }

        override fun isLooping(): Boolean = looping

        override fun setVolume(volume: Float) {
            vol = volume
        }

        override fun getVolume(): Float = vol

        override fun setPan(pan: Float, volume: Float) = Unit

        override fun setPosition(position: Float) = Unit

        override fun getPosition(): Float = 0f

        override fun dispose() = Unit

        override fun setOnCompletionListener(listener: Music.OnCompletionListener?) = Unit
    }

    @Test
    fun syncMusicCachesDesiredStateAndAvoidsPerFrameIsPlayingQueries() {
        val fakeMusic = FakeMusic()
        val controller = SnakeAudioController(NoOpHapticDriver).apply {
            setMusicForTesting(fakeMusic)
            applySettings(GameSettings(musicEnabled = true))
        }

        repeat(100) { controller.syncMusic(shouldPlay = true) }
        assertEquals("isPlaying should be queried only once on start transition", 1, fakeMusic.isPlayingCalls)
        assertEquals(1, fakeMusic.playCalls)
        assertEquals(0, fakeMusic.pauseCalls)

        repeat(100) { controller.syncMusic(shouldPlay = false) }
        assertEquals("isPlaying should be queried only once on pause transition", 2, fakeMusic.isPlayingCalls)
        assertEquals(1, fakeMusic.playCalls)
        assertEquals(1, fakeMusic.pauseCalls)

        // Lifecycle pause + resume invalidates cache so next frame re-checks backend state once.
        controller.onPause()
        controller.onResume()
        val callsAfterLifecycle = fakeMusic.isPlayingCalls
        repeat(50) { controller.syncMusic(shouldPlay = true) }
        assertEquals(callsAfterLifecycle + 1, fakeMusic.isPlayingCalls)
        assertEquals(2, fakeMusic.playCalls)

        // Disabling music via settings pauses immediately and caches steady-state off.
        controller.applySettings(GameSettings(musicEnabled = false))
        assertFalse(fakeMusic.isPlaying)
        val callsAfterDisable = fakeMusic.isPlayingCalls
        repeat(50) { controller.syncMusic(shouldPlay = true) }
        assertEquals(callsAfterDisable + 1, fakeMusic.isPlayingCalls)
        assertTrue(fakeMusic.pauseCalls >= 2)
    }
}
