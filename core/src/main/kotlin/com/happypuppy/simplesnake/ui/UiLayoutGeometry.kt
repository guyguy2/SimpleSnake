package com.happypuppy.simplesnake.ui

import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.GamePhase

/**
 * Pure-Kotlin typography scale tokens for Simple Snake. Each scale is multiplied by
 * [ARCADE_FONT_SCALE_FACTOR] when the 36px `arcade_ui.fnt` atlas is loaded, so every
 * value here stays <= 2.38 to keep effective totalScale <= 1.00 (crisp downsampling).
 */
internal object UiTypography {
    /** Base factor that maps the 36px `arcade_ui.fnt` atlas onto the 540u-wide world. */
    const val ARCADE_FONT_SCALE_FACTOR = 0.42f

    /** Nominal font em-size (`size=36`) of `arcade_ui.fnt` in atlas pixels. */
    const val ARCADE_FONT_EM_SIZE = 36f

    /** `arcade_ui.fnt` capital ink height (`capHeight` as libGDX computes it) in atlas pixels. */
    const val ARCADE_FONT_CAP_HEIGHT = 27f

    /** `arcade_ui.fnt` descender depth below the cap baseline (`-descent`) in atlas pixels. */
    const val ARCADE_FONT_DESCENT = 8f

    // Shared sub-screen chrome (Settings + About)
    const val SUBSCREEN_TITLE = 1.58f
    const val SUBSCREEN_BACK_BUTTON = 1.26f

    // Settings
    const val SETTINGS_SECTION_HEADER = 1.04f
    const val SETTINGS_ROW_TITLE = 1.26f
    const val SETTINGS_ROW_SUBTITLE = 1.02f
    const val SETTINGS_STYLE_PILL = 1.08f
    const val SETTINGS_DIFFICULTY_PILL = 1.10f
    const val SETTINGS_SEGMENTED_TOGGLE = 1.06f

    // About
    const val ABOUT_APP_NAME = 2.00f
    const val ABOUT_VERSION = 1.12f
    const val ABOUT_TAGLINE = 1.12f
    const val ABOUT_TRUST = 1.06f
    const val ABOUT_STUDIO = 1.22f
    const val ABOUT_COPYRIGHT = 1.02f

    // Title screen
    const val TITLE_GAME_NAME = 2.30f
    const val TITLE_TAGLINE = 1.10f
    const val TITLE_SUMMARY_LABEL = 1.04f
    const val TITLE_SUMMARY_VALUE = 1.65f
    const val TITLE_DIFFICULTY_PILL = 1.14f
    const val TITLE_STYLE_PILL = 1.05f
    const val TITLE_PRIMARY_CTA = 1.48f
    const val TITLE_SECONDARY_BUTTON = 1.24f

    // Startup splash
    const val SPLASH_STUDIO_TITLE = 1.60f
    const val SPLASH_PRESENTS = 1.02f
    const val SPLASH_GAME_NAME = 2.15f
    const val SPLASH_TAGLINE = 1.06f
    const val SPLASH_SKIP_HINT = 1.00f

    // Modals (Pause + Game Over)
    const val MODAL_TITLE = 1.64f
    const val MODAL_SUBTITLE = 1.04f
    const val MODAL_PRIMARY_CTA = 1.38f
    const val MODAL_SECONDARY_BUTTON = 1.26f
    const val GAME_OVER_BADGE = 1.10f
    const val GAME_OVER_STATUS = 1.06f
    const val GAME_OVER_STAT_LABEL = 1.06f
    const val GAME_OVER_STAT_VALUE_PRIMARY = 1.38f
    const val GAME_OVER_STAT_VALUE_SECONDARY = 1.24f
    const val GAME_OVER_STAT_VALUE_LENGTH = 1.08f

    // Playing HUD
    const val HUD_LABEL = 0.96f
    const val HUD_SCORE_VALUE = 1.30f
    const val HUD_LENGTH_VALUE = 1.02f
    const val HUD_WALL_BADGE = 0.96f
    const val HUD_BONUS_LABEL = 0.98f
    const val HUD_BONUS_POINTS = 1.14f
    const val HUD_BEST_VALUE = 1.18f
    const val HUD_SPEED_VALUE = 1.02f

