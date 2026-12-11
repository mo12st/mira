/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.home

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.net.toUri
import androidx.core.view.doOnLayout
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import com.lagradost.cloudstream3.ui.mira.hasVisibleTitle
import com.lagradost.cloudstream3.plugins.MiraFirstRun
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getActivity
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.lagradost.api.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.APIHolder.apis
import com.lagradost.cloudstream3.APIHolder.getApiFromNameNull
import com.lagradost.cloudstream3.APIHolder.unixTimeMS
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainActivity
import com.lagradost.cloudstream3.ui.mira.MiraContentFilter
import com.lagradost.cloudstream3.ui.mira.MiraHomeActions
import com.lagradost.cloudstream3.ui.mira.MiraChip
import com.lagradost.cloudstream3.ui.mira.MiraCategory
import com.lagradost.cloudstream3.ui.mira.MiraHomeItem
import com.lagradost.cloudstream3.ui.mira.MiraHomeRail
import com.lagradost.cloudstream3.ui.mira.MiraHomeScreen
import com.lagradost.cloudstream3.ui.mira.MiraShelfLayout
import com.lagradost.cloudstream3.ui.mira.MiraHomeState
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.ui.result.START_ACTION_LOAD_EP
import com.lagradost.cloudstream3.ui.result.START_ACTION_RESUME_LATEST
import com.lagradost.cloudstream3.ui.result.getId
import com.lagradost.cloudstream3.utils.AppContextUtils.loadSearchResult
import com.lagradost.cloudstream3.AllLanguagesName
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.MainAPI
import com.mivo.app.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import com.mivo.app.databinding.FragmentHomeBinding
import com.mivo.app.databinding.HomeEpisodesExpandedBinding
import com.mivo.app.databinding.HomeSelectMainpageBinding
import com.mivo.app.databinding.TvtypesChipsBinding
import com.lagradost.cloudstream3.mvvm.Resource
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.mvvm.observe
import com.lagradost.cloudstream3.mvvm.observeNullable
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.ui.APIRepository.Companion.noneApi
import com.lagradost.cloudstream3.ui.APIRepository.Companion.randomApi
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.account.AccountHelper.showAccountSelectLinear
import com.lagradost.cloudstream3.ui.account.AccountViewModel
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_PLAY_FILE
import com.lagradost.cloudstream3.ui.search.SearchAdapter
import com.lagradost.cloudstream3.ui.search.SearchClickCallback
import com.lagradost.cloudstream3.ui.search.SearchHelper.handleSearchClickCallback
import com.lagradost.cloudstream3.ui.setRecycledViewPool
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLandscape
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.AppContextUtils.filterProviderByPreferredMedia
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiProviderLangSettings
import com.lagradost.cloudstream3.utils.AppContextUtils.isNetworkAvailable
import com.lagradost.cloudstream3.utils.AppContextUtils.isRecyclerScrollable
import com.lagradost.cloudstream3.utils.AppContextUtils.loadSearchResult
import com.lagradost.cloudstream3.utils.AppContextUtils.openBrowser
import com.lagradost.cloudstream3.utils.AppContextUtils.ownHide
import com.lagradost.cloudstream3.utils.AppContextUtils.ownShow
import com.lagradost.cloudstream3.utils.AppContextUtils.setDefaultFocus
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.attachBackPressedCallback
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.detachBackPressedCallback
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.EmptyEvent
import com.lagradost.cloudstream3.utils.SubtitleHelper.getFlagFromIso
import com.lagradost.cloudstream3.utils.TvChannelUtils
import com.lagradost.cloudstream3.utils.ProviderHealth
import com.lagradost.cloudstream3.utils.UIHelper.dismissSafe
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding
import com.lagradost.cloudstream3.utils.UIHelper.getSpanCount
import com.lagradost.cloudstream3.utils.UIHelper.navigate
import com.lagradost.cloudstream3.utils.UIHelper.popupMenuNoIconsAndNoStringRes
import com.lagradost.cloudstream3.utils.UIHelper.toPx

private const val TAG = "HomeFragment"

