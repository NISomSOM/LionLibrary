# 08 Decisions

**Scope:** architectural and product decisions with their reasons, alternatives the owner rejected, and a condensed history of the work passes.
**Read this when:** you are about to change a design choice, wonder why something is the way it is, or are tempted to add a feature that may already have been turned down.

The owner decides product and design questions. Rejected items stay rejected until the owner asks again.

## Architecture and build

| Decision | Why | Rejected alternative |
| --- | --- | --- |
| Single `:app` module with package layers | The app is small enough; skills' multi-module/KMP layout would add cost without benefit | Feature modules, KMP |
| Retrofit + OkHttp, Koin, KSP, `OperationResult` | Working infrastructure; skills' Ktor and `Result` examples don't justify replacing it | Ktor, a second result type |
| Two engines (Exo + libVLC) chosen per file at scan time | Exo uses platform decoders; VLC covers AC3/EAC3/DTS/TrueHD and probe failures | FFmpeg extension for Exo |
| Release ships **arm64-v8a only** (2026-11-15) | The owner's phone; smaller APK. Restoring `armeabi-v7a` needs `abiFilters` and `verify_release_apk.py` changes | Universal APK |
| Hand-written baseline profile | A generated one needs a Macrobenchmark module, which would break the single module | Benchmark module |
| JUnit 5 + Vintage, Robolectric for Compose/Android VMs | Fast JVM coverage; Room/SAF/players stay instrumented | Everything instrumented |
| No destructive migrations; explicit paths from schema 6 | User data is irreplaceable | `fallbackToDestructiveMigration` |
| `References/`, `AGENTS.md`, `CLAUDE.md` stay private (2026-11-23) | Public repo; the folder holds the keystore and a friend's folder list | Tracking docs publicly |

## Product scope

- **Removed at the owner's request; do not reintroduce:** onboarding, Library Health, manual match/repair UI (and its `search/retry/identify/checkAvailability` APIs, removed 2026-11-15), the navigation rail (2026-11-17).
- **Deferred:** TV (leanback) support, accounts/cloud sync, payments, portable export, extra folder roots, a wholesale redesign.
- **Rejected 2026-11-15:** audio-focus auto-resume/ducking resume (B4), logo opening overlay (V5), next-episode card (V6), general libVLC option trimming or Fontconfig refactoring (Q5), background MediaSession/media notification, picture-in-picture, passing a resume position to external players. The 2026-12-01 subtitle styles extend the existing private font setup ([player](modules/player.md)).
- Settings keeps only the two roots plus the listed switches; no new folder types or options without a request.

## UI and motion (owner's choices)

- Inspired by Nuvio, implemented independently. Nuvio is GPL-3.0: read, never copy. The Jetsnack sample (Apache 2.0) was adapted for the poster flight and is credited in `NOTICE.md`.
- Font: Inter (licensed, bundled). Nuvio's JetBrains Sans is not openly licensed. The owner found the first scale too big (2026-11-13); `ui/theme/Type.kt` now holds a compact scale. Manrope was removed as unused (2026-11-19).
- Home hero shows the **TMDB score in an IMDb-style badge** (owner, 2026-11-13). Don't add an IMDb/OMDb service.
- Poster flight only on a phone held upright, **Snappy** timing (picked from three presets). Tablets, landscape and the setting off use a crossfade and the banner hero.
- A Details page scrolled less than half its hero flies the poster home directly. The owner disliked sliding back to the top first. Scrolled further, the page shrinks into its card (2026-11-18).
- Tablets: floating bar 1.25x (no rail), bigger cards, landscape hero is a whole 16:9 picture up to 80% of the height. A 60% hero was tried twice (cropped, and narrow with blurred sides) and rejected.
- Related posters open with a crossfade, not a flight between two Details pages (untested path).
- Library: several genres match **any** (OR), so the Related row's arrow and Library agree. The free-text genre box was removed. Filters are dropdowns. Hiding Filters & sort keeps the choices (the earlier reset was removed by the owner).
- Player gestures: **brightness left, volume right** (swapped 2026-11-19), each bar shown at the opposite edge. Centre double tap pauses/resumes (2026-11-18). Side sheets stay on the right edge.
- The player closes itself after a movie or a show's final episode (2026-11-19).
- On the vivo the OS back gesture sends a plain Back (no progress); the owner said leave it.

## Skip intro/credits

- 2026-10-23: buttons only, one setting (Online skip times, default on), chapters first then TheIntroDB then SkipDB, session memory only, no Room change.
- **2026-11-22: superseded by auto-skip after 4 s plus recap segments**, still without a setting. Mismatched releases are aligned to the file's chapters instead of being trusted or dropped. Details: [modules/skip-segments.md](modules/skip-segments.md).

## History of passes (condensed)

Full dated logs are in [archive/AGENT-2026-11-22.md](archive/AGENT-2026-11-22.md), sections 17-25.

| When | What | Commits |
| --- | --- | --- |
| 2026-10-11 | First Nuvio-style UI pass | first committed in 1af07d9 (2026-10-23) |
| 2026-10-18 | Missing-file reconciliation and Delete from device | first committed in 1af07d9; fix ffe6a60 |
| 2026-10-24 | Skip buttons (chapters + online) | 35a283c, 7fdc4e3 |
| 2026-11-13 | SAF traversal rewrite (one query per folder, visible failures) | 5d7f2e2 |
| 2026-11-15/16 | Eight-phase improvement pass: dead code, ViewModel tests, schema 15, arm64 release, gestures, tokens, skeletons, shared poster | 2a28c86 … 6f62154, PR #4 (9797b2c) |
| 2026-11-17/18 | Owner's poster-transition rewrite, arc flight, tablet layouts | 15d7ad9, 83d9409 |
| 2026-11-18/19 | Finishing touches: centre double tap, Library dropdowns, Related row, genre arrows, Blurred background, Show chapters, alphabetical shelves, page shrink, gesture swap, close at end | 80223d9 … 6573fe0 |
| 2026-11-22 | Player smoothness, episodes sheet, subtitle position, auto-skip, recaps | uncommitted ([09-current-state-and-backlog.md](09-current-state-and-backlog.md)) |

Older reports (`docs/UI_POLISH.md`, `PLAYER_AUDIT.md`, `CHANGELOG_VALIDATION.md` and others) are in git
history: `git show 6573fe0:docs/<name>.md`.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: none.