    /** Vertical distance from a two-line row's center to each line's center (title up, subtitle down). */
    fun settingRowLineOffset(rowH: Float): Float = (rowH * 0.19f).coerceIn(11.5f, 17f)
}

/**
 * Pure-Kotlin Option A layout geometry for all Simple Snake screens and modal overlays.
 * Uses libGDX Y-up virtual world coordinates (0 = bottom, worldH = top) and guarantees
 * >= 48 virtual-unit touch targets across all interactive controls.
 */
internal class UiLayoutState {
    var worldW: Float = 540f
    var worldH: Float = 960f
    var safeTop: Float = 0f
    var safeBottom: Float = 0f
    var safeLeft: Float = 0f
    var safeRight: Float = 0f
    var minTouchTarget: Float = MIN_TOUCH_TARGET

    // Title screen
    var titleCardX: Float = 0f
    var titleCardW: Float = 380f
    var titleCenterX: Float = 270f
    var titleCenterY: Float = 480f
    var titleSummaryCard = HitRect(0f, 0f, 0f, 0f)
    var titleDifficultyRect = HitRect(0f, 0f, 0f, 0f)
    var titleSnakeStyleRect = HitRect(0f, 0f, 0f, 0f)
    var titleFoodStyleRect = HitRect(0f, 0f, 0f, 0f)
    var titlePlayRect = HitRect(0f, 0f, 0f, 0f)
    var titleSettingsRect = HitRect(0f, 0f, 0f, 0f)
    var titleAboutRect = HitRect(0f, 0f, 0f, 0f)

    // Playing Top HUD
    var hudRect = HitRect(0f, 0f, 0f, 0f)
    var hudLeftContentX: Float = 14f
    var hudScoreValueX: Float = HUD_SCORE_VALUE_X
    var hudPauseRect = HitRect(0f, 0f, 0f, 0f)
    var hudWallBadgeRect = HitRect(0f, 0f, 0f, 0f)
    var hudBonusBarRect = HitRect(0f, 0f, 0f, 0f)

    // Modal Pause
    var pauseCard = HitRect(0f, 0f, 0f, 0f)
    var pauseResumeRect = HitRect(0f, 0f, 0f, 0f)
    var pauseRestartRect = HitRect(0f, 0f, 0f, 0f)
    var pauseSettingsRect = HitRect(0f, 0f, 0f, 0f)
    var pauseMainMenuRect = HitRect(0f, 0f, 0f, 0f)

    // Game Over Modal
    var gameOverCard = HitRect(0f, 0f, 0f, 0f)
    var gameOverBadgeRect = HitRect(0f, 0f, 0f, 0f)
    var gameOverStatsRect = HitRect(0f, 0f, 0f, 0f)
    var gameOverPlayAgainRect = HitRect(0f, 0f, 0f, 0f)
    var gameOverMainMenuRect = HitRect(0f, 0f, 0f, 0f)

    // Shared sub-screen Top Bar
    var topBarRect = HitRect(0f, 0f, 0f, 0f)
    var subscreenBackRect = HitRect(0f, 0f, 0f, 0f)

    // Settings Option A Grouped Cards (11 total rows across 4 sections)
    var settingsAudioHeaderY: Float = 0f
    var settingsAudioCard = HitRect(0f, 0f, 0f, 0f)
    var settingsSoundRow = HitRect(0f, 0f, 0f, 0f)
    var settingsMusicRow = HitRect(0f, 0f, 0f, 0f)
    var settingsHapticsRow = HitRect(0f, 0f, 0f, 0f)

    var settingsAppearanceHeaderY: Float = 0f
    var settingsAppearanceCard = HitRect(0f, 0f, 0f, 0f)
    var settingsSnakeStyleRow = HitRect(0f, 0f, 0f, 0f)
    var settingsFoodStyleRow = HitRect(0f, 0f, 0f, 0f)
    var settingsAnimationsRow = HitRect(0f, 0f, 0f, 0f)
    var settingsSnakeStylePill = HitRect(0f, 0f, 0f, 0f)
    var settingsFoodStylePill = HitRect(0f, 0f, 0f, 0f)

