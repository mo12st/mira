/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Locale
import com.mira.app.R
import com.lagradost.cloudstream3.syncproviders.SyncAPI

/** One library list as the screen needs it. */
data class MiraLibrarySection(
    val title: String,
    val count: String,
    val items: List<SyncAPI.LibraryItem>,
)

/**
 * Everything the screen needs, so it draws its own loading, failure and empty states instead of
 * leaving a blank page behind an overlay.
 */
data class MiraLibraryState(
    val loading: Boolean = false,
    val error: String? = null,
    val sections: List<MiraLibrarySection> = emptyList(),
    val emptyTitle: String = "",
    val emptyBody: String = "",
)

/** The three tabs on page 19: everything saved, what is part-watched, and the user's own lists. */
private enum class LibraryTab { SAVED, PROGRESS, COLLECTIONS }

enum class LibrarySort { RECENT, TITLE }

private const val Columns = 3

/**
 * مكتبتي, per pages 19 and 20: three text tabs with a Signal underline, one quiet row under them
 * (count, sort, grid toggle), then a three-column poster grid with the title under the artwork.
 * No shelf is named after a provider and no card says where a title came from: the screen reads as
 * one library. Red is only ever the underline.
 */
@Composable
fun MiraLibrary(
    state: MiraLibraryState,
    title: String,
    /** The order the library is actually in, owned by the view model, not by this screen. */
    sort: LibrarySort,
    /** Ask for a new order. The screen never sorts on its own. */
    onSort: (LibrarySort) -> Unit,
    onOpen: (SyncAPI.LibraryItem) -> Unit,
    onLongPress: (SyncAPI.LibraryItem) -> Unit,
    /** Downloads is a tab inside Library, so the header carries the way in. */
    onDownloads: (() -> Unit)? = null,
    /** The empty state's one action. */
    onFindSomething: (() -> Unit)? = null,
) {
    var tab by remember { mutableStateOf(LibraryTab.SAVED) }
    // The quiet row's toggle: three-column posters, or one full-width card per title. The choice
    // is kept across rotation and process death.
    var cards by rememberSaveable { mutableStateOf(false) }
    // The shelf's own search. The stock search bar is taken out of the tree on this screen, so
    // without this the library had no way to search itself at all.
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val all = remember(state.sections) {
        val seen = HashSet<String>()
        state.sections
            .flatMap { it.items }
            .filter { seen.add(it.syncId) }
    }
    val inProgress = remember(all) {
        all.filter { item ->
            val total = item.episodesTotal ?: 0
            val done = item.episodesCompleted ?: 0
            total > 0 && done in 1 until total
        }
    }
    val matched = remember(all, query) {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) all
        else all.filter { it.name.lowercase(Locale.ROOT).contains(needle) }
    }
    val inProgressIds = remember(inProgress) { inProgress.mapTo(HashSet()) { it.syncId } }
    val shown = remember(tab, sort, matched, inProgressIds) {
        val base = if (tab == LibraryTab.PROGRESS) {
            matched.filter { it.syncId in inProgressIds }
        } else {
            matched
        }
        when (sort) {
            LibrarySort.RECENT -> base.sortedByDescending { it.lastUpdatedUnixTime ?: 0L }
            LibrarySort.TITLE -> base.sortedBy { it.name.lowercase() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = MiraSpace.Screen, end = MiraSpace.Screen, top = MiraScale.s4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MiraText(text = title, style = MiraType.Screen)
            Row(horizontalArrangement = Arrangement.spacedBy(MiraScale.s2)) {
                RoundIconButton(
                    onClick = {
                        if (searching) query = ""
                        searching = !searching
                    },
                    label = stringResource(R.string.mira_library_search),
                ) { tint -> SearchMark(tint) }
                if (onDownloads != null) {
                    RoundIconButton(
                        onClick = onDownloads,
                        label = stringResource(R.string.mira_downloads_title),
                    ) { tint ->
                        DownloadMark(tint)
                    }
                }
            }
        }

        if (searching) {
            LibrarySearchField(
                query = query,
                onQuery = { query = it },
                onClose = {
                    query = ""
                    searching = false
                },
            )
        }

        TabRow(tab = tab, onSelect = { tab = it })

        if (state.error == null && state.sections.isNotEmpty() && tab != LibraryTab.COLLECTIONS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = MiraSpace.Screen, end = MiraSpace.Screen, top = MiraScale.s4, bottom = MiraScale.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiraText(
                    text = stringResource(R.string.mira_library_count, shown.size),
                    style = MiraType.Meta,
                    color = MiraToken.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(MiraShape.Pill)
                        .border(1.dp, MiraToken.borderStrong, MiraShape.Pill)
                        .clickable {
                            onSort(
                                if (sort == LibrarySort.RECENT) LibrarySort.TITLE
                                else LibrarySort.RECENT
                            )
                        }
                        .padding(horizontal = MiraScale.s3, vertical = MiraScale.s2)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiraText(
                            text = stringResource(
                                if (sort == LibrarySort.RECENT) R.string.mira_library_sort_recent
                                else R.string.mira_library_sort_title
                            ),
                            style = MiraType.Meta,
                            color = MiraToken.textPrimary,
                        )
                        Spacer(Modifier.size(MiraScale.s1))
                        SortMark(MiraToken.textSecondary)
                    }
                }
                Spacer(Modifier.size(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { cards = !cards }
                        .padding(MiraScale.s1)
                ) {
                    if (cards) RowsMark(MiraToken.textSecondary) else GridMark(MiraToken.textSecondary)
                }
            }
        }

        // The content area owns everything below the controls, so the rows start at the top of
        // that area instead of being pushed to the bottom edge or floating over it.
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
        when {
            state.error != null -> Message(state.emptyTitle, state.error, null)
            state.sections.isEmpty() && state.loading -> Loading()
            state.sections.isEmpty() -> Message(
                state.emptyTitle.ifBlank { stringResource(R.string.mira_library_empty_title) },
                state.emptyBody.ifBlank { stringResource(R.string.mira_library_empty_body) },
                onFindSomething,
            )
            tab == LibraryTab.COLLECTIONS -> Collections(state.sections)
            shown.isEmpty() && query.isNotBlank() -> Message(
                stringResource(R.string.mira_library_no_results, query.trim()),
                null,
                null,
            )
            shown.isEmpty() -> Message(
                stringResource(R.string.mira_library_empty_title),
                stringResource(R.string.mira_library_empty_body),
                onFindSomething,
            )
            cards -> CardList(items = shown, onOpen = onOpen, onLongPress = onLongPress)
            else -> Grid(
                items = shown,
                columns = Columns,
                onOpen = onOpen,
                onLongPress = onLongPress,
            )
            }
        }
    }
}

