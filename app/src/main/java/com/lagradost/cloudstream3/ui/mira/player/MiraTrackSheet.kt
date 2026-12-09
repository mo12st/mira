/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira.player

import android.app.Dialog
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mira.app.R
import com.lagradost.cloudstream3.ui.mira.MiraRadius
import com.lagradost.cloudstream3.ui.mira.MiraScale
import com.lagradost.cloudstream3.ui.mira.MiraShape
import com.lagradost.cloudstream3.ui.mira.MiraText
import com.lagradost.cloudstream3.ui.mira.MiraToken
import com.lagradost.cloudstream3.ui.mira.MiraTypeTokens
import com.lagradost.cloudstream3.ui.player.AudioTrack
import com.lagradost.cloudstream3.ui.player.CurrentTracks
import com.lagradost.cloudstream3.ui.player.SubtitleData
import com.lagradost.cloudstream3.ui.player.SubtitleOrigin
import com.lagradost.cloudstream3.ui.player.VideoTrack
import java.util.Locale
import kotlin.math.abs

/** The three things the sheet can be showing. Audio and subtitles are never mixed in one list. */
enum class MiraTrackSegment { Audio, Subtitles, Quality }

/**
 * Everything the sheet draws, assembled by the player before it opens.
 *
 * [tracks] comes from `IPlayer.getVideoTracks()`; [subtitles] comes from
 * `PlayerGeneratorViewModel.state.subtitles`, which is the one list that holds both the embedded
 * subtitle tracks and the external ones the source carries, so the sheet cannot miss a language by
 * reading the wrong source.
 */
data class MiraTrackSheetState(
    val tracks: CurrentTracks? = null,
    val subtitles: List<SubtitleData> = emptyList(),
    val currentSubtitle: SubtitleData? = null,
    val subtitleOffsetMs: Long = 0L,
    val openOn: MiraTrackSegment = MiraTrackSegment.Audio,
) {
    val hasAnyTrack: Boolean
        get() = !tracks?.allAudioTracks.isNullOrEmpty() ||
                !tracks?.allVideoTracks.isNullOrEmpty() ||
                subtitles.isNotEmpty()
}

/**
 * What the sheet does when the viewer picks something. The player supplies these, so the sheet
 * never touches an `IPlayer` itself and can be reviewed without one.
 */
class MiraTrackSheetActions(
    val onAudio: (AudioTrack) -> Unit,
    val onSubtitle: (SubtitleData?) -> Unit,
    val onQuality: (VideoTrack) -> Unit,
    val onOffset: (Long) -> Unit,
    val onSearchSubtitles: () -> Unit,
    /** Null until the per-title record is applied, so the row is not drawn before it can work. */
    val onForget: (() -> Unit)? = null,
)

/**
 * The track chooser, as a sheet anchored to the bottom of the screen.
 *
 * It is a plain [Dialog] with a transparent window rather than a Material sheet: the identity files
 * own the colour, the radius and the type, and a Material sheet would bring its own.
 */
object MiraTrackSheet {
    fun show(
        context: Context,
        state: MiraTrackSheetState,
        actions: MiraTrackSheetActions,
        onDismiss: () -> Unit = {},
    ): Dialog {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val content = ComposeView(context).apply {
            setContent {
                MiraTrackSheetContent(
                    state = state,
                    actions = actions,
                    close = { dialog.dismiss() },
                )
            }
        }
        dialog.setContentView(content)

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.6f)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.BOTTOM)
        }
        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        return dialog
    }
}

