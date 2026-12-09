/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import com.mira.app.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** Values longer than this are a sentence and get their own line under the label. */
private const val ValueInlineLimit = 18

/** One settings row: a label, an optional current value, and where it goes. */
data class MiraPrefRow(
    val id: String,
    val label: String,
    val value: String? = null,
    /** A second line under the label, for the one thing the label cannot say. */
    val sub: String? = null,
    /** Page 23: a row is either a way in or a switch, never both. */
    val toggle: Boolean? = null,
)

/** A titled group of rows. */
data class MiraPrefGroup(
    val title: String? = null,
    val rows: List<MiraPrefRow> = emptyList(),
)

/** Everything the settings page draws. */
data class MiraSettingsPageState(
    val title: String = "Settings",
    val profileName: String? = null,
    val profileImage: String? = null,
    val profileHint: String? = null,
    val groups: List<MiraPrefGroup> = emptyList(),
    val version: String? = null,
    val buildInfo: String? = null,
)

/**
 * Settings, under You. MIRA rows: a label, the value it holds, a quiet chevron, one hairline
 * between rows. No stock icons, no stock red, no preference widget showing through.
 */
@Composable
fun MiraSettingsPage(
    state: MiraSettingsPageState,
    onRow: (String) -> Unit = {},
    onToggle: (String, Boolean) -> Unit = { _, _ -> },
    onProfile: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas),
        contentPadding = PaddingValues(bottom = MiraScale.s6),
    ) {
        item {
            MiraText(
                text = state.title,
                style = MiraTypeTokens.Section,
                modifier = Modifier.padding(
                    start = MiraScale.ScreenMargin,
                    end = MiraScale.ScreenMargin,
                    top = MiraScale.s5,
                    bottom = MiraScale.s4
                )
            )
        }

        if (state.profileName != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onProfile)
                        .padding(horizontal = MiraScale.ScreenMargin, vertical = MiraScale.s3),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MiraToken.bgSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.profileImage != null) {
                            AsyncImage(
                                model = state.profileImage,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            MiraText(
                                text = state.profileName?.trim()?.take(1)?.uppercase().orEmpty(),
                                style = MiraTypeTokens.List,
                                color = MiraToken.textPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.size(MiraScale.s3))
                    Column(modifier = Modifier.weight(1f)) {
                        MiraText(
                            text = state.profileName
                                ?.takeIf { it.isNotBlank() && !it.equals("Default", true) }
                                ?: stringResource(R.string.mira_account_default),
                            style = MiraTypeTokens.List,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        state.profileHint?.let { hint ->
                            Spacer(Modifier.height(2.dp))
                            MiraText(
                                text = hint,
                                style = MiraTypeTokens.Caption,
                                color = MiraToken.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Chevron()
                }
            }
        }

        state.groups.forEach { group ->
            group.title?.let { title ->
                item {
                    MiraText(
                        text = title,
                        style = MiraTypeTokens.Label,
                        color = MiraToken.textSecondary,
                        modifier = Modifier.padding(
                            start = MiraScale.ScreenMargin,
                            end = MiraScale.ScreenMargin,
                            top = MiraScale.s5,
                            bottom = MiraScale.s2
                        )
                    )
                }
            }
            items(group.rows.size) { index ->
                val row = group.rows[index]
                Column(modifier = Modifier.fillMaxWidth()) {
                    val toggle = row.toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (toggle != null) onToggle(row.id, !toggle) else onRow(row.id)
                            }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = MiraScale.ScreenMargin, vertical = MiraScale.s3),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // A long value is a sentence, not a badge: it goes on its own line under
                        // the label. A short one keeps the opposite edge. The label always owns the
                        // flexible width and wraps instead of being cut to three characters.
                        val longValue = (row.value?.length ?: 0) > ValueInlineLimit
                        Column(modifier = Modifier.weight(1f)) {
                            MiraText(
                                text = row.label,
                                style = MiraTypeTokens.List,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            row.value?.let { value ->
                                if (longValue) {
                                    MiraText(
                                        text = value,
                                        style = MiraTypeTokens.Caption,
                                        color = MiraToken.textSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = MiraScale.s1),
                                    )
                                }
                            }
                            row.sub?.let { sub ->
                                MiraText(
                                    text = sub,
                                    style = MiraTypeTokens.Caption,
                                    color = MiraToken.textSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = MiraScale.s1),
                                )
                            }
                        }
                        if (!longValue) {
                            row.value?.let { value ->
                                Spacer(Modifier.width(MiraScale.s3))
                                MiraText(
                                    text = value,
                                    style = MiraTypeTokens.Caption,
                                    color = MiraToken.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(MiraScale.s2))
                        // A switch ends the row and takes the place of the chevron.
                        if (toggle != null) {
                            MiraSwitch(checked = toggle)
                        } else {
                            Chevron()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = MiraScale.ScreenMargin)
                            .height(1.dp)
                            .background(MiraToken.borderSubtle)
                    )
                }
            }
        }

        if (state.version != null || state.buildInfo != null) {
            item {
                Column(
                    modifier = Modifier.padding(
                        start = MiraScale.ScreenMargin,
                        end = MiraScale.ScreenMargin,
                        top = MiraScale.s6
                    ),
                    verticalArrangement = Arrangement.spacedBy(MiraScale.s1)
                ) {
                    state.version?.let {
                        MiraText(
                            text = it,
                            style = MiraTypeTokens.Caption,
                            color = MiraToken.textTertiary,
                        )
                    }
                    state.buildInfo?.let {
                        MiraText(
                            text = it,
                            style = MiraTypeTokens.Caption,
                            color = MiraToken.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

/** Page 23's switch: an ivory track with a dark knob when on, graphite and muted when off. */
@Composable
private fun MiraSwitch(checked: Boolean) {
    val track = if (checked) MiraToken.interactivePrimary else MiraToken.bgSurface2
    val knob = if (checked) MiraToken.textOnIvory else MiraToken.textTertiary
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(track),
        contentAlignment = if (checked) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = MiraScale.s1)
                .size(20.dp)
                .clip(CircleShape)
                .background(knob)
        )
    }
}

/** The one mark a row needs: a quiet chevron, drawn rather than imported. */
@Composable
private fun Chevron() {
    Canvas(modifier = Modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        drawLine(
            color = MiraToken.textTertiary,
            start = Offset(w * 0.3f, h * 0.2f),
            end = Offset(w * 0.7f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = MiraToken.textTertiary,
            start = Offset(w * 0.7f, h * 0.5f),
            end = Offset(w * 0.3f, h * 0.8f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}
