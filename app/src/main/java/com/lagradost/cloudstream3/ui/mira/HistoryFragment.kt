/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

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
import androidx.fragment.app.Fragment
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.utils.AppContextUtils.loadResult
import com.lagradost.cloudstream3.utils.DataStoreHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
                name = entry.name,
                poster = entry.posterUrl,
                detail = listOfNotNull(entry.year?.toString(), entry.type?.name)
                    .joinToString(" · "),
                state = when (state) {
                    WatchType.WATCHING -> "بشاهدها"
                    WatchType.COMPLETED -> "خلّصتها"
                    WatchType.ONHOLD -> "موقّفها"
                    WatchType.DROPPED -> "سيبتها"
                    WatchType.PLANTOWATCH -> "في القائمة"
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
