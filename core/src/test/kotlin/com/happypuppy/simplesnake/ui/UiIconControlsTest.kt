package com.happypuppy.simplesnake.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

class UiIconControlsTest {

    private val viewports = listOf(
        listOf(540f, 960f, 0f, 0f),
        listOf(540f, 1180f, 48f, 36f),
        listOf(412f, 892f, 44f, 32f),
    )

    @Test
    fun allControlsHaveUniqueIdsAndContentDescriptions() {
        val controls = SnakeUiControls.controlsForViewport()
        val ids = controls.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        for (c in controls) {
            assertTrue("${c.id} needs a non-blank contentDescription", c.contentDescription.isNotBlank())
        }
    }

    @Test
    fun allControlsMeet48uTouchTargetAcrossViewports() {
        for ((w, h, top, bot) in viewports) {
            for (c in SnakeUiControls.controlsForViewport(w, h, top, bot)) {
                assertTrue("${w}x$h ${c.id} width ${c.bounds.w} < ${SnakeUiControls.MIN_TOUCH_SIZE}", c.bounds.w >= SnakeUiControls.MIN_TOUCH_SIZE)
                assertTrue("${w}x$h ${c.id} height ${c.bounds.h} < ${SnakeUiControls.MIN_TOUCH_SIZE}", c.bounds.h >= SnakeUiControls.MIN_TOUCH_SIZE)
            }
        }
    }

    @Test
    fun standaloneControlsRespect8uGapAndGroupedRowsDoNotOverlap() {
        val groupedCardRows = setOf(
            "settings_sound",
            "settings_music",
            "settings_haptics",
            "settings_rate",
            "settings_about",
        )
        for ((w, h, top, bot) in viewports) {
            val byScreen = SnakeUiControls.controlsForViewport(w, h, top, bot).groupBy { it.screen }
            for ((screen, controls) in byScreen) {
                for (i in controls.indices) {
                    for (j in i + 1 until controls.size) {
                        val a = controls[i]
                        val b = controls[j]
                        val dx = max(0f, max(a.bounds.x - b.bounds.right, b.bounds.x - a.bounds.right))
                        val dy = max(0f, max(a.bounds.y - b.bounds.top, b.bounds.y - a.bounds.top))
                        val gap = max(dx, dy)
                        val bothAdjacentCardRows = a.id in groupedCardRows && b.id in groupedCardRows
                        val requiredGap = if (bothAdjacentCardRows) 0f else SnakeUiControls.MIN_TOUCH_GAP
                        assertTrue(
                            "${w}x$h [$screen] ${a.id} and ${b.id} gap ($gap) must be >= $requiredGap",
                            gap >= requiredGap - 0.01f,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun audioAndHapticTogglesReflectOnAndOffDescriptions() {
        val onMap = SnakeUiControls.controlsForViewport(soundEnabled = true, musicEnabled = true, hapticsEnabled = true).associateBy { it.id }
        val offMap = SnakeUiControls.controlsForViewport(soundEnabled = false, musicEnabled = false, hapticsEnabled = false).associateBy { it.id }
        for (id in listOf("settings_sound", "settings_music", "settings_haptics")) {
            assertTrue("$id must be marked statefulToggle", onMap[id]?.statefulToggle == true)
            assertNotEquals(
                "$id description must reflect toggle state change",
                onMap[id]?.contentDescription,
                offMap[id]?.contentDescription,
            )
        }
    }
}
