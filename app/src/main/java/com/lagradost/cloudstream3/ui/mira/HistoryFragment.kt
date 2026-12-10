/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import com.mira.app.R
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.utils.AppContextUtils.loadResult
import com.lagradost.cloudstream3.utils.DataStoreHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat

/**
 * سجل المشاهدة behind the profile row. It reads the watch states MIRA already keeps on the phone,
 * newest first, and opens the title through the same path a poster uses.
 */
class HistoryFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setContent { HistoryScreen() }
        }
    }

    @Composable
    private fun HistoryScreen() {
        var items by remember {
            mutableStateOf<List<DataStoreHelper.BookmarkedData>>(emptyList())
        }

        LaunchedEffect(Unit) {
            items = withContext(Dispatchers.IO) {
                runCatching {
                    DataStoreHelper.getAllBookmarkedData()
                        .filter { entry ->
                            val id = entry.id
                            id != null && DataStoreHelper.getResultWatchState(id) != WatchType.NONE
                        }
                        .sortedByDescending { it.latestUpdatedTime }
                }.getOrDefault(emptyList())
            }
        }

        val rows = items.mapNotNull { entry ->
            val id = entry.id ?: return@mapNotNull null
            val state = DataStoreHelper.getResultWatchState(id)
            MiraHistoryRow(
                id = id,
                // A record whose title never arrived still belongs in the history: he watched the
                // thing. The row opens as usual, it just does not pretend to know the name.
                name = entry.name?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.mira_history_untitled),
                poster = entry.posterUrl,
                detail = listOfNotNull(
                    entry.year?.let { NumberFormat.getIntegerInstance().format(it) },
                    entry.type?.let { kindLabel(it) },
                ).joinToString(" · "),
                state = when (state) {
                    WatchType.WATCHING -> stringResource(R.string.mira_watch_watching)
                    WatchType.COMPLETED -> stringResource(R.string.mira_watch_completed)
                    WatchType.ONHOLD -> stringResource(R.string.mira_watch_onhold)
                    WatchType.DROPPED -> stringResource(R.string.mira_watch_dropped)
                    WatchType.PLANTOWATCH -> stringResource(R.string.mira_watch_planned)
                    WatchType.NONE -> ""
                },
            )
        }

        MiraHistory(
            rows = rows,
            onOpen = { id ->
                items.firstOrNull { it.id == id }?.let { entry ->
                    activity?.loadResult(entry.url, entry.apiName, entry.name)
                }
            },
        )
    }
}

/** The kind of a title in the app's own words, in whichever language is chosen. */
@Composable
private fun kindLabel(type: TvType): String? = when (type) {
    TvType.Movie, TvType.AnimeMovie -> stringResource(R.string.home_layout_kind_movie)
    TvType.TvSeries, TvType.Cartoon -> stringResource(R.string.home_layout_kind_series)
    TvType.Anime, TvType.OVA -> stringResource(R.string.home_layout_kind_anime)
    else -> null
}
