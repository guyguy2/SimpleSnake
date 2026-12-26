package com.happypuppy.simplesnake

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override Theme.SimpleSnake",
            stylesV35Xml.contains("Theme.SimpleSnake"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun manifestDeclaresGameCategorySmallestScreenSizeAndDataExtractionRules() {
        val manifestFile = File(resolveAppDir(), "src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml must exist", manifestFile.exists())
        val manifest = manifestFile.readText()

        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\" for Android 16 large screens",
            manifest.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidLauncher configChanges must include smallestScreenSize",
            manifest.contains("smallestScreenSize"),
        )
        assertTrue(
            "AndroidManifest.xml must declare android:dataExtractionRules",
            manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""),
        )
        assertTrue(
            "AndroidManifest.xml must omit deprecated android:allowBackup on minSdk 31+",
            !manifest.contains("android:allowBackup"),
        )

        val rulesFile = File(resolveAppDir(), "src/main/res/xml/data_extraction_rules.xml")
        assertTrue("res/xml/data_extraction_rules.xml must exist", rulesFile.exists())
        val rulesXml = rulesFile.readText()
        assertTrue(
            "data_extraction_rules.xml must exclude sharedpref from cloud-backup",
            rulesXml.contains("<cloud-backup>") && rulesXml.contains("<exclude domain=\"sharedpref\""),
        )
        assertTrue(
            "data_extraction_rules.xml must exclude sharedpref from device-transfer",
            rulesXml.contains("<device-transfer>"),
        )
    }

    @Test
    fun gestureExclusionBoundsStayWithin200dpCapAndViewBounds() {
        val density = 2.625f
        val viewW = 1080
        val viewH = 2402
        val bottomInset = 63
        val bounds = AndroidLauncher.computeGestureExclusionBoundsPx(viewW, viewH, bottomInset, density)
        assertTrue("Expected non-null gesture exclusion bounds", bounds != null)
        val b = bounds!!

        // Left rect: [0..stripW, top..bottom]
        assertTrue(b[0] == 0 && b[2] > 0 && b[2] <= viewW / 3)
        // Right rect: [viewW-stripW..viewW, top..bottom]
        assertTrue(b[4] == viewW - b[2] && b[6] == viewW)
        // Same vertical band within [0, viewH - bottomInset] and <= 200dp tall per edge.
        assertTrue(b[1] == b[5] && b[3] == b[7])
        assertTrue(b[1] >= 0 && b[3] == viewH - bottomInset)
        val bandHeightDp = (b[3] - b[1]) / density
        assertTrue("Exclusion band height ($bandHeightDp dp) must be <= 200dp", bandHeightDp <= 200.01f)
        assertTrue("Exclusion band height ($bandHeightDp dp) must be substantial", bandHeightDp >= 180f)
    }
}
