package com.happypuppy.simplesnake

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration
import com.badlogic.gdx.graphics.glutils.HdpiMode
import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSAutoreleasePool
import org.robovm.apple.foundation.NSBundle
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.foundation.NSURL
import org.robovm.apple.uikit.UIAccessibilityGlobals
import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIApplicationOpenURLOptions
import org.robovm.objc.ObjCClass
import org.robovm.objc.block.VoidBooleanBlock

class IOSLauncher : IOSApplication.Delegate() {
    /** The libGDX application; [IOSSceneDelegate] attaches its window to the UIWindowScene. */
    internal var iosApplication: IOSApplication? = null
        private set

    @Volatile
    private var cachedTopInsetPt: Float = 0f

    @Volatile
    private var cachedBottomInsetPt: Float = 0f

    @Volatile
    private var cachedLeftInsetPt: Float = 0f

    @Volatile
    private var cachedRightInsetPt: Float = 0f

    override fun createApplication(): IOSApplication {
        val config = IOSApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useHaptics = false
            allowIpod = true
            statusBarVisible = true
            // Portrait-only game (540x960 ExtendViewport); the backend defaults allow landscape.
            orientationPortrait = true
            orientationLandscape = false
            // SimpleSnakeGdxGame.updateSafeWorldInsets() divides UIKit safe insets (points) by
            // Gdx.graphics.width/height, which are in points only in Logical mode. Do not switch
            // to Pixels without converting the insets.
            hdpiMode = HdpiMode.Logical
        }
        val (versionName, versionCode) = readBundleVersion()
        return IOSApplication(
            SimpleSnakeGdxGame(
                hapticDriver = IosHapticDriver(),
                systemReducedMotionProvider = { readSystemReducedMotion() },
                safeInsetsReader = { out -> readCachedSafeAreaInsets(out) },
                onRefreshSafeInsets = { refreshSafeAreaInsets() },
                appVersionName = versionName,
                appVersionCode = versionCode,
                onRateApp = { openRateApp() },
                rateAppSubtitle = APP_STORE_RATE_SUBTITLE,
            ),
            config,
        ).also { iosApplication = it }
    }

    /**
     * Opens the App Store "Write a Review" sheet once [APPLE_APP_ID] is set. Until the App Store
     * record exists there is no URL to open, so fall back to the system review prompt (which Apple
     * rate-limits and may silently skip). Uses the 3-argument openURL; the legacy 1-argument
     * openURL no longer opens URLs on current iOS.
     */
    private fun openRateApp() {
        runOnMainThread {
            try {
                val reviewUrl = AppStoreLinks.writeReviewUrl(APPLE_APP_ID)
                if (reviewUrl != null) {
                    UIApplication.getSharedApplication().openURL(
                        NSURL(reviewUrl),
                        UIApplicationOpenURLOptions(),
                        VoidBooleanBlock { },
                    )
                } else {
                    @Suppress("DEPRECATION")
                    org.robovm.apple.storekit.SKStoreReviewController.requestReview()
                }
            } catch (_: Throwable) {
                // Rating is best-effort; never crash the game over it.
            }
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (NSThread.isCurrentThreadMainThread()) {
            block()
        } else {
            DispatchQueue.getMainQueue().async { block() }
        }
    }

    private fun readBundleVersion(): Pair<String, Int> {
        return try {
            val bundle = NSBundle.getMainBundle()
            val versionName = bundle.getInfoDictionaryObject("CFBundleShortVersionString")
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_VERSION_NAME
            val versionCode = bundle.getInfoDictionaryObject("CFBundleVersion")
                ?.toString()
                ?.toIntOrNull()
                ?: DEFAULT_VERSION_CODE
            versionName to versionCode
        } catch (_: Throwable) {
            DEFAULT_VERSION_NAME to DEFAULT_VERSION_CODE
        }
    }

    /**
     * Reads UIKit safe-area insets (top, bottom, left, right) in points on the main thread and
     * caches them in volatile fields so the 60-120 Hz render loop never crosses the ObjC bridge.
     */
    internal fun refreshSafeAreaInsets() {
        runOnMainThread {
            try {
                val insets = iosApplication?.uiWindow?.safeAreaInsets ?: return@runOnMainThread
                cachedTopInsetPt = insets.top.toFloat()
                cachedBottomInsetPt = insets.bottom.toFloat()
                cachedLeftInsetPt = insets.left.toFloat()
                cachedRightInsetPt = insets.right.toFloat()
            } catch (_: Throwable) {
                // Keep last known safe insets if UIWindow is not yet attached.
            }
        }
    }

    private fun readCachedSafeAreaInsets(out: SafeInsets) {
        out.set(
            top = cachedTopInsetPt,
            bottom = cachedBottomInsetPt,
            left = cachedLeftInsetPt,
            right = cachedRightInsetPt,
        )
    }

    private fun readSystemReducedMotion(): Boolean {
        return try {
            UIAccessibilityGlobals.isReduceMotionEnabled()
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val DEFAULT_VERSION_NAME = "1.0.0"
        private const val DEFAULT_VERSION_CODE = 1
        private const val APP_STORE_RATE_SUBTITLE = "Rate Simple Snake on the App Store"

        // Numeric Apple app id from App Store Connect (cicd/apps.json `apple_app_id`). Leave blank
        // until the App Store record exists; openRateApp() then uses the system review prompt.
        private const val APPLE_APP_ID = "6849610449"

        @JvmStatic
        fun main(argv: Array<String>) {
            val pool = NSAutoreleasePool()
            // RoboVM registers a @CustomClass with the ObjC runtime only once the Java class is
            // touched. UIKit resolves UISceneDelegateClassName from Info.plist by name, so register
            // the scene delegate before UIApplication.main or the scene never connects (black screen).
            ObjCClass.getByType(IOSSceneDelegate::class.java)
            UIApplication.main<UIApplication, IOSLauncher>(argv, null, IOSLauncher::class.java)
            pool.close()
        }
    }
}