@Composable
private fun MiraTrackSheetContent(
    state: MiraTrackSheetState,
    actions: MiraTrackSheetActions,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val uiLocale = remember(context) {
        context.resources.configuration.locales.getOrNull(0) ?: Locale.getDefault()
    }
    var segment by remember { mutableStateOf(state.openOn) }
    var offsetMs by remember { mutableStateOf(state.subtitleOffsetMs) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = MiraRadius.Sheet, topEnd = MiraRadius.Sheet))
            .background(MiraToken.bgSurface)
            .navigationBarsPadding()
            .padding(bottom = MiraScale.s4)
    ) {
        Spacer(Modifier.height(MiraScale.s3))
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(MiraShape.Pill)
                .background(MiraToken.borderStrong)
        )
        Spacer(Modifier.height(MiraScale.s4))
        MiraText(
            text = context.getString(R.string.mira_tracks_title),
            style = MiraTypeTokens.Section,
            modifier = Modifier.padding(horizontal = MiraScale.s5)
        )
        Spacer(Modifier.height(MiraScale.s4))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MiraScale.s5),
            horizontalArrangement = Arrangement.spacedBy(MiraScale.s2)
        ) {
            MiraSegmentChip(
                text = context.getString(R.string.mira_tracks_audio),
                selected = segment == MiraTrackSegment.Audio,
                onClick = { segment = MiraTrackSegment.Audio }
            )
            MiraSegmentChip(
                text = context.getString(R.string.mira_tracks_subtitles),
                selected = segment == MiraTrackSegment.Subtitles,
                onClick = { segment = MiraTrackSegment.Subtitles }
            )
            MiraSegmentChip(
                text = context.getString(R.string.mira_tracks_quality),
                selected = segment == MiraTrackSegment.Quality,
                onClick = { segment = MiraTrackSegment.Quality }
            )
        }
        Spacer(Modifier.height(MiraScale.s3))

        if (!state.hasAnyTrack) {
            MiraText(
                text = context.getString(R.string.mira_tracks_empty),
                style = MiraTypeTokens.Body,
                color = MiraToken.textSecondary,
                modifier = Modifier.padding(
                    horizontal = MiraScale.s5,
                    vertical = MiraScale.s6
                )
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .padding(horizontal = MiraScale.s3)
            ) {
                when (segment) {
                    MiraTrackSegment.Audio -> {
                        val audio = state.tracks?.allAudioTracks.orEmpty()
                        itemsIndexed(audio) { index, track ->
                            val language =
                                MiraLanguageNames.displayName(track.language, uiLocale)
                            val title = language
                                ?: track.label?.takeIf { it.isNotBlank() }
                                ?: context.getString(
                                    R.string.mira_tracks_track_number,
                                    index + 1
                                )
                            val hint = listOfNotNull(
                                track.label?.takeIf { it.isNotBlank() && it != title },
                                track.channelCount
                                    ?.takeIf { it > 2 }
                                    ?.let {
                                        context.getString(
                                            R.string.mira_tracks_channels,
                                            it.toString()
                                        )
                                    }
                            ).joinToString(" · ").ifBlank { null }

                            val current = state.tracks?.currentAudioTrack
                            MiraTrackRow(
                                title = title,
                                hint = hint,
                                selected = current != null && (
                                        (track.id != null && track.id == current.id) ||
                                                (track.language != null && track.language == current.language)
                                        ),
                                onClick = { actions.onAudio(track) }
                            )
                        }
                    }

                    MiraTrackSegment.Subtitles -> {
                        val subtitles = state.subtitles.sortedBy { subtitle ->
                            MiraLanguageNames.displayName(subtitle.getIETF_tag(), uiLocale)
                                ?: subtitle.originalName
                        }
                        item {
                            MiraTrackRow(
                                title = context.getString(R.string.mira_tracks_off),
                                hint = null,
                                selected = state.currentSubtitle == null,
                                onClick = { actions.onSubtitle(null) }
                            )
                        }
                        itemsIndexed(subtitles) { _, subtitle ->
                            val language =
                                MiraLanguageNames.displayName(subtitle.getIETF_tag(), uiLocale)
                            val title = language ?: subtitle.originalName
                            val hint = listOfNotNull(
                                subtitle.originalName.takeIf {
                                    it.isNotBlank() && it != title
                                },
                                if (subtitle.origin != SubtitleOrigin.EMBEDDED_IN_VIDEO)
                                    context.getString(R.string.mira_tracks_added) else null
                            ).joinToString(" · ").ifBlank { null }

                            MiraTrackRow(
                                title = title,
                                hint = hint,
                                selected = state.currentSubtitle?.getId() == subtitle.getId(),
                                onClick = { actions.onSubtitle(subtitle) }
                            )
                        }
                        item {
                            MiraTrackRow(
                                title = context.getString(R.string.mira_tracks_search),
                                hint = null,
                                selected = false,
                                onClick = {
                                    close()
                                    actions.onSearchSubtitles()
                                }
                            )
                        }
                    }

                    MiraTrackSegment.Quality -> {
                        val videos = state.tracks?.allVideoTracks.orEmpty()
                            .sortedByDescending { it.height ?: 0 }
                        itemsIndexed(videos) { index, track ->
                            val title = track.height?.let { "${it}p" }
                                ?: track.label?.takeIf { it.isNotBlank() }
                                ?: context.getString(
                                    R.string.mira_tracks_track_number,
                                    index + 1
                                )
                            val current = state.tracks?.currentVideoTrack
                            MiraTrackRow(
                                title = title,
                                hint = track.label?.takeIf { it.isNotBlank() && it != title },
                                selected = current != null && (
                                        (track.id != null && track.id == current.id) ||
                                                (track.height != null && track.height == current.height)
                                        ),
                                onClick = { actions.onQuality(track) }
                            )
                        }
                    }
                }
            }

            if (segment == MiraTrackSegment.Subtitles) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MiraScale.s5, vertical = MiraScale.s2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiraText(
                        text = context.getString(R.string.mira_tracks_offset),
                        style = MiraTypeTokens.Caption,
                        color = MiraToken.textSecondary
                    )
                    Spacer(Modifier.weight(1f))
                    MiraStepButton(text = "−0.5") {
                        offsetMs -= 500L
                        actions.onOffset(offsetMs)
                    }
                    MiraText(
                        text = context.getString(
                            R.string.mira_tracks_seconds,
                            formatOffsetSeconds(offsetMs)
                        ),
                        style = MiraTypeTokens.List,
                        modifier = Modifier.padding(horizontal = MiraScale.s3)
                    )
                    MiraStepButton(text = "+0.5") {
                        offsetMs += 500L
                        actions.onOffset(offsetMs)
                    }
                }
            }

            val onForget = actions.onForget
            if (onForget != null) {
                MiraTrackRow(
                    title = context.getString(R.string.mira_tracks_forget),
                    hint = null,
                    selected = false,
                    onClick = onForget
                )
            }
        }
    }
}

