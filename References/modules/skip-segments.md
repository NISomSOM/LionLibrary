# Module: skip segments

**Scope:** recap, intro and credits segments: chapter labels, online providers, eligibility and alignment rules, networking, and the auto-skip button.
**Read this when:** you change skip detection, the skip button, TheIntroDB/SkipDB calls, or debug a skip that fires too early, late or not at all.

Code: `domain/model/SkipSegment.kt`, `domain/model/SkipSegmentPolicy.kt`, `domain/usecase/SkipSegmentSession.kt`,
`data/repository/OnlineSkipSegmentRepository.kt`, `data/remote/SkipTimeDataSources.kt`, `data/remote/ProviderRequestGate.kt`,
`data/remote/api/SkipTimesApiServices.kt`, `data/remote/dto/SkipTimesDto.kt`, `data/mapper/SkipSegmentMappers.kt`,
`presentation/player/PlayerSkipButton.kt`; strings in `res/values/skip_strings.xml`.

## History

- 2026-10-23 scope: buttons only, setting "Online skip times" (`online_skip_times`, default on), chapters → TheIntroDB v4 → SkipDB, session memory only, no Room data.
- **2026-11-22 (uncommitted): auto-skip after 4 s, and the RECAP type.** Tapping the picture cancels the current countdown.

## Sources and priority

Per type (RECAP, INTRO, CREDITS), use named file chapters first, then a verified local INTRO, followed by duration-matched TheIntroDB and SkipDB candidates and finally approximate candidates.

- **Chapters:** Media3 attaches MKV, MP4 QuickTime and Nero `chpl` chapters to each track's `Format.metadata`
  (`androidx.media3.extractor.metadata.Chapter`); Exo maps them in `onTracksChanged`. libVLC reads
  `getChapters(-1)` once per file after it becomes seekable, on the session's own player. No second player or engine switch. `EngineState` carries `chapters` and `isSeekable`.
- **Labels:** Intro/Opening/OP and Credits/Ending/ED/Outro, case-insensitive, NFKC, numbered variants;
  Opening/OP outranks Intro; adjacent same-kind chapters merge; Recap/Previously (On) is RECAP (a label
  mixing recap with OP/ED words is ignored). "Preview", "Next", "Prologue" and generic "Chapter N"/"Scene N" make no segment.
