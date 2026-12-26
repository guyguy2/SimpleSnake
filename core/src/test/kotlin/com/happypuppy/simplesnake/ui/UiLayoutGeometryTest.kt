package com.happypuppy.simplesnake.ui

import com.happypuppy.simplesnake.SnakeRouteNavigator
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.GamePhase
import com.happypuppy.simplesnake.input.GameInputController
import com.happypuppy.simplesnake.render.BoardLayoutCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun rectsOverlap(a: HitRect, b: HitRect): Boolean =
        a.x < b.x + b.w - 0.01f &&
            a.x + a.w > b.x + 0.01f &&
            a.y < b.y + b.h - 0.01f &&
            a.y + a.h > b.y + 0.01f

    private fun assertNoPairwiseOverlap(label: String, rects: List<Pair<String, HitRect>>) {
        for (i in rects.indices) {
            for (j in i + 1 until rects.size) {
                val (nameA, rectA) = rects[i]
                val (nameB, rectB) = rects[j]
                assertTrue(
                    "$label: $nameA ($rectA) overlaps $nameB ($rectB)",
                    !rectsOverlap(rectA, rectB),
                )
            }
        }
    }

    @Test
    fun allInteractiveControlsMeet48dpPhysicalSizeWithoutOverlapOnPhones() {
        data class DisplayCase(
            val name: String,
            val worldW: Float,
            val worldH: Float,
            val safeTop: Float,
            val safeBottom: Float,
            val backBufferWidthPx: Int,
            val density: Float,
        )

        val displays = listOf(
            // Pixel_10: 1080x2402 @ 2.625 (411.43x915dp)
            DisplayCase("Pixel_10_411dp", 540f, 1201f, 54f, 38f, 1080, 2.625f),
            // Compact modern Android phone: 1080x2400 @ 3.0 (360x800dp)
            DisplayCase("Compact_360x800dp", 540f, 1200f, 54f, 36f, 1080, 3.0f),
            // iPhone 15/16 Logical mode: backBuffer 1179 @ 2.875
            DisplayCase("iPhone_15", 540f, 1171f, 81f, 47f, 1179, 2.875f),
            // Compact 16:9 phone: 720x1280 @ 2.0 (360x640dp)
            DisplayCase("Compact_360x640dp", 540f, 960f, 36f, 24f, 720, 2.0f),
        )

        val layout = UiLayoutState()
        for (d in displays) {
            val minTouchWorld = UiLayoutState.minTouchWorldForDisplay(d.worldW, d.backBufferWidthPx, d.density)
            val dpPerWorldUnit = (d.backBufferWidthPx / d.density) / d.worldW
            layout.recompute(d.worldW, d.worldH, d.safeTop, d.safeBottom, minTouchTarget = minTouchWorld)

            val allControls = listOf(
                "titlePlay" to layout.titlePlayRect,
                "titleDifficulty" to layout.titleDifficultyRect,
                "titleSnakeStyle" to layout.titleSnakeStyleRect,
                "titleFoodStyle" to layout.titleFoodStyleRect,
                "titleSettings" to layout.titleSettingsRect,
                "titleAbout" to layout.titleAboutRect,
                "hudPause" to layout.hudPauseRect,
                "pauseResume" to layout.pauseResumeRect,
                "pauseRestart" to layout.pauseRestartRect,
                "pauseSettings" to layout.pauseSettingsRect,
                "pauseMainMenu" to layout.pauseMainMenuRect,
                "gameOverPlayAgain" to layout.gameOverPlayAgainRect,
                "gameOverMainMenu" to layout.gameOverMainMenuRect,
                "subscreenBack" to layout.subscreenBackRect,
                "settingsSound" to layout.settingsSoundRow,
                "settingsMusic" to layout.settingsMusicRow,
                "settingsHaptics" to layout.settingsHapticsRow,
                "settingsSnakeStyle" to layout.settingsSnakeStyleRow,
                "settingsFoodStyle" to layout.settingsFoodStyleRow,
                "settingsAnimations" to layout.settingsAnimationsRow,
                "settingsDifficulty" to layout.settingsDifficultyRow,
                "settingsWallMode" to layout.settingsWallModeRow,
                "settingsControlMode" to layout.settingsControlModeRow,
                "settingsRate" to layout.settingsRateRow,
                "settingsAbout" to layout.settingsAboutRow,
                "settingsBottomBack" to layout.settingsBottomBackRect,
                "aboutBottomBack" to layout.aboutBottomBackRect,
            )

            for ((name, rect) in allControls) {
                val physicalW = rect.w * dpPerWorldUnit
                val physicalH = rect.h * dpPerWorldUnit
                assertTrue(
                    "${d.name} $name physical width ${physicalW}dp < 48dp ($rect)",
                    physicalW >= 48f - 0.05f,
                )
                assertTrue(
                    "${d.name} $name physical height ${physicalH}dp < 48dp ($rect)",
                    physicalH >= 48f - 0.05f,
                )
            }

            assertNoPairwiseOverlap(
                "${d.name} Title",
                listOf(
                    "difficulty" to layout.titleDifficultyRect,
                    "snakeStyle" to layout.titleSnakeStyleRect,
                    "foodStyle" to layout.titleFoodStyleRect,
                    "play" to layout.titlePlayRect,
                    "settings" to layout.titleSettingsRect,
                    "about" to layout.titleAboutRect,
                ),
            )
            assertNoPairwiseOverlap(
                "${d.name} Pause",
                listOf(
                    "resume" to layout.pauseResumeRect,
                    "restart" to layout.pauseRestartRect,
                    "settings" to layout.pauseSettingsRect,
                    "mainMenu" to layout.pauseMainMenuRect,
                ),
            )
            assertNoPairwiseOverlap(
                "${d.name} GameOver",
                listOf(
                    "playAgain" to layout.gameOverPlayAgainRect,
                    "mainMenu" to layout.gameOverMainMenuRect,
                ),
            )
            assertNoPairwiseOverlap(
                "${d.name} SettingsRows",
                listOf(
                    "sound" to layout.settingsSoundRow,
                    "music" to layout.settingsMusicRow,
                    "haptics" to layout.settingsHapticsRow,
                    "snake" to layout.settingsSnakeStyleRow,
                    "food" to layout.settingsFoodStyleRow,
                    "anim" to layout.settingsAnimationsRow,
                    "diff" to layout.settingsDifficultyRow,
                    "wall" to layout.settingsWallModeRow,
                    "ctrl" to layout.settingsControlModeRow,
                    "rate" to layout.settingsRateRow,
                    "about" to layout.settingsAboutRow,
                ),
            )
            if (layout.settingsMaxScroll == 0f) {
                assertTrue(
                    "${d.name} Settings support card must clear bottom BACK",
                    layout.settingsSupportCard.y >= layout.settingsBottomBackRect.y + layout.settingsBottomBackRect.h + 4f,
                )
            }
        }
    }

    @Test
    fun compactShortViewportScrollsSettingsRowsCleanly() {
        val layout = UiLayoutState()
        val minTouch = UiLayoutState.minTouchWorldForDisplay(540f, 720, 2.0f) // 72u
        layout.recompute(540f, 960f, 36f, 24f, minTouchTarget = minTouch)

        assertTrue("Expected overflow scroll range on 360x640dp", layout.settingsMaxScroll > 0f)

        // When scrolled to the bottom, About row sits inside the scroll viewport and routes cleanly.
        val maxScroll = layout.settingsMaxScroll
        val aboutVisualY = layout.settingsAboutRow.y + layout.settingsAboutRow.h * 0.5f + maxScroll
        assertTrue(aboutVisualY in layout.settingsScrollBottomY..layout.settingsScrollTopY)
        assertEquals(
            UiAction.OpenAbout,
            routeTouchDown(
                layout = layout,
                worldX = layout.settingsAboutRow.x + layout.settingsAboutRow.w * 0.5f,
                worldY = aboutVisualY,
                route = ScreenRoute.SETTINGS,
                phase = GamePhase.READY,
                settingsScrollY = maxScroll,
            ),
        )

        // Touch in the gap between bottom BACK button and scroll viewport bottom is ignored.
        val gapY = (layout.settingsBottomBackRect.y + layout.settingsBottomBackRect.h + layout.settingsScrollBottomY) * 0.5f
        assertNull(
            routeTouchDown(
                layout = layout,
                worldX = layout.settingsAboutRow.x + layout.settingsAboutRow.w * 0.5f,
                worldY = gapY,
                route = ScreenRoute.SETTINGS,
                phase = GamePhase.READY,
                settingsScrollY = 0f,
            ),
        )
    }

    @Test
    fun horizontalSafeInsetsShiftHudBackButtonBoardAndDpadInward() {
        val base = UiLayoutState().apply { recompute(540f, 960f, 36f, 24f) }
        val inset = UiLayoutState().apply {
            recompute(540f, 960f, 36f, 24f, safeLeft = 40f, safeRight = 32f)
        }

        assertEquals(base.subscreenBackRect.x + 40f, inset.subscreenBackRect.x, 0.01f)
        assertEquals(base.hudPauseRect.x - 32f, inset.hudPauseRect.x, 0.01f)
        assertTrue(inset.hudLeftContentX >= 40f)
        assertTrue(inset.hudBonusBarRect.x + inset.hudBonusBarRect.w <= inset.hudPauseRect.x - 10f)

        val baseBoard = BoardLayoutCalculator.compute(540f, 960f, 36f, 24f, 20f)
        val insetBoard = BoardLayoutCalculator.compute(540f, 960f, 36f, 24f, 20f, safeLeft = 40f, safeRight = 32f)
        assertTrue("Board left edge must respect safeLeft", insetBoard.originX >= 40f + BoardLayoutCalculator.SIDE_PADDING - 0.01f)
        assertTrue(
            "Board right edge must respect safeRight",
            insetBoard.originX + insetBoard.boardWidth <= 540f - 32f - BoardLayoutCalculator.SIDE_PADDING + 0.01f,
        )
        assertTrue(insetBoard.boardWidth < baseBoard.boardWidth)

        val input = GameInputController(onDirection = {}, densityProvider = { 2f })
        input.setLayout(540f, 960f, 24f, bottomZoneTopY = 200f, safeLeft = 40f, safeRight = 32f)
        val pad = input.bottomPadBounds()
        assertEquals(40f + GameInputController.BOTTOM_PAD_SIDE_MARGIN, pad.x, 0.01f)
        assertEquals(
            540f - 32f - GameInputController.BOTTOM_PAD_SIDE_MARGIN,
            pad.x + pad.w,
            0.01f,
        )
    }
}
