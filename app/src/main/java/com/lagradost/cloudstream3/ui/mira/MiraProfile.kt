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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lagradost.cloudstream3.SearchResponse
import com.mivo.app.R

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
 * أنت, per page 25: the account block, three plain-number stats, what is part-watched, then the
 * rows, and the way in or out of the account last.
 *
 * The account block is the Google account and nothing else. There is no free-text name: a name
 * typed here would be overwritten by the next sign-in, so the screen shows the name Google holds,
 * and when there is no account it says so and offers the way in instead of an empty field.
 */
@Composable
fun MiraProfile(
    /** The signed-in account's name, or null when nobody is signed in. */
    name: String?,
    email: String?,
    photo: String?,
    signedIn: Boolean,
    onSignIn: (() -> Unit)? = null,
    onLogOut: (() -> Unit)? = null,
    rows: List<MiraProfileRow>,
    stats: List<MiraProfileStat> = emptyList(),
    continueWatching: List<SearchResponse> = emptyList(),
    onOpenContinue: ((SearchResponse) -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
            .verticalScroll(rememberScrollState())
    ) {
        Column(modifier = Modifier.padding(horizontal = MiraSpace.Screen)) {
            Spacer(Modifier.height(MiraScale.s6))

            MiraText(text = stringResource(R.string.mira_profile_title), style = MiraType.Screen)

            Spacer(Modifier.height(MiraScale.s5))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(if (signedIn) MiraColors.Crimson else MiraColors.Graphite),
                    contentAlignment = Alignment.Center,
                ) {
                    if (signedIn && !photo.isNullOrBlank()) {
                        AsyncImage(
                            model = photo,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (signedIn) {
                        MiraText(
                            text = (name ?: email).orEmpty().trim().take(1),
                            style = MiraType.HeroSmall,
                            color = MiraColors.Ivory,
                        )
                    }
                }
                Spacer(Modifier.width(MiraScale.s3))
                Column(modifier = Modifier.weight(1f)) {
                    if (signedIn) {
                        MiraText(
                            text = name ?: email.orEmpty(),
                            style = MiraType.Section,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (name != null && !email.isNullOrBlank()) {
                            MiraText(
                                text = email,
                                style = MiraType.Meta,
                                color = MiraToken.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = MiraScale.s1),
                            )
                        }
                    } else {
                        MiraText(
                            text = stringResource(R.string.mira_profile_signed_out_title),
                            style = MiraType.Section,
                        )
                        MiraText(
                            text = stringResource(R.string.mira_profile_signed_out_body),
                            style = MiraType.Meta,
                            color = MiraToken.textSecondary,
                            modifier = Modifier.padding(top = MiraScale.s1),
                        )
                    }
                }
            }

            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(MiraScale.s4))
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
                    top = MiraScale.s5,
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
                Spacer(Modifier.width(MiraScale.s3))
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

        Spacer(Modifier.height(MiraScale.s5))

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
                    ChevronMark(MiraColors.Muted)
                }
            }

            Spacer(Modifier.height(MiraScale.s5))

            // The way in when there is no account, the way out when there is one. Never both, and
            // never a button that does nothing.
            if (signedIn && onLogOut != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(MiraShape.Pill)
                        .border(1.dp, MiraToken.borderStrong, MiraShape.Pill)
                        .clickable(onClick = onLogOut),
                    contentAlignment = Alignment.Center,
                ) {
                    MiraText(
                        text = stringResource(R.string.mira_you_logout),
                        style = MiraType.Button,
                        color = MiraColors.Ivory,
                    )
                }
            } else if (!signedIn && onSignIn != null) {
                MiraPillButton(
                    text = stringResource(R.string.mira_sync_sign_in),
                    onClick = onSignIn,
                    modifier = Modifier.fillMaxWidth(),
                    filled = true,
                )
            }
        }

        Spacer(Modifier.height(MiraSpace.Bottom))
    }
}

/** A chevron drawn rather than typed: the "‹" character does not mirror with the layout. */
@Composable
private fun ChevronMark(tint: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.Canvas(
        modifier = Modifier.size(16.dp)
    ) {
        // Same grid as every other mark in the app: drawn on a 24 unit space and scaled to the
        // box, with a 1.75 stroke. At a flat 1.5dp on a 16dp box this chevron read heavier than
        // the library's marks beside it.
        val scale = size.minDimension / 24f
        val stroke = 1.75f * scale
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(15f * scale, 6f * scale),
            end = androidx.compose.ui.geometry.Offset(9f * scale, 12f * scale),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(9f * scale, 12f * scale),
            end = androidx.compose.ui.geometry.Offset(15f * scale, 18f * scale),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}
