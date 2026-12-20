# Simple Snake - AGENTS.md

Repo-specific contract for **Simple Snake**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.simplesnake` (`cicd/apps.json` alias: `simplesnake`)
- **Stack:** libGDX (Kotlin, JVM 17); `minSdk = 31`, `compileSdk = 36`, `targetSdk = 36`; `portrait` (`ExtendViewport(540f, 960f)`); zero `INTERNET` permission

## Architecture & Invariants
- `core/` (`GameModels`, `SnakeSimulation`, `SnakeEngine`) and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests run deterministically.
- `render/` (`SnakeSprites`, `SnakeBoardRenderer`, `BoardLayout`, `StylePreviewPrimitives`), `input/` (`GameInputController`), `audio/` (`AudioContracts`), `ui/` (`UiContracts`, `UiLayoutGeometry`), and `data/` (`GameRepository`, `GameSettings`) isolate platform drivers (`AndroidHapticDriver`, `AndroidPreferencesStore`).
- Preserve core UX invariants: `Animations` defaults to **ON** (`animationsEnabled = true` in `GameSettings.kt` / `GameRepository.kt`, toggleable in Settings, always honoring `ANIMATOR_DURATION_SCALE == 0` / Reduce Motion), 2-step turn input queue, selectable Snake/Food looks, and Solid/Wrap wall modes.

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`).

## Agent Execution
Follow [../AGENTS.md](../AGENTS.md) (`games/AGENTS.md`) Section 6 for subagents, Rex panes, one-at-a-time prompting, and UI icon-over-text rules.
