# 02 Architecture

**Scope:** layering, the package map, dependency injection and startup, and the main data flows.
**Read this when:** you need to know where code lives, how a request flows through the layers, or where to add something new.

All paths below are relative to `app/src/main/java/com/singam/lionlibrary/` unless they start with `app/`.

## Layer rule

One Gradle module, separated by packages: **presentation → domain ← data**. Data implements domain
contracts; domain does not depend on data or presentation. `di/` wires them together.
`scripts/check_android_patterns.py` enforces part of this (see [06-testing.md](06-testing.md)).

Known, accepted exceptions: `domain/usecase/LaunchPlayerUseCase.kt` exposes `Intent`/`Uri`, and the
player's presentation/engine boundary uses Android objects. Keep new business logic platform-free.
Why a single module: [08-decisions.md](08-decisions.md).

## Package map

| Package | Responsibility | Key files |
| --- | --- | --- |
| `domain/model/` | Media, episodes, seasons, history, queries, playback targets, scan results, skip segments, deletion policy | `MediaItem.kt`, `LibraryQuery.kt`, `PlaybackTarget.kt`, `ScanSummary.kt`, `OperationResult.kt`, `SkipSegmentPolicy.kt`, `DeletionSafety.kt`, `FolderGrantPolicy.kt`, `EngineType.kt` |
| `domain/repository/` | Contracts: media, watch progress, settings, playback, metadata, artwork, Letterboxd, deletion, folder access, skip segments, track preferences | one file per contract |
| `domain/usecase/` | Home content, scan coordination, ordered progress writes, skip session, related titles, mark watched | `GetHomeContentUseCase.kt`, `ScanCoordinator.kt`, `OrderedProgressWriter.kt`, `SkipSegmentSession.kt`, `RelatedMedia.kt` |
| `data/local/db/` | Room database, migrations, DAOs, entities | `MediaDatabase.kt`, `DatabaseMigrations.kt` |
| `data/local/preferences/` | DataStore keys and manager | `PreferencesKeys.kt`, `PreferencesManager.kt` |
| `data/remote/` | Retrofit APIs and DTOs (TMDB, skip-time providers), retry, rate limits, request gates, `Call.await()` | `api/TmdbApiService.kt`, `TmdbRetry.kt`, `ProviderRequestGate.kt`, `OkHttpAwait.kt` |
| `data/mapper/` | Entity/domain/DTO mapping, anime inference, skip-segment mapping | `MediaMappers.kt`, `SkipSegmentMappers.kt` |
| `data/repository/` | Room, DataStore, TMDB, Letterboxd, skip-time, deletion implementations | `RoomMediaRepository.kt`, `RoomPlaybackRepository.kt`, `TmdbMetadataRepository.kt`, `SafMediaDeletionRepository.kt` |
| `data/scanner/` | SAF traversal, classification, filename parsing, TMDB matching, artwork cache, codec probe, scan coordinator | see [modules/scanner.md](modules/scanner.md) |
| `data/storage/` | Missing-file reconciliation, deletion documents, mutation gate, SAF grant release | see [modules/storage-and-deletion.md](modules/storage-and-deletion.md) |
| `data/player/` | External `ACTION_VIEW` intent | `AndroidLaunchPlayerUseCase.kt` |
| `presentation/<screen>/` | Home, Library, Details, Settings, Player: Root/Screen/ViewModel | `HomeScreen.kt` + `HomeViewModel.kt`, etc. |
| `presentation/components/` | Shared composables (cards, shelves, previews, skeletons, dropdowns, artwork) | `MediaCard.kt`, `LongPressPreview.kt`, `Skeletons.kt`, `LocalArtwork.kt` |
| `presentation/navigation/` | Routes, NavHost, shared-element transitions, floating bar | `Routes.kt`, `LionLibraryNavHost.kt`, `SharedElements.kt`, `BottomNavBar.kt` |
| `presentation/player/` and `player/engine/` | Player UI, gestures, engines, audio focus, track matching | see [modules/player.md](modules/player.md) |
| `presentation/common/` | `UiText`, `DeletionPresenter` | |
| `di/` | Koin modules | `NetworkModule.kt`, `DatabaseModule.kt`, `DataModule.kt`, `DomainModule.kt`, `PresentationModule.kt` |
| `ui/theme/` | Theme, Inter font, type scale, design tokens, card edge, motion settings | `DesignTokens.kt`, `Type.kt`, `Theme.kt` |
| `util/` | Parser/matching constants, Jaro-Winkler, folder picker, `KeyedMutex`, `ImageFocus` | |

## Startup and DI

`LionLibraryApp` prewarms the shared VLC provider on a background thread, then starts Koin with the
five modules and provides Coil's image loader (25% memory cache, 2% disk cache, crossfade).

| Koin module | Provides |
| --- | --- |
| `NetworkModule` | OkHttp clients, serialization, TMDB service, qualified skip-time clients (qualifiers declared above the module, see [07-gotchas.md](07-gotchas.md)) |
| `DatabaseModule` | Room with `DatabaseMigrations.all`, DAOs |
| `DataModule` | Repositories, scanner, singleton scan coordinator, external intent builder, `SafFolderAccessRepository`; `OnlineSkipSegmentRepository` is a `factory` (one per player, holding that session's cache) |
| `DomainModule` | `GetHomeContentUseCase` only; ViewModels call repository contracts directly |
| `PresentationModule` | ViewModels, external playback router, engine factory, audio-focus adapter |

Use constructor injection. Call `koinViewModel()` only in Root composables.

`MainActivity` hosts a `SharedTransitionLayout` around `LionLibraryNavHost`, starts on Home and
attempts one auto-scan per process when a key, a root and validated internet exist.

## Main flows

**Scan:** Settings or launch → `ScanCoordinator` (`AndroidScanCoordinator`, app-lifetime singleton) →
`ScanLibraryUseCase` → `AndroidMediaScanner`: reconcile missing files → list folders (`SafFolderLister`)
→ classify (`FolderClassifier`, `FileNameParser`) → match (`TmdbMatcher`) → metadata and artwork
(`ImageCacheManager`) → codec probe → batched Room writes. Details: [modules/scanner.md](modules/scanner.md).

**Browse:** Room DAOs → repositories (`Flow`) → ViewModel `StateFlow` (`WhileSubscribed(5_000)`) →
Root → Screen. Details: [modules/navigation-and-state.md](modules/navigation-and-state.md).

**Play:** `PlayerRoute(mediaType, mediaId)` → `PlayerViewModel` → `PlaybackRepository.target` →
`PlayerEngineFactory` picks Exo or VLC → progress snapshots → `OrderedProgressWriter` → Room.
Details: [modules/player.md](modules/player.md).

**Delete:** long press → `DeletionPresenter` → `SafMediaDeletionRepository` preview token → confirm →
one `DocumentsContract.deleteDocument` → reconciliation. Details: [modules/storage-and-deletion.md](modules/storage-and-deletion.md).

## Adding things

- A persisted field: entity, domain model, DTO mapping in `MediaMappers.kt`, schema bump and migration, queries, preservation tests ([modules/database.md](modules/database.md)).
- A screen: State/Action/Event, ViewModel with `SavedStateHandle`, Root/Screen split, typed route, Koin binding, strings, previews ([04-conventions.md](04-conventions.md)).

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: none.
