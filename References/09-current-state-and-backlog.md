# 09 Current state and backlog

**Scope:** what works, what is uncommitted or half-checked, known gaps, open work threads and the prioritised to-do list.
**Read this when:** you are picking up unfinished work, planning the next task, or need to know whether something was ever verified on a device.

Snapshot date: 2026-11-23. `main` is at 6573fe0 (pushed). Re-check `git status` before trusting this file.

## Working (committed, on `main`)

Everything in [00-overview.md](00-overview.md) up to the 2026-11-19 player fixes: scanning and matching,
offline browsing, Library filters, Details with poster flight and page shrink, Related row, settings,
both engines, gestures, chapter skip buttons, online skip times, deletion, tablet layouts.

## Uncommitted in the working tree (owner's or agents' work, don't disturb)

**Player smoothness, episodes sheet, subtitle position (2026-11-22)** — details in [modules/player.md](modules/player.md) and [modules/player-ui.md](modules/player-ui.md):
- Files open at the resume point (`setMedia(..., startPositionMs)`); no seek after load.
- VLC background return uses a precise seek to the `ON_STOP` position; rate/subtitle delay rewritten only when changed.
- Preferred audio language set before playback; the playing track is never re-selected.
- Exo movie `AudioAttributes`; only `LOSS`/`LOSS_TRANSIENT` pause, ducks lower volume.
- Exo subtitle size scales with the screen (`SubtitleLayout`) and a Position stepper.
- Episodes sheet (shows only) from a centre swipe up or the footer button; Back closes panels first.

**Auto-skip and recaps (2026-11-22)** — [modules/skip-segments.md](modules/skip-segments.md).

**Docs pruning (2026-11-19, never committed):** root `DESIGN.md` deleted (now archived under
`References/archive/`), ten October reports in `docs/` deleted (staged), unused Manrope font and licence
removed (staged), README/NOTICE/PRIVACY/DELETION_SAFETY edits. The 2026-11-23 restructure adds the
`docs/` stubs, `.gitignore` entries and comment fixes. Ask the owner before committing.

Related project threads: "Fix player stutter and add player features" and "Fix skip timing and add
auto-skip" produced the player work above.

## Open threads waiting on the owner

- **Fix anime tag and launch skeleton box** — blocked on the owner's input.
- **Plan safe scanner rewrite** — blocked on the owner's input.
- **Implement Lion Library improvement plan** — waiting for review (the pass itself is merged).

## Never verified on a device (carry these forward)

From the 2026-11-15/16 pass, not later rechecked: chapter-crossing haptics, toggle/delete haptics,
skeleton shimmer, smart-crop results, the typed `PlayerRoute` on a minified build beyond normal use,
the arm64 release beyond the owner's phone, the trimmed seek-bar chapter label.
From 2026-11-17/18: the 1.25x tablet bar and 1.4x tablet hero text; the phone after the predictive-back change.
From 2026-11-19: the gesture swap and close-at-end were checked by the owner only (no recorded agent run).
From 2026-11-22: all uncommitted player and skip work (check against [06-testing.md](06-testing.md) rules).

## Release gates (not done)

Signing with the production identity, real-device matrix (API 24 ARM64, 16 KB device, current
phone/tablet), TalkBack and font scale 2.0, VLC source/relinking obligations, TMDB logo review,
**TheIntroDB terms of use**, a private beta. Full list: [modules/release.md](modules/release.md).

## Backlog (prioritised)

1. Get the owner's decision on committing the uncommitted player, skip and docs work; then run the definition of done.
2. Device-check the 2026-11-22 player work on the vivo (three titles, both engines) and the tablet.
3. Confirm TheIntroDB terms (release blocker).
4. Lint cleanup: about 60 warnings (typos, unused legacy resources, KTX hints).
5. Generate a real baseline profile when a device workflow allows it.
6. Further platform-boundary extraction from the player; shrinking long scanner/player files without weakening contracts.
7. Durable background scan scheduling (the coordinator dies with the process today).
8. `docs/PRIVACY.md` and `README.md` still describe skip "buttons"; update them when the auto-skip work is committed.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: thread states copied from the project's thread list on 2026-11-23.
