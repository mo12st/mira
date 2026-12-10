# What MIRA takes from Bocchi

Bocchi is Mostafa's music player (github.com/mo12st/Bocchi-The-Music-Player). It is the reference
for how a MIRA screen is *composed*, not for how it is coloured. MIRA keeps its own palette
(Obsidian, Graphite, Ivory, Signal Red) and its own faces; what it takes is the structure.

## The system, in six decisions

1. **One page, one reading column, one gutter.** `PAGE_GUTTER = 16.dp` on every screen
   (`sharedUi/.../ui/components/Common.kt`). Sections stack with a fixed rhythm: section header,
   then content, then 24dp before the next shelf.
2. **A section header is not a card title.** The header is 22sp semibold, sentence case, with an
   optional one-line subtitle in `onSurfaceVariant` (`HomeScreen.kt:975 SectionHeader`). Small
   overline labels in spaced capitals are a *different* rank, used for the page's own groups
   ("CONTINUE LISTENING"), never for shelf names.
3. **Each shelf picks a layout for its content.** `ShelfLayout { CARDS, LIST, VIDEO, GRID, CIRCLES }`
   (`shared/.../data/model/Models.kt:494`). A rail is not the default; a rail is one of five
   answers, and the data decides which. This is the decision MIRA is missing: every section is
   currently the same poster rail.
4. **One card component, variants by content.** `ShelfCard` (`HomeScreen.kt:1430`) is the single
   card; its size comes from constants (`HOME_CARD_WIDTH = 116.dp`, `SHELF_CARD_WIDTH = 150.dp`),
   its corner from `LocalCardRadius`, and a two-item shelf splits the row instead of leaving a
   third of the width empty (`HomeScreen.kt:1234`).
5. **Palette and "look" are separate.** A colour theme says which colours; a look says how they
   are used: surface, corner radius, whether section labels are caps, heading scale and weight
   (`ui/theme/ThemeLook.kt`). `AppTheme { CLASSIC, PAPER, GLASS, POSTER }`, each with its own
   `Shapes`. MIRA has tokens but no look layer, so every screen is the same surface.
6. **Navigation floats; it does not frame.** The bar is a floating pill with a continuous-corner
   shape and a mini player above it (`ui/components/floatingtabbar/`, `GlassNavBar`, `MiniPlayer`).
   Content passes under it, and a bottom fade scrim (`BottomFadeScrim`) keeps the last row legible.

## What MIRA adopts

- The gutter and the section rhythm as constants, not per-screen numbers.
- `ShelfLayout`-style per-section layout choice, driven by what the data is (rail, ranked list,
  grid, landscape row, single large card).
- One card component with size/radius variants, used by Home, Search, Library and Discover.
- Two ranks of heading: page group (spaced caps, small) and shelf name (22sp, sentence case).
- The floating bar with a persistent continue/mini player above it, and a fade scrim behind it.
- The look layer: MIRA's tokens become the palette, and a look decides radius, label style and
  heading scale, so a screen's shape is a decision rather than an accident.

## Components Bocchi has that MIRA does not

| Bocchi | What it does | MIRA today |
| --- | --- | --- |
| `FloatingTabBar` + `GlassNavBar` | floating pill bar, collapsing tab, continuous corners | edge-to-edge stock bottom nav |
| `MiniPlayer` / `ContinueListeningBanner` | persistent now-playing above the bar; a continue card at the top of Home | no persistent bar; continue-watching is a rail only |
| `TopFadeBlur`, `BottomFadeScrim` | content fades under the top and bottom chrome | content collides with the bar |
| `ContinuousCornerShape` | squircle corners that stay concentric at any radius | plain `RoundedCornerShape` |
| `PullToRefresh` | one refresh gesture with its own indicator | none |
| `HeldContextMenu`, `BrowseActionsMenu`, `IosMenu` | one long-press menu used everywhere | per-screen dialogs |
| `IosSwitch` | the one switch, 44dp target | stock switch in some rows |
| skeletons per layout | skeleton keeps the shape of what is coming | one generic skeleton |
| `PausedWhileScrolling` | artwork motion stops while the feed moves | no motion budget at all |
| `MeshGradientBackground`, `ServiceCard` | artwork-free entities (downloads, folders) get a generated tile | blank tile |
| `ThemeLook` | palette vs look | tokens only |
| `AlphabetIndex` | jump bar for long lists | none (Library needs it) |

## Where Bocchi cannot transfer

- **Artwork.** A music player lives on square covers it already has. A film app's hero needs a
  16:9 backdrop, and CloudStream providers return a poster and nothing else. A hero built from a
  poster is the single biggest reason Home reads as stock: the shape is wrong before any styling.
- **Episodes and progress.** Bocchi has tracks; MIRA needs seasons, episodes, watched state and
  resume position, and the rail that carries them is a landscape card with a progress line.
- **Many sources, one page.** Bocchi has one catalogue (YouTube Music, Spotify). MIRA merges
  fifteen providers whose rows mean different things, which is why the page needs a composer and
  dedupe that Bocchi never needs.
- **Video surface.** Player controls, subtitles, next-episode, PiP, cast: nothing in Bocchi maps.
- **Search across sources and filters.** Bocchi searches one catalogue; MIRA's search merges
  providers and needs the type/year/sort sheet.

## Home, concretely

The concept's Home (pages 16-17) and Bocchi agree on the shape: wordmark header, then sections
that each take the layout their content needs, ending where the content ends. MIRA's `MiraHome.kt`
already draws that shape; what it lacks is (a) a section composer that decides what a section
*means* and which layout it takes, (b) backdrops for the hero, and (c) the floating bar and mini
player that make the page feel like one surface rather than a fragment.
