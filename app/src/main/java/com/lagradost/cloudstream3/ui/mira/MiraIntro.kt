/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.mira.app.R

/**
 * The intro, pages 12 to 14 of the identity, built from code as the document asks, on its timeline:
 * black at 0.00, a thin red line at 0.20, the line opens to the ticket's length by 0.50, the ticket
 * holds at 0.90, from 1.20 to 1.80 the ticket slides left while the word enters from the right, the
 * full logo holds from 1.80 and fades by 2.80, and at about 3.2 seconds the tagline and the one
 * button appear.
 */
/**
 * The intro, pages 12 to 14 of the identity: the wordmark, the tagline and the one way in, all
 * present from the first frame.
 *
 * It used to run a 3.2 second animation first: the ticket drew itself, slid away, and only then
 * did the copy and the button exist. That is a launch the user cannot skip and a button that is
 * not there when the finger arrives, so the mark is now simply drawn, and it fades in over the
 * one duration the identity allows for a hero.
 */
@Composable
fun MiraIntro(onStart: () -> Unit) {
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(durationMillis = MiraMotion.Hero, easing = MiraMotion.EnterEase))
    }

    Box(
        modifier = Modifier.fillMaxSize().background(MiraColors.Obsidian),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = MiraSpace.Screen)
                .graphicsLayer { alpha = fade.value },
        ) {
            MiraText(
                text = stringResource(R.string.mira_intro_word),
                style = MiraTypeTokens.Display,
                maxLines = 1,
            )
            Spacer(Modifier.height(MiraScale.s5))
            MiraText(
                text = stringResource(R.string.mira_intro_tagline),
                style = MiraType.Body,
            )
            Spacer(Modifier.height(MiraScale.s6))
            MiraPillButton(
                text = stringResource(R.string.mira_intro_start),
                onClick = onStart,
                filled = true,
            )
        }
    }
}
