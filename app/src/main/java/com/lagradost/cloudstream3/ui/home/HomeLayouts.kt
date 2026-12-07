/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.item as gridItem
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.mira.app.R

/** Home screen layouts. The id is the stored preference value. */
enum class HomeLayout(val id: Int) {
    SPOTLIGHT(0),
    GRID(1),
    SHELVES(2);

    companion object {
        /** Anything unknown falls back to Spotlight, the default. */
        fun fromId(id: Int): HomeLayout = entries.firstOrNull { it.id == id } ?: SPOTLIGHT
    }
}

/** One homepage row as the Compose screens see it. */
class HomeSection(
    val name: String,
    val items: List<SearchResponse>,
    val hasNext: Boolean,
    val source: HomeViewModel.ExpandableHomepageList?,
)

/** State the fragment writes to. The Compose screen reads it and recomposes. */
class HomeComposeState {
    var layout by mutableStateOf(HomeLayout.SPOTLIGHT)
    var sections by mutableStateOf<List<HomeSection>>(emptyList())
    var resume by mutableStateOf<List<SearchResponse>>(emptyList())
}

/** Actions the Compose screen sends back to the fragment. */
class HomeComposeActions(
    val onOpen: (SearchResponse) -> Unit,
    val onSeeAll: (HomeSection) -> Unit,
    val onSearch: (String) -> Unit,
    val onShowMore: (HomeSection) -> Unit,
)

private val Obsidian = Color(0xFF101012)
private val Graphite = Color(0xFF202024)
private val Crimson = Color(0xFF761D2C)
private val VividRed = Color(0xFFF04452)
private val Ivory = Color(0xFFF2EEEE)
private val Muted = Color(0xFFF2EEEE).copy(alpha = 0.66f)
private val Line = Color(0xFFF2EEEE).copy(alpha = 0.12f)

private val DisplayFont = FontFamily(Font(R.font.bricolage_variable, FontWeight.ExtraBold))
private val TextFont = FontFamily(Font(R.font.manrope_variable))

/** Bottom padding keeps the last row clear of the floating buttons. */
private val BottomSpace = 120.dp

@Composable
fun HomeLayoutScreen(state: HomeComposeState, actions: HomeComposeActions) {
    when (state.layout) {
        HomeLayout.SPOTLIGHT -> SpotlightHome(state, actions)
        HomeLayout.GRID -> GridHome(state, actions)
        HomeLayout.SHELVES -> ShelvesHome(state, actions)
    }
}

// ---------- shared pieces ----------

/** Poster image on a depth gradient. The gradient shows while the image loads or if none exists. */
@Composable
private fun Poster(item: SearchResponse, modifier: Modifier) {
    val context = LocalContext.current
    val url = item.posterUrl
    val request = remember(url, item.posterHeaders) {
        ImageRequest.Builder(context)
            .data(url)
            .httpHeaders(NetworkHeaders.Builder().also { headers ->
                headers["User-Agent"] = USER_AGENT
                item.posterHeaders?.forEach { (key, value) -> headers[key] = value }
            }.build())
            .build()
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Crimson, Graphite, Obsidian)))
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = request,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, onSeeAll: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            color = Ivory,
            fontFamily = DisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (onSeeAll != null) {
            Text(
                text = stringResource(R.string.home_layout_see_all),
                color = Muted,
                fontFamily = TextFont,
                fontSize = 13.sp,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clickable(onClick = onSeeAll)
            )
        }
    }
}

@Composable
private fun TitleLine(text: String, sub: String?) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = text,
            color = Ivory,
            fontFamily = TextFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!sub.isNullOrBlank()) {
            Text(text = sub, color = Muted, fontFamily = TextFont, fontSize = 12.sp, maxLines = 1)
        }
    }
}

// ---------- Spotlight: one featured title, then rails ----------

