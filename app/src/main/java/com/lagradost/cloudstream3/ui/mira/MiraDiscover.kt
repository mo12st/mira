/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mira.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.ui.search.SearchHistoryItem

/** One source's results for the current query. */
class MiraSearchSection(
    val name: String,
    val items: List<SearchResponse>,
    val hasNext: Boolean,
)

/** What Discover knows. The fragment writes it, the screen reads it. */
class MiraDiscoverState {
    var query by mutableStateOf("")
    var loading by mutableStateOf(false)

    /** True once a search has run, so an empty result list can be told apart from the idle screen. */
    var searched by mutableStateOf(false)
    var sections by mutableStateOf<List<MiraSearchSection>>(emptyList())
    var history by mutableStateOf<List<SearchHistoryItem>>(emptyList())
    var suggestions by mutableStateOf<List<String>>(emptyList())

    /** Types the installed sources actually support, so the chips never offer something empty. */
    var types by mutableStateOf<List<TvType>>(emptyList())
    var selectedTypes by mutableStateOf<Set<TvType>>(emptySet())
    var providers by mutableStateOf<List<String>>(emptyList())
    var selectedProviders by mutableStateOf<Set<String>>(emptySet())
    var filterOpen by mutableStateOf(false)
    /** Sources that did not answer the last search. */
    var failedProviders by mutableStateOf<List<String>>(emptyList())
}

/** What the screen sends back to the fragment. */
class MiraDiscoverActions(
    val onQuery: (String) -> Unit,
    val onClear: () -> Unit,
    val onSubmit: (String) -> Unit,
    val onVoice: () -> Unit,
    val onTypeToggle: (TvType?) -> Unit,
    val onOpenFilter: () -> Unit,
    val onCloseFilter: () -> Unit,
    val onProviderToggle: (String) -> Unit,
    val onApplyFilter: () -> Unit,
    val onHistoryOpen: (SearchHistoryItem) -> Unit,
    val onHistoryRemove: (SearchHistoryItem) -> Unit,
    val onHistoryClear: () -> Unit,
    val onSuggestion: (String) -> Unit,
    val onOpen: (SearchResponse) -> Unit,
    /** Play the title straight from the row. */
    val onPlay: (SearchResponse) -> Unit,
    val onMore: (String) -> Unit,
)

private val Obsidian = MiraColors.Obsidian
private val Graphite = MiraColors.Graphite
private val Red = MiraColors.Red
private val Ivory = MiraColors.Ivory
private val Muted = MiraColors.Muted
private val Line = MiraColors.Line

/**
 * Screen 02 of the sheet. A search field, the type chips, then results. With an empty field it
 * shows real search history, never invented picks, and the count in a header is the real count.
 */
