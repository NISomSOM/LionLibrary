# LionLibrary

LionLibrary is an offline-first Android media manager and player. It organizes your local video files (Movies, TV Shows, Anime) into a browsable interface and automatically fetches metadata and artwork.

## Screenshots

| Home Screens | Detail Screens |
| :---: | :---: |
| <img src="Screenshots/Home1.png" width="240" alt="Home Screen 1" /> | <img src="Screenshots/Details1.png" width="240" alt="Details Screen 1" /> |
| <img src="Screenshots/Home2.png" width="240" alt="Home Screen 2" /> | <img src="Screenshots/Details2.png" width="240" alt="Details Screen 2" /> |

## Features

* **Built-in Video Player:** Uses ExoPlayer with FFmpeg audio decoding for formats such as Dolby Digital Plus and DTS. libVLC handles unsupported formats and ExoPlayer decoder failures. The top controls show the device time beside Back and group Info with external playback and lock. Info shows the file name, playback engine, whether the file has HDR, and whether HDR output is active. It also shows video, audio and subtitle details. Gestures cover seeking, 2x speed, volume and brightness. Headphone media buttons work while the player is open. Settings > Playback can start the player at maximum brightness.
* **Skip Recaps, Intros and Credits:** Segments come from named chapters, on-device intro matching for TV and anime episodes, and optionally TheIntroDB and SkipDB (Settings > Playback > Online skip times). Detected segments can skip automatically after a four-second countdown, including approximate online timings. Tap the picture to cancel the countdown, or use the skip button to skip immediately. Episodes are marked watched when playback reaches detected credits.
* **Subtitle Defaults:** Movies and TV use Roboto Bold with a black outline. Anime uses Arial-compatible Arimo Bold with a heavier outline and a soft shadow. Dialogue size follows the picture height. The Subs panel adjusts size, position and delay.
* **Per-show playback:** Each TV or anime series remembers your audio and subtitle tracks, including subtitles off, plus audio and subtitle delays, subtitle language filter, size, position, and Fit, Stretch or Zoom. These choices apply across seasons and app restarts. If an episode lacks your preferred track, the player uses a fallback for that episode and keeps your choice for later.
* **Offline-First:** Once you scan your library, all metadata and images are cached locally. You don't need an internet connection to browse or play your media.
* **Watch Progress and Watchlist:** Tracks what you've watched. The "Jump Back In" section lets you resume episodes right where you left off, and a separate watchlist keeps titles for later.
* **Navigation bar:** In Settings > Appearance > Navigation bar items, tick the shortcuts you want and tap Save. Settings always stays visible. The bar stays centered as you hide shortcuts. With three items, it uses 80% of its full width in both expanded and compact modes.
* **Quick Actions:** Long-press a poster on Home or in Library to preview it, mark it as watched, add it to your watchlist or delete it from the device. If Android requests write access, choose the same Movies or Shows folder you added in Settings. Review the exact path and confirm separately.
* **Smart Scanning:** Parses your folder names to group seasons and identify content using TMDB. When show names tie, the scanner checks which series has enough episodes in each local season. It chooses a series only when exactly one fits. Launch auto-scans and Scan Library retry unmatched files and recover missing artwork.
* **Local-file Fallback:** Files without a confident metadata match remain visible and playable in Library, which includes search, filters and sorting.
* **Phones and Tablets:** Compact and two-pane layouts, with an optional poster animation into Details.
* **Cast Credits.** Tap the down arrow next to **Cast** in Details to show the cast. Tap the up arrow to hide it again.

## Setup Instructions

1. Open the app and go to the Settings screen.
2. Choose your Movies folder for films and your Shows folder for TV and anime series. Anime films appear in both Movies and Anime.
3. Tap **Scan Library** just below **Library Folders** to identify your files and download metadata. If a scan fails, tap the info button in that section for network troubleshooting.

A build with a built-in TMDB key can scan as soon as you select a library folder. To use your own v3 key, save it in the TMDB API key section near the bottom of Settings. Remove your custom key to switch back to the built-in key. Builds without a built-in key require your own key to scan.

To include a key in local debug and release builds, create a `.env` file in the repository root with `LIONLIBRARY_TMDB_API_KEY=` followed by your TMDB v3 API key. The file is gitignored. For automated builds, set `LIONLIBRARY_TMDB_API_KEY` as a private environment variable to override the file. APKs built with this setting contain the credential, so use a key dedicated to LionLibrary.

