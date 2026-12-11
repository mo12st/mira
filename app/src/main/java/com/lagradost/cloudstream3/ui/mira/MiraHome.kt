/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mivo.app.R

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
    /** What the title is, in one word: فيلم or مسلسل. Drawn on the hero's meta line with the year. */
    val kind: String? = null,
    /**
     * The release year, when the title string carried one. The source has no release date field, so
     * this is what "newest first" can honestly sort on; a title without it sorts last.
     */
    val year: Int? = null,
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
    val moreLabel: String = "More info",
    val screenTitle: String = "Home",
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
/** The hero: the art at full width with the words and two controls over it.
 *
 * It used to be a poster beside a column of text, which is a list row, not a hero: the eye landed
 * on the poster and the words sat in the far half. Now the art fills the width, a vertical scrim
 * carries the bottom, and the title, the meta and the two controls all sit on the start edge,
 * which is the right in Arabic. The controls are the two that exist: play, and more information,
 * which opens the page. Nothing is drawn that has nothing behind it.
 */
@Composable
private fun Hero(
    item: MiraHomeItem,
    label: String?,
    height: Dp,
    playLabel: String,
    moreLabel: String,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
) {
    val art = item.backdrop ?: item.poster
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clickable(onClick = onOpen)
    ) {
        if (!art.isNullOrBlank()) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // A poster carries its own lettering, and the provider does not always send a wide image:
        // the hero then falls back to that poster, whose logo lands exactly where our title sits.
        // The scrim has to be opaque enough at the foot that nothing of the art's own text is
        // readable behind our words, on every title, not only the ones with a clean backdrop.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.30f to MiraToken.bgCanvas.copy(alpha = 0.18f),
                        0.55f to MiraToken.bgCanvas.copy(alpha = 0.66f),
                        0.72f to MiraToken.bgCanvas.copy(alpha = 0.92f),
                        0.85f to MiraToken.bgCanvas,
                        1f to MiraToken.bgCanvas
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = MiraScale.ScreenMargin)
                .padding(bottom = MiraScale.s5),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(MiraScale.s2)
        ) {
            if (label != null) {
                MiraText(
                    text = label,
                    style = MiraTypeTokens.Label,
                    color = MiraToken.textSecondary,
                    maxLines = 1,
                    textAlign = TextAlign.Start,
                )
            }
            MiraText(
                // The same break the details hero sets, so a title splits in the same place on
                // both screens and never leaves one word alone under a long first line.
                text = balancedTwoLines(item.title),
                // A short screen gives the hero less height, and the title is what has to give
                // way with it: at 36sp the block pushed the two controls out of the box entirely
                // and the hero came back with no way to play the title.
                style = if (height < 240.dp) {
                    MiraTypeTokens.Heading.copy(fontSize = 26.sp, lineHeight = 30.sp)
                } else {
                    MiraTypeTokens.Heading
                },
                color = MiraToken.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
            )
            // The kind and the year belong to the name, on one line, directly under it and at the
            // same start edge. Alone and dim, the year read as detached from the title.
            val kind = item.kind
            val year = item.meta
            if (kind != null || year != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MiraScale.s2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (kind != null) {
                        MiraText(
                            text = kind,
                            style = MiraTypeTokens.List,
                            color = MiraToken.textPrimary,
                            maxLines = 1,
                            textAlign = TextAlign.Start,
                        )
                    }
                    if (kind != null && year != null) {
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MiraToken.textSecondary)
                        )
                    }
                    if (year != null) {
                        MiraText(
                            text = year,
                            style = MiraTypeTokens.List,
                            color = MiraToken.textPrimary,
                            maxLines = 1,
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiraPillButton(text = playLabel, onClick = onPlay)
                MiraPillButton(text = moreLabel, onClick = onOpen, filled = false)
            }
        }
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
private fun RankedCard(
    rank: Int,
    item: MiraHomeItem,
    width: Dp = 128.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(width)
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
                // The number has to sit inside the art. At the card's bottom edge the card's own
                // clip cut through the glyphs, which read as a sliced number rather than a rank.
                .align(Alignment.BottomStart)
                .padding(start = MiraScale.s2, bottom = MiraScale.s3)
        )
    }
}

/** The Home page: hero, Continue Watching, Discover, the collection band, Trending, then rows. */
@Composable
fun MiraHomeScreen(
    state: MiraHomeState,
    actions: MiraHomeActions = MiraHomeActions(),
) {
    // The page is drawn to the person's own Compose home: his hero, his tabs, his two card shapes.
    // The layout that grew here from the identity document is kept below, unused, until the new
    // screen has been seen.
    SaharHome(state, actions)
}

