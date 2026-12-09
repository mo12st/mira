/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mira.app.R

/**
 * The intro, pages 12 to 14 of the identity, built from code as the document asks, on its timeline:
 * black at 0.00, a thin red line at 0.20, the line opens to the ticket's length by 0.50, the ticket
 * holds at 0.90, from 1.20 to 1.80 the ticket slides left while the word enters from the right, the
 * full logo holds from 1.80 and fades by 2.80, and at about 3.2 seconds the tagline and the one
 * button appear.
 */
private const val IntroSeconds = 3.2f

@Composable
fun MiraIntro(onStart: () -> Unit) {
    val run = remember { Animatable(0f) }
    var showCopy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        run.animateTo(1f, tween(durationMillis = (IntroSeconds * 1000).toInt(), easing = LinearEasing))
        showCopy = true
    }

    val t = run.value * IntroSeconds

    // 0.20 the line appears, 0.50 it has opened to the ticket's length, 0.90 the ticket is complete.
    val lineAlpha = if (t >= 0.20f) 1f else 0f
    val open = ((t - 0.20f) / 0.30f).coerceIn(0f, 1f)
    val height = ((t - 0.50f) / 0.40f).coerceIn(0f, 1f)
    // 1.20 to 1.80 the ticket slides left and the word comes in from the right.
    val slide = ((t - 1.20f) / 0.60f).coerceIn(0f, 1f)
    val wordAlpha = ((t - 1.25f) / 0.55f).coerceIn(0f, 1f)
    // 1.80 to 3.20 the full logo stands and then fades.
    val logoAlpha = 1f - ((t - 2.80f) / 0.40f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier.fillMaxSize().background(MiraColors.Obsidian),
        contentAlignment = Alignment.Center,
    ) {
        if (!showCopy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer { alpha = logoAlpha },
            ) {
                Ticket(
                    widthFraction = open,
                    heightFraction = height,
                    alpha = lineAlpha,
                    height = 46.dp,
                    modifier = Modifier.offset(x = (-24 * slide).dp),
                )
                if (wordAlpha > 0f) {
                    Spacer(Modifier.width((16 * slide).dp))
                    MiraText(
                        text = stringResource(R.string.mira_intro_word),
                        style = MiraType.HeroTitle,
                        modifier = Modifier
                            .offset(x = (40 * (1f - slide)).dp)
                            .graphicsLayer { alpha = wordAlpha },
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = MiraSpace.Screen),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The ticket is retired as the logo, so the intro shows the word alone. The
                    // size and maxLines keep it one line on a narrow screen instead of splitting
                    // it into "MI" and "RA".
                    MiraText(
                        text = stringResource(R.string.mira_intro_word),
                        style = MiraType.HeroTitle,
                        maxLines = 1,
                        fontSize = 56.sp,
                    )
                }
                Spacer(Modifier.height(24.dp))
                MiraText(
                    text = stringResource(R.string.mira_intro_tagline),
                    style = MiraType.Body,
                )
                Spacer(Modifier.height(40.dp))
                MiraPillButton(
                    text = stringResource(R.string.mira_intro_start),
                    onClick = onStart,
                    filled = true,
                )
            }
        }
    }
}

/**
 * The ticket itself: a rounded rectangle whose corner radius is 0.198 of its height, with a circular
 * bite of 0.206 of its height on the middle of each short side. The same numbers as the app icon,
 * so the splash draws the identical shape.
 */
@Composable
fun Ticket(
    widthFraction: Float,
    heightFraction: Float,
    alpha: Float,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
) {
    val fullWidth = height * 1.635f
    val drawnWidth = (fullWidth.value * widthFraction.coerceIn(0f, 1f)).dp
    val drawnHeight = (2f + (height.value - 2f) * heightFraction.coerceIn(0f, 1f)).dp

    Canvas(
        modifier = modifier
            .size(width = if (drawnWidth.value < 1f) 1.dp else drawnWidth, height = drawnHeight)
            .graphicsLayer { this.alpha = alpha }
    ) {
        val w = size.width
        val h = size.height
        val corner = h * 0.198f
        val bite = h * 0.206f
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = w,
                    bottom = h,
                    cornerRadius = CornerRadius(corner, corner),
                )
            )
        }
        drawPath(path, MiraColors.Red)
        // the bites are the background colour, so the ticket reads as the mark at any size
        drawCircle(MiraColors.Obsidian, radius = bite, center = Offset(0f, h / 2f))
        drawCircle(MiraColors.Obsidian, radius = bite, center = Offset(w, h / 2f))
    }
}
