/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.ui.search.MiraSearchSources

/**
 * The search screen, built to the six-screen design rather than dressed around the old one.
 *
 * One surface owns the field, the answer line and the grid. The answer line ("sources did not
 * answer") sits in its own row above the grid, so it cannot land on the posters or the chips the
 * way it did when it was a label inside the old row layout.
 *
 * The card carries a poster, the title under it and a quiet source line. There is no play button
 * on the card: the poster is the control.
 */
@Composable
fun MiraSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onMic: () -> Unit,
    status: String?,
    results: List<SearchResponse>,
    onOpen: (SearchResponse) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
    ) {
        MiraSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onSubmit = {
                keyboard?.hide()
                onSubmit()
            },
            onMic = onMic
        )

        // Its own row, its own space: a long list of sources that failed can no longer reach the
        // posters, and the posters can no longer push it off the screen.
        if (!status.isNullOrBlank()) {
            MiraText(
                text = status,
                style = MiraType.Meta,
                color = MiraColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = MiraSpace.Screen, end = MiraSpace.Screen, top = 10.dp, bottom = 2.dp)
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Two columns while a poster still reads with a title under it, three when the screen
            // is wide enough that it does not have to shrink below that. Derived from the width
            // the screen actually has, so it is not a guess about his device.
            val perColumn = 168.dp
            val columns = (maxWidth.value / perColumn.value).toInt().coerceIn(2, 3)

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = MiraSpace.Screen,
                    end = MiraSpace.Screen,
                    top = 10.dp,
                    bottom = MiraSpace.Bottom
                ),
                horizontalArrangement = Arrangement.spacedBy(MiraSpace.CardGap),
                verticalArrangement = Arrangement.spacedBy(MiraSpace.Block)
            ) {
                items(results) { item ->
                    MiraSearchCard(item = item, onOpen = { onOpen(item) })
                }
            }
        }
    }
}

@Composable
private fun MiraSearchCard(item: SearchResponse, onOpen: () -> Unit) {
    val sources = remember(item.url) { MiraSearchSources.of(item.url) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MiraShape.Card)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpen
            )
    ) {
        MiraPoster(
            item = item,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        )
        Spacer(Modifier.height(8.dp))
        MiraText(
            text = item.name,
            style = MiraType.CardTitle,
            color = MiraColors.Ivory,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (sources.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            MiraText(
                text = sources.joinToString(" · "),
                style = MiraType.Meta,
                color = MiraColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The field: one pill, a placeholder, and the mic. Nothing else lives inside it. */
@Composable
private fun MiraSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onMic: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    val field = remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    // A query arriving from elsewhere (home, history, voice) replaces the field; typing in it
    // never gets the cursor moved.
    if (field.value.text != query) {
        field.value = TextFieldValue(query, TextRange(query.length))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MiraSpace.Screen, end = MiraSpace.Screen, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(MiraShape.Pill)
                .background(MiraColors.Graphite)
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    MiraText(
                        text = "ابحث عن فيلم أو مسلسل",
                        style = MiraType.Body,
                        color = MiraColors.Muted,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = field.value,
                    onValueChange = {
                        field.value = it
                        onQueryChange(it.text)
                    },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.merge(MiraType.Body).copy(color = MiraColors.Ivory),
                    cursorBrush = SolidColor(MiraColors.Red),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MiraColors.Obsidian)
                    .clickable(onClick = onMic),
                contentAlignment = Alignment.Center
            ) {
                MiraMicIcon()
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** A mic drawn on the MIRA grid: 24 px box, 1.75 stroke, rounded caps. */
@Composable
private fun MiraMicIcon() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height
        val cx = w / 2f
        // capsule
        val capW = w * 0.30f
        val capTop = h * 0.10f
        val capBottom = h * 0.58f
        drawRoundRect(
            color = MiraColors.Ivory,
            topLeft = Offset(cx - capW / 2f, capTop),
            size = Size(capW, capBottom - capTop),
            cornerRadius = CornerRadius(capW / 2f, capW / 2f),
            style = stroke
        )
        // stand
        drawArc(
            color = MiraColors.Ivory,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.24f, h * 0.30f),
            size = Size(w * 0.48f, h * 0.42f),
            style = stroke
        )
        drawLine(
            color = MiraColors.Ivory,
            start = Offset(cx, h * 0.72f),
            end = Offset(cx, h * 0.90f),
            strokeWidth = 1.75.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
