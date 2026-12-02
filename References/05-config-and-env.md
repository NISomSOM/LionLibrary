# 05 Config and environment

**Scope:** every environment variable, every stored setting, the external services the app talks to, backup rules, permissions and how secrets are handled.
**Read this when:** you add or change a setting, touch networking or backup, need release signing, or must reason about what data leaves the device.

## Environment variables

None are needed for a debug build. Release signing turns on only when **all four** are set
(read in `app/build.gradle.kts`); otherwise `assembleRelease` makes an unsigned validation APK.

| Variable | Meaning | Example (dummy) |
| --- | --- | --- |
| `LIONLIBRARY_KEYSTORE` | Path to the production keystore | `C:\keys\example.jks` |
| `LIONLIBRARY_STORE_PASSWORD` | Keystore password | `changeme` |
| `LIONLIBRARY_KEY_ALIAS` | Key alias | `example-alias` |
| `LIONLIBRARY_KEY_PASSWORD` | Key password | `changeme` |

Build-machine variables: `JAVA_HOME` (JDK 21) and optionally `GRADLE_USER_HOME` ([01-setup-and-commands.md](01-setup-and-commands.md)).

Gradle reads `LIONLIBRARY_TMDB_API_KEY` from the environment first, then from the root `.env` file.
Use one `LIONLIBRARY_TMDB_API_KEY=` assignment with the unquoted, 32-character hexadecimal v3 API key.
`.env` is gitignored. Debug and release builds both embed the configured key, which can be recovered
from the APK. Either build requires a custom key when this value is absent. A clean install of a build
with a bundled key can scan as soon as a library folder is selected.

## Secrets handling

- The keystore lives at `References/keystore` (private, gitignored). Never commit it, never generate a
  replacement production key; upgrades need the same signing identity.
- A custom TMDB key is stored only on the device (`lionlibrary_settings`, excluded from backup).
  It takes precedence over the bundled key. Removing it in Settings restores the bundled key if
  available. Debug HTTP logs redact `api_key`; release builds log no HTTP.
- Keep keys out of screenshots, reports, exception text and repository files.
- `.gitignore` also ignores `*.jks`, `*.keystore`, `local.properties`, `google-services.json`.

## Stored settings (DataStore)

Keys are in `data/local/preferences/PreferencesKeys.kt`; access goes through `PreferencesManager`
(reads fall back to defaults on `IOException`). Two stores; never open a second instance of either file.

| Store / key | Meaning | Default |
| --- | --- | --- |
| `lionlibrary_settings` (device-only, not backed up) | | |
| `tmdb_api_key`, `key_verified` | Custom TMDB key and the verification status saved with it | empty, false |
| `movies_folder_uri`, `shows_folder_uri` | Selected SAF tree URIs | `""` = unset |
| `setup_dismissed` | Legacy onboarding flag, kept but unused | |
| `last_scan_time` | Last successful scan | |
| `scan_summary` | Serialized counts, `ScanOutcome` (by name; unknown names read as none) and running marker | |
| `lionlibrary_playback` (portable, backed up) | | |
| `force_libvlc`, `force_external_player` | Playback overrides | false |
| `online_skip_times` | TheIntroDB/SkipDB lookups | **true** |
| `poster_transitions` | Poster flight (switch disabled and shown off on tablets; saved value still applies on phones) | **true** |
| `details_blur` | Blurred ambient backdrop on Details | **true** |
| `show_chapters` | Chapter marks/name on the seek bar (display only) | **true** |
| `portable_preferences_migrated` | One-time copy of the legacy overrides from the device store | |

Auto-skip has no setting. Track choices are remembered by `DataStoreTrackPreferenceRepository`.

## External services

| Service | Used for | Endpoint (`util/Constants.kt` etc.) | Sends |
| --- | --- | --- | --- |
| TMDB API | Key check, search, details, seasons, images, alternative titles, external IDs | `https://api.themoviedb.org/3/` with `api_key` query | search titles, IDs, the active TMDB key |
| TMDB images | Artwork downloads into private storage | `https://image.tmdb.org/t/p/{w500,w780,w1280,original}` | |
| Letterboxd | Movie rating (scraped, cached 7 days) and link | `https://letterboxd.com/tmdb/{tmdbId}/` | TMDB ID |
| TheIntroDB | Recap/intro/credits times while playing | `https://api.theintrodb.org/v4/` (keyless) | TMDB ID, season/episode, duration ms |
| SkipDB | Fallback for segments TheIntroDB lacks; needs an active TMDB key for the IMDb ID | `https://api.skipdb.tv/` (keyless) | IMDb ID, season/episode, duration s |

All send a `LionLibrary/<version> Android` User-Agent. No file names, paths or device IDs are sent.
Skip answers live in memory for one player session only. Nothing is requested at scan time or for
upcoming episodes. Rate limits and gates: [modules/skip-segments.md](modules/skip-segments.md),
[modules/scanner.md](modules/scanner.md). Public wording of all this: `docs/PRIVACY.md` (keep it in sync).

## Backup

`res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` include the Room database and
`datastore/lionlibrary_playback.preferences_pb` only. Keys, folder settings and grants, artwork and
`files/artwork_signatures.tsv` are excluded. A restored URI is not a restored permission: after a
restore the user re-picks folders and rescans. Don't widen backup silently.

## Permissions

`INTERNET`, `ACCESS_NETWORK_STATE`, and `READ_EXTERNAL_STORAGE` limited to API 32. No broad write
permission: library access is SAF; app downloads go to private storage. The manifest also sets
`android:enableOnBackInvokedCallback="true"` (predictive back, see [modules/transitions.md](modules/transitions.md)).

## Build configuration

- `gradle.properties`: `-Xmx4096m -XX:MaxMetaspaceSize=1g`, parallel builds, configuration cache on (local checks pass `--no-configuration-cache`).
- Release: R8 minify + resource shrink, `abiFilters` = `arm64-v8a` only; debug keeps every ABI. ProGuard keeps `MediaType`/`EngineType` constants. See [modules/release.md](modules/release.md).
- Room schema export: `app/schemas/` (`room.schemaLocation`); the androidTest source set adds it as assets for migration tests.

TMDB configuration reviewed 2026-12-03. Other configuration last verified 2026-11-23.
UNVERIFIED: release signing with the four variables.
