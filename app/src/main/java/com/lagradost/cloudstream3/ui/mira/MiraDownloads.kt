/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mira.app.R

/**
 * One downloaded title as the screen needs it. The fragment maps its downloader types into this,
 * so the screen itself never reaches into the download subsystem and cannot drift from it.
 */
data class MiraDownloadRow(
    val id: Int,
    val name: String,
    val poster: String?,
    val detail: String,
    val progress: Float?,
    val selected: Boolean,
    /** At least one episode of this title never arrived. */
    val failed: Boolean = false,
)

/**
 * التنزيلات, per pages 26 and 27: the storage bar with its three figures, then what is still
 * coming in and what is already on the phone, each row carrying one state word. Red appears only
 * on the delete action, nowhere else.
 */
@Composable
fun MiraDownloads(
    rows: List<MiraDownloadRow>,
    emptyTitle: String,
    emptyBody: String,
    selectedCount: Int,
    allSelected: Boolean,
    onOpen: (Int) -> Unit,
    onToggleSelect: (Int) -> Unit,
    onDeleteSelected: () -> Unit,
    onCancelSelection: () -> Unit,
    onToggleAll: () -> Unit,
    /** The empty state's one action: find something to download. */
    onFindSomething: (() -> Unit)? = null,
    /** The word a row carries when the title did not come down whole. */
    failedWord: String = "",
) {
    val selecting = selectedCount > 0
    val active = remember(rows) { rows.filter { it.progress != null && !it.failed } }
    // A failed download is not done, so it never sits under Done.
    val failed = remember(rows) { rows.filter { it.failed } }
    val done = remember(rows) { rows.filter { it.progress == null && !it.failed } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = MiraSpace.Screen,
                    end = MiraSpace.Screen,
                    top = MiraScale.s4,
                    bottom = MiraScale.s3
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MiraText(text = stringResource(R.string.mira_downloads_title), style = MiraType.Screen)
            if (selecting) {
                MiraText(
                    text = stringResource(R.string.mira_downloads_selected, selectedCount),
                    style = MiraType.Meta,
                    color = MiraToken.textSecondary,
                )
            }
        }

        if (selecting) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MiraSpace.Screen, vertical = MiraScale.s2),
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiraPillButton(
                    text = stringResource(R.string.mira_downloads_delete),
                    onClick = onDeleteSelected
                )
                MiraPillButton(
                    text = if (allSelected) stringResource(R.string.mira_downloads_deselect_all)
                    else stringResource(R.string.mira_downloads_select_all),
                    onClick = onToggleAll,
                    filled = false,
                )
                Spacer(Modifier.weight(1f))
                MiraText(
                    text = stringResource(R.string.mira_downloads_cancel),
                    style = MiraType.Button,
                    color = MiraColors.Muted,
                    modifier = Modifier
                        .clip(MiraShape.Pill)
                        .clickable(onClick = onCancelSelection)
                        .padding(horizontal = MiraScale.s3, vertical = MiraScale.s2)
                )
            }
        }

        if (rows.isEmpty()) {
            Empty(emptyTitle = emptyTitle, emptyBody = emptyBody, action = onFindSomething)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = MiraScale.s2, bottom = MiraSpace.Bottom),
            ) {
                if (active.isNotEmpty()) {
                    item(key = "active-head") {
                        MiraSectionHeader(
                            title = stringResource(R.string.mira_downloads_section_active),
                            trailing = active.size.toString(),
                        )
                    }
                    items(active, key = { it.id }) { row ->
                        DownloadRow(
                            row = row,
                            stateWord = null,
                            failedWord = failedWord,
                            selecting = selecting,
                            onOpen = { onOpen(row.id) },
                            onToggle = { onToggleSelect(row.id) },
                        )
                    }
                }
                if (failed.isNotEmpty()) {
                    item(key = "failed-head") {
                        MiraSectionHeader(
                            title = stringResource(R.string.mira_downloads_section_failed),
                            trailing = failed.size.toString(),
                            modifier = Modifier.padding(top = if (active.isEmpty()) 0.dp else MiraScale.s4),
                        )
                    }
                    items(failed, key = { it.id }) { row ->
                        DownloadRow(
                            row = row,
                            stateWord = null,
                            failedWord = failedWord,
                            selecting = selecting,
                            onOpen = { onOpen(row.id) },
                            onToggle = { onToggleSelect(row.id) },
                        )
                    }
                }
                if (done.isNotEmpty()) {
                    item(key = "done-head") {
                        MiraSectionHeader(
                            title = stringResource(R.string.mira_downloads_section_done),
                            modifier = Modifier.padding(
                                top = if (active.isEmpty() && failed.isEmpty()) 0.dp else MiraScale.s4
                            ),
                        )
                    }
                    items(done, key = { it.id }) { row ->
                        DownloadRow(
                            row = row,
                            stateWord = stringResource(R.string.mira_downloads_ready),
                            failedWord = failedWord,
                            selecting = selecting,
                            onOpen = { onOpen(row.id) },
                            onToggle = { onToggleSelect(row.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    row: MiraDownloadRow,
    stateWord: String?,
    failedWord: String,
    selecting: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    // A title with a hole in it says so in red, on the row itself, and never pretends to be done.
    val word = if (row.failed && failedWord.isNotBlank()) failedWord else stateWord
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (selecting) onToggle() else onOpen() },
                onLongClick = onToggle,
            )
            .padding(horizontal = MiraSpace.Screen, vertical = MiraScale.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.failed) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(72.dp)
                    .clip(MiraShape.Pill)
                    .background(MiraColors.Crimson)
            )
            Spacer(Modifier.width(10.dp))
        }
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 72.dp)
                .clip(MiraShape.Poster)
                .background(MiraColors.Graphite)
        ) {
            if (!row.poster.isNullOrBlank()) {
                AsyncImage(
                    model = row.poster,
                    contentDescription = row.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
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
            Spacer(Modifier.height(3.dp))
            // The size line mixes an Arabic state word with Latin and digits, so the detail is
            // isolated: without it the bidi run reorders "1080p", the number and the unit.
            val detail = "\u2066" + row.detail + "\u2069"
            MiraText(
                text = if (word == null) detail else word + " · " + detail,
                style = MiraType.Meta,
                color = if (row.failed) MiraColors.Crimson else MiraToken.textSecondary,
                maxLines = 1,
            )
            if (row.progress != null) {
                Spacer(Modifier.height(8.dp))
                MiraProgressBar(fraction = row.progress)
            }
        }
        if (selecting) {
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (row.selected) MiraColors.Ivory else MiraColors.Graphite)
                    .border(1.dp, MiraToken.borderStrong, CircleShape)
            )
        }
    }
}