- **Local intro:** `data/intro` schedules audio-only analysis after scanning for identified TV and anime episodes. Three different episodes must confirm a recurring opening before two audio anchors can locate that opening in another file. Named openings can seed the reference. When online times are enabled, a TheIntroDB hint can narrow the search. Media3 demuxes the audio and the bundled LibVLC handles Dolby tracks on devices without an Android decoder. Without a hint, analysis searches the first 150 seconds. Matches are stored privately against the URI, file size and last-modified time, and remain available offline. Analysis yields while the scanner or player is open.
- **Online:** `SkipSegmentSession` starts once a positive duration is known, never delays playback, asks
  only for types the chapters lack, cancels on file change, close or the switch going off, and revalidates
  once if the duration changes by more than 2 s. `OnlineSkipSegmentRepository` is a Koin factory per player;
  its session cache holds answers, misses and IMDb IDs (failures aren't cached). Combined-episode files,
  unidentified files and raw rows on the movie route that aren't identified movies have no online identity.
- SkipDB needs the IMDb ID from TMDB external IDs and uses the same [TMDB credential](../05-config-and-env.md#secrets-handling) as scanning.

## Eligibility and alignment

- TheIntroDB: `confidence` ≥ 0.5 with a `group_duration_ms`. Its 0–0 recap means none.
- SkipDB: `confidence` ≥ 0.5, `match == "exact"`, `adjusted == false`, finite `offset_ms` (= requested duration minus SkipDB's reference release).
- A reference release within 2 s of the file is used as is. One 2-120 s off is validated against its own
  length, carries `referenceDurationMs`, and `SkipSegmentPolicy.alignToChapters` (in `SkipSegmentSession.publish`,
  re-run as chapters arrive) snaps recap/intro ends and credits starts to the nearest file chapter edge
  within the window the gap allows (+2 s). Without an edge, a plausible interval remains available.
  A credits end at the reference end becomes the file end. A different-release interval retains
  its approximate flag after snapping. A gap over 120 s drops the candidate. Both provider
  requests include the measured file duration.
- Field mapping: `outro` = credits, `recap` = recap; preview and `intro_length_estimate_ms` are ignored.
- Validation: reject reversed, out-of-range and 0 sentinels; clamp ≤ 2 s end overshoot. Intro 5-300 s
  ending within min(25%, 10 min). Recap 3 s-5 min ending within min(25%, 10 min). Credits start in the final third and last ≤ 30 min.
- Why alignment: with `adjust=none` SkipDB still calls a release up to about 15 s off "exact" and only
  reports the gap in `offset_ms`; TheIntroDB keeps one group per episode regardless of duration. Checked
  frame by frame on Young Sheldon S05 BluRay (12-64 s longer than the references): raw times were 1-3 s
  early for recap/intro ends and 6-8 s early for credits, while generic chapter edges sat 0.2-1.6 s after
  the real recap/intro ends and about 3 s after the real credits start (S05E01: recap 0-40.54 s, intro 190-210.5 s, credits from 1255.13 s).

## Networking

Qualified `skipTimesClient` and Retrofits built with `newBuilder()`: 8 s call timeout, no cache,
`LionLibrary/<version> Android` User-Agent, one retry for I/O/5xx, and a per-provider `ProviderRequestGate`
(350 / 500 ms spacing; `Retry-After` or TheIntroDB's reset header sets a 2 s-10 min cooldown; fail fast while cooling).
Last checked limits (2026-10-24): TheIntroDB `/media` 30 per 10 s; SkipDB reads 120 per minute.
Koin qualifiers must be declared above `networkModule` ([../07-gotchas.md](../07-gotchas.md)).
Field names were checked against TheIntroDB's OpenAPI 4.0.0 and SkipDB's docs on 2026-10-24.

## Button and auto-skip

- `PlayerSkipButton`: 48 dp, accent colour, string resources and a content description; sits bottom-end
  above the footer and stays while controls hide; hidden under the pause card.
- Auto-skip *(uncommitted)*: after 4 s of playback the segment skips itself; the countdown fills the pill
  (JioHotstar style); a tap skips at once. The countdown runs only while playing, unlocked, with no panel and no pause card.
- Each segment auto-skips at most once per file. A picture tap while counting or a completed skip
  leaves a plain manual button. A seek into a segment gives it a fresh countdown once the seek
  settles and playback runs, unless the countdown was previously dismissed or used.
  Approximate provider timings use the same rules.
- A skip uses `seek()` and keeps a paused viewer paused.
- **Terminal credits** (open-ended or ending within 2 s of the end) never seek to the end: they pause,
  set ended, `save(true)` and go through the same guarded `advanceAfterCompletion` as ENDED, exactly once.
  The player closes after a terminal skip when no next episode exists. Episodes save completion
  as soon as playback reaches detected credits, including if the viewer cancels the skip
  ([player.md](player.md)).

Privacy wording for these lookups is in `docs/PRIVACY.md`; licence and terms gates in [release.md](release.md)
(TheIntroDB terms still unconfirmed).

Tests: `SkipSegmentPolicyTest`, `SkipSegmentSessionTest`, `SkipSegmentMappersTest`, `SkipTimesHttpTest`,
`OnlineSkipSegmentRepositoryTest`, `ProviderRequestGateTest`, `NetworkModuleTest`.

TMDB credential path reviewed 2026-11-29. Last device verification: 2026-11-27 on the vivo X300 with Young Sheldon S06E20. Recap skipped during
playback, and intro and credits skipped after seeking into their ranges. Completion before 95%
is covered by a ViewModel test.
