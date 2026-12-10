/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What a person sees when a source hands the player something it cannot play. It says what
 * happened in one plain line and puts the way out in the same place the primary action sits on
 * every other page, instead of dropping them back where they started with nothing said.
 */
@Composable
fun MiraPlaybackError(
    title: String,
    body: String,
    sourcesLabel: String,
    onSources: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas)
            .padding(horizontal = MiraScale.ScreenMargin)
            .padding(top = MiraScale.s6, bottom = MiraScale.s4)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s3)
        ) {
            MiraText(
                text = title,
                style = MiraTypeTokens.Heading.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    textDirection = TextDirection.Rtl,
                    textAlign = TextAlign.Right,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            MiraText(
                text = body,
                style = MiraTypeTokens.Body.copy(
                    textDirection = TextDirection.Rtl,
                    textAlign = TextAlign.Right,
                ),
                color = MiraToken.textSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        MiraPillButton(
            text = sourcesLabel,
            onClick = onSources,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
        )
    }
}
