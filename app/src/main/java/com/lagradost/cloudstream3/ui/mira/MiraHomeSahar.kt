/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mivo.app.R
import com.lagradost.cloudstream3.utils.DataStoreHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Home screen, built to the person's own Compose app: his structure, his spacing, his card
 * shapes and his type sizes, with MIVO's colours and MIVO's data behind them.
 *
 * His screen is one column over a dark ground. The whole top of it is a single hero that carries
 * the brand, the category tabs and the title's own block, so the page has no separate top bar and
 * no second navigation row above the shelves. Everything below the hero is a shelf of landscape
 * cards with the name printed on the art, and the one ranked shelf puts its numeral outside the
 * poster rather than inside it.
 */

/** His hero height. It is the screen's own number, not a share of the viewport. */
private val HeroHeight = 560.dp

/** The gradient that lets the title block sit on the art. */
private val HeroFade = 300.dp

/** The top scrim: dark at the top edge, gone by 240dp. */
private val TopScrim = 300.dp

/** The room a rank numeral takes before its poster. */
private val RankColumn = 76.dp

/**
 * The home's own tabs, from his screen: a fixed five that are always all drawn, whatever the
 * source sent. They change which rows the page builds, they are not a list of the categories that
 * happen to be in the payload.
 */
private enum class SaharTab(val label: String) {
    Home("الرئيسية"),
    Series("مسلسلات"),
    Films("أفلام"),
    New("جديد ورائج"),
    Mine("قائمتي"),
}

/** Which rows a tab keeps. Nothing here depends on what a source returned. */
private fun SaharTab.keepsRow(rail: String?): Boolean = when (this) {
    SaharTab.Home -> true
    // A category tab keeps the category's rows and the ranked row, so the page still opens with
    // something to look at rather than a single shelf.
    SaharTab.Series, SaharTab.Films -> true
    // New and Popular is the ranked row and the discovery rows, nothing else.
    SaharTab.New -> rail == "trending" || rail == "discovery"
    // My List is what he saved; until the library is published into this screen it has no rows.
    SaharTab.Mine -> false
}

/** Whether one title belongs to the tab that is showing. */
private fun SaharTab.keepsItem(item: MiraHomeItem): Boolean = when (this) {
    SaharTab.Home, SaharTab.New -> true
    SaharTab.Series -> item.category == MiraCategory.Series || item.category == MiraCategory.Anime
    SaharTab.Films -> item.category == MiraCategory.Movie
    SaharTab.Mine -> false
}

