# Review note: mira-test-latest

Commits on `mira-sync`: `7605be57`, `742760bd`, `3a7f08e9`. CI run 48199799856.
Supersedes the note for commit `164c4e7e`.

## What changed

1. **The legacy library leaves the tree.**
   `ui/library/LibraryFragment.kt`, `onBindingCreated`: the stock search bar, sort FAB, random
   button, tab strip and pager are removed from their parents with `removeView`, not hidden, so
   their space collapses. The `pages` observer now runs the legacy `submitList`, the tab mediator
   and the pager setup only when the MIRA shelf is absent (TV layout). The phone library is built
   once.

2. **One opener for a saved title.**
   `LibraryFragment.openLibraryItem`: picks the sync API when one opened this library, otherwise
   the result screen. A null activity logs instead of silently doing nothing.

3. **Home: the extras pass owns itself.**
   `ui/home/HomeFragment.kt`: fields `homeExtrasJob` and `homeLoadId`; the pass launched after the
   first publish is stored, cancelled by the next load, and publishes only when its id is still
   current and the selected api name has not changed since it started.

4. **Home: cancellation is not swallowed.**
   `HomeFragment.otherSourceSections`: the per-provider `runCatching` became
   `try / catch (CancellationException) rethrow / catch (Exception) emptyList`. An ordinary failure
   still costs only its own rows; the six-second budget now actually stops the walk.

5. **Home: the merge is off the frame thread.**
   `orderSections(sections + extras)` runs in `withContext(Dispatchers.Default)`. The Compose state
   write stays on Main.

6. **Type and margins come from one place.**
   `ui/mira/MiraTheme.kt`: `Section`, `RowTitle`, `Body`, `Button`, `Meta`, `Label` now resolve to
   `MiraTypeTokens`; `MiraSpace.Screen` resolves to `MiraScale.ScreenMargin`.
   `MiraTokens.kt`: `ScreenMargin` 16 to 24. Hero, page-header, card-title and wordmark tiers keep
   their measured sizes.

7. **Motion tiers get their rule.**
   `MiraTokens.kt`: the five durations are documented by use. Press answers a tap and nothing
   longer may answer a tap; State for a control changing what it already shows; Enter for content
   into a screen already up; Page for a screen or sheet arriving; Hero for splash and intro only.

8. **Navigation failures name themselves.**
   `utils/UIHelper.kt`: `Log.w` when there is no nav controller (a lifecycle race), `Log.e` with
   the destination id and the throwable class on a thrown failure. `logError` still prints the
   stack for the same throwable, so the added line carries only the id.

## Concurrency and threading

- The extras pass is a child of `viewLifecycleOwner.lifecycleScope` (Main.immediate). It is
  cancelled by the next load, so two passes cannot both publish. The id check covers the case a
  cancellation cannot: work already past its last suspension point when the next load started.
- The selected-source check is separate from the id, because a source switch can reuse a load.
- `otherSourceSections` runs its provider calls on `Dispatchers.IO` and returns to Main.
  Cancellation propagates: `CancellationException` is rethrown, never caught as a failure.
- `orderSections` and the dedupe run on `Dispatchers.Default`. `QualityFilter.filterSections` is
  suspend and does its own IO; it was not moved.
- Compose state writes (`homeComposeState`, `miraState`) stay on Main. No UI state write moved to
  IO.
- `LibraryViewModel.sort` and `reloadPages` run through `ioSafe` (`@WorkerThread`), unchanged.
- The library tap path does two SharedPreferences reads and posts a navigation. No network, no
  provider call, no disk fan-out.

## Not verified

- Anything on a device. Not one of these has been seen running: that the shelf fills the space the
  legacy controls left, that a saved title opens with no sync API, that a source switch mid-load
  no longer paints a stale page, that 24dp margins fit at 360dp with Arabic copy.
- Whether the library is measurably faster. The double build is gone by construction, but the
  first-frame target of 200ms is unmeasured.
- The card-title (22sp) and page-header (26sp) tiers were left at their measured sizes. Whether the
  concept's page header is 26 or 36 could not be settled from the PDF text geometry, so nothing
  was guessed.
- The padding sweep onto `MiraScale` is not done. Eleven files still hardcode their spacing, so the
  24dp margin reaches the four screens that read the token and not the rest.
