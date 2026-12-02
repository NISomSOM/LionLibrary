# 00 Overview

**Scope:** what LionLibrary is, who uses it, its status, stack, what each screen does and where things live in the repo.
**Read this when:** you are new to the project or need a one-page orientation before reading anything else.

## What it is

LionLibrary organizes and plays a user's own local movies, TV shows and anime on Android. It discovers
files through the Storage Access Framework (SAF), identifies them with [TMDB](05-config-and-env.md#secrets-handling),
and stores metadata and artwork locally. Browsing and local playback work offline after a scan.
Identification, key verification, artwork downloads, Letterboxd ratings and online skip times need the network.

The app does not contain or stream media. Users provide every file. There is no account, analytics or cloud sync.

**Users:** the owner (daily use on a vivo X300 phone and a Galaxy Tab S8 Ultra tablet), plus a friend's
SD-card library used as a test layout. Public distribution is planned but gated (see [modules/release.md](modules/release.md)).

## Facts at a glance

| Property | Value (source of truth) |
| --- | --- |
| Package | `com.singam.lionlibrary` (`app/build.gradle.kts`) |
| Version | `2.1.0`, version code `3` (`app/build.gradle.kts`) |
| SDK | min 24, compile and target 37 |
| Modules | one Gradle module, `:app` (`settings.gradle.kts`) |
| Entry points | `LionLibraryApp.kt` (Koin, Coil, VLC prewarm), `MainActivity.kt` (NavHost, auto-scan) |
| Database | Room `media_library_db`, schema **15** (`data/local/db/MediaDatabase.kt`) |
| Library roots | exactly two: Movies and Shows (Shows holds TV and anime) |
| UI | Kotlin, Jetpack Compose Material 3, MVI, dark-only theme with orange accent, bundled Inter font |
| Playback | Media3 ExoPlayer and libVLC, plus handoff to an external player |
| Data / network | Room, DataStore, Retrofit 3 + OkHttp 5, kotlinx.serialization, Coil 3 |
| DI | Koin; Room uses KSP |
| Licence | MIT (`LICENSE`); third-party notices in `NOTICE.md` |

Exact library versions: `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`.
Do not copy version numbers into docs; read the catalog.

## What the user sees

| Area | Behaviour |
| --- | --- |
| First launch | Home opens directly. The two folder pickers and the custom TMDB key field live in Settings |
| Home | Hero carousel, Jump Back In, Movies / TV / Anime and genre shelves (alphabetical; header arrow opens Library filtered), Recently added; skeletons while loading; long press lifts a poster into a preview with Mark as watched, watchlist and confirmed delete |
| Library | Adaptive grid that scrolls as one page with heading, search and filter dropdowns (type, sort, watch status, multi-select genre, exact year, watchlist); unmatched files show as Local file |
| Details | Poster flight from the card (phone upright), banner hero elsewhere, seasons and episodes, resume, ratings, watchlist, Related row; a page scrolled past half its hero shrinks into its card on Back |
| Settings | TMDB key, Movies/Shows folders, playback overrides, Online skip times, Show chapters in seekbar, Appearance (Poster animation, Blurred background in details screen), Scan Library, history, About and licences |
| Player | One gesture layer (tap, double tap, hold for 2x, drag seek, brightness left / volume right, episodes swipe), seek bar with chapters, tracks, next/previous, auto-next, auto-skip recap/intro/credits |
| Navigation | Floating labelled bar (Home, Library, Settings) on phones and tablets; Library owns search |

Deep dives: [modules/ui-design.md](modules/ui-design.md), [modules/player.md](modules/player.md),
[modules/navigation-and-state.md](modules/navigation-and-state.md).

## Repo layout

| Path | Contents |
| --- | --- |
| `app/src/main/java/com/singam/lionlibrary/` | all app code; packages `data/`, `domain/`, `presentation/`, `di/`, `ui/theme/`, `util/` (map in [02-architecture.md](02-architecture.md)) |
| `app/src/main/res/values/` | strings split by feature (`player_strings.xml`, `skip_strings.xml`, `ui_strings.xml`, ...) |
| `app/src/main/assets/` | `THIRD_PARTY_NOTICES.md` and licence texts shipped in the APK |
| `app/src/main/baseline-prof.txt` | hand-written baseline profile |
| `app/schemas/` | exported Room schemas (6..15; the `com.example.mediahub` folder is the pre-rename history 1..6) |
| `app/src/test/` | JVM and Robolectric tests; shared fakes in `testing/Fakes.kt` |
| `app/src/androidTest/` | instrumented tests (Room migrations, SAF, players, UI) and playback fixtures |
| `scripts/` | `check_android_patterns.py`, `verify_schema_upgrades.py`, `verify_release_apk.py` |
| `.github/workflows/android.yml` | CI |
| `docs/PRIVACY.md` | public privacy statement that ships with the app |
| `README.md`, `NOTICE.md`, `LICENSE` | public intro, notices, licence |
| `Screenshots/` | README screenshots |
| `.impeccable/design.json` | Nuvio reference tokens for a design tool (see [modules/nuvio-reference.md](modules/nuvio-reference.md)) |
| `References/` | this private documentation set; **gitignored entirely** (also holds the keystore and private folder lists) |
| `AGENTS.md`, `CLAUDE.md` | agent entry point; also gitignored |

Settings labels reviewed 2026-11-30. TMDB setup reviewed 2026-11-29. Other overview content last verified 2026-11-23.
