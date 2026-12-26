package com.happypuppy.simplesnake.render

import com.happypuppy.simplesnake.core.GamePhase
import com.happypuppy.simplesnake.core.GridPoint
import com.happypuppy.simplesnake.core.SimEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnakeBoardRendererTest {

    @Test
    fun pausedPhaseFreezesAllVfxTimersAndZeroesCameraShakeWithoutDrainingTrauma() {
        val renderer = SnakeBoardRenderer()
        val layout = BoardLayoutCalculator.compute(
            worldW = 540f,
            worldH = 960f,
            safeTop = 0f,
            safeBottom = 0f,
            dpadReserve = 20f,
        )

        renderer.ingestEventsForTesting(
            events = listOf(
                SimEvent.BonusEaten(position = GridPoint(6, 6), points = 60, newLength = 8),
                SimEvent.GameOver(impactPoint = GridPoint(6, 5), finalScore = 120, finalLength = 8, victory = false),
            ),
            layout = layout,
            reducedMotion = false,
        )

        // Advance one playing frame so timers and shake are active.
        renderer.advanceFrameEffects(dt = 0.016f, phase = GamePhase.PLAYING, reducedMotion = false)
        val elapsedBeforePause = renderer.elapsedTimeForTest()
        val spinBeforePause = renderer.bonusSpinAngleForTest()
        val traumaBeforePause = renderer.traumaForTest()
        val hitStopBeforePause = renderer.hitStopTimerForTest()
        val flashBeforePause = renderer.impactFlashAlphaForTest()
        val rippleBeforePause = renderer.eatRippleProgressForTest()
        val particlesBeforePause = renderer.activeParticleCountForTest()
        val shockwavesBeforePause = renderer.activeShockwaveCountForTest()
        val textsBeforePause = renderer.activeFloatingTextCountForTest()

        assertTrue("Expected active trauma before pause", traumaBeforePause > 0.5f)
        assertTrue("Expected active particles before pause", particlesBeforePause > 0)
        assertTrue("Expected active shockwaves before pause", shockwavesBeforePause > 0)
        assertTrue("Expected active floating texts before pause", textsBeforePause > 0)

        // Step 100 frames while PAUSED: nothing should decay or expire, and shake offset must be (0, 0).
        repeat(100) {
            renderer.advanceFrameEffects(dt = 0.016f, phase = GamePhase.PAUSED, reducedMotion = false)
            assertEquals(0f, renderer.shakeOffsetX, 0.0001f)
            assertEquals(0f, renderer.shakeOffsetY, 0.0001f)
        }

        assertEquals(elapsedBeforePause, renderer.elapsedTimeForTest(), 0.0001f)
        assertEquals(spinBeforePause, renderer.bonusSpinAngleForTest(), 0.0001f)
        assertEquals(traumaBeforePause, renderer.traumaForTest(), 0.0001f)
        assertEquals(hitStopBeforePause, renderer.hitStopTimerForTest(), 0.0001f)
        assertEquals(flashBeforePause, renderer.impactFlashAlphaForTest(), 0.0001f)
        assertEquals(rippleBeforePause, renderer.eatRippleProgressForTest(), 0.0001f)
        assertEquals(particlesBeforePause, renderer.activeParticleCountForTest())
        assertEquals(shockwavesBeforePause, renderer.activeShockwaveCountForTest())
        assertEquals(textsBeforePause, renderer.activeFloatingTextCountForTest())

        // Resuming PLAYING advances timers and drains preserved trauma.
        repeat(10) {
            renderer.advanceFrameEffects(dt = 0.016f, phase = GamePhase.PLAYING, reducedMotion = false)
        }
        assertTrue(renderer.elapsedTimeForTest() > elapsedBeforePause)
        assertTrue(renderer.traumaForTest() < traumaBeforePause)
    }

    @Test
    fun gameOverPhaseContinuesAdvancingCrashVfx() {
        val renderer = SnakeBoardRenderer()
        val layout = BoardLayoutCalculator.compute(
            worldW = 540f,
            worldH = 960f,
            safeTop = 0f,
            safeBottom = 0f,
            dpadReserve = 20f,
        )

        renderer.ingestEventsForTesting(
            events = listOf(
                SimEvent.GameOver(impactPoint = GridPoint(5, 5), finalScore = 60, finalLength = 6, victory = false),
            ),
            layout = layout,
            reducedMotion = false,
        )

        val initialTrauma = renderer.traumaForTest()
        val initialFlash = renderer.impactFlashAlphaForTest()
        assertTrue(initialTrauma > 0f)
        assertTrue(initialFlash > 0f)

        repeat(30) {
            renderer.advanceFrameEffects(dt = 0.016f, phase = GamePhase.GAME_OVER, reducedMotion = false)
        }
        assertTrue(renderer.traumaForTest() < initialTrauma)
        assertTrue(renderer.impactFlashAlphaForTest() < initialFlash)
    }
}
