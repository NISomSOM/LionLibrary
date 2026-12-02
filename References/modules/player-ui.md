# Module: player UI

**Scope:** the player's gestures, feedback, seek bar, top and footer controls, panels, episodes sheet, pause card and subtitle style, size and position.
**Read this when:** you change how the player looks or reacts to touch. Playback logic is in [player.md](player.md); skip buttons in [skip-segments.md](skip-segments.md).

Code: `app/src/main/java/com/singam/lionlibrary/presentation/player/`: `PlayerGestures.kt`, `PlayerGestureMath.kt`,
`PlayerGestureFeedback.kt`, `PlayerLevelController.kt`, `PlayerSeekBar.kt`, `PlayerBottomControls.kt`,
`PlayerControls.kt`, `PlayerPanels.kt`, `PlayerEpisodesSheet.kt`, `PlayerPauseOverlay.kt`, `PlayerInfoOverlay.kt`,
`PlayerFormatting.kt`; strings in `res/values/player_strings.xml`.

## Top controls

- Back and the device clock share the top-left edge. The clock uses `h:mmAM/PM` (for example, `9:05PM`)
  and updates at each minute tick and after changes to the device time or time zone.
- Info opens the playback information panel from the top right, beside external playback and lock.
  Its Video section shows codec, resolution and frame rate.
  When locked, the controls show only the unlock button in its usual corner.

## Gestures (one handler: `Modifier.playerGestures`)

| Gesture | Effect |
| --- | --- |
| Tap | Toggle controls (a centre tap waits the double-tap timeout) |
| Double tap left / right third | −10 s / +10 s |
| Double tap centre third | Pause/resume with a Paused/Playing label |
| Hold still (long-press timeout) | 2x speed until release; only playing, unlocked, no failure; never from a moving finger; the chosen speed returns on release, a speed picked while held applies on release |
| Horizontal drag | Seek 60 / 90 / 120 s per screen width for files < 30 min / < 60 min / longer |
| Vertical drag (needs a 1.5x vertical lead) | **Brightness on the left third, volume on the right third** |
| Drag up in the centre third (12% of height), shows only | Open the episodes sheet *(uncommitted)* |

- Locked: taps only. Drags starting in system gesture insets (≥ 24 dp each edge) are ignored.
- A swipe right after a tap is its own gesture; a flick that lifts before moving is not a tap.
- `PlayerLevelController` (created in `PlayerRoot`) owns window brightness and media volume; `PlayerRoot` restores brightness on exit.
  **Max brightness in player** in Settings > Playback sets window brightness to maximum once on entry (default off).
- Feedback: slim 4 dp edge bars with percentage and icon at the edge **opposite** the finger; seek offset/target, ±10 s and "2× speed" as shadowed text near the top.
- Haptics: double-tap seek, hold start, chapter crossings while scrubbing.
- Pure maths and thresholds live in `PlayerGestureMath` (tested in `PlayerGestureMathTest`).

## Seek bar and footer

- `PlayerSeekBar`: thumbless 6 dp track growing to 10 dp while pressed, 48 dp touch target, chapter
  notches and the current chapter name (trimmed) above; position read in draw; `SetProgress` semantics.
  Turning off **Show chapters in seekbar** hides chapter marks, names and ticks. Skip buttons still use chapters.
- Footer: compact outlined pill, 12/16 sp labels, 16 dp icons, 48 dp targets; elapsed/total times at the bar's ends; +90s, Subs, Audio, and **Episodes** for shows *(uncommitted)*. Don't add Fit/Speed/Sources controls from the reference app.
- 4 dp between the show name and the episode line *(uncommitted)*.

## Panels and sheets

- Audio/subtitle options are a right-edge side sheet (max 400 dp) with a gradient scrim (owner: right side only).
- Back closes any open panel before leaving the player *(uncommitted)*.
- **Episodes sheet** (`PlayerPanel.EPISODES`, shows only; movies are refused in the ViewModel): title and
  season tabs in one row, then a `LazyRow` of the season's episodes (still, progress bar, Now playing
  badge, S/E · runtime, two-line synopsis), opened on and scrolled to the playing episode. Playback keeps
  going behind a light scrim. Drag down, close, scrim tap or Back closes it. Data: `PlaybackRepository.episodes`
  and `showProgress`, collected per show and kept across episode changes. Picking an episode saves the
  current one and opens it like next/previous; picking the playing one just closes the sheet *(uncommitted)*.

## Pause card

`PlayerState.isPauseCardVisible` (paused, READY, controls hidden, unlocked, no panel/failure, known
duration) shows "You're watching" with logo and synopsis, hides the skip button and calls
`setSubtitlesHidden`. Exo toggles `SubtitleView` visibility and VLC moves only its subtitle surface
outside the viewport. The selected track keeps decoding, including the active cue. Centre double
tap with hidden controls shows the card at once.

## Subtitle style, size and position

- Movies and TV use bold white Roboto-style text with a thin outline. Anime series and films use
  bundled Arimo Bold (Arial-compatible) with a thicker black stroke and soft shadow. The styles
  follow the same existing anime classification used for the default audio language.
- Exo applies the default typeface to text cues and keeps supported track styles such as italics.
  VLC applies its text defaults in FreeType and leaves authored ASS/SSA to libass. Bitmap subtitles
  retain their original lettering.

VLC transforms its translucent subtitle surface, including bitmap subtitles. Its centre is the
scaling origin. Position steps are proportional to the surface height. Moving toward the center can
recover cues clipped by large scaling near a picture edge.
- Exo starts at 19 sp on phones (≤ 400 dp) and grows with the shorter side up to 38 sp
  (600 dp ≈ 28.5 sp). System font size and the panel percentage both apply. VLC's native text
  renderer uses about 5% of the picture height as the default text size.
- Position stepper (+ raises, − lowers): 2% of surface height per step. Exo supports −2 to 15 around
  its 4% bottom padding. VLC supports −15 to 15 around the cue's authored position. The settings
  carry across files within the player session.
- The engine applies size and padding on attach; `PlayerVideoSurface` no longer sets them.
- Exo subtitle delay works via `DelayedTextRenderer`.

## Labels

Player strings and units come from `player_strings.xml`; `PlayerFormatLabels` keep English defaults for tests.

Tests: `PlayerGestureMathTest`, `PlayerFormattingTest`, `PlayerPauseCardTest`, `SubtitleLayoutTest`, `PlayerViewModelTest`.

Last verified: 2026-12-03 for the Info fields in source and the debug APK. Both subtitle styles with
SRT on both engines were verified on an API 35 emulator on 2026-12-01. On the vivo X300, top controls
and Info were verified on 2026-12-01. An active PGS cue survived the pause card and responded to live
resize and position on 2026-11-24. UNVERIFIED: the updated Info panel on a device, the new subtitle
styles on physical devices, and authored ASS with the expanded VLC font cache.