@Composable
fun MiraDiscover(state: MiraDiscoverState, actions: MiraDiscoverActions) {
    // One list out of every source's answer. The screen is one library, not a stack of plugins.
    // The merge runs off the composition thread: with a full cap of sources it is hundreds of
    // titles, and doing that work inside composition janks the first frame of every search.
    val merged by produceState(initialValue = emptyList<Pair<String, SearchResponse>>(), state.sections) {
        value = withContext(Dispatchers.Default) {
            // An entry with no name is junk a provider returned, not a title. It is dropped where
            // the results are read, so no grid draws it and Details can never be opened on it.
            mergeSections(state.sections).filter { it.second.name.hasVisibleTitle() }
        }
    }
    val anyMore = remember(state.sections) { state.sections.any { it.hasNext } }
    // The chips are the kinds of title on screen, plus whatever is selected so a filter can
    // always be undone, and the first few types before a search has run.
    val chips = remember(merged, state.types, state.selectedTypes) {
        val inResults = merged.mapNotNull { it.second.type }.toSet()
        (inResults + state.selectedTypes).filter { it in state.types }
            .ifEmpty { state.types.take(4) }
            .sortedBy { it.ordinal }
    }
    Box(modifier = Modifier.fillMaxSize().background(Obsidian)) {
        LazyVerticalGrid(
            // Three columns: the sheet's grid reads as a shelf, not a list of two wide cards.
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(
                start = MiraSpace.Screen,
                end = MiraSpace.Screen,
                top = MiraScale.s3,
                bottom = MiraSpace.Bottom,
            ),
            horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s4),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    MiraText(stringResource(R.string.mira_search_title), style = MiraType.Screen)
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchField(state, actions)
            }

            if (chips.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TypeChips(state, chips, actions)
                }
            }

            val showSuggestions = state.query.isNotBlank() && state.suggestions.isNotEmpty()
            val idle = state.query.isBlank() && !state.searched && state.sections.isEmpty()

            if (state.failedProviders.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    // Its own band, with the room its ascenders need: the line used to be cut at
                    // the top because it sat flush against the chips above it.
                    MiraText(
                        text = stringResource(
                            R.string.mira_discover_failed_sources,
                            state.failedProviders.size
                        ),
                        style = MiraType.Meta,
                        color = Muted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = MiraScale.s3, bottom = MiraScale.s1),
                    )
                }
            }

            when {
                showSuggestions -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Suggestions(state, actions)
                }

                idle -> item(span = { GridItemSpan(maxLineSpan) }) {
                    if (state.history.isEmpty()) IdleEmpty(actions) else History(state, actions)
                }

                state.loading && state.sections.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadingRow()
                }

                state.searched && state.sections.isEmpty() && !state.loading ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        NoResults(state, actions)
                    }

                else -> {
                    gridItems(items = merged, key = { it.first }) { entry ->
                        val item = entry.second
                        ResultRow(
                            item = item,
                            onOpen = { actions.onOpen(item) },
                        )
                    }
                    if (anyMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(top = MiraScale.s1),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                MiraPillButton(
                                    text = stringResource(R.string.mira_discover_load_more),
                                    // Every source that still has pages is asked at once, so the
                                    // button belongs to the list rather than to one of them.
                                    onClick = {
                                        state.sections.filter { it.hasNext }
                                            .forEach { actions.onMore(it.name) }
                                    },
                                    filled = false
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.filterOpen) {
            FilterPanel(state, actions)
        }
    }
}

// ---------- search field ----------

@Composable
private fun SearchField(state: MiraDiscoverState, actions: MiraDiscoverActions) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // The field does not grab focus on entry. Opening Search used to raise the keyboard over the
    // history the screen exists to show, and - because the intro is drawn over the same window -
    // over the intro's own start button.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(MiraShape.Pill)
            .background(Graphite)
            .border(1.dp, Line, MiraShape.Pill)
            .padding(horizontal = MiraScale.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mira_search),
            contentDescription = null,
            tint = Muted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            BasicTextField(
                value = state.query,
                onValueChange = actions.onQuery,
                singleLine = true,
                textStyle = MiraType.RowTitle,
                cursorBrush = SolidColor(Red),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        actions.onSubmit(state.query)
                    }
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            if (state.query.isBlank()) {
                // One line, cut with an ellipsis: the hint shares its row with four marks, and a
                // sentence that wraps runs under them.
                MiraText(
                    text = stringResource(R.string.mira_discover_hint),
                    style = MiraType.Body,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        // One control at the trailing edge, never two stacked on the same corner: with text in
        // the field the clear mark takes the mic's place, because dictating and clearing at the
        // same moment is not a thing anyone does.
        if (state.query.isNotBlank()) {
            Icon(
                painter = painterResource(R.drawable.ic_mira_close),
                contentDescription = stringResource(R.string.mira_discover_clear),
                tint = Muted,
                modifier = Modifier.size(20.dp).clickable { actions.onClear() }
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_mira_mic),
                contentDescription = stringResource(R.string.mira_discover_voice),
                tint = Muted,
                modifier = Modifier.size(20.dp).clickable { actions.onVoice() }
            )
        }
    }
}

// ---------- type chips ----------