@Composable
fun SaharHome(state: MiraHomeState, actions: MiraHomeActions) {
    var tab by remember { mutableStateOf(SaharTab.Home) }
    // My List is what he actually saved. The library is read here rather than published through the
    // fragment, so the tab shows the same bookmarks the library screen shows.
    var saved by remember { mutableStateOf<List<MiraHomeItem>>(emptyList()) }
    LaunchedEffect(tab) {
        if (tab == SaharTab.Mine) {
            saved = withContext(Dispatchers.IO) {
                runCatching {
                    DataStoreHelper.getAllBookmarkedData()
                        .sortedByDescending { it.latestUpdatedTime }
                        .mapNotNull { entry ->
                            val id = entry.id ?: return@mapNotNull null
                            val name = entry.name?.takeIf { it.isNotBlank() }
                                ?: return@mapNotNull null
                            MiraHomeItem(
                                id = "saved-" + id,
                                title = name,
                                poster = entry.posterUrl,
                            )
                        }
                }.getOrDefault(emptyList())
            }
        }
    }
    val keep: (MiraHomeItem) -> Boolean = { tab.keepsItem(it) }
    // Newest first, everywhere: the source lists what it likes, and a page whose top row is older
    // than its bottom row reads as stale. A title with no year in its name sorts last, never first.
    val newestFirst = compareByDescending<MiraHomeItem> { it.year ?: Int.MIN_VALUE }
    val continueRows = if (tab.keepsRow("continue")) state.continueWatching.filter(keep).sortedWith(newestFirst) else emptyList()
    val trendingRows = if (tab.keepsRow("trending")) state.trending.filter(keep).sortedWith(newestFirst) else emptyList()
    val railRows = if (tab.keepsRow("rails")) {
        state.rails.map { it.copy(items = it.items.filter(keep).sortedWith(newestFirst)) }
            .filter { it.items.isNotEmpty() }
    } else emptyList()
    val discoveryRows = if (tab.keepsRow("discovery")) state.discovery.filter(keep).sortedWith(newestFirst) else emptyList()
    // New and Popular is the most recent titles the page holds, not a fixed shelf: everything the
    // source sent, newest first.
    val newestRows = if (tab == SaharTab.New) {
        (state.trending + state.continueWatching + state.rails.flatMap { it.items } + state.discovery)
            .filter(keep)
            .distinctBy { it.id }
            .sortedWith(newestFirst)
            .take(20)
    } else emptyList()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        state.hero?.let { hero ->
            item {
                SaharHero(
                    hero = hero,
                    label = state.heroLabel,
                    tab = tab,
                    onTab = { tab = it },
                    playLabel = state.playLabel,
                    moreLabel = state.moreLabel,
                    onPlay = { actions.onPlay(hero) },
                    onOpen = { actions.onOpen(hero) },
                )
            }
        }

        // A page with nothing behind the hero says so where the shelves would be, rather than
        // ending in a black field with no word about why.
        // A tab that keeps nothing shows an empty rows area, not a message: the message belongs to
        // the source having no rows at all, which is a different fact.
        val sourceEmpty = state.continueWatching.isEmpty() && state.trending.isEmpty() &&
            state.rails.isEmpty() && state.discovery.isEmpty()
        if (sourceEmpty) {
            item {
                Text(
                    text = state.emptyTitle ?: "",
                    color = MiraToken.textSecondary,
                    fontSize = 15.sp,
                    fontFamily = MiraFonts.TextArabic,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                )
            }
        }

        if (tab == SaharTab.Mine) {
            item {
                SaharPosterRow(title = "قائمتي", items = saved, actions = actions)
            }
        }

        if (tab == SaharTab.New) {
            item {
                SaharRow(title = "جديد ورائج", items = newestRows, actions = actions)
            }
        }

        if (tab != SaharTab.New && continueRows.isNotEmpty()) {
            item {
                SaharRow(
                    title = state.continueLabel,
                    items = continueRows,
                    actions = actions,
                )
            }
        }

        if (trendingRows.isNotEmpty()) {
            item {
                // A ranking needs three titles to be a ranking. With one or two the numeral is
                // bigger than the card beside it and the row reads as broken, so those rows draw as
                // the ordinary wide-card row.
                if (trendingRows.size >= 3) {
                    SaharRankedRow(
                        title = state.trendingLabel,
                        items = trendingRows,
                        actions = actions,
                    )
                } else {
                    SaharRow(
                        title = state.trendingLabel,
                        items = trendingRows,
                        actions = actions,
                    )
                }
            }
        }

        railRows.forEach { rail ->
            item(key = "rail-" + rail.title) {
                SaharRow(title = rail.title, items = rail.items, actions = actions)
            }
        }

        if (discoveryRows.isNotEmpty()) {
            item {
                SaharRow(
                    title = state.discoverLabel,
                    items = discoveryRows,
                    actions = actions,
                )
            }
        }

        // The page's own last line. It is a fact about the app, not a claim about the titles.
        item {
            Text(
                text = "MIVO نسخة معدّلة من CloudStream، برخصة GPL v3",
                color = Color(0xFF8E8E9E),
                fontSize = 12.sp,
                fontFamily = MiraFonts.TextArabic,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            )
        }
    }
}

/**
 * The hero: the title's art to the full width at his 560dp, the brand and the category tabs at the
 * top inside it, and the title's block at the foot over the gradient.
 */
