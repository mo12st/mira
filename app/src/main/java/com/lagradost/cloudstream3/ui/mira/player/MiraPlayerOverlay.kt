/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira.player

import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mira.app.R
import com.lagradost.cloudstream3.ui.mira.MiraShape
import com.lagradost.cloudstream3.ui.mira.MiraText
import com.lagradost.cloudstream3.ui.mira.MiraToken
import com.lagradost.cloudstream3.ui.mira.MiraTypeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * What the overlay is told, as opposed to what it measures.
 *
 * Everything here is pushed by the host when it changes, so a tap shows its result on the next
 * frame instead of on the next poll.
 */
data class MiraPlayerUiState(
    val visible: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLocked: Boolean = false,
    val title: String? = null,
    val subtitle: String? = null,
    val showRemaining: Boolean = false,
    /** Text of the skip pill, already resolved by the host; null means there is nothing to skip. */
    val skipLabel: String? = null,
)

/**
 * Position and duration are read from the player rather than pushed, because the player already
 * reports them many times a second and re-composing on every tick to carry them through a state
 * object is work for nothing. The overlay samples them while it is on screen.
 */
class MiraPlayerProbe(
    val position: () -> Long,
    val duration: () -> Long,
)

/** What the overlay does. The host supplies these, so the overlay never holds a player. */
class MiraPlayerActions(
    val onPlayPause: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onSeekBy: (Long) -> Unit,
    val onBack: () -> Unit,
    val onTracks: () -> Unit,
    val onToggleLock: () -> Unit,
    val onToggleRemaining: () -> Unit,
    val onSkip: () -> Unit,
    val onRestart: () -> Unit,
    val onPrevEpisode: () -> Unit,
    val onNextEpisode: () -> Unit,
    val onSpeed: () -> Unit,
    val onResize: () -> Unit,
    val onSources: () -> Unit,
)

/**
 * The MIRA control layer over the video.
 *
 * It draws nothing when the host says the controls are hidden, and it never covers a touch it does
 * not use: there is no scrim with a click handler on it, so a tap between the buttons still reaches
 * the player's own gestures underneath, which is where tap-to-pause and the seek swipes live.
 */