/** Page 27's empty state: the dashed mark and the line, nothing that pretends to be an action. */
@Composable
private fun Empty(emptyTitle: String, emptyBody: String, action: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MiraScale.s5)
            .padding(top = 34.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .drawBehind {
                    drawRoundRect(
                        color = MiraToken.borderStrong,
                        style = Stroke(
                            width = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        ),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(w * 0.29f, h * 0.21f)
                            lineTo(w * 0.71f, h * 0.21f)
                            lineTo(w * 0.71f, h * 0.82f)
                            lineTo(w * 0.50f, h * 0.65f)
                            lineTo(w * 0.29f, h * 0.82f)
                            close()
                        }
                        drawPath(
                            path = path,
                            color = MiraToken.textSecondary,
                            style = Stroke(width = 2f)
                        )
                    }
            )
        }
        MiraText(
            text = emptyTitle,
            style = MiraType.HeroSmall,
            modifier = Modifier.padding(top = MiraScale.s5)
        )
        MiraText(
            text = emptyBody,
            style = MiraType.Body,
            color = MiraToken.textSecondary,
            modifier = Modifier.padding(top = MiraScale.s3)
        )
        if (action != null) {
            MiraPillButton(
                text = stringResource(R.string.mira_downloads_empty_action),
                onClick = action,
                modifier = Modifier.padding(top = MiraScale.s4),
            )
        }
    }
}
