package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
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

/** One person in the cast row: a face, a name, and what they did. */
data class MiraCastMember(
    val name: String,
    val role: String? = null,
    val image: String? = null,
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
    val cast: List<MiraCastMember> = emptyList(),
    val castLabel: String = "Cast",
    val showMoreLabel: String = "Show more",
    val showLessLabel: String = "Show less",
    /** Read on the poster card when there is no poster to draw, so the card never reads as loading. */
    val noPosterLabel: String = "",
    /** Read where the synopsis goes when the page sent none: the block says so instead of vanishing. */
    val noSynopsisLabel: String = "",
    /** The certificate the page itself sent, drawn as the reference's outlined chip. */
    val rating: String? = null,
    /** The genres the page itself sent, and the word in front of them. */
    val genres: List<String> = emptyList(),
    val genreLabel: String = "",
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
                contentPadding = PaddingValues(bottom = MiraScale.s7),
            ) {
                // The order is the reference page's: art with the title on it, then the facts and
                // the primary control, then the plot, then the two actions, and only then the
                // blocks this app needs that the reference does not have (seasons, episodes, cast).
                item { DetailsHeroRef(state, handlers.onBack) }
                item { DetailsBodyRef(state, handlers) }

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

                if (state.cast.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(MiraScale.s6))
                        CastRow(state.cast, state.castLabel)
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

/**
 * The artwork and the way back, nothing else. The title does not sit on the art: over a bright
 * backdrop it fought the poster, so the art ends and the words begin on the page itself.
 */
/**
 * A short label sits at the block's reading edge, whichever way its own script runs: the words
 * keep their script's direction, the line itself starts where the block starts.
 */
private fun TextStyle.atReadingEdge(text: String): TextStyle =
    copy(
        textDirection = if (text.hasArabicScript()) TextDirection.Rtl else TextDirection.Ltr,
        textAlign = TextAlign.Left
    )

/**
 * A paragraph reads in its own script's direction and from its own edge, whatever the screen's
 * direction is. Latin copy set as an RTL paragraph breaks its lines from the wrong side.
 */
private fun TextStyle.forScriptDirection(text: String): TextStyle =
    if (text.hasArabicScript()) {
        copy(textDirection = TextDirection.Rtl, textAlign = TextAlign.Right)
    } else {
        copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Left)
    }

/**
 * The hero and the title block as one piece, the way the concept page has it: backdrop at the
 * top, the poster overlapping its lower edge, and the words beside the poster starting at the
 * poster's own top edge. The poster is the anchor, so the block cannot float away from the art.
 */
