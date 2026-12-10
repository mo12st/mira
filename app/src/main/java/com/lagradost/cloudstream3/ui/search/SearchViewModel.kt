package com.lagradost.cloudstream3.ui.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lagradost.cloudstream3.APIHolder.apis
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKeys
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.amap
import com.lagradost.cloudstream3.mvvm.Resource
import com.lagradost.cloudstream3.mvvm.debugAssert
import com.lagradost.cloudstream3.mvvm.debugWarning
import com.lagradost.cloudstream3.mvvm.launchSafe
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.ui.home.HomeViewModel
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.DataStoreHelper.currentAccount
import com.lagradost.cloudstream3.utils.ProviderHealth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull


data class ExpandableSearchList(
    var list: List<SearchResponse>, var currentPage: Int, var hasNext: Boolean,
)

const val SEARCH_HISTORY_KEY = "search_history"

/** One provider cannot hold the whole search hostage: past this, it counts as not answering. */
private const val SEARCH_PROVIDER_TIMEOUT_MS = 12_000L

/** How close to the window a call must end to count as having run out of it. */
private const val TIMEOUT_SLACK_MS = 250L

class SearchViewModel : ViewModel() {

    /**
     * Where a single provider's search runs. Not a child of the search job, so a call that blocks
     * cannot hold the screen open past its window: the wait ends on time and the abandoned call
     * finishes on its own thread with nothing waiting on it.
     */
    private val providerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _searchResponse: MutableLiveData<Resource<ExpandableSearchList>> =
        MutableLiveData()
    val searchResponse: LiveData<Resource<ExpandableSearchList>> get() = _searchResponse

    private val _currentSearch: MutableLiveData<Map<String, ExpandableSearchList>> =
        MutableLiveData()
    val currentSearch: LiveData<Map<String, ExpandableSearchList>> get() = _currentSearch

    private val _currentHistory: MutableLiveData<List<SearchHistoryItem>> = MutableLiveData()
    val currentHistory: LiveData<List<SearchHistoryItem>> get() = _currentHistory

    private val _searchSuggestions: MutableLiveData<List<String>> = MutableLiveData()
    val searchSuggestions: LiveData<List<String>> get() = _searchSuggestions

    /** Providers that did not answer the current search, so the screen can say so. */
    private val _failedProviders: MutableLiveData<List<String>> = MutableLiveData(emptyList())
    val failedProviders: LiveData<List<String>> get() = _failedProviders

    private var suggestionJob: Job? = null

    private var repos = apis.withLock { apis.map { APIRepository(it) } }

    fun clearSearch() {
        _searchResponse.postValue(Resource.Success(ExpandableSearchList(emptyList(), 0, false)))
        _currentSearch.postValue(emptyMap())
        _failedProviders.postValue(emptyList())
        expandableSearches.clear()
    }

    var lastQuery: String? = null

    /** The merged section's title, set by the screen so expanding it can be recognised. */
    var mergedSectionTitle: String? = null

    /** Save which providers can searched again and which search result page they are on.
     * Maps provider name to search list.
     * @see [HomeViewModel.expandable] */
    private val expandableSearches: MutableMap<String, ExpandableSearchList> =
        java.util.Collections.synchronizedMap(LinkedHashMap())

    /** A copy, so observers never iterate the map while provider threads are writing to it. */
    private fun snapshotSearches(): Map<String, ExpandableSearchList> =
        synchronized(expandableSearches) { LinkedHashMap(expandableSearches) }

    /** The words the merged list is ranked against. */
    private var activeQuery = ""

    private var currentSearchIndex = 0
    private var onGoingSearch: Job? = null

    fun reloadRepos() {
        repos = apis.withLock { apis.map { APIRepository(it) } }
    }

    fun searchAndCancel(
        query: String,
        providersActive: Set<String> = setOf(),
        ignoreSettings: Boolean = false,
        isQuickSearch: Boolean = false,
    ) {
        currentSearchIndex++
        onGoingSearch?.cancel()
        onGoingSearch = search(query, providersActive, ignoreSettings, isQuickSearch)
    }

