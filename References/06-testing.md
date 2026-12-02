# 06 Testing

**Scope:** test layers, how to run all or one test, the guard scripts, CI, device testing rules and the definition of "done".
**Read this when:** you write or run tests, a check fails, or you need to decide whether a change is finished.

Commands are in [01-setup-and-commands.md](01-setup-and-commands.md); this file explains what they cover.

## Test layers

| Layer | Where | Runs on | Covers |
| --- | --- | --- | --- |
| Pure unit tests | `app/src/test/java/com/singam/lionlibrary/` (`domain/`, `data/`, `util/`, most of `presentation/`) | JVM, JUnit 5 (Jupiter BOM) | Parsers, matching, policies, ViewModels with fakes, gesture math, skip policy, retry/rate limits |
| Robolectric | `app/src/test/.../ui/` and Android-dependent ViewModel tests | JVM, JUnit 4 via Vintage, `@Config(application = Application::class)` so Koin and the VLC prewarm stay out | Compose components, navigation bar |
| Local HTTP | `data/remote/SkipTimesHttpTest.kt` | JVM, OkHttp `mockwebserver3` (loopback only) | Skip-time providers |
| Scanner parity | `data/scanner/parity/ScannerParityTest.kt` | JVM | Frozen pre-rewrite scanner (`LegacyFolderScanner`) vs production `FolderClassifier` on real layouts; **skips** without `References/LIBRARY_FOLDER_STRUCTURES.md` (e.g. in CI) |
| Instrumented | `app/src/androidTest/java/com/singam/lionlibrary/` | emulator / device | Room migrations 6..14 → 15, DAOs, SAF lister and deletion provider, artwork recovery, scan coordinator, players (`NativePlayerIntegrationTest`, `PlayerSessionIntegrationTest`), navigation and UI |

Shared fakes: `app/src/test/java/com/singam/lionlibrary/testing/Fakes.kt`. Playback fixtures:
`app/src/androidTest/assets/playback/` contains [AndroidX Media](https://github.com/androidx/media)
samples (Apache 2.0) for the test APK, with pinned URLs and SHA-256 hashes in `SOURCES.json`.
The HDR samples verify extraction and decoding. Checking how HDR looks requires a compatible physical display.

Design rules (from the `android-unit-testing` skill): unit tests do no I/O. Start from break vectors
(Unicode/locale, numeric overflow, combined ranges, ambiguous ranking, SQL wildcards, restored filters,
ordering, cancellation, progress-transition races) and keep only distinct angles. Room migrations,
SAF and native players belong in instrumented tests.

## Guard scripts

| Script | Checks | Not proof of |
| --- | --- | --- |
| `scripts/check_android_patterns.py` | domain imports no Android/data/presentation (except `LaunchPlayerUseCase.kt`); data never references presentation; ViewModels don't import data; Screens don't take ViewModels; no `fallbackToDestructiveMigration`; removed `ScannedFile.kt`/`ParsedFile.kt` stay gone | full skill compliance |
| `scripts/verify_schema_upgrades.py` | Runs the rebuild SQL and each additive migration on populated host-SQLite fixtures 6..14 → 15, compares tables/FKs/indices, checks the schema-15 index is used | Android Room migration behaviour |
| `scripts/verify_release_apk.py` | Release APK is arm64-v8a only, 16 KB ELF and ZIP alignment, notices packaged; writes `build/release-apk-verification.json` | real-device playback |

## CI

`.github/workflows/android.yml` runs on every push and PR (newer runs cancel older ones):
JDK 21 Temurin, SDK 37, `checkKotlinFormat testDebugUnitTest lintDebug assembleDebug assembleRelease`,
the three scripts, then `connectedDebugAndroidTest` on an API 35 x86_64 emulator with KVM, printing
failing instrumented tests in the log and uploading reports. Gradle cache is read-only off `main`.
`setup-android` must be given explicit `packages` (its default legacy `tools` package fails).
Local success does not prove CI success; check the run on GitHub.

## Device testing rules

- **Never run instrumented tests on the vivo phone** unless the owner says so for that run: it
  uninstalls the app and wipes the library. If they do, back up first
  ([07-gotchas.md](07-gotchas.md) has the procedure). Use an emulator otherwise.
- Install with `adb install -r` only; never clear data.
- Mark any on-device step you did not run on the tablet or an emulator as UNVERIFIED.
- Animations: judge on a debug-signed release build; record at 60 fps; check **three different
  titles** (a movie, a TV show, an anime) in both directions, plus a quick round of opening and
  closing several titles with Back 0.2-0.5 s after the tap.
- To reproduce a gesture bug, record the owner's real touches (`screenrecord` plus `getevent -lt`);
  scripted `input swipe` missed a real bug.
- Tablet: lock rotation for a test (`adb shell wm user-rotation lock 0|1`) and restore with
  `adb shell wm user-rotation free`.
- Measure smoothness with `adb shell dumpsys gfxinfo com.singam.lionlibrary framestats`.

## Definition of done

1. The relevant skill was followed ([04-conventions.md](04-conventions.md)).
2. `checkKotlinFormat`, `testDebugUnitTest`, `lintDebug` (0 errors) and `assembleDebug` pass;
   `compileDebugAndroidTestKotlin` passes if androidTest code changed.
3. New behaviour has tests for its distinct failure risks, not line mirrors.
4. `check_android_patterns.py` passes; `verify_schema_upgrades.py` passes after any DB change;
   `assembleRelease` + `verify_release_apk.py` after build or native changes.
5. UI or motion changes are checked on a device by the rules above, or listed as UNVERIFIED.
6. The matching `References/` module, and `docs/PRIVACY.md` or `README.md` when user-visible, are updated.
7. Nothing is committed or pushed without the owner's OK.

## Current baseline

On 2026-11-23 (JDK 21 JBR, `--no-configuration-cache`, working tree with the uncommitted player work):
`checkKotlinFormat` passed; `testDebugUnitTest` ran **407 JVM tests, 0 failures, 0 skipped** (the parity test
ran because the private folder file exists); `lintDebug` 0 errors, **72 warnings** (60 were recorded on
2026-11-16); `assembleDebug`, `assembleRelease`, `compileDebugAndroidTestKotlin` and the three scripts passed.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: `connectedDebugAndroidTest` (no emulator run), CI on GitHub (not observed).
