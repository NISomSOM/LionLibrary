# Module: player

**Scope:** the playback core: routes and targets, engines and session ownership, progress saving, lifecycle and audio focus, libVLC contracts, track defaults and external playback.
**Read this when:** you change `PlayerViewModel`, an engine, `RoomPlaybackRepository`, progress or auto-next, tracks, or external playback. For gestures and on-screen controls see [player-ui.md](player-ui.md); for skip segments see [skip-segments.md](skip-segments.md).

Code: `app/src/main/java/com/singam/lionlibrary/presentation/player/` (`PlayerViewModel.kt`, `PlayerScreen.kt`,
`PlayerTrackDefaults.kt`, `PlayerProgressPolicy.kt`, `ExternalPlaybackRouter.kt`) and `presentation/player/engine/`
(`LionPlayerEngine.kt`, `ExoPlayerEngine.kt`, `LibVlcPlayerEngine.kt`, `LibVlcProvider.kt`, `PlayerEngineFactory.kt`,
`PlaybackAudioFocus.kt`, `TrackLanguageMatcher.kt`, `SavedTrackMatcher.kt`, `PendingPlayback.kt`, `DelayedTextRenderer.kt`, `SubtitleLayout.kt`);
`data/repository/RoomPlaybackRepository.kt`; `domain/usecase/OrderedProgressWriter.kt`; `data/scanner/CodecCapabilityChecker.kt`.

## Routes and targets

`PlayerRoute(mediaType: MediaType, mediaId: Long)`. For `MOVIE` the ID is a media row; for `TV_SHOW`/`ANIME`
it is an **episode** row. Never swap show and episode IDs. Raw local files use the movie route even if
stored as ANIME/TV_SHOW. The ViewModel also accepts a legacy type name. ProGuard keeps `MediaType` constants.

`PlayerViewModel` depends on the domain `PlaybackRepository` (`target`, `adjacent`, `progress`, `episodes`,
`showProgress`, `save`), the engine factory, settings and the audio-focus adapter, never DAOs.
`PlaybackTarget` carries file identity, subtitles, engine, type and episode range.

## Engines

- `LionPlayerEngine` abstracts state, play/pause/seek, tracks, view attachment and release. Media
  preparation suspends so SAF/subtitle I/O runs off the main thread. Both engines use `SurfaceView`
  (direct video/HDR). The engine is private to the ViewModel; `PlayerRoot` binds the surface via `attachVideoSurface`.
- `setMedia(uri, subtitleUri, startPositionMs)` opens at the resume point (Exo `setMediaItem(item, startMs)`,
  VLC `:start-time=` in seconds with `Locale.US`). Don't seek after loading: it played a moment of the start and cut audio. *(uncommitted, 2026-11-22)*
- Exo prefers platform decoders with decoder fallback; the extension-renderer flag doesn't bundle FFmpeg.
  Exo uses movie `AudioAttributes`. Buffering with `playWhenReady` is reported as playing.
- Engine choice: `CodecCapabilityChecker` probes each file at scan time (Media3 Inspector, renderer
  capability checks; cache key includes codec profile, resolution, frame rate, HDR). AC3/EAC3/DTS/TrueHD
  families, probe failure or a 5 s timeout → LIBVLC; otherwise EXOPLAYER. Force libVLC overrides it.

## Transitions and sessions