@Composable
fun MiraPlayerOverlay(
    state: MiraPlayerUiState,
    actions: MiraPlayerActions,
    probe: MiraPlayerProbe,
    modifier: Modifier = Modifier,
) {
    if (!state.visible) return

    val context = LocalContext.current
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }

    LaunchedEffect(state.visible) {
        while (isActive) {
            positionMs = probe.position()
            durationMs = probe.duration()
            delay(500L)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.isLocked) {
            // Locked means one control and nothing else, so a pocket cannot press anything.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                MiraGlyphButton(
                    description = context.getString(R.string.mira_player_unlock),
                    onClick = actions.onToggleLock,
                    filled = true
                ) {
                    MiraLockGlyph(open = true, color = MiraToken.textOnIvory)
                }
            }
            return@Box
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(132.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MiraToken.bgSunken.copy(alpha = 0.92f),
                            MiraToken.bgSunken.copy(alpha = 0f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MiraToken.bgSunken.copy(alpha = 0f),
                            MiraToken.bgSunken.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        // Top row: back, title, lock.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiraGlyphButton(
                description = context.getString(R.string.mira_player_back),
                onClick = actions.onBack
            ) {
                MiraBackGlyph(color = MiraToken.textPrimary)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            ) {
                state.title?.let {
                    MiraText(
                        text = it,
                        style = MiraTypeTokens.Section,
                        color = MiraToken.textPrimary,
                        maxLines = 1
                    )
                }
                state.subtitle?.let {
                    MiraText(
                        text = it,
                        style = MiraTypeTokens.Caption,
                        color = MiraToken.textSecondary,
                        maxLines = 1
                    )
                }
            }
            MiraGlyphButton(
                description = context.getString(R.string.mira_player_lock),
                onClick = actions.onToggleLock
            ) {
                MiraLockGlyph(open = false, color = MiraToken.textPrimary)
            }
        }

        // Centre: play, pause, or the buffering ring. Never a spinner over a black frame.
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            if (state.isBuffering) {
                MiraBufferingRing()
            } else {
                MiraCircleButton(
                    description = context.getString(
                        if (state.isPlaying) R.string.mira_player_pause
                        else R.string.mira_player_play
                    ),
                    onClick = actions.onPlayPause
                ) {
                    MiraPlayPauseGlyph(
                        playing = state.isPlaying,
                        color = MiraToken.textOnIvory
                    )
                }
            }
        }

        // Bottom: seek, times, and the row of controls.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            state.skipLabel?.let { label ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    MiraSkipPill(label = label, onClick = actions.onSkip)
                }
                Spacer(Modifier.height(12.dp))
            }
            MiraSeekBar(
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = actions.onSeekTo
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiraText(
                    text = formatPlayerTime(positionMs),
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textSecondary
                )
                Spacer(Modifier.weight(1f))
                MiraText(
                    text = if (state.showRemaining) "-" + formatPlayerTime(
                        (durationMs - positionMs).coerceAtLeast(0L)
                    ) else formatPlayerTime(durationMs),
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textSecondary,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = actions.onToggleRemaining
                    )
                )
            }
            Spacer(Modifier.height(4.dp))
            // A strip rather than a fixed row: nine controls do not fit across a 360dp phone, and
            // the stock player scrolls its own strip for the same reason. It scrolls, it never wraps
            // into two rows that move the seek bar around under a thumb.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiraTextButton(
                    label = context.getString(R.string.mira_player_seek_back_label),
                    description = context.getString(R.string.mira_player_seek_back),
                    onClick = { actions.onSeekBy(-10_000L) }
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_seek_forward_label),
                    description = context.getString(R.string.mira_player_seek_forward),
                    onClick = { actions.onSeekBy(10_000L) }
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_restart),
                    description = context.getString(R.string.mira_player_restart),
                    onClick = actions.onRestart
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_prev_episode),
                    description = context.getString(R.string.mira_player_prev_episode),
                    onClick = actions.onPrevEpisode
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_next_episode),
                    description = context.getString(R.string.mira_player_next_episode),
                    onClick = actions.onNextEpisode
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_speed),
                    description = context.getString(R.string.mira_player_speed),
                    onClick = actions.onSpeed
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_resize),
                    description = context.getString(R.string.mira_player_resize),
                    onClick = actions.onResize
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_sources),
                    description = context.getString(R.string.mira_player_sources),
                    onClick = actions.onSources
                )
                MiraTextButton(
                    label = context.getString(R.string.mira_player_tracks_label),
                    description = context.getString(R.string.mira_player_tracks),
                    onClick = actions.onTracks
                )
            }
        }
    }
}

/* --------------------------------------------------------------------------------------------
 * Pieces
 * ------------------------------------------------------------------------------------------ */

@Composable
private fun MiraCircleButton(
    description: String,
    onClick: () -> Unit,
    size: Dp = 64.dp,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(size)
            .clip(MiraShape.Pill)
            .background(
                if (pressed) MiraToken.interactivePrimaryPressed else MiraToken.interactivePrimary
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = rememberDebounced(onClick)
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun MiraGlyphButton(
    description: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(MiraShape.Pill)
            .background(
                when {
                    filled && pressed -> MiraToken.interactivePrimaryPressed
                    filled -> MiraToken.interactivePrimary
                    pressed -> MiraToken.bgSurface2
                    else -> Color.Transparent
                }
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = rememberDebounced(onClick)
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun MiraTextButton(
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (pressed) MiraToken.bgSurface2 else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = rememberDebounced(onClick)
            )
            .padding(horizontal = 12.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        MiraText(
            text = label,
            style = MiraTypeTokens.List,
            color = MiraToken.textPrimary,
            maxLines = 1
        )
    }
}

/**
 * The seek bar. One gesture handler does both jobs: a tap seeks to where it landed, a drag scrubs
 * and seeks on release. Two separate detectors would fight over the first down event, which is how
 * a bar ends up feeling like it ignores taps.
 */
@Composable
private fun MiraSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val playedFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val shown = scrubFraction ?: playedFraction

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(durationMs) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (size.width <= 0) return@awaitEachGesture
                    var fraction = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    scrubFraction = fraction
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.positionChanged()) {
                            fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            scrubFraction = fraction
                            change.consume()
                        }
                    }
                    scrubFraction = null
                    if (durationMs > 0L) onSeek((fraction * durationMs.toFloat()).toLong())
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(MiraShape.Pill)
                .background(MiraToken.textPrimary.copy(alpha = 0.24f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(shown)
                .height(4.dp)
                .clip(MiraShape.Pill)
                .background(MiraToken.textPrimary)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(shown)
                .height(14.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(MiraShape.Pill)
                    .background(MiraToken.textPrimary)
            )
        }
    }
}

