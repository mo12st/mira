# Review note: mira-test-latest

Build: `mira-test-latest`, commit `164c4e7e` on `mira-sync`, CI run 48197006513.
APK sha256 `c40e16d9725eb636eaeb00acc1b3742a1c24e35f76f3069e9439e3659fcfcb3e`, signing cert unchanged.

## What changed

1. **One library on the library screen.**
   `ui/library/LibraryFragment.kt`, `onBindingCreated`: on the phone layout the stock
   `searchBar`, `sortFab`, `libraryRandom`, `libraryTabLayout` and `viewpager` are set to
   `View.GONE`. The MIRA shelf is now the only library and its sort chip the only sort control,
   so the legacy `sortChangeClickListener` cannot fire.

2. **A saved title opens with no sync API selected.**
   `ui/library/LibraryFragment.kt`, `onOpen` lambda: previously the whole open was inside
   `currentSyncApi?.syncIdName?.let { }`, so with no sync API the tap did nothing at all. It now
   falls back to `activity?.loadSearchResult(item)` when no sync API is set.

3. **Navigation failures name themselves.**
   `utils/UIHelper.kt`, `Activity?.navigate`: logs the destination id and the throwable class and
   message in the catch, and logs an explicit line when there is no nav controller (the silent
   case where the tap produces nothing). Logging only, no behaviour change.

## Concurrency and threading

- The tap path is unchanged in threading terms: two `getKey` reads (SharedPreferences, in-memory
  after first load in the process) and then `navigate` posted with `runOnUiThread`. No network,
  no provider call, no disk fan-out on the tap.
- `LibraryViewModel.sort` and `reloadPages` run through `ioSafe`, which is `@WorkerThread` and
  executes on a worker thread. They were already off main; this build does not change them.
- The new nav logging runs on whichever thread calls `navigate`; it only formats a string on the
  failure path.
- Nothing in this build adds a coroutine, a lock, or a new main-thread read.

## Not verified

- That a tap on a saved title actually opens on a device. Code path is now unconditional, but
  only the device shows the destination.
- Whether hiding the legacy views leaves empty space where the search bar and tab strip were.
  The layout heights are unchanged; if the space shows, the next build removes the views from
  the tree instead of hiding them.
- The cause of "a tap opens after a while". This build only makes the failure visible; it does
  not fix a delay.
- That the library screen is faster. The legacy pager adapter is still populated
  (`viewpager.adapter` submitList at `LibraryFragment.kt:433`) even though its views are hidden.
