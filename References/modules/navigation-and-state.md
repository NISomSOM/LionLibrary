# Module: navigation and state

**Scope:** routes and the NavHost, how screen state is built, kept and restored, the Root/Screen split, and what each screen's state holds.
**Read this when:** you add or change a route, a screen's ViewModel or state, saved-state keys, or how screens hand off to each other.

Code: `app/src/main/java/com/singam/lionlibrary/presentation/navigation/` (`Routes.kt`, `LionLibraryNavHost.kt`,
`BottomNavBar.kt`, `NavigationScrollConnection.kt`, `NavigationInsets.kt`), `MainActivity.kt`, each screen's
`*Screen.kt` and `*ViewModel.kt`. Transitions: [transitions.md](transitions.md).

## Routes

All `@Serializable` in `Routes.kt`:

| Route | Arguments | Notes |
| --- | --- | --- |
| `HomeRoute` | none | start destination |
| `LibraryRoute` | `filter: String?`, `genres: List<String>` | genre arrows on Home and Related open it with the panel open and those genres chosen |
| `SettingsRoute` | none | |
| `DetailsRoute` | media ID, tap origin, poster path | origin/path feed the poster flight ([transitions.md](transitions.md)) |
| `PlayerRoute` | `mediaType: MediaType`, `mediaId: Long` | episode ID for shows ([player.md](player.md)) |

Wire typed routes in `LionLibraryNavHost`; no string substitution. Top-level destinations save and
restore state. `openLibrary` is top-level (`popUpTo` Home with `saveState`). Reselecting the current tab is a
no-op. `openDetails` and Home's play shortcuts navigate only when the top entry is RESUMED
(`NavHostController.isSettled()`), so a second tap during a transition is dropped.

Simple navigation uses direct callbacks; async results and platform effects use ViewModel events.

## Startup

`MainActivity` starts on Home, with no setup redirect. It collects the Poster animation setting and passes
it to the NavHost, and tries one auto-scan per process when prerequisites exist. Empty Home/Library offer Open Settings.

## State lifetime

Home, Library and Details expose `stateIn(viewModelScope, WhileSubscribed(5_000))` built from screen-local
`MutableStateFlow` plus Room flows. Room is collected only while the screen is visible (not during
playback). Returning shows the last answer with no loading state; Details' loaded fade (keyed on media ID)
doesn't replay; Library keeps query, filters and results ("loading" = no result yet for this query).
Details observes its row (`observeById`), so watchlist, rating and artwork changes arrive without re-reads.

## Restoration (`SavedStateHandle`)

- Library: query, filters, `selectedGenres` (an `ArrayList`), `filtersVisible`; a legacy `genre` string is read once.
- Details: season selection. The synopsis and Cast expansion states are saved per media ID.
- **Never reuse a route argument's name as a saved-state key** (crash d290565, see [../07-gotchas.md](../07-gotchas.md)).
- Restoration doesn't persist an in-flight scan or a live engine session.

## Root / Screen split

Roots collect lifecycle-aware state, get ViewModels (`koinViewModel()`), handle events, platform launches
and navigation. Screens take state, actions and callbacks and are previewable. `PlayerRoot` owns the video
surface, noisy-audio receiver, lifecycle effects and the brightness/volume controller; the Screen gets
`PlayerLevelController` and `positionMs`. Some platform reads remain in UI (system gesture insets,
haptics); the split isn't total.

## Screen notes

- **Home:** hero (rotation stops after interaction, in background, with reduced motion or touch
  exploration; button is View details), Jump Back In (long press or accessibility actions open its sheet; no overlay buttons), shelves sorted
  by title ignoring case (`sortedByTitle` in `GetHomeContentUseCase`; Recently added, Jump Back In and Related keep their own order),
  hero tops up to 10 titles after a short first scan (`HeroCarouselSelection.kt`).
- **Library:** the heading, search and filter dropdowns are the grid's first full-span item, so the whole
  page scrolls. Filters: type chips; dropdowns for sort, watch status and multi-select genre (All first,
  stays open); exact year; watchlist. Hiding Filters & sort keeps the choices. Skeleton cells live in the same grid.
- **Details:** Play for unstarted shows, Next Episode after any completed episode, Resume/Replay precedence;
  opaque logo toolbar only after the primary action passes it; Related row (`relatedMedia()`: at least one
  shared genre, most shared first, then same type, then title, never itself) at the end of single-column
  layouts and in the left pane of tablet two-pane; a failing query only empties it. Show more only when the synopsis passes three lines.
  Director or creator credits sit with the genres in the hero. Cast follows the synopsis in
  both layouts and starts collapsed. The arrow next to Cast shows or hides the cast cards.
  Individual credits open a Letterboxd search. Tapping a genre opens Library
  filtered to that genre. The IMDb and Letterboxd badges open the corresponding title pages.
- **Settings:** The Scan Library card follows Library Folders and shows scan progress and cancellation. Clearing history requires confirmation. About shows privacy, TMDB attribution and licences offline. The TMDB API key and Online subtitles cards are between Appearance and Clear watch history.
- Episode actions (mark watched/up to here, external play, restart, hide from history) stay; overflow buttons complement long press.

## Floating navigation bar

Two states only: up to 368 × 64 dp with labels, 272 × 52 dp icons only, driven by one progress value in
layout/draw (no `animateContentSize`, no Material `NavigationBarItem`), so it can't rest half-way.
Compacts after 24 px of downward scroll; restores on scroll up, at the top or on a new destination. Above
140% text scale it never compacts and uses the two-row Material bar. Tablets draw it 1.25x
(`TabletScale(TABLET_NAV_SCALE)`). It overlays the page; measured trailing insets keep final items
reachable; it hides while the keyboard is open. It is drawn in the shared-transition overlay above a flying poster.

Downloader is the third button, between Library and Settings. It opens LionDownloader's Android launcher when installed and
otherwise opens its GitHub Releases page. It leaves the active Library tab and back stack in place.

Tests: `HomeViewModelTest`, `LibraryViewModelTest`, `DetailsViewModelTest`, `SettingsViewModelTest`,
`HeroCarouselSelectionTest`, `RelatedMediaTest`, `NavigationScrollConnectionTest`, Robolectric
`NavigationBarRobolectricTest`; instrumented `AppNavigationSmokeTest`, `NavigationRegressionTest`.

Last verified: 2026-12-03 for Settings section order and key-entry visibility on the vivo X300.
Folder-picker opening on the vivo X300 was verified on 2026-11-29.
Cast disclosure verified in both Details layouts with Robolectric on 2026-12-03.
Other screen notes last verified 2026-11-23.
UNVERIFIED: instrumented navigation tests and Cast disclosure on a device.
