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
            // SimpleSnakeGdxGame.computeSafeWorldInsets() divides UIKit safe insets (points) by
            // Gdx.graphics.height, which is in points only in Logical mode. Do not switch to Pixels
            // without converting the insets.
            hdpiMode = HdpiMode.Logical
        }
        val (versionName, versionCode) = readBundleVersion()
        return IOSApplication(
            SimpleSnakeGdxGame(
                hapticDriver = IosHapticDriver(),
                systemReducedMotionProvider = { readSystemReducedMotion() },
                safeInsetsPxProvider = { readSafeAreaInsets() },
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
     * Top and bottom safe-area insets in points (which equal Gdx pixels in Logical hdpi mode).
     * libGDX's own safeInsetTop is 0 on iOS 27 because the window is full-screen with no status
     * bar frame, so without this the HUD draws under the clock and Dynamic Island.
     */
    private fun readSafeAreaInsets(): Pair<Float, Float> {
        return try {
            val insets = iosApplication?.uiWindow?.safeAreaInsets ?: return 0f to 0f
            insets.top.toFloat() to insets.bottom.toFloat()
        } catch (_: Throwable) {
            0f to 0f
        }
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
