/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** One settings row: a label, an optional current value, and where it goes. */
data class MiraPrefRow(
    val id: String,
    val label: String,
    val value: String? = null,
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
                            text = state.profileName,
                            style = MiraTypeTokens.List,
                            maxLines = 1,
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRow(row.id) }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = MiraScale.ScreenMargin, vertical = MiraScale.s3),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiraText(
                            text = row.label,
                            style = MiraTypeTokens.List,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.weight(1f))
                        row.value?.let { value ->
                            Spacer(Modifier.width(MiraScale.s3))
                            // The value keeps its whole width in both directions: it is measured
                            // for what it is, and the label is what gives way.
                            MiraText(
                                text = value,
                                style = MiraTypeTokens.Caption,
                                color = MiraToken.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                            )
                        }
                        Spacer(Modifier.width(MiraScale.s2))
                        Chevron()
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