    var settingsGameplayHeaderY: Float = 0f
    var settingsGameplayCard = HitRect(0f, 0f, 0f, 0f)
    var settingsDifficultyRow = HitRect(0f, 0f, 0f, 0f)
    var settingsWallModeRow = HitRect(0f, 0f, 0f, 0f)
    var settingsControlModeRow = HitRect(0f, 0f, 0f, 0f)
    var settingsDifficultyPill = HitRect(0f, 0f, 0f, 0f)
    var settingsWallToggle = HitRect(0f, 0f, 0f, 0f)
    var settingsControlToggle = HitRect(0f, 0f, 0f, 0f)

    var settingsSupportHeaderY: Float = 0f
    var settingsSupportCard = HitRect(0f, 0f, 0f, 0f)
    var settingsRateRow = HitRect(0f, 0f, 0f, 0f)
    var settingsAboutRow = HitRect(0f, 0f, 0f, 0f)

    var settingsBottomBackRect = HitRect(0f, 0f, 0f, 0f)
    var settingsScrollTopY: Float = 0f
    var settingsScrollBottomY: Float = 0f
    var settingsMaxScroll: Float = 0f

    // About screen
    var aboutContainerX: Float = 0f
    var aboutContainerW: Float = 0f
    var aboutCenterX: Float = 270f
    var aboutEmblemCenterY: Float = 0f
    var aboutTitleY: Float = 0f
    var aboutVersionPill = HitRect(0f, 0f, 0f, 0f)
    var aboutTaglineY: Float = 0f
    var aboutTrustPill = HitRect(0f, 0f, 0f, 0f)
    var aboutStudioY: Float = 0f
    var aboutCopyrightY: Float = 0f
    var aboutInfoCard = HitRect(0f, 0f, 0f, 0f)
    var aboutInfoRow1 = HitRect(0f, 0f, 0f, 0f)
    var aboutInfoRow2 = HitRect(0f, 0f, 0f, 0f)
    var aboutBottomBackRect = HitRect(0f, 0f, 0f, 0f)
    var aboutColophonLogoRect = HitRect(0f, 0f, 0f, 0f)

    init {
        recompute(540f, 960f, 0f, 0f)
    }

    fun recompute(
        worldW: Float,
        worldH: Float,
        safeTop: Float,
        safeBottom: Float,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
        minTouchTarget: Float = MIN_TOUCH_TARGET,
    ) {
        this.worldW = worldW.coerceAtLeast(320f)
        this.worldH = worldH.coerceAtLeast(480f)
        this.safeTop = safeTop.coerceAtLeast(0f)
        this.safeBottom = safeBottom.coerceAtLeast(0f)
        this.safeLeft = safeLeft.coerceAtLeast(0f)
        this.safeRight = safeRight.coerceAtLeast(0f)
        this.minTouchTarget = minTouchTarget.coerceAtLeast(MIN_TOUCH_TARGET)

        recomputeTitle()
        recomputeHud()
        recomputePauseModal()
        recomputeGameOverModal()
        recomputeSubscreenBar()
        recomputeSettings()
        recomputeAbout()
    }