class HomeFragment : BaseFragment<FragmentHomeBinding>(
    BindingCreator.Bind(FragmentHomeBinding::bind)
) {
    companion object {
        // Used for configuration changed events to fix any popups that are not attached to a fragment
        val configEvent = EmptyEvent()
        var currentSpan = 1

        private val errorProfilePics = listOf(
            R.drawable.monke_benene,
            R.drawable.monke_burrito,
            R.drawable.monke_coco,
            R.drawable.monke_cookie,
            R.drawable.monke_flusdered,
            R.drawable.monke_funny,
            R.drawable.monke_like,
            R.drawable.monke_party,
            R.drawable.monke_sob,
            R.drawable.monke_drink,
        )

        val errorProfilePic = errorProfilePics.random()

        fun Context.getDisplayName(apiName: String?): String? {
            return when (apiName) {
                noneApi.name -> getString(R.string.none)
                randomApi.name -> getString(R.string.home_random)
                else -> apiName
            }
        }

        //fun Activity.loadHomepageList(
        //    item: HomePageList,
        //    deleteCallback: (() -> Unit)? = null,
        //) {
        //    loadHomepageList(
        //        expand = HomeViewModel.ExpandableHomepageList(item, 1, false),
        //        deleteCallback = deleteCallback,
        //        expandCallback = null
        //    )
        //}

        // returns a BottomSheetDialog that will be hidden with OwnHidden upon hide, and must be saved to be able call ownShow in onCreateView

        fun Activity.loadHomepageList(
            expand: HomeViewModel.ExpandableHomepageList,
            deleteCallback: (() -> Unit)? = null,
            expandCallback: (suspend (String) -> HomeViewModel.ExpandableHomepageList?)? = null,
            dismissCallback: (() -> Unit),
        ): BottomSheetDialog {
            val context = this
            val bottomSheetDialogBuilder = BottomSheetDialog(context)
            val binding: HomeEpisodesExpandedBinding = HomeEpisodesExpandedBinding.inflate(
                bottomSheetDialogBuilder.layoutInflater,
                null,
                false
            )
            bottomSheetDialogBuilder.setContentView(binding.root)
            //val title = bottomSheetDialogBuilder.findViewById<TextView>(R.id.home_expanded_text)!!

            //title.findViewTreeLifecycleOwner().lifecycle.addObserver()

            val item = expand.list
            binding.homeExpandedText.text = item.name
            // val recycle =
            //    bottomSheetDialogBuilder.findViewById<AutofitRecyclerView>(R.id.home_expanded_recycler)!!
            //val titleHolder =
            //    bottomSheetDialogBuilder.findViewById<FrameLayout>(R.id.home_expanded_drag_down)!!

            // main {
            //(bottomSheetDialogBuilder.ownerActivity as androidx.fragment.app.FragmentActivity?)?.supportFragmentManager?.fragments?.lastOrNull()?.viewLifecycleOwner?.apply {
            //    println("GOT LIFE: lifecycle $this")
            //    this.lifecycle.addObserver(object : DefaultLifecycleObserver {
            //        override fun onResume(owner: LifecycleOwner) {
            //            super.onResume(owner)
            //            println("onResume!!!!")
            //            bottomSheetDialogBuilder?.ownShow()
            //        }

            //        override fun onStop(owner: LifecycleOwner) {
            //            super.onStop(owner)
            //            bottomSheetDialogBuilder?.ownHide()
            //        }
            //    })
            //}
            // }
            //val delete = bottomSheetDialogBuilder.home_expanded_delete
            binding.homeExpandedDelete.isGone = deleteCallback == null
            if (deleteCallback != null) {
                binding.homeExpandedDelete.setOnClickListener {
                    try {
                        val builder: AlertDialog.Builder = AlertDialog.Builder(context)
                        val dialogClickListener =
                            DialogInterface.OnClickListener { _, which ->
                                when (which) {
                                    DialogInterface.BUTTON_POSITIVE -> {
                                        deleteCallback.invoke()
                                        bottomSheetDialogBuilder.dismissSafe(this)
                                    }

                                    DialogInterface.BUTTON_NEGATIVE -> {}
                                }
                            }

                        builder.setTitle(R.string.clear_history)
                            .setMessage(
                                context.getString(R.string.delete_message).format(
                                    item.name
                                )
                            )
                            .setPositiveButton(R.string.delete, dialogClickListener)
                            .setNegativeButton(R.string.cancel, dialogClickListener)
                            .show().setDefaultFocus()
                    } catch (e: Exception) {
                        logError(e)
                        // ye you somehow fucked up formatting did you?
                    }
                }
            }
            binding.homeExpandedDragDown.setOnClickListener {
                bottomSheetDialogBuilder.dismissSafe(this)
            }


            // Span settings
            binding.homeExpandedRecycler.spanCount = context.getSpanCount(item.isHorizontalImages)
            binding.homeExpandedRecycler.setRecycledViewPool(SearchAdapter.sharedPool)
            binding.homeExpandedRecycler.adapter =
                SearchAdapter(binding.homeExpandedRecycler,item.isHorizontalImages) { callback ->
                    handleSearchClickCallback(callback)
                    if (callback.action == SEARCH_ACTION_LOAD || callback.action == SEARCH_ACTION_PLAY_FILE) {
                        bottomSheetDialogBuilder.ownHide() // we hide here because we want to resume it later
                        //bottomSheetDialogBuilder.dismissSafe(this)
                    }
                }.apply {
                    submitList(item.list)
                    hasNext = expand.hasNext
                }

            binding.homeExpandedRecycler.addOnScrollListener(object :
                RecyclerView.OnScrollListener() {
                var expandCount = 0
                val name = expand.list.name

                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    super.onScrollStateChanged(recyclerView, newState)

                    val adapter = recyclerView.adapter
                    if (adapter !is SearchAdapter) return

                    val count = adapter.itemCount
                    val currentHasNext = adapter.hasNext
                    //!recyclerView.canScrollVertically(1)
                    if (!recyclerView.isRecyclerScrollable() && currentHasNext && expandCount != count) {
                        expandCount = count
                        ioSafe {
                            expandCallback?.invoke(name)?.let { newExpand ->
                                (recyclerView.adapter as? SearchAdapter?)?.apply {
                                    hasNext = newExpand.hasNext
                                    submitList(newExpand.list.list)
                                }
                            }
                        }
                    }
                }
            })

            val spanListener = Runnable {
                binding.homeExpandedRecycler.spanCount = context.getSpanCount(item.isHorizontalImages)
                // We want to rebind everything to update the UI, however we also want to avoid
                // any animations ect, this is the easiest way to do this, and the most correct
                @SuppressLint("NotifyDataSetChanged")
                binding.homeExpandedRecycler.adapter?.notifyDataSetChanged()
            }

            configEvent += spanListener

            bottomSheetDialogBuilder.setOnDismissListener {
                dismissCallback.invoke()
                configEvent -= spanListener
            }

            //(recycle.adapter as SearchAdapter).notifyDataSetChanged()

            bottomSheetDialogBuilder.show()
            return bottomSheetDialogBuilder
        }

        private fun getPairList(
            anime: Chip?,
            cartoons: Chip?,
            tvs: Chip?,
            docs: Chip?,
            movies: Chip?,
            asian: Chip?,
            livestream: Chip?,
            torrent: Chip?,
            nsfw: Chip?,
            others: Chip?,
        ): List<Pair<Chip?, List<TvType>>> {
            // This list should be same order as home screen to aid navigation
            return listOf(
                Pair(movies, listOf(TvType.Movie)),
                Pair(tvs, listOf(TvType.TvSeries)),
                Pair(anime, listOf(TvType.Anime, TvType.OVA, TvType.AnimeMovie)),
                Pair(asian, listOf(TvType.AsianDrama)),
                Pair(cartoons, listOf(TvType.Cartoon)),
                Pair(docs, listOf(TvType.Documentary)),
                Pair(livestream, listOf(TvType.Live)),
                Pair(torrent, listOf(TvType.Torrent)),
                Pair(nsfw, listOf(TvType.NSFW)),
                Pair(others, listOf(TvType.Others)),
            )
        }

        private fun getPairList(header: TvtypesChipsBinding) = getPairList(
            header.homeSelectAnime,
            header.homeSelectCartoons,
            header.homeSelectTvSeries,
            header.homeSelectDocumentaries,
            header.homeSelectMovies,
            header.homeSelectAsian,
            header.homeSelectLivestreams,
            header.homeSelectTorrents,
            header.homeSelectNsfw,
            header.homeSelectOthers
        )

        fun validateChips(header: TvtypesChipsBinding?, validTypes: List<TvType>) {
            if (header == null) return
            val pairList = getPairList(header)
            for ((button, types) in pairList) {
                val isValid = validTypes.any { types.contains(it) }
                button?.isVisible = isValid
            }
        }

        fun updateChips(header: TvtypesChipsBinding?, selectedTypes: List<TvType>) {
            if (header == null) return
            val pairList = getPairList(header)
            for ((button, types) in pairList) {
                button?.isChecked =
                    button.isVisible && selectedTypes.any { types.contains(it) }
            }
        }

        fun bindChips(
            header: TvtypesChipsBinding?,
            selectedTypes: List<TvType>,
            validTypes: List<TvType>,
            callback: (List<TvType>) -> Unit
        ) {
            bindChips(header, selectedTypes, validTypes, callback, null, null)
        }

        fun bindChips(
            header: TvtypesChipsBinding?,
            selectedTypes: List<TvType>,
            validTypes: List<TvType>,
            callback: (List<TvType>) -> Unit,
            nextFocusDown: Int?,
            nextFocusUp: Int?
        ) {
            if (header == null) return
            val pairList = getPairList(header)
            for ((button, types) in pairList) {
                val isValid = validTypes.any { types.contains(it) }
                button?.isVisible = isValid
                button?.isChecked = isValid && selectedTypes.any { types.contains(it) }
                button?.isFocusable = true
                if (isLayout(TV)) {
                    button?.isFocusableInTouchMode = true
                }

                if (nextFocusDown != null)
                    button?.nextFocusDownId = nextFocusDown

                if (nextFocusUp != null)
                    button?.nextFocusUpId = nextFocusUp

                button?.setOnCheckedChangeListener { _, _ ->
                    val list = ArrayList<TvType>()
                    for ((sbutton, vvalidTypes) in pairList) {
                        if (sbutton?.isChecked == true)
                            list.addAll(vvalidTypes)
                    }
                    callback(list)
                }
            }
        }

        fun Context.selectHomepage(selectedApiName: String?, callback: (String) -> Unit) {
            val validAPIs = filterProviderByPreferredMedia().toMutableList()

            validAPIs.add(0, randomApi)
            validAPIs.add(0, noneApi)
            //val builder: AlertDialog.Builder = AlertDialog.Builder(this)
            //builder.setView(R.layout.home_select_mainpage)
            val builder =
                BottomSheetDialog(this)

            builder.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            val binding: HomeSelectMainpageBinding = HomeSelectMainpageBinding.inflate(
                builder.layoutInflater,
                null,
                false
            )

            builder.setContentView(binding.root)
            builder.show()
            builder.let { dialog ->
                val isMultiLang = getApiProviderLangSettings().let { set ->
                    set.size > 1 || set.contains(AllLanguagesName)
                }
                //dialog.window?.setGravity(Gravity.BOTTOM)

                var currentApiName = selectedApiName

                var currentValidApis: MutableList<MainAPI> = mutableListOf()
                val preSelectedTypes = DataStoreHelper.homePreference.toMutableList()

                binding.cancelBtt.setOnClickListener {
                    dialog.dismissSafe()
                }

                binding.applyBtt.setOnClickListener {
                    if (currentApiName != selectedApiName) {
                        currentApiName?.let(callback)
                    }
                    dialog.dismissSafe()
                }

                var pinnedphashset = DataStoreHelper.pinnedProviders.toHashSet()

                val listView = dialog.findViewById<ListView>(R.id.listview1)

                val arrayAdapter = object : ArrayAdapter<String>(
                    this, R.layout.sort_bottom_single_provider_choice,
                    mutableListOf()
                ) {
                    override fun getView(
                        position: Int,
                        convertView: View?,
                        parent: ViewGroup
                    ): View {
                        val view = convertView ?: LayoutInflater.from(context)
                            .inflate(R.layout.sort_bottom_single_provider_choice, parent, false)
                        val titleText = view.findViewById<TextView>(R.id.text1)
                        val pinIcon = view.findViewById<ImageView>(R.id.pinicon)
                        val settingsIcon = view.findViewById<ImageView>(R.id.action_settings)

                        val name = getItem(position)
                        titleText?.text = name
                        val providerApi = currentValidApis[position]
                        val isPinned =
                            pinnedphashset.contains(providerApi.name)
                        pinIcon.visibility = if (isPinned) View.VISIBLE else View.GONE

                        val pluginInstance = providerApi.sourcePlugin?.let { PluginManager.plugins[it] } as? Plugin
                        val isDownloadedPluginWithSettings = pluginInstance?.openSettings != null && !isLayout(TV)

                        settingsIcon.visibility = if (isDownloadedPluginWithSettings) View.VISIBLE else View.GONE
                        if (isDownloadedPluginWithSettings) {
                            settingsIcon.setOnClickListener {
                                try {
                                    val activityContext = it.context.getActivity() ?: it.context
                                    pluginInstance.openSettings?.invoke(activityContext)
                                } catch (e: Throwable) {
                                    logError(e)
                                }
                            }
                        }

                        return view
                    }
                }
                listView?.adapter = arrayAdapter
                listView?.choiceMode = AbsListView.CHOICE_MODE_SINGLE

                listView?.setOnItemClickListener { _, _, i, _ ->
                    if (currentValidApis.isNotEmpty()) {
                        currentApiName = currentValidApis[i].name
                        //to switch to apply simply remove this
                        currentApiName.let(callback)
                        dialog.dismissSafe()
                    }
                }

                fun updateList() {
                    DataStoreHelper.homePreference = preSelectedTypes
                    val pinnedp = DataStoreHelper.pinnedProviders.toList()
                    pinnedphashset = pinnedp.toHashSet()
                    arrayAdapter.clear()
                    val sortedApis = validAPIs
                        .filter {
                            val isPinned = pinnedphashset.contains(it.name)

                            // Hide pinned NSFW when NSFW not selected. NSFW is distracting when not chosen.
                            if (isPinned && !preSelectedTypes.contains(TvType.NSFW)) {
                                if (it.supportedTypes.all { type -> type == TvType.NSFW }) return@filter false
                            }

                            it.hasMainPage && (isPinned || it.supportedTypes.any(
                                preSelectedTypes::contains
                            ))
                        }
                        .sortedBy { it.name.lowercase() }

                    val sortedApiMap = LinkedHashMap<String, MainAPI>().apply {
                        sortedApis.forEach { put(it.name, it) }
                    }

                    val pinnedApis = pinnedp.asReversed().mapNotNull { name ->
                        sortedApiMap[name]
                    }

                    val remainingApis = sortedApis.filterNot { pinnedphashset.contains(it.name) }

                    currentValidApis = mutableListOf<MainAPI>().apply {
                        addAll(validAPIs.take(2))
                        addAll(pinnedApis)
                        addAll(remainingApis)
                    }

                    val names = currentValidApis.map {
                        val displayName = getDisplayName(it.name)
                        if (isMultiLang) "${getFlagFromIso(it.lang)?.plus(" ") ?: ""}$displayName" else displayName
                    }
                    val index = currentValidApis.map { it.name }.indexOf(currentApiName)
                    listView?.setItemChecked(index, true)
                    arrayAdapter.addAll(names)
                    arrayAdapter.notifyDataSetChanged()
                }
                // pin provider on hold
                listView?.setOnItemLongClickListener { _, _, i, _ ->
                    if (currentValidApis.isNotEmpty() && i > 1) {
                        val pinnedp = DataStoreHelper.pinnedProviders.toMutableList()
                        val thisapi = currentValidApis[i].name
                        if (pinnedp.contains(thisapi)) {
                            pinnedp.remove(thisapi)
                        } else {
                            pinnedp.add(thisapi)
                        }
                        DataStoreHelper.pinnedProviders = pinnedp.toTypedArray()
                        updateList()
                    }
                    true
                }

                bindChips(
                    binding.tvtypesChipsScroll.tvtypesChips,
                    preSelectedTypes,
                    validAPIs.flatMap { it.supportedTypes }.distinct()
                ) { list ->
                    preSelectedTypes.clear()
                    preSelectedTypes.addAll(list)
                    updateList()
                }
                updateList()
            }
        }
    }

    private val homeViewModel: HomeViewModel by activityViewModels()
    private val homeComposeState = HomeComposeState()
    private val accountViewModel: AccountViewModel by activityViewModels()

    fun addMovies(cards: List<SearchResponse>) {
        val ctx = context ?: run {
            Log.e(TAG, "Context is null, aborting addMovies")
            return
        }

        try {
            val existingId = TvChannelUtils.getChannelId(ctx, getString(R.string.app_name))
            if (existingId != null) {
                Log.d(TAG, "Channel ID: $existingId")

                val programCards = cards

                TvChannelUtils.addPrograms(
                    context = ctx,
                    channelId = existingId,
                    items = programCards
                )
            } else {
                Log.d(TAG, "Channel does not exist")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error adding movies: $e")
        }
    }

    private fun deleteAll() {
        val ctx = context ?: run {
            Log.e(TAG, "Context is null, aborting deleteAll")
            return
        }

        try {
            val existingId = TvChannelUtils.getChannelId(ctx, getString(R.string.app_name))
            if (existingId != null) {
                Log.d(TAG, "Channel ID: $existingId")
                TvChannelUtils.deleteStoredPrograms(ctx)
            } else {
                Log.d(TAG, "Channel does not exist")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting programs: ${e.message}")
        }
    }

    override fun pickLayout(): Int? =
        if (isLayout(PHONE)) R.layout.fragment_home else R.layout.fragment_home_tv

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        bottomSheetDialog?.ownShow()
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    /** Where title ratings come from. The default source knows nothing, so nothing is hidden by ratings yet. */
    private val ratingSource: RatingSource = UnknownRatingSource

    /** Reads the Settings switch that hides weak titles. On by default. */
    private fun hideWeakTitles(): Boolean {
        val context = context ?: return true
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(getString(R.string.hide_weak_titles_key), true)
    }

    /** The content filter's own answer, so search, home and the library all ask it the same way. */
    private fun isHiddenItem(item: SearchResponse): Boolean {
        val context = context ?: return false
        return MiraContentFilter.isHidden(context, item.name, item.type)
    }

    /** Reads the Settings choice for the home layout. Spotlight is the default. */
    private fun refreshHomeLayout() {
        val context = context ?: return
        val id = PreferenceManager.getDefaultSharedPreferences(context)
            .getInt(getString(R.string.home_layout_key), 0)
        homeComposeState.layout = HomeLayout.fromId(id)
    }

    override fun onResume() {
        super.onResume()
        // The layout can change in Settings while this screen is paused.
        if (binding?.homeCompose?.isVisible == true) refreshHomeLayout()
    }

    /**
     * "No source chosen" and "a source with nothing" both arrive as no rows.
     * The screen has to say different things for each, so it is told which one this is.
     */
    private fun screenStateFor(noRows: Boolean): HomeScreenState = when {
        homeViewModel.apiName.value == noneApi.name -> HomeScreenState.NO_SOURCE
        noRows -> HomeScreenState.EMPTY_SOURCE
        else -> HomeScreenState.READY
    }

    /** Home as the concept's page reads it. Rebuilt whenever the sections change. */
    private val miraLookup = mutableMapOf<String, SearchResponse>()
    private val miraState = mutableStateOf(MiraHomeState(loading = true))

    /** Which category the chip row filters Home to, or null for the whole page. */
    private var miraCategory: MiraCategory? = null

    /** The state the page was last published in, so a chip can republish without a reload. */
    private var miraScreenState: HomeScreenState = HomeScreenState.READY

    /** Owns the "other sources join the page" pass so a new load can cancel the old one. */
    private var homeExtrasJob: Job? = null

    /** Monotonic load id: a publish only lands if its load is still the current one. */
    private var homeLoadId = 0
    private var miraSections: List<HomeSection> = emptyList()

    /**
     * Every other enabled source's front page, as sections. One slow or broken provider must not
     * hold up the page or empty it, so each is read on its own and a failure costs only that
     * provider's rows.
     */
    /**
     * How long one source gets to answer before it is dropped from this page. It is a deadline per
     * source, not a budget shared by all of them: one slow provider must never cost the others
     * their rows, which is what a single timeout around a sequential walk used to do.
     */
    private val PerSourceBudgetMs = 8_000L

    /** One source's front page as sections, with the titles the content filter hides taken out. */
    private fun sectionsOf(page: List<HomePageResponse?>): List<HomeSection> =
        page.filterNotNull().flatMap { response ->
            response.items.mapNotNull { list ->
                val items = list.list.filter { !isHiddenItem(it) }
                if (items.isEmpty()) {
                    null
                } else {
                    HomeSection(
                        name = list.name,
                        items = items,
                        hasNext = false,
                        source = HomeViewModel.ExpandableHomepageList(
                            HomePageList(list.name, items),
                            1,
                            false,
                        ),
                    )
                }
            }
        }

    /**
     * Films and series first, then everything else, then anime, with a title that two sources
     * both have kept once. Sections keep their provider's own order within a rank.
     */
    private fun orderSections(sections: List<HomeSection>): List<HomeSection> {
        // One set per rail, not one for the whole page. A title's identity inside a rail is its
        // name, so two sources offering the same film into "Trending" is one card; the same film
        // in "Trending" and in "New" is two cards, because those are two different shelves and
        // dropping it from the second one is a title quietly missing from the page.
        val seenByRail = HashMap<String, HashSet<String>>()
        val merged = LinkedHashMap<String, HomeSection>()
        sections
            .sortedBy { sectionRank(it.name) }
            .forEach { section ->
                val rail = section.name.trim().lowercase()
                val seen = seenByRail.getOrPut(rail) { HashSet() }
                val fresh = section.items.filter { item ->
                    seen.add(item.name.trim().lowercase())
                }
                if (fresh.isEmpty()) return@forEach
                // Bands with the same name from different providers become one band, so the page
                // never splits itself by provider.
                val key = rail
                val existing = merged[key]
                merged[key] = if (existing == null) {
                    HomeSection(
                        name = section.name,
                        items = fresh,
                        hasNext = section.hasNext,
                        source = section.source,
                    )
                } else {
                    HomeSection(
                        name = existing.name,
                        items = existing.items + fresh,
                        hasNext = existing.hasNext,
                        source = existing.source,
                    )
                }
            }
        return merged.values.toList()
    }

    private fun sectionRank(name: String): Int {
        val lower = name.lowercase()
        val anime = listOf("anime", "أنمي", "انمي", "ova", "cartoon")
        val main = listOf(
            "film", "movie", "movies", "series", "tv", "drama", "فيلم", "أفلام", "افلام",
            "مسلسل", "مسلسلات", "دراما",
        )
        return when {
            anime.any { lower.contains(it) } -> 2
            main.any { lower.contains(it) } -> 0
            else -> 1
        }
    }

    /** The layout a shelf earns from its content: one or two split the row, a handful fill a grid. */
    private fun shelfLayoutFor(count: Int): MiraShelfLayout = when {
        count <= 2 -> MiraShelfLayout.Feature
        count <= 8 -> MiraShelfLayout.Grid
        else -> MiraShelfLayout.Rail
    }

    /**
     * What kind of title this is, for the chip row. The type decides it; a source's own heading is
     * used only where the type says nothing and the heading is an anime one, because several
     * providers mark anime in the heading and nowhere else. This classifies a section, never a
     * title: nothing here guesses whether a string is a name.
     */
    private fun categoryOf(src: SearchResponse, sectionName: String?): MiraCategory? {
        val heading = sectionName?.lowercase().orEmpty()
        val animeHeading = listOf("انمي", "أنمي", "anime").any { heading.contains(it) }
        return when (src.type) {
            TvType.Movie -> if (animeHeading) MiraCategory.Anime else MiraCategory.Movie
            TvType.AnimeMovie, TvType.Anime, TvType.OVA -> MiraCategory.Anime
            TvType.TvSeries, TvType.AsianDrama ->
                if (animeHeading) MiraCategory.Anime else MiraCategory.Series
            TvType.Live -> MiraCategory.Live
            else -> if (animeHeading) MiraCategory.Anime else null
        }
    }

    private fun publishMiraHome(sections: List<HomeSection>, screenState: HomeScreenState) {
        miraSections = sections
        miraScreenState = screenState
        miraLookup.clear()
        fun keyOf(src: SearchResponse) = src.url + "|" + src.apiName
        fun itemOf(src: SearchResponse): MiraHomeItem {
            val key = keyOf(src)
            miraLookup[key] = src
            // The provider's listing name is a file name, not a title: the year, the episode marker
            // and the release tag all come out, and the year moves to the meta line.
            val (cleaned, year) = com.lagradost.cloudstream3.ui.mira.MiraTitleClean.clean(src.name)
            // A Latin title the provider wrote entirely in lower case is a casing choice, not a
            // name: "avatar" on a card next to "Avatar: Fire and Ash" on the hero is one screen
            // disagreeing with itself about the same film. A title that has any capital is left
            // exactly as the provider wrote it, and Arabic titles are never touched.
            val shownName = if (cleaned.any { it.isUpperCase() } || cleaned.any { it in '\u0600'..'\u06FF' }) {
                cleaned
            } else {
                cleaned.split(' ').joinToString(" ") { word ->
                    word.replaceFirstChar { it.uppercaseChar() }
                }
            }
            return MiraHomeItem(
                id = key,
                title = shownName,
                poster = src.posterUrl,
                // The wide image when the source has one, and null when it does not: the hero
                // falls back to the two-column poster rather than stretching a portrait across
                // the page.
                backdrop = (src as? LoadResponse)?.backgroundPosterUrl,
                category = categoryOf(src, null),
                // Never the source. This printed the provider's name under the hero poster, which
                // is a source name on the surface: the identity allows the title and nothing about
                // where it came from. The year is the one fact that belongs here.
                meta = year?.toString(),
                // The year the name carried, as a number, so the page can sort newest first.
                year = year,
                // What it is, in one word, next to the year on the hero's meta line.
                kind = when (categoryOf(src, null)) {
                    MiraCategory.Movie -> getString(R.string.mira_kind_movie)
                    MiraCategory.Series -> getString(R.string.mira_kind_series)
                    MiraCategory.Anime -> getString(R.string.mira_kind_anime)
                    MiraCategory.Live -> getString(R.string.mira_kind_live)
                    null -> null
                },
            )
        }

        val resume = homeComposeState.resume.mapNotNull { source ->
            val r = source as? DataStoreHelper.ResumeWatchingResult ?: return@mapNotNull null
            val key = keyOf(r)
            miraLookup[key] = r
            val left = r.watchPos?.let { p ->
                val minutes = (p.duration - p.position).coerceAtLeast(0L) / 60000L
                if (minutes > 0) getString(R.string.mira_min_left, minutes) else null
            }
            MiraHomeItem(
                id = key,
                title = r.name,
                poster = r.posterUrl,
                backdrop = r.posterUrl,
                meta = r.episode?.let { ep -> getString(R.string.mira_episode_short, ep) },
                progress = r.watchPos?.let { p ->
                    if (p.duration > 0L) p.position.toFloat() / p.duration else null
                },
                remaining = left,
            )
        }

        val noSource = screenState == HomeScreenState.NO_SOURCE

        // The chip row filters the page in place. Every list comes from one pass with one "already
        // on the page" set, and the set is applied to the first publish too: a title that appears
        // in two of a source's rails shows once, which is what used to repeat rows.
        val wanted = miraCategory
        val seen = HashSet<String>()
        fun keep(list: List<SearchResponse>, sectionName: String?): List<SearchResponse> =
            list.filter { src ->
                // An entry with no readable name is junk: it would open a page with an empty hero.
                src.name.hasVisibleTitle() &&
                    // A title with no art draws as a grey rectangle, and a missing asset never
                    // shows as a placeholder on this screen: it is left out instead.
                    !src.posterUrl.isNullOrBlank() &&
                    categoryOf(src, sectionName).let { wanted == null || it == wanted } &&
                    seen.add(keyOf(src))
            }

        // The hero is the newest title the source has, not whatever it listed first: a page whose
        // hero is a year old on a December screen reads as stale. Ties and titles with no year fall
        // back to the source's own order.
        fun yearOf(src: SearchResponse): Int? =
            Regex("""\((\d{4})\)""").find(src.name)?.groupValues?.get(1)?.toIntOrNull()

        val heroSrc = sections.asSequence()
            .flatMap { it.items.asSequence() }
            .filter { src ->
                src.name.hasVisibleTitle() &&
                    !src.posterUrl.isNullOrBlank() &&
                    (wanted == null || categoryOf(src, null) == wanted)
            }
            .sortedByDescending { yearOf(it) ?: 0 }
            .firstOrNull { seen.add(keyOf(it)) }
        val firstSection = sections.firstOrNull()
        val discoveryItems = keep(firstSection?.items.orEmpty(), firstSection?.name)
        val secondSection = sections.getOrNull(1)
        val trendingItems = keep(secondSection?.items.orEmpty(), secondSection?.name)
        // Home's rows are categories, not a source's own sections: a person reads films, series,
        // anime and live, and which provider a title came from is not a row. Each shelf is every
        // title of that kind across the sources, in section-rank order, once, and the shelf picks
        // its layout from how much it has. There is no category listing page yet, so a shelf
        // carries no See all rather than a link that would search for the word "أفلام".
        val ranked = sections.sortedBy { sectionRank(it.name) }
        val shelfSpecs = listOf(
            MiraCategory.Movie to R.string.mira_cat_movies,
            MiraCategory.Series to R.string.mira_cat_series,
            MiraCategory.Anime to R.string.mira_cat_anime,
            MiraCategory.Live to R.string.mira_cat_live,
        )
        val rails = shelfSpecs.mapNotNull { (category, label) ->
            if (wanted != null && wanted != category) return@mapNotNull null
            val items = ranked
                .flatMap { section ->
                    section.items
                        .filter { it.name.hasVisibleTitle() && !it.posterUrl.isNullOrBlank() }
                        .filter { categoryOf(it, section.name) == category }
                }
                .filter { seen.add(keyOf(it)) }
                .take(24)
            if (items.isEmpty()) {
                null
            } else {
                MiraHomeRail(
                    title = getString(label),
                    items = items.map(::itemOf),
                    layout = shelfLayoutFor(items.size),
                )
            }
        }

        // Only the categories this page actually has become chips, and the word on a chip is the
        // app's own string: a source's English heading is internal and never a label.
        val present = sections.flatMap { section ->
            section.items.map { categoryOf(it, section.name) }
        }.toSet()
        val chipLabels = listOfNotNull(
            MiraChip(getString(R.string.mira_cat_all), null),
            MiraChip(getString(R.string.mira_cat_movies), MiraCategory.Movie)
                .takeIf { MiraCategory.Movie in present },
            MiraChip(getString(R.string.mira_cat_series), MiraCategory.Series)
                .takeIf { MiraCategory.Series in present },
            MiraChip(getString(R.string.mira_cat_anime), MiraCategory.Anime)
                .takeIf { MiraCategory.Anime in present },
            MiraChip(getString(R.string.mira_cat_live), MiraCategory.Live)
                .takeIf { MiraCategory.Live in present },
        )

        miraState.value = MiraHomeState(
            hero = heroSrc?.let(::itemOf),
            // The identity forbids a source name on the surface, and the empty source is
            // literally named "None", which is what this printed as a label above the hero.
            heroLabel = null,
            continueWatching = resume,
            // A section's name is the source's own heading, and one of them is the source itself:
            // anything that names the source is not a chip the surface may show.
            chips = chipLabels,
            selectedChip = wanted,
            discovery = discoveryItems.map(::itemOf),
            trending = trendingItems.take(5).map(::itemOf),
            rails = rails,
            loading = screenState == HomeScreenState.LOADING,
            error = if (screenState == HomeScreenState.ERROR) getString(R.string.home_error_title) else null,
            emptyTitle = when (screenState) {
                HomeScreenState.NO_SOURCE -> getString(R.string.home_empty_no_source_title)
                HomeScreenState.EMPTY_SOURCE -> getString(R.string.home_empty_source_title, homeComposeState.sourceName.orEmpty())
                else -> null
            },
            emptyBody = when (screenState) {
                HomeScreenState.NO_SOURCE -> getString(R.string.home_empty_no_source_body)
                HomeScreenState.EMPTY_SOURCE -> getString(R.string.home_empty_source_body)
                else -> null
            },
            playLabel = getString(R.string.mira_play),
            moreLabel = getString(R.string.mira_more_info),
            screenTitle = getString(R.string.mira_home_title),
            continueLabel = getString(R.string.continue_watching),
            seeAllLabel = getString(R.string.home_layout_see_all),
            discoverLabel = getString(R.string.title_discover),
            trendingLabel = getString(R.string.mira_trending),
            retryLabel = getString(R.string.home_error_retry),
            emptyActionLabel = if (noSource) getString(R.string.home_empty_add_source) else getString(R.string.home_empty_try_source),
        )

        // A listing row carries no wide image: SearchResponse has a poster and nothing else, so a
        // backdrop only exists once a title has been loaded. Ask the source for the hero's detail
        // once, and use its backdrop when it has one. Without this the hero can only ever be a
        // poster, which is the difference between a streaming front page and a blurred photo.
        val hero = miraState.value.hero
        val heroSrc = hero?.let { miraLookup[it.id] }
        if (hero != null && heroSrc != null && hero.backdrop.isNullOrBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                val wide = withContext(Dispatchers.IO) {
                    runCatching {
                        val api = getApiFromNameNull(heroSrc.apiName) ?: return@runCatching null
                        (com.lagradost.cloudstream3.APIRepository(api).load(heroSrc.url) as? LoadResponse)
                            ?.backgroundPosterUrl
                    }.getOrNull()
                }
                if (!wide.isNullOrBlank()) {
                    miraState.value = miraState.value.copy(
                        hero = miraState.value.hero?.copy(backdrop = wide)
                    )
                }
            }
        }
    }

    private fun homeComposeActions() = HomeComposeActions(
        onOpen = { item ->
            binding?.homeCompose?.let { view ->
                val action = if (item is DataStoreHelper.ResumeWatchingResult) {
                    SEARCH_ACTION_PLAY_FILE
                } else {
                    SEARCH_ACTION_LOAD
                }
                homeViewModel.click(SearchClickCallback(action, view, -1, item))
            }
        },
        onSeeAll = { section -> homeViewModel.popup(section.source) },
        onPlay = { item ->
            // Play means: open the title and start what he has not finished yet.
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
        onAddToList = { item ->
            val api = getApiFromNameNull(item.apiName)
            if (api != null) {
                lifecycleScope.launch {
                    // The title has to be loaded before it can be written: the library stores the
                    // loaded title's id, not the card's url.
                    val loaded = try {
                        api.load(item.url)
                    } catch (e: Throwable) {
                        logError(e)
                        null
                    }
                    if (loaded == null) {
                        showToast(R.string.home_layout_list_failed, Toast.LENGTH_SHORT)
                    } else {
                        val id = loaded.getId()
                        val wasInList = DataStoreHelper.getResultWatchState(id) != WatchType.NONE
                        if (wasInList) {
                            DataStoreHelper.setResultWatchState(id, WatchType.NONE.internalId)
                        } else {
                            DataStoreHelper.setResultWatchState(
                                id,
                                WatchType.PLANTOWATCH.internalId
                            )
                            DataStoreHelper.setBookmarkedData(
                                id,
                                DataStoreHelper.BookmarkedData(
                                    bookmarkedTime = unixTimeMS,
                                    id = id,
                                    latestUpdatedTime = unixTimeMS,
                                    name = loaded.name,
                                    url = loaded.url,
                                    apiName = loaded.apiName,
                                    type = loaded.type,
                                    posterUrl = loaded.posterUrl,
                                    year = loaded.year,
                                    syncData = loaded.syncData,
                                    plot = loaded.plot,
                                    tags = loaded.tags,
                                    score = loaded.score,
                                )
                            )
                        }
                        MainActivity.bookmarksUpdatedEvent(true)
                        MainActivity.reloadLibraryEvent(true)
                        showToast(
                            if (wasInList) R.string.home_layout_list_removed else R.string.home_layout_list_added,
                            Toast.LENGTH_SHORT
                        )
                    }
                }
            } else {
                showToast(R.string.home_layout_list_failed, Toast.LENGTH_SHORT)
            }
        },
        onSearch = { query -> homeViewModel.queryTextSubmit(query) },
        onShowMore = { section -> homeViewModel.expand(section.name) },
        onSwitchSource = {
            binding?.homeCompose?.let { view ->
                view.context.selectHomepage(currentApiName) { api ->
                    homeViewModel.loadAndCancel(api, forceReload = true, fromUI = true)
                }
            }
        },
        onSwitchAccount = {
            activity?.navigate(R.id.action_navigation_global_to_navigation_profile, Bundle())
        },
        onReload = {
            homeViewModel.loadAndCancel(currentApiName, forceReload = true, fromUI = true)
        },
    )

    override fun onDestroyView() {
        (activity as? ComponentActivity)?.detachBackPressedCallback("HomeFragment_BackPress")
        bottomSheetDialog?.ownHide()
        super.onDestroyView()
    }

    private val apiChangeClickListener = View.OnClickListener { view ->
        view.context.selectHomepage(currentApiName) { api ->
            homeViewModel.loadAndCancel(api, forceReload = true, fromUI = true)
        }
        /*val validAPIs = view.context?.filterProviderByPreferredMedia()?.toMutableList() ?: mutableListOf()

        validAPIs.add(0, randomApi)
        validAPIs.add(0, noneApi)
        view.popupMenuNoIconsAndNoStringRes(validAPIs.mapIndexed { index, api -> Pair(index, api.name) }) {
            homeViewModel.loadAndCancel(validAPIs[itemId].name)
        }*/
    }

    private var currentApiName: String? = null
    private var toggleRandomButton = false

    private var bottomSheetDialog: BottomSheetDialog? = null

    var lastSavedHomepage: String? = null

    fun saveHomepageToTV(page: Map<String, HomeViewModel.ExpandableHomepageList>) {
        // No need to update for phone
        if (isLayout(PHONE)) {
            return
        }
        val (name, data) = page.entries.firstOrNull() ?: return
        // Modifying homepage is an expensive operation, and therefore we avoid it at all cost
        if (name == lastSavedHomepage) {
            return
        }
        Log.i(TAG, "Adding programs $name to TV")
        lastSavedHomepage = name
        ioSafe {
            // empty the channel
            deleteAll()
            // insert the program from first array
            addMovies(data.list.list)
        }
    }

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(
            view,
            padTop = false,
            padBottom = isLandscape(),
            padLeft = isLayout(TV or EMULATOR)
        )

        // Fix grid
        configEvent.invoke()
    }

    @SuppressLint("SetTextI18n")
    override fun onBindingCreated(binding: FragmentHomeBinding) {
        context?.let { HomeChildItemAdapter.updatePosterSize(it) }
        (activity as? ComponentActivity)?.attachBackPressedCallback("HomeFragment_BackPress") {
            handleTvBackPress(this)
        }
        binding.apply {
            //homeChangeApiLoading.setOnClickListener(apiChangeClickListener)
            //homeChangeApiLoading.setOnClickListener(apiChangeClickListener)
            homeApiFab.setOnClickListener(apiChangeClickListener)
            homeApiFab.setOnLongClickListener {
                if (currentApiName == noneApi.name) return@setOnLongClickListener false
                homeViewModel.loadAndCancel(currentApiName, forceReload = true, fromUI = true)
                showToast(R.string.action_reload, Toast.LENGTH_SHORT)
                true
            }
            homeChangeApi.setOnClickListener(apiChangeClickListener)
            homeSwitchAccount.setOnClickListener {
                activity?.navigate(R.id.action_navigation_global_to_navigation_profile, Bundle())
            }

            val homeMasterAdapter = HomeParentItemAdapterPreview(
                homeViewModel, accountViewModel
            )
            homeMasterRecycler.setRecycledViewPool(ParentItemAdapter.sharedPool)
            homeMasterRecycler.adapter = homeMasterAdapter
            homeCompose.setContent {
                val actions = homeComposeActions()
                MiraHomeScreen(
                    state = miraState.value,
                    actions = MiraHomeActions(
                        onPlay = { item -> miraLookup[item.id]?.let { actions.onPlay(it) } },
                        onOpen = { item -> miraLookup[item.id]?.let { actions.onOpen(it) } },
                        onSeeAll = { name ->
                            miraSections.firstOrNull { it.name == name }
                                ?.let { actions.onSeeAll(it) }
                                ?: actions.onSearch(name)
                        },
                        onChip = { category ->
                            if (miraCategory != category) {
                                miraCategory = category
                                activity?.runOnUiThread {
                                    publishMiraHome(miraSections, miraScreenState)
                                }
                            }
                        },
                        onRetry = { actions.onReload() },
                        onEmptyAction = { actions.onSwitchSource() },
                    )
                )
            }

            // The red dot carries source, account and reload, so the sheet's Home has no FAB.
            homeApiFab.isVisible = false

            homePreviewReloadProvider.setOnClickListener {
                homeViewModel.loadAndCancel(
                    homeViewModel.apiName.value ?: noneApi.name,
                    forceReload = true,
                    fromUI = true
                )
                showToast(R.string.action_reload, Toast.LENGTH_SHORT)
            }

            homePreviewSearchButton.setOnClickListener { _ ->
                // Open blank screen.
                homeViewModel.queryTextSubmit("")
            }

            homePreviewSettingsButton.setOnClickListener { view ->
                val apiName = homeViewModel.apiName.value
                val plugin = APIHolder.getApiFromNameNull(apiName)
                    ?.sourcePlugin?.let { PluginManager.plugins[it] } as? Plugin
                val openSettings = plugin?.openSettings
                if (openSettings != null) {
                    try {
                        val activityContext = view.context.getActivity() ?: view.context
                        openSettings.invoke(activityContext)
                    } catch (e: Throwable) {
                        logError(e)
                    }
                }
            }

            // Load value for toggling Tv layout real time clock. Hide by default at startup
            // set visibility first, to apply a scroll effect later
            context?.let {
                if (isLayout(TV)) {
                    val settingsManager = PreferenceManager.getDefaultSharedPreferences(it)
                    val toggleClock =
                        settingsManager.getBoolean(
                            getString(R.string.tv_layout_clock_key),
                            false
                        )
                    binding.homeClock.isVisible = toggleClock
                } else {
                    binding.homeClock.isVisible = false
                }
            }


            homeMasterRecycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    if (isLayout(PHONE)) {
                        // Fab is only relevant to Phone
                        if (dy > 0) { //check for scroll down
                            homeApiFab.shrink() // hide
                            homeRandom.shrink()
                        } else if (dy < -5) {
                            if (isLayout(PHONE)) {
                                homeApiFab.extend() // show
                                homeRandom.extend()
                            }
                        }
                    } else {
                        // Header scrolling is only relevant to TV/Emulator

                        val view = recyclerView.findViewHolderForAdapterPosition(0)?.itemView
                        val scrollParent = binding.homeApiHolder

                        if (view == null) {
                            // The first view is not visible, so we can assume we have scrolled past it
                            scrollParent.isVisible = false
                        } else {
                            // A bit weird, but this is a major limitation we are working around here
                            // 1. We cant have a real parent to the recyclerview as android cant layout that without lagging
                            // 2. We cant put the view in the recyclerview, as it should always be shown
                            // 3. We cant mirror the view in the recyclerview as then it causes focus issues when swaping out the mirror view
                            //
                            // This means that if we want to have a parent view to the recyclerview we are out of luck
                            // Instead this uses getLocationInWindow to calculate how much the view should be scrolled
                            // as recyclerView has no scrollY (always 0)
                            //
                            // Then it manually "scrolls" it to the correct position
                            //
                            // Hopefully getLocationInWindow acts correctly on all devices
                            val rect = IntArray(2)
                            view.getLocationInWindow(rect)
                            scrollParent.isVisible = true
                            scrollParent.translationY = rect[1].toFloat() - 60.toPx

                            // Move the TV layout real time clock out of the way too
                            // We check if we have the correct layout and if the clock is enabled
                            if(isLayout(TV) && binding.homeClock.isVisible) {
                                val scrollParent = binding.homeClock

                                val rect = IntArray(2)
                                view.getLocationInWindow(rect)
                                scrollParent.isVisible = true
                                scrollParent.translationY = rect[1].toFloat() - 60.toPx
                            }
                        }
                    }
                    super.onScrolled(recyclerView, dx, dy)
                    updateTvRailFocus()
                }
            })

            homeMasterRecycler.doOnLayout { updateTvRailFocus() }

        }

        //Load value for toggling Random button. Hide at startup
        context?.let {
            val settingsManager = PreferenceManager.getDefaultSharedPreferences(it)
            toggleRandomButton =
                settingsManager.getBoolean(
                    getString(R.string.random_button_key),
                    false
                )
            binding.homeRandom.visibility = View.GONE
            binding.homeRandomButtonTv.visibility = View.GONE
        }

        observe(homeViewModel.resumeWatching) { items ->
            homeComposeState.resume = items
        }

        // The first run installs the sources in the background, after this page has already asked
        // and been told there is none. When it finishes, ask again instead of leaving "no source"
        // on the screen until the person navigates away and comes back.
        viewLifecycleOwner.lifecycleScope.launch {
            var asked = false
            MiraFirstRun.finished.collect { done ->
                if (done && !asked) {
                    asked = true
                    // Asking again with the name the screen already holds asks for "None" again:
                    // when the page was built there was no source at all, so that is what it
                    // stored. Pick a real one now that the install has put some in place.
                    val current = homeViewModel.apiName.value
                    val pick = if (current == null || current == noneApi.name) {
                        context?.filterProviderByPreferredMedia()?.firstOrNull()?.name ?: current
                    } else {
                        current
                    }
                    homeViewModel.loadAndCancel(
                        pick ?: noneApi.name,
                        forceReload = true,
                        fromUI = true
                    )
                }
            }
        }

        observe(homeViewModel.apiName) { apiName ->
            currentApiName = apiName
            val displayApiName = context?.getDisplayName(apiName) ?: apiName
            binding.apply {
                homeApiFab.text = displayApiName
                homeChangeApi.text = displayApiName
                homePreviewReloadProvider.isGone = (apiName == noneApi.name)
                homePreviewSearchButton.isGone = (apiName == noneApi.name)
            }
        }

        observe(homeViewModel.page) { data ->
            // On a phone the MIRA Home draws every state itself, so the stock shimmer, spinner and
            // error card never appear there; the Compose view is the whole screen.
            val miraHome = isLayout(PHONE)
            binding.homeCompose.isVisible = miraHome
            binding.apply {
                if (miraHome) {
                    homeLoading.isVisible = false
                    homeLoadingError.isVisible = false
                    homeLoadingShimmer.stopShimmer()
                    homeMasterRecycler.isInvisible = true
                }
                if (isLayout(TV or EMULATOR)) {
                    val plugin = APIHolder.getApiFromNameNull(homeViewModel.apiName.value)
                        ?.sourcePlugin?.let { PluginManager.plugins[it] } as? Plugin
                    homePreviewSettingsButton.isGone = plugin?.openSettings == null
                }
                
                when (data) {
                    is Resource.Success -> {
                        val d = data.value
                        (homeMasterRecycler.adapter as? ParentItemAdapter)?.submitList(d.values.map {
                            it.copy(
                                list = it.list.copy(list = it.list.list.toMutableList())
                            )
                        })

                        saveHomepageToTV(d)

                        homeLoading.isVisible = false
                        homeLoadingError.isVisible = false
                        val useComposeHome = !isLayout(TV)
                        homeMasterRecycler.isVisible = !useComposeHome
                        homeCompose.isVisible = useComposeHome
                        if (useComposeHome) {
                            refreshHomeLayout()
                            val sections = d.values.map { expandable ->
                                HomeSection(
                                    name = expandable.list.name,
                                    items = expandable.list.list.filter { item ->
                                        !isHiddenItem(item)
                                    }.toList(),
                                    hasNext = expandable.hasNext,
                                    source = expandable,
                                )
                            }
                            val selectedSource = homeViewModel.apiName.value
                            homeComposeState.sourceName = selectedSource
                            // The selected source's page goes up the moment it is here. Waiting on
                            // every other provider first is what left this screen on skeletons
                            // forever: one dead source held the whole page.
                            // Merged and ordered here too: the chips row and the rails are built
                            // from this list, and a source that repeats a section name used to put
                            // the same name on screen twice until the other sources arrived.
                            val firstPage = orderSections(sections)
                            homeComposeState.sections = firstPage
                            homeComposeState.screenState = screenStateFor(firstPage.isEmpty())
                            publishMiraHome(firstPage, homeComposeState.screenState)

                            // This pass owns itself: a new load cancels it, and the id makes a
                            // late result from an old load unable to paint over a newer page.
                            val loadId = ++homeLoadId
                            homeExtrasJob?.cancel()
                            homeExtrasJob = viewLifecycleOwner.lifecycleScope.launch {
                                // Every source is asked at once, each with its own deadline, and
                                // each answer is merged into the page the moment it lands. Nothing
                                // that has arrived is ever thrown away because something else was
                                // slow: a source that misses its deadline contributes nothing.
                                val others = apis.filter {
                                    it.name != selectedSource &&
                                        it.supportedTypes.isNotEmpty() &&
                                        !ProviderHealth.setAsideForHome(it.name)
                                }
                                val setAside = apis.count { ProviderHealth.setAsideForHome(it.name) }
                                if (setAside > 0) {
                                    android.util.Log.i(
                                        "MiraHome",
                                        "not asking $setAside sources that have not answered this session"
                                    )
                                }
                                var page = firstPage
                                val mergeLock = Any()
                                val jobs = others.map { api ->
                                    async(Dispatchers.IO) {
                                        val startedAt = System.currentTimeMillis()
                                        // The deadline has to be the caller's, not the callee's: a
                                        // blocking network call ignores cancellation, and a source
                                        // that took 13.4 s against an 8 s budget held the page.
                                        // The work runs on its own coroutine, so the wait ends on
                                        // time whether or not the call comes back.
                                        val result = runCatching {
                                            val work = async(Dispatchers.IO) {
                                                APIRepository(api).getMainPage(1)
                                            }
                                            val answered = withTimeoutOrNull(PerSourceBudgetMs) {
                                                work.await()
                                            }
                                            if (answered == null) work.cancel()
                                            answered
                                        }.getOrNull()
                                        val took = System.currentTimeMillis() - startedAt
                                        when {
                                            result == null ->
                                                ProviderHealth.timeout(api.name, took)
                                            result is Resource.Success ->
                                                ProviderHealth.success(api.name, took)
                                            else ->
                                                ProviderHealth.failure(api.name, took, null)
                                        }
                                        val fresh = (result as? Resource.Success)
                                            ?.value?.let { sectionsOf(it) }
                                            .orEmpty()
                                        if (fresh.isEmpty()) return@async
                                        val merged = synchronized(mergeLock) {
                                            if (loadId != homeLoadId) return@async
                                            page = orderSections(page + fresh)
                                            page
                                        }
                                        val shown = withContext(Dispatchers.Default) {
                                            if (hideWeakTitles()) {
                                                QualityFilter.filterSections(merged, ratingSource)
                                            } else {
                                                merged
                                            }
                                        }
                                        withContext(Dispatchers.Main) {
                                            if (loadId != homeLoadId) return@withContext
                                            if (homeViewModel.apiName.value != selectedSource) {
                                                return@withContext
                                            }
                                            homeComposeState.sections = shown
                                            homeComposeState.screenState =
                                                screenStateFor(shown.isEmpty())
                                            publishMiraHome(shown, homeComposeState.screenState)
                                        }
                                    }
                                }
                                jobs.awaitAll()
                                // One line naming the slowest or dead source, so a slow page can
                                // be traced to a provider instead of to the app.
                                android.util.Log.i("MiraHome", ProviderHealth.summaryLine())
                            }
                        }
                        homeLoadingShimmer.stopShimmer()

                        //home_loaded?.isVisible = true
                        if (toggleRandomButton) {
                            val distinct = d.values
                                .flatMap { it.list.list }
                                .distinctBy { it.url }
                            val hasItems = distinct.isNotEmpty()
                            val isPhone = isLayout(PHONE)
                            val randomClickListener = View.OnClickListener {
                                distinct.randomOrNull()?.let { activity.loadSearchResult(it) }
                            }

                            homeRandom.isVisible = isPhone && hasItems
                            homeRandom.setOnClickListener(randomClickListener)
                            homeRandomButtonTv.isVisible = !isPhone && hasItems
                            homeRandomButtonTv.setOnClickListener(randomClickListener)
                        } else {
                            homeRandom.isGone = true
                            homeRandomButtonTv.isGone = true
                        }
                    }
                    //Open browser directly, without a menu.
                    is Resource.Failure -> {
                        homeLoadingShimmer.stopShimmer()
                        if (miraHome) {
                            homeComposeState.screenState = HomeScreenState.ERROR
                            publishMiraHome(emptyList(), HomeScreenState.ERROR)
                        }
                        homeReloadConnectionerror.setOnClickListener(apiChangeClickListener)
                        homeReloadConnectionOpenInBrowser.setOnClickListener {
                            val currentApi = currentApiName?.let { getApiFromNameNull(it) }
                                ?: homeViewModel.apiName.value?.let { getApiFromNameNull(it) }
                            val mainUrl = currentApi?.mainUrl
                            if (!mainUrl.isNullOrBlank()) {
                                context?.openBrowser(mainUrl)
                            }
                        }

                        homeLoading.isVisible = false
                        homeLoadingError.isVisible = !miraHome
                        homeMasterRecycler.isInvisible = true

                        // Based on https://github.com/recloudstream/cloudstream/pull/1438
                        val hasNoNetworkConnection = context?.isNetworkAvailable() == false
                        val isNetworkError = data.isNetworkError

                        // Show the downloads button if we have any sort of network shenanigans
                        homeReloadConnectionGoToDownloads.isVisible =
                            hasNoNetworkConnection || isNetworkError

                        // Only hide the open in browser button if we know this is not network shenanigans related to cs3
                        homeReloadConnectionOpenInBrowser.isGone = hasNoNetworkConnection

                        resultErrorText.text = if (hasNoNetworkConnection) {
                            getString(R.string.no_internet_connection)
                        } else {
                            data.errorString
                        }

                        homeReloadConnectionGoToDownloads.setOnClickListener {
                            activity.navigate(R.id.navigation_downloads)
                        }

                        (homeMasterRecycler.adapter as? ParentItemAdapter)?.apply {
                            submitList(null)
                            clearState()
                        }
                    }

                    is Resource.Loading -> {
                        if (miraHome) {
                            homeComposeState.screenState = HomeScreenState.LOADING
                            publishMiraHome(emptyList(), HomeScreenState.LOADING)
                        }
                        if (!miraHome) homeLoadingShimmer.startShimmer()
                        homeLoading.isVisible = !miraHome
                        homeLoadingError.isVisible = false
                        homeMasterRecycler.isInvisible = true
                        (homeMasterRecycler.adapter as? ParentItemAdapter)?.apply {
                            submitList(null)
                            clearState()
                        }
                        //home_loaded?.isVisible = false
                    }
                }
            }
        }

        observeNullable(homeViewModel.popup) { item ->
            if (item == null) {
                bottomSheetDialog?.dismissSafe()
                bottomSheetDialog = null
                return@observeNullable
            }

            // don't recreate
            if (bottomSheetDialog != null) {
                return@observeNullable
            }

            val (items, delete) = item

            bottomSheetDialog = activity?.loadHomepageList(items, expandCallback = {
                homeViewModel.expandAndReturn(it)
            }, dismissCallback = {
                homeViewModel.popup(null)
                bottomSheetDialog = null
            }, deleteCallback = delete)
        }

        homeViewModel.reloadStored()
        homeViewModel.loadAndCancel(DataStoreHelper.currentHomePage, false)
        //loadHomePage(false)

        // nice profile pic on homepage
        //home_profile_picture_holder?.isVisible = false
        // just in case

        //TODO READD THIS
        /*for (syncApi in OAuth2Apis) {
            val login = SyncAPI2.loginInfo()
            val pic = login?.profilePicture
            if (home_profile_picture?.setImage(
                    pic,
                    errorImageDrawable = errorProfilePic
                ) == true
            ) {
                home_profile_picture_holder?.isVisible = true
                break
            }
        }*/
    }

    private fun updateTvRailFocus() {
        if (!isLayout(TV or EMULATOR)) return
        // home_api_holder is glued to the header row's top by the mirror logic in
        // the scroll listener above. Only target the provider button while the
        // holder is actually on screen; once the header scrolls off (y < 0) let
        // the rail fall back to default focus search so RIGHT enters content rows
        val holder = binding?.homeApiHolder
        val target =
            if (holder != null && holder.isVisible && holder.y >= 0f) R.id.home_change_api
            else View.NO_ID
        val rail = activity?.findViewById<View>(R.id.nav_rail_view) ?: return
        rail.nextFocusRightId = target
        for (focusView in arrayOf(
            R.id.navigation_downloads,
            R.id.navigation_home,
            R.id.navigation_search,
            R.id.navigation_library,
            R.id.navigation_settings,
        )) {
            rail.findViewById<View>(focusView)?.nextFocusRightId = target
        }
    }

    private fun handleTvBackPress(helper: BackPressedCallbackHelper.CallbackHelper) {
        // Only apply custom behavior on TV interface
        if (!isLayout(TV)) {
            helper.runDefault()
            return
        }
        val currentFocus = activity?.currentFocus ?: run {
            helper.runDefault()
            return
        }
        // isInsideRecycle is true when focus is inside home_master_recycler
        var parent = currentFocus.parent
        var isInsideRecycler = false
        while (parent != null) {
            if (parent is View && parent.id == R.id.home_master_recycler) {
                isInsideRecycler = true
                break
            }
            parent = parent.parent
        }
        when {
            // Case 1: Focus is within plugin content -> Move to plugin selector
            isInsideRecycler -> {
                binding?.homeMasterRecycler?.scrollToPosition(0)
                // Defer focus request until after scroll ends
                binding?.homeChangeApi?.post {
                    binding?.homeChangeApi?.requestFocus()
                }
            }
            // Case 2: Focus is on plugin selector or nearby buttons -> Move to home navigation
            currentFocus.id == R.id.home_change_api ||
            currentFocus.id == R.id.home_preview_reload_provider ||
            currentFocus.id == R.id.home_preview_search_button -> {
                activity?.findViewById<View>(R.id.navigation_home)?.requestFocus()
            }
            // Case 3: Any other location -> Use default back behavior
            else -> helper.runDefault()
        }
    }
}
