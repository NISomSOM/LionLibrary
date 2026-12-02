# 03 Domain glossary

**Scope:** project-specific terms, the names the owner uses for UI pieces, and the code names behind them.
**Read this when:** a request, doc or test uses a term you don't recognise, or you need the code name for something the owner describes.

## Library and media

| Term | Meaning | Code |
| --- | --- | --- |
| Movies root, Shows root | The only two folders the user picks. Shows holds TV and anime series | `movies_folder_uri`, `shows_folder_uri` |
| Anime | Not a folder. Inferred from TMDB: Animation genre (16) plus Japanese origin/language. Anime films stay `MOVIE` but carry an Anime genre tag and show in both Movies and Anime | `MediaMappers.kt`, `storedGenresForDisplay` |
| `MediaType` | `MOVIE`, `TV_SHOW`, `ANIME` | `domain/model/MediaType.kt` |
| `MediaFilter` | `ALL`, `MOVIES`, `TV_SHOWS`, `ANIME` | `domain/model/MediaFilter.kt` |
| Local file / raw row / unidentified row | A file with no confident TMDB match. Visible and playable in Library, labelled Local file; keeps its parsed title, year, season, episode for later retries | `identificationFailure`, `source*` columns |
| Combined episode | One file holding several episodes (e.g. `S01E01-E02`). Stored as one episode with `episodeNumber`..`episodeEndNumber`; indivisible for deletion and next-up | `EpisodeEntity.episodeEndNumber` |
| Sidecar | Subtitle next to a video with the same basename (`srt`, `vtt`, `ass`) | `FolderClassifier` |
| Wrapper folder | An extra folder level inside a show folder (e.g. a release-group folder) | `MAX_SHOW_WRAPPER_DEPTH = 2` |
| Collection folder | A Movies subfolder holding other movie folders, no videos directly | `MAX_MOVIE_FOLDER_DEPTH = 4` |
| Extras | Trailers, NCOP/NCED, featurettes and similar; mapped to season 0 with an `extraTitle` | `FolderClassifier` |
| Watchlist | Saved-for-later flag, independent of watched state | `media.isWatchlisted` |
| Jump Back In | Home's resume shelf: latest visible history row per title | `WatchProgressDao`, `JumpBackInCard.kt` |
| Next up | The episode after the last finished one (respecting combined ranges) | `NextUpEpisode.kt` |
| Scan / Scan Library | Full reconcile + identify + artwork pass, owned by the coordinator | `ScanCoordinator`, `AndroidMediaScanner` |
| Reconcile | Remove library rows for files proven missing from a fully readable root. Never deletes files | `LibraryReconciler` |
| Delete from device | The only path that deletes real files; exact-path confirmation | `SafMediaDeletionRepository` |
| Artwork signatures | Size/mtime records that let refreshes skip re-decoding unchanged images | `ArtworkSignatures`, `files/artwork_signatures.tsv` |

## Playback

| Term | Meaning | Code |
| --- | --- | --- |
| Engine | ExoPlayer or libVLC behind one interface. Chosen per file by the scan-time codec probe, or forced in Settings | `LionPlayerEngine`, `EngineType`, `CodecCapabilityChecker` |
| External player | Handoff via `ACTION_VIEW`; no progress comes back | `ExternalPlaybackRouter`, `AndroidLaunchPlayerUseCase` |
| `PlaybackTarget` | Resolved file identity, subtitles, engine, type and episode range | `domain/model/PlaybackTarget.kt` |
| `PlaybackSnapshot` | Progress captured before any suspension, written FIFO | `OrderedProgressWriter` |
| Skip segment | RECAP, INTRO or CREDITS time range | `SkipSegment.kt` |
| Online skip times | TheIntroDB then SkipDB lookups (Settings switch) | `online_skip_times`, `SkipSegmentSession` |
| Auto-skip | A segment skips itself after a 4 s countdown shown on the button | `PlayerSkipButton` |
| Terminal credits | Credits that run to (or within 2 s of) the end; skipping them completes the file | [modules/skip-segments.md](modules/skip-segments.md) |
| Pause card | "You're watching" overlay when paused with controls hidden | `PlayerPauseOverlay.kt`, `isPauseCardVisible` |
| Hold for 2x | Holding still plays at double speed until release | `PlayerGestures.kt` |
| Episodes sheet | In-player season/episode picker (shows only) | `PlayerEpisodesSheet.kt` |
| Level bars | Brightness/volume edge bars | `PlayerGestureFeedback.kt`, `PlayerLevelController` |

## UI and motion (owner's names)

| Term | Meaning | Code |
| --- | --- | --- |
| Hero / carousel | Home's rotating banner of titles | `HomeScreen.kt`, `HeroCarouselSelection.kt` |
| Shelf / row | Horizontal poster list on Home | `MediaShelf.kt` (`MediaRow`) |
| Poster flight / poster animation | The tapped poster flies to the Details hero (phone, portrait, setting on) | `SharedElements.kt`, `PosterMotion.kt` |
| Snappy | The chosen flight timing preset (260 ms open, 240 ms close) | `PosterTiming` |
| Body reveal | Details content arriving in three staggered groups | `BodyReveal`, `bodyRevealGroup` |
| Page shrink | Back from a Details page scrolled past half its hero shrinks the page into its card | `PageShrink.kt` |
| Banner hero | Backdrop-with-logo Details header used on tablets, landscape and with the setting off | `BannerHeroArtwork` |
| Pull stretch / rubber band | Pulling down at the top grows the hero | `HeroPull.kt` |
| Ambient backdrop / blurred background | Blurred tinted copy of the backdrop behind Details (Android 12+) | `DetailsAmbientBackdrop.kt`, `details_blur` |
| Long-press preview | Poster lifted out of its card with actions | `LongPressPreview.kt` |
| Floating bar | Bottom navigation capsule that narrows while scrolling | `BottomNavBar.kt`, `NavigationScrollConnection.kt` |
| Skeletons | Shimmer placeholders while loading | `Skeletons.kt` |
| Related row | Titles sharing genres, at the end of Details | `RelatedMedia.kt` |
| Nuvio | Reference app the UI is modelled on (inspiration only, GPL-3.0) | [modules/nuvio-reference.md](modules/nuvio-reference.md) |

## People and devices

| Name | Meaning |
| --- | --- |
| Owner | The developer and main user; makes all design decisions |
| vivo / the phone | vivo X300 (model V2515), the owner's daily phone and main test device |
| Tablet | Galaxy Tab S8 Ultra |
| Friend's library | SD-card layout recorded in `LIBRARY_FOLDER_STRUCTURES.md` |

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: none.
