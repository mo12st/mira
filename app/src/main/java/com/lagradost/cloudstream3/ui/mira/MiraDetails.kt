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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mira.app.R

/** One episode row on the details page. */
data class MiraDetailsEpisode(
    val id: Int,
    val number: String,
    val title: String,
    val caption: String? = null,
    val progress: Float? = null,
    val watched: Boolean = false,
    val current: Boolean = false,
    val poster: String? = null,
)

/** One of the four secondary actions under the primary one. */
data class MiraDetailsAction(
    val label: String,
    val icon: Int,
    val onClick: () -> Unit,
)

/**
 * Everything the details page draws. Built by the fragment from the result view model; the
 * composable below never touches the network or the view model itself.
 */
data class MiraDetailsState(
    val title: String = "",
    val poster: String? = null,
    val backdrop: String? = null,
    val kind: String? = null,
    val meta: String? = null,
    val plot: String? = null,
    val primaryLabel: String = "",
    val secondary: List<MiraDetailsAction> = emptyList(),
    val seasons: List<String> = emptyList(),
    val selectedSeason: Int = -1,
    val episodes: List<MiraDetailsEpisode> = emptyList(),
    val episodesLabel: String? = null,
    val similar: List<MiraHomeItem> = emptyList(),
    val similarLabel: String = "More like this",
    val loading: Boolean = false,
    val error: String? = null,
    val retryLabel: String = "Try again",
)

class MiraDetailsHandlers(
    val onPlay: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onEpisode: (MiraDetailsEpisode) -> Unit = {},
    val onSeason: (Int) -> Unit = {},
    val onSimilar: (MiraHomeItem) -> Unit = {},
    val onRetry: () -> Unit = {},
)