@Composable
private fun TypeChips(
    state: MiraDiscoverState,
    types: List<TvType>,
    actions: MiraDiscoverActions,
) {
    // Chips wrap instead of scrolling. A scrolling row always cuts its last chip at the edge,
    // which reads as a broken chip rather than as "there is more to the side".
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MiraScale.s2),
        verticalArrangement = Arrangement.spacedBy(MiraScale.s2),
    ) {
        Chip(
            text = stringResource(R.string.mira_discover_chip_all),
            selected = state.selectedTypes.isEmpty(),
            onClick = { actions.onTypeToggle(null) }
        )
        types.forEach { type ->
            Chip(
                text = typeLabel(type),
                selected = state.selectedTypes.contains(type),
                onClick = { actions.onTypeToggle(type) }
            )
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(MiraShape.Pill)
            .background(if (selected) Ivory else Graphite)
            .border(1.dp, if (selected) Ivory else Line, MiraShape.Pill)
            .clickable { onClick() }
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s2)
    ) {
        MiraText(
            text = text,
            style = MiraType.Meta,
            color = if (selected) Obsidian else Muted
        )
    }
}

@Composable
private fun typeLabel(type: TvType): String = when (type) {
    TvType.Movie -> stringResource(R.string.mira_discover_chip_films)
    TvType.TvSeries -> stringResource(R.string.mira_discover_chip_series)
    TvType.Anime -> stringResource(R.string.mira_discover_chip_anime)
    else -> type.name
}

// ---------- idle: history, or a designed empty state ----------

@Composable
private fun History(state: MiraDiscoverState, actions: MiraDiscoverActions) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = MiraScale.s2)) {
        MiraSectionHeader(
            title = stringResource(R.string.mira_discover_recent),
            trailing = stringResource(R.string.mira_discover_clear),
            onTrailingClick = actions.onHistoryClear
        )
        Spacer(Modifier.height(6.dp))
        state.history.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MiraShape.Card)
                    .clickable { actions.onHistoryOpen(item) }
                    .padding(horizontal = MiraScale.s1, vertical = MiraScale.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mira_search),
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(12.dp))
                MiraText(
                    text = item.searchText,
                    style = MiraType.RowTitle,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_mira_close),
                    contentDescription = stringResource(R.string.mira_discover_remove),
                    tint = Muted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { actions.onHistoryRemove(item) }
                )
            }
        }
    }
}

@Composable
private fun IdleEmpty(actions: MiraDiscoverActions) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = MiraScale.s5)) {
        MiraText(
            stringResource(R.string.mira_discover_empty_title),
            style = MiraType.Section
        )
        Spacer(Modifier.height(8.dp))
        MiraText(
            stringResource(R.string.mira_discover_empty_body),
            style = MiraType.Body
        )
        Spacer(Modifier.height(20.dp))
        MiraPillButton(
            text = stringResource(R.string.mira_discover_empty_action),
            onClick = actions.onOpenFilter,
            filled = true
        )
    }
}

// ---------- results ----------

/**
 * Every source's results in one list, in the order the sources answered, with a title that two
 * sources both returned shown once.
 *
 * Identity is the title and its type, which is what the screen can actually tell apart: the source
 * name is not on the surface any more, so the same film from two sources has to be one row. A film
 * and a series of the same name stay separate rows. The TMDB identity, which also merges remakes
 * and regional titles, is the next piece.
 */
private fun mergeSections(sections: List<MiraSearchSection>): List<Pair<String, SearchResponse>> {
    val seen = HashSet<String>()
    val out = ArrayList<Pair<String, SearchResponse>>()
    sections.forEach { section ->
        section.items.forEach { item ->
            val key = item.name.trim().lowercase() + "|" + (item.type?.name ?: "")
            if (seen.add(key)) out.add(key to item)
        }
    }
    return out
}

/**
 * One title in the grid: the poster, the title under it, and the kind of title below that in a
 * quieter voice. The card carries no play control - the poster is the target and the tap opens
 * the title, which is the only thing a result card can honestly promise before a source is
 * chosen. The poster box has one fixed shape for every card, so every row is a clean rectangle
 * and every title sits on the same baseline.
 */