@Composable
private fun SpotlightHome(state: HomeComposeState, actions: HomeComposeActions) {
    val hero = state.sections.firstNotNullOfOrNull { section ->
        section.items.firstOrNull { !it.posterUrl.isNullOrBlank() } ?: section.items.firstOrNull()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = BottomSpace)
    ) {
        if (hero != null) {
            item { SpotlightHero(hero, actions) }
        }
        items(state.sections) { section ->
            SectionHeader(
                title = section.name,
                onSeeAll = section.source?.let { { actions.onSeeAll(section) } }
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(section.items) { item ->
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clickable { actions.onOpen(item) }
                    ) {
                        Poster(item, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                        TitleLine(item.name, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightHero(item: SearchResponse, actions: HomeComposeActions) {
    Box(modifier = Modifier.fillMaxWidth().height(440.dp)) {
        Poster(item, Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Obsidian)))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.home_layout_featured).uppercase(),
                color = Muted,
                fontFamily = TextFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 1.4.sp
            )
            Text(
                text = item.name,
                color = Ivory,
                fontFamily = DisplayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
                lineHeight = 38.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(VividRed)
                    .clickable { actions.onOpen(item) }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.home_layout_open),
                    color = Obsidian,
                    fontFamily = TextFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

// ---------- Grid: search, filter chips and a grid of titles ----------

private enum class GridFilter(val labelRes: Int) {
    ALL(R.string.home_layout_filter_all),
    MOVIES(R.string.home_layout_filter_movies),
    SERIES(R.string.home_layout_filter_series),
    ANIME(R.string.home_layout_filter_anime);

    fun matches(type: TvType?): Boolean = when (this) {
        ALL -> true
        MOVIES -> type == TvType.Movie || type == TvType.AnimeMovie
        SERIES -> type == TvType.TvSeries || type == TvType.Cartoon
        ANIME -> type == TvType.Anime || type == TvType.OVA
    }
}

@Composable
private fun GridHome(state: HomeComposeState, actions: HomeComposeActions) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(GridFilter.ALL) }
    val visible = remember(state.sections, filter) {
        state.sections.flatMap { it.items }
            .distinctBy { it.url }
            .filter { filter.matches(it.type) }
    }
    val more = state.sections.filter { it.hasNext }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = BottomSpace),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        gridItem(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(R.string.home_layout_discover),
                    color = Ivory,
                    fontFamily = DisplayFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp
                )
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    onSubmit = { actions.onSearch(query) }
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GridFilter.entries.forEach { option ->
                        val selected = option == filter
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Ivory else Color.Transparent)
                                .border(1.dp, if (selected) Ivory else Line, RoundedCornerShape(50))
                                .clickable { filter = option }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(option.labelRes),
                                color = if (selected) Obsidian else Ivory,
                                fontFamily = TextFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
        gridItems(visible, key = { it.url }) { item ->
            Column(modifier = Modifier.clickable { actions.onOpen(item) }) {
                Poster(item, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                TitleLine(item.name, null)
            }
        }
        if (more.isNotEmpty()) {
            gridItem(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Graphite)
                        .clickable { more.forEach(actions.onShowMore) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.home_layout_show_more),
                        color = Ivory,
                        fontFamily = TextFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onSubmit: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Graphite)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = Ivory, fontFamily = TextFont, fontSize = 16.sp),
            cursorBrush = SolidColor(VividRed),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_layout_search_hint),
                        color = Muted,
                        fontFamily = TextFont,
                        fontSize = 16.sp
                    )
                }
                inner()
            }
        )
    }
}

// ---------- Shelves: continue watching, then rails ----------

@Composable
private fun ShelvesHome(state: HomeComposeState, actions: HomeComposeActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = BottomSpace)
    ) {
        item {
            Text(
                text = stringResource(R.string.home_layout_shelves_sub),
                color = Muted,
                fontFamily = TextFont,
                fontSize = 16.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
            )
        }
        if (state.resume.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_layout_continue),
                    onSeeAll = null
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.resume) { item ->
                        ResumeCard(item, onClick = { actions.onOpen(item) })
                    }
                }
            }
        }
        items(state.sections) { section ->
            SectionHeader(
                title = section.name,
                onSeeAll = section.source?.let { { actions.onSeeAll(section) } }
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(section.items) { item ->
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clickable { actions.onOpen(item) }
                    ) {
                        Poster(item, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                        TitleLine(item.name, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeCard(item: SearchResponse, onClick: () -> Unit) {
    val pos = (item as? DataStoreHelper.ResumeWatchingResult)?.watchPos
    val fraction = if (pos != null && pos.duration > 0L) {
        (pos.position.toFloat() / pos.duration.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val minutesLeft = if (pos != null && pos.duration > pos.position) {
        ((pos.duration - pos.position) / 60_000L).coerceAtLeast(1L)
    } else null

    Column(
        modifier = Modifier
            .width(264.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            Poster(item, Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Ivory.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(VividRed)
                )
            }
        }
        val sub = minutesLeft?.let {
            stringResource(R.string.home_layout_time_left, it.toInt())
        }
        TitleLine(item.name, sub)
    }
}
