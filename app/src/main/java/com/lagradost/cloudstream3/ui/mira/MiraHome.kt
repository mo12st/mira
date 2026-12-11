/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/** What kind of title this is, as far as the Home page needs to know. */
enum class MiraCategory { Movie, Series, Anime, Live }

/** One chip: the category it filters the page to, and the word the surface shows for it. */
data class MiraChip(val label: String, val category: MiraCategory?)

/** One title on the Home page. Plain data, so the screen can be drawn without the app. */
data class MiraHomeItem(
    val id: String,
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val meta: String? = null,
    val progress: Float? = null,
    val remaining: String? = null,
    val category: MiraCategory? = null,
)

/**
 * How a shelf draws its titles. The data decides: one or two titles split the row, a handful fill a
 * grid, and only a long shelf is a rail. A page where every section is the same poster rail is the
 * thing this replaces.
 */
enum class MiraShelfLayout { Feature, Grid, Rail }

/** One shelf: a heading, its titles, the layout its content earns, and its way to see them all. */
data class MiraHomeRail(
    val title: String,
    val items: List<MiraHomeItem>,
    val layout: MiraShelfLayout = MiraShelfLayout.Rail,
    val seeAll: String? = null,
)

/** How many posters the discovery grid shows before See all takes over. */
private const val DISCOVERY_LIMIT = 12

/** The collection band between Discover and Trending. */
data class MiraHomeBand(
    val title: String,
    val sub: String?,
    val poster: String?,
)

/** Everything the Home page draws, and nothing it has to fetch. */
data class MiraHomeState(
    val hero: MiraHomeItem? = null,
    val heroLabel: String? = null,
    val continueWatching: List<MiraHomeItem> = emptyList(),
    val chips: List<MiraChip> = emptyList(),
    val selectedChip: MiraCategory? = null,
    val discovery: List<MiraHomeItem> = emptyList(),
    val band: MiraHomeBand? = null,
    val trending: List<MiraHomeItem> = emptyList(),
    val rails: List<MiraHomeRail> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val emptyTitle: String? = null,
    val emptyBody: String? = null,
    val playLabel: String = "Play",
    val continueLabel: String = "Continue watching",
    val seeAllLabel: String = "See all",
    val discoverLabel: String = "Discover",
    val trendingLabel: String = "Trending",
    val retryLabel: String = "Try again",
    val emptyActionLabel: String = "Add a source",
)

class MiraHomeActions(
    val onPlay: (MiraHomeItem) -> Unit = {},
    val onOpen: (MiraHomeItem) -> Unit = {},
    val onSeeAll: (String) -> Unit = {},
    val onChip: (MiraCategory?) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onEmptyAction: () -> Unit = {},
)

/** The one poster shape: 2:3, radius 6, and the 3px Signal progress on its bottom edge. */
@Composable
fun MiraPosterCard(
    item: MiraHomeItem,
    modifier: Modifier = Modifier,
    width: Int? = 132,
    onClick: () -> Unit = {},
) {
    // A card with no art is not drawn. A grey rectangle with a name under it is a placeholder,
    // and a missing asset never shows as a placeholder on this screen.
    if (item.poster.isNullOrBlank()) return
    Column(
        modifier = modifier
            .let { if (width != null) it.width(width.dp) else it.fillMaxWidth() }
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(MiraRadius.Poster))
                .background(MiraToken.bgSurface2)
        ) {
            AsyncImage(
                model = item.poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.progress != null && item.progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                        .background(MiraToken.bgCanvas)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(MiraToken.signal)
                    )
                }
            }
        }
        Spacer(Modifier.height(MiraScale.s2))
        MiraText(
            text = item.title,
            style = MiraTypeTokens.List,
            color = MiraToken.textPrimary,
            // Two lines, so a name that nearly fits is not cut mid-word at the first line.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.meta != null) {
            Spacer(Modifier.height(2.dp))
            MiraText(
                text = item.meta,
                style = MiraTypeTokens.Caption,
                color = MiraToken.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The landscape card Continue Watching uses: 16:9, radius 10, progress and time left. */
@Composable
private fun LandscapeCard(item: MiraHomeItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(232.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(MiraRadius.Media))
                .background(MiraToken.bgSurface2)
        ) {
            AsyncImage(
                model = item.backdrop ?: item.poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.progress != null && item.progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                        .background(MiraToken.bgCanvas)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(MiraToken.signal)
                    )
                }
            }
        }
        Spacer(Modifier.height(MiraScale.s2))
        MiraText(
            text = item.title,
            style = MiraTypeTokens.List,
            color = MiraToken.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.remaining != null) {
            Spacer(Modifier.height(2.dp))
            MiraText(
                text = item.remaining,
                style = MiraTypeTokens.Caption,
                color = MiraToken.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionHeading(title: String, seeAll: String?, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MiraScale.ScreenMargin, end = MiraScale.ScreenMargin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        MiraText(text = title, style = MiraTypeTokens.Section)
        if (seeAll != null) {
            MiraText(
                text = seeAll,
                style = MiraTypeTokens.Caption,
                color = MiraToken.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = MiraScale.s2, vertical = MiraScale.s1),
            )
        }
    }
}