    private fun recomputeTitle() {
        val usableW = (worldW - safeLeft - safeRight).coerceAtLeast(320f)
        val contentW = (usableW - 48f).coerceAtMost(420f)
        val contentX = safeLeft + (usableW - contentW) * 0.5f
        val topEdge = worldH - safeTop - 24f
        val bottomEdge = safeBottom + 24f

        val diffH = maxOf(52f, minTouchTarget)
        val styleH = maxOf(48f, minTouchTarget)
        val playH = maxOf(60f, minTouchTarget)
        val secH = maxOf(52f, minTouchTarget)
        val bottomExtent = 222f + (diffH - 52f) + (styleH - 48f) + (playH - 60f) + (secH - 52f)

        var cy = bottomEdge + (topEdge - bottomEdge) * 0.5f
        if (cy - bottomExtent < bottomEdge) {
            cy = (bottomEdge + bottomExtent).coerceAtMost(topEdge - 284f)
        }

        titleCardX = contentX
        titleCardW = contentW
        titleCenterX = safeLeft + usableW * 0.5f
        titleCenterY = cy

        titleSummaryCard = HitRect(contentX, cy + 44f, contentW, 90f)
        val diffY = titleSummaryCard.y - 14f - diffH
        titleDifficultyRect = HitRect(contentX, diffY, contentW, diffH)

        val halfW = (contentW - 12f) * 0.5f
        val styleY = diffY - 14f - styleH
        titleSnakeStyleRect = HitRect(contentX, styleY, halfW, styleH)
        titleFoodStyleRect = HitRect(contentX + halfW + 12f, styleY, halfW, styleH)

        val playY = styleY - 14f - playH
        titlePlayRect = HitRect(contentX, playY, contentW, playH)

        val secY = playY - 12f - secH
        titleSettingsRect = HitRect(contentX, secY, halfW, secH)
        titleAboutRect = HitRect(contentX + halfW + 12f, secY, halfW, secH)
    }

    private fun recomputeHud() {
        val pauseSize = maxOf(52f, minTouchTarget)
        val hudH = maxOf(HUD_HEIGHT, pauseSize)
        val hudY = worldH - safeTop - hudH
        hudRect = HitRect(0f, hudY, worldW, hudH)
        val pauseMarginRight = if (pauseSize > 64f) 6f else 12f
        hudPauseRect = HitRect(
            worldW - safeRight - pauseMarginRight - pauseSize,
            hudY + (hudH - pauseSize) * 0.5f,
            pauseSize,
            pauseSize,
        )
        hudLeftContentX = safeLeft + 14f
        hudScoreValueX = safeLeft + HUD_SCORE_VALUE_X
        hudWallBadgeRect = HitRect(
            safeLeft + HUD_WALL_BADGE_X,
            hudY + HUD_BOTTOM_ROW_OFFSET_Y - HUD_WALL_BADGE_H * 0.5f,
            HUD_WALL_BADGE_W,
            HUD_WALL_BADGE_H,
        )
        val barX = safeLeft + 216f
        val barW = (hudPauseRect.x - 12f - barX).coerceAtLeast(110f)
        hudBonusBarRect = HitRect(barX, hudY + 16f, barW, 12f)
    }

    private fun recomputePauseModal() {
        val usableW = (worldW - safeLeft - safeRight).coerceAtLeast(320f)
        val cardW = (usableW - 56f).coerceAtMost(MODAL_MAX_W)
        val btnH = maxOf(50f, minTouchTarget)
        val resumeH = maxOf(54f, minTouchTarget)
        val gap = 12f
        val cardH = 24f + btnH * 3f + resumeH + gap * 3f + 98f
        val cardX = safeLeft + (usableW - cardW) * 0.5f
        val cardY = (worldH - cardH) * 0.5f
        pauseCard = HitRect(cardX, cardY, cardW, cardH)

        val btnX = cardX + 24f
        val btnW = cardW - 48f
        pauseMainMenuRect = HitRect(btnX, cardY + 24f, btnW, btnH)
        pauseSettingsRect = HitRect(btnX, pauseMainMenuRect.y + btnH + gap, btnW, btnH)
        pauseRestartRect = HitRect(btnX, pauseSettingsRect.y + btnH + gap, btnW, btnH)
        pauseResumeRect = HitRect(btnX, pauseRestartRect.y + btnH + gap, btnW, resumeH)
    }

