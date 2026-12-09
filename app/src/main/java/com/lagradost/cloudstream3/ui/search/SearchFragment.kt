package com.lagradost.cloudstream3.ui.search

import android.app.Activity
import android.content.Intent
import android.content.DialogInterface
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AbsListView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SearchView
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.doOnLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.lagradost.cloudstream3.APIHolder.getApiFromNameNull
import com.lagradost.cloudstream3.AllLanguagesName
import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKeys
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainActivity
import com.lagradost.cloudstream3.MainActivity.Companion.afterPluginsLoadedEvent
import com.mira.app.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import android.widget.FrameLayout
import com.mira.app.databinding.FragmentSearchBinding
import com.mira.app.databinding.HomeSelectMainpageBinding
import com.lagradost.cloudstream3.mvvm.Resource
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.mvvm.observe
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.ui.BaseAdapter
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.home.HomeFragment
import com.lagradost.cloudstream3.ui.home.HomeFragment.Companion.bindChips
import com.lagradost.cloudstream3.ui.home.HomeFragment.Companion.currentSpan
import com.lagradost.cloudstream3.ui.home.HomeFragment.Companion.loadHomepageList
import com.lagradost.cloudstream3.ui.home.HomeFragment.Companion.updateChips
import com.lagradost.cloudstream3.ui.home.HomeViewModel
import com.lagradost.cloudstream3.ui.home.ParentItemAdapter
import com.lagradost.cloudstream3.ui.mira.MiraContentFilter
import com.lagradost.cloudstream3.ui.mira.MiraSearchScreen
import com.lagradost.cloudstream3.ui.result.FOCUS_SELF
import com.lagradost.cloudstream3.ui.result.START_ACTION_LOAD_EP
import com.lagradost.cloudstream3.ui.result.START_ACTION_RESUME_LATEST
import com.lagradost.cloudstream3.ui.result.setLinearListLayout
import com.lagradost.cloudstream3.ui.setRecycledViewPool
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLandscape
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import androidx.navigation.findNavController
import com.lagradost.cloudstream3.utils.MiraKeys
import com.lagradost.cloudstream3.utils.AppContextUtils.filterProviderByPreferredMedia
import com.lagradost.cloudstream3.utils.AppContextUtils.filterSearchResultByFilmQuality
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiProviderLangSettings
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiSettings
import com.lagradost.cloudstream3.utils.AppContextUtils.loadSearchResult
import com.lagradost.cloudstream3.utils.AppContextUtils.ownHide
import com.lagradost.cloudstream3.utils.AppContextUtils.ownShow
import com.lagradost.cloudstream3.utils.AppContextUtils.setDefaultFocus
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.main
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.DataStoreHelper.currentAccount
import com.lagradost.cloudstream3.utils.SubtitleHelper
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.attachBackPressedCallback
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.detachBackPressedCallback
import com.lagradost.cloudstream3.utils.UIHelper.dismissSafe
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding
import com.lagradost.cloudstream3.utils.UIHelper.getSpanCount
import com.lagradost.cloudstream3.utils.UIHelper.hideKeyboard
import java.util.Locale
import java.util.concurrent.locks.ReentrantLock
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.lagradost.cloudstream3.ui.mira.MiraDiscover
import com.lagradost.cloudstream3.ui.mira.MiraDiscoverActions
import com.lagradost.cloudstream3.ui.mira.MiraDiscoverState
import com.lagradost.cloudstream3.ui.mira.MiraSearchSection

/**
 * The MIRA search screen draws the whole page. While this is true the stock field, chips, history
 * and result list are hidden and the old layout is only a host for the compose surface.
 */
private const val MIRA_SEARCH_SHOWN = true

