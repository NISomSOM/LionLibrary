# LionLibrary release notes

## 2.1.2 (5) • Smoother playback and browsing

No new user-facing features. This patch addresses delays after unpausing, long Dolby Vision seeks and uneven scrolling on Home and in Library.

- During normal movie playback, Media3 keeps early decoded pictures available in the decoder a little longer. On unpause or a position reset the first picture follows the normal audio clock immediately. This keeps fewer pictures queued past a pause without flushing the decoder or changing their timestamps. Other playback speeds and known high frame rates retain the standard scheduling policy.
- Single-layer Dolby Vision Profile 8 MKVs can use the same HEVC dependency information as other MKVs. During exact seek preroll, Media3 can skip decoding eligible non-reference pictures before the requested time. The player still receives the original Dolby Vision format and original sample bytes. Encrypted, multi-NAL, supplemental, unknown-profile and reference pictures keep their existing handling.
- The Home carousel can fade single backdrops directly while keeping text and controls grouped. Home shelves prepare nearby cards and retain recently viewed ones on reverse swipes. Library keeps more of the previous grid rows for reversals. The artwork sheen is drawn only over its visible area. These changes preserve image sizes, gradients, card animations and gestures.
- A separate optimized Preview build uses the release optimizer with the Preview package name. Developers can build it with `-PlionOptimizedPreview=true :app:assembleRelease` and sign it with the existing Preview key. Normal release builds keep their existing package and signing configuration.

Install the update over the matching edition. No database migration, library rescan or settings changes are required. Preview and stable installations have separate app data. The optimized Preview does not allow debugger attachment or adb run-as. A matching signed debug Preview can still be installed for development.

## 2.1.1 (4) • Playback performance

No new user-facing features. This patch targets delays when opening local videos, resuming a saved position, and jumping forward or backward.

- Local MKV playback groups small storage reads and keeps the full seek index. Format checks can read the track headers without loading the entire cue table.
- Exact seeks still use the requested timestamp. For eligible AVC and HEVC pictures in MKV files, Media3 can avoid decoding non-reference pictures before that timestamp. Reference frames, encrypted samples, Dolby Vision tracks and ambiguous pictures retain their normal handling.
- Relative skips now start from the playback clock, avoiding up to half a second of stale UI time at normal speed. Repeated taps add to the pending target while the decoder catches up.
- The VLC fallback dispatches an isolated seek immediately. A burst of taps shares a fixed deadline for the latest target, so taps cannot keep postponing it.
- Playback can begin while the app looks up adjacent episodes. The player loads progress and track preferences concurrently and avoids reselecting an active subtitle track.

The changes preserve resolution, HDR settings, audio and subtitle choices. A seek across a long interval between keyframes still requires decoding reference pictures.

Install the update over the same edition of LionLibrary. No library rescan or settings change is required. Preview and stable keep separate libraries.