    private fun recomputeGameOverModal() {
        val usableW = (worldW - safeLeft - safeRight).coerceAtLeast(320f)
        val cardW = (usableW - 56f).coerceAtMost(MODAL_MAX_W)
        val btnH = maxOf(50f, minTouchTarget)
        val playAgainH = maxOf(54f, minTouchTarget)
        val cardH = 24f + btnH + 12f + playAgainH + 16f + 128f + 104f
        val cardX = safeLeft + (usableW - cardW) * 0.5f
        val cardY = (worldH - cardH) * 0.5f
        gameOverCard = HitRect(cardX, cardY, cardW, cardH)

        val cx = cardX + cardW * 0.5f
        gameOverBadgeRect = HitRect(
            cx - GAME_OVER_BADGE_W * 0.5f,
            cardY + cardH - 96f,
            GAME_OVER_BADGE_W,
            GAME_OVER_BADGE_H,
        )

        val innerX = cardX + 24f
        val innerW = cardW - 48f
        gameOverMainMenuRect = HitRect(innerX, cardY + 24f, innerW, btnH)
        gameOverPlayAgainRect = HitRect(innerX, gameOverMainMenuRect.y + btnH + 12f, innerW, playAgainH)
        gameOverStatsRect = HitRect(innerX, gameOverPlayAgainRect.y + playAgainH + 16f, innerW, 128f)
    }

    private fun recomputeSubscreenBar() {
        val backSize = maxOf(52f, minTouchTarget)
        val barH = maxOf(TOP_BAR_HEIGHT, backSize + 4f)
        val topBarY = worldH - safeTop - barH
        topBarRect = HitRect(0f, topBarY, worldW, barH)
        subscreenBackRect = HitRect(safeLeft + 12f, topBarY + (barH - backSize) * 0.5f, backSize, backSize)
    }

