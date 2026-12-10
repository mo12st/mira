/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mira.app.R

/** One media type the person can ask to see, with the words a person would use for it. */
data class MiraMediaOption(
    val id: String,
    val label: String,
    val description: String,
    val checked: Boolean,
)

/**
 * First-run preferred-media step: real names and a plain line of explanation per type instead of
 * enum names, multi-select, and both buttons always reachable.
 */
@Composable
fun MiraSetupMedia(
    options: List<MiraMediaOption>,
    onToggle: (String) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
            .padding(horizontal = MiraScale.s5),
    ) {
        Spacer(Modifier.height(24.dp))
        MiraText(
            text = stringResource(R.string.setup_media_title),
            style = MiraType.Screen,
            color = MiraColors.Ivory,
        )
        Spacer(Modifier.height(4.dp))
        MiraText(
            text = stringResource(R.string.setup_media_subtitle),
            style = MiraType.Body,
            color = MiraColors.Muted,
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(options) { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(option.id) }
                        .padding(vertical = MiraScale.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(
                                if (option.checked) MiraColors.Ivory else MiraColors.Graphite,
                                MiraShape.Pill,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (option.checked) {
                            Icon(
                                painter = painterResource(R.drawable.ic_set_check),
                                contentDescription = null,
                                tint = MiraColors.Obsidian,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        MiraText(option.label, style = MiraType.RowTitle, color = MiraColors.Ivory)
                        Spacer(Modifier.height(2.dp))
                        MiraText(
                            option.description,
                            style = MiraType.Label,
                            color = MiraColors.Muted,
                            letterSpacing = 1.68.sp,
                        )
                    }
                }
            }
        }

        // The background provider install says where it is, and nothing else.
        MiraBootstrapLine()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MiraScale.s4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(MiraToken.interactivePrimary, MiraShape.Pill)
                    .clickable { onNext() }
                    .padding(vertical = MiraScale.s4),
                contentAlignment = Alignment.Center,
            ) {
                MiraText(
                    text = stringResource(R.string.setup_next),
                    style = MiraType.Button,
                    color = MiraToken.textOnIvory,
                )
            }
            Box(
                modifier = Modifier
                    .background(MiraColors.Graphite, MiraShape.Pill)
                    .clickable { onBack() }
                    .padding(horizontal = MiraScale.s5, vertical = MiraScale.s4),
                contentAlignment = Alignment.Center,
            ) {
                MiraText(
                    text = stringResource(R.string.setup_back),
                    style = MiraType.Button,
                    color = MiraColors.Ivory,
                )
            }
        }
    }
}