    fun updateHistory() = ioSafe {
        val items = getKeys("$currentAccount/$SEARCH_HISTORY_KEY")?.mapNotNull {
            getKey<SearchHistoryItem>(it)
        }?.sortedByDescending { it.searchedAt } ?: emptyList()
        _currentHistory.postValue(items)
    }

    /**
     * Fetches search suggestions with debouncing.
     * Waits 300ms before making the API call to avoid too many requests.
     * 
     * @param query The search query to get suggestions for
     */
    fun fetchSuggestions(query: String) {
        suggestionJob?.cancel()
        
        if (query.isBlank() || query.length < 2) {
            _searchSuggestions.postValue(emptyList())
            return
        }
        
        suggestionJob = ioSafe {
            delay(300) // Debounce
            val suggestions = SearchSuggestionApi.getSuggestions(query)
            _searchSuggestions.postValue(suggestions)
        }
    }

    /**
     * Clears the current search suggestions.
     */
    fun clearSuggestions() {
        suggestionJob?.cancel()
        _searchSuggestions.postValue(emptyList())
    }

    /**
     * The sources currently fetching their next page. Several coroutines touch this set at once
     * (the screen, and the merged list asking every source), so it is synchronized, and a name is
     * released in a finally: a source that threw used to stay locked for the rest of the query and
     * its "load more" never worked again.
     */
    private val lock: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    // ExpandableHomepageList because the home adapter is reused in the search fragment
    suspend fun expandAndReturn(name: String): HomeViewModel.ExpandableHomepageList? {
        if (name == mergedSectionTitle) return expandMerged()
        val query = lastQuery ?: return null
        val repo = repos.find { it.name == name } ?: return null
        if (!lock.add(name)) return null

        try {
            expandableSearches[name]?.let { current ->
                debugAssert({ !current.hasNext }) {
                    "Expand called when not needed"
                }

                val nextPage = current.currentPage + 1
                val next = repo.search(query, nextPage)
                if (next is Resource.Success) {
                    val nextValue = next.value
                    expandableSearches[name]?.apply {
                        this.hasNext = nextValue.hasNext
                        this.currentPage = nextPage

                        debugWarning({ nextValue.items.any { outer -> this.list.any { it.url == outer.url } } }) {
                            "Expanded search contained an item that was previously already in the list.\nQuery = $query, ${nextValue.items} = ${this.list}"
                        }

                        // just to be sure we are not adding the same shit for some reason
                        // Avoids weird behavior in the recyclerview by recreating the list
                        this.list = (this.list + nextValue.items).distinctBy { it.url }
                    } ?: debugWarning {
                        "Expanded an item not in search load named $name, current list is ${expandableSearches.keys}"
                    }
                } else {
                    current.hasNext = false
                }

                _searchResponse.postValue(Resource.Success(bundleSearch(expandableSearches)))
                _currentSearch.postValue(snapshotSearches())
            }
        } finally {
            lock.remove(name)
        }

        val item = expandableSearches[name] ?: return null
        return HomeViewModel.ExpandableHomepageList(
            HomePageList(name, item.list),
            item.currentPage,
            item.hasNext
        )
    }

    /** The merged list has no single source behind it, so it asks every source for its next page. */
    private suspend fun expandMerged(): HomeViewModel.ExpandableHomepageList? {
        val names = synchronized(expandableSearches) { expandableSearches.keys.toList() }
        names.forEach { provider ->
            if (expandableSearches[provider]?.hasNext == true) expandAndReturn(provider)
        }

        val snapshot = snapshotSearches()
        val merged = snapshot.values.flatMap { it.list }
        return HomeViewModel.ExpandableHomepageList(
            HomePageList(mergedSectionTitle ?: "", merged),
            snapshot.values.maxOfOrNull { it.currentPage } ?: 0,
            snapshot.values.any { it.hasNext }
        )
    }