/**
 * The library's search field. It filters the shelf that is already on the device, so it answers
 * as the user types instead of asking a provider.
 */
@Composable
private fun LibrarySearchField(
    query: String,
    onQuery: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MiraSpace.Screen, end = MiraSpace.Screen, top = MiraScale.s3)
            .height(44.dp)
            .clip(MiraShape.Pill)
            .background(MiraColors.Graphite)
            .border(1.dp, MiraToken.borderStrong, MiraShape.Pill)
            .padding(horizontal = MiraScale.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchMark(MiraToken.textSecondary)
        Spacer(Modifier.width(MiraScale.s2))
        Box(modifier = Modifier.weight(1f)) {
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MiraType.Body.copy(color = MiraToken.textPrimary),
                cursorBrush = SolidColor(MiraColors.Red),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            if (query.isEmpty()) {
                MiraText(
                    text = stringResource(R.string.mira_library_search_hint),
                    style = MiraType.Body,
                    color = MiraToken.textSecondary,
                )
            }
        }
        val closeLabel = stringResource(R.string.mira_library_search_close)
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClickLabel = closeLabel, onClick = onClose)
                    .semantics { contentDescription = closeLabel }
                    .padding(MiraScale.s1)
            ) {
                CloseMark(MiraToken.textSecondary)
            }
        }
    }
}

