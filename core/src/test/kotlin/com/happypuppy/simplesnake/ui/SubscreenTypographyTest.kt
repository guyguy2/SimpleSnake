package com.happypuppy.simplesnake.ui

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.simplesnake.core.Difficulty
import com.happypuppy.simplesnake.core.FoodStyle
import com.happypuppy.simplesnake.core.SnakeStyle
import com.happypuppy.simplesnake.core.WallMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

/**
 * Guards the enlarged Settings, About, Title, Pause, Game Over, Splash, and HUD typography:
 * every scale stays downsampled (crisp, effective totalScale <= 1.00), meets the target sizing
 * improvements over legacy scales, optically centers against real `arcade_ui.fnt` + `arcade_ui.png`,
 * preserves >= 48u touch targets, and fits without overlap or clipping across portrait viewports.
 */
class SubscreenTypographyTest {

    private val screenConfigs = listOf(
        // 16:9 bare and with system bars, Pixel 10 tall 20:9, tablet/foldable ExtendViewport, large world
        listOf(540f, 960f, 0f, 0f),
        listOf(540f, 960f, 36f, 24f),
        listOf(540f, 1180f, 48f, 36f),
        listOf(540f, 1212f, 54f, 38f),
        listOf(720f, 960f, 36f, 24f),
        listOf(800f, 1280f, 36f, 24f),
    )

    private val advances: Map<Char, Int> by lazy { loadFontAdvances() }

