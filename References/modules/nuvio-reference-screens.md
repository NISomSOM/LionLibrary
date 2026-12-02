# Module: Nuvio reference screens

**Scope:** the Nuvio reference broken down by component and screen (layout, navigation, headers, Home, posters, Search, Library, Settings, Details, sheets), with LionLibrary's proposed adaptations from the 2026-10 design pass.
**Read this when:** you restyle one of these screens and want the reference measurements. General reference material is in [nuvio-reference.md](nuvio-reference.md); what LionLibrary actually ships is in [ui-design.md](ui-design.md).

Labels: **Observed** (seen on the phone), **Source** (read in the pinned release), **Proposed** (a LionLibrary adaptation, not a Nuvio claim). Some proposals predate later passes; where they conflict with [ui-design.md](ui-design.md) or the code, the code wins.

## Components

### Common layout and spacing

**Source:** standard screen gutters **16 dp**, Details phone gutters **18 dp**,
screen top spacing **10 dp** plus status/platform insets, list gap **12 dp**, section
gap **24 dp**, rail gap token **14 dp**, control gap **8 dp**, compact padding **14 dp**,
surface padding **18 dp**, and dialog/sheet padding tokens **20 dp**.

Home shelf gutters scale to **24 dp at 768**, **28 dp at 1024**, and **32 dp at 1440 dp**.
Hero content has its own larger gutters. Avoid making every screen an identical
stack of 24 dp gaps: distinguish text-to-caption, heading-to-content and section-to-section.

**Observed measurement cross-check:** Library/Search card starts at x=53 px,
approximately 16 dp. A shelf poster spans 416 px, approximately 126 dp. The next
poster starts 33 px later, approximately 10 dp. Continue Watching spans 816 px,
approximately 247.3 dp. These agree with source values. Measure original 1216 px
captures, not chat thumbnails; do not divide sp by density when font scaling differs.

**Proposed Android guarantees:** minimum **48 × 48 dp** interactive targets; reserve
space below lists for the full navigation bar plus gesture inset and at least 16 dp
clearance. Smaller visual icons are fine inside those targets. Do not copy fixed
36/40 dp source hit boxes when they are below that minimum. Keep system Back,
keyboard insets, cutouts, TalkBack labels and RTL behavior.

### Navigation — observed and source

- Four destinations inside a centered floating pill. Selected icon and label use
  accent; selected surface uses a translucent accent fill. Inactive icons are muted.
- The selected phone uses **Adaptive** mode. Downward scrolling collapses labels
  and narrows the bar; upward scrolling expands it. Both states were captured.
- Android source: track height **48 dp collapsed**, **64 dp expanded** in normal
  sizing; compact expanded variant 56 dp. Horizontal margin animates between
  **58 dp collapsed** and **28 dp expanded**; maximum bar width **400 dp**.
- Android icon is **28 dp**, or **24 dp** in compact sizing. Expanded labels are
  **13/16 sp**, bold in the active layer, regular in the inactive layer; compact
  labels are **12/14 sp**. The bar has 4 dp internal padding. Bottom clearance is
  the system navigation inset plus **14 dp** (6 dp platform spacing plus 8 dp).
- Shared scroll source uses a **60 px** accumulated scroll threshold, not 60 dp.
  It does not consume list scrolling. Expanded label/fill changes animate.
- Reference icons: filled house, magnifier, stacked library container, circular
  profile initial. Do not replace Settings with a profile initial in LionLibrary.

**Proposed:** first adopt coherent icon size, active styling and safe placement
through Material navigation. A floating bar can be evaluated as a later visual
variant without adding a Settings preference. Keep labels available to customers;
avoid adaptive hiding at large font sizes or when it reduces accessibility. Use a
navigation rail for wide windows. Details retains system Back rather than forcing
the bottom bar onto its hero.

### Screen headers

