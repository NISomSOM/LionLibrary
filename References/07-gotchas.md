# 07 Gotchas

**Scope:** rules that must not be broken, landmines, things that look wrong but are intentional, environment traps and a symptom → cause table.
**Read this when:** something behaves oddly, before removing or "simplifying" code, or before touching a device.

## Preserved requirements (do not break)

Old workarounds are usually contracts. Inspect the implementation before simplifying.

1. **Two roots only.** Anime is inferred from TMDB, never a third folder. Anime films live in Movies, stay `MOVIE`, and show in Movies and Anime.
2. **Show identity comes from the folder**, never episode filenames. Keep season merging, wrappers, specials, extras and absolute numbering.
3. Different movie files may share a TMDB ID; movie and TV TMDB IDs are separate namespaces. File identity and the user's history win.
4. Keep sidecar subtitles, per-file engine choice, combined ranges, history, watchlist and stable IDs through scans, repair and upgrades.
5. Artwork is stored privately and rendered from local paths, never live TMDB URLs.
6. Keep ExoPlayer, libVLC, both overrides and external playback. Never swap engines mid-file as an unbounded recovery loop; each new episode resolves its own engine.
7. Keep VLC descriptor lifetime, surface/seek deferral, the shared provider and fontconfig setup ([modules/player.md](modules/player.md)).
8. UI scans go through `ScanCoordinator`; no overlapping scans; completed writes flush before a cancelled run unlocks.
9. No destructive database fallback, ever.
10. Persist SAF permissions and surface revoked access. Scanning, repair and availability checks never delete files.
11. Keep single module, Koin/KSP, Retrofit and MVI unless a task asks for an architecture change.
12. Only **Delete from device** with its exact-path confirmation deletes files. Never fall back to a parent or root ([modules/storage-and-deletion.md](modules/storage-and-deletion.md)).

## Landmines in code

- **Room upsert can return -1** for the update branch. Keep the known ID; don't treat -1 as a new key.
- **Never reintroduce parent `INSERT OR REPLACE`**: replacing a show cascades and deletes its episodes and seasons.
- `watch_progress` has **no cascade FK**; repair must remap history before deleting raw media rows.
- **Koin qualifiers must be declared above `networkModule`** in `di/NetworkModule.kt` (top-level vals initialise in file order). `NetworkModuleTest` guards this.
- **A `SavedStateHandle` key must never match a typed route argument name.** Navigation stores route args in the same handle (a `List<String>` arrives as `String[]`); "genres" crashed Library (d290565). The key is `selectedGenres`.
- **`DocumentFile.listFiles()` swallows provider errors** and returns empty. Use `SafFolderLister`, which throws; an unreadable folder must never look empty.
- A **null directory cursor is not "empty"**, and some providers turn FileNotFound into a null cursor; the exact-document probe handles that.
- Destination **pop transitions default to the destination's enter/exit**; Details names its own `popEnterTransition`/`popExitTransition`.
- **Navigation 2.10's predictive pop** shrinks the page to 70%; Android 16 runs it even for a Back button. The NavHost overrides it ([modules/transitions.md](modules/transitions.md)).
- `ExoPlayer` rebuffering with `playWhenReady` counts as playing; reporting it as paused made the Play icon flash on seeks.
- libVLC: the `MediaPlayer` String slave overload wants a **path, not a `file://` URI**; reloading on the same SAF fd needs `Os.lseek(fd, 0)` first; subtitle size cannot change at runtime.
- `MetadataRepository` only validates keys and refreshes artwork. Manual search/identify APIs were removed on purpose.
- `LegacyFolderScanner` in tests is a **frozen copy**; don't "update" it, it is the parity baseline.

## Looks wrong, is intentional

- Home hero's button is **View details**, not Play. Category headers open filtered Library (no See all button). Library's year filter is an exact year.
- `setup_dismissed` is unused but kept. `MediaRepository.search` and `GetHomeContentUseCase` were kept deliberately.
- The TMDB score is shown in a yellow **IMDb-style badge** on Home (owner's choice); no IMDb/OMDb service.
- `domain/usecase/LaunchPlayerUseCase.kt` uses `Intent`/`Uri` (accepted exception to the layer rule).
- Release is **arm64-v8a only**; it won't install on 32-bit or x86 devices.
- Terminal credits with nothing after them never auto-skip, so the player never closes itself mid-credits.
- `ScannerParityTest` is skipped in CI: its input file is private.

## Environment traps

- **Debug builds animate several times slower** than release. Judge smoothness on a debug-signed release build.
- **Android Studio "Clear app storage before deployment"** in the local run configuration wipes the DB and SAF grants on every Run. It caused a data loss on 2026-10-26. Keep it off.
- **`connectedAndroidTest` on the vivo uninstalls the app.** If the owner explicitly allows it once:
  back up with `adb exec-out run-as com.singam.lionlibrary tar -cf - databases files app_vlc` to
  `C:\Users\nisom\Documents\LionLibraryBackup\`, run, `install -r` the debug APK, force-stop, push the tar
  to `/data/local/tmp`, then `run-as ... sh -c 'rm -rf databases files/datastore files/posters; tar -xf /data/local/tmp/ll.tar'`.
  Folder grants are lost and must be re-picked. In Git Bash use `MSYS_NO_PATHCONV=1` and a `C:/` path for `adb push`.
- **vivo folder picker "Can't use this folder"**: a vivo OS bug (`/storage/emulated` permissions); a phone reboot fixes it.
- vivo drops `Log.d`; use `Log.i` for temporary logs. Check `getprop ro.product.model` (V2515 = phone) before assuming which device is attached.
- Scripted taps: take a fresh screenshot first. A missed tap plus Back exits the app and later taps can start the player. On the tablet, captions move between orientations.
- Host JDK 25 breaks the build; use the Studio JBR (JDK 21).

## Symptom → check first

| Symptom | Check first |
| --- | --- |
| Missing or duplicated shows | Folder identity, wrapper depth, season merge, TV namespace |
| Episodes or history vanish after a metadata update | Parent replace writes, upsert -1, history remap |
| Migration fails only on Android | Child FK targets, indexes, defaults; legacy `ALTER` semantics |
| Scan restarts while a cancel is flushing | Coordinator guard/state finalisation, `NonCancellable` flush |
| Wrong progress after next/exit | IDs captured before suspension, ordered writer, completion before ENDED |
| Next episode wrong engine or black | Per-file engine resolution, old observers cancelled, surface session key |
| VLC black screen or no seek | Descriptor lifetime, surface-created gate, deferred seek |
| VLC slow first start | Fontconfig set before native construction; prewarm |
| Library empty after scan | Roots, SAF access, Library filters; unmatched files should be Local file |
| Artwork missing after restore | Reconnect folders and key, rescan; never switch to live URLs |
| External player doesn't resume | Expected: `ACTION_VIEW` passes no position, nothing comes back |
| New class crashes at runtime | Koin binding, constructor deps, route/`SavedStateHandle` keys |
| Library data gone, folders not asked | Studio "Clear app storage"; re-pick folders in Settings |

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: device procedures (recorded from earlier sessions, not re-run today).
