# Module: Nuvio reference

**Scope:** the inspected Nuvio 0.5.8-beta reference (purpose, evidence, colours, typography, elevation, motion, do's and don'ts, source index). These are Nuvio's values, not LionLibrary's.
**Read this when:** you compare a LionLibrary screen with Nuvio or look for the reasoning behind a UI pattern. LionLibrary's own values are in [ui-design.md](ui-design.md); per-screen reference notes in [nuvio-reference-screens.md](nuvio-reference-screens.md), raw tokens in [nuvio-reference-tokens.md](nuvio-reference-tokens.md).

Nuvio is GPL-3.0: use observations and measurements only, never its code, fonts or artwork.

## Overview

**Purpose:** use Nuvio's visual hierarchy, consistent components and measured spacing
to polish LionLibrary. This file preserves the inspected Nuvio reference and records
our implementation separately. The frontmatter describes **Nuvio**, not the active
LionLibrary theme. The implementation record below and the adaptation tables define
our deliberately different choices.

**Creative North Star: "A cinematic local library."** Artwork carries the atmosphere;
controls make browsing and playback clear. Use one coherent type scale, measured
gaps, a restrained orange accent, and dark surfaces. Make the next useful action
easy to find without surrounding every piece of metadata with another card.


LionLibrary's implementation record that used to sit here now lives in [ui-design.md](ui-design.md).

### Evidence and confidence

Inspected on **2026-10-11**, using the user's connected Vivo V2515 phone:

| Item | Verified value |
| --- | --- |
| App | `com.nuvio.app`, version **0.5.8-beta**, version code **140** |
| Display | 1216 × 2640 physical pixels; effective density **528 dpi**, or **3.3 px/dp** |
| Logical width | Approximately **368.5 dp**; raw screen height approximately 800 dp before insets |
| System font scale | **1.15×**; Nuvio's inspected theme overrides its composition to **1×** |
| Selected appearance | **Amber**, **AMOLED Black on**, **Adaptive** navigation, **Glass glow on** |
| Poster settings | **Balanced**, width **126 dp**, configured height **189 dp**, corners **12 dp** |
| Original Library layout | Horizontal shelves; temporarily inspected the vertical grid and restored shelves |
| Source snapshot | Release tag `0.5.8-beta`, commit `1ae5066a4dd5026228625e40082eacc3ada68436` |

Evidence labels used in this document:

- **Observed:** seen in phone screenshots or exercised without invoking media changes.
- **Source:** read in the matching release. A declared token is not proof that every
  component uses it; component overrides are recorded separately.
- **Proposed:** a LionLibrary adaptation or acceptance requirement, not a claim about Nuvio.

