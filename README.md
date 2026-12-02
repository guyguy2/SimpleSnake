# Simple Snake

A dark-neon arcade Snake game for Android built with **libGDX 1.14.2** and **Kotlin**, sharing the visual language and architecture of **ZoneCapture**.

## Screenshots

| Title | Gameplay | Settings | Paused | Game Over | About |
|---|---|---|---|---|---|
| ![Title](screenshots/title.png) | ![Playing](screenshots/playing.png) | ![Settings](screenshots/settings.png) | ![Paused](screenshots/paused.png) | ![Game Over](screenshots/gameover.png) | ![About](screenshots/about.png) |

## Features

- **Selectable Snake & Apple looks (with a clean, simple default):** Choose between **Classic** (default clean emerald snake), **Pixel** (8-bit square blocks), **Neon** (glowing cyan ribbon), and **Cyber** (16-bit armored serpent sprites) for the snake, and **Apple** (default classic red apple), **Cherry**, **Gem**, **Orb**, or **Plasma** for the collectible food, right on the Title screen or in Settings.
- **Calm minimal-animation default:** Animations default to **OFF** (steady grid steps, zero screen shake, flashes, shockwaves, or particle bursts) and can be enabled anytime via the **Animations** toggle in Settings (while still respecting system `ANIMATOR_DURATION_SCALE == 0`).
- **16-bit cyber-neon arcade assets (optional theme):** Includes custom pixel-art cyber-arcade arena backdrop (`bg_arena.png`), armored serpent head/body/tail sprites (`snake_head.png`, `snake_body.png`, `snake_tail.png`), plasma food orb (`food_orb.png`), and golden bonus star (`bonus_star.png`), automatically activated when using **Cyber** snake or **Plasma** apple styles.
- **Crisp 36px BMFont typography & Happy Puppy branding:** Anti-aliased 36px bitmap font (`arcade_ui.fnt`) with fixed-width tabular digits (`0`-`9`) across all HUD counters and Option A dark-neon screens, plus the Happy Puppy Apps brand badge (`happy_puppy_logo.png`) on the About screen.
- **Classic rules + optional wrap-around walls:** Solid glowing cyan arena walls by default, with a **Solid / Wrap** toggle in Settings (visually indicated by a dashed emerald portal frame and HUD badge).
- **Light arcade polish:** Easy, Normal, and Hard speed presets, gentle progressive speed ramp every 5 foods eaten, timed golden bonus orbs for high risk/reward points, and a 2-step turn input queue so rapid U-turns register cleanly without accidental reversal.
- **Dual mobile-first controls:** Switch between **Swipe anywhere** (density-scaled continuous drags) and the **Bottom touch pad / D-pad** in Settings.
- **Audio, music & haptics:** 7 peak-normalized retro-neon `.wav` sound effects (`-1.0 dB`), a seamless looping 128 BPM synthwave arcade music track (`neon_snake_theme.wav`, `-6.0 dB` peak) with an **Arcade Music** toggle in Settings, and cooldown-throttled Android haptics.
- **Compact Play-ready footprint:** ~3.3 MiB R8-minified release APK targeting `targetSdk = 36` with 16 KB ELF-aligned `arm64-v8a` and `x86_64` native libraries.

## Architecture

```text
app/src/main/
├── assets/
│   ├── fonts/          # 36px anti-aliased BMFont with fixed-width digits (arcade_ui.fnt + .png)
│   ├── images/         # Happy Puppy Apps brand badge (happy_puppy_logo.png)
│   ├── music/          # Looping 128 BPM synthwave BGM (neon_snake_theme.wav)
│   ├── sfx/            # 7 peak-normalized retro-neon WAV SFX
│   └── sprites/        # 16-bit cyber-neon arena backdrop, snake head/body/tail, food & bonus sprites
└── java/com/happypuppy/simplesnake/
    ├── core/           # 100% pure-Kotlin simulation (zero Android or libGDX imports)
    │                   #   - GameModels, SnakeSimulation, fixed-rate SnakeEngine
    │                   #   - 2-step turn queue, solid/wrap walls, timed bonus orb, speed ramp
    ├── render/         # SnakeSprites + SnakeBoardRenderer (60 FPS interpolation, sprites, pooled VFX)
    ├── audio/          # SnakeAudioController (cooldown-throttled SFX, looping BGM, haptics)
    ├── input/          # GameInputController (swipe-anywhere + bottom touch pad / D-pad)
    ├── ui/             # Option A dark-neon HUD, Title, Pause, Game Over, Settings, About
    ├── data/           # Corruption-safe GameRepository & GameSettings
    └── AndroidLauncher.kt / SimpleSnakeGdxGame.kt
```

## Build & Test

Requires JDK 17+ (e.g., Android Studio's bundled JBR) and Android SDK 36.

```bash
# Run all 24 pure-JVM unit tests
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
- **Testing:** JUnit `4.13.2` (24 JVM unit tests)

## License

MIT License - see [LICENSE](LICENSE) for details.