/** The hero: one title, its metadata, and the page's one primary action. */
@Composable
private fun Hero(item: MiraHomeItem, label: String?, playLabel: String, onPlay: () -> Unit, onOpen: () -> Unit) {
    // A wide backdrop gets a wide hero with the words in their own band underneath. A source that
    // has only a portrait poster gets the poster beside the words, at poster size, never stretched
    // across the page. Either way the title sits on the canvas and not on the artwork, and it is
    // measured against the page width, so a long Arabic title wraps inside the margin instead of
    // being cut at both edges.
    val wide = !item.backdrop.isNullOrBlank()
    Column(
        // The hero is the first thing on the page and the app draws under the status bar, so it
        // keeps the top to itself: a title at heading size was being cut by the clock.
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = MiraScale.s6)
            .clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(MiraScale.s3)
    ) {
        if (wide) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
                AsyncImage(
                    model = item.backdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.5f to MiraToken.bgCanvas.copy(alpha = 0f),
                                1f to MiraToken.bgCanvas
                            )
                        )
                )
            }
            HeroWords(
                item = item,
                label = label,
                playLabel = playLabel,
                onPlay = onPlay,
                titleStyle = MiraTypeTokens.Display,
                modifier = Modifier.padding(horizontal = MiraScale.ScreenMargin)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MiraScale.ScreenMargin),
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s4),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(MiraRadius.Poster))
                        .background(MiraToken.bgSurface2)
                ) {
                    AsyncImage(
                        model = item.poster,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                HeroWords(
                    item = item,
                    label = label,
                    playLabel = playLabel,
                    onPlay = onPlay,
                    // Beside a poster the words have the width of the page minus the poster, so the
                    // title takes the heading rank: at display size it ran to three enormous lines
                    // and read as clipped even when it was whole.
                    titleStyle = MiraTypeTokens.Section,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** The hero's words, in a column of their own so nothing is drawn over the picture. */
@Composable
private fun HeroWords(
    item: MiraHomeItem,
    label: String?,
    playLabel: String,
    onPlay: () -> Unit,
    titleStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MiraScale.s2)
    ) {
        if (label != null) {
            MiraText(
                text = label,
                style = MiraTypeTokens.Label,
                color = MiraToken.textSecondary,
                maxLines = 1,
            )
        }
        MiraText(
            text = item.title,
            style = titleStyle,
            color = MiraToken.textPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
        )
        if (item.meta != null) {
            MiraText(
                text = item.meta,
                style = MiraTypeTokens.Caption,
                color = MiraToken.textSecondary,
                maxLines = 1,
            )
        }
        MiraPillButton(text = playLabel, onClick = onPlay)
    }
}

@Composable
private fun Chips(chips: List<MiraChip>, selected: MiraCategory?, onChip: (MiraCategory?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
        horizontalArrangement = Arrangement.spacedBy(MiraScale.s2)
    ) {
        items(chips) { chip ->
            val active = chip.category == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (active) MiraToken.bgAccent else MiraToken.bgSurface)
                    .border(
                        1.dp,
                        if (active) MiraToken.bgAccent else MiraToken.borderStrong,
                        RoundedCornerShape(50)
                    )
                    .clickable { onChip(chip.category) }
                    .padding(horizontal = MiraScale.s4, vertical = MiraScale.s2)
            ) {
                MiraText(
                    text = chip.label,
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The collection band: one Dark Crimson surface, one title, one poster. */
@Composable
private fun CollectionBand(band: MiraHomeBand, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MiraScale.ScreenMargin)
            .clip(RoundedCornerShape(MiraRadius.Surface))
            .background(MiraToken.bgAccent)
            .clickable(onClick = onOpen)
            .padding(MiraScale.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MiraScale.s1)) {
            MiraText(text = band.title, style = MiraTypeTokens.Section, color = MiraToken.textPrimary, maxLines = 2)
            if (band.sub != null) {
                MiraText(
                    text = band.sub,
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textSecondary,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .width(64.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(MiraRadius.Poster))
                .background(MiraToken.bgSurface2)
        ) {
            AsyncImage(
                model = band.poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Trending is ranked: the number is the layout, not decoration. */
/** One ranked title: the poster, with its number drawn on the art.
 *
 * This was a vertical list of small posters with the number and the name beside them, which reads
 * as a settings list, not a ranking. A ranking is read across, so the numbers run along a row and
 * each one sits on its own poster. The number is white over a short scrim at the foot of the art,
 * so it stays legible on a bright poster without a box drawn around it.
 */
@Composable
private fun RankedCard(rank: Int, item: MiraHomeItem, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(128.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(MiraRadius.Poster))
            .background(MiraToken.bgSurface2)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = item.poster,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(72.dp)
                .background(
                    Brush.verticalGradient(
                        0f to MiraToken.bgCanvas.copy(alpha = 0f),
                        1f to MiraToken.bgCanvas.copy(alpha = 0.85f)
                    )
                )
        )
        MiraText(
            text = rank.toString(),
            style = MiraTypeTokens.Display,
            color = MiraToken.textPrimary,
            fontSize = 44.sp,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = MiraScale.s2, bottom = MiraScale.s1)
        )
    }
}

/** The Home page: hero, Continue Watching, Discover, the collection band, Trending, then rows. */
@Composable
fun MiraHomeScreen(
    state: MiraHomeState,
    actions: MiraHomeActions = MiraHomeActions(),
) {
    // The app draws under the status bar, and a heading that scrolls to that height sits on the
    // clock. The page keeps the status row to itself instead, so nothing on it is ever drawn
    // behind the time and the icons.
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas)
            .padding(top = statusTop)
    ) {
        when {
            state.error != null -> Message(
                title = state.error,
                body = null,
                actionLabel = state.retryLabel,
                onAction = actions.onRetry
            )

            state.loading -> Skeleton()

            state.hero == null && state.rails.isEmpty() && state.discovery.isEmpty() -> Message(
                title = state.emptyTitle ?: "",
                body = state.emptyBody,
                actionLabel = state.emptyActionLabel,
                onAction = actions.onEmptyAction
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = MiraScale.s6),
                verticalArrangement = Arrangement.spacedBy(MiraScale.s5)
            ) {
                state.hero?.let { hero ->
                    item {
                        Hero(
                            item = hero,
                            label = state.heroLabel,
                            playLabel = state.playLabel,
                            onPlay = { actions.onPlay(hero) },
                            onOpen = { actions.onOpen(hero) }
                        )
                    }
                }

                // The chip row is the page's filter, so it belongs to the page and not inside the
                // discovery block: a source whose first section is only the hero left discovery
                // empty, and the whole filter disappeared with it.
                if (state.chips.isNotEmpty()) {
                    item {
                        Chips(state.chips, state.selectedChip, actions.onChip)
                    }
                }

                if (state.continueWatching.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                            SectionHeading(
                                title = state.continueLabel,
                                seeAll = state.seeAllLabel,
                                onSeeAll = { actions.onSeeAll(state.continueLabel) }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
                                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                            ) {
                                items(state.continueWatching) { item ->
                                    LandscapeCard(item) { actions.onOpen(item) }
                                }
                            }
                        }
                    }
                }

                if (state.discovery.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                            SectionHeading(
                                title = state.discoverLabel,
                                seeAll = state.seeAllLabel,
                                onSeeAll = { actions.onSeeAll(state.discoverLabel) }
                            )
                        }
                    }
                    // The concept's discovery is a grid led by the chips, not a rail. Each row is
                    // its own list item: a source can hand Home a hundred titles, and composing
                    // every poster at once is what made the screen stall on a phone.
                    items(state.discovery.take(DISCOVERY_LIMIT).chunked(3)) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MiraScale.ScreenMargin),
                            horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                        ) {
                            row.forEach { item ->
                                Box(Modifier.weight(1f)) {
                                    MiraPosterCard(
                                        item,
                                        width = null,
                                        onClick = { actions.onOpen(item) }
                                    )
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                state.band?.let { band ->
                    item { CollectionBand(band) { actions.onSeeAll(band.title) } }
                }

                if (state.trending.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                            SectionHeading(
                                title = state.trendingLabel,
                                seeAll = state.seeAllLabel,
                                onSeeAll = { actions.onSeeAll(state.trendingLabel) }
                            )
                            // A ranking of one is not a row. Rather than leave a single card at
                            // one edge with the rest of the width empty, the one entry is drawn
                            // as a feature: the same numbered card, with its name beside it, so
                            // the width is used and the section does not read as a broken rail.
                            if (state.trending.size == 1) {
                                val only = state.trending.first()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = MiraScale.ScreenMargin)
                                        .clickable { actions.onOpen(only) },
                                    horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RankedCard(1, only) { actions.onOpen(only) }
                                    Column(modifier = Modifier.weight(1f)) {
                                        MiraText(
                                            text = only.title,
                                            style = MiraTypeTokens.Section,
                                            color = MiraToken.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        only.meta?.let { meta ->
                                            Spacer(Modifier.height(MiraScale.s1))
                                            MiraText(
                                                text = meta,
                                                style = MiraTypeTokens.Caption,
                                                color = MiraToken.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                                ) {
                                    itemsIndexed(state.trending) { index, item ->
                                        RankedCard(index + 1, item) { actions.onOpen(item) }
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(state.rails) { _, rail ->
                    Column(verticalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                        SectionHeading(
                            title = rail.title,
                            seeAll = rail.seeAll,
                            onSeeAll = { actions.onSeeAll(rail.title) }
                        )
                        when (rail.layout) {
                            // One or two titles split the row instead of leaving two thirds of it
                            // empty.
                            MiraShelfLayout.Feature -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MiraScale.ScreenMargin),
                                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                            ) {
                                rail.items.forEach { item ->
                                    Box(Modifier.weight(1f)) {
                                        MiraPosterCard(item, width = null, onClick = { actions.onOpen(item) })
                                    }
                                }
                                repeat(2 - rail.items.size) { Spacer(Modifier.weight(1f)) }
                            }

                            // A handful fills rows of three, so the shelf ends where its content
                            // ends instead of trailing off the side of the screen.
                            MiraShelfLayout.Grid -> Column(
                                modifier = Modifier.padding(horizontal = MiraScale.ScreenMargin),
                                verticalArrangement = Arrangement.spacedBy(MiraScale.s3)
                            ) {
                                rail.items.chunked(3).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                                        row.forEach { item ->
                                            Box(Modifier.weight(1f)) {
                                                MiraPosterCard(item, width = null, onClick = { actions.onOpen(item) })
                                            }
                                        }
                                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }

                            MiraShelfLayout.Rail -> LazyRow(
                                contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
                                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                            ) {
                                items(rail.items) { item ->
                                    MiraPosterCard(item, onClick = { actions.onOpen(item) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(title: String, body: String?, actionLabel: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MiraScale.ScreenMargin, end = MiraScale.ScreenMargin, top = MiraScale.s7),
        verticalArrangement = Arrangement.spacedBy(MiraScale.s3)
    ) {
        MiraText(text = title, style = MiraTypeTokens.Section)
        if (body != null) {
            MiraText(text = body, style = MiraTypeTokens.Body, color = MiraToken.textSecondary)
        }
        Box(modifier = Modifier.padding(top = MiraScale.s2)) {
            MiraPillButton(text = actionLabel, onClick = onAction)
        }
    }
}

/** Loading is the page's own shapes in surface2, never a spinner. */
@Composable
private fun Skeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MiraScale.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(MiraScale.s4)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 5f)
                .clip(RoundedCornerShape(MiraRadius.Surface))
                .background(MiraToken.bgSurface2)
        )
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(MiraRadius.Poster))
                        .background(MiraToken.bgSurface2)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(156.dp)
                                .clip(RoundedCornerShape(MiraRadius.Poster))
                                .background(MiraToken.bgSurface2)
                        )
                    }
                }
            }
        }
    }
}