- Search, Library and Settings use the page-display role; 16 dp side gutters.
- Header sits on an opaque background and becomes sticky with the screen's
  context controls. Search keeps its field with the header.
- Settings subpages show a back arrow aligned with the large page title. Long
  titles wrap; the captured poster-style title uses two lines.
- Library puts layout/download icons at the trailing edge. These are reference
  features, not a request to add downloads to LionLibrary.

**Proposed:** create a shared header with optional leading Back and trailing slots.
Use size-aware title roles rather than independently styled titles per screen.
Retain our existing destinations and actions, and make scrolled backgrounds opaque.

### Home

**Observed composition:** edge-to-edge hero → Continue Watching → named horizontal
collection/category shelves. Artwork extends under the status bar; text and controls
are readable above a dark bottom fade. Content previews extend toward the next card
so the horizontal scroll affordance is clear.

**Hero source geometry:**

| Element | Reference value |
| --- | --- |
| Phone content | 24 dp horizontal, 16 dp vertical padding; centered; max content width 480 dp |
| Logo | 62% of content width; fit inside 2.6:1 area; text fallback at most two lines |
| Logo → metadata | 12 dp |
| Metadata | Media type, first genre, release value; 8 dp gaps; 4 dp separator dot |
| Metadata → action | 14 dp |
| Main action | White pill, 40 dp radius; label padding 28 dp horizontal / 12 dp vertical |
| Action → pagination | 12 dp on phone |
| Pagination | 8 dp height; dot width 8 dp; active width up to 32 dp; 8 dp gaps |
| Hero bottom fade | 220 dp phone; image scrims increase toward page background |
| Outer bottom corners | 28 dp source override |
| Phone height | Uses 82% viewport with 360–760 dp bounds; reserves space for the following resume section when present; 1.16×width fallback |

Tablet hero source becomes left-aligned at ≥600 dp. Its height uses width factors
0.58 / 0.46 / 0.42 at 600 / 840 / 1200 dp, clamped to 320–380 / 340–420 / 360–440 dp.
This is source-only responsive evidence, not a tablet screenshot review.

**Jump Back In adaptation:** reference landscape card is approximately
**247 × 140 dp**, computed as `126 × (180/110) × 1.2`, with 1.77:1 aspect ratio.
At this size it uses 12 dp corners, 10 dp inner padding, 14 sp title, 10 sp episode
metadata/badge, 7 dp badge inset, and a 3 dp progress bar inset 9 dp from the sides.
The remaining-time badge sits top-right; series code, title and episode name form
a bottom-left hierarchy over a scrim. Captured movie cards use title plus progress.
The source's 10 sp microcopy is a reference measurement; use at least a readable
12 sp supporting role for LionLibrary when retaining the same information.

Keep LionLibrary's resume tap behavior and overflow menu. Do not duplicate its full
title below a card that already carries the title unless it is a deliberate different
card variant. Limit the resume shelf to a useful portion of the page; leave the next
section discoverable. Hero transitions must preserve a centered, unclipped logo and
never show fallback text behind a successfully loaded transparent logo.

**Shelves and category cards:** header 18/24 sp; header-to-row gap 10 dp; shelf gap
between items 10 dp; start/end gutters 16 dp. Reference category collections include
landscape, square and portrait artwork cards with a caption 6 dp below. They are
Nuvio catalog groupings, not additional SAF folder roots. For LionLibrary, use existing
Movies, TV shows, Anime and genre destinations with optional local-artwork montages;
do not require new remote discovery data to render them.

### Poster and grid cards

- Shelf width **126 dp**, configured preview height **189 dp**, corners **12 dp**.
  Actual shelf rendering uses aspect ratio **0.675**, so height is about **186.7 dp**;
  the preview's nominal 2:3 height is not the exact rendered shelf formula.
- Poster image crops within its shape. Logo images use Fit; never stretch a logo.
- Shelf caption: bodyMedium 14 sp, one line with ellipsis, followed by muted release
  caption; 6 dp vertical item gaps. Grid captions can use a different two-line block.
