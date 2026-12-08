/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.syncproviders.SyncAPI

/**
 * One library list as the shelf screen needs it: the list's own name, how many titles it holds,
 * and the titles. The fragment builds these from the sync pages so the screen never reaches into
 * the sync providers itself.
 */
data class MiraLibrarySection(
    val title: String,
    val count: String,
    val items: List<SyncAPI.LibraryItem>,
)

/**
 * مكتبتي: the saved titles as shelves, one shelf per library list, which is how the identity
 * document draws every list of titles (page 16, الرئيسية: رفوف). Every card carries the source
 * name under the title, because the document repeats that requirement on every screen that shows
 * a title. Red stays out of here: nothing on this screen is an action.
 */
@Composable
fun MiraLibrary(
    sections: List<MiraLibrarySection>,
    onOpen: (SyncAPI.LibraryItem) -> Unit,
    onLongPress: (SyncAPI.LibraryItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian),
        contentPadding = PaddingValues(bottom = MiraSpace.Bottom),
    ) {
        items(sections) { section ->
            MiraSectionHeader(title = section.title, trailing = section.count)
            LazyRow(
                contentPadding = PaddingValues(
                    start = MiraSpace.Screen,
                    end = MiraSpace.Screen
                ),
                horizontalArrangement = Arrangement.spacedBy(MiraSpace.RailGap),
            ) {
                items(section.items, key = { it.syncId }) { item ->
                    MiraLibraryCard(
                        item = item,
                        onOpen = { onOpen(item) },
                        onLongPress = { onLongPress(item) },
                    )
                }
            }
        }
    }
}

private val CardWidth = 118.dp
private val CardHeight = 177.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiraLibraryCard(
    item: SyncAPI.LibraryItem,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val total = item.episodesTotal ?: 0
    val done = item.episodesCompleted ?: 0
    Column(
        modifier = Modifier
            .width(CardWidth)
            .clip(MiraShape.Poster)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
    ) {
        Box {
            MiraPoster(
                item = item,
                modifier = Modifier
                    .width(CardWidth)
                    .height(CardHeight)
            )
            if (total > 0 && done in 1 until total) {
                MiraProgressBar(
                    fraction = done.toFloat() / total.toFloat(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }
        }
        MiraPosterTitle(text = item.name, sub = item.apiName)
    }
}
