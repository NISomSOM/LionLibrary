# Module: scanner

**Scope:** folder traversal, classification, filename parsing, TMDB matching and the scan coordinator.
**Read this when:** you touch anything in `data/scanner/`, change how files become library rows, or debug missing, duplicated or misidentified titles.

Code: `app/src/main/java/com/singam/lionlibrary/data/scanner/` and `domain/usecase/ScanCoordinator.kt`,
`ScanLibraryUseCase.kt`. Artwork and repair: [metadata-and-artwork.md](metadata-and-artwork.md).
Missing-file cleanup: [storage-and-deletion.md](storage-and-deletion.md).

## Pipeline

SAF traversal → `MediaCandidate` → TMDB ranking → metadata and artwork → per-file codec probe → stable Room writes.
Videos: `mkv`, `mp4`, `avi`, `mov`, `m4v`, `webm`. Sidecars: `srt`, `vtt`, `ass`.

`AndroidMediaScanner.scan()` phases: settings check → `discoverCandidates` → `countFiles` → `loadIndex`
→ `processCandidates` (bounded concurrency, `BatchWriter`) → finish. Reconciliation runs first, inside
the scanner, before key validation.

## Real layouts (check every traversal or parser change)

[../LIBRARY_FOLDER_STRUCTURES.md](../LIBRARY_FOLDER_STRUCTURES.md) holds the owner's phone tree and a friend's
SD card (where Shows sits inside the Movies folder). `ScannerParityTest` runs the frozen
`LegacyFolderScanner` against the production `FolderClassifier` on those trees plus synthetic cases;
output must stay identical, including order. Keep the file's `tree` block headers (`id`, `root`) unchanged.
The file explains how to refresh the phone tree with `adb shell find`.

## Traversal (rewritten 2026-11-13, same results)

- `SafFolderLister` lists each folder with one projected query (id, name, MIME). It builds child URIs
  like `DocumentFile` did (`buildDocumentUriUsingTree` on the parent) and passes no sort order: stored
  identities and subtitle tie-breaks depend on both. `SafFolderListerTest` (emulator) compares them.
- It throws `FolderPermissionException` or `FolderUnavailableException` (null cursor, partial `EXTRA_LOADING`,
  provider error). The scanner maps both to `PERMISSION_REVOKED` before any write: no `COMPLETE`, no
  `last_scan_time` update, every row kept, Settings shows `scan_folder_unavailable`. A failure in any subfolder stops the scan.
- `FolderClassifier` holds the movie/show rules with no Android types. Subtitles are indexed once per
  folder; the first listed per basename wins (case-sensitive).
- `ScanIndex` reads media and episode rows once per scan (after reconciliation) to answer "known file?"
  and back-fill ranges/sidecars only where the stored field is empty. Batch flushes still read raw
  "local file" rows inside their transaction, since those can appear mid-scan.

## Movies root

- Files at the root: title/year from the filename.
- One video in a subfolder: prefer the folder name (filename if the parsed title is blank). Several videos: parse each filename.
- Descend into collection folders only if they hold no videos directly; `MAX_MOVIE_FOLDER_DEPTH = 4` (don't wander into a film's Subs tree).
- If Shows is nested inside Movies, exclude the Shows tree by SAF authority/document ID.
- Pair same-basename sidecars; keep separate file URIs even when metadata matches.

## Shows root (TV and anime)

- `parseShowFolderIdentity()` strips release noise and embedded seasons; the **outer folder is the identity**.
- Season folders: `Season N`, tokens like `S01`, `Special(s)` (season 0). Matching season folders for one identity merge.
- Loose videos count when no regular season folder exists (a lone Specials folder doesn't suppress them); embedded season or season 1.
- Wrappers without regular episodes: descend up to `MAX_SHOW_WRAPPER_DEPTH = 2`, keeping the outer identity.
- Extras (trailers, other(s), extras, featurettes, behind the scenes, deleted scenes, interviews, shorts, bonus, NC, NCOP, NCED) → season 0 with `extraTitle`, numbered after real specials, no TMDB episode metadata.
- Episode patterns: `S01E04`, `s2e15`, `S01P02`, `2x04`, dash absolute numbers with version suffixes, trailing absolute numbers, combined ranges. Safe integer parsing and a 1,000-element range cap.
- Combined files become one episode with first/end numbers (one URI, unique constraint kept).
- Loose files directly in Shows become unidentified with a folder-placement reason; never guess a show from them.

## Matching

`TmdbMatcher` scores canonical and original titles with Jaro-Winkler plus year. It merges the first three
API results with the three best text matches (max six), deduplicated, and checks their alternative
titles even when one is already confident (Romaji and English aliases). `selectConfidentMatch()` needs
confidence ≥ **0.80**. Matching year and uncapped similarity break capped ties (Michael 2026 beats Michael
1924 and Michael Crunch 2026); genuinely equal candidates stay Local file. Alias transport failures may
fall back to strong direct evidence; auth and server errors are reported. `Locale.ROOT` for normalisation.

Anime: TMDB genre 16 plus Japanese origin/language. Anime swaps Animation for Anime so it never appears
on the Animation shelf; western animation keeps Animation. Anime films stay `MOVIE` with an Anime tag.

Network: all matcher/scanner calls use `retryTmdb` (`data/remote/TmdbRetry.kt`) with
`TmdbRetryPolicy.Details` or `.Matcher`: up to five attempts for 429/5xx/I/O, backoff from 2 s; other
codes and cancellation throw at once. Shared TMDB cooldown: `TmdbRateLimit.kt`.
Concurrency: `flatMapMerge` **8**, show/movie/season locks via `KeyedMutex` (entries removed on release).
Writes flush in batches of **20**, including on cancellation (`NonCancellable`).

Known identified files skip identification; fully known shows skip matching. Missing-artwork recovery
still runs before `COMPLETE`. Unidentified rows keep parsed year, source title/season/episode/range,
subtitles and engine for later retries. Fatal auth/connectivity errors stop workers, flush, and never emit `COMPLETE`.

## Coordinator

`AndroidScanCoordinator` is an app-lifetime Koin singleton with a supervisor scope (not WorkManager):
leaving Settings doesn't cancel it; process death does.
- Synchronised start/cancel/finalise plus an atomic guard reject overlaps.
- `StateFlow<ScanRunState>`: active, progress, trigger, retained summary.
- Events: `SharedFlow`, buffer 256, `DROP_OLDEST`; transient, not an audit log.
- Summary: matched/unidentified/skipped/failed, finish time, `ScanOutcome`, `wasRunning`; checkpoint every 20 items.
- Startup turns a persisted running marker into INTERRUPTED; it doesn't resume the exact queue.
- Auto-scan: once per process with a key, at least one root and validated internet.

Codec probe (`CodecCapabilityChecker`): see [player.md](player.md).

Tests: `FileNameParserTest`, `FileNameParserBoundaryTest`, `FolderClassifierTest`, `TmdbMatcherTest`,
`MatchRankingTest`, `ScanIndexTest`, `ScannerParityTest`, `TmdbRetryTest`, `KeyedMutexTest`;
instrumented `SafFolderListerTest`, `ScanCoordinatorIntegrationTest`.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: instrumented scanner tests (not run).
