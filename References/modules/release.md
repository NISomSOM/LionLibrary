# Module: release

**Scope:** release build configuration, artifacts, signing, licensing obligations and every gate left before a public 2.1.0 release.
**Read this when:** you build, sign or ship a release APK, change ABIs, ProGuard or native libraries, or touch licensing and notices.

This replaces `docs/RELEASE_CHECKLIST.md` (merged here on 2026-11-23) and AGENT.md section 15.
Target: **2.1.0, version code 3** (`app/build.gradle.kts`).

## Build configuration

- R8 minification and resource shrinking.
- **Release ships `arm64-v8a` only** (2026-11-15, the owner's vivo X300 on Android 16): it won't install on
  32-bit ARM or x86. Supporting ARM32 again needs `armeabi-v7a` back in `abiFilters` and in `scripts/verify_release_apk.py`.
  Debug keeps every ABI, including x86_64 for emulators.
- Baseline profile: hand-written `app/src/main/baseline-prof.txt`, packaged as `assets/dexopt/baseline.prof` and
  installed by `profileinstaller`. A Macrobenchmark-generated profile is still pending (no benchmark module, to keep one module).
- ProGuard keeps `MediaType`/`EngineType` constants (typed route, stored names).

## Artifacts

- Unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk`; mapping `app/build/outputs/mapping/release/mapping.txt`.
- `python scripts/verify_release_apk.py` checks arm64-only, 16 KB ELF and ZIP alignment and packaged notices, and prints the SHA-256.
- No hash is recorded here: rebuilding or signing changes it. Archive the delivered build's signed APK,
  SHA-256, mapping, source revision, dependency inventory and test evidence at release time.
- For device testing (not distribution) the unsigned APK is signed with the debug keystore ([../01-setup-and-commands.md](../01-setup-and-commands.md)).

## Signing

Signing turns on only with all four `LIONLIBRARY_*` variables ([../05-config-and-env.md](../05-config-and-env.md));
otherwise the output is an **unsigned validation APK, never a customer build**. Keep the keystore out of git
(it lives in the private `References/keystore`). Preserve the production identity for upgrades; never
generate a replacement key automatically.

## Automated gate

Use JDK 21 and SDK platform 37, then the full local gate and the three scripts from
[../01-setup-and-commands.md](../01-setup-and-commands.md), plus `connectedDebugAndroidTest` **on an emulator**.
Also check the R8 mapping, APK ZIP and ELF alignment (16 KB), and a clean install and upgrade of the signed
release. Host SQLite checks supplement, not replace, Android Room migration tests.

## Device and beta gate

- Modern ARM64 phone and tablet, including a 16 KB device; an Android 7 (API 24) ARM64 device for minSdk.
- Compact and expanded widths, font scale 2.0, TalkBack, keyboard/IME, cutouts, system Back.
- TMDB key valid, invalid and offline; revoked provider grants; SD-card removal and reconnection.
- Migration from each shipped schema; watchlist, completed history, subtitle and engine preserved.
- Folder fixtures: nested movie collections, merged seasons, wrapper folders, special-only shows,
  extras/NCOP/NCED, absolute anime numbering, combined episode files, duplicate movie encodes.
- Exo and VLC next/previous, manual seeks, pause/background/exit, audio focus and noisy output,
  unsupported tracks, unavailable files, external chooser success, cancel and failure.
- Interrupted and cancelled scans, automatic missing/corrupt artwork recovery, local-file fallback, sort and search.
- External file/folder deletion then rescan; revoked, offline and partially loaded roots keep entries.
  Confirmed movie/show/episode deletion keeps siblings and refuses shared folders, unindexed videos,
  changed previews and either root. Exercise provider partial failures and combined-episode warnings with disposable fixtures.
- Anime films in Movies appear in Movies and Anime; Romaji aliases and remake years match.
- First launch opens Home; Settings exposes only the two roots and the existing controls.
- Browse, search and playback with 1,000 titles and 10,000 episodes, offline after a scan.
- Small private beta before publishing; record failures and rerun the affected gates.

## Credits, licences and distribution

- Ship `docs/PRIVACY.md` (public, in the repo) and the APK's `THIRD_PARTY_NOTICES.md` and licence texts
  (`app/src/main/assets/`: Apache-2.0, LGPL-2.1, Inter OFL). Keep `NOTICE.md` in sync.
- libVLC 3.7.7 is LGPL 2.1: complete the exact corresponding-source and relinking obligations for the VLC AAR
  and transitive codecs; bundled licence texts alone don't satisfy them.
- TMDB attribution and the repo's existing TMDB logo are in Settings; review the logo against TMDB's current attribution kit.
- Online skip times are a gate of their own:
  - **Confirm TheIntroDB's terms of use** (attribution or app registration) for keyless reads in a distributed app. Not confirmed yet.
  - Confirm SkipDB's ODbL 1.0 + Service Provider Reciprocity terms are met by in-memory, per-session display with attribution in About and `NOTICE.md`.
  - Re-check both rate limits ([skip-segments.md](skip-segments.md)) and that the User-Agent is acceptable.
  - On a device: chapter buttons on Exo and VLC, an online match, buttons with controls hidden, pause kept
    after a skip, terminal credits opening the next episode exactly once, auto-skip countdown, and the switch removing online buttons.

Sources: [Android backup rules](https://developer.android.com/identity/data/autobackup),
[TMDB key validation](https://developer.themoviedb.org/reference/authentication-validate-key),
[TMDB attribution](https://developer.themoviedb.org/docs/faq),
[VideoLAN libVLC licence](https://www.videolan.org/press/lgpl-libvlc.html).

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree (`assembleRelease` and
`verify_release_apk.py` passed). UNVERIFIED: signed release and every device/beta gate item.
