package com.lagradost.cloudstream3.ui.setup

import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ArrayAdapter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.mira.app.BuildConfig
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.CommonActivity
import com.mira.app.databinding.FragmentSetupLanguageBinding
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.plugins.PluginManager
import com.mira.app.R
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.mira.MiraSetupLanguage
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.ui.settings.appLanguages
import com.lagradost.cloudstream3.ui.settings.getCurrentLocale
import com.lagradost.cloudstream3.ui.settings.nameNextToFlagEmoji
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding

const val HAS_DONE_SETUP_KEY = "HAS_DONE_SETUP"

class SetupFragmentLanguage : BaseFragment<FragmentSetupLanguageBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSetupLanguageBinding::inflate)
) {

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(view)
    }

    /**
     * The phone language step is the identity's list: Arabic at the top and already chosen, a search
     * field, and the choice applied the moment a row is tapped. The old list stays for TV.
     */
    private fun showComposeSetup(binding: FragmentSetupLanguageBinding) {
        val ctx = context ?: return
        val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)
        val current = getCurrentLocale(ctx).replace('_', '-').substringBefore('-')
        val ordered = appLanguages.sortedBy { if (it.second == "ar") 0 else 1 }
        var selected by mutableStateOf(current)

        fun goNext() {
            val nextDestination = if (
                PluginManager.getPluginsOnline().isEmpty()
                && PluginManager.getPluginsLocal().isEmpty()
            ) R.id.action_navigation_global_to_navigation_setup_extensions
            else R.id.action_navigation_setup_language_to_navigation_setup_provider_languages

            findNavController().navigate(nextDestination, SetupFragmentExtensions.newInstance(true))
        }

        val compose = ComposeView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setContent {
                MiraSetupLanguage(
                    languages = ordered,
                    selectedTag = selected,
                    onSelect = { tag ->
                        selected = tag
                        CommonActivity.setLocale(activity, tag)
                        settingsManager.edit { putString(getString(R.string.locale_key), tag) }
                    },
                    onNext = { goNext() },
                    onSkip = {
                        setKey(HAS_DONE_SETUP_KEY, true)
                        findNavController().navigate(R.id.navigation_home)
                    },
                )
            }
        }

        (binding.root as? ViewGroup)?.removeAllViews()
        (binding.root as? ViewGroup)?.addView(compose)
    }

    override fun onBindingCreated(binding: FragmentSetupLanguageBinding) {
        if (isLayout(PHONE)) {
            showComposeSetup(binding)
            return
        }

        // We don't want a crash for all users
        safe {
            val ctx = context ?: return@safe
            val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)

            val arrayAdapter =
                ArrayAdapter<String>(ctx, R.layout.sort_bottom_single_choice)

            binding.apply {
                // Icons may crash on some weird android versions?
                safe {
                    appIconImage.setImageDrawable(
                        ContextCompat.getDrawable(ctx, R.drawable.ic_mira_mark)
                    )
                }

                val tags = appLanguages.map { it.second }
                val current = getCurrentLocale(ctx).replace('_', '-')
                val currentIndex = tags.indexOf(current).takeIf { it >= 0 }
                    ?: tags.indexOf(current.substringBefore('-'))

                arrayAdapter.addAll(appLanguages.map { it.nameNextToFlagEmoji() })
                listview1.adapter = arrayAdapter
                listview1.choiceMode = AbsListView.CHOICE_MODE_SINGLE
                if (currentIndex >= 0) listview1.setItemChecked(currentIndex, true)

                listview1.setOnItemClickListener { _, _, selectedLangIndex, _ ->
                    val langTagIETF = tags[selectedLangIndex]
                    CommonActivity.setLocale(activity, langTagIETF)
                    settingsManager.edit {
                        putString(getString(R.string.locale_key), langTagIETF)
                    }
                }

                nextBtt.setOnClickListener {
                    // If no plugins go to plugins page
                    val nextDestination = if (
                        PluginManager.getPluginsOnline().isEmpty()
                        && PluginManager.getPluginsLocal().isEmpty()
                    //&& PREBUILT_REPOSITORIES.isNotEmpty()
                    ) R.id.action_navigation_global_to_navigation_setup_extensions
                    else R.id.action_navigation_setup_language_to_navigation_setup_provider_languages

                    findNavController().navigate(
                        nextDestination,
                        SetupFragmentExtensions.newInstance(true)
                    )
                }

                skipBtt.setOnClickListener {
                    setKey(HAS_DONE_SETUP_KEY, true)
                    findNavController().navigate(R.id.navigation_home)
                }
            }
        }
    }
}
