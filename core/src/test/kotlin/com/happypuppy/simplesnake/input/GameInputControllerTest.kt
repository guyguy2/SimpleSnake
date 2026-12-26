package com.happypuppy.simplesnake.input

import com.happypuppy.simplesnake.core.ControlMode
import com.happypuppy.simplesnake.core.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameInputControllerTest {

    @Test
    fun swipeAnywhereQueuesMultiTurnDragsWithoutLiftingFinger() {
        val dirs = mutableListOf<Direction>()
        val controller = GameInputController(
            onDirection = { dirs.add(it) },
            densityProvider = { 2f },
        ).apply {
            controlMode = ControlMode.SWIPE
            inputEnabled = true
            setLayout(540f, 960f, 0f)
        }

        assertTrue(controller.onTouchDown(0, 200f, 400f))
        assertTrue(controller.onTouchDragged(0, 240f, 400f))
        assertTrue(controller.onTouchDragged(0, 240f, 350f))
        assertTrue(controller.onTouchDragged(0, 190f, 350f))
        assertTrue(controller.onTouchUp(0))

        assertEquals(listOf(Direction.RIGHT, Direction.DOWN, Direction.LEFT), dirs)
    }

    @Test
    fun dpadModeIgnoresTouchesAboveBottomZoneAndRespondsInsidePad() {
        val dirs = mutableListOf<Direction>()
        val controller = GameInputController(
            onDirection = { dirs.add(it) },
            densityProvider = { 2f },
        ).apply {
            controlMode = ControlMode.DPAD
            inputEnabled = true
            setLayout(540f, 960f, 0f, bottomZoneTopY = 200f)
        }

        assertFalse(controller.onTouchDown(0, 270f, 500f))
        assertTrue(controller.onTouchDown(0, 100f, 100f))
        assertTrue(controller.onTouchDragged(0, 100f, 150f))
        assertEquals(listOf(Direction.UP), dirs)
        assertEquals(Direction.UP, controller.activeDirection())

        assertTrue(controller.onTouchUp(0))
        assertEquals(Direction.NONE, controller.activeDirection())
    }

    @Test
    fun disabledControllerRejectsInput() {
        val dirs = mutableListOf<Direction>()
        val controller = GameInputController(
            onDirection = { dirs.add(it) },
            densityProvider = { 2f },
        ).apply {
            inputEnabled = false
        }

        assertFalse(controller.onTouchDown(0, 100f, 100f))
        assertTrue(dirs.isEmpty())
    }

    @Test
    fun swipeThresholdMatchesPhysical14dpOnBothAndroidPixelsAndIosLogicalMode() {
        // Android Pixel_10 (HdpiMode.Pixels): width = 1080, backBufferWidth = 1080, density = 2.625.
        val androidController = GameInputController(
            onDirection = {},
            densityProvider = { 2.625f },
            backBufferWidthProvider = { 1080 },
        ).apply {
            setLayout(540f, 1201f, 38f)
        }
        val androidThresholdWorld = androidController.swipeThresholdWorld()
        val androidPhysicalDp = androidThresholdWorld * (1080f / 2.625f) / 540f
        assertEquals(14f, androidPhysicalDp, 0.1f)

        // iOS iPhone 15/16 (HdpiMode.Logical): logical width = 393, backBufferWidth = 1179, density = 2.875.
        val iosController = GameInputController(
            onDirection = {},
            densityProvider = { 2.875f },
            backBufferWidthProvider = { 1179 },
        ).apply {
            setLayout(540f, 1171f, 47f)
        }
        val iosThresholdWorld = iosController.swipeThresholdWorld()
        val iosPhysicalDp = iosThresholdWorld * (1179f / 2.875f) / 540f
        val iosLogicalPt = iosThresholdWorld * 393f / 540f
        assertEquals(14f, iosPhysicalDp, 0.1f)
        assertTrue("iOS swipe threshold ($iosLogicalPt pt) must not double-scale", iosLogicalPt in 12.5f..15.5f)
        assertTrue("iOS world threshold ($iosThresholdWorld) should match Android (~18.4u)", iosThresholdWorld < 22f)
    }

    @Test
    fun bottomPadBoundsReusesCachedRectAcrossCalls() {
        val controller = GameInputController(
            onDirection = {},
            densityProvider = { 2f },
        ).apply {
            setLayout(540f, 960f, 20f, bottomZoneTopY = 200f, safeLeft = 16f, safeRight = 24f)
        }
        val first = controller.bottomPadBounds()
        val second = controller.bottomPadBounds()
        assertTrue("bottomPadBounds() should reuse cached HitRect without reallocating", first === second)
    }
}
