/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import com.mira.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage

/** One line of watch history, as the screen needs it. */
data class MiraHistoryRow(
    val id: Int,
    val name: String,
    val poster: String?,
    val detail: String,
    val state: String,
)

/**
 * سجل المشاهدة: what he has actually watched, newest first, straight from the watch states MIRA
 * already keeps on the phone. No expiry, no invented timestamps.
 */
@Composable
fun MiraHistory(
    rows: List<MiraHistoryRow>,
    onOpen: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
            .padding(horizontal = MiraSpace.Screen)
    ) {
        Spacer(Modifier.height(MiraSpace.Block))
        MiraText(text = stringResource(R.string.mira_history_title), style = MiraType.Screen)
        Spacer(Modifier.height(12.dp))

        if (rows.isEmpty()) {
            MiraText(text = stringResource(R.string.mira_history_empty_title), style = MiraType.Section)
            Spacer(Modifier.height(8.dp))
            MiraText(
                text = stringResource(R.string.mira_history_empty_body),
                style = MiraType.Body,
                color = MiraColors.Muted,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(rows, key = { it.id }) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(row.id) }
                            .padding(vertical = MiraScale.s3),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 84.dp)
                                .clip(MiraShape.Poster)
                                .background(MiraColors.Graphite)
                        ) {
                            if (!row.poster.isNullOrBlank()) {
                                AsyncImage(
                                    model = row.poster,
                                    contentDescription = row.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            MiraText(
                                text = row.name,
                                style = MiraType.RowTitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            MiraText(text = row.detail, style = MiraType.Meta, maxLines = 1)
                            Spacer(Modifier.height(2.dp))
                            // A watch state is not an alarm: red is the action colour and stays off normal rows.
                            MiraText(text = row.state, style = MiraType.Meta, color = MiraColors.Muted)
                        }
                    }
                }
            }
        }
    }
}
