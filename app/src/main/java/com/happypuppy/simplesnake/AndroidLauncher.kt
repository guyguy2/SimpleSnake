package com.happypuppy.simplesnake

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class AndroidLauncher : AndroidApplication() {
    @Volatile
    private var cachedTopInsetPx: Float = 0f

    @Volatile
    private var cachedBottomInsetPx: Float = 0f

    @Volatile
    private var cachedLeftInsetPx: Float = 0f

    @Volatile
    private var cachedRightInsetPx: Float = 0f

    @Volatile
    private var firstFrameRendered: Boolean = false

    @Volatile
    private var gestureExclusionActive: Boolean = false

    private val leftExclusionRect = Rect()
    private val rightExclusionRect = Rect()
    private val exclusionRectList = listOf(leftExclusionRect, rightExclusionRect)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstFrameRendered && (SystemClock.uptimeMillis() - splashStartMs) < SPLASH_MAX_HOLD_MS
        }
        super.onCreate(savedInstanceState)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.TRANSPARENT
        }

        val decorView = window.decorView
        decorView.setOnApplyWindowInsetsListener { view, windowInsets ->
            applyWindowInsets(windowInsets)
            applySystemGestureExclusionOnUiThread()
            view.onApplyWindowInsets(windowInsets)
        }
        decorView.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if ((right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)) {
                applySystemGestureExclusionOnUiThread()
            }
        }
        decorView.rootWindowInsets?.let { applyWindowInsets(it) }

        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = false
        }
        val hapticDriver = AndroidHapticDriver(applicationContext)
        initialize(
            SimpleSnakeGdxGame(
                hapticDriver = hapticDriver,
                safeInsetsReader = { out -> readWindowSafeInsetsPx(out) },
                systemReducedMotionProvider = { readSystemReducedMotion() },
                appVersionName = BuildConfig.VERSION_NAME,
                appVersionCode = BuildConfig.VERSION_CODE,
                onRateApp = { openPlayStore() },
                onFirstFrameRendered = { firstFrameRendered = true },
                onGameplayGestureExclusionChanged = { active ->
                    gestureExclusionActive = active
                    runOnUiThread { applySystemGestureExclusionOnUiThread() }
                },
            ),
            config,
        )
        decorView.requestApplyInsets()
    }

    private fun applyWindowInsets(windowInsets: WindowInsets) {
        val insets = windowInsets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        cachedTopInsetPx = insets.top.toFloat()
        cachedBottomInsetPx = insets.bottom.toFloat()
        cachedLeftInsetPx = insets.left.toFloat()
        cachedRightInsetPx = insets.right.toFloat()
    }

    private fun applySystemGestureExclusionOnUiThread() {
        val decorView = window?.decorView ?: return
        if (!gestureExclusionActive) {
            decorView.systemGestureExclusionRects = emptyList()
            return
        }
        val viewW = decorView.width
        val viewH = decorView.height
        if (viewW <= 0 || viewH <= 0) return
        val density = resources.displayMetrics.density
        val bounds = computeGestureExclusionBoundsPx(
            viewWidthPx = viewW,
            viewHeightPx = viewH,
            bottomInsetPx = cachedBottomInsetPx.toInt(),
            density = density,
        )
        if (bounds == null) {
            decorView.systemGestureExclusionRects = emptyList()
            return
        }
        leftExclusionRect.set(bounds[0], bounds[1], bounds[2], bounds[3])
        rightExclusionRect.set(bounds[4], bounds[5], bounds[6], bounds[7])
        decorView.systemGestureExclusionRects = exclusionRectList
    }

    private fun openPlayStore() {
        runOnUiThread {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(playStoreMarketUri(packageName)),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(playStoreWebUrl(packageName)),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    startActivity(webIntent)
                } catch (_: ActivityNotFoundException) {
                    // No Play Store or browser installed; ignore safely.
                }
            }
        }
    }

    private fun readWindowSafeInsetsPx(out: SafeInsets) {
        out.set(
            top = cachedTopInsetPx,
            bottom = cachedBottomInsetPx,
            left = cachedLeftInsetPx,
            right = cachedRightInsetPx,
        )
    }

    private fun readSystemReducedMotion(): Boolean {
        val animScale = try {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        return animScale == 0f
    }

    companion object {
        private const val SPLASH_MAX_HOLD_MS = 1_200L
        internal const val MAX_EXCLUSION_HEIGHT_DP = 200f
        internal const val EDGE_STRIP_WIDTH_DP = 48f

        internal fun playStoreMarketUri(packageName: String): String =
            "market://details?id=$packageName"

        internal fun playStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName"

        /**
         * Computes left and right edge gesture-exclusion bounds `[l0, t0, r0, b0, l1, t1, r1, b1]`
         * anchored to the lower gameplay/D-pad band while respecting Android's 200dp-per-edge cap.
         */
        internal fun computeGestureExclusionBoundsPx(
            viewWidthPx: Int,
            viewHeightPx: Int,
            bottomInsetPx: Int,
            density: Float,
        ): IntArray? {
            if (viewWidthPx <= 0 || viewHeightPx <= 0 || !density.isFinite() || density <= 0f) {
                return null
            }
            val stripW = (EDGE_STRIP_WIDTH_DP * density).toInt().coerceIn(1, (viewWidthPx / 3).coerceAtLeast(1))
            val maxBandH = (MAX_EXCLUSION_HEIGHT_DP * density).toInt().coerceIn(1, viewHeightPx)
            val safeBottom = bottomInsetPx.coerceIn(0, (viewHeightPx - 1).coerceAtLeast(0))
            val bandBottom = (viewHeightPx - safeBottom).coerceIn(1, viewHeightPx)
            val bandTop = (bandBottom - maxBandH).coerceAtLeast(0)
            if (bandBottom <= bandTop) return null
            return intArrayOf(
                0, bandTop, stripW, bandBottom,
                viewWidthPx - stripW, bandTop, viewWidthPx, bandBottom,
            )
        }
    }
}