    private fun recomputeSettings() {
        val usableW = (worldW - safeLeft - safeRight).coerceAtLeast(320f)
        val marginX = (usableW * 0.036f).coerceIn(16f, 32f)
        val containerW = (usableW - marginX * 2f).coerceAtLeast(280f)
        val containerX = safeLeft + marginX

        val availableH = (topBarRect.y - safeBottom).coerceAtLeast(500f)
        val topPad = (availableH * 0.018f).coerceIn(10f, 24f)
        val bottomPad = (availableH * 0.018f).coerceIn(12f, 24f)
        val backBtnH = maxOf((availableH * 0.054f).coerceIn(50f, 60f), minTouchTarget)
        val backBtnGap = (availableH * 0.018f).coerceIn(10f, 24f)

        val backBtnY = safeBottom + bottomPad
        settingsBottomBackRect = HitRect(containerX, backBtnY, containerW, backBtnH)

        val contentTop = topBarRect.y - topPad
        val contentBottom = backBtnY + backBtnH + backBtnGap
        val usableH = (contentTop - contentBottom).coerceAtLeast(430f)
        settingsScrollTopY = contentTop
        settingsScrollBottomY = contentBottom

        val sectionCount = 4
        val sectionGapCount = 3
        val totalRows = 11

        var headerH = (usableH * 0.024f).coerceIn(16f, 22f)
        var headerGap = (usableH * 0.007f).coerceIn(4f, 8f)
        var sectionGap = (usableH * 0.020f).coerceIn(8f, 22f)

        var chromeH = sectionCount * (headerH + headerGap) + sectionGapCount * sectionGap
        var rawRowH = (usableH - chromeH) / totalRows

        if (rawRowH < minTouchTarget) {
            headerH = 16f
            headerGap = 3f
            sectionGap = 6f
            chromeH = sectionCount * (headerH + headerGap) + sectionGapCount * sectionGap
            rawRowH = ((usableH - chromeH) / totalRows).coerceAtLeast(minTouchTarget)
        }

        val rowH = rawRowH.coerceAtMost(92f)
        val totalContentH = chromeH + rowH * totalRows
        settingsMaxScroll = (totalContentH - usableH).coerceAtLeast(0f)
        val surplus = (usableH - totalContentH).coerceAtLeast(0f)
        if (surplus > 0f) {
            sectionGap += surplus / (sectionGapCount + 1)
        }

        var cursorY = contentTop

        // 1. Audio & Feedback (3 rows)
        settingsAudioHeaderY = cursorY - headerH * 0.5f
        cursorY -= (headerH + headerGap)
        settingsAudioCard = HitRect(containerX, cursorY - rowH * 3f, containerW, rowH * 3f)
        settingsSoundRow = HitRect(containerX, cursorY - rowH, containerW, rowH)
        settingsMusicRow = HitRect(containerX, cursorY - rowH * 2f, containerW, rowH)
        settingsHapticsRow = HitRect(containerX, cursorY - rowH * 3f, containerW, rowH)
        cursorY -= (rowH * 3f + sectionGap)

        // 2. Appearance (3 rows: Snake Style, Apple Style, Animations)
        settingsAppearanceHeaderY = cursorY - headerH * 0.5f
        cursorY -= (headerH + headerGap)
        settingsAppearanceCard = HitRect(containerX, cursorY - rowH * 3f, containerW, rowH * 3f)
        settingsSnakeStyleRow = HitRect(containerX, cursorY - rowH, containerW, rowH)
        settingsFoodStyleRow = HitRect(containerX, cursorY - rowH * 2f, containerW, rowH)
        settingsAnimationsRow = HitRect(containerX, cursorY - rowH * 3f, containerW, rowH)
        settingsSnakeStylePill = trailingControlRect(settingsSnakeStyleRow, STYLE_PILL_W, STYLE_PILL_H)
        settingsFoodStylePill = trailingControlRect(settingsFoodStyleRow, STYLE_PILL_W, STYLE_PILL_H)
        cursorY -= (rowH * 3f + sectionGap)

        // 3. Gameplay (3 rows: Difficulty, Arena Walls, Control Mode)
        settingsGameplayHeaderY = cursorY - headerH * 0.5f
        cursorY -= (headerH + headerGap)
        settingsGameplayCard = HitRect(containerX, cursorY - rowH * 3f, containerW, rowH * 3f)
        settingsDifficultyRow = HitRect(containerX, cursorY - rowH, containerW, rowH)
        settingsWallModeRow = HitRect(containerX, cursorY - rowH * 2f, containerW, rowH)
        settingsControlModeRow = HitRect(containerX, cursorY - rowH * 3f, containerW, rowH)
        settingsDifficultyPill = trailingControlRect(settingsDifficultyRow, DIFFICULTY_PILL_W, DIFFICULTY_PILL_H)
        settingsWallToggle = trailingControlRect(settingsWallModeRow, SEGMENTED_TOGGLE_W, SEGMENTED_TOGGLE_H)
        settingsControlToggle = trailingControlRect(settingsControlModeRow, SEGMENTED_TOGGLE_W, SEGMENTED_TOGGLE_H)
        cursorY -= (rowH * 3f + sectionGap)

        // 4. Support (2 rows: Rate Us + About Simple Snake)
        settingsSupportHeaderY = cursorY - headerH * 0.5f
        cursorY -= (headerH + headerGap)
        settingsSupportCard = HitRect(containerX, cursorY - rowH * 2f, containerW, rowH * 2f)
        settingsRateRow = HitRect(containerX, cursorY - rowH, containerW, rowH)
        settingsAboutRow = HitRect(containerX, cursorY - rowH * 2f, containerW, rowH)
    }