@Composable
private fun DetailsHero(state: MiraDetailsState, onBack: () -> Unit) {
    val posterWidth = 100.dp
    val posterHeight = posterWidth * 1.5f
    val posterOverlap = 48.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val artHeight = maxWidth * 9f / 16f
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artHeight)
            ) {
                AsyncImage(
                    model = state.backdrop ?: state.poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // A fade into the page at the bottom, so the art ends instead of stopping at a
                // hard edge and the poster's overhang has something to sit on.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.40f to MiraToken.bgCanvas.copy(alpha = 0f),
                                1f to MiraToken.bgCanvas
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(MiraScale.s4)
                        .size(38.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MiraToken.bgCanvas.copy(alpha = 0.55f))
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
            }
            // The part of the poster that hangs below the art, so the block below starts clear.
            Spacer(Modifier.height(posterHeight - posterOverlap))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = artHeight - posterOverlap)
                .padding(horizontal = MiraScale.ScreenMargin),
            verticalAlignment = Alignment.Top
        ) {
            // First child, so in Arabic it lands on the right, mirroring the concept's poster.
            // Two states, both the page's own colours: no poster URL, and a poster that never
            // loaded. An empty surface reads as "still loading", which is a lie on a page that
            // has finished; the label says what it is instead.
            var posterFailed by remember(state.poster) { mutableStateOf(false) }
            val posterMissing = state.poster.isNullOrBlank() || posterFailed
            Box(
                modifier = Modifier
                    .width(posterWidth)
                    .height(posterHeight)
                    .clip(RoundedCornerShape(MiraRadius.Poster))
                    .background(MiraToken.bgSurface2)
                    .border(1.dp, MiraToken.borderSubtle, RoundedCornerShape(MiraRadius.Poster)),
                contentAlignment = Alignment.Center,
            ) {
                if (!state.poster.isNullOrBlank()) {
                    AsyncImage(
                        model = state.poster,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onState = { posterFailed = it is AsyncImagePainter.State.Error },
                    )
                }
                if (posterMissing) {
                    MiraText(
                        text = state.noPosterLabel,
                        style = MiraTypeTokens.Caption,
                        color = MiraToken.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = MiraScale.s2),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = MiraScale.s4),
                verticalArrangement = Arrangement.spacedBy(MiraScale.s1)
            ) {
                MiraText(
                    text = state.title,
                    // A title beside a poster, not a headline over it: two lines at most.
                    style = MiraTypeTokens.List.copy(
                        fontSize = 19.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold,
                    ).forScriptDirection(state.title),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Kind and year are one line, not two: they are the same kind of fact.
                val metaLine = listOfNotNull(
                    state.kind?.takeIf { it.isNotBlank() },
                    state.meta?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (metaLine.isNotBlank()) {
                    MiraText(
                        text = metaLine,
                        style = MiraTypeTokens.Caption.forScriptDirection(metaLine),
                        color = MiraToken.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * The page's controls: the primary action on its own full-width line so it reads as the page's
 * main control, then the secondary actions on a line of their own, one even column each. A pill
 * and one circle on the same line never balance.
 */
@Composable
private fun DetailsActions(state: MiraDetailsState, handlers: MiraDetailsHandlers) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MiraScale.ScreenMargin)
            .padding(top = MiraScale.s4, bottom = MiraScale.s2)
    ) {
        // The reference's play control: 46dp tall, 6dp corners, white fill, dark label. It is the
        // strongest thing on the page, and a taller pill made it heavier than the picture.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MiraToken.textPrimary)
                .clickable(onClick = handlers.onPlay),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_baseline_play_arrow_24),
                    contentDescription = null,
                    tint = MiraToken.bgCanvas,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
                MiraText(
                    text = state.primaryLabel,
                    style = MiraTypeTokens.Label.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MiraToken.bgCanvas,
                )
            }
        }
        if (state.secondary.isNotEmpty()) {
            // The secondaries start where the words start. This page's copy decides that edge:
            // Latin copy reads from the left, so the row does too, even on an Arabic screen.
            val edge = if (state.title.hasArabicScript()) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides edge) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MiraScale.s4),
                    horizontalArrangement = Arrangement.spacedBy(MiraScale.s2)
                ) {
                    state.secondary.forEach { action ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start
                        ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MiraToken.bgSurface)
                                .clickable(onClick = action.onClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(action.icon),
                                contentDescription = action.label,
                                tint = MiraToken.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(MiraScale.s1))
                        MiraText(
                            text = action.label,
                            style = MiraTypeTokens.Tab.atReadingEdge(action.label),
                            color = MiraToken.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        }
                    }
                }
            }
        }
    }
}

/** The synopsis: full width, on the screen margins, read from its own script's edge. */
/**
 * The plot, cut to four lines with the rest behind a control, because a long synopsis is what
 * pushed the controls off a phone screen. A short plot gets no control at all: a "show more" that
 * reveals nothing is worse than no control.
 */
@Composable
private fun Synopsis(plot: String, moreLabel: String, lessLabel: String) {
    // Four lines of this body style is roughly this many characters; below it nothing is hidden.
    val expandable = plot.length > 180
    var expanded by remember(plot) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MiraScale.ScreenMargin)
            .padding(top = MiraScale.s2, bottom = MiraScale.s1)
    ) {
        MiraText(
            text = plot,
            style = MiraTypeTokens.Body.forScriptDirection(plot),
            color = MiraToken.textSecondary,
            maxLines = if (!expandable || expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        if (expandable) {
            MiraText(
                text = if (expanded) lessLabel else moreLabel,
                style = MiraTypeTokens.Caption,
                color = MiraToken.textPrimary,
                modifier = Modifier
                    .padding(top = MiraScale.s2)
                    .clickable { expanded = !expanded }
                    .padding(vertical = MiraScale.s1),
            )
        }
    }
}

/**
 * The people in it, as faces in a row rather than a sentence: a name with the face it belongs to
 * is what a person scanning a page recognises. Only names the page actually has are drawn, so a
 * source that sends no cast leaves the row out instead of drawing empty circles.
 */
@Composable
private fun CastRow(cast: List<MiraCastMember>, label: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        MiraText(
            text = label,
            style = MiraTypeTokens.Section,
            modifier = Modifier.padding(
                start = MiraScale.ScreenMargin,
                end = MiraScale.ScreenMargin,
                bottom = MiraScale.s3,
            ),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = MiraScale.ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
        ) {
            items(cast) { member -> CastCard(member) }
        }
    }
}