class SearchFragment : BaseFragment<FragmentSearchBinding>(
    BaseFragment.BindingCreator.Bind(FragmentSearchBinding::bind)
) {
    companion object {
        fun List<SearchResponse>.filterSearchResponse(): List<SearchResponse> {
            return this.filter { response ->
                if (response is AnimeSearchResponse) {
                    val status = response.dubStatus
                    (status.isNullOrEmpty()) || (status.any {
                        APIRepository.dubStatusActive.contains(it)
                    })
                } else {
                    true
                }
            }
        }

        const val SEARCH_QUERY = "search_query"

        fun newInstance(query: String): Bundle {
            return Bundle().apply {
                if (query.isNotBlank()) putString(SEARCH_QUERY, query)
            }
        }
    }

    private val searchViewModel: SearchViewModel by activityViewModels()
    private var bottomSheetDialog: BottomSheetDialog? = null

    private val speechRecognizerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data: Intent? = result.data
                val matches = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                if (!matches.isNullOrEmpty()) {
                    val recognizedText = matches[0]
                    binding?.mainSearch?.setQuery(recognizedText, true)
                }
            }
        }

    override fun pickLayout(): Int? =
        if (isLayout(TV or EMULATOR)) R.layout.fragment_search_tv else R.layout.fragment_search

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        activity?.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
        bottomSheetDialog?.ownShow()
        if (isLayout(PHONE)) {
            // The phone screen is Compose; the TV layout below still uses the old binding.
            val compose = ComposeView(requireContext()).apply {
                id = View.generateViewId()
                setContent { MiraDiscover(discoverState, discoverActions) }
            }
            // Observers need a live view lifecycle owner, which only exists after this returns.
            compose.post { if (view != null) wireDiscover() }
            return compose
        }
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun onDestroyView() {
        hideKeyboard()
        bottomSheetDialog?.ownHide()
        activity?.detachBackPressedCallback("SearchFragment")
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        searchViewModel.clearSuggestions()
        // Coming back from the Keys page with a key saved: ask again for what is already typed,
        // so the suggestions appear without the person retyping the query.
        if (MiraKeys.tmdbSource() != MiraKeys.Source.None) {
            val typed = binding?.mainSearch?.query?.toString().orEmpty()
            if (typed.length >= 2) searchViewModel.fetchSuggestions(typed)
        }
        afterPluginsLoadedEvent += ::reloadRepos
    }

    override fun onStop() {
        super.onStop()
        afterPluginsLoadedEvent -= ::reloadRepos
    }

    var selectedSearchTypes = mutableListOf<TvType>()
    var selectedApis = mutableSetOf<String>()

    /**
     * Will filter all providers by preferred media and selectedSearchTypes.
     * If that results in no available providers then only filter
     * providers by preferred media
     **/
    fun search(query: String?) {
        if (query == null) return
        if (MIRA_SEARCH_SHOWN) miraQuery.value = query
        searchViewModel.clearSuggestions()
        // don't resume state from prev search
        (binding?.searchMasterRecycler?.adapter as? BaseAdapter<*, *>)?.clearState()
        context?.let { ctx ->
            val default = enumValues<TvType>().sorted().filter { it != TvType.NSFW }
                .map { it.ordinal.toString() }.toSet()
            val preferredTypes = (PreferenceManager.getDefaultSharedPreferences(ctx)
                .getStringSet(this.getString(R.string.prefer_media_type_key), default)
                ?.ifEmpty { default } ?: default)
                .mapNotNull { it.toIntOrNull() ?: return@mapNotNull null }

            val settings = ctx.getApiSettings()

            val notFilteredBySelectedTypes = selectedApis.filter { name ->
                settings.contains(name)
            }.map { name ->
                name to getApiFromNameNull(name)?.supportedTypes
            }.filter { (_, types) ->
                // A provider that does not declare its types can serve any of them. Dropping it
                // used to hide whole sources from every search.
                types.isNullOrEmpty() || types.any { preferredTypes.contains(it.ordinal) }
            }

            searchViewModel.searchAndCancel(
                query = query,
                providersActive = notFilteredBySelectedTypes.filter { (_, types) ->
                    types.isNullOrEmpty() || types.any { selectedSearchTypes.contains(it) }
                }.ifEmpty { notFilteredBySelectedTypes }.map { it.first }.toSet()
            )
        }
    }

    // ---------- Discover (screen 02), phone only ----------

    private val discoverState = MiraDiscoverState()

    private val discoverActions = MiraDiscoverActions(
        onQuery = { text ->
            discoverState.query = text
            if (text.isBlank()) {
                discoverState.suggestions = emptyList()
                searchViewModel.clearSuggestions()
            } else {
                searchViewModel.fetchSuggestions(text)
            }
        },
        onClear = {
            discoverState.query = ""
            discoverState.suggestions = emptyList()
            discoverState.searched = false
            discoverState.sections = emptyList()
            searchViewModel.clearSuggestions()
            searchViewModel.clearSearch()
        },
        onSubmit = { text -> runDiscoverSearch(text) },
        onVoice = { startVoiceSearch() },
        onTypeToggle = { type ->
            val next = discoverState.selectedTypes.toMutableSet()
            if (type == null) next.clear() else if (!next.add(type)) next.remove(type)
            discoverState.selectedTypes = next
            DataStoreHelper.searchPreferenceTags = next.toList()
            if (discoverState.query.isNotBlank()) runDiscoverSearch(discoverState.query)
        },
        onOpenFilter = { discoverState.filterOpen = true },
        onCloseFilter = { discoverState.filterOpen = false },
        onProviderToggle = { name ->
            val next = discoverState.selectedProviders.toMutableSet()
            if (!next.add(name)) next.remove(name)
            discoverState.selectedProviders = next
            DataStoreHelper.searchPreferenceProviders = next.toList()
        },
        onApplyFilter = {
            discoverState.filterOpen = false
            if (discoverState.query.isNotBlank()) runDiscoverSearch(discoverState.query)
        },
        onHistoryOpen = { item -> runDiscoverSearch(item.searchText) },
        onHistoryRemove = { item ->
            removeKey("$currentAccount/$SEARCH_HISTORY_KEY", item.key)
            searchViewModel.updateHistory()
        },
        onHistoryClear = {
            removeKeys("$currentAccount/$SEARCH_HISTORY_KEY")
            searchViewModel.updateHistory()
        },
        onSuggestion = { text -> runDiscoverSearch(text) },
        onOpen = { item ->
            view?.let { root ->
                SearchHelper.handleSearchClickCallback(
                    SearchClickCallback(SEARCH_ACTION_LOAD, root, -1, item)
                )
            }
        },
        onPlay = { item ->
            if (item is DataStoreHelper.ResumeWatchingResult) {
                val id = item.id
                if (id != null) {
                    activity?.loadSearchResult(item, START_ACTION_LOAD_EP, id)
                } else {
                    activity?.loadSearchResult(item)
                }
            } else {
                activity?.loadSearchResult(item, START_ACTION_RESUME_LATEST, null)
            }
        },
        onMore = { name -> ioSafe { searchViewModel.expandAndReturn(name) } },
    )

    /** Every search on this screen goes through the fragment's own provider and type filtering. */
    /** How two sources' copies of one title are recognised as the same title. */
    private fun titleKey(item: SearchResponse): String {
        val name = item.name.trim().lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")
        // A card carries no year, so the type is what keeps a remake apart from the original.
        return "$name|${item.type ?: ""}"
    }

    /** The content filter's own answer, so search, home and the library all ask it the same way. */
    private fun isHiddenItem(item: SearchResponse): Boolean {
        val ctx = context ?: return false
        return MiraContentFilter.isHidden(ctx, item.name, item.type)
    }

    private fun runDiscoverSearch(text: String) {
        if (text.isBlank()) return
        discoverState.query = text
        discoverState.searched = true
        discoverState.suggestions = emptyList()
        searchViewModel.clearSuggestions()
        selectedApis = discoverState.selectedProviders.toMutableSet()
        selectedSearchTypes = discoverState.selectedTypes.toMutableList()
        search(text)
    }

    private fun startVoiceSearch() {
        val ctx = context ?: return
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                showToast(R.string.speech_recognition_unavailable)
            } else {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PROMPT, ctx.getString(R.string.begin_speaking))
                }
                speechRecognizerLauncher.launch(intent)
            }
        } catch (_: Throwable) {
            showToast(R.string.speech_recognition_unavailable)
        }
    }

    private fun wireDiscover() {
        val validApis = context?.filterProviderByPreferredMedia(hasHomePageIsRequired = false)
        discoverState.providers = validApis?.map { it.name } ?: emptyList()
        val storedProviders = DataStoreHelper.searchPreferenceProviders
        discoverState.selectedProviders = if (storedProviders.isEmpty()) {
            discoverState.providers.toSet()
        } else {
            storedProviders.toSet().intersect(discoverState.providers.toSet())
        }

        val availableTypes = validApis
            ?.flatMap { it.supportedTypes }
            ?.distinct()
            ?.filter { it != TvType.NSFW }
            ?: emptyList()
        discoverState.types = availableTypes
        val storedTypes = DataStoreHelper.searchPreferenceTags
        discoverState.selectedTypes = if (storedTypes.isEmpty()) {
            availableTypes.toSet()
        } else {
            storedTypes.toSet().intersect(availableTypes.toSet())
        }

        selectedApis = discoverState.selectedProviders.toMutableSet()
        selectedSearchTypes = discoverState.selectedTypes.toMutableList()

        observe(searchViewModel.currentSearch) { list ->
            val pinnedOrder = DataStoreHelper.pinnedProviders.reversedArray()
            // One card per title: the same title from several sources is shown once, in the
            // first source that has it, and the row names that source.
            val seen = HashSet<String>()
            discoverState.sections = list.entries
                .sortedWith(compareBy { entry ->
                    val index = pinnedOrder.indexOf(entry.key)
                    if (index == -1) Int.MAX_VALUE else index
                })
                .map { (name, data) ->
                    val qualityFiltered =
                        context?.filterSearchResultByFilmQuality(data.list) ?: data.list
                    val items = qualityFiltered.filterSearchResponse()
                        .filter { item -> !isHiddenItem(item) }
                        .filter { item -> seen.add(titleKey(item)) }
                    MiraSearchSection(name, items, data.hasNext)
                }
                .filter { section -> section.items.isNotEmpty() || section.hasNext }
        }
        observe(searchViewModel.searchResponse) { response ->
            discoverState.loading = response is Resource.Loading
            if (response is Resource.Success) discoverState.searched = true
        }
        observe(searchViewModel.currentHistory) { discoverState.history = it }
        observe(searchViewModel.searchSuggestions) { suggestions ->
            discoverState.suggestions = suggestions
            // Without a key the suggestion list is empty every time, which looks like the app
            // having nothing to say. Say why once, and give the way to fix it: the Keys page.
            if (suggestions.isEmpty() &&
                MiraKeys.tmdbSource() == MiraKeys.Source.None &&
                MiraKeys.tmdbOfferPending() &&
                isAdded && !isStateSaved
            ) {
                runCatching {
                    MaterialAlertDialogBuilder(requireContext())
                        .setMessage(R.string.keys_offer_body)
                        .setPositiveButton(R.string.keys_offer_open) { _, _ ->
                            runCatching {
                                MiraKeys.requestKeysPage()
                                requireView().findNavController().navigate(R.id.navigation_settings)
                            }
                        }
                        .setNegativeButton(R.string.keys_offer_later, null)
                        .show()
                    // Only once it is on screen: a dialog that failed to show must not use up the
                    // one offer the person gets.
                    MiraKeys.markTmdbOffered()
                }
            }
        }
        observe(searchViewModel.failedProviders) { discoverState.failedProviders = it }

        searchViewModel.updateHistory()

        // A query can arrive from a deep link or from another screen's search button.
        var pending: String? = arguments?.getString(SEARCH_QUERY)
        if (pending.isNullOrBlank()) pending = MainActivity.nextSearchQuery
        pending?.let { query ->
            if (query.isNotBlank()) {
                runDiscoverSearch(query)
                arguments?.remove(SEARCH_QUERY)
                MainActivity.nextSearchQuery = null
            }
        }
    }


    // Null if defined as a variable
    // This needs to be run after view created

    private fun reloadRepos(success: Boolean = false) = main {
        searchViewModel.reloadRepos()
        context?.filterProviderByPreferredMedia()?.let { validAPIs ->
            bindChips(
                binding?.tvtypesChipsScroll?.tvtypesChips,
                selectedSearchTypes,
                validAPIs.flatMap { api -> api.supportedTypes }.distinct()
            ) { list ->
                if (selectedSearchTypes.toSet() != list.toSet()) {
                    DataStoreHelper.searchPreferenceTags = list
                    selectedSearchTypes.clear()
                    selectedSearchTypes.addAll(list)
                    search(binding?.mainSearch?.query?.toString())
                }
            }
        }
    }

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(
            view,
            padBottom = isLandscape(),
            padLeft = isLayout(TV or EMULATOR)
        )

        // Fix grid
        currentSpan = view.context.getSpanCount()
        binding?.searchAutofitResults?.spanCount = currentSpan
        HomeFragment.configEvent.invoke()
    }

    override fun onBindingCreated(
        binding: FragmentSearchBinding,
        savedInstanceState: Bundle?
    ) {
        reloadRepos()
        binding.apply {
            val adapter =
                SearchAdapter(
                    searchAutofitResults,
                ) { callback ->
                    SearchHelper.handleSearchClickCallback(callback)
                }

            searchRoot.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)?.tag =
                "tv_no_focus_tag"
            searchAutofitResults.setRecycledViewPool(SearchAdapter.sharedPool)
            searchAutofitResults.adapter = adapter
            searchLoadingBar.alpha = 0f
        }
        setupMiraSearch(binding)

        binding.voiceSearch.setOnClickListener { searchView ->
            searchView?.context?.let { ctx ->
                try {
                    if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                        showToast(R.string.speech_recognition_unavailable)
                    } else {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(
                                RecognizerIntent.EXTRA_PROMPT,
                                ctx.getString(R.string.begin_speaking)
                            )
                        }
                        speechRecognizerLauncher.launch(intent)
                    }
                } catch (_: Throwable) {
                    // launch may throw
                    showToast(R.string.speech_recognition_unavailable)
                }
            }
        }

        val searchExitIcon =
            binding.mainSearch.findViewById<ImageView>(androidx.appcompat.R.id.search_close_btn)

        selectedApis = DataStoreHelper.searchPreferenceProviders.toMutableSet()

        binding.searchFilter.setOnClickListener { searchView ->
            searchView?.context?.let { ctx ->
                val validAPIs = ctx.filterProviderByPreferredMedia(hasHomePageIsRequired = false)
                var currentValidApis = listOf<MainAPI>()
                val currentSelectedApis = if (selectedApis.isEmpty()) validAPIs.map { it.name }
                    .toMutableSet() else selectedApis

                val builder =
                    BottomSheetDialog(ctx)

                builder.behavior.state = BottomSheetBehavior.STATE_EXPANDED

                val selectMainpageBinding: HomeSelectMainpageBinding =
                    HomeSelectMainpageBinding.inflate(
                        builder.layoutInflater,
                        null,
                        false
                    )
                builder.setContentView(selectMainpageBinding.root)
                builder.show()
                builder.let { dialog ->
                    val previousSelectedApis = selectedApis.toSet()
                    val previousSelectedSearchTypes = selectedSearchTypes.toSet()

                    val isMultiLang = ctx.getApiProviderLangSettings().let { set ->
                        set.size > 1 || set.contains(AllLanguagesName)
                    }

                    val cancelBtt = dialog.findViewById<MaterialButton>(R.id.cancel_btt)
                    val applyBtt = dialog.findViewById<MaterialButton>(R.id.apply_btt)

                    val listView = dialog.findViewById<ListView>(R.id.listview1)
                    val arrayAdapter = ArrayAdapter<String>(ctx, R.layout.sort_bottom_single_choice)
                    listView?.adapter = arrayAdapter
                    listView?.choiceMode = AbsListView.CHOICE_MODE_MULTIPLE

                    listView?.setOnItemClickListener { _, _, i, _ ->
                        if (currentValidApis.isNotEmpty()) {
                            val api = currentValidApis[i].name
                            if (currentSelectedApis.contains(api)) {
                                listView.setItemChecked(i, false)
                                currentSelectedApis -= api
                            } else {
                                listView.setItemChecked(i, true)
                                currentSelectedApis += api
                            }
                        }
                    }

                    fun updateList(types: List<TvType>) {
                        DataStoreHelper.searchPreferenceTags = types

                        arrayAdapter.clear()
                        currentValidApis = validAPIs.filter { api ->
                            api.supportedTypes.any {
                                types.contains(it)
                            }
                        }.sortedBy { it.name.lowercase() }

                        val names = currentValidApis.map {
                            if (isMultiLang) "${
                                SubtitleHelper.getFlagFromIso(
                                    it.lang
                                )?.plus(" ") ?: ""
                            }${it.name}" else it.name
                        }
                        for ((index, api) in currentValidApis.map { it.name }.withIndex()) {
                            listView?.setItemChecked(index, currentSelectedApis.contains(api))
                        }

                        //arrayAdapter.notifyDataSetChanged()
                        arrayAdapter.addAll(names)
                        arrayAdapter.notifyDataSetChanged()
                    }

                    bindChips(
                        selectMainpageBinding.tvtypesChipsScroll.tvtypesChips,
                        selectedSearchTypes,
                        validAPIs.flatMap { api -> api.supportedTypes }.distinct()
                    ) { list ->
                        updateList(list)

                        // refresh selected chips in main chips
                        if (selectedSearchTypes.toSet() != list.toSet()) {
                            selectedSearchTypes.clear()
                            selectedSearchTypes.addAll(list)
                            updateChips(
                                binding.tvtypesChipsScroll.tvtypesChips,
                                selectedSearchTypes
                            )

                        }
                    }


                    cancelBtt?.setOnClickListener {
                        dialog.dismissSafe()
                    }

                    cancelBtt?.setOnClickListener {
                        dialog.dismissSafe()
                    }

                    applyBtt?.setOnClickListener {
                        //if (currentApiName != selectedApiName) {
                        //    currentApiName?.let(callback)
                        //}
                        dialog.dismissSafe()
                    }

                    dialog.setOnDismissListener {
                        DataStoreHelper.searchPreferenceProviders = currentSelectedApis.toList()
                        selectedApis = currentSelectedApis

                        // run search when dialog is close
                        if (previousSelectedApis != selectedApis.toSet() || previousSelectedSearchTypes != selectedSearchTypes.toSet()) {
                            search(binding.mainSearch.query.toString())
                        }
                    }
                    updateList(selectedSearchTypes.toList())
                }
            }
        }

        val settingsManager = context?.let { PreferenceManager.getDefaultSharedPreferences(it) }
        val isAdvancedSearch = settingsManager?.getBoolean("advanced_search", true) ?: true
        val isSearchSuggestionsEnabled = settingsManager?.getBoolean("search_suggestions_enabled", true) ?: true

        selectedSearchTypes = DataStoreHelper.searchPreferenceTags.toMutableList()

        if (!isLayout(PHONE)) {
            binding.searchFilter.isFocusable = true
            binding.searchFilter.isFocusableInTouchMode = true
        }

        // Hide suggestions when search view loses focus (phone only)
        if (isLayout(PHONE)) {
            binding.mainSearch.setOnQueryTextFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    searchViewModel.clearSuggestions()
                }
            }
        }


        binding.mainSearch.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                search(query)
                searchViewModel.clearSuggestions()

                binding.mainSearch.let {
                    hideKeyboard(it)
                }

                return true
            }

            override fun onQueryTextChange(newText: String): Boolean {
                //searchViewModel.quickSearch(newText)
                val showHistory = newText.isBlank()
                if (showHistory) {
                    searchViewModel.clearSearch()
                    searchViewModel.updateHistory()
                    searchViewModel.clearSuggestions()
                } else {
                    // Fetch suggestions when user is typing (if enabled)
                    if (isSearchSuggestionsEnabled) {
                        searchViewModel.fetchSuggestions(newText)
                    }
                }
                showSearchMessage(null)
                binding.apply {
                    searchHistoryRecycler.isVisible = showHistory
                    searchMasterRecycler.isVisible = !showHistory && isAdvancedSearch
                    searchAutofitResults.isVisible = !showHistory && !isAdvancedSearch
                    // Hide suggestions when showing history or showing search results
                    searchSuggestionsRecycler.isVisible = !showHistory && isSearchSuggestionsEnabled
                }

                return true
            }
        })

        observe(searchViewModel.searchResponse) {
            when (it) {
                is Resource.Success -> {
                    it.value.let { data ->
                        val list = data.list
                        (binding.searchAutofitResults.adapter as? SearchAdapter)?.submitList(
                            list
                        )
                        // An answer that carries nothing is still an answer: say so instead of
                        // leaving the page black with no words on it.
                        showSearchMessage(
                            if (list.isEmpty()) {
                                getString(
                                    R.string.mira_search_empty,
                                    binding.mainSearch.query.toString().trim()
                                )
                            } else {
                                null
                            }
                        )
                    }
                    searchExitIcon?.alpha = 1f
                    binding.searchLoadingBar.alpha = 0f
                }

                is Resource.Failure -> {
                    searchExitIcon?.alpha = 1f
                    binding.searchLoadingBar.alpha = 0f
                    showSearchMessage(getString(R.string.mira_search_failed))
                }

                is Resource.Loading -> {
                    searchExitIcon?.alpha = 0f
                    binding.searchLoadingBar.alpha = 1f
                    showSearchMessage(null)
                }
            }
        }

        val listLock = ReentrantLock()
        observe(searchViewModel.currentSearch) { list ->
            try {
                // https://stackoverflow.com/questions/6866238/concurrent-modification-exception-adding-to-an-arraylist
                listLock.lock()

                val pinnedOrder = DataStoreHelper.pinnedProviders.reversedArray()

                val sortedList = list.toList().sortedWith(compareBy { (providerName, _) ->
                    val index = pinnedOrder.indexOf(providerName)
                    if (index == -1) Int.MAX_VALUE else index
                })

                (binding.searchMasterRecycler.adapter as? ParentItemAdapter)?.apply {
                    // One list, one card per title, and every source that has it named on the
                    // card. Sources are no longer separate sections.
                    MiraSearchSources.clear()
                    val items = ArrayList<SearchResponse>()
                    val addedKeys = HashSet<String>()
                    val urlByKey = HashMap<String, String>()
                    val providersByTitle = LinkedHashMap<String, MutableList<String>>()
                    var anyHasNext = false
                    var maxPage = 0

                    sortedList.forEach { (providerName, providerData) ->
                        val dataList = providerData.list
                        val dataListFiltered =
                            context?.filterSearchResultByFilmQuality(dataList) ?: dataList

                        dataListFiltered.forEach { item ->
                            val key = mergedTitleKey(item.name)
                            val names = providersByTitle.getOrPut(key) { mutableListOf() }
                            if (!names.contains(providerName)) names.add(providerName)
                            if (addedKeys.add(key)) {
                                items.add(item)
                                urlByKey[key] = item.url
                            }
                        }

                        if (providerData.hasNext) anyHasNext = true
                        if (providerData.currentPage > maxPage) maxPage = providerData.currentPage
                    }

                    providersByTitle.forEach { (key, names) ->
                        MiraSearchSources.remember(urlByKey[key], names)
                    }

                    miraResults.clear()
                    miraResults.addAll(items)

                    if (items.isEmpty()) {
                        submitList(emptyList())
                        return@apply
                    }

                    val mergedTitle = getString(R.string.mira_search_results)
                    searchViewModel.mergedSectionTitle = mergedTitle

                    submitList(
                        listOf(
                            HomeViewModel.ExpandableHomepageList(
                                HomePageList(mergedTitle, items),
                                maxPage,
                                anyHasNext
                            )
                        )
                    )
                }
            } catch (e: Exception) {
                logError(e)
            } finally {
                listLock.unlock()
            }
        }


        /*main_search.setOnQueryTextFocusChangeListener { _, b ->
            if (b) {
                // https://stackoverflow.com/questions/12022715/unable-to-show-keyboard-automatically-in-the-searchview
                showInputMethod(view.findFocus())
            }
        }*/
        //main_search.onActionViewExpanded()*/

        val masterAdapter =
            ParentItemAdapter(id = "masterAdapter".hashCode(), { callback ->
                SearchHelper.handleSearchClickCallback(callback)
            }, { item ->
                bottomSheetDialog = activity?.loadHomepageList(item, dismissCallback = {
                    bottomSheetDialog = null
                }, expandCallback = { name -> searchViewModel.expandAndReturn(name) })
            }, expandCallback = { name ->
                ioSafe {
                    searchViewModel.expandAndReturn(name)
                }
            })

        val historyAdapter = SearchHistoryAdaptor { click ->
            val searchItem = click.item
            when (click.clickAction) {
                SEARCH_HISTORY_OPEN -> {
                    if (searchItem == null) return@SearchHistoryAdaptor
                    searchViewModel.clearSearch()
                    if (searchItem.type.isNotEmpty())
                        updateChips(
                            binding.tvtypesChipsScroll.tvtypesChips,
                            searchItem.type.toMutableList()
                        )
                    binding.mainSearch.setQuery(searchItem.searchText, true)
                }

                SEARCH_HISTORY_REMOVE -> {
                    if (searchItem == null) return@SearchHistoryAdaptor
                    removeKey("$currentAccount/$SEARCH_HISTORY_KEY", searchItem.key)
                    searchViewModel.updateHistory()
                }

                SEARCH_HISTORY_CLEAR -> {
                    // Show confirmation dialog (from footer button)
                    activity?.let { ctx ->
                        val builder: AlertDialog.Builder = AlertDialog.Builder(ctx)
                        val dialogClickListener =
                            DialogInterface.OnClickListener { _, which ->
                                when (which) {
                                    DialogInterface.BUTTON_POSITIVE -> {
                                        removeKeys("$currentAccount/$SEARCH_HISTORY_KEY")
                                        searchViewModel.updateHistory()
                                    }

                                    DialogInterface.BUTTON_NEGATIVE -> {
                                    }
                                }
                            }

                        try {
                            builder.setTitle(R.string.clear_history).setMessage(
                                ctx.getString(R.string.delete_message).format(
                                    ctx.getString(R.string.history)
                                )
                            )
                                .setPositiveButton(R.string.sort_clear, dialogClickListener)
                                .setNegativeButton(R.string.cancel, dialogClickListener)
                                .show().setDefaultFocus()
                        } catch (e: Exception) {
                            logError(e)
                        }
                    }
                }

                else -> {
                    // wth are you doing???
                }
            }
        }

        val suggestionAdapter = SearchSuggestionAdapter { callback ->
            when (callback.clickAction) {
                SEARCH_SUGGESTION_CLICK -> {
                    // Search directly
                    binding.mainSearch.setQuery(callback.suggestion, true)
                    searchViewModel.clearSuggestions()
                }
                SEARCH_SUGGESTION_FILL -> {
                    // Fill the search box without searching
                    binding.mainSearch.setQuery(callback.suggestion, false)
                }
                SEARCH_SUGGESTION_CLEAR -> {
                    // Clear suggestions (from footer button)
                    searchViewModel.clearSuggestions()
                }
            }
        }

        binding.apply {
            searchHistoryRecycler.adapter = historyAdapter
            searchHistoryRecycler.setLinearListLayout(isHorizontal = false, nextRight = FOCUS_SELF)
            //searchHistoryRecycler.layoutManager = GridLayoutManager(context, 1)

            // Setup suggestions RecyclerView
            searchSuggestionsRecycler.adapter = suggestionAdapter
            searchSuggestionsRecycler.layoutManager = LinearLayoutManager(context)

            searchMasterRecycler.setRecycledViewPool(ParentItemAdapter.sharedPool)
            searchMasterRecycler.adapter = masterAdapter
            //searchMasterRecycler.setLinearListLayout(isHorizontal = false, nextRight = FOCUS_SELF)

            searchMasterRecycler.layoutManager = GridLayoutManager(context, 1)

            // Automatically search the specified query, this allows the app search to launch from intent
            var sq =
                arguments?.getString(SEARCH_QUERY) ?: savedInstanceState?.getString(SEARCH_QUERY)
            if (sq.isNullOrBlank()) {
                sq = MainActivity.nextSearchQuery
            }

            sq?.let { query ->
                if (query.isBlank()) return@let

                // Queries are dropped if you are submitted before layout finishes
                mainSearch.doOnLayout {
                    mainSearch.setQuery(query, true)
                }
                // Clear the query as to not make it request the same query every time the page is opened
                arguments?.remove(SEARCH_QUERY)
                savedInstanceState?.remove(SEARCH_QUERY)
                MainActivity.nextSearchQuery = null
            }
        }

        observe(searchViewModel.currentHistory) { list ->
            (binding.searchHistoryRecycler.adapter as? SearchHistoryAdaptor?)?.submitList(list)
             // Scroll to top to show newest items (list is sorted by newest first)
            if (list.isNotEmpty()) {
                binding.searchHistoryRecycler.scrollToPosition(0)
            }
        }

        // Observe search suggestions
        observe(searchViewModel.searchSuggestions) { suggestions ->
            val hasSuggestions = suggestions.isNotEmpty()
            binding.searchSuggestionsRecycler.isVisible = hasSuggestions
            (binding.searchSuggestionsRecycler.adapter as? SearchSuggestionAdapter?)?.submitList(suggestions)

            // On non-phone layouts, redirect focus and handle back button
            if (!isLayout(PHONE)) {
                if (hasSuggestions) {
                    binding.tvtypesChipsScroll.tvtypesChips.root.nextFocusDownId = R.id.search_suggestions_recycler
                    // Attach back button callback to clear suggestions
                    activity?.attachBackPressedCallback("SearchFragment") {
                        searchViewModel.clearSuggestions()
                    }
                } else {
                    // Reset to default focus target (history)
                    binding.tvtypesChipsScroll.tvtypesChips.root.nextFocusDownId = R.id.search_history_recycler
                    // Detach back button callback when no suggestions
                    activity?.detachBackPressedCallback("SearchFragment")
                }
            }
        }

        searchViewModel.updateHistory()
    }

    /** The page always says something: an empty answer is not a black screen. */
    /* The MIRA search surface. It replaces what the old layout drew, so the state the page needs
     * lives here and is fed from the same places the old adapters were fed from. */
    private val miraQuery = mutableStateOf("")
    private val miraStatus = mutableStateOf<String?>(null)
    private val miraResults = mutableStateListOf<SearchResponse>()

    private fun setupMiraSearch(binding: FragmentSearchBinding) {
        if (!MIRA_SEARCH_SHOWN) return
        val host = ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
        binding.searchRoot.addView(
            host,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        // The old page stops drawing entirely: no field of its own, no chips, no stacked rows.
        binding.mainSearch.isVisible = false
        binding.voiceSearch.isVisible = false
        binding.tvtypesChipsScroll.root.isVisible = false
        binding.searchAutofitResults.isVisible = false
        binding.searchMasterRecycler.isVisible = false
        binding.searchEmptyState.isVisible = false
        binding.searchHistoryRecycler.isVisible = false
        binding.searchSuggestionsRecycler.isVisible = false

        host.setContent {
            MiraSearchScreen(
                query = miraQuery.value,
                onQueryChange = { miraQuery.value = it },
                onSubmit = { search(miraQuery.value) },
                onMic = { binding.voiceSearch.performClick() },
                status = miraStatus.value,
                results = miraResults,
                onOpen = { item ->
                    SearchHelper.handleSearchClickCallback(
                        SearchClickCallback(SEARCH_ACTION_LOAD, binding.searchRoot, -1, item)
                    )
                }
            )
        }
    }

    private fun showSearchMessage(message: String?) {
        miraStatus.value = message
        binding?.searchEmptyState?.apply {
            isVisible = message != null
            text = message ?: ""
        }
    }

    /** Two sources spell the same title differently by case and spaces, nothing more. */
    private fun mergedTitleKey(name: String): String = name.trim().lowercase()
}
