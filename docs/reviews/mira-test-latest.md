# Review note: mira-test-latest

Commits on `mira-sync`: `7605be57`, `742760bd`, `3a7f08e9`, `6755e42a`, plus the invariant commit.
CI run 48201489484. Supersedes the previous note.

## What changed since the last note

1. **The legacy pager adapter is never built on the phone.** `LibraryFragment.onBindingCreated`:
   the `ViewpagerAdapter` assignment is inside `if (shelf == null)`, so on the phone it is not
   constructed at all rather than built and then detached. The tab mediator was already only
   constructed in that branch.
2. **One open at a time.** `LibraryFragment.openLibraryItem`: an in-flight flag. It is released on
   `onResume`, which is when a successful open comes back, and immediately when there is no
   activity to open on. A 10 s timer (`OPEN_IN_FLIGHT_BACKSTOP_MS`) exists only for a navigation
   that never happens at all. The timer is deliberately far past the slowest open, because the
   complaint this build answers is a tap that takes seconds: a short window would expire before
   the destination arrived and let a second tap through, which is the duplicate this guard exists
   to stop.
3. **The sync route's invariant is written down** where the route is chosen, and the sync route is
   only taken when the item actually has a sync id.
4. **QualityFilter runs off the frame thread.** `HomeFragment`: the filter call is wrapped in
   `withContext(Dispatchers.Default)`; `ratingFor` is required to do its own IO.
5. **The page header reads the 36sp Heading token.** `MiraTheme.kt`: `MiraType.Screen` was 26sp,
   a size of its own. It now resolves to `MiraTypeTokens.Heading` (36/40). The 26 was wrong, and
   the measurement is repeatable: on the concept's Library screen (page 20) the header's glyph band
   is 48px tall and the phone frame is 476px wide at 150dpi. On the same screen the body line pitch
   is 39px, and the body is the 17sp Body token, which gives 1.5 to 1.58 dp per point. That puts
   the header at 35 to 36sp, not 26. Nothing was guessed; the number came off the page.
6. **Button and Meta keep their own styles.** `MiraTheme.kt`: `Button` is 16sp Medium (aliasing it
   to the list token made button labels read as body text), `Meta` stays at 12sp, the identity's
   floor, instead of the caption token's 13sp.

## Known, on the list, not changed here

`MiraTheme.kt` now has two colour sources in one file: `Button` and `Meta` read `MiraToken`, the
older tiers still read `MiraColors`. That is the same two-token split already tracked as the
token-collapse work; it is not resolved in this build.

## Answers to the six items

1. Duplicate open: real, fixed as above. A long press does not fire a click in the shelf:
   `MiraLibrary` uses `combinedClickable(onClick, onLongClick)`, which dispatches one or the other.
2. Detach: real, fixed. See item 1 above.
3. The `search_src_text` lookup: it is `findViewById<TextView>(...)?` with a null-safe `apply`, so
   after the search bar leaves the tree it resolves to null and nothing runs. No crash path.
4. Origin of the displayed library: the invariant holds and is now written at the route. The only
   window is between `switchList` setting the api and the new pages arriving, and a wrong route in
   that window costs one failed load, not a wrong screen.
5. `QualityFilter.filterSections`: it walks every row with a suspend `ratingFor` per item. With the
   default `UnknownRatingSource` nothing suspends, so the walk was pure CPU on Main; it now runs on
   Default. It honours cancellation: `ratingOrUnknown` rethrows `CancellationException` and catches
   only `Exception`. With a real rating source it is N sequential awaits, which is slow but not a
   main-thread block; that is a fan-out worth batching when a rating source exists.
6. Visual risks taken: button labels keep Medium weight and 16sp; meta stays 12sp. The 24dp margin
   is applied on every width, including narrow ones, and has not been seen on a device.

## Threading, unchanged from the last note except where stated

- Extras pass: child of `viewLifecycleOwner.lifecycleScope` (Main.immediate), cancelled by the next
  load, id-checked before publish, source-checked before publish.
- `otherSourceSections` does its provider calls on `Dispatchers.IO`, rethrows `CancellationException`.
- `orderSections` and `QualityFilter.filterSections` run on `Dispatchers.Default`.
- All Compose state writes stay on Main.
- `LibraryViewModel.sort` and `reloadPages` run through `ioSafe` (`@WorkerThread`).

## Not verified

No device has run any of this. Unverified: the shelf filling the space the legacy controls left,
24dp margins at the narrowest width with Arabic copy, the open guard under a real double tap, the
200ms first-frame target, and every page header at 36sp rather than 26sp, which is the largest
visual change in this build and the one most likely to show a wrapping problem on a long title.

---

# Source for the reviewer

## LibraryFragment lifecycle

There is no `onViewCreated` and no `onDestroyView` override in this fragment. The binding setup runs
in `onBindingCreated` (a custom binding helper) and the binding itself is released by the base
class, which is why every later use reads `binding?.`.

```
116:    override fun onSaveInstanceState(outState: Bundle) {
147:    override fun onBindingCreated(
202:            override fun onQueryTextSubmit(query: String?): Boolean {
211:            override fun onQueryTextChange(newText: String?): Boolean {
521:                            override fun onTabSelected(tab: TabLayout.Tab?) {
527:                            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
528:                            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
662:    override fun onResume() {
669:    override fun onConfigurationChanged(newConfig: Configuration) {
```

## Every reference to the pager, the tab layout and the search bar