@Composable
private fun CastCard(member: MiraCastMember) {
    Column(
        modifier = Modifier.width(84.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MiraToken.bgSurface2)
                .border(1.dp, MiraToken.borderSubtle, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (!member.image.isNullOrBlank()) {
                AsyncImage(
                    model = member.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // The initial is drawn only when there is no photograph, never over one.
                MiraText(
                    text = member.name.take(1),
                    style = MiraTypeTokens.List,
                    color = MiraToken.textSecondary,
                )
            }
        }
        MiraText(
            text = member.name,
            style = MiraTypeTokens.Caption,
            color = MiraToken.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = MiraScale.s1),
        )
        member.role?.let { role ->
            MiraText(
                text = role,
                style = MiraTypeTokens.Caption,
                color = MiraToken.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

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

/**
 * The reference page's hero: the art at 300dp with the title set on it, the way the picture has it,
 * rather than a poster card beside a headline. The back control is a circle over the art so the art
 * is never cut by a bar.
 */
@Composable
private fun DetailsHeroRef(state: MiraDetailsState, onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
    ) {
        val art = state.backdrop ?: state.poster
        if (art.isNullOrBlank()) {
            // No art: the hero is still the hero. The page's own surface fills the art's height and
            // the title is set inside it, so the page has a face and everything under it sits where
            // the reference puts it. The words "no picture" never reach the screen.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiraToken.bgSurface2),
                contentAlignment = Alignment.Center
            ) {
                MiraText(
                    text = state.title,
                    style = MiraTypeTokens.Display.copy(
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                    ).forScriptDirection(state.title),
                    color = MiraToken.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        } else {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to MiraToken.bgCanvas.copy(alpha = 0f),
                        1f to MiraToken.bgCanvas
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .size(42.dp)
                .clip(RoundedCornerShape(50))
                .background(MiraToken.bgCanvas.copy(alpha = 0.8f))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_baseline_arrow_back_24),
                contentDescription = null,
                tint = MiraToken.textPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        if (!art.isNullOrBlank()) {
            MiraText(
                text = state.title,
                style = MiraTypeTokens.Display.copy(
                    fontSize = 34.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                ).forScriptDirection(state.title),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
                    .fillMaxWidth()
            )
        }
    }
}

/**
 * The column under the art: the facts, the primary control, the plot, the genre, then the two
 * actions. The reference has one rhythm here, 16dp at the sides and 14dp between blocks, and this
 * keeps it so the page reads as the picture does.
 */
@Composable
private fun DetailsBodyRef(state: MiraDetailsState, handlers: MiraDetailsHandlers) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The facts: year and runtime as words, the certificate as an outlined chip when the page
        // really sent one. A chip with nothing in it would be a fact this app invented.
        val facts = listOfNotNull(
            state.kind?.takeIf { it.isNotBlank() },
            state.meta?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        if (facts.isNotBlank() || !state.rating.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (facts.isNotBlank()) {
                    MiraText(
                        text = facts,
                        style = MiraTypeTokens.Caption.forScriptDirection(facts),
                        color = MiraToken.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                state.rating?.takeIf { it.isNotBlank() }?.let { rating ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.dp, MiraToken.borderSubtle, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        MiraText(
                            text = rating,
                            style = MiraTypeTokens.Caption,
                            color = MiraToken.textSecondary,
                        )
                    }
                }
            }
        }

        MiraPillButton(
            text = state.primaryLabel,
            onClick = handlers.onPlay,
            modifier = Modifier.fillMaxWidth(),
        )

        // No plot: nothing is drawn. The page never tells the person what a provider failed to
        // send; a page that looks finished is the standard here.
        val plot = state.plot?.takeIf { it.isNotBlank() }
        if (plot != null) {
            Synopsis(
                plot = plot,
                moreLabel = state.showMoreLabel,
                lessLabel = state.showLessLabel,
            )
        }

        // The genre line, from the page's own tags. Without tags the line is not drawn.
        if (state.genres.isNotEmpty()) {
            val line = state.genres.joinToString(" · ")
            MiraText(
                text = if (state.genreLabel.isBlank()) line else "${state.genreLabel} $line",
                style = MiraTypeTokens.Caption.forScriptDirection(line),
                color = MiraToken.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Two actions, the pair the reference has. A third that opened nothing would be the dead
        // control this app has already been told not to ship.
        val actions = state.secondary.take(2)
        if (actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEach { action ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = action.onClick)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(action.icon),
                                contentDescription = action.label,
                                tint = MiraToken.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        MiraText(
                            text = action.label,
                            style = MiraTypeTokens.Tab.atReadingEdge(action.label),
                            color = MiraToken.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