@Composable
private fun TabRow(tab: LibraryTab, onSelect: (LibraryTab) -> Unit) {
    val labels = listOf(
        LibraryTab.SAVED to stringResource(R.string.mira_library_tab_saved),
        LibraryTab.PROGRESS to stringResource(R.string.mira_library_tab_progress),
        LibraryTab.COLLECTIONS to stringResource(R.string.mira_library_tab_collections),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MiraSpace.Screen, end = MiraSpace.Screen, top = MiraScale.s2),
        horizontalArrangement = Arrangement.spacedBy(MiraScale.s2),
    ) {
        labels.forEach { (which, label) ->
            val active = which == tab
            // Three equal slots, so the row always fits the width instead of overflowing, and
            // inside each slot the tab takes its label's own width so the underline matches the
            // word rather than the slot.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onSelect(which) },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.width(IntrinsicSize.Max),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MiraText(
                        text = label,
                        style = MiraType.Body,
                        color = if (active) MiraToken.textPrimary else MiraToken.textSecondary,
                        fontWeight = if (active) androidx.compose.ui.text.font.FontWeight.Bold else null,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = MiraScale.s2),
                    )
                    Box(
                        modifier = Modifier
                            .height(2.dp)
                            .fillMaxWidth()
                            .background(if (active) MiraToken.interactivePrimary else Color.Transparent)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Grid(
    items: List<SyncAPI.LibraryItem>,
    columns: Int,
    onOpen: (SyncAPI.LibraryItem) -> Unit,
    onLongPress: (SyncAPI.LibraryItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = MiraSpace.Bottom),
    ) {
        items(items.chunked(columns)) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MiraSpace.Screen, vertical = MiraScale.s2),
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
            ) {
                row.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        LibraryCard(
                            item = item,
                            onOpen = { onOpen(item) },
                            onLongPress = { onLongPress(item) },
                        )
                    }
                }
                repeat(columns - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryCard(
    item: SyncAPI.LibraryItem,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val total = item.episodesTotal ?: 0
    val done = item.episodesCompleted ?: 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MiraShape.Poster)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
    ) {
        Box {
            MiraPoster(
                item = item,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
            )
            if (total > 0 && done in 1 until total) {
                MiraProgressBar(
                    fraction = done.toFloat() / total.toFloat(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = MiraScale.s3, vertical = MiraScale.s3)
                )
            }
        }
        MiraPosterTitle(text = item.name)
    }
}

/** Cards mode: one title per full-width row, the artwork at 2:3 on the leading edge. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardList(
    items: List<SyncAPI.LibraryItem>,
    onOpen: (SyncAPI.LibraryItem) -> Unit,
    onLongPress: (SyncAPI.LibraryItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = MiraScale.s1, bottom = MiraSpace.Bottom),
    ) {
        items(items, key = { it.syncId }) { item ->
            val total = item.episodesTotal ?: 0
            val done = item.episodesCompleted ?: 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onOpen(item) },
                        onLongClick = { onLongPress(item) },
                    )
                    .padding(horizontal = MiraSpace.Screen, vertical = MiraScale.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 108.dp)
                        .clip(MiraShape.Poster)
                ) {
                    MiraPoster(
                        item = item,
                        modifier = Modifier
                            .width(72.dp)
                            .height(108.dp)
                    )
                    if (total > 0 && done in 1 until total) {
                        MiraProgressBar(
                            fraction = done.toFloat() / total.toFloat(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = MiraScale.s2, vertical = MiraScale.s2)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                ) {
                    MiraText(
                        text = item.name,
                        style = MiraType.CardTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = remember(item) { libraryMeta(item) }
                    if (meta.isNotBlank()) {
                        MiraText(
                            text = meta,
                            style = MiraType.Meta,
                            color = MiraToken.textSecondary,
                            modifier = Modifier.padding(top = MiraScale.s1),
                        )
                    }
                }
            }
        }
    }
}

/** Year and episode progress, nothing about where the title came from. */
private fun libraryMeta(item: SyncAPI.LibraryItem): String {
    val parts = ArrayList<String>(2)
    item.releaseDate?.let { date ->
        runCatching { SimpleDateFormat("yyyy", Locale.US).format(date) }
            .getOrNull()
            ?.let { parts.add(it) }
    }
    val total = item.episodesTotal ?: 0
    val done = item.episodesCompleted ?: 0
    if (total > 0) parts.add("$done / $total")
    return parts.joinToString(" · ")
}