    private fun recomputeAbout() {
        val usableW = (worldW - safeLeft - safeRight).coerceAtLeast(320f)
        val containerW = (usableW - 32f).coerceAtMost(SETTINGS_MAX_W)
        val containerX = safeLeft + (usableW - containerW) * 0.5f
        aboutContainerX = containerX
        aboutContainerW = containerW

        val topY = topBarRect.y
        val cx = safeLeft + usableW * 0.5f
        aboutCenterX = cx
        aboutEmblemCenterY = topY - 54f
        aboutTitleY = topY - 114f
        aboutVersionPill = HitRect(
            cx - ABOUT_VERSION_PILL_W * 0.5f,
            topY - 180f,
            ABOUT_VERSION_PILL_W,
            ABOUT_VERSION_PILL_H,
        )
        aboutTaglineY = topY - 208f
        val trustW = ABOUT_TRUST_PILL_W.coerceAtMost(containerW)
        aboutTrustPill = HitRect(
            cx - trustW * 0.5f,
            topY - 268f,
            trustW,
            ABOUT_TRUST_PILL_H,
        )

        val cardTop = topY - 292f
        val cardH = 152f
        aboutInfoCard = HitRect(containerX, cardTop - cardH, containerW, cardH)
        aboutInfoRow1 = HitRect(aboutInfoCard.x, aboutInfoCard.y + aboutInfoCard.h * 0.5f, aboutInfoCard.w, aboutInfoCard.h * 0.5f)
        aboutInfoRow2 = HitRect(aboutInfoCard.x, aboutInfoCard.y, aboutInfoCard.w, aboutInfoCard.h * 0.5f)

        val backW = containerW.coerceAtMost(220f)
        val backH = maxOf(54f, minTouchTarget)
        val backX = cx - backW * 0.5f
        val backY = (aboutInfoCard.y - 24f - backH).coerceAtLeast(safeBottom + 138f)
        aboutBottomBackRect = HitRect(backX, backY, backW, backH)

        aboutStudioY = safeBottom + 48f
        aboutCopyrightY = safeBottom + 20f
        val logoBottomY = safeBottom + 66f
        val availableLogoH = (aboutBottomBackRect.y - 16f - logoBottomY).coerceIn(48f, 76f)
        val logoW = availableLogoH * HAPPY_PUPPY_LOGO_ASPECT
        aboutColophonLogoRect = HitRect(
            x = cx - logoW * 0.5f,
            y = logoBottomY,
            w = logoW,
            h = availableLogoH,
        )
    }

    private fun trailingControlRect(row: HitRect, w: Float, h: Float): HitRect =
        HitRect(row.x + row.w - 16f - w, row.y + (row.h - h) * 0.5f, w, h)

    companion object {
        const val STYLE_PILL_W = 120f
        const val STYLE_PILL_H = 36f
        const val DIFFICULTY_PILL_W = 120f
        const val DIFFICULTY_PILL_H = 36f
        const val SEGMENTED_TOGGLE_W = 170f
        const val SEGMENTED_TOGGLE_H = 38f
        const val HUD_WALL_BADGE_X = 96f
        const val HUD_WALL_BADGE_W = 78f
        const val HUD_WALL_BADGE_H = 26f
        const val HUD_TOP_ROW_OFFSET_Y = 52f
        const val HUD_BOTTOM_ROW_OFFSET_Y = 22f
        const val HUD_SCORE_VALUE_X = 78f
        const val ABOUT_VERSION_PILL_W = 180f
        const val ABOUT_VERSION_PILL_H = 34f
        const val ABOUT_TRUST_PILL_W = 420f
        const val ABOUT_TRUST_PILL_H = 38f
        const val GAME_OVER_BADGE_W = 156f
        const val GAME_OVER_BADGE_H = 30f
        const val HUD_HEIGHT = 72f
        const val TOP_BAR_HEIGHT = 60f
        const val MODAL_MAX_W = 420f
        const val SETTINGS_MAX_W = 640f
        const val MIN_TOUCH_TARGET = 48f
        const val HAPPY_PUPPY_LOGO_ASPECT = 1.5f
        const val SETTINGS_ICON_CENTER_OFFSET_X = 28f
        const val SETTINGS_ICON_TEXT_OFFSET_X = 50f

        /**
         * Converts the physical 48dp touch-target floor into virtual world units for the active
         * display. Uses physical back-buffer width + density so both Android (`HdpiMode.Pixels`)
         * and iOS (`HdpiMode.Logical`) resolve to true physical 48dp targets.
         */
        fun minTouchWorldForDisplay(
            worldW: Float,
            backBufferWidthPx: Int,
            density: Float,
        ): Float {
            if (backBufferWidthPx <= 0 || !density.isFinite() || density <= 0f) {
                return MIN_TOUCH_TARGET
            }
            val clampedDensity = density.coerceIn(0.75f, 4.5f)
            val screenWidthDp = backBufferWidthPx.toFloat() / clampedDensity
            val worldUnitsPerDp = worldW / screenWidthDp
            return (MIN_TOUCH_TARGET * worldUnitsPerDp).coerceAtLeast(MIN_TOUCH_TARGET)
        }
    }
}