Transitions are serialised (mutex and guard): capture the old file's progress, stop/join observers and the
ticker, release its engine, create the selected engine for the new file. The UI's session key recreates
the surface. Incomplete progress resumes; track defaults and recovery reset per file. Each file resolves
its own engine (never pin the first episode's engine). Next/previous/retry and automatic transitions never overlap.

## Progress

- `PlaybackSnapshot` captures IDs, position, duration, ended flag and time **before any suspension**.
  FIFO writes (`OrderedProgressWriter`, app scope) continue if the caller is cancelled and never consult a later "current episode".
- Not durable across sudden process death before a queued write reaches Room.
- Completed = explicit ENDED, ≥ 95% of a known duration, or an episode reaching detected credits
  during playback. Reaching credits saves completion immediately and leaves playback running. It
  stays complete for that player session even if the viewer goes back. ENDED stores position 0.
  Periodic saves run about every 8 s while playing, plus pause, transition and clear saves.
  An untouched file saves nothing. If the engine briefly reports no duration, progress uses the last
  known duration for that playback session (`PlayerProgressPolicy`).
- Completion is queued **before ENDED is shown** to UI/lifecycle, so an exit can't overwrite it with an incomplete snapshot. Final saves capture before release.
- Auto-next waits for the completion write and picks the next local episode in season/episode order
  after a combined file's end. Nothing next (movie or final episode): abandon audio focus and close (`PlayerEvent.NavigateBack`).
- Position is a separate `positionMs` flow, not part of `PlayerState`; `seekRevision` restarts the pause-card wait.

## Lifecycle and audio focus

Focus loss, noisy output and a hidden activity pause and save. Android's mini player keeps the
same visible video surface and media session when playback enters picture-in-picture. The full
player's Minimize button enters this mode, and going Home while a video is playing can enter it
automatically. Android 12 and higher provides pinch resizing and the tapped window's close and
full-screen controls. Lifecycle-paused state stops a newly prepared file from auto-playing; a
manual play clears it. Only `LOSS`/`LOSS_TRANSIENT` pause; a duck
request lowers volume (`setWillPauseWhenDucked(false)`) *(uncommitted)*. No resume on focus gain (owner
rejected it). Keep the screen on while playing, both engines; release it on pause. Track failures get one
default-selection recovery per file (reloading at the old position); other failures show Retry/external/Back.

## libVLC contracts (don't break)

- For SAF URIs keep the `ParcelFileDescriptor` open while VLC uses its fd; close only on replace/release. Reloading on the same fd needs `Os.lseek(fd, 0)`.
- Defer loading/play until the surface-created callback. Keep queued play/pause intent; apply early or
  paused seeks once seekable; never drop a resume position on a timer. Reattaching a surface keeps intent and position.
- Prepare SAF input and sidecars on IO with cancellation/stale-generation cleanup. Copy subtitles to owned files and add a Media slave **path** (not a `file://` URI) before playback.
- Hardware decoding with software fallback and late-frame catch-up. Read native diagnostics on demand only.
- `LibVlcProvider` shares one instance per subtitle style. VLC's FreeType renderer inherits its font
  options from the instance. Release per-session players and reuse the matching instance across files.
- Before constructing either instance, the provider sets `FONTCONFIG_FILE`/`FONTCONFIG_PATH` to a
  private configuration with only Roboto (with a Droid Sans copy fallback) and bundled Arimo Bold.
  The existing background prewarm creates the movie/TV instance and builds the shared font cache.
  The anime instance is created on first use on IO. Both use the same cache and setup lock. Keep the
  system font tree out of Fontconfig.
- VLC renders onto a separate subtitle surface on its Android video output. The player adjusts the surface for size and position.
- Background: VLC checkpoints the playback time and track choices, stops the old input, and detaches
  views. When the new surface is ready, it opens fresh at that position with start-paused and queues
  Play until preroll has completed. It retains the SAF descriptor and the copied sidecar.
- VLC coalesces rapid seeks for 120 ms. The ViewModel holds the requested seek position until a plausible
  native position arrives, and saves the last confirmed position. Rates and delays are only reapplied
  when they differ. VLC uses a 300 ms local-file buffer to reduce silence on speed transitions.
- A player-scoped platform MediaSession handles headphone buttons through the same actions as on-screen
  controls, stays active while the visible player is paused, and deactivates on lifecycle pause.

## Tracks

Movies/TV prefer English audio and English subtitles; anime prefers Japanese audio and English subtitles
(anime films use their Anime genre marker). `TrackLanguageMatcher` handles ISO codes, decorated labels,
abbreviations and Japanese labels. Subtitles: full-dialogue English before signs/songs, then other full
dialogue, then the first track. `PlayerTrackDefaults`: a remembered title choice first, then language
rules; manual choices and Subtitles Off are never overridden; defaults apply once per file when tracks arrive.
The preferred audio language is set before playback (`preferredAudioLanguage`), the engine's choice is kept
when it already fits, and the playing track is never re-selected (it caused a start-up dropout) *(uncommitted)*.
Exo fallback names "Audio Track N"/"Subtitle Track N" stay English so saved labels still match.

## External playback

Force external player routes Home/Details play actions through `ExternalPlaybackRouter`, falling back to
in-app playback if no intent can be built. Settings disables force-VLC while force-external is on. The
in-player action pauses and sends `ACTION_VIEW` with read permission; it navigates back only after a
successful launch. No resume position is passed and no progress comes back (by decision).

Tests: `PlayerViewModelTest`, `PlayerCollaboratorsTest`, `PendingPlaybackTest`, `SavedTrackMatcherTest`,
`OrderedProgressWriterTest`, `PlaybackSnapshotTest`, `WatchProgressPolicyTest`; instrumented
`NativePlayerIntegrationTest`, `PlayerSessionIntegrationTest`.

Last verified: 2026-12-01 on an API 35 emulator for both subtitle styles, both engines and VLC's
background font cache creation. Vivo X300 playback was last verified on 2026-11-24 with Young
Sheldon S06E08–E10. UNVERIFIED: the new subtitle styles on the vivo X300 and tablet, and physical
Bluetooth playback.
