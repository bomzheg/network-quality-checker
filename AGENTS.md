# Notes for agents

- Android app, Kotlin + Jetpack Compose (Material 3), single module `:app`, package `io.github.bomzheg.nqc`.
- Layout:
  - `data/` — serializable models (`Models.kt`), JSON persistence (`Repository.kt`), host input parsing (`HostInput.kt`).
  - `net/` — `Pinger` (DNS + system `ping`, TCP fallback), `PingParser` (pure, unit-tested), `CheckResult`/`Status`.
  - `ui/` — `MainViewModel`, `MainScreen`, dialogs, theme/status colors.
- Build/test: `./gradlew testDebugUnitTest assembleDebug`. CI: `.github/workflows/android.yml`
  builds debug + release APKs as artifacts; `v*` tags create a GitHub Release.
- Keep pure logic (parsing, validation) free of Android APIs so it stays JVM-unit-testable.
- The Android SDK may be unavailable in sandboxed agent environments; rely on CI to verify builds.
