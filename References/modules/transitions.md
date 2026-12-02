# Module: transitions

**Scope:** motion between screens: the poster flight into Details, the body reveal, closing (flight home or page shrink), back and predictive-back handling, and tap guarding.
**Read this when:** you touch `SharedElements.kt`, `PosterMotion.kt`, `PageShrink.kt`, NavHost transitions or anything that animates between Home/Library and Details.

Code: `app/src/main/java/com/singam/lionlibrary/presentation/navigation/SharedElements.kt`, `PosterMotion.kt`,
`LionLibraryNavHost.kt`; `presentation/details/PageShrink.kt`, `DetailsScreen.kt`; `presentation/components/MediaCard.kt`;
`MainActivity.kt` (`SharedTransitionLayout`). Adapted from the Jetsnack sample (Apache 2.0, credited in `NOTICE.md`).

**Before judging any of this, read the device rules in [../06-testing.md](../06-testing.md)**: release-style
build, three titles, a quick open/close round. Debug builds are several times slower.

## When the poster flies

Only on a **phone held upright** with Settings > Appearance > Poster animation on (`poster_transitions`,
`SettingsRepository.posterTransitions`, provided as `LocalPosterTransitions`). Tablets (either orientation),
landscape and the setting off: `openDetails` drops the tap origin (`posterFlight`), Details crossfades
and `DetailsContent` sets `bannerHero`. Pages opened from the carousel, the long-press preview or a Related poster also crossfade.

## Opening

- A shared element inside the `SharedTransitionLayout`: the **poster itself** flies from its card
  (`posterCardSharedBounds`) to the portrait hero (`detailsPosterSharedBounds`), keyed by
  `PosterSharedElementKey(mediaId, origin)` because one title can sit on several shelves.
  `PosterTapOrigin` passes the tapped shelf and poster path to `openDetails`, which puts them in `DetailsRoute(origin, posterPath)`.
- The portrait hero is the full poster (`SharedHeroPoster`), between the ambient backdrop and the page; the logo is only in the toolbar.
- `PosterBoundsTransform` is a keyframe animation on an arc (`ArcMode.ArcBelow`), not a spring, timed by
  `PosterTiming` (**Snappy**: 260 ms open, 240 ms close). Fixed durations let a back gesture scrub it.
- Body reveal: composed `bodyStartMs` after the tap, in three groups (genres + actions; ratings +
  synopsis; season tabs + episodes), each fading in while sliding down 24 dp, `groupStaggerMs` apart
  (`BodyReveal`, `LocalBodyReveal`, `Modifier.bodyRevealGroup`, draw only). An earlier full-height "roll"
  behind a hard clip read as a wipe and was removed.
- Library's flying poster tucks under the filter bar (`PosterOverlayClip`). The floating bar is drawn in the overlay above the poster (`NAV_BAR_OVERLAY_Z`).

## Closing

- Less than half the hero scrolled away: the body fades out with a small upward slide over `closeBodyMs`,
  the poster holds `closeHoldMs` and flies home directly from where it is (no slide back to the top; the
  owner disliked that). The Details pop-exit fade is delayed by `closeBodyMs`.
- More than half scrolled away: the **page shrinks into its card** (`PageShrink.kt`, container transform):
  uniform scale by width, a clip shrinking to the card height with 12 dp corners, the card's poster fading
  in from 20% to 70% of the way, landing on the visible part of the card. 340 ms (`PosterTiming.shrinkMs`);
  the last 90 ms (`shrinkFadeMs`) hand over to the real card. `DetailsScreen` decides `shrinkClose` (scrolled
  away, a real close, card position known) and drops the hero's shared key while scrolled away;
  `MediaCard` records artwork bounds in `PosterTapOrigin.onCardPlaced`; `PosterTransition.closesToCard`
  comes from the NavHost. Going forward (player, related title) never shrinks; returning from the player doesn't grow the page.
- Back during the opening plays the close.

## Back handling

- The manifest sets `android:enableOnBackInvokedCallback="true"` and the close is driven by the navigation
  transition, so a back swipe that reports progress scrubs the body fade and then the flight. On the vivo
  the OS gesture sends a plain Back (owner: leave it).
- Navigation 2.10's default predictive pop shrinks the page to 70% (`predictivePopExitTransition`), and
  Android 16 runs it even for a Back button, which showed as a slow zoom-out. The NavHost sets
  `predictivePopEnter/ExitTransition` to the same `popEnter()`/`popExit()` as normal back (file-level helpers in `LionLibraryNavHost.kt`).
- Destination pop transitions default to the destination's own enter/exit, so the Details route names its
  own `popEnterTransition`/`popExitTransition`. Without that it left with its 100 ms forward fade.

## Taps during transitions

`openDetails` and Home's play shortcuts navigate only when the top entry is RESUMED
(`NavHostController.isSettled()`), so a quick second tap on a page that is fading out never opens another title.
Press feedback: cards dip to 95.5% (`collectIsPressedAsState`).

## Verified

vivo X300 (release-style builds): flight on Interstellar, Justice League, Ace Attorney, Young Sheldon,
Michael; rapid open/close rounds; scrolled close; Library half-hidden card; double tap during opening;
setting off; page shrink from Home and Library; player round trip. Galaxy Tab S8 Ultra (Android 16): crossfades
and back without the zoom-out in both orientations. Frame stats (2026-11-16, Home scrolling): 0.09% janky, p99 14 ms.

Last verified: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: the phone after the predictive-back change (recorded as unchecked on 2026-11-18).
