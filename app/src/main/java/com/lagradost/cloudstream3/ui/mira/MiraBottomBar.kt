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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateBottomPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The bar, per the UI concept: four tabs, one line set on a 24px grid with a 1.75 stroke, the
 * active label in Ivory over a 2px Signal underline, the inactive label in Secondary. No pill,
 * no fill, no red beyond the signal rule.
 *
 * 64dp is the resting height, not a cap: the bar grows with a larger system font scale instead of
 * clipping a label's descenders against its edge. The system navigation inset is part of the bar:
 * the host view is wrap_content, so the bar is exactly its content plus that inset and nothing
 * draws under the system buttons.
 */
private fun barPath(data: String): Path = PathParser().parsePathString(data).toPath()

private fun DrawScope.mark(data: String, color: Color) {
    drawPath(
        barPath(data),
        color,
        style = Stroke(width = 1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/** One icon set, four marks, same grid and weight. */
private fun DrawScope.barMark(index: Int, tint: Color) {
    when (index) {
        0 -> {
            // home: roof over an open body
            mark("M3.9,11.3 L12,4.4 L20.1,11.3", tint)
            mark("M6.4,10.2 V19.6 H17.6 V10.2", tint)
        }
        1 -> {
            // search: a lens and its handle
            drawCircle(color = tint, radius = 6.6f, center = Offset(10.6f, 10.6f), style = Stroke(width = 1.75f))
            mark("M15.4,15.4 L19.6,19.6", tint)
        }
        2 -> {
            // library: a bookmark
            mark("M6.6,4.4 H17.4 V19.6 L12,15.4 L6.6,19.6 Z", tint)
        }
        else -> {
            // you: a head and shoulders
            drawCircle(color = tint, radius = 3.6f, center = Offset(12f, 8.4f), style = Stroke(width = 1.75f))
            mark("M5.4,19.6 C6.2,16.2 9.0,14.4 12.0,14.4 C15.0,14.4 17.8,16.2 18.6,19.6", tint)
        }
    }
}

@Composable
private fun BarTab(
    modifier: Modifier,
    index: Int,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(vertical = MiraScale.s1),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val s = size.minDimension / 24f
            scale(s, s, pivot = Offset.Zero) {
                barMark(index, if (active) MiraToken.textPrimary else MiraToken.textSecondary)
            }
        }
        Spacer(Modifier.height(MiraScale.s1))
        Column(
            modifier = Modifier.width(IntrinsicSize.Max),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MiraText(
                text = label,
                style = MiraTypeTokens.Tab,
                color = if (active) MiraToken.textPrimary else MiraToken.textSecondary,
                maxLines = 1,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 0.sp,
            )
            Spacer(Modifier.height(MiraScale.s1))
            // The underline: the label's own width, never the tab's. Signal, per the concept,
            // so the selected tab reads as the one red mark in the bar and never as a white
            // block of type.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(if (active) MiraToken.signal else Color.Transparent)
            )
        }
    }
}

/**
 * @param items menu id to label, in menu order
 * @param selected the menu id that is showing
 */
@Composable
fun MiraBottomBar(
    items: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
    bottomInset: Dp? = null,
) {
    // The system navigation bar sits over this view on an edge-to-edge window, so the bar has to
    // keep its own room above it. Ask Compose first; when this view reports nothing, which it
    // does on some phones, fall back to the platform's own navigation bar height rather than
    // letting the labels run under the system buttons.
    val context = LocalContext.current
    val composeInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    val systemInset = remember(context) {
        val id = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        if (id > 0) with(density) { context.resources.getDimensionPixelSize(id).toDp() } else 0.dp
    }
    val inset = bottomInset ?: if (composeInset > 0.dp) composeInset else systemInset
    Column(modifier = Modifier.fillMaxWidth().background(MiraToken.bgSurface)) {
        // the bar's top edge, one hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MiraToken.borderSubtle)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MiraScale.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                BarTab(
                    modifier = Modifier.weight(1f),
                    index = index,
                    label = item.second,
                    active = item.first == selected,
                    onClick = { onSelect(item.first) },
                )
            }
        }
        Spacer(Modifier.height(MiraScale.s2))
        Spacer(Modifier.height(inset.coerceAtLeast(0.dp)))
    }
}
