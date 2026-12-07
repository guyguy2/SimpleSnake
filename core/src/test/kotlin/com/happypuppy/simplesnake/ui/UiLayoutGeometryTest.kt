package com.happypuppy.simplesnake.ui

import com.happypuppy.simplesnake.SnakeRouteNavigator
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiLayoutGeometryTest {

    @Test
    fun allInteractiveControlsMeetMinimum48uTouchTarget() {
        val layout = UiLayoutState()
        val viewports = listOf(
            Triple(540f, 960f, 0f to 0f),
            Triple(540f, 1180f, 48f to 36f),
            Triple(412f, 892f, 44f to 32f),
        )
        for ((w, h, insets) in viewports) {
            layout.recompute(w, h, insets.first, insets.second)
            val rects = listOf(
                layout.titlePlayRect,
                layout.titleDifficultyRect,
                layout.titleSnakeStyleRect,
                layout.titleFoodStyleRect,
                layout.titleSettingsRect,
                layout.titleAboutRect,
                layout.hudPauseRect,
                layout.pauseResumeRect,
                layout.pauseRestartRect,
                layout.pauseSettingsRect,
                layout.pauseMainMenuRect,
                layout.gameOverPlayAgainRect,
                layout.gameOverMainMenuRect,
                layout.subscreenBackRect,
                layout.settingsSoundRow,
                layout.settingsMusicRow,
                layout.settingsHapticsRow,
                layout.settingsSnakeStyleRow,
                layout.settingsFoodStyleRow,
                layout.settingsAnimationsRow,
                layout.settingsDifficultyRow,
                layout.settingsWallModeRow,
                layout.settingsControlModeRow,
                layout.settingsRateRow,
                layout.settingsAboutRow,
                layout.settingsBottomBackRect,
                layout.aboutBottomBackRect,
            )
            for (r in rects) {
                assertTrue("Width too small ($r) on ${w}x$h", r.w >= UiLayoutState.MIN_TOUCH_TARGET)
                assertTrue("Height too small ($r) on ${w}x$h", r.h >= UiLayoutState.MIN_TOUCH_TARGET)
            }
            assertTrue(
                "About back button overlaps brand badge on ${w}x$h",
                layout.aboutBottomBackRect.y >= insets.second + 124f,
            )
        }
    }

    @Test
    fun titleDifficultySegmentsSelectSpecificDifficulty() {
        val layout = UiLayoutState()
        layout.recompute(540f, 960f, 0f, 0f)
        val r = layout.titleDifficultyRect
        val cy = r.y + r.h * 0.5f

        assertEquals(
            UiAction.SelectDifficulty(Difficulty.EASY),
            routeTouchDown(layout, r.x + r.w * 0.16f, cy, ScreenRoute.TITLE, GamePhase.READY),
        )
        assertEquals(
            UiAction.SelectDifficulty(Difficulty.NORMAL),
            routeTouchDown(layout, r.x + r.w * 0.50f, cy, ScreenRoute.TITLE, GamePhase.READY),
        )
        assertEquals(
            UiAction.SelectDifficulty(Difficulty.HARD),
            routeTouchDown(layout, r.x + r.w * 0.84f, cy, ScreenRoute.TITLE, GamePhase.READY),
        )
        assertEquals(
            UiAction.CycleSnakeStyle,
            routeTouchDown(
                layout,
                layout.titleSnakeStyleRect.x + layout.titleSnakeStyleRect.w * 0.5f,
                layout.titleSnakeStyleRect.y + layout.titleSnakeStyleRect.h * 0.5f,
                ScreenRoute.TITLE,
                GamePhase.READY,
            ),
        )
        assertEquals(
            UiAction.CycleFoodStyle,
            routeTouchDown(
                layout,
                layout.titleFoodStyleRect.x + layout.titleFoodStyleRect.w * 0.5f,
                layout.titleFoodStyleRect.y + layout.titleFoodStyleRect.h * 0.5f,
                ScreenRoute.TITLE,
                GamePhase.READY,
            ),
        )
    }

    @Test
    fun settingsRowsRouteToExpectedActions() {
        val layout = UiLayoutState()
        layout.recompute(540f, 1180f, 48f, 36f)

        fun tapCenter(r: HitRect): UiAction? =
            routeTouchDown(layout, r.x + r.w * 0.5f, r.y + r.h * 0.5f, ScreenRoute.SETTINGS, GamePhase.PAUSED)

        assertEquals(UiAction.ToggleSound, tapCenter(layout.settingsSoundRow))
        assertEquals(UiAction.ToggleMusic, tapCenter(layout.settingsMusicRow))
        assertEquals(UiAction.ToggleHaptics, tapCenter(layout.settingsHapticsRow))
        assertEquals(UiAction.CycleSnakeStyle, tapCenter(layout.settingsSnakeStyleRow))
        assertEquals(UiAction.CycleFoodStyle, tapCenter(layout.settingsFoodStyleRow))
        assertEquals(UiAction.ToggleAnimations, tapCenter(layout.settingsAnimationsRow))
        assertEquals(UiAction.CycleDifficulty, tapCenter(layout.settingsDifficultyRow))
        assertEquals(UiAction.ToggleWallMode, tapCenter(layout.settingsWallModeRow))
        assertEquals(UiAction.ToggleControlMode, tapCenter(layout.settingsControlModeRow))
        assertEquals(UiAction.RateApp, tapCenter(layout.settingsRateRow))
        assertEquals(UiAction.OpenAbout, tapCenter(layout.settingsAboutRow))
        assertEquals(UiAction.CloseSettings, tapCenter(layout.settingsBottomBackRect))
    }

    @Test
    fun routeNavigatorPreservesReturnRoutes() {
        val nav = SnakeRouteNavigator()
        assertEquals(ScreenRoute.TITLE, nav.route)

        nav.goToPlaying()
        nav.openSettings()
        assertEquals(ScreenRoute.SETTINGS, nav.route)
        nav.openAbout()
        assertEquals(ScreenRoute.ABOUT, nav.route)
        nav.closeAbout()
        assertEquals(ScreenRoute.SETTINGS, nav.route)
        nav.closeSettings()
        assertEquals(ScreenRoute.PLAYING, nav.route)
    }
}