- Vertical grid uses **12 dp** column gaps and three columns on this phone.
  Source grid breakpoints: 4 at 840, 5 at 1000, 6 at 1200, 7 at 1400 dp.
- Grid tiles fill available width rather than retaining shelf width. On this phone
  a three-column tile is approximately 104 dp wide after 16 dp gutters and gaps.
- Tap opens Details. Long press on a saved poster revealed an enlarged poster
  preview, title/date and watched/library actions. No mutation was selected.
- Some captured posters include IMDb/other rating strips baked into supplied artwork.
  They are **not proof of a native multi-rating footer component** to copy.

**Proposed:** keep our adaptive grid and filters. Use consistent shape, image ratio,
baseline and one title location. At 200% text or narrow widths, allow fewer columns
and readable captions instead of copying Nuvio's fixed three-column minimum.
Watched/watchlist marks must have semantics and never change file/history identity.

### Search

**Observed:** large Search heading, dark filled outlined field, then Discover with
type/catalog selectors. An empty remote catalog has a tonal explanation card.
Focus shows recent searches when the query is blank. Typing Superman showed skeleton
poster rows, then movie and series shelves. The keyboard replaces the bottom area;
the floating app bar is hidden in the keyboard captures.

**Source:** 6 dp between header and field; 14 dp below field. Input uses 12 dp
corners, bodyLarge 15 sp, single line, accent cursor/focus border, outlined default
border and a trailing clear control when nonblank. Standard Material field content
padding is used; it is not a custom screenshot-derived 60 dp fixed height. Query
debounce is **350 ms**. Header/field is sticky. Empty/error/offline states are distinct.
Recent rows use a lightweight full-row action plus a separate remove icon, not cards.

**Proposed:** style our local search input and retain its existing query/category
semantics. Replace remote catalog selectors with the already-supported local filters.
Idle content may show local browsing guidance or existing categories; recent searches
are an optional feature requiring an explicit small storage/privacy design later.
Do not show trending/recommendation/loading placeholders if no such local request is
running. Return from Details to the prior query, results and scroll position.

### Library

**Observed:** large heading and actions → source tabs → sort chip → Series shelf.
Alternate grid adds an All types dropdown alongside the sort chip. Saved and Cloud
tabs are not Movies and Shows folder selectors.

Source tab chips use 18 dp radius, 14 dp horizontal / 8 dp vertical padding, 8 dp
gaps, labelMedium typography and a 1 dp accent border at 45%. Selected fill is the
theme's primaryContainer (Amber focus background `#3D2D1A`), with selected semibold
versus normal unselected labels. Generic sort/filter dropdowns use 12 dp
corners, 12 dp horizontal / 8 dp vertical padding, labelLarge, 6 dp text/chevron gap,
and an 18 dp downward chevron.

**Sort sheet observed:** inset modal, handle, title, four full-width choices; selected
choice has a warm fill, stronger text and a trailing check. It dismisses through
Back or outside tap. We inspected and dismissed without selecting a different sort.

**Proposed:** keep all our existing filter dimensions and sort values, including
watchlist, watch status, genre, exact year, rating and discovery date. Present a
compact primary filter row and progressively disclose the rest in the existing
filter surface. Always show active filters and a clear/reset affordance. Preserve
grid scrolling and selected filters on return. Do not add redundant source tabs,
downloads or another folder model to imitate the reference.

### Settings

**Observed root structure:** Account, General, About and Advanced groups. Root rows
have an orange icon tile, a clear title, muted explanatory text and optional trailing
status. Related rows share one tonal container with inset separators. Subpages use
the same header, group labels, switches, fields and action vocabulary.

