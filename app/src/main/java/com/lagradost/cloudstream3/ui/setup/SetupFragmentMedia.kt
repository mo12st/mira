package com.lagradost.cloudstream3.ui.setup

import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ArrayAdapter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.edit
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.mira.app.R
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.TvType
import com.mira.app.databinding.FragmentSetupMediaBinding
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.mira.MiraMediaOption
import com.lagradost.cloudstream3.ui.mira.MiraSetupMedia
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding

class SetupFragmentMedia : BaseFragment<FragmentSetupMediaBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSetupMediaBinding::inflate)
) {

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(view)
    }

    private fun labelFor(type: TvType): Pair<Int, Int> = when (type) {
        TvType.Movie -> R.string.setup_media_movie_name to R.string.setup_media_movie_desc
        TvType.AnimeMovie -> R.string.setup_media_anime_movie_name to R.string.setup_media_anime_movie_desc
        TvType.TvSeries -> R.string.setup_media_tv_series_name to R.string.setup_media_tv_series_desc
        TvType.Cartoon -> R.string.setup_media_cartoon_name to R.string.setup_media_cartoon_desc
        TvType.Anime -> R.string.setup_media_anime_name to R.string.setup_media_anime_desc
        TvType.OVA -> R.string.setup_media_ova_name to R.string.setup_media_ova_desc
        TvType.Torrent -> R.string.setup_media_torrent_name to R.string.setup_media_torrent_desc
        TvType.Documentary -> R.string.setup_media_documentary_name to R.string.setup_media_documentary_desc
        TvType.AsianDrama -> R.string.setup_media_asian_drama_name to R.string.setup_media_asian_drama_desc
        TvType.Live -> R.string.setup_media_live_name to R.string.setup_media_live_desc
        TvType.NSFW -> R.string.setup_media_nsfw_name to R.string.setup_media_nsfw_desc
        TvType.Others -> R.string.setup_media_others_name to R.string.setup_media_others_desc
        TvType.Music -> R.string.setup_media_music_name to R.string.setup_media_music_desc
        // Types added upstream after this screen was written keep the plain catch-all wording.
        else -> R.string.setup_media_others_name to R.string.setup_media_others_desc
    }

    /**
     * The phone preferred-media step: the same TvType choices and the same stored preference, with
     * names and a plain line each instead of the enum names.
     */
    private fun showComposeSetup(binding: FragmentSetupMediaBinding) {
        val ctx = context ?: return
        val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)
        val prefKey = getString(R.string.prefer_media_type_key)
        val types = enumValues<TvType>().sorted()
        val stored = settingsManager.getStringSet(prefKey, null)
        var checked by mutableStateOf(
            types.filter { stored?.contains(it.ordinal.toString()) ?: (it != TvType.NSFW) }
                .map { it.ordinal.toString() }
                .toSet()
        )

        fun save() {
            settingsManager.edit { putStringSet(prefKey, checked) }
            DataStoreHelper.currentHomePage = null
        }

        val compose = ComposeView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setContent {
                MiraSetupMedia(
                    options = types.map { type ->
                        val (nameRes, descRes) = labelFor(type)
                        MiraMediaOption(
                            id = type.ordinal.toString(),
                            label = getString(nameRes),
                            description = getString(descRes),
                            checked = checked.contains(type.ordinal.toString()),
                        )
                    },
                    onToggle = { id ->
                        checked = if (checked.contains(id)) checked - id else checked + id
                        save()
                    },
                    onNext = {
                        save()
                        // This is the last step of the MIRA setup flow: it goes straight home, so it
                        // is the step that has to record that setup is done. Without this the app
                        // opens setup again on every launch.
                        setKey(HAS_DONE_SETUP_KEY, true)
                        findNavController().navigate(R.id.navigation_home)
                    },
                    onBack = { findNavController().popBackStack() },
                )
            }
        }

        (binding.root as? ViewGroup)?.removeAllViews()
        (binding.root as? ViewGroup)?.addView(compose)
    }

    override fun onBindingCreated(binding: FragmentSetupMediaBinding) {
        if (isLayout(PHONE)) {
            showComposeSetup(binding)
            return
        }

        safe {
            val ctx = context ?: return@safe
            val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)
            val prefKey = getString(R.string.prefer_media_type_key)

            val arrayAdapter =
                ArrayAdapter<String>(ctx, R.layout.sort_bottom_single_choice)

            val sortedTypes = enumValues<TvType>().sorted()

            arrayAdapter.addAll(sortedTypes.map { it.name })
            binding.apply {
                listview1.let {
                    it.adapter = arrayAdapter
                    it.choiceMode = AbsListView.CHOICE_MODE_MULTIPLE

                    val stored = settingsManager.getStringSet(prefKey, null)
                    sortedTypes.forEachIndexed { index, type ->
                        // All media types except NSFW are checked by default
                        val isChecked = stored?.contains(type.ordinal.toString())
                            ?: (type != TvType.NSFW)
                        it.setItemChecked(index, isChecked)
                    }

                    val saveSelection = {
                        val values = sortedTypes
                            .filterIndexed { index, _ -> it.isItemChecked(index) }
                            .map { type -> type.ordinal.toString() }
                            .toSet()
                        settingsManager.edit { putStringSet(prefKey, values) }

                        // Regenerate set homepage
                        DataStoreHelper.currentHomePage = null
                    }

                    if (stored == null) saveSelection()

                    it.setOnItemClickListener { _, _, _, _ -> saveSelection() }
                }

                nextBtt.setOnClickListener {
                    setKey(HAS_DONE_SETUP_KEY, true)
                    findNavController().navigate(R.id.navigation_home)
                }

                prevBtt.setOnClickListener {
                    findNavController().popBackStack()
                }
            }
        }
    }
}