@Composable
private fun ResultRow(
    item: SearchResponse,
    onOpen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MiraShape.Card)
            .clickable { onOpen() },
    ) {
        MiraPoster(
            item = item,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = MiraShape.Poster,
        )
        Spacer(Modifier.height(8.dp))
        // The title sits in a box of exactly three lines whatever it needs, and the box is
        // filled so every line starts at the same edge. That is what keeps the kind line on one
        // baseline across a row: a one-line title and a three-line title reserve the same space.
        // The height follows the font scale, so a person running larger text does not get a
        // clipped title.
        val titleLine = with(LocalDensity.current) { 16.sp.toDp() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(titleLine * 3),
            contentAlignment = Alignment.TopStart,
        ) {
            MiraText(
                text = item.name,
                // Sized for a card in a three-column grid. At this card width a title and its
                // year need three short lines, so the card gives them three rather than cutting
                // the year off.
                style = MiraType.CardTitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // The kind of title, and nothing about where it came from: no source is named on the
        // search surface.
        val sub = item.type?.let { typeLabel(it) } ?: ""
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            MiraText(
                text = sub,
                style = MiraType.Meta,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LoadingRow() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MiraScale.s5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            color = MiraToken.textSecondary,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        MiraText(stringResource(R.string.mira_discover_searching), style = MiraType.Body)
    }
}

@Composable
private fun NoResults(state: MiraDiscoverState, actions: MiraDiscoverActions) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = MiraScale.s5)) {
        MiraText(
            stringResource(R.string.mira_discover_no_results_title, state.query),
            style = MiraType.Section
        )
        Spacer(Modifier.height(8.dp))
        MiraText(stringResource(R.string.mira_discover_no_results_body), style = MiraType.Body)
        Spacer(Modifier.height(20.dp))
        MiraPillButton(
            text = stringResource(R.string.mira_discover_empty_action),
            onClick = actions.onOpenFilter,
            filled = true
        )
    }
}

// ---------- suggestions ----------

@Composable
private fun Suggestions(state: MiraDiscoverState, actions: MiraDiscoverActions) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = MiraScale.s2)) {
        state.suggestions.forEach { suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MiraShape.Card)
                    .clickable { actions.onSuggestion(suggestion) }
                    .padding(horizontal = MiraScale.s1, vertical = MiraScale.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mira_search),
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(12.dp))
                MiraText(suggestion, style = MiraType.RowTitle)
            }
        }
    }
}

// ---------- source and type filter ----------

@Composable
private fun FilterPanel(state: MiraDiscoverState, actions: MiraDiscoverActions) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Obsidian)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(MiraSpace.Screen)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiraText(
                    stringResource(R.string.mira_discover_filter),
                    style = MiraType.Section,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_mira_close),
                    contentDescription = stringResource(R.string.mira_discover_close),
                    tint = Muted,
                    modifier = Modifier.size(20.dp).clickable { actions.onCloseFilter() }
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s2),
            ) {
                state.types.forEach { type ->
                    Chip(
                        text = typeLabel(type),
                        selected = state.selectedTypes.contains(type),
                        onClick = { actions.onTypeToggle(type) }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(1),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                gridItems(items = state.providers) { provider ->
                    ProviderRow(
                        name = provider,
                        selected = state.selectedProviders.contains(provider),
                        onClick = { actions.onProviderToggle(provider) }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            MiraPillButton(
                text = stringResource(R.string.mira_discover_apply),
                onClick = actions.onApplyFilter,
                filled = true
            )
        }
    }
}

@Composable
private fun ProviderRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MiraShape.Card)
            .clickable { onClick() }
            .padding(vertical = MiraScale.s3, horizontal = MiraScale.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (selected) Ivory else Obsidian)
                .border(1.dp, if (selected) Ivory else Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Obsidian)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        MiraText(name, style = MiraType.RowTitle)
    }
}
