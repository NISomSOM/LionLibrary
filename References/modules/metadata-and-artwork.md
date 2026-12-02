# Module: metadata and artwork

**Scope:** the private artwork store, TMDB key verification and artwork refresh, automatic artwork recovery, and Letterboxd ratings.
**Read this when:** you change artwork downloading, caching or rendering, TMDB repository code, or the Letterboxd rating.

Code: `data/scanner/ImageCacheManager.kt`, `data/scanner/ArtworkSignatures.kt`,
`data/repository/TmdbMetadataRepository.kt`, `data/repository/WebLetterboxdRepository.kt`,
`domain/repository/ArtworkRepository.kt`, `presentation/components/LocalArtwork.kt`
(all under `app/src/main/java/com/singam/lionlibrary/`).

## Artwork store

- Files live in `context.filesDir/posters/`, named like `movie_123_poster.jpg`, `tv_456_logo.png`, `tv_456_s1e3_still.jpg`.
- Sizes: posters w500, backdrops w1280, logos original, episode stills w780 with an original fallback. Only local episodes get stills.
- Publishing: per-filename mutex, unique temp file in the same folder, cancellation checks, sampled
  decode, rename. Empty, corrupt or non-image responses are rejected; temp files are cleaned up.
- Each publish bumps an `ArtworkRepository` revision so the UI reloads a replaced file at the same path.
- `isUsable` skips decoding only while size and mtime match a recorded successful decode
  (`ArtworkSignatures`: memory plus private `files/artwork_signatures.tsv`, written after each
  `refreshArtwork`). New, changed or unrecorded files get the full sampled decode; corrupt files are never recorded.
- Valid files are reused; refresh only fills what is missing.
- Orphan pruning checks media, episode and season references with a **48-hour grace period** for
  uncommitted transactions. It is not a size-capped cache.
- Coil's own caches (set in `LionLibraryApp`) only supplement this store.

## Rendering

`LocalArtwork` keys its fallback/load state to file signatures and keeps fallback and image slots
stable, so an unrelated publish never resets a loaded image or shows fallback text behind a
transparent logo. It tries local paths after decode failures. `ArtworkTitle` shows the title when a
logo is missing or corrupt. Never render from live TMDB URLs.

## TMDB repository

`TmdbMetadataRepository` runs on IO and maps expected failures to `DataError`. Key verification uses
TMDB's authentication endpoint; invalid keys are rejected; offline, Settings can save an unverified key
without claiming success. It only validates keys and refreshes artwork: `search`, `retry`, `identify`
and `checkAvailability` were removed on 2026-11-15 with the manual-repair UI. Show merging, history
remapping and raw-row cleanup live in the scanner and reconciler.

API surface (`data/remote/api/TmdbApiService.kt`): authentication, movie/TV search, movie details with
release dates, TV details with content ratings, season details, images, alternative titles, external IDs.
DTOs stay in `data/`; the UI sees mapped domain models.

Home and Details read saved credits and Letterboxd ratings from their normal media rows.
A foreground refresh prioritizes all featured titles and the active Details title, then
fills missing and stale metadata for the rest of the library. Movies use movie credits for
directors and cast. Series use creators and aggregate cast from TMDB. The seven-day refresh
keeps saved values available during network failures. The Room upgrade imports old credit
cache files before the first library query.

## Automatic artwork recovery

Runs on launch auto-scan and Scan Library, under the scan's cancellation and concurrency guard. It
updates only artwork columns on media, seasons and episodes, never titles, IDs, numbering, watchlist,
engines, subtitles or history. It reuses decodable local images, downloads missing ones, continues
past single failures and reports auth/connectivity failures. Missing remote season/still metadata stays
absent; episode UI falls back to show artwork without borrowing another episode's metadata.

## Letterboxd

Movies only, optional. `WebLetterboxdRepository` requests `https://letterboxd.com/tmdb/{tmdbId}/`, parses
the redirected page's rating meta/JSON-LD and stores rating and time for 7 days. A 404 caches "no
rating"; offline, server or blocked errors keep old data. The call is enqueued and awaited
(`Call.await()` in `data/remote/OkHttpAwait.kt`), so leaving Details cancels it. Details refreshes once per
ViewModel and gets the rating through its observed media row. Scraping breaks if Letterboxd changes its
markup; Details still works with only the link.

Tests: `ArtworkSignaturesTest`, `LetterboxdRatingParserTest`, `OkHttpAwaitTest`, `AnimeGenresTest`;
instrumented `ArtworkRecoveryIntegrationTest`.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: `ArtworkRecoveryIntegrationTest` (not run).