The repository's current default branch differs from this release. Use the pinned
[release source](https://github.com/NuvioMedia/NuvioMobile/tree/1ae5066a4dd5026228625e40082eacc3ada68436),
not screenshots or constants from another version.

### Coverage and review artifacts

| Area | Phone states inspected | Further evidence |
| --- | --- | --- |
| Home | Hero, pagination, Continue Watching, collection/category shelves, scrolled/collapsed and expanded navigation | Hero sizing, poster and progress components in source |
| Search | Idle Discover, empty catalog, input focus and keyboard, loading skeletons, movie/series results, recent query, type selection sheet | Debounce and offline/error paths in source |
| Library | Saved shelves, vertical grid, sort sheet, poster long-press actions | Chip, grid and sorting source |
| Settings | Root top/lower groups; Layout theme/display/Home/detail entries; Home Layout; poster preview; Playback switches; navigation preview/options | Shared rows, secret input, group, responsive layout source |
| Details | Loaded movie and series heroes, resume actions, expanded secondary actions, metadata, long text, production, cast, trailers, extra information, collection and scrolled header | Description expansion, missing artwork, tablet layout and action source |

The **episode list and season layout are excluded** from the proposed redesign.
Service/account sign-in, purchases, every integration subpage, every custom theme,
offline failures and tablet rendering were not exercised on the phone. Relevant
shared component/error/responsive behavior is documented from source. This is
coverage of the requested surfaces and their principal UI patterns, not exhaustive
testing of every possible Nuvio configuration.

There are **33 screenshots** plus sanitized UI hierarchies in the ignored local
`build/nuvio-review/` directory. The [screenshot gallery](../../build/nuvio-review/index.html)
labels each captured state. The [evidence manifest](../../build/nuvio-review/manifest.json)
records the source snapshot, font metadata, screenshot hashes and capture dimensions.
System status widgets and the right-edge Vivo sidebar appear in captures; they are
phone chrome, not Nuvio design. Artwork and watch activity are reference content,
not LionLibrary assets to distribute.

### What carries across to LionLibrary

| Reference pattern | LionLibrary adaptation |
| --- | --- |
| Artwork-led hero, clear title and one prominent action | Home hero remains **View details**; only playable Details/resume actions say Play or Resume |
| Consistent rounded posters and restrained captions | One title treatment per card; preserve accessible names and local-artwork fallbacks |
| Continue Watching | Preserve **Jump Back In**, resume positions and existing overflow actions; adopt the compact landscape card hierarchy |
| Saved/Cloud and remote catalogs | Preserve the local Library, watchlist and existing filters; no cloud/source tabs or streaming integrations |
| Profile destination opening Settings | Keep **Settings**, with the existing Home, Library and Settings destinations (Library owns search); no new profile/account model |
| Amber theme and pure-black background | Keep LionLibrary orange and its established dark palette; reference colors are comparison values |
| JetBrains Sans and tight, consistent type roles | Record the exact reference face; adopt its hierarchy with one bundled, properly licensed family across every Material role |
| Extensive Layout and integration preferences | Adopt shared row, input, switch and group styling; preserve LionLibrary's simpler options |
| Metadata/cast/trailer/production content | Restyle metadata we actually have; new data sections are optional later features, not part of a cosmetic change |
| Details episodes | Keep LionLibrary's existing episode list and episode actions unchanged |

Preserve exactly **Movies and Shows** folder roots. Anime movies in Movies remain
movies and appear in Movies and Anime. Preserve offline browsing, playable raw files,
local IDs, history, watchlist, subtitles, engine selection, existing filtering and
non-destructive migrations. Do not add onboarding, manual match or Health screens.
These boundaries come from the user's decisions and [../07-gotchas.md](../07-gotchas.md) and [../08-decisions.md](../08-decisions.md).


## Colors

### Inspected reference palette

Nuvio's selected Amber palette uses a warm orange against neutral/warm near-black
surfaces. AMOLED changes the page background to pure black; it does not turn every
input, sheet and settings group black. The exact reference values are in frontmatter.

| Role | Use in the inspected UI | Evidence |
| --- | --- | --- |
| `reference-accent` | Selected destination, checks, switches, progress, small action labels | `ThemeColors.Amber`, phone |
| `reference-accent-strong` | Secondary accent variant | Palette source; not a second universal CTA color |
| `reference-background` | Main pages, opaque sticky headers and Details body | AMOLED selection, theme source |
| `reference-surface` | Settings groups, dropdowns and sheet body | Palette and components |
| `reference-input` | Filled dark search field | `NuvioInputField` |
| `reference-text` | Titles, body, white hero/Details buttons | Tokens; hero uses on-background as its container |
| `reference-text-secondary` | Secondary text token | Source; actual Settings descriptions use muted instead |
| `reference-text-muted` | Supporting labels, year, description, inactive icons | Components and phone |
| `reference-outline` | Thin field/divider structure | Theme and tokens |
| `reference-focus` | Focused field border and accent focus treatment | Amber palette, phone |
| `reference-danger` | Destructive poster action | Theme, poster action preview |

Nuvio uses accent at **15%** for selection, **12%** for pressed/icon tiles, **8%**
for hover/soft selection, a **56% black** modal scrim, and disabled opacity **38%**.
These are source values. Composite colors depend on the surface underneath them.

### LionLibrary color mapping — proposed

| Semantic role | Existing LionLibrary value | Decision |
| --- | --- | --- |
| Primary accent | `#FF5722` | Preserve orange identity; use for selection, progress and intentional actions |
| Background | `#0B0D10` | Preserve established near-black; do not add an AMOLED setting during polish |
| Surface | `#171A20` | Settings groups, sheets and raised controls |
| Surface variant | `#232831` | Inputs, unselected chips and compact supporting containers |
| Primary text | `#F5F7F8` | Titles, primary content and cinematic white buttons |
| Muted text | `#A1A8B2` | Supporting content with verified contrast |
| Inverse text | `#111111` | Text/icons on white actions; use a tested dark on-accent for small orange controls |

**The Contrast Rule.** Verify the final composited colors, including scrims and
translucent selection fills. Normal text needs 4.5:1; large text and essential
non-text controls need 3:1. Small white text on orange is not automatically readable.
Prefer a white cinematic primary action with dark text, or a dark on-orange label
where contrast supports it. Do not lower subtitle/placeholder opacity until it fails.

## Typography

### Exact reference family and assets

The matching release loads **JetBrains Sans** from bundled regular, semibold and
bold TTFs. Font metadata independently confirms the family; it is not an inference
from a screenshot and it is not JetBrains Mono.

| Resource | Font metadata | Intended weight |
| --- | --- | --- |
| `jetbrains_sans_regular.ttf` | JetBrains Sans / Regular | 400 |
| `jetbrains_sans_semibold.ttf` | Typographic family JetBrains Sans / SemiBold | 600 |
| `jetbrains_sans_bold.ttf` | JetBrains Sans / Bold | 700 |

The font names, downloaded hashes and metadata are in the local evidence manifest.
The inspected font files carry a copyright notice for Philipp Nurullin. This review
did not establish a standalone redistribution license for these Sans files; a
JetBrains **Mono** license is not evidence about **Sans**. Exact visual reuse of the
face requires resolving that asset's provenance during implementation. LionLibrary
already bundles **Inter 400/500/600/700** with its license and can implement this
hierarchy immediately without changing its font assets.

**Reference detail:** `Theme.kt` customizes only eight Material typography roles.
Other roles inherit Material defaults. The tokens also declare additional type
styles, but declaring a token does not make every Material role use that family.
Hero fallback titles, small poster dates and some action labels reference roles
outside those eight overrides. Do not assume every visible glyph is JetBrains Sans.
For LionLibrary, explicitly map **all 15 Material roles** to the selected family.

### Type hierarchy — source values

| Role/pattern | Size / line height | Weight / tracking | Main use |
| --- | --- | --- | --- |
| Page display | 38 / 42 sp | 700, −1.2 sp | Search, Library, Settings and phone Settings subpage headers |
| Headline | 26 / 30 sp | 600, −0.8 sp | Material headlineLarge; tablet Settings header |
| Shelf title | 18 / 24 sp | 600 | Continue Watching and catalog/category shelf headings |
| Details section | 20 sp, inherited 24 sp line height | 600 | Cast, Production, Trailers, Movie Details; 22 sp at local width ≥720 dp |
| TitleMedium | 16 / 20 sp | 600 | Metadata values, generic primary button |
| BodyLarge | 15 / 22 sp | 400; Settings title overrides to 500 | Input, settings rows, sheet options |
| BodyMedium | 14 / 20 sp | 400 | Poster title, descriptions and secondary copy |
| Details synopsis | 14 / 22 sp | 400 | Expandable description, initially three lines |
| LabelLarge | 14 / 18 sp | 600 | Hero metadata and dropdown labels |
| LabelMedium | 12 / 14 sp | 600, +0.8 sp; section label overrides to 700 | Settings section labels |
| Small text tokens | 11/14, 12/15, 13/18 sp | Source-defined variants | Badges, custom styles; not proof of every role's actual use |
| Android expanded nav label | 13 / 16 sp; compact variant 12 / 14 sp | Active 700, inactive 400 | Inspected Android floating bar; its TextStyle has no explicit family and inherits composition text styling |
| Shared fallback nav label | 11 / 14 sp | Selected 600, unselected 400 | Shared fallback only; not the Android phone's actual label size |

The source's wider type-token ladder is **11, 12, 13, 14, 15, 16, 18, 22, 26, 28,
32, 38, 48 sp**. Do not use all those sizes on one screen. Hero title logos are images
with their own lettering; their font cannot be derived from the app typeface.

### Text and copy reference

Use sentence/title case for customer actions. Reserve uppercase, tracked text for
Settings group labels. Content names, synopsis text, ratings and release dates are
data, not permanent UI copy.

| Context | Nuvio labels/pattern | LionLibrary wording/behavior |
| --- | --- | --- |
| Destinations | Home, Search, Library, Profile | Home, Library, Settings; standalone Search removed at the user's request |
| Hero | View Details | View details, opening Details |
| Resume shelf | Continue Watching, remaining minutes, season/episode code | Jump Back In; retain existing resume and episode semantics |
| Search | Search; movie/show prompt; Recent Searches; Discover | Library query field searches the local catalog; no separate Search destination |
| Discovery selectors | Movies, Series, Anime | Existing local Movies, TV shows, Anime filters; no remote catalog/provider selector |
| Library | Saved, Cloud; Recently added; title sort directions | Existing All/watchlist/filter/sort semantics, without new cloud tabs |
| Details | Play, Resume, episode-specific Resume; More actions | Reflect actual availability and resume state; never imply a file exists when it does not |
| Description | Show More / Show Less | Expand/collapse synopsis accessibly, using localized resources |
| Metadata | Runtime, certification, origin, original language | Render only supported available fields; keep existing TMDB/Letterboxd actions |
| Settings | Short title plus one concrete explanatory sentence | Retain current key/folders/playback/scan/history/About options |
| No results | Short empty-state title plus an explanation | Distinguish no local content, no matches, active filters, missing access and failed metadata |

**The Scalable Type Rule.** Match the hierarchy at normal scale, using sp and
content-driven heights. Nuvio forces `fontScale = 1f`; LionLibrary must preserve
system font scaling. At 200%, titles can wrap, metadata groups can flow and actions
can grow. Never shrink text or clip a label to preserve a screenshot's geometry.

## Elevation

### Surfaces and layers

Most content is flat: artwork, captions and whitespace do the work. Settings uses
tonal groups with a fine border rather than heavy shadows. Nuvio source elevation
tokens are **0, 2, 8 and 12 dp**; the scrolled Details header explicitly uses **4 dp**.
Collection cards specify 2 dp at rest. Individual optional depth effects are not a
universal card shadow rule.

The phone's floating navigation has translucent glass and an enabled soft glow.
This is intentional reference chrome, not a reason to blur all cards. The Android
release has a platform glass implementation; the shared fallback uses a 24 dp blur
and a dark `#1C1C1E` fill at 55% with blur or 82% without it. Do not treat those
shared fallback values as measured Android shader output.

| Layer | Reference token | LionLibrary purpose |
| --- | --- | --- |
| Base | 0 | Page and artwork |
| Sticky header | 2 | Consume/cover scrolled content so taps do not reach hidden rows |
| Navigation | 4 | Bottom destinations, above content but below modal decisions |
| Sheet | 8 | Sort/filter/track selections |
| Dialog | 10 | Destructive confirmation |
| Player overlay | 12 | Existing player controls; the active footer adaptation is recorded above |
| Toast | 16 | Transient status source token; prefer existing Material snackbar feedback in LionLibrary |

These are relative z-order roles, not Android elevation measurements.

### Motion reference and adaptation

| Pattern | Source timing/behavior | LionLibrary application |
| --- | --- | --- |
| Fast / standard | 150 / 220 ms; `(0.2, 0, 0, 1)` easing | Press, selection, small content changes |
| Sheet enter / exit | 300 / 250 ms token values | Standard Material sheet transitions with safe insets |
| Slow / cinematic | 400 / 700 ms tokens | Reserved for meaningful transitions, not every row |
| Home carousel | Next page after 8 seconds; waits for active scrolling to end; activity-aware | Pause while touched, backgrounded, or with reduced motion; no mid-frame title clipping |
| Details overflow actions | 240 ms reveal; primary action contracts as icons appear | Preserve usable button width; use an overflow sheet if large text needs space |
| Library layout icon | 140 ms crossfade | Optional if an alternate layout is later adopted |
| Poster opening | Dedicated motion components | Use stable artwork and IDs; motion must not delay navigation or blank the image |

Honor Android's animation preferences. Do not reproduce optional disintegration,
autoplay trailer audio or elastic glass gestures as part of this polish pass.


## Do's and Don'ts

### Do

- **Do** use this as a measured reference, with source values and proposed changes
  distinguished. Use the pinned release, not a newer branch's unrelated constants.
- **Do** implement one shared spacing/type/shape system, using Material roles and
  the installed Android Compose/MVI/navigation skills when code work begins.
- **Do** preserve orange, two folder roots, offline art, stable IDs and every
  existing scan/playback/history/watchlist contract in [../07-gotchas.md](../07-gotchas.md).
- **Do** keep the episode list and its controls unchanged during this redesign.
- **Do** test 320/360 dp widths, 1×/1.5×/2× text, long titles, landscape return,
  tablet layout (no rail since 2026-11-17), TalkBack, RTL, keyboard and missing artwork.
- **Do** verify image transitions at rest and mid-swipe; text and logos must never
  flash behind each other or drift outside the centered content area.
- **Do** use a licensed bundled family, and explicitly configure every Material
  type role. Preserve Inter until any replacement's redistribution terms are established.
- **Do** preserve scroll position, search query and filter selection when returning
  from Details; keep saved state in the existing presentation model.
- **Do** capture before/after screenshots on the same phone/density and compare
  typography baselines, image ratios, target sizes and empty/error behavior.

### Don't

- **Don't** treat reference inspection as authorization to implement features now.
- **Don't** introduce Cloud/Profile/accounts, remote discovery, downloads, new
  folder roots, onboarding or Settings options merely because Nuvio has them.
- **Don't** disable font scaling, copy undersized hit targets or preserve a fixed
  grid count when captions become unreadable.
- **Don't** add an extra title below an already-labeled image by accident, stretch
  logos, or render fallback text underneath a loaded transparent logo.
- **Don't** copy rating strips that are part of poster images as if they were a
  native rating component, or show ratings/services our app does not fetch.
- **Don't** let a floating bar, transparent sticky header or keyboard hide final
  rows/actions. Safe clearance is a layout requirement, not a screenshot workaround.
- **Don't** copy all Nuvio fonts/code/assets into the app based solely on public
  repository visibility. The [release repository license](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/LICENSE)
  is GPL-3.0; this reference uses observations and measurements, without importing
  its implementation or artwork into LionLibrary.


### Source index

All links below target the inspected release commit. Local copies are review-only
under the repo's ignored `build/nuvio-review/source/`. No third-party app source was added to `app/`.

| Topic | Primary reference |
| --- | --- |
| Tokens, type/spacing/motion scale | [Tokens.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/Tokens.kt) |
| Bundled font, Material mappings, forced scale | [Theme.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/Theme.kt) |
| Amber and other color roles | [ThemeColors.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/ThemeColors.kt) |
| Headers, fields, buttons | [Components.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/Components.kt) |
| Android floating bar | [FloatingNavigationBar.android.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/androidMain/kotlin/com/nuvio/app/core/ui/FloatingNavigationBar.android.kt) |
| Android tab icons/labels | [JellyTabs.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/androidMain/kotlin/com/nuvio/app/core/ui/jelly/JellyTabs.kt) |
| Scroll-responsive navigation and fallback | [NavigationBar.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/NavigationBar.kt) |
| Posters/shelves | [ShelfComponents.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/ShelfComponents.kt) |
| Poster defaults | [PosterCardStyleRepository.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/PosterCardStyleRepository.kt) |
| Home hero | [HomeHeroSection.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/components/HomeHeroSection.kt) |
| Resume shelf | [HomeContinueWatchingSection.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/components/HomeContinueWatchingSection.kt) |
| Responsive poster grid | [PosterGrid.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/home/components/PosterGrid.kt) |
| Search | [SearchScreen.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/search/SearchScreen.kt) |
| Library | [LibraryScreen.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/library/LibraryScreen.kt) |
| Settings rows and groups | [SettingsComponents.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/settings/SettingsComponents.kt) |
| Settings root/layout | [SettingsScreen.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/settings/SettingsScreen.kt) |
| Details hero | [DetailHero.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/details/components/DetailHero.kt) |
| Details buttons/reveal | [DetailActionButtons.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/details/components/DetailActionButtons.kt) |
| Metadata/description | [DetailMetaInfo.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/details/components/DetailMetaInfo.kt) |
| Scrolled Details header | [DetailFloatingHeader.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/features/details/components/DetailFloatingHeader.kt) |
| Bottom sheets | [BottomSheet.kt](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/kotlin/com/nuvio/app/core/ui/BottomSheet.kt) |
| English UI text | [strings.xml](https://github.com/NuvioMedia/NuvioMobile/blob/1ae5066a4dd5026228625e40082eacc3ada68436/composeApp/src/commonMain/composeResources/values/strings.xml) |

The repo-root `.impeccable/design.json` ([link](../../.impeccable/design.json)) holds reference motion/breakpoint metadata
and illustrative web previews for inspection tools. Those previews approximate
the measured vocabulary; native source and phone evidence take precedence.

Nuvio's machine-readable token block (colours, type roles, spacing) is in [nuvio-reference-tokens.md](nuvio-reference-tokens.md).

Last verified: 2026-11-23 (moved from the archived design reference; reference values are as observed on 2026-10-11). UNVERIFIED: Nuvio values are not re-checked against the app.
