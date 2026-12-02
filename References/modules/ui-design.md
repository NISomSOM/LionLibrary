# Module: UI design

**Scope:** LionLibrary's own design system and screen-level UI rules: colours, type, tokens, cards, Home hero, Details layout, tablets, loading, accessibility and haptics.
**Read this when:** you change how anything looks, add a component, or work on tablet or large-text layouts. Motion between screens is in [transitions.md](transitions.md); the Nuvio reference values are in [nuvio-reference.md](nuvio-reference.md).

Code: `app/src/main/java/com/singam/lionlibrary/ui/theme/` (`Color.kt`, `Type.kt`, `Theme.kt`, `DesignTokens.kt`,
`CardEdge.kt`, `MotionSettings.kt`) and `presentation/components/`.

**North star (kept from the design reference):** "a cinematic local library". Artwork carries the
atmosphere; controls make browsing and playback clear. One type scale, measured gaps, a restrained
orange accent, dark surfaces. Make the next useful action easy to find without boxing every piece of metadata.

## Identity

- Dark only. Orange accent `OrangeAccent` #FF5722 with black foreground on orange. Background #0B0D10,
  surface #171A20, surface variant #232831, hairline #343B46 (`outlineVariant`); text primary #F5F7F8,
  secondary #B8BEC5, muted #A1A8B2. Source of truth: `ui/theme/Color.kt` and `LionColors` in `DesignTokens.kt`.
- Font: bundled Inter, static 400/500/600/700 instances for every Material role (`Type.kt`); no runtime
  Google Fonts. The scale is compact (body 12.5-13.5 sp, titles 13-16 sp, bold tight headings, tracked
  labels) after the owner found the first scale too big (2026-11-13). Read `Type.kt` for exact values.
- The app follows the system font scale everywhere. Thresholds: grid cells widen above 130%; captions
  move below artwork, Jump Back In captions separate and the floating bar uses two rows above 140%.
  Previews and UI tests use font scale 2.0.

## Tokens (`DesignTokens.kt`)

`LionLayout`: spacing 2/4/8/12/16/24/32 dp; gutter 16 dp, Details gutter 18 dp, item gap 12, section gap 24,
caption gap 6; radii 4/8/12 (cards)/18/28 (sheets); hairline 1 dp; poster 126 dp (176 tablet), resume
card 247 dp (340 tablet), Library cell minimum 104 dp (156 tablet); bookmark glyph 16 dp in a 24 dp badge;
`isTablet` = smallest width ≥ 600 dp. `LionAlpha` opacity levels. `LionMotion`: 150/220/300/400/700 ms,
standard (0.2, 0, 0, 1), enter (0.05, 0.7, 0.1, 1), exit (0.3, 0, 0.8, 0.15). `LionTheme.colors` for roles
(divider, sheet, pane, snackbar, rating star, scrims, player background, card edge/sheen).
No inline colours in presentation code except brand marks in `RatingMarks.kt`.

`TabletScale(scale)` raises local density so a self-contained piece grows with its proportions: the
floating bar (1.25x) and the Home hero's logo, facts and ratings (1.4x, `TABLET_HERO_TEXT_SCALE`). Use it
only for bars and title blocks, never whole screens.

## Cards and lists

- Posters: 2:3, 12 dp corners clipping **artwork only** (never the title/year caption), one title beneath,
  1 dp top-lit gradient edge and faint sheen (`Modifier.cardEdge`, also Jump Back In and episode
  thumbnails), 16 dp bookmark in a 24 dp circular scrim inside a standard touch target. Pressed cards dip to 95.5%.
- Jump Back In: 16:9, episode code/title caption, top-right timing badge, inset orange progress.
- Cast pills use a translucent tint over the Details backdrop and the same top-lit card edge.
  Home and Details prefer captured position and duration for thumbnail bars. A single episode's listed
  runtime can supply a display estimate if captured duration and progress are unavailable.
  Home keeps a next episode's saved resume position and uses “Next up” for a successor without a
  resumable position.
- `animateItem` on shelves, the Library grid and Jump Back In (keyed by `mediaId`).
- Long-press preview (`LongPressPreview.kt`): the card's own artwork lifts out with a spring over a blurred
  (Android 12+ cross-window blur) or dimmed page; Mark as watched, watchlist and delete below; the hero and
  accessibility actions rise in place; tapping the artwork opens Details. Card up to 360 dp on phones,
  480 dp on tablets; poster cap 420 dp (wide artwork 500) before the 62%/88% width share.
- Loading: skeletons with one shared shimmer clock per screen, paused unless resumed and animations on;
  shelf placeholders run past the edge in an unbounded row; Library shows them only with no results yet.
- Empty states distinguish missing setup, no results and empty watchlist, with actions (Open Settings, reset).

## Home hero

- Portrait: 58% of the screen height bounded to 360-600 dp (more for large text), under the status bar,
  1.14 scale with drift hiding parallax edges, subject-aware crop (`util/ImageFocus.kt`).
- Landscape: the whole 16:9 backdrop (height = width × 9/16, max 80% of the height), no over-scale or drift (owner's choice).
- Metadata on one line, measured at the current width, style and font scale: drop the second genre, then
  the first; keep year and rating. Line 2: TMDB score in an IMDb-style yellow badge, Letterboxd dots and
  rating (movies), original language code.
- Eight-second decorative rotation only while resumed; stops after a drag or action, with touch
  exploration or reduced motion. Indicator and parallax offsets are read in draw/`graphicsLayer`. Button: View details.

## Details

- White primary action, independent orange watchlist (16 dp glyph, 48 dp target).
- Hero parallax at half speed with 1.06 over-scale. Pulling at the top is a rubber band: the portrait hero
  box grows by the pull and springs back (`HeroPull.kt`); off in landscape/tablet-movie layouts and with animations off.
- The hero fades through a mask (`HeroFadeMask`, `BlendMode.DstIn`) into a blurred, 72%-tinted ambient
  backdrop (Android 12+, not low-RAM). Turning off **Blurred background in details screen** in Settings > Appearance makes it solid black. Season tabs are transparent over it in every layout.
- Toolbar surface fades and slides 35% with the same trigger.
- 240 ms media entrance fade after a 70 ms navigation delay, and a separate loaded-content fade that never restarts on history changes, scrolling or return from playback.
- Landscape/tablet: two-pane 50/50 with clear season tabs. The episode list keeps its original structure and actions.

## Tablets

Smallest width ≥ 600 dp: bigger cards (above), 1.25x floating bar (no rail), 1.4x hero text block,
bigger long-press preview, banner hero and crossfades instead of the poster flight, Related row in the left pane.

## Accessibility and feedback

- Material touch targets, safe-drawing and IME insets, meaningful content descriptions, state previews including large text and errors.
- Jump Back In and posters expose custom accessibility actions for their long-press options.
- Haptics: hero long press (other long presses use `combinedClickable`'s own), watchlist and watched toggles, delete confirm, player double tap/hold/chapter ticks.
- All new motion stops when system animations are off.
- Emulator screenshots don't replace TalkBack and physical-device checks.

Last verified: 2026-11-30 for the Settings label. UI baseline: 2026-11-23, commit 6573fe0 plus the uncommitted working tree. UNVERIFIED: hero height bounds and long-press size limits from the 2026-11-19 design record.
