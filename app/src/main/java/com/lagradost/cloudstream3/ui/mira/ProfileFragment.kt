/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.ui.account.AccountSelectActivity2
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.MiraSync
import com.lagradost.cloudstream3.utils.UIHelper.navigate
import com.mivo.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * الملف الشخصي: the Google account, his stats, and the rows the identity draws.
 *
 * The account is read from the session, never typed here: the avatar and the name are Google's,
 * and the way in or out of the account follows whether that session exists.
 */
class ProfileFragment : Fragment() {

    private var pendingSignIn = false

    private val signIn =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            pendingSignIn = false
            if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
            view?.let { reload(it) }
        }

    private var reload: (View) -> Unit = {}

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        return ComposeView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setContent {
                val scope = rememberCoroutineScope()
                var account by remember { mutableStateOf(MiraSync.currentAccount()) }
                var stats by remember { mutableStateOf<List<MiraProfileStat>>(emptyList()) }
                var watching by remember { mutableStateOf<List<SearchResponse>>(emptyList()) }
                var configured by remember { mutableStateOf(MiraSync.isConfigured(ctx)) }

                fun refreshAccount() {
                    account = MiraSync.currentAccount()
                }

                reload = { refreshAccount() }

                LaunchedEffect(Unit) {
                    // Real counts off the same watch state the history screen reads: what is
                    // finished, what is part-watched, and everything saved.
                    withContext(Dispatchers.IO) {
                        val all = runCatching { DataStoreHelper.getAllBookmarkedData() }
                            .getOrDefault(emptyList())
                        val states = all.mapNotNull { entry ->
                            entry.id?.let { id ->
                                id to runCatching {
                                    DataStoreHelper.getResultWatchState(id)
                                }.getOrNull()
                            }
                        }.toMap()
                        val completed = states.count { it.value == WatchType.COMPLETED }
                        val inProgress = all.filter { entry ->
                            entry.id?.let { id -> states[id] == WatchType.WATCHING } == true
                        }.sortedByDescending { it.latestUpdatedTime }
                        stats = listOf(
                            MiraProfileStat(
                                all.size.toString(),
                                ctx.getString(R.string.mira_you_stat_saved)
                            ),
                            MiraProfileStat(
                                inProgress.size.toString(),
                                ctx.getString(R.string.mira_you_stat_progress)
                            ),
                            MiraProfileStat(
                                completed.toString(),
                                ctx.getString(R.string.mira_you_stat_watched)
                            ),
                        )
                        watching = inProgress.take(12)
                    }
                }

                MiraProfile(
                    name = account?.name,
                    email = account?.email,
                    photo = account?.photo,
                    signedIn = account != null,
                    onSignIn = if (!configured) null else {
                        {
                            val intent = MiraSync.signInIntent(ctx)
                            if (intent == null) {
                                configured = false
                            } else {
                                pendingSignIn = true
                                signIn.launch(intent)
                            }
                        }
                    },
                    onLogOut = if (account == null) null else {
                        {
                            scope.launch {
                                runCatching { MiraSync.signOut() }
                                refreshAccount()
                            }
                        }
                    },
                    stats = stats,
                    continueWatching = watching,
                    rows = buildList {
                        add(MiraProfileRow(stringResource(R.string.mira_profile_row_library)) {
                            activity?.navigate(R.id.navigation_library, Bundle())
                        })
                        add(MiraProfileRow(stringResource(R.string.mira_profile_row_history)) {
                            activity?.navigate(R.id.navigation_history, Bundle())
                        })
                        add(MiraProfileRow(stringResource(R.string.mira_profile_row_settings)) {
                            activity?.navigate(R.id.navigation_settings, Bundle())
                        })
                        add(MiraProfileRow(stringResource(R.string.mira_profile_row_accounts)) {
                            startActivity(
                                Intent(ctx, AccountSelectActivity2::class.java).apply {
                                    putExtra(
                                        AccountSelectActivity2.IS_FROM_MAIN_ACTIVITY,
                                        true
                                    )
                                }
                            )
                        })
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // A sign-in completed in the picker, or a sign-out elsewhere, shows up here on return.
        if (!pendingSignIn) view?.let { reload(it) }
    }
}