    /**
     * One list across every source, ordered by how close each title is to what was asked for: the
     * exact title first, then titles that start with it, then titles that contain it. A result
     * that only matched because a source tagged it loosely is dropped rather than ranked low, and
     * a title two sources both have is kept once.
     */
    private fun bundleSearch(lists: MutableMap<String, ExpandableSearchList>): ExpandableSearchList {
        val query = activeQuery
        val ranked = ArrayList<Pair<SearchResponse, Int>>()
        if (query.isNotBlank()) {
            lists.values.forEach { list ->
                list.list.forEach { item ->
                    titleScore(item.name, query)?.let { ranked.add(item to it) }
                }
            }
        }

        var merged = dedupe(ranked.sortedBy { it.second }.map { it.first })

        if (merged.isEmpty() && query.isNotBlank()) {
            // Nothing carries the whole query in its title. Rather than an empty page for a
            // title spelled differently, take the ones that share a real word with it.
            val words = query.lowercase()
                .split(Regex("[^\\p{L}\\p{N}]+"))
                .filter { it.length > 2 }
            if (words.isNotEmpty()) {
                val byWord = ArrayList<SearchResponse>()
                lists.values.forEach { list ->
                    list.list.forEach { item ->
                        val name = item.name.lowercase()
                        if (words.any { name.contains(it) }) byWord.add(item)
                    }
                }
                merged = dedupe(byWord)
            }
        }

        if (merged.isEmpty() && query.isBlank()) {
            // No query to rank against (a source's own paging), so keep the old round robin.
            return if (lists.size == 1) lists.values.first()
            else ExpandableSearchList(interleave(lists), 1, false)
        }

        rememberSources(lists)
        return ExpandableSearchList(merged, 1, false)
    }

    /**
     * The card names every source that has the title. The list is keyed by the url the card
     * opens, which belongs to one source, so the names are gathered per title and filed under
     * the first url that carries it.
     */
    private fun rememberSources(lists: MutableMap<String, ExpandableSearchList>) {
        MiraSearchSources.clear()
        val urlByTitle = HashMap<String, String>()
        val namesByTitle = HashMap<String, MutableList<String>>()
        lists.forEach { (provider, expandable) ->
            expandable.list.forEach { item ->
                val key = normalizeTitle(item.name)
                if (key.isEmpty()) return@forEach
                urlByTitle.getOrPut(key) { item.url }
                val names = namesByTitle.getOrPut(key) { mutableListOf() }
                if (!names.contains(provider)) names.add(provider)
            }
        }
        namesByTitle.forEach { (key, names) ->
            MiraSearchSources.remember(urlByTitle[key], names)
        }
    }

    private fun dedupe(items: List<SearchResponse>): List<SearchResponse> {
        val seen = HashSet<String>()
        return items.filter { seen.add(normalizeTitle(it.name)) }
    }

    private fun interleave(lists: MutableMap<String, ExpandableSearchList>): List<SearchResponse> {
        val list = ArrayList<SearchResponse>()
        val nestedList = lists.map { it.value.list }
        var index = 0
        while (true) {
            var added = 0
            for (sublist in nestedList) {
                if (sublist.size > index) {
                    list.add(sublist[index])
                    added++
                }
            }
            if (added == 0) break
            index++
        }
        return list
    }

    /** Letters and digits only, so "Spider-Man" and "spiderman" are the same title. */
    private fun normalizeTitle(value: String): String =
        value.lowercase().filter { it.isLetterOrDigit() }

    /** 0 exact, 1 starts with, 2 contains, null when the title does not carry the query at all. */
    private fun titleScore(title: String, query: String): Int? {
        val t = normalizeTitle(title)
        val q = normalizeTitle(query)
        if (t.isEmpty() || q.isEmpty()) return null
        return when {
            t == q -> 0
            t.startsWith(q) -> 1
            t.contains(q) -> 2
            else -> null
        }
    }

