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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.SearchResponse
import com.mira.app.R

/** A row in the list under the stats. */
data class MiraProfileRow(
    val title: String,
    val onClick: () -> Unit,
)

/** One stat tile: a plain number with its label under it, never a badge. */
data class MiraProfileStat(
    val value: String,
    val label: String,
)

/**
 * أنت, per page 25: the profile block, three plain-number stats, what is part-watched, then the
 * rows, and the way out of the account last and secondary. Red is the avatar's own circle and
 * nothing else on the page.
 */
@Composable
fun MiraProfile(
    name: String,
    onNameChange: (String) -> Unit,
    rows: List<MiraProfileRow>,
    hint: String,
    stats: List<MiraProfileStat> = emptyList(),
    continueWatching: List<SearchResponse> = emptyList(),
    onOpenContinue: ((SearchResponse) -> Unit)? = null,
    onLogOut: (() -> Unit)? = null,
    /** Quiet, not invisible, when there is no session to end. */
    logOutEnabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
            .verticalScroll(rememberScrollState())
    ) {
        Column(modifier = Modifier.padding(horizontal = MiraSpace.Screen)) {
            Spacer(Modifier.height(MiraSpace.Block))

            MiraText(text = stringResource(R.string.mira_profile_title), style = MiraType.Screen)

            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MiraColors.Crimson),
                    contentAlignment = Alignment.Center,
                ) {
                    MiraText(
                        text = name.trim().take(1).ifBlank {
                            stringResource(R.string.mira_you_initial)
                        },
                        style = MiraType.HeroSmall,
                        color = MiraColors.Ivory,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = name,
                        onValueChange = onNameChange,
                        singleLine = true,
                        textStyle = MiraType.Section.forScript(name).copy(
                            color = MiraColors.Ivory,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (name.isBlank()) {
                        MiraText(
                            text = hint,
                            style = MiraType.Meta,
                            color = MiraToken.textSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)) {
                    stats.forEach { stat ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MiraShape.Card)
                                .background(MiraColors.Graphite)
                                .padding(horizontal = MiraScale.s3, vertical = MiraScale.s4),
                        ) {
                            MiraText(text = stat.value, style = MiraType.Section)
                            MiraText(
                                text = stat.label,
                                style = MiraType.Meta,
                                color = MiraToken.textSecondary,
                                modifier = Modifier.padding(top = MiraScale.s1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        val nextUp = continueWatching.firstOrNull()
        if (nextUp != null) {
            // Page 24 and 25: one part-watched title, poster then the two lines. Not a rail.
            MiraText(
                text = stringResource(R.string.mira_you_continue),
                style = MiraType.Section,
                modifier = Modifier.padding(
                    start = MiraSpace.Screen,
                    end = MiraSpace.Screen,
                    top = 22.dp,
                    bottom = MiraScale.s3
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onOpenContinue != null) {
                            Modifier.clickable { onOpenContinue(nextUp) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = MiraSpace.Screen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiraPoster(
                    item = nextUp,
                    modifier = Modifier.size(width = 56.dp, height = 84.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    MiraText(
                        text = nextUp.name,
                        style = MiraType.RowTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiraText(
                        text = stringResource(R.string.mira_you_continue_meta),
                        style = MiraType.Meta,
                        color = MiraToken.textSecondary,
                        modifier = Modifier.padding(top = MiraScale.s1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Column(modifier = Modifier.padding(horizontal = MiraSpace.Screen)) {
            rows.forEach { row ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MiraColors.Line)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = row.onClick)
                        .padding(vertical = MiraScale.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiraText(
                        text = row.title,
                        style = MiraType.RowTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    MiraText(text = "‹", style = MiraType.RowTitle, color = MiraColors.Muted)
                }
            }

            if (onLogOut != null) {
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(MiraShape.Pill)
                        .border(
                            1.dp,
                            if (logOutEnabled) MiraToken.borderStrong else MiraColors.Line,
                            MiraShape.Pill
                        )
                        .then(
                            if (logOutEnabled) Modifier.clickable(onClick = onLogOut) else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    MiraText(
                        text = stringResource(R.string.mira_you_logout),
                        style = MiraType.Button,
                        color = if (logOutEnabled) MiraColors.Ivory else MiraColors.Muted,
                    )
                }
            }
        }

        Spacer(Modifier.height(MiraSpace.Bottom))
    }
}
