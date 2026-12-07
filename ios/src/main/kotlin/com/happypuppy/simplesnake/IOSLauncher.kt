package com.happypuppy.simplesnake

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration
import org.robovm.apple.foundation.NSAutoreleasePool
import org.robovm.apple.foundation.NSBundle
import org.robovm.apple.uikit.UIAccessibilityGlobals
import org.robovm.apple.uikit.UIApplication

class IOSLauncher : IOSApplication.Delegate() {
    override fun createApplication(): IOSApplication {
        val config = IOSApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useHaptics = false
            allowIpod = true
            statusBarVisible = true
        }
        val (versionName, versionCode) = readBundleVersion()
        return IOSApplication(
            SimpleSnakeGdxGame(
                hapticDriver = IosHapticDriver(),
                systemReducedMotionProvider = { readSystemReducedMotion() },
                appVersionName = versionName,
                appVersionCode = versionCode,
                rateAppSubtitle = APP_STORE_RATE_SUBTITLE,
            ),
            config,
        )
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

        @JvmStatic
        fun main(argv: Array<String>) {
            val pool = NSAutoreleasePool()
            UIApplication.main<UIApplication, IOSLauncher>(argv, null, IOSLauncher::class.java)
            pool.close()
        }
    }
}