@Composable
private fun MiraSkipPill(
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(MiraShape.Pill)
            .background(
                if (pressed) MiraToken.bgSurface2 else MiraToken.bgSurface.copy(alpha = 0.94f)
            )
            .border(width = 1.dp, color = MiraToken.borderSubtle, shape = MiraShape.Pill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = rememberDebounced(onClick)
            )
            .padding(horizontal = 20.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        MiraText(
            text = label,
            style = MiraTypeTokens.List,
            color = MiraToken.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun MiraBufferingRing() {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(MiraShape.Pill)
            .background(MiraToken.textPrimary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(MiraShape.Pill)
                .background(MiraToken.textPrimary.copy(alpha = 0.75f))
        )
    }
}

@Composable
private fun MiraPlayPauseGlyph(playing: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        if (playing) {
            val barWidth = size.width * 0.26f
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width - barWidth, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(2f, 2f)
            )
        } else {
            val path = Path().apply {
                moveTo(size.width * 0.14f, 0f)
                lineTo(size.width, size.height / 2f)
                lineTo(size.width * 0.14f, size.height)
                close()
            }
            drawPath(path, color)
        }
    }
}

/** The arrow follows the reading direction: back points left in English and right in Arabic. */
@Composable
private fun MiraBackGlyph(color: Color) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val near = if (rtl) size.width * 0.35f else size.width * 0.65f
        val far = if (rtl) size.width * 0.75f else size.width * 0.25f
        drawLine(
            color = color,
            start = Offset(near, 0f),
            end = Offset(far, size.height / 2f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(far, size.height / 2f),
            end = Offset(near, size.height),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun MiraLockGlyph(open: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val bodyTop = size.height * 0.45f
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.18f, bodyTop),
            size = Size(size.width * 0.64f, size.height * 0.5f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        // The shackle: closed is an arc over the body, open is the same arc slid to one side.
        val shackleLeft = if (open) size.width * 0.42f else size.width * 0.26f
        drawLine(
            color = color,
            start = Offset(shackleLeft, bodyTop),
            end = Offset(shackleLeft, size.height * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(shackleLeft, size.height * 0.26f),
            end = Offset(shackleLeft + size.width * 0.32f, size.height * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        if (!open) {
            drawLine(
                color = color,
                start = Offset(shackleLeft + size.width * 0.32f, size.height * 0.26f),
                end = Offset(shackleLeft + size.width * 0.32f, bodyTop),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/* --------------------------------------------------------------------------------------------
 * Helpers
 * ------------------------------------------------------------------------------------------ */

/**
 * A tap that lands twice within [windowMs] runs once. Every button here drives something with a
 * visible consequence, and a double tap that seeks 20 seconds or opens a sheet twice is the exact
 * "it opened twice / it hung" complaint this app is fixing.
 */
@Composable
private fun rememberDebounced(action: () -> Unit, windowMs: Long = 350L): () -> Unit {
    val lastAt = remember { longArrayOf(0L) }
    return remember(action) {
        {
            val now = SystemClock.elapsedRealtime()
            if (now - lastAt[0] > windowMs) {
                lastAt[0] = now
                action()
            }
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    return DateUtils.formatElapsedTime(ms / 1000L)
}
