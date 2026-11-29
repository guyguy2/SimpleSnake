# Simple Snake

A dark-neon arcade Snake game for Android built with **libGDX 1.14.2** and **Kotlin**, sharing the visual language and architecture of **ZoneCapture**.

## Screenshots

| Title | Gameplay | Settings | Paused | Game Over |
|---|---|---|---|---|
| ![Title](screenshots/title.png) | ![Playing](screenshots/playing.png) | ![Settings](screenshots/settings.png) | ![Paused](screenshots/paused.png) | ![Game Over](screenshots/gameover.png) |

## Features

- **Dark-neon ZoneCapture visual style:** Deep navy `#0B1020` grid arena, smoothly interpolated glowing cyan/emerald neon snake with a directional white chevron head, glowing coral food orbs, rotating golden bonus stars with radial countdown rings, shockwaves, burst particles, and floating score popups.
- **Classic rules + optional wrap-around walls:** Solid glowing cyan arena walls by default, with a **Solid / Wrap** toggle in Settings (visually indicated by a dashed emerald portal frame and HUD badge).
- **Light arcade polish:** Easy, Normal, and Hard speed presets, gentle progressive speed ramp every 5 foods eaten, timed golden bonus orbs for high risk/reward points, and a 2-step turn input queue so rapid U-turns register cleanly without accidental reversal.
- **Dual mobile-first controls:** Switch between **Swipe anywhere** (density-scaled continuous drags) and the **Bottom touch pad / D-pad** in Settings.
- **Audio, haptics & accessibility:** 7 procedural retro-neon `.wav` sound effects (`65.8 KiB` total) paired with cooldown-throttled Android haptics and a **Reduced Motion** accessibility toggle.
- **Compact Play-ready footprint:** ~1.8 MiB R8-minified release APK targeting `targetSdk = 36` with 16 KB ELF-aligned `arm64-v8a` and `x86_64` native libraries.

## Architecture

```text
app/src/main/java/com/happypuppy/simplesnake/
├── core/       # 100% pure-Kotlin simulation (zero Android or libGDX imports)
│               #   - GameModels, SnakeSimulation, fixed-rate SnakeEngine
│               #   - 2-step turn queue, solid/wrap walls, timed bonus orb, speed ramp
├── render/     # SnakeBoardRenderer (60 FPS smooth interpolation, neon glow, pooled VFX)
├── audio/      # SnakeAudioController (cooldown-throttled SFX + haptics)
├── input/      # GameInputController (swipe-anywhere + bottom touch pad / D-pad)
├── ui/         # Option A dark-neon HUD, Title, Pause, Game Over, Settings, About
├── data/       # Corruption-safe GameRepository & GameSettings
└── AndroidLauncher.kt / SimpleSnakeGdxGame.kt
```

## Build & Test

Requires JDK 17+ (e.g., Android Studio's bundled JBR) and Android SDK 36.

```bash
# Run all 22 pure-JVM unit tests
./gradlew :app:testDebugUnitTest

# Run Android lint checks
./gradlew :app:lintDebug

# Build debug APK
./gradlew :app:assembleDebug

# Build R8-minified release APK (arm64-v8a + x86_64, 16 KB aligned)
./gradlew :app:assembleRelease
```

`app/src/main/jniLibs/` is automatically populated from libGDX's `natives-arm64-v8a` and `natives-x86_64` artifacts during `:app:copyAndroidNatives` (`preBuild`).

## Tech Stack

- **Engine:** libGDX `1.14.2`
- **Language:** Kotlin (JVM 17 target)
- **Android SDK:** `minSdk = 31`, `compileSdk = 36`, `targetSdk = 36`
- **Build:** Android Gradle Plugin `9.5.2`, Gradle `9.9.2`, R8 minification + resource shrinking
- **Testing:** JUnit `4.13.2` (22 JVM unit tests)

## License

MIT License - see [LICENSE](LICENSE) for details.
