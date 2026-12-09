package com.mihon.presentation.settings.widget

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mira.shared.compose.focusOutline
import com.mihon.presentation.settings.LocalPreferenceHighlighted
import com.mihon.presentation.settings.LocalPreferenceMinHeight
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * One settings row, page 23: the label, the value it holds on the same line at the row's end, and
 * then either a switch or a chevron. A label wraps rather than being cut; a value too long to share
 * the line drops under the label instead of squeezing it.
 */
@Composable
fun BasePreferenceWidget(
    modifier: Modifier = Modifier,
    title: String? = null,
    subcomponent: @Composable (ColumnScope.() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    widget: @Composable (() -> Unit)? = null,
    value: String? = null,
) {
    val highlighted = LocalPreferenceHighlighted.current
    val minHeight = LocalPreferenceMinHeight.current
    val longValue = (value?.length ?: 0) > InlineValueLimit
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .highlightBackground(highlighted)
                .focusOutline()
                .sizeIn(minHeight = minHeight)
                .combinedClickable(
                    enabled = onClick != null,
                    onLongClick = onLongClick,
                    onClick = { onClick?.invoke() }
                )
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier.padding(start = PrefsHorizontalPadding, end = 8.dp),
                    content = { icon() },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = MiraPrefTokens.RowPaddingV),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
                        text = title,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 3,
                        style = MaterialTheme.typography.titleLarge,
                        fontSize = MiraPrefTokens.TitleSize,
                        color = MiraPrefTokens.Ivory,
                    )
                }
                if (longValue) {
                    Text(
                        modifier = Modifier
                            .padding(horizontal = PrefsHorizontalPadding)
                            .padding(top = 3.dp),
                        text = value.orEmpty(),
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 3,
                        fontSize = MiraPrefTokens.SubtitleSize,
                        color = MiraPrefTokens.Secondary,
                    )
                }
                subcomponent?.invoke(this)
            }
            if (!longValue && !value.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = value,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                    fontSize = MiraPrefTokens.SubtitleSize,
                    color = MiraPrefTokens.Secondary,
                )
            }
            if (widget != null) {
                Box(
                    modifier = Modifier.padding(start = TrailingWidgetBuffer, end = PrefsHorizontalPadding),
                    content = { widget() },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = PrefsHorizontalPadding)
                .height(1.dp)
                .background(MiraPrefTokens.Hairline)
        )
    }
}

/** Anything longer than this cannot share the label's line and drops under it. */
internal const val InlineValueLimit = 18

@Composable
internal fun Modifier.highlightBackground(highlighted: Boolean): Modifier {
    var highlightFlag by remember { mutableStateOf(false) }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            highlightFlag = true
            delay(3.seconds)
            highlightFlag = false
        } else {
            highlightFlag = false
        }
    }
    val highlight by animateColorAsState(
        targetValue = if (highlightFlag) {
            MaterialTheme.colorScheme.onBackground.copy(alpha = .12f)
        } else {
            Color.Transparent
        },
        animationSpec = if (highlightFlag) {
            repeatable(
                iterations = 5,
                animation = tween(durationMillis = 200),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(
                    offsetMillis = 600,
                    offsetType = StartOffsetType.Delay,
                ),
            )
        } else {
            tween(200)
        },
        label = "highlight",
    )
    return this.background(color = highlight)
}

internal val TrailingWidgetBuffer = 12.dp
val PrefsHorizontalPadding = 16.dp
internal val PrefsVerticalPadding = 14.dp
internal val TitleFontSize = 16.sp