@Composable
fun MiraDetailsScreen(
    state: MiraDetailsState,
    handlers: MiraDetailsHandlers = MiraDetailsHandlers(),
) {
    Box(modifier = Modifier.fillMaxSize().background(MiraToken.bgCanvas)) {
        when {
            state.loading -> DetailsSkeleton()

            state.error != null -> DetailsMessage(state.error, state.retryLabel, handlers.onRetry)

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = MiraScale.s6),
            ) {
                item { DetailsHeader(state, handlers.onBack) }

                item {
                    Column(
                        modifier = Modifier.padding(
                            start = MiraScale.ScreenMargin,
                            end = MiraScale.ScreenMargin
                        ),
                        verticalArrangement = Arrangement.spacedBy(MiraScale.s4)
                    ) {
                        MiraPillButton(text = state.primaryLabel, onClick = handlers.onPlay)
                        if (state.secondary.isNotEmpty()) {
                            SecondaryActions(state.secondary)
                        }
                        state.plot?.takeIf { it.isNotBlank() }?.let { plot ->
                            MiraText(
                                text = plot,
                                style = MiraTypeTokens.Body,
                                color = MiraToken.textSecondary,
                            )
                        }
                    }
                }

                if (state.seasons.size > 1) {
                    item {
                        Spacer(Modifier.height(MiraScale.s6))
                        SeasonTabs(
                            seasons = state.seasons,
                            selected = state.selectedSeason,
                            onSeason = handlers.onSeason
                        )
                    }
                }

                if (state.episodes.isNotEmpty()) {
                    item { Spacer(Modifier.height(MiraScale.s4)) }
                    state.episodesLabel?.let { label ->
                        item {
                            MiraText(
                                text = label,
                                style = MiraTypeTokens.Section,
                                modifier = Modifier.padding(
                                    start = MiraScale.ScreenMargin,
                                    end = MiraScale.ScreenMargin,
                                    bottom = MiraScale.s2
                                )
                            )
                        }
                    }
                    items(state.episodes, key = { it.id }) { episode ->
                        EpisodeRow(episode) { handlers.onEpisode(episode) }
                    }
                }

                if (state.similar.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(MiraScale.s6))
                        MiraText(
                            text = state.similarLabel,
                            style = MiraTypeTokens.Section,
                            modifier = Modifier.padding(
                                start = MiraScale.ScreenMargin,
                                end = MiraScale.ScreenMargin,
                                bottom = MiraScale.s3
                            )
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
                            horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
                        ) {
                            items(state.similar) { item ->
                                MiraPosterCard(item, onClick = { handlers.onSimilar(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Backdrop with the title over it, then the poster hanging just under the backdrop's edge. */
@Composable
private fun DetailsHeader(state: MiraDetailsState, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            AsyncImage(
                model = state.backdrop ?: state.poster,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.3f to MiraToken.bgCanvas.copy(alpha = 0f),
                            1f to MiraToken.bgCanvas
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(MiraScale.s3)
                    .size(36.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MiraToken.bgCanvas.copy(alpha = 0.6f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_baseline_arrow_back_24),
                    contentDescription = null,
                    tint = MiraToken.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(
                        start = MiraScale.ScreenMargin,
                        end = MiraScale.ScreenMargin,
                        bottom = MiraScale.s5
                    ),
                verticalArrangement = Arrangement.spacedBy(MiraScale.s2)
            ) {
                state.kind?.let { kind ->
                    MiraText(
                        text = kind,
                        style = MiraTypeTokens.Label,
                        color = MiraToken.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MiraText(
                    text = state.title,
                    style = MiraTypeTokens.Heading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // The poster hangs over the backdrop's bottom edge; the offset does not move the row,
        // so the page keeps its rhythm.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = MiraScale.ScreenMargin,
                    end = MiraScale.ScreenMargin,
                    top = MiraScale.s3
                ),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .offset(y = (-40).dp)
                    .width(96.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(MiraRadius.Poster))
                    .background(MiraToken.bgSurface2)
                    .border(
                        width = 1.dp,
                        color = MiraToken.borderSubtle,
                        shape = RoundedCornerShape(MiraRadius.Poster)
                    )
            ) {
                AsyncImage(
                    model = state.poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            state.meta?.let { meta ->
                MiraText(
                    text = meta,
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(start = MiraScale.s3, top = MiraScale.s1)
                        .weight(1f)
                )
            }
        }
    }
}

/** Download, My list, Trailer, Share: icon over a label, four to the row. */
@Composable
private fun SecondaryActions(actions: List<MiraDetailsAction>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        actions.forEach { action ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(MiraRadius.Surface))
                    .clickable(onClick = action.onClick)
                    .padding(horizontal = MiraScale.s2, vertical = MiraScale.s2),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MiraScale.s1)
            ) {
                Icon(
                    painter = painterResource(action.icon),
                    contentDescription = null,
                    tint = MiraToken.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                MiraText(
                    text = action.label,
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Season tabs: the concept's tab shape, text with a 2px Signal underline, never a pill. */
@Composable
private fun SeasonTabs(seasons: List<String>, selected: Int, onSeason: (Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
        horizontalArrangement = Arrangement.spacedBy(MiraScale.s5)
    ) {
        items(seasons.size) { index ->
            val active = index == selected
            Column(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .clickable { onSeason(index) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MiraText(
                    text = seasons[index],
                    style = MiraTypeTokens.Tab,
                    color = if (active) MiraToken.textPrimary else MiraToken.textSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(MiraScale.s2))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (active) MiraToken.signal else Color.Transparent)
                )
            }
        }
    }
}

/** One episode: its number, its name, what state it is in, and its progress when it has some. */
@Composable
private fun EpisodeRow(episode: MiraDetailsEpisode, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MiraScale.ScreenMargin, vertical = MiraScale.s3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiraText(
                text = episode.number,
                style = MiraTypeTokens.Label,
                color = MiraToken.textTertiary,
                modifier = Modifier.width(32.dp),
                maxLines = 1,
            )
            Column(modifier = Modifier.weight(1f)) {
                MiraText(
                    text = episode.title,
                    style = MiraTypeTokens.List,
                    color = MiraToken.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                episode.caption?.let { caption ->
                    Spacer(Modifier.height(2.dp))
                    MiraText(
                        text = caption,
                        style = MiraTypeTokens.Caption,
                        color = MiraToken.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        episode.progress?.takeIf { it > 0f }?.let { progress ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(MiraToken.borderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(MiraToken.signal)
                )
            }
        }
    }
}

@Composable
private fun DetailsSkeleton() {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MiraToken.bgSurface)
        )
        Column(
            modifier = Modifier.padding(MiraScale.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s3)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(MiraRadius.Poster))
                        .background(MiraToken.bgSurface)
                )
            }
        }
    }
}

@Composable
private fun DetailsMessage(message: String, retryLabel: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(MiraScale.ScreenMargin),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MiraText(
            text = message,
            style = MiraTypeTokens.Body,
            color = MiraToken.textSecondary,
        )
        Spacer(Modifier.height(MiraScale.s5))
        MiraPillButton(text = retryLabel, onClick = onRetry)
    }
}