**Source geometry:** phone group corner **12 dp**, tablet **16 dp**, 0.5 dp subtle
border. Row padding **16 dp horizontal / 14 dp vertical**; icon tile **36 dp** with
12 dp corners and accent at 12%; icon **24 dp** where explicitly sized; tile-to-text
gap **14 dp**. Title bodyLarge 15 sp with medium weight; description bodyMedium
14 sp, 2 dp below title, muted at an additional 92% opacity. Dividers start at
**66 dp** on phone. Tablet row padding 20/16 dp, tile 42 dp and text gap 16 dp.

Switch rows allocate remaining width to title/description, with **4 dp** text gap,
**12 dp** trailing text clearance and a Material switch. Checked track is accent;
unchecked track is outline, thumb muted. Text can wrap and row height follows it.
Chip rows wrap with 8 dp horizontal/vertical gaps. Secret inputs have password
transformation, a labeled visibility icon, error state and keyboard options.

**Proposed LionLibrary grouping, retaining current options:**

| Group | Existing controls to retain | Visual treatment |
| --- | --- | --- |
| Metadata | TMDB key, verification/save state | Labeled masked field, readable helper/error, one action |
| Library folders | Movies and Shows pickers and their current access status | Two consistent rows; shortened visible path with accessible full name/status |
| Playback | Existing VLC and external-player overrides | Shared switch rows; explanatory copy describes consequences |
| Scan | Scan Library, progress, cancellation and results | One prominent action, inline progress/status; no extra repair dashboard |
| History | Clear watch history | Destructive row with existing confirmation; metadata/files unaffected |
| About | Version, credits and notices | Quiet rows/links; correct bundled font attribution |

Do not turn Nuvio's Layout, tracking, content plugins, custom theme, notification,
account or membership options into requirements for LionLibrary. We are documenting
their control patterns, not expanding our Settings feature set.

### Details — movie and series, excluding episode list

**Observed hierarchy:** edge-to-edge backdrop → centered logo → genres → wide
white Play/Resume button and circular overflow → concise metadata → credit/synopsis
→ available supporting sections. Scrolling replaces the hero context with an opaque
header containing Back, compact logo/title and saved action. Main navigation is absent.

| Element | Source phone value / behavior |
| --- | --- |
| Hero | `width × 1.33`, bounded 420–760 dp; on this phone about 490 dp |
| Backdrop | Crop, 1.08 scale; scroll translation at half the scroll offset |
| Bottom fade | 320 dp, transparent through progressively stronger background stops |
| Hero content | 18 dp horizontal, 8 dp bottom padding |
| Logo | 60% content width, Fit, 80 dp height; genre gap 8 dp |
| Genres | Up to three, separated by dots; bodyMedium and muted |
| Primary action | 52 dp phone / 56 dp tablet; white pill with dark icon/text; maximum action-group width 420 / 520 dp |
| Action icon and gap | Play icon 18 dp phone / 20 dp tablet, 8 dp label gap; 12 dp to secondary circles |
| Secondary circles | Same size as primary height; watched/saved states; overflow expands actions and reduces primary width |
| Metadata | 14 dp between year/runtime/certification/rating groups; 12 dp between metadata blocks |
| Synopsis | 14/22 sp; three collapsed lines, expand/collapse when needed |
| Section heading | 20 sp phone, 600; 14 dp to section content |
| Cast | 80 dp round portrait within 92 dp item; 16 dp gap; 14 sp name, 12 sp role; 8 dp vertical gap |
| Trailer | 200 dp wide, 16:9, user poster radius (12 dp here), 12 dp gap; 12 sp title and 10 sp year in phone source |
| Extra info | 10 dp vertical row padding; label left, value right, 16 dp gap; 1 dp subtle divider |
| Scrolled header | 56 dp plus top inset; 16 dp side gutters; logo up to 60% width / 240 dp, 42 dp high; 40 dp visual Back/action controls |

