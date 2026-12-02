# 01 Setup and commands

**Scope:** toolchain, building, formatting, running checks and installing on the owner's devices.
**Read this when:** you need to build, test, lint, format or install the app, or a build fails for environment reasons.

## Toolchain

- **JDK 21.** Use Android Studio's bundled JBR. The workstation's default JDK 25 breaks the build.
- Android SDK platform 37 (CI installs `platforms;android-37.0` and `build-tools;37.0.0`).
- Gradle wrapper and plugin versions: `gradle/wrapper/gradle-wrapper.properties`, `gradle/libs.versions.toml`.
- Python 3 for the scripts in `scripts/` (standard library only).
- Never add machine-specific Java paths to tracked files (`gradle.properties` is tracked).

Per-shell setup on the owner's Windows PC (PowerShell):

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:GRADLE_USER_HOME = 'C:\Users\nisom\.gradle'
```

Git Bash equivalent: `export JAVA_HOME='C:\Program Files\Android\Android Studio\jbr' GRADLE_USER_HOME='C:\Users\nisom\.gradle'`, then call `./gradlew.bat`.

There is no install step beyond Gradle's own dependency download. The app needs no env vars to
build debug; release signing variables are in [05-config-and-env.md](05-config-and-env.md).

## Everyday commands

Run from the repo root. `--no-configuration-cache` matches every recorded local validation
(`gradle.properties` enables the configuration cache; CI runs without the flag).

| Purpose | Command |
| --- | --- |
| Full local gate (what CI runs, minus device tests) | `.\gradlew.bat :app:checkKotlinFormat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease --no-configuration-cache --console=plain` |
| Unit + Robolectric tests | `.\gradlew.bat :app:testDebugUnitTest --no-configuration-cache` |
| One test class | `.\gradlew.bat :app:testDebugUnitTest --tests "com.singam.lionlibrary.presentation.PlayerGestureMathTest" --no-configuration-cache` |
| Format check | `.\gradlew.bat :app:checkKotlinFormat --no-configuration-cache` |
| Apply formatting (ktfmt, Kotlin style) | `.\gradlew.bat :app:formatKotlin --no-configuration-cache` |
| Lint | `.\gradlew.bat :app:lintDebug --no-configuration-cache` |
| Debug APK | `.\gradlew.bat :app:assembleDebug --no-configuration-cache` |
| Release APK (unsigned unless signing env vars are set) | `.\gradlew.bat :app:assembleRelease --no-configuration-cache` |
| Compile instrumented tests only | `.\gradlew.bat :app:compileDebugAndroidTestKotlin --no-configuration-cache` |
| Instrumented tests (emulator only, see warning) | `.\gradlew.bat :app:connectedDebugAndroidTest --no-configuration-cache` |
| Architecture guard | `python scripts/check_android_patterns.py` |
| Migration check on host SQLite | `python scripts/verify_schema_upgrades.py` |
| Release APK check (after assembleRelease) | `python scripts/verify_release_apk.py` |

What each check covers and the definition of done: [06-testing.md](06-testing.md).

**Never run `connectedDebugAndroidTest` on the owner's vivo phone.** It uninstalls the app and wipes
the library. Use an emulator or ask first ([07-gotchas.md](07-gotchas.md)).

## Outputs

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` (R8 mapping in `app/build/outputs/mapping/release/mapping.txt`)
- `verify_release_apk.py` writes `build/release-apk-verification.json`.

## Installing on the owner's devices

adb is not on PATH. Use `C:\Users\nisom\AppData\Local\Android\Sdk\platform-tools\adb.exe`
(`$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`). In Git Bash set `MSYS_NO_PATHCONV=1` for `/sdcard` paths.

| Device | adb serial |
| --- | --- |
| vivo X300 phone (model V2515, Android 16) | `10BG311NC90057Z` |
| Galaxy Tab S8 Ultra (SM-X906B, Android 16) | `R52T504LX0K` |

- Install with `adb -s <serial> install -r <apk>` only. Never uninstall or clear data.
- To judge animation smoothness, use a **debug-signed release build**: `assembleRelease`, sign the
  unsigned APK with `apksigner` and `~/.android/debug.keystore`, then `install -r`. It has the same
  signature as debug, so data is kept. Debug builds run transitions several times slower.
- Android Studio's run configuration must not have "Clear app storage before deployment" on
  ([07-gotchas.md](07-gotchas.md)).

## Committing

The owner usually commits from Android Studio. Ask before committing or pushing. Never commit
`debug.log`, anything under `References/`, `AGENTS.md` or `CLAUDE.md`.

Keep internal docs under `References/`. The local `.impeccable/` design metadata is ignored.
The public docs are `README.md`, `LICENSE`, `NOTICE.md`, `docs/PRIVACY.md` and the app's bundled
third-party notices.

Git ignore rules verified: 2026-11-29.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. Ran today: the full local gate (BUILD SUCCESSFUL), the single-class test command, `compileDebugAndroidTestKotlin` and all three scripts. UNVERIFIED: `formatKotlin` (not run, it would rewrite the owner's uncommitted files), `connectedDebugAndroidTest` (no emulator), `apksigner` signing and `adb install` (no device used).