@Composable
private fun SaharHero(
    hero: MiraHomeItem,
    label: String?,
    tab: SaharTab,
    onTab: (SaharTab) -> Unit,
    playLabel: String,
    moreLabel: String,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
) {
    val art = hero.backdrop ?: hero.poster
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroHeight)
    ) {
        if (!art.isNullOrBlank()) {
            if (!hero.backdrop.isNullOrBlank()) {
                // A wide backdrop is made for this shape: fill it, no treatment.
                AsyncImage(
                    model = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // A 2:3 poster blown up to the hero is soft, crops through faces and drags its own
                // lettering into the buttons. Decoded small and scaled up it reads as an
                // atmospheric field instead, and the poster's own title dissolves into it.
                AsyncImage(
                    model = coil3.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                        .data(art)
                        .size(48)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // The art stays readable as a field with some life in it: dark enough that white
                // type holds, light enough that the image is still an image rather than a black
                // block. 45 percent is the balance the ten-point sample settled on.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x73000000))
                )
            }
        }
        // His design puts the brand and the tabs on his own dark gradient; ours sit on real
        // artwork, which is often a bright photograph, so the top of the hero needs its own scrim
        // or the clock, the wordmark and the tabs disappear into the picture. It runs from the
        // very top edge, under the status bar, so the status icons sit on it too.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TopScrim)
                .align(Alignment.TopCenter)
                .background(
                    // Four stops, not a two-stop fade: the wordmark and the tab row sit on at
                    // least 70 percent black whatever the artwork is underneath, and the band has
                    // dissolved by the hero's midpoint.
                    Brush.verticalGradient(
                        0f to Color(0xF20E0E12),
                        0.35f to Color(0xCC0E0E12),
                        0.65f to Color(0x550E0E12),
                        1f to Color(0x000E0E12)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(HeroFade)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color(0xB30E0E12),
                        1f to Color(0xFF0E0E12)
                    )
                )
        )
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // The brand sits in the hero's own top corner, at his 16dp and 12dp, and the mark is
            // the O on its tile from the brand set rather than a wordmark we do not have.
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MIVO",
                    color = MiraToken.signal,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                    fontFamily = MiraFonts.DisplayArabic,
                )
            }
            SaharTabs(tab = tab, onTab = onTab)
            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (label != null) {
                    Text(
                        text = label,
                        color = Color(0xFFC9C9D6),
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                        fontFamily = MiraFonts.TextArabic,
                    )
                }
                // The title takes the identity's display face, not the Arabic face by default: a
                // Latin title drawn in the Arabic family came out in a light Latin weight. MiraText
                // picks the face by script and keeps the ExtraBold weight either way.
                MiraText(
                    text = hero.title,
                    style = MiraTypeTokens.Display.copy(
                        fontSize = 42.sp,
                        lineHeight = 44.sp,
                        letterSpacing = 0.sp
                    ),
                    color = Color.White,
                    // Two lines: even a clean title can be long, and a third line pushes the meta
                    // and the buttons off the hero.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                SaharMeta(hero)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SaharPlay(playLabel, onPlay)
                    SaharMore(moreLabel, onOpen)
                }
            }
        }
        // The art is the control that opens the title, except where a button already does.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HeroHeight - 160.dp)
                .align(Alignment.TopCenter)
                .clickable(onClick = onOpen)
        )
    }
}

/** His category tabs: five of them, always, text only, 15sp, selected white SemiBold. */
@Composable
private fun SaharTabs(tab: SaharTab, onTab: (SaharTab) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(SaharTab.entries.toList()) { entry ->
            val active = entry == tab
            Text(
                text = entry.label,
                color = if (active) Color.White else MiraToken.textSecondary,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 15.sp,
                fontFamily = MiraFonts.TextArabic,
                maxLines = 1,
                modifier = Modifier
                    .clickable { onTab(entry) }
                    .padding(vertical = 10.dp),
            )
        }
    }
}

/** His meta row: what the title is, then the year, both at 14sp. Nothing is invented. */
@Composable
private fun SaharMeta(item: MiraHomeItem) {
    val kind = item.kind
    val meta = item.meta
    if (kind == null && meta == null) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (kind != null) {
            Text(
                text = kind,
                color = Color(0xFFD6D6E0),
                fontSize = 14.sp,
                fontFamily = MiraFonts.TextArabic,
            )
        }
        if (meta != null) {
            Text(
                text = meta,
                color = Color(0xFFD6D6E0),
                fontSize = 14.sp,
                fontFamily = MiraFonts.TextArabic,
            )
        }
    }
}

/** Play: his white filled 46dp button with a 6dp corner. */
@Composable
private fun SaharPlay(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(46.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = MiraToken.bgCanvas,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = MiraFonts.TextArabic,
        )
    }
}