/** The user's own lists, still under the same grid language. */
@Composable
private fun Collections(sections: List<MiraLibrarySection>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = MiraScale.s4, bottom = MiraSpace.Bottom),
    ) {
        items(sections) { section ->
            MiraSectionHeader(title = section.title, trailing = section.count)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MiraSpace.Screen, vertical = MiraScale.s2)
            ) {
                section.items.take(Columns).chunked(Columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                        row.forEach { item ->
                            Box(modifier = Modifier.weight(1f)) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    MiraPoster(
                                        item = item,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                    )
                                    MiraPosterTitle(text = item.name)
                                }
                            }
                        }
                        repeat(Columns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** The designed empty and failure states, both on the same bones. */
@Composable
private fun Message(title: String?, body: String?, action: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = MiraScale.s5)
            .padding(top = 44.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .drawBehind {
                    drawRoundRect(
                        color = MiraToken.borderStrong,
                        style = Stroke(
                            width = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        ),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            BookmarkMark(MiraToken.textSecondary)
        }
        if (!title.isNullOrBlank()) {
            MiraText(
                text = title,
                style = MiraType.HeroSmall,
                modifier = Modifier.padding(top = MiraScale.s5)
            )
        }
        if (!body.isNullOrBlank()) {
            MiraText(
                text = body,
                style = MiraType.Body,
                color = MiraToken.textSecondary,
                modifier = Modifier.padding(top = MiraScale.s3)
            )
        }
        if (action != null) {
            MiraPillButton(
                text = stringResource(R.string.mira_library_empty_action),
                onClick = action,
                modifier = Modifier.padding(top = MiraScale.s4),
            )
        }
    }
}

/** The grid while the library is still coming in: quiet blocks, never a spinner. */
@Composable
private fun Loading() {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = MiraSpace.Screen)) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = MiraScale.s2),
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
            ) {
                repeat(Columns) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(MiraShape.Poster)
                                .background(MiraColors.Graphite)
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = MiraScale.s3)
                                .fillMaxWidth(0.8f)
                                .height(12.dp)
                                .clip(MiraShape.Pill)
                                .background(MiraColors.Graphite)
                        )
                    }
                }
            }
        }
    }
}

// --- marks -------------------------------------------------------------------------------
// Drawn on the same 24 grid and 1.75 stroke as the bottom bar, so the screen has one icon set.

private fun DrawScope.mark(data: String, color: Color, width: Float = 1.75f) {
    drawPath(
        PathParser().parsePathString(data).toPath(),
        color,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

@Composable
private fun IconCanvas(color: Color, size: Int = 24, draw: DrawScope.() -> Unit) {
    Canvas(modifier = Modifier.size(size.dp)) {
        val s = this.size.minDimension / 24f
        scale(s, s, pivot = Offset.Zero) { draw() }
    }
}

@Composable
private fun DownloadMark(tint: Color) = IconCanvas(tint, 20) {
    mark("M12,4.4 V15.2", tint)
    mark("M7.6,10.9 L12,15.3 L16.4,10.9", tint)
    mark("M5.4,19.6 H18.6", tint)
}

/** The concept's grid mark: four squares, not three lines. Three lines read as a menu. */
@Composable
private fun GridMark(tint: Color) = IconCanvas(tint, 20) {
    val side = 7f
    val gap = 2f
    val start = 4f
    listOf(0f, 1f).forEach { row ->
        listOf(0f, 1f).forEach { col ->
            drawRoundRect(
                color = tint,
                topLeft = Offset(start + col * (side + gap), start + row * (side + gap)),
                size = Size(side, side),
                cornerRadius = CornerRadius(1.5f, 1.5f),
                style = Stroke(width = 1.75f, cap = StrokeCap.Round)
            )
        }
    }
}

/** The inverse of the grid mark: three rows, for the full-width card mode. */
@Composable
private fun RowsMark(tint: Color) = IconCanvas(tint, 20) {
    mark("M5,6.6 H19", tint)
    mark("M5,12 H19", tint)
    mark("M5,17.4 H19", tint)
}

/** The magnifier the header and the search field share. */
@Composable
private fun SearchMark(tint: Color) = IconCanvas(tint, 20) {
    drawCircle(
        color = tint,
        radius = 5.4f,
        center = Offset(10.4f, 10.4f),
        style = Stroke(width = 1.75f, cap = StrokeCap.Round),
    )
    mark("M14.4,14.4 L18.6,18.6", tint)
}

/** The sort chip's arrow: the same geometry as every other mark on the screen, not a glyph. */
@Composable
private fun SortMark(tint: Color) = IconCanvas(tint, 12) {
    mark("M6,9.6 L12,15.6 L18,9.6", tint)
}

@Composable
private fun CloseMark(tint: Color) = IconCanvas(tint, 16) {
    mark("M5,5 L19,19", tint)
    mark("M19,5 L5,19", tint)
}

@Composable
private fun BookmarkMark(tint: Color) = IconCanvas(tint, 24) {
    mark("M7,5 H17 V19.6 L12,15.6 L7,19.6 Z", tint)
}

@Composable
private fun RoundIconButton(
    onClick: () -> Unit,
    label: String?,
    content: @Composable (Color) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(50))
            .background(MiraColors.Graphite)
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { label?.let { contentDescription = it } },
        contentAlignment = Alignment.Center,
    ) {
        content(MiraColors.Ivory)
    }
}