## Locate local tools

Run `scripts/android-env.sh` to print the detected SDK, Java, ADB and GitHub CLI paths. It checks configured roots, common SDK locations, the local LionLibrary tool caches and PATH without scanning the home directory or installing anything. Set `JAVA_HOME` and `ANDROID_HOME` to select specific installations.

Prefix a command to use those paths for that process only, for example `scripts/android-env.sh adb devices -l` or `scripts/android-env.sh scripts/check-local.sh --tests '*LibraryViewModelTest'`.

## Local verification on a busy machine

With JDK 21 and the Android SDK configured, run a focused JVM test while editing.

```sh
scripts/check-local.sh --tests '*LibraryViewModelTest'
```

Omit `--tests` for the whole debug JVM suite. The script uses two Gradle workers, a 2 GiB daemon heap, in-process Kotlin compilation and three JVM-visible processors. These limits apply to this command. Test processes and native memory still count toward total RAM. The first run may start a separate Gradle daemon. Use the regular wrapper if a larger build needs more heap.

Keep using the same checkout and JDK while iterating. Run one Gradle invocation at a time and avoid `clean` between edits. After an interruption, check `app/build/reports/tests/testDebugUnitTest/index.html` and the source revision before repeating a finished test.

Before release, run the full [Android verification workflow](.github/workflows/android.yml), including lint, release APK checks and emulator tests. Use an optimized build for device performance measurements.

## Release APKs

Run `./gradlew :app:assembleRelease` to build separate ARM64 and x86_64 APKs in `app/build/outputs/apk/release/`. Choose `arm64-v8a` for ARM64 phones and tablets, or `x86_64` for compatible Chromebooks and emulators. Run `python3 scripts/verify_release_apk.py` to check both unsigned APKs. To check signed APKs, pass their paths as arguments.

## Preview APKs

Run `scripts/build-preview.sh` for a debug APK with the package ID `com.singam.lionlibrary.preview`. The script enables `-PlionPreview=true` and leaves Gradle's configuration cache enabled. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It shares that output path with regular debug builds, so use the output from the latest invocation.

To build both the app and instrumentation APK for an ARM64 device, run

```sh
scripts/build-preview.sh -PlionPreviewAbi=arm64-v8a :app:assembleDebugAndroidTest
```

Omit the ABI option to include all supported architectures. To choose a single architecture, check `adb shell getprop ro.product.cpu.abi` on the target first. Regular debug and release builds keep their package IDs. The script builds APKs without installing them.

### Update Preview on a device

With `adb` on PATH and `ANDROID_HOME` configured, run `python3 scripts/install_preview.py` after a Preview build. Set `ANDROID_SERIAL` to pick a device if more than one is connected. Add `--tests` after building the instrumentation APK too.

The installer verifies the package names, checks the current Android user's installed APKs and skips each exact SHA-256 match. Missing, split or unreadable packages fall back to a regular in-place ADB install. It never uninstalls or clears data. Hashing adds work when both APKs have changed. Use `--force` to bypass comparison, including when you need a fresh process.

## Tech Stack

LionLibrary uses Clean Architecture and MVI in a single `:app` module. It requires Android 7.0 (API 24) or later.

* **Language:** Kotlin
* **UI:** Jetpack Compose, Material 3
* **Core:** Koin, Room, DataStore, Navigation Compose
* **Networking & Media:** Retrofit 3, OkHttp, Coil 3, Media3 ExoPlayer, libVLC

## Credits

* This product uses the TMDB API but is not endorsed or certified by TMDB.
* Movie ratings and links come from Letterboxd. Intro and credits times come from TheIntroDB and SkipDB (ODbL 1.0).
* Video playback is powered by ExoPlayer and libVLC, with FFmpeg for additional audio codecs.
* UI inspiration: [NuvioMobile](https://github.com/NuvioMedia/NuvioMobile), independently implemented with LionLibrary’s orange brand.
* Inter, Roboto and Arimo use the SIL Open Font License 1.1. The app includes their licenses in About and credits.

See [NOTICE.md](./NOTICE.md) for third-party licenses and attributions.

## DISCLAIMER

THE APP DOES NOT CONTAIN OR STREAM ANY MEDIA CONTENT. IT ONLY ORGANIZES LOCAL MEDIA FILES. ALL THE CONTENT MUST BE PROVIDED BY THE USER.