    private fun assetFile(relPath: String): File {
        val candidates = listOf(
            File("../app/src/main/assets/$relPath"),
            File("app/src/main/assets/$relPath"),
            File("src/main/assets/$relPath"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("$relPath not found from ${File(".").absolutePath}")
    }

    private fun loadFontAdvances(): Map<Char, Int> {
        val fnt = assetFile("fonts/arcade_ui.fnt")
        val map = HashMap<Char, Int>()
        fnt.readLines().filter { it.startsWith("char ") }.forEach { line ->
            val fields = line.split(Regex("\\s+")).mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val id = fields["id"]?.toIntOrNull() ?: return@forEach
            val adv = fields["xadvance"]?.toIntOrNull() ?: return@forEach
            map[id.toChar()] = adv
        }
        return map
    }

    /**
     * Rendered GlyphLayout width in world units: sum of advances plus first/last glyph
     * overhang (every visible arcade_ui.fnt glyph has xoffset=-2 and width=xadvance+4).
     */
    private fun textWidth(text: String, scale: Float): Float {
        val atlasPx = text.sumOf { ch ->
            advances[ch] ?: error("Glyph '$ch' missing from arcade_ui.fnt")
        } + 4
        return atlasPx * UiTypography.ARCADE_FONT_SCALE_FACTOR * scale
    }

    private fun capHeight(scale: Float): Float =
        UiTypography.ARCADE_FONT_CAP_HEIGHT * UiTypography.ARCADE_FONT_SCALE_FACTOR * scale

    private fun inkTop(centerY: Float, scale: Float): Float = centerY + capHeight(scale) * 0.5f

    private fun inkBottom(centerY: Float, scale: Float): Float =
        centerY - capHeight(scale) * 0.5f - UiTypography.ARCADE_FONT_DESCENT * UiTypography.ARCADE_FONT_SCALE_FACTOR * scale

    private fun emHeight(scale: Float): Float =
        UiTypography.ARCADE_FONT_EM_SIZE * UiTypography.ARCADE_FONT_SCALE_FACTOR * scale

    private fun HitRect.top(): Float = y + h

    @Test
    fun typographyTokensAreEnlargedOverLegacyAndStayDownsampled() {
        assertEquals(0.42f, UiTypography.ARCADE_FONT_SCALE_FACTOR, 0.0001f)

        // All upgraded tokens vs legacy pre-#262 scales (must be >= 10% larger)
        val enlargedTokens = listOf(
            "SUBSCREEN_TITLE" to (UiTypography.SUBSCREEN_TITLE to 1.40f),
            "SUBSCREEN_BACK_BUTTON" to (UiTypography.SUBSCREEN_BACK_BUTTON to 1.05f),
            "SETTINGS_SECTION_HEADER" to (UiTypography.SETTINGS_SECTION_HEADER to 0.85f),
            "SETTINGS_ROW_TITLE" to (UiTypography.SETTINGS_ROW_TITLE to 1.04f),
            "SETTINGS_ROW_SUBTITLE" to (UiTypography.SETTINGS_ROW_SUBTITLE to 0.82f),
            "SETTINGS_STYLE_PILL" to (UiTypography.SETTINGS_STYLE_PILL to 0.88f),
            "SETTINGS_DIFFICULTY_PILL" to (UiTypography.SETTINGS_DIFFICULTY_PILL to 0.90f),
            "SETTINGS_SEGMENTED_TOGGLE" to (UiTypography.SETTINGS_SEGMENTED_TOGGLE to 0.80f),
            "ABOUT_APP_NAME" to (UiTypography.ABOUT_APP_NAME to 1.75f),
            "ABOUT_VERSION" to (UiTypography.ABOUT_VERSION to 0.95f),
            "ABOUT_TAGLINE" to (UiTypography.ABOUT_TAGLINE to 0.98f),
            "ABOUT_TRUST" to (UiTypography.ABOUT_TRUST to 0.90f),
            "ABOUT_STUDIO" to (UiTypography.ABOUT_STUDIO to 1.05f),
            "ABOUT_COPYRIGHT" to (UiTypography.ABOUT_COPYRIGHT to 0.88f),
            "TITLE_TAGLINE" to (UiTypography.TITLE_TAGLINE to 0.98f),
            "TITLE_SUMMARY_LABEL" to (UiTypography.TITLE_SUMMARY_LABEL to 0.85f),
            "TITLE_DIFFICULTY_PILL" to (UiTypography.TITLE_DIFFICULTY_PILL to 0.95f),
            "TITLE_STYLE_PILL" to (UiTypography.TITLE_STYLE_PILL to 0.84f),
            "TITLE_SECONDARY_BUTTON" to (UiTypography.TITLE_SECONDARY_BUTTON to 1.05f),
            "SPLASH_PRESENTS" to (UiTypography.SPLASH_PRESENTS to 0.86f),
            "SPLASH_TAGLINE" to (UiTypography.SPLASH_TAGLINE to 0.90f),
            "SPLASH_SKIP_HINT" to (UiTypography.SPLASH_SKIP_HINT to 0.82f),
            "MODAL_SUBTITLE" to (UiTypography.MODAL_SUBTITLE to 0.90f),
            "MODAL_PRIMARY_CTA" to (UiTypography.MODAL_PRIMARY_CTA to 1.20f),
            "MODAL_SECONDARY_BUTTON" to (UiTypography.MODAL_SECONDARY_BUTTON to 1.08f),
            "GAME_OVER_BADGE" to (UiTypography.GAME_OVER_BADGE to 0.98f),
            "GAME_OVER_STATUS" to (UiTypography.GAME_OVER_STATUS to 0.92f),
            "GAME_OVER_STAT_LABEL" to (UiTypography.GAME_OVER_STAT_LABEL to 0.92f),
            "GAME_OVER_STAT_VALUE_LENGTH" to (UiTypography.GAME_OVER_STAT_VALUE_LENGTH to 0.96f),
            "HUD_LABEL" to (UiTypography.HUD_LABEL to 0.80f),
            "HUD_WALL_BADGE" to (UiTypography.HUD_WALL_BADGE to 0.76f),
            "HUD_BONUS_LABEL" to (UiTypography.HUD_BONUS_LABEL to 0.82f),
        )
        for ((name, pair) in enlargedTokens) {
            val (scale, legacy) = pair
            assertTrue("$name $scale must be >= 10% larger than legacy $legacy", scale >= legacy * 1.10f)
        }

        // Every single token across all screens must keep effective totalScale <= 1.00
        val allTokens = listOf(
            "SUBSCREEN_TITLE" to UiTypography.SUBSCREEN_TITLE,
            "SUBSCREEN_BACK_BUTTON" to UiTypography.SUBSCREEN_BACK_BUTTON,
            "SETTINGS_SECTION_HEADER" to UiTypography.SETTINGS_SECTION_HEADER,
            "SETTINGS_ROW_TITLE" to UiTypography.SETTINGS_ROW_TITLE,
            "SETTINGS_ROW_SUBTITLE" to UiTypography.SETTINGS_ROW_SUBTITLE,
            "SETTINGS_STYLE_PILL" to UiTypography.SETTINGS_STYLE_PILL,
            "SETTINGS_DIFFICULTY_PILL" to UiTypography.SETTINGS_DIFFICULTY_PILL,
            "SETTINGS_SEGMENTED_TOGGLE" to UiTypography.SETTINGS_SEGMENTED_TOGGLE,
            "ABOUT_APP_NAME" to UiTypography.ABOUT_APP_NAME,
            "ABOUT_VERSION" to UiTypography.ABOUT_VERSION,
            "ABOUT_TAGLINE" to UiTypography.ABOUT_TAGLINE,
            "ABOUT_TRUST" to UiTypography.ABOUT_TRUST,
            "ABOUT_STUDIO" to UiTypography.ABOUT_STUDIO,
            "ABOUT_COPYRIGHT" to UiTypography.ABOUT_COPYRIGHT,
            "TITLE_GAME_NAME" to UiTypography.TITLE_GAME_NAME,
            "TITLE_TAGLINE" to UiTypography.TITLE_TAGLINE,
            "TITLE_SUMMARY_LABEL" to UiTypography.TITLE_SUMMARY_LABEL,
            "TITLE_SUMMARY_VALUE" to UiTypography.TITLE_SUMMARY_VALUE,
            "TITLE_DIFFICULTY_PILL" to UiTypography.TITLE_DIFFICULTY_PILL,
            "TITLE_STYLE_PILL" to UiTypography.TITLE_STYLE_PILL,
            "TITLE_PRIMARY_CTA" to UiTypography.TITLE_PRIMARY_CTA,
            "TITLE_SECONDARY_BUTTON" to UiTypography.TITLE_SECONDARY_BUTTON,
            "SPLASH_STUDIO_TITLE" to UiTypography.SPLASH_STUDIO_TITLE,
            "SPLASH_PRESENTS" to UiTypography.SPLASH_PRESENTS,
            "SPLASH_GAME_NAME" to UiTypography.SPLASH_GAME_NAME,
            "SPLASH_TAGLINE" to UiTypography.SPLASH_TAGLINE,
            "SPLASH_SKIP_HINT" to UiTypography.SPLASH_SKIP_HINT,
            "MODAL_TITLE" to UiTypography.MODAL_TITLE,
            "MODAL_SUBTITLE" to UiTypography.MODAL_SUBTITLE,
            "MODAL_PRIMARY_CTA" to UiTypography.MODAL_PRIMARY_CTA,
            "MODAL_SECONDARY_BUTTON" to UiTypography.MODAL_SECONDARY_BUTTON,
            "GAME_OVER_BADGE" to UiTypography.GAME_OVER_BADGE,
            "GAME_OVER_STATUS" to UiTypography.GAME_OVER_STATUS,
            "GAME_OVER_STAT_LABEL" to UiTypography.GAME_OVER_STAT_LABEL,
            "GAME_OVER_STAT_VALUE_PRIMARY" to UiTypography.GAME_OVER_STAT_VALUE_PRIMARY,
            "GAME_OVER_STAT_VALUE_SECONDARY" to UiTypography.GAME_OVER_STAT_VALUE_SECONDARY,
            "GAME_OVER_STAT_VALUE_LENGTH" to UiTypography.GAME_OVER_STAT_VALUE_LENGTH,
            "HUD_LABEL" to UiTypography.HUD_LABEL,
            "HUD_SCORE_VALUE" to UiTypography.HUD_SCORE_VALUE,
            "HUD_LENGTH_VALUE" to UiTypography.HUD_LENGTH_VALUE,
            "HUD_WALL_BADGE" to UiTypography.HUD_WALL_BADGE,
            "HUD_BONUS_LABEL" to UiTypography.HUD_BONUS_LABEL,
            "HUD_BONUS_POINTS" to UiTypography.HUD_BONUS_POINTS,
            "HUD_BEST_VALUE" to UiTypography.HUD_BEST_VALUE,
            "HUD_SPEED_VALUE" to UiTypography.HUD_SPEED_VALUE,
        )
        for ((name, scale) in allTokens) {
            val total = scale * UiTypography.ARCADE_FONT_SCALE_FACTOR
            assertTrue("$name effective totalScale ($total) must be <= 1.00", total <= 1.00f)
        }
        assertTrue(emHeight(UiTypography.SETTINGS_ROW_SUBTITLE) >= 15f)
    }

    @Test
    fun settingsTextFitsRowsHeadersAndWidenedControlsAcrossViewports() {
        for (cfg in screenConfigs) {
            val (worldW, worldH, safeTop, safeBottom) = cfg
            val tag = "${worldW}x$worldH"
            val l = UiLayoutState().apply { recompute(worldW, worldH, safeTop, safeBottom) }

            assertTrue("$tag title fits top bar", capHeight(UiTypography.SUBSCREEN_TITLE) <= l.topBarRect.h - 8f)
            assertEquals(120f, l.settingsSnakeStylePill.w, 0.01f)
            assertEquals(120f, l.settingsFoodStylePill.w, 0.01f)
            assertEquals(120f, l.settingsDifficultyPill.w, 0.01f)
            assertEquals(170f, l.settingsWallToggle.w, 0.01f)
            assertEquals(170f, l.settingsControlToggle.w, 0.01f)

            fun switchLeft(row: HitRect) = row.x + row.w - 16f - 50f
            val rows = listOf(
                Triple(l.settingsSoundRow, "Sound Effects" to "Arcade SFX", switchLeft(l.settingsSoundRow)),
                Triple(l.settingsMusicRow, "Arcade Music" to "Looping synthwave soundtrack", switchLeft(l.settingsMusicRow)),
                Triple(l.settingsHapticsRow, "Haptic Feedback" to "Tactile eat & crash", switchLeft(l.settingsHapticsRow)),
                Triple(l.settingsAnimationsRow, "Animations" to "Simple & calm (minimal)", switchLeft(l.settingsAnimationsRow)),
                Triple(l.settingsDifficultyRow, "Difficulty" to "Base speed & score", l.settingsDifficultyPill.x),
                Triple(l.settingsWallModeRow, "Arena Walls" to "Wrap-around edges", l.settingsWallToggle.x),
                Triple(l.settingsControlModeRow, "Control Mode" to "Bottom touch pad", l.settingsControlToggle.x),
                Triple(l.settingsRateRow, "Rate Us" to "Rate Simple Snake on the App Store", l.settingsRateRow.x + l.settingsRateRow.w - 53f),
                Triple(l.settingsAboutRow, "About Simple Snake" to "Version 10.10.10 (1000)", l.settingsAboutRow.x + l.settingsAboutRow.w - 26f),
            ) + SnakeStyle.entries.map { style ->
                Triple(l.settingsSnakeStyleRow, "Snake Style" to style.subtitle, l.settingsSnakeStylePill.x - 37f)
            } + FoodStyle.entries.map { style ->
                Triple(l.settingsFoodStyleRow, "Apple Style" to style.subtitle, l.settingsFoodStylePill.x - 37f)
            }

            for ((row, texts, trailingLeft) in rows) {
                assertTrue("$tag row height >= 48u (${row.h})", row.h >= UiLayoutState.MIN_TOUCH_TARGET)
                val (title, subtitle) = texts
                val isAudioIconRow = row === l.settingsSoundRow || row === l.settingsMusicRow || row === l.settingsHapticsRow
                val textLeft = row.x + if (isAudioIconRow) UiLayoutState.SETTINGS_ICON_TEXT_OFFSET_X else 16f
                val titleRight = textLeft + textWidth(title, UiTypography.SETTINGS_ROW_TITLE)
                val subtitleRight = textLeft + textWidth(subtitle, UiTypography.SETTINGS_ROW_SUBTITLE)
                assertTrue("$tag '$title' ($titleRight) clears trailing control ($trailingLeft)", titleRight <= trailingLeft - 8f)
                assertTrue("$tag '$subtitle' ($subtitleRight) clears trailing control ($trailingLeft)", subtitleRight <= trailingLeft - 8f)

                val centerY = row.y + row.h * 0.5f
                val offset = UiTypography.settingRowLineOffset(row.h)
                val titleTop = inkTop(centerY + offset, UiTypography.SETTINGS_ROW_TITLE)
                val titleBottom = inkBottom(centerY + offset, UiTypography.SETTINGS_ROW_TITLE)
                val subtitleTop = inkTop(centerY - offset, UiTypography.SETTINGS_ROW_SUBTITLE)
                val subtitleBottom = inkBottom(centerY - offset, UiTypography.SETTINGS_ROW_SUBTITLE)
                assertTrue("$tag '$title' ink stays inside row top", titleTop <= row.top() - 2f)
                assertTrue("$tag '$subtitle' ink stays inside row bottom", subtitleBottom >= row.y + 2f)
                assertTrue("$tag '$title' and '$subtitle' inks do not overlap", titleBottom >= subtitleTop + 2f)
            }

            // Style pills
            for ((pill, row, labels) in listOf(
                Triple(l.settingsSnakeStylePill, l.settingsSnakeStyleRow, SnakeStyle.entries.map { it.displayName.uppercase() }),
                Triple(l.settingsFoodStylePill, l.settingsFoodStyleRow, FoodStyle.entries.map { it.displayName.uppercase() }),
            )) {
                assertTrue("$tag style pill fits inside row", pill.y >= row.y + 2f && pill.top() <= row.top() - 2f)
                for (label in labels) {
                    val w = textWidth(label, UiTypography.SETTINGS_STYLE_PILL)
                    assertTrue("$tag '$label' ($w) fits style pill (${pill.w})", w <= pill.w - 16f)
                }
                assertTrue("$tag style label fits pill height", capHeight(UiTypography.SETTINGS_STYLE_PILL) <= pill.h - 10f)
            }

            // Difficulty pill
            val diffPill = l.settingsDifficultyPill
            assertTrue("$tag diff pill fits inside row", diffPill.y >= l.settingsDifficultyRow.y + 2f && diffPill.top() <= l.settingsDifficultyRow.top() - 2f)
            for (d in Difficulty.entries) {
                val label = d.displayName.uppercase()
                val w = textWidth(label, UiTypography.SETTINGS_DIFFICULTY_PILL)
                assertTrue("$tag '$label' ($w) fits difficulty pill (${diffPill.w})", w <= diffPill.w - 16f)
            }
            assertTrue("$tag difficulty label fits pill height", capHeight(UiTypography.SETTINGS_DIFFICULTY_PILL) <= diffPill.h - 10f)

            // Segmented toggles (Wall mode + Control mode)
            for ((toggle, row, labels) in listOf(
                Triple(l.settingsWallToggle, l.settingsWallModeRow, listOf("SOLID", "WRAP")),
                Triple(l.settingsControlToggle, l.settingsControlModeRow, listOf("SWIPE", "D-PAD")),
            )) {
                assertTrue("$tag toggle fits inside row", toggle.y >= row.y + 2f && toggle.top() <= row.top() - 2f)
                val half = (toggle.w - 6f) * 0.5f
                for (label in labels) {
                    val w = textWidth(label, UiTypography.SETTINGS_SEGMENTED_TOGGLE)
                    assertTrue("$tag '$label' ($w) fits toggle half ($half)", w <= half - 8f)
                }
                assertTrue("$tag toggle label fits height", capHeight(UiTypography.SETTINGS_SEGMENTED_TOGGLE) <= toggle.h - 10f)
            }

            // Section headers clear both upper boundary and their card
            val headerCap = capHeight(UiTypography.SETTINGS_SECTION_HEADER)
            val sections = listOf(
                Triple("AUDIO & FEEDBACK", l.settingsAudioHeaderY, l.settingsAudioCard) to l.topBarRect.y,
                Triple("APPEARANCE", l.settingsAppearanceHeaderY, l.settingsAppearanceCard) to l.settingsAudioCard.y,
                Triple("GAMEPLAY", l.settingsGameplayHeaderY, l.settingsGameplayCard) to l.settingsAppearanceCard.y,
                Triple("SUPPORT", l.settingsSupportHeaderY, l.settingsSupportCard) to l.settingsGameplayCard.y,
            )
            for ((section, upperBound) in sections) {
                val (label, headerY, card) = section
                assertTrue("$tag header '$label' width fits card", textWidth(label, UiTypography.SETTINGS_SECTION_HEADER) <= card.w - 8f)
                assertTrue("$tag header '$label' clears its card", headerY - headerCap * 0.5f >= card.top() + 2f)
                assertTrue("$tag header '$label' clears block above", headerY + headerCap * 0.5f <= upperBound - 2f)
            }

            // Bottom BACK button
            val back = l.settingsBottomBackRect
            assertTrue("$tag BACK clears support card", l.settingsSupportCard.y >= back.top() + 6f)
            assertTrue("$tag BACK touch height >= 48u", back.h >= UiLayoutState.MIN_TOUCH_TARGET)
            assertTrue("$tag BACK fits", textWidth("BACK", UiTypography.SUBSCREEN_BACK_BUTTON) <= back.w - 24f)
            assertTrue("$tag BACK fits height", capHeight(UiTypography.SUBSCREEN_BACK_BUTTON) <= back.h - 16f)
        }
    }

    @Test
    fun aboutTextStackIsOrderedNonOverlappingAndFitsAcrossViewports() {
        for (cfg in screenConfigs) {
            val (worldW, worldH, safeTop, safeBottom) = cfg
            val tag = "${worldW}x$worldH"
            val l = UiLayoutState().apply { recompute(worldW, worldH, safeTop, safeBottom) }

            val ver = l.aboutVersionPill
            val trust = l.aboutTrustPill
            val card = l.aboutInfoCard
            val back = l.aboutBottomBackRect
            val logo = l.aboutColophonLogoRect

            assertEquals(420f, trust.w, 0.01f)

            val stack = listOf(
                Triple("topBar", l.topBarRect.y, l.topBarRect.y),
                Triple("emblem", l.aboutEmblemCenterY + 32f, l.aboutEmblemCenterY - 32f),
                Triple("app name", inkTop(l.aboutTitleY, UiTypography.ABOUT_APP_NAME), inkBottom(l.aboutTitleY, UiTypography.ABOUT_APP_NAME)),
                Triple("version pill", ver.top(), ver.y),
                Triple("tagline", inkTop(l.aboutTaglineY, UiTypography.ABOUT_TAGLINE), inkBottom(l.aboutTaglineY, UiTypography.ABOUT_TAGLINE)),
                Triple("trust pill", trust.top(), trust.y),
                Triple("info card", card.top(), card.y),
                Triple("back button", back.top(), back.y),
                Triple("logo", logo.top(), logo.y),
                Triple("studio", inkTop(l.aboutStudioY, UiTypography.ABOUT_STUDIO), inkBottom(l.aboutStudioY, UiTypography.ABOUT_STUDIO)),
                Triple("copyright", inkTop(l.aboutCopyrightY, UiTypography.ABOUT_COPYRIGHT), inkBottom(l.aboutCopyrightY, UiTypography.ABOUT_COPYRIGHT)),
                Triple("safeBottom", safeBottom, safeBottom),
            )
            for (i in 0 until stack.size - 1) {
                val (upper, _, upperBottom) = stack[i]
                val (lower, lowerTop, _) = stack[i + 1]
                assertTrue(
                    "$tag $upper bottom ($upperBottom) must clear $lower top ($lowerTop)",
                    upperBottom >= lowerTop - 0.01f,
                )
            }

            val maxLineW = worldW - 32f
            assertTrue("$tag app name fits", textWidth("Simple Snake", UiTypography.ABOUT_APP_NAME) <= maxLineW)
            assertTrue("$tag version text fits pill", textWidth("v10.10.10 (1000)", UiTypography.ABOUT_VERSION) <= ver.w - 16f)
            assertTrue("$tag version text fits pill height", capHeight(UiTypography.ABOUT_VERSION) <= ver.h - 10f)
            assertTrue("$tag tagline fits", textWidth("Classic arcade snake in dark-neon style.", UiTypography.ABOUT_TAGLINE) <= maxLineW)
            assertTrue(
                "$tag trust text fits 420u pill without shrinking",
                textWidth("Offline - Ad-free - No data collected", UiTypography.ABOUT_TRUST) <= trust.w - 44f,
            )
            assertTrue("$tag trust text fits pill height", capHeight(UiTypography.ABOUT_TRUST) <= trust.h - 10f)
            assertTrue("$tag trust pill inside screen", trust.x >= 16f - 0.01f && trust.x + trust.w <= worldW - 16f + 0.01f)

            val rowH = card.h * 0.5f
            val offset = UiTypography.settingRowLineOffset(rowH)
            assertTrue("$tag info row title stays inside top", inkTop(offset, UiTypography.SETTINGS_ROW_TITLE) <= rowH * 0.5f - 2f)
            assertTrue("$tag info row subtitle stays inside bottom", inkBottom(-offset, UiTypography.SETTINGS_ROW_SUBTITLE) >= -rowH * 0.5f + 2f)
            assertTrue("$tag info row lines do not overlap", inkBottom(offset, UiTypography.SETTINGS_ROW_TITLE) >= inkTop(-offset, UiTypography.SETTINGS_ROW_SUBTITLE) + 2f)
            for (subtitle in listOf("Swipe anywhere or bottom D-pad in Settings", "60 FPS smooth neon snake - Zero tracking")) {
                val w = textWidth(subtitle, UiTypography.SETTINGS_ROW_SUBTITLE)
                assertTrue("$tag '$subtitle' ($w) fits info card (${card.w})", w <= card.w - 32f)
            }

            assertTrue("$tag BACK fits", textWidth("BACK", UiTypography.SUBSCREEN_BACK_BUTTON) <= back.w - 24f)
            assertTrue("$tag BACK fits height", capHeight(UiTypography.SUBSCREEN_BACK_BUTTON) <= back.h - 16f)
            assertTrue("$tag back button >= 48u", back.w >= UiLayoutState.MIN_TOUCH_TARGET && back.h >= UiLayoutState.MIN_TOUCH_TARGET)
            assertTrue("$tag studio fits", textWidth("Happy Puppy Apps", UiTypography.ABOUT_STUDIO) <= maxLineW)
            assertTrue("$tag copyright fits", textWidth("(c) 2026 Happy Puppy Apps", UiTypography.ABOUT_COPYRIGHT) <= maxLineW)
        }
    }

    @Test
    fun titleModalsAndHudTextFitWithoutOverlapAcrossViewports() {
        for (cfg in screenConfigs) {
            val (worldW, worldH, safeTop, safeBottom) = cfg
            val tag = "${worldW}x$worldH"
            val l = UiLayoutState().apply { recompute(worldW, worldH, safeTop, safeBottom) }

            // Title screen
            val cy = l.titleCenterY
            val titleTop = inkTop(cy + 194f, UiTypography.TITLE_GAME_NAME)
            val titleBottom = inkBottom(cy + 194f, UiTypography.TITLE_GAME_NAME)
            val taglineTop = inkTop(cy + 156f, UiTypography.TITLE_TAGLINE)
            val taglineBottom = inkBottom(cy + 156f, UiTypography.TITLE_TAGLINE)
            assertTrue("$tag title clears emblem", titleTop <= cy + 252f - 32f - 4f)
            assertTrue("$tag title clears tagline", titleBottom >= taglineTop + 4f)
            assertTrue("$tag tagline clears summary card", taglineBottom >= l.titleSummaryCard.top() + 4f)

            val summary = l.titleSummaryCard
            val halfSummaryW = summary.w * 0.5f - 16f
            assertTrue("$tag HIGH SCORE fits summary half", textWidth("HIGH SCORE", UiTypography.TITLE_SUMMARY_LABEL) <= halfSummaryW)
            assertTrue("$tag BEST LENGTH fits summary half", textWidth("BEST LENGTH", UiTypography.TITLE_SUMMARY_LABEL) <= halfSummaryW)
            val labelBottom = inkBottom(summary.y + summary.h - 24f, UiTypography.TITLE_SUMMARY_LABEL)
            val valueTop = inkTop(summary.y + 30f, UiTypography.TITLE_SUMMARY_VALUE)
            assertTrue("$tag summary label clears value", labelBottom >= valueTop + 4f)

            val diffSegW = (l.titleDifficultyRect.w - 16f) / 3f
            for (d in Difficulty.entries) {
                assertTrue(
                    "$tag title difficulty '${d.displayName}' fits segment",
                    textWidth(d.displayName.uppercase(), UiTypography.TITLE_DIFFICULTY_PILL) <= diffSegW - 12f,
                )
            }
            for (s in SnakeStyle.entries) {
                val label = "SNAKE: ${s.displayName.uppercase()}"
                assertTrue(
                    "$tag '$label' fits title snake style pill",
                    textWidth(label, UiTypography.TITLE_STYLE_PILL) <= l.titleSnakeStyleRect.w - 44f - 8f,
                )
            }
            for (f in FoodStyle.entries) {
                val label = "APPLE: ${f.displayName.uppercase()}"
                assertTrue(
                    "$tag '$label' fits title food style pill",
                    textWidth(label, UiTypography.TITLE_STYLE_PILL) <= l.titleFoodStyleRect.w - 44f - 8f,
                )
            }
            assertTrue("$tag PLAY CTA fits", textWidth("PLAY", UiTypography.TITLE_PRIMARY_CTA) <= l.titlePlayRect.w - 24f)
            assertTrue("$tag SETTINGS btn fits", textWidth("SETTINGS", UiTypography.TITLE_SECONDARY_BUTTON) <= l.titleSettingsRect.w - 16f)
            assertTrue("$tag ABOUT btn fits", textWidth("ABOUT", UiTypography.TITLE_SECONDARY_BUTTON) <= l.titleAboutRect.w - 16f)

            // Playing HUD
            val hud = l.hudRect
            val wallBadge = l.hudWallBadgeRect
            val bonusBar = l.hudBonusBarRect
            assertEquals(78f, wallBadge.w, 0.01f)
            assertEquals(26f, wallBadge.h, 0.01f)
            assertTrue("$tag SCORE clears score value", 14f + textWidth("SCORE", UiTypography.HUD_LABEL) <= UiLayoutState.HUD_SCORE_VALUE_X - 6f)
            assertTrue("$tag score value clears right HUD column", UiLayoutState.HUD_SCORE_VALUE_X + textWidth("99999", UiTypography.HUD_SCORE_VALUE) <= bonusBar.x - 8f)
            assertTrue("$tag LEN clears wall badge", 14f + textWidth("LEN 999", UiTypography.HUD_LENGTH_VALUE) <= wallBadge.x - 6f)
            assertTrue("$tag wall badge clears right HUD column", wallBadge.x + wallBadge.w <= bonusBar.x - 8f)
            for (wm in WallMode.entries) {
                val w = textWidth(wm.displayName.uppercase(), UiTypography.HUD_WALL_BADGE)
                assertTrue("$tag HUD wall badge '${wm.displayName}' ($w) fits (${wallBadge.w})", w <= wallBadge.w - 16f)
            }
            assertTrue("$tag HUD wall badge label fits height", capHeight(UiTypography.HUD_WALL_BADGE) <= wallBadge.h - 10f)
            assertTrue(
                "$tag BEST and value fit right HUD column",
                textWidth("BEST", UiTypography.HUD_LABEL) + textWidth("99999", UiTypography.HUD_BEST_VALUE) <= bonusBar.w - 12f,
            )
            assertTrue(
                "$tag SPEED and level fit right HUD column",
                textWidth("SPEED", UiTypography.HUD_LABEL) + textWidth("LVL 10", UiTypography.HUD_SPEED_VALUE) <= bonusBar.w - 12f,
            )
            assertTrue(
                "$tag BONUS and points fit right HUD column",
                textWidth("BONUS", UiTypography.HUD_BONUS_LABEL) + textWidth("+85", UiTypography.HUD_BONUS_POINTS) <= bonusBar.w - 12f,
            )
            val topRowY = hud.y + UiLayoutState.HUD_TOP_ROW_OFFSET_Y
            assertTrue("$tag top HUD row clears wall badge", inkBottom(topRowY, UiTypography.HUD_SCORE_VALUE) >= wallBadge.top() + 3f)

            // Pause modal
            val pauseCard = l.pauseCard
            assertTrue(
                "$tag pause subtitle fits card",
                textWidth("SCORE 9999 - LEN 99 - SOLID", UiTypography.MODAL_SUBTITLE) <= pauseCard.w - 32f,
            )
            assertTrue(
                "$tag pause title clears subtitle",
                inkBottom(pauseCard.y + pauseCard.h - 38f, UiTypography.MODAL_TITLE) >=
                    inkTop(pauseCard.y + pauseCard.h - 68f, UiTypography.MODAL_SUBTITLE) + 4f,
            )
            assertTrue("$tag RESUME fits", textWidth("RESUME", UiTypography.MODAL_PRIMARY_CTA) <= l.pauseResumeRect.w - 24f)
            assertTrue("$tag MAIN MENU fits", textWidth("MAIN MENU", UiTypography.MODAL_SECONDARY_BUTTON) <= l.pauseMainMenuRect.w - 24f)

            // Game Over modal
            val goCard = l.gameOverCard
            val goBadge = l.gameOverBadgeRect
            val goStats = l.gameOverStatsRect
            assertTrue("$tag ARENA CLEARED! fits card", textWidth("ARENA CLEARED!", UiTypography.MODAL_TITLE) <= goCard.w - 32f)
            assertTrue("$tag NEW BEST! fits badge", textWidth("NEW BEST!", UiTypography.GAME_OVER_BADGE) <= goBadge.w - 16f)
            assertTrue("$tag NEW BEST! fits badge height", capHeight(UiTypography.GAME_OVER_BADGE) <= goBadge.h - 10f)
            assertTrue(
                "$tag SNAKE LENGTH row fits stats box",
                textWidth("SNAKE LENGTH", UiTypography.GAME_OVER_STAT_LABEL) +
                    textWidth("999 (BEST 999)", UiTypography.GAME_OVER_STAT_VALUE_LENGTH) <= goStats.w - 44f,
            )
            assertTrue("$tag PLAY AGAIN fits", textWidth("PLAY AGAIN", UiTypography.MODAL_PRIMARY_CTA) <= l.gameOverPlayAgainRect.w - 24f)
        }
    }

    @Test
    fun arcadeFontCapInkIsOpticallyCenteredWithTightFilterPadding() {
        val fntFile = assetFile("fonts/arcade_ui.fnt")
        val pngFile = assetFile("fonts/arcade_ui.png")
        val data = BitmapFont.BitmapFontData(FileHandle(fntFile), false)
        val image = ImageIO.read(pngFile)
        assertNotNull("arcade_ui.png must be readable", image)

        assertEquals(UiTypography.ARCADE_FONT_CAP_HEIGHT, data.capHeight, 0.5f)
        assertEquals(-UiTypography.ARCADE_FONT_DESCENT, data.descent, 0.5f)
        assertTrue("xHeight (${data.xHeight}) must be < capHeight (${data.capHeight})", data.xHeight < data.capHeight)
        assertEquals(1f, data.padTop, 0.01f)
        assertEquals(1f, data.padBottom, 0.01f)
        assertEquals(10f, data.spaceXadvance, 0.01f)

        val centerY = 100f
        val drawY = centerY + data.capHeight * 0.5f
        val yAfterAscent = drawY + data.ascent

        for (ch in ('A'..'Z') + ('0'..'9')) {
            val g = data.getGlyph(ch)
            assertNotNull("Missing glyph '$ch'", g)
            val solidRows = (0 until g.height).filter { ry ->
                (0 until g.width).any { rx ->
                    ((image.getRGB(g.srcX + rx, g.srcY + ry) ushr 24) and 0xFF) >= 128
                }
            }
            assertTrue("Glyph '$ch' must contain visible ink", solidRows.isNotEmpty())
            val quadTop = yAfterAscent + g.yoffset + g.height
            val inkTopY = quadTop - solidRows.first().toFloat()
            val inkBotY = quadTop - (solidRows.last() + 1).toFloat()
            val inkMidY = (inkTopY + inkBotY) * 0.5f

            assertTrue(
                "Cap '$ch' ink mid ($inkMidY) must be within 1.0 atlas px of centerY ($centerY); err=${inkMidY - centerY}",
                abs(inkMidY - centerY) <= 1.0f,
            )
        }

        // Verify 1px transparent vertical padding rows and tabular digits invariant.
        for (id in 33..126) {
            val ch = id.toChar()
            val g = data.getGlyph(ch)
            assertNotNull("Missing glyph '$ch'", g)
            val topAlpha = (0 until g.width).maxOf { rx -> (image.getRGB(g.srcX + rx, g.srcY) ushr 24) and 0xFF }
            val botAlpha = (0 until g.width).maxOf { rx -> (image.getRGB(g.srcX + rx, g.srcY + g.height - 1) ushr 24) and 0xFF }
            assertEquals("Glyph '$ch' top padding row must be transparent", 0, topAlpha)
            assertEquals("Glyph '$ch' bottom padding row must be transparent", 0, botAlpha)
        }
        assertEquals("Digits 0-9 must share uniform xadvance", 1, ('0'..'9').map { data.getGlyph(it).xadvance }.toSet().size)
    }
}