@Composable
private fun MiraSegmentChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(MiraShape.Pill)
            .background(if (selected) MiraToken.interactivePrimary else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else MiraToken.borderSubtle,
                shape = MiraShape.Pill
            )
            .clickable(onClick = onClick)
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s2),
        contentAlignment = Alignment.Center
    ) {
        MiraText(
            text = text,
            style = MiraTypeTokens.Tab,
            color = if (selected) MiraToken.textOnIvory else MiraToken.textSecondary
        )
    }
}

/**
 * One row. The current choice is marked twice on purpose: a filled row and a check, so it reads at
 * a glance on a phone held at arm's length and in a dim room.
 */
@Composable
private fun MiraTrackRow(
    title: String,
    hint: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(MiraRadius.Input))
            .background(if (selected) MiraToken.bgSurface2 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            MiraText(
                text = title,
                style = MiraTypeTokens.List,
                color = MiraToken.textPrimary,
                maxLines = 1
            )
            if (!hint.isNullOrBlank()) {
                MiraText(
                    text = hint,
                    style = MiraTypeTokens.Caption,
                    color = MiraToken.textSecondary,
                    maxLines = 1
                )
            }
        }
        if (selected) {
            MiraText(
                text = "✓",
                style = MiraTypeTokens.List,
                color = MiraToken.textPrimary
            )
        }
    }
}

