package com.happypuppy.simplesnake.ui

/**
 * Pure-Kotlin control registry for Simple Snake (zero libGDX/Android imports).
 * Records icon-bearing controls, their accessible contentDescriptions, presentation tiers,
 * toggle state awareness, and virtual bounds derived from [UiLayoutState].
 */
enum class SnakeControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class SnakeControlScreen {
    TITLE,
    HUD,
    PAUSED,
    GAME_OVER,
    SETTINGS,
    ABOUT,
}

data class SnakeControlBounds(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
}

data class SnakeIconControlSpec(
    val id: String,
    val screen: SnakeControlScreen,
    val contentDescription: String,
    val tier: SnakeControlTier,
    val bounds: SnakeControlBounds,
    val statefulToggle: Boolean = false,
)

object SnakeUiControls {
    const val MIN_TOUCH_SIZE: Float = 48f
    const val MIN_TOUCH_GAP: Float = 8f

    private fun HitRect.toBounds(): SnakeControlBounds = SnakeControlBounds(x, y, w, h)

    fun controlsForViewport(
        worldW: Float = 540f,
        worldH: Float = 960f,
        safeTop: Float = 0f,
        safeBottom: Float = 0f,
        soundEnabled: Boolean = true,
        musicEnabled: Boolean = true,
        hapticsEnabled: Boolean = true,
    ): List<SnakeIconControlSpec> {
        val layout = UiLayoutState().apply { recompute(worldW, worldH, safeTop, safeBottom) }
        return listOf(
            // Title
            SnakeIconControlSpec("title_settings", SnakeControlScreen.TITLE, "Open settings", SnakeControlTier.ICON_AND_LABEL, layout.titleSettingsRect.toBounds()),
            SnakeIconControlSpec("title_about", SnakeControlScreen.TITLE, "About Simple Snake", SnakeControlTier.ICON_AND_LABEL, layout.titleAboutRect.toBounds()),

            // Playing HUD
            SnakeIconControlSpec("hud_pause", SnakeControlScreen.HUD, "Pause game", SnakeControlTier.ICON_ONLY, layout.hudPauseRect.toBounds()),

            // Pause modal
            SnakeIconControlSpec("paused_restart", SnakeControlScreen.PAUSED, "Restart game", SnakeControlTier.ICON_AND_LABEL, layout.pauseRestartRect.toBounds()),
            SnakeIconControlSpec("paused_settings", SnakeControlScreen.PAUSED, "Open settings", SnakeControlTier.ICON_AND_LABEL, layout.pauseSettingsRect.toBounds()),
            SnakeIconControlSpec("paused_main_menu", SnakeControlScreen.PAUSED, "Return to main menu", SnakeControlTier.ICON_AND_LABEL, layout.pauseMainMenuRect.toBounds()),

            // Game Over modal
            SnakeIconControlSpec("gameover_main_menu", SnakeControlScreen.GAME_OVER, "Return to main menu", SnakeControlTier.ICON_AND_LABEL, layout.gameOverMainMenuRect.toBounds()),

            // Settings
            SnakeIconControlSpec("settings_top_back", SnakeControlScreen.SETTINGS, "Back", SnakeControlTier.ICON_ONLY, layout.subscreenBackRect.toBounds()),
            SnakeIconControlSpec(
                "settings_sound",
                SnakeControlScreen.SETTINGS,
                if (soundEnabled) "Sound Effects: on" else "Sound Effects: off",
                SnakeControlTier.ICON_AND_LABEL,
                layout.settingsSoundRow.toBounds(),
                statefulToggle = true,
            ),
            SnakeIconControlSpec(
                "settings_music",
                SnakeControlScreen.SETTINGS,
                if (musicEnabled) "Arcade Music: on" else "Arcade Music: off",
                SnakeControlTier.ICON_AND_LABEL,
                layout.settingsMusicRow.toBounds(),
                statefulToggle = true,
            ),
            SnakeIconControlSpec(
                "settings_haptics",
                SnakeControlScreen.SETTINGS,
                if (hapticsEnabled) "Haptic Feedback: on" else "Haptic Feedback: off",
                SnakeControlTier.ICON_AND_LABEL,
                layout.settingsHapticsRow.toBounds(),
                statefulToggle = true,
            ),
            SnakeIconControlSpec("settings_rate", SnakeControlScreen.SETTINGS, "Rate Simple Snake", SnakeControlTier.ICON_AND_LABEL, layout.settingsRateRow.toBounds()),
            SnakeIconControlSpec("settings_about", SnakeControlScreen.SETTINGS, "About Simple Snake", SnakeControlTier.ICON_AND_LABEL, layout.settingsAboutRow.toBounds()),
            SnakeIconControlSpec("settings_bottom_back", SnakeControlScreen.SETTINGS, "Back", SnakeControlTier.ICON_AND_LABEL, layout.settingsBottomBackRect.toBounds()),

            // About
            SnakeIconControlSpec("about_top_back", SnakeControlScreen.ABOUT, "Back", SnakeControlTier.ICON_ONLY, layout.subscreenBackRect.toBounds()),
            SnakeIconControlSpec("about_bottom_back", SnakeControlScreen.ABOUT, "Back", SnakeControlTier.ICON_AND_LABEL, layout.aboutBottomBackRect.toBounds()),
        )
    }
}