/** More info: his translucent grey-white button, same height and corner. */
@Composable
private fun SaharMore(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(46.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x8C6D6D80))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = MiraFonts.TextArabic,
        )
    }
}

/** His shelf: an 18sp heading, then his 200x113 cards, 8dp apart, 16dp from the edges. */
@Composable
private fun SaharRow(title: String, items: List<MiraHomeItem>, actions: MiraHomeActions) {
    // A heading with nothing under it is a broken screen, not a loading state: a shelf with no
    // titles draws nothing at all.
    if (items.isEmpty()) return
    Column(Modifier.padding(top = 4.dp, bottom = 10.dp)) {
        Text(
            text = title,
            color = Color(0xFFF1F1F7),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = MiraFonts.TextArabic,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items, key = { it.id }) { item ->
                SaharWideCard(item) { actions.onOpen(item) }
            }
        }
    }
}

/** A shelf of the app's own 112x158 poster tiles, with the name under the art on two lines. */
@Composable
private fun SaharPosterRow(title: String, items: List<MiraHomeItem>, actions: MiraHomeActions) {
    if (items.isEmpty()) return
    Column(Modifier.padding(top = 4.dp, bottom = 10.dp)) {
        Text(
            text = title,
            color = Color(0xFFF1F1F7),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = MiraFonts.TextArabic,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items, key = { it.id }) { item ->
                Column(
                    modifier = Modifier
                        .width(112.dp)
                        .clickable { actions.onOpen(item) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 112.dp, height = 158.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MiraToken.bgSurface2)
                    ) {
                        if (!item.poster.isNullOrBlank()) {
                            AsyncImage(
                                model = item.poster,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = Color(0xFFF1F1F7),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontFamily = MiraFonts.TextArabic,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The ranked shelf: the numeral outside the poster, bottom-aligned to it, as his row draws it. */
@Composable
private fun SaharRankedRow(title: String, items: List<MiraHomeItem>, actions: MiraHomeActions) {
    if (items.isEmpty()) return
    Column(Modifier.padding(top = 4.dp, bottom = 10.dp)) {
        Text(
            text = title,
            color = Color(0xFFF1F1F7),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = MiraFonts.TextArabic,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                SaharTopCard(index + 1, item) { actions.onOpen(item) }
            }
        }
    }
}

/** His landscape card: 200x113, the name on the art over two lines, then what the title is. */
@Composable
private fun SaharWideCard(item: MiraHomeItem, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 200.dp, height = 113.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MiraToken.bgSurface2)
            .clickable(onClick = onClick)
    ) {
        if (!item.poster.isNullOrBlank()) {
            AsyncImage(
                model = item.poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // The name is white on the art, and the art often carries the title's own logo at the
        // bottom, so the card carries its own scrim: transparent over the top half, near-black at
        // the bottom edge.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.65f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color(0xE6000000)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = MiraFonts.TextArabic,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val line = listOfNotNull(item.kind, item.meta).joinToString(" · ")
            if (line.isNotEmpty()) {
                Text(
                    text = line,
                    color = Color(0xFFE6E6F0),
                    fontSize = 11.sp,
                    fontFamily = MiraFonts.TextArabic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** His ranked card: a 120sp outlined numeral outside a 112x158 poster that carries its name. */
@Composable
private fun SaharTopCard(rank: Int, item: MiraHomeItem, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.Bottom) {
        // The numeral gets its own width: sharing the row with the poster let the row squeeze it
        // and cut the glyph at the shelf edge.
        Box(
            modifier = Modifier.width(RankColumn),
            contentAlignment = Alignment.BottomEnd,
        ) {
            Text(
                text = rank.toString(),
                style = TextStyle(
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF8A8A9C),
                    letterSpacing = (-8).sp,
                    drawStyle = Stroke(width = 6f),
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(end = 2.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(width = 112.dp, height = 158.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MiraToken.bgSurface2)
                .clickable(onClick = onClick)
        ) {
            if (!item.poster.isNullOrBlank()) {
                AsyncImage(
                    model = item.poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // The scrim the art needs, under the name and over the poster's own lettering.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.65f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color(0xE6000000)
                        )
                    )
            )
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = MiraFonts.TextArabic,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            )
        }
    }
}
