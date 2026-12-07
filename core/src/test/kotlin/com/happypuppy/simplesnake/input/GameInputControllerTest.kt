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
}