@Composable
private fun MiraHomeScreenOld(
    state: MiraHomeState,
    actions: MiraHomeActions = MiraHomeActions(),
) {
    // The app draws under the status bar, and a heading that scrolls to that height sits on the
    // clock. The page keeps the status row to itself instead, so nothing on it is ever drawn
    // behind the time and the icons.
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The first shelf has to show a whole poster with both of its label lines above the tab bar,
    // on the shortest screen the app supports. The hero is what gives up the height: on a 320x640
    // screen a square hero left the posters cut before their bottom edge, so the row read as two
    // unnamed images.
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val heroH = (screenH - 470.dp).coerceIn(190.dp, 360.dp)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas)
            .padding(top = statusTop)
    ) {
        // The top bar carries the mark and the name of the screen. It carries no cast, download or
        // notification control, because none of those three has anything behind it yet, and a dead
        // icon is worse than a missing one.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = MiraScale.ScreenMargin,
                    end = MiraScale.ScreenMargin,
                    top = MiraScale.s3,
                    bottom = MiraScale.s3
                ),
            verticalAlignment = Alignment.CenterVertically,
            // The mark and the screen name are two things, not one cluster: at 8dp they read as a
            // single cramped glyph group under the status row.
            horizontalArrangement = Arrangement.spacedBy(MiraScale.s4)
        ) {
            // The brand mark is the O cut out of the gradient tile, from the brand set, not the
            // ticket that was discarded on Dec 9. The tile carries its own gradient, so it is drawn
            // as the asset rather than rebuilt from paths.
            Image(
                painter = painterResource(R.drawable.ic_mivo_icon),
                contentDescription = null,
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            MiraText(
                text = state.screenTitle,
                style = MiraTypeTokens.Section,
                color = MiraToken.textPrimary,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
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
                                height = heroH,
                                playLabel = state.playLabel,
                                moreLabel = state.moreLabel,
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

                    // A chip that filters to a category the page has no sections for left the page
                    // as a hero, a chip row and then nothing: a black field with no word about why.
                    // If the filter is on and every row is empty, say so on the page itself.
                    val filteredEmpty = state.selectedChip != null &&
                        state.trending.isEmpty() &&
                        state.rails.isEmpty() &&
                        state.discovery.isEmpty() &&
                        state.continueWatching.isEmpty() &&
                        state.band == null
                    if (filteredEmpty) {
                        item {
                            Message(
                                title = state.emptyTitle ?: "",
                                body = state.emptyBody,
                                actionLabel = state.emptyActionLabel,
                                onAction = actions.onEmptyAction
                            )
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
                                // A ranking of one is a short row, not a different kind of card: it
                                // is the same poster every rail uses, at the same width, with the
                                // name under it in the same place. A bigger, differently shaped
                                // card for the same content is what made the label look detached.
                                if (state.trending.size == 1) {
                                    val only = state.trending.first()
                                    Column(
                                        modifier = Modifier
                                            .padding(horizontal = MiraScale.ScreenMargin)
                                            .clickable { actions.onOpen(only) },
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        RankedCard(1, only) { actions.onOpen(only) }
                                        Spacer(Modifier.height(MiraScale.s2))
                                        MiraText(
                                            text = only.title,
                                            style = MiraTypeTokens.List,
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
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                                    ) {
                                        itemsIndexed(state.trending) { index, item ->
                                            // Every card in the ranking carries its name under the
                                            // poster, the same two lines the grid uses. A rank
                                            // number on its own leaves the row unreadable, and the
                                            // row looked different only because it had more than
                                            // one card.
                                            Column(
                                                modifier = Modifier
                                                    .width(128.dp)
                                                    .clickable { actions.onOpen(item) }
                                            ) {
                                                RankedCard(index + 1, item) { actions.onOpen(item) }
                                                Spacer(Modifier.height(MiraScale.s2))
                                                MiraText(
                                                    text = item.title,
                                                    style = MiraTypeTokens.List,
                                                    color = MiraToken.textPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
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
            // The rail passes under the tab bar. Without this the bar cuts each card with a
            // straight edge, which reads as a broken card rather than as a row that continues,
            // so the last stretch of the page goes dark into the bar instead.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(MiraScale.s6)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MiraToken.bgCanvas)
                        )
                    )
            )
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