    private fun search(
        query: String,
        providersActive: Set<String>,
        ignoreSettings: Boolean = false,
        isQuickSearch: Boolean = false,
    ) =
        viewModelScope.launchSafe {
            val currentIndex = currentSearchIndex
            // Providers are asked for words, so stray and doubled spaces are not part of the query.
            val cleanQuery = query.trim().replace(Regex("\\s+"), " ")
            activeQuery = cleanQuery
            if (cleanQuery.length <= 1) {
                clearSearch()
                return@launchSafe
            }

            if (!isQuickSearch) {
                val key = cleanQuery.hashCode().toString()
                setKey(
                    "$currentAccount/$SEARCH_HISTORY_KEY",
                    key,
                    SearchHistoryItem(
                        searchedAt = System.currentTimeMillis(),
                        searchText = cleanQuery,
                        type = emptyList(), // TODO implement tv type
                        key = key,
                    )
                )
            }

            _searchResponse.postValue(Resource.Loading())
            _currentSearch.postValue(emptyMap())
            _failedProviders.postValue(emptyList())
            expandableSearches.clear()

            lastQuery = cleanQuery

            withContext(Dispatchers.IO) { // This interrupts UI otherwise
                val failed = java.util.Collections.synchronizedList(mutableListOf<String>())
                repos.filter { a ->
                    (ignoreSettings || (providersActive.isEmpty() || providersActive.contains(a.name))) && (!isQuickSearch || a.hasQuickSearch)
                }.amap { a -> // Parallel
                    // A provider that hangs used to hold the whole search open until its own
                    // timeout ran out. Each one now gets a fixed window and is reported if it misses it.
                    val startedAt = System.currentTimeMillis()
                    val search = try {
                        // The window has to be the caller's. A provider that blocks ignores
                        // cancellation, and one dead source held a search open for 18.4 s against
                        // this 12 s window. The call runs on its own scope, so the wait ends on
                        // time and the abandoned call finishes where nothing is waiting for it.
                        val work = providerScope.async {
                            if (isQuickSearch) a.quickSearch(cleanQuery) else a.search(cleanQuery, 1)
                        }
                        val answered = withTimeoutOrNull(SEARCH_PROVIDER_TIMEOUT_MS) {
                            work.await()
                        }
                        if (answered == null) work.cancel()
                        answered.also { result ->
                            val took = System.currentTimeMillis() - startedAt
                            // A null here is two different events: the provider ran out of its
                            // window, or it answered with nothing. The elapsed time is what tells
                            // them apart, so a source that answers "no results" quickly is not
                            // recorded as having timed out.
                            if (result != null) {
                                ProviderHealth.success(a.name, took)
                            } else if (took >= SEARCH_PROVIDER_TIMEOUT_MS - TIMEOUT_SLACK_MS) {
                                ProviderHealth.timeout(a.name, took)
                            } else {
                                ProviderHealth.success(a.name, took)
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        ProviderHealth.failure(a.name, System.currentTimeMillis() - startedAt, t)
                        null
                    }
                    if (currentSearchIndex != currentIndex) return@amap
                    if (search is Resource.Success) {
                        val searchValue = search.value
                        expandableSearches[a.name] =
                            ExpandableSearchList(searchValue.items, 1, searchValue.hasNext)
                    } else {
                        failed.add(a.name)
                        _failedProviders.postValue(failed.toList())
                    }

                    _currentSearch.postValue(snapshotSearches())
                }

                if (currentSearchIndex != currentIndex) return@withContext // this should prevent rewrite of existing data bug

                val snapshot = snapshotSearches()
                _currentSearch.postValue(snapshot)
                // Whatever happens while bundling, the screen must leave "Searching".
                val list = try {
                    bundleSearch(snapshot.toMutableMap())
                } catch (t: Throwable) {
                    ExpandableSearchList(emptyList(), 1, false)
                }

                _searchResponse.postValue(Resource.Success(list))
            }
        }
}