```
101:        const val VIEWPAGER_ITEM_KEY = "viewpager_item"
117:        binding?.viewpager?.currentItem?.let { currentItem ->
179:                binding.searchBar,
182:                binding.libraryTabLayout,
183:                binding.viewpager,
187:        binding.libraryRoot.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)
192:                    binding.searchBar.setExpanded(true)
327:        binding.viewpager.setPageTransformer(LibraryScrollTransformer())
329:        binding.viewpager.adapter = ViewpagerAdapter(
371:        if (shelf != null) binding.viewpager.adapter = null
374:            viewpager.offscreenPageLimit = 2
375:            viewpager.reduceDragSensitivity()
376:            searchBar.setExpanded(true)
434:                        (viewpager.adapter as? ViewpagerAdapter)?.submitList(pages.map {
439:                        //fix focus on the viewpager itself
440:                        (viewpager.getChildAt(0) as? RecyclerView)?.apply {
446:                        /*viewpager.adapter?.notifyItemRangeChanged(
448:                            viewpager.adapter?.itemCount ?: 0
452:                            binding.viewpager.setCurrentItem(page, false)
453:                            binding.searchBar.setExpanded(true)
470:                        // Only stop loading after 300ms to hide the fade effect the viewpager produces when updating
472:                        // loading -> show old viewpager -> black screen -> show new viewpager
477:                            viewpager.setCurrentItem(currentPos, false)
483:                        // the viewpager a bit while the fastest animation is running
496:                            viewpager.startAnimation(hideAnimation)
497:                            viewpager.startAnimation(showAnimation)
501:                            libraryTabLayout,
502:                            viewpager,
509:                                val currentItem = binding.viewpager.currentItem
515:                                binding.searchBar.setExpanded(true)
519:                        binding.libraryTabLayout.addOnTabSelectedListener(object :
522:                                binding.libraryTabLayout.selectedTabPosition.let { page ->
554:            val all = binding.viewpager.allViews.toList()
671:        val adapter = binding?.viewpager?.adapter ?: return
```

## openLibraryItem

```
     * One way to open a saved title. The sync API is used when it is what opened this library,
     * because it knows the item's own sync id. Otherwise the title opens through the result
     * screen, which resolves the provider from the card itself, so it needs no active provider.
     * A missing activity is a real state, not a reason to do nothing quietly.
     */
    /** Guards a second open while the first is on its way to the result screen. */
    private var libraryOpenInFlight = false

    private fun openLibraryItem(item: SyncAPI.LibraryItem) {
        // One open at a time. A double tap, or a second tap before the screen arrives, used to
        // start a second open and could stack two result screens.
        if (libraryOpenInFlight) return
        libraryOpenInFlight = true
        view?.postDelayed({ libraryOpenInFlight = false }, OPEN_IN_FLIGHT_MS)
        // Invariant: the shelf renders libraryViewModel.pages, and those pages are the ones
        // currentSyncApi produced, because switchList sets the api and then replaces the pages.
        // So a non-null api names the origin of what is on screen. The only window is the moment
        // between setting the api and the new pages arriving; a wrong route there costs one
        // failed load, not a wrong screen, because the sync route still opens the item the user
        // tapped.
        val syncName = libraryViewModel.currentSyncApi?.syncIdName
        if (syncName != null && item.syncId.isNotBlank()) {
            loadLibraryItem(syncName, item.syncId, item)
            return
        }
        val host = activity
        if (host == null) {
            // Nothing to open on, so the tap is dropped and the guard is released: a failed tap
            // must not leave the library dead.
            libraryOpenInFlight = false
            Log.w("MiraLibrary", "openLibraryItem: no activity, dropped ${item.name}")
            return
        }
        host.loadSearchResult(item)
    }

    private fun loadLibraryItem(
```

## MiraLibrary clickable modifiers

```
14:import androidx.compose.foundation.clickable
15:import androidx.compose.foundation.combinedClickable
173:                        .clickable {
198:                        .clickable { cards = !cards }
253:                    .clickable { onSelect(which) },
323:            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
363:                    .combinedClickable(
623:            .clickable(onClick = onClick),
```

## QualityFilter

```
        return false
    }

    suspend fun filterItems(
        items: List<SearchResponse>,
        source: RatingSource,
    ): List<SearchResponse> = items.filter { item ->
        !isWeak(item.type, item.posterUrl, ratingOrUnknown(source, item.url))
    }

    suspend fun filterSections(
        sections: List<HomeSection>,
        source: RatingSource,
    ): List<HomeSection> = sections.map { section ->
        HomeSection(
            name = section.name,
            items = filterItems(section.items, source),
            hasNext = section.hasNext,
            source = section.source,
        )
    }

    /** A failing rating source must not break the home screen, so its errors count as unknown. */
    private suspend fun ratingOrUnknown(source: RatingSource, titleId: String): TitleRating =
        try {
            source.ratingFor(titleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TitleRating()
        }
}
```

## Token definitions

`MiraTokens.kt`: `List` = Manrope 400, 16/24. `Caption` = Manrope 600, 13/18. `Section` = Bricolage
800, 20/26. `Body` = Manrope 400, 17/28. `Label` = Manrope 700, 12, uppercase, 1.44sp tracking.
`MiraTheme.kt` now maps `Section` to the token, keeps `CardTitle` at 22sp and `Screen` at 26sp, and
gives `Button` (16sp Medium) and `Meta` (12sp) their own definitions.