@Composable
private fun MiraStepButton(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(MiraShape.Pill)
            .border(width = 1.dp, color = MiraToken.borderSubtle, shape = MiraShape.Pill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        MiraText(
            text = text,
            style = MiraTypeTokens.Caption,
            color = MiraToken.textPrimary
        )
    }
}

private fun formatOffsetSeconds(ms: Long): String {
    val seconds = ms / 1000.0
    val sign = if (seconds > 0) "+" else if (seconds < 0) "−" else ""
    return sign + String.format(Locale.US, "%.1f", abs(seconds))
}

/**
 * A language tag turned into a name in the app's own language, because the sources hand out codes
 * ("ara", "eng", "und") and a chooser that shows codes is not a chooser.
 *
 * Three-letter ISO 639-2 codes are mapped to their two-letter form first: Android resolves "ara"
 * to nothing, but "ar" to العربية in an Arabic app and Arabic in an English one. Anything that
 * cannot be resolved returns null, so the caller falls back to the track's own label instead of
 * printing a code at the viewer.
 */
internal object MiraLanguageNames {
    private val ISO3_TO_ISO1 = mapOf(
        "ara" to "ar", "arz" to "ar", "eng" to "en", "fre" to "fr", "fra" to "fr",
        "ger" to "de", "deu" to "de", "spa" to "es", "ita" to "it", "jpn" to "ja",
        "kor" to "ko", "chi" to "zh", "zho" to "zh", "hin" to "hi", "urd" to "ur",
        "per" to "fa", "fas" to "fa", "tur" to "tr", "rus" to "ru", "por" to "pt",
        "dut" to "nl", "nld" to "nl", "pol" to "pl", "swe" to "sv", "dan" to "da",
        "nor" to "no", "fin" to "fi", "gre" to "el", "ell" to "el", "heb" to "he",
        "tha" to "th", "ind" to "id", "may" to "ms", "msa" to "ms", "vie" to "vi",
        "ukr" to "uk", "rum" to "ro", "ron" to "ro", "hun" to "hu", "cze" to "cs",
        "ces" to "cs", "slo" to "sk", "slk" to "sk", "bul" to "bg", "hrv" to "hr",
        "srp" to "sr", "slv" to "sl", "lit" to "lt", "lav" to "lv", "est" to "et",
        "ben" to "bn", "tam" to "ta", "tel" to "te", "mal" to "ml", "kan" to "kn",
        "mar" to "mr", "guj" to "gu", "pan" to "pa", "nep" to "ne", "sin" to "si",
        "khm" to "km", "lao" to "lo", "bur" to "my", "mya" to "my", "amh" to "am",
        "swa" to "sw", "afr" to "af", "fil" to "fil", "tgl" to "fil", "alb" to "sq",
        "sqi" to "sq", "arm" to "hy", "hye" to "hy", "geo" to "ka", "kat" to "ka",
        "aze" to "az", "kaz" to "kk", "uzb" to "uz", "mon" to "mn", "ice" to "is",
        "isl" to "is", "gle" to "ga", "cym" to "cy", "baq" to "eu", "eus" to "eu",
        "cat" to "ca", "glg" to "gl", "som" to "so", "kur" to "ku", "ckb" to "ckb",
    )

    fun displayName(tag: String?, uiLocale: Locale): String? {
        val raw = tag?.trim()?.lowercase(Locale.ROOT) ?: return null
        if (raw.isEmpty() || raw == "und" || raw == "unknown") return null

        val base = raw.substringBefore('-').substringBefore('_')
        val iso1 = when (base.length) {
            2 -> base
            3 -> ISO3_TO_ISO1[base] ?: base
            else -> return null
        }

        val name = try {
            Locale.forLanguageTag(iso1).getDisplayLanguage(uiLocale)
        } catch (_: Exception) {
            null
        }
        return name?.takeIf { it.isNotBlank() && !it.equals(iso1, ignoreCase = true) }
    }
}