internal fun routeTouchDown(
    layout: UiLayoutState,
    worldX: Float,
    worldY: Float,
    route: ScreenRoute,
    phase: GamePhase,
    settingsScrollY: Float = 0f,
): UiAction? {
    return when (route) {
        ScreenRoute.TITLE -> when {
            layout.titlePlayRect.contains(worldX, worldY) -> UiAction.StartGame
            layout.titleDifficultyRect.contains(worldX, worldY) -> {
                val rel = (worldX - layout.titleDifficultyRect.x) / layout.titleDifficultyRect.w.coerceAtLeast(1f)
                val target = when {
                    rel < 1f / 3f -> Difficulty.EASY
                    rel < 2f / 3f -> Difficulty.NORMAL
                    else -> Difficulty.HARD
                }
                UiAction.SelectDifficulty(target)
            }
            layout.titleSnakeStyleRect.contains(worldX, worldY) -> UiAction.CycleSnakeStyle
            layout.titleFoodStyleRect.contains(worldX, worldY) -> UiAction.CycleFoodStyle
            layout.titleSettingsRect.contains(worldX, worldY) -> UiAction.OpenSettings
            layout.titleAboutRect.contains(worldX, worldY) -> UiAction.OpenAbout
            else -> null
        }
        ScreenRoute.SETTINGS -> when {
            layout.subscreenBackRect.contains(worldX, worldY) ||
                layout.settingsBottomBackRect.contains(worldX, worldY) -> UiAction.CloseSettings
            layout.settingsMaxScroll > 0f &&
                (worldY < layout.settingsScrollBottomY || worldY > layout.settingsScrollTopY) -> null
            else -> {
                val y = worldY - settingsScrollY
                when {
                    layout.settingsSoundRow.contains(worldX, y) -> UiAction.ToggleSound
                    layout.settingsMusicRow.contains(worldX, y) -> UiAction.ToggleMusic
                    layout.settingsHapticsRow.contains(worldX, y) -> UiAction.ToggleHaptics
                    layout.settingsSnakeStyleRow.contains(worldX, y) -> UiAction.CycleSnakeStyle
                    layout.settingsFoodStyleRow.contains(worldX, y) -> UiAction.CycleFoodStyle
                    layout.settingsAnimationsRow.contains(worldX, y) -> UiAction.ToggleAnimations
                    layout.settingsDifficultyRow.contains(worldX, y) -> UiAction.CycleDifficulty
                    layout.settingsWallModeRow.contains(worldX, y) -> UiAction.ToggleWallMode
                    layout.settingsControlModeRow.contains(worldX, y) -> UiAction.ToggleControlMode
                    layout.settingsRateRow.contains(worldX, y) -> UiAction.RateApp
                    layout.settingsAboutRow.contains(worldX, y) -> UiAction.OpenAbout
                    else -> null
                }
            }
        }
        ScreenRoute.ABOUT -> when {
            layout.subscreenBackRect.contains(worldX, worldY) ||
                layout.aboutBottomBackRect.contains(worldX, worldY) -> UiAction.CloseAbout
            else -> null
        }
        ScreenRoute.PLAYING -> when (phase) {
            GamePhase.PLAYING -> if (layout.hudPauseRect.contains(worldX, worldY)) UiAction.ResumeGame else null
            GamePhase.PAUSED -> when {
                layout.pauseResumeRect.contains(worldX, worldY) -> UiAction.ResumeGame
                layout.pauseRestartRect.contains(worldX, worldY) -> UiAction.RestartGame
                layout.pauseSettingsRect.contains(worldX, worldY) -> UiAction.OpenSettings
                layout.pauseMainMenuRect.contains(worldX, worldY) -> UiAction.BackToTitle
                else -> null
            }
            GamePhase.GAME_OVER -> when {
                layout.gameOverPlayAgainRect.contains(worldX, worldY) -> UiAction.RestartGame
                layout.gameOverMainMenuRect.contains(worldX, worldY) -> UiAction.BackToTitle
                else -> null
            }
            GamePhase.READY -> UiAction.StartGame
        }
    }
}
