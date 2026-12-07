package com.happypuppy.simplesnake

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AndroidSplashContractTest {

    @Test
    fun splashThemeResourcesAndBrandAssetsMatchCanvasContract() {
        val appDir = resolveAppDir()
        val colorsXml = File(appDir, "src/main/res/values/colors.xml").readText()
        val stylesXml = File(appDir, "src/main/res/values/styles.xml").readText()
        val manifestXml = File(appDir, "src/main/AndroidManifest.xml").readText()
        val splashIcon = File(appDir, "src/main/res/drawable/ic_splash.xml")
        val splashBranding = File(appDir, "src/main/res/drawable-xxxhdpi/splash_branding_happy_puppy.webp")
        val studioLogo = File(appDir, "src/main/assets/images/happy_puppy_logo.png")

        assertTrue("colors.xml must pin #0B1020", colorsXml.contains("#0B1020", ignoreCase = true))
        assertTrue("styles.xml must define Theme.SimpleSnake", stylesXml.contains("Theme.SimpleSnake"))
        assertTrue("styles.xml must define Theme.SimpleSnake.Starting", stylesXml.contains("Theme.SimpleSnake.Starting"))
        assertTrue("styles.xml must inherit Theme.SplashScreen", stylesXml.contains("Theme.SplashScreen"))
        assertTrue("styles.xml must set windowSplashScreenBackground", stylesXml.contains("windowSplashScreenBackground"))
        assertTrue("styles.xml must set windowSplashScreenAnimatedIcon", stylesXml.contains("windowSplashScreenAnimatedIcon"))
        assertTrue("styles.xml must set windowSplashScreenBrandingImage", stylesXml.contains("windowSplashScreenBrandingImage"))
        assertTrue("styles.xml must set postSplashScreenTheme", stylesXml.contains("postSplashScreenTheme"))
        assertTrue("styles.xml must set shortEdges cutout mode", stylesXml.contains("shortEdges"))
        assertTrue("AndroidManifest.xml must apply Theme.SimpleSnake", manifestXml.contains("@style/Theme.SimpleSnake"))
        assertTrue("AndroidManifest.xml must apply Theme.SimpleSnake.Starting", manifestXml.contains("@style/Theme.SimpleSnake.Starting"))
        assertTrue("res/drawable/ic_splash.xml must exist", splashIcon.exists() && splashIcon.length() > 0L)
        assertTrue("res/drawable-xxxhdpi/splash_branding_happy_puppy.webp must exist", splashBranding.exists() && splashBranding.length() > 0L)
        assertTrue("assets/images/happy_puppy_logo.png must exist", studioLogo.exists() && studioLogo.length() > 0L)
    }

    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main/res").exists()) cwd else File(cwd, "app")
    }
}