Movie example: Superman, Resume, year/runtime/certification/IMDb, director/writer,
synopsis, Production, Cast, Trailers and Movie Details. Series example: a series
logo, genre line, Resume with season/episode code, release span/runtime/certification,
rating and longer writer/synopsis text. Their content differs; the component language
stays consistent. Nuvio's secondary-action reveal is an inline row, **not** a bottom
sheet; the Library sort/type pickers are bottom sheets.

**Proposed:** preserve our local Play/Resume availability, TMDB/Letterboxd meaning,
watchlist and episode actions. Use a FlowRow or another wrapping layout for atomic
metadata groups; never cut a rating/provider name to force a single line. Show an
opaque toolbar as soon as content can scroll behind it. Make the logo fallback
exclusive with the loaded logo. Render local artwork offline; never substitute
remote-only UI requests for our durable cached paths.

Cast/trailers/production/collection sections document the reference's design. They
are optional future data features and should not be fabricated or added to the
current schema merely for visual similarity. **LionLibrary's season selectors,
episode list, episode rows and episode options are preserved.**

### Sheets, dialogs and states

Nuvio Android's shared modal wrapper draws a **28 dp** rounded inner sheet inset
**10 dp**, with a 1 dp edge, rather than a full-width rectangular body. The handle
is **36 × 4 dp**, top gap 10 dp and bottom gap 4 dp. Dropdown heading has 16 dp
horizontal / 14 dp vertical padding; rows have minimum **56 dp** height, 8 dp
inner padding and selected fill/check. Dropdown lists cap height at 420 dp and
scroll. The wrapper is distinct from the general 24 dp sheet-shape token.

**Proposed:** use themed Material dialogs/sheets. Landscape and large text must show
every choice through expansion or scrolling, respect gesture/IME insets, and allow
Back dismissal. destructive confirmation names its effect and offers Cancel. A
cosmetic pass must not silently select a sort, clear history or mark a title watched.

| State | Reference evidence | LionLibrary acceptance |
| --- | --- | --- |
| Loading | Search skeleton rows and Details initial spinner observed; source shared skeleton shapes | Keep geometry stable; preserve existing art/content during refresh |
| No results | Empty remote catalog observed | Explain local query/filter result; offer an applicable recovery action |
| Offline/error | Source paths inspected; not induced on phone | Separate network metadata errors from locally playable media |
| Missing art/logo | Source fallback paths | Local placeholder/title; success removes fallback permanently until file changes |
| Unidentified local file | LionLibrary requirement, not a Nuvio screen claim | Visible filename and local playback; missing remote metadata is not a blank card |
| Disabled/unavailable | Source controls | Readable state and explanation; no misleading Play action |
| Selection | Sort/type sheets, chips, navigation observed | Semantic selected state plus visible cue; color alone is insufficient |
| Long text | Wrapped Settings description and series credits observed | Grow/wrap text; keep actions reachable at 200% |


## Implementation sequence from the 2026-10 pass (historical)

Kept for context; this pass is finished.


1. **Shared theme/components:** consolidate spacing, shape, all typography roles,
   header, poster, action, input, chip, Settings row and sheet; use previews for
   loaded/missing/long-text/large-font states. No schema or scanner changes.
2. **Home and navigation:** fix hero geometry and transitions, restyle Jump Back In
   and existing category shelves; preserve destinations and semantics.
3. **Library and Search:** align headers/fields/chips/posters; preserve filters,
   sorting, local results, query state and card actions.
4. **Settings:** restyle existing groups, inputs, switches, scan feedback and
   confirmation; retain the simpler current option set.
5. **Details:** align hero/actions/metadata/synopsis/header around the preserved
   episode list. Do not add remote data features to finish a styling task.
6. **Visual acceptance:** same-device screenshots, meaningful affected UI tests,
   existing behavior regression checks and accessibility review. A theme screenshot
   alone is not evidence that scans, resume and offline artwork still work.


Last verified: 2026-11-23 (moved from the archived design reference; reference values are as observed on 2026-10-11). UNVERIFIED: Nuvio values are not re-checked against the app.
