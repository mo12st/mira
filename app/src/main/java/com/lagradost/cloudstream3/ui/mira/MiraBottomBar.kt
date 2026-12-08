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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The bar: a graphite pill floating clear of the bottom edge, with one red-tinted pill behind the
 * active mark. Marks are drawn on a 24dp grid with a 20dp live area, one 1.5dp stroke, round caps
 * and joins; the circle overshoots by 0.2dp so it sits optically level with the squares.
 *
 * Type: 12sp sentence case, Manrope for Latin and Tajawal for Arabic, no tracking in either (tracked
 * capitals cannot fit four tabs at the 12sp floor: DOWNLOADS measures 80dp against 70dp usable).
 *
 * States: inactive #A8A3A6 on graphite 6.54:1, active mark MIRA red on the 18 percent pill 3.61:1
 * which clears the 3:1 mark minimum, active label ivory 14.10:1.
 */
private val BarIdle = Color(0xFFA8A3A6)
private val BarHairline = MiraColors.Ivory.copy(alpha = 0.10f)

private fun barPath(data: String): Path = PathParser().parsePathString(data).toPath()

private fun DrawScope.mark(data: String, color: Color) {
    drawPath(
        barPath(data),
        color,
        style = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
            // discover: a compass, ring and needle
            drawCircle(color = tint, radius = 8.2f, center = Offset(12f, 12f), style = Stroke(width = 1.5f))
            mark("M15.1,8.9 L13.2,13.2 L8.9,15.1 L10.8,10.8 Z", tint)
        }
        2 -> {
            // library: a bookmark
            mark("M6.6,4.4 H17.4 V19.6 L12,15.4 L6.6,19.6 Z", tint)
        }
        else -> {
            // downloads: an arrow into a tray
            mark("M12,4.4 V14.2", tint)
            mark("M8.4,10.6 L12,14.2 L15.6,10.6", tint)
            mark("M4.8,16.6 V19.6 H19.2 V16.6", tint)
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
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (active) MiraColors.Red.copy(alpha = 0.18f) else Color.Transparent)
                )
                Canvas(modifier = Modifier.size(24.dp)) {
                    val s = size.minDimension / 24f
                    scale(s, s, pivot = Offset.Zero) {
                        barMark(index, if (active) MiraColors.Red else BarIdle)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            MiraText(
                text = label,
                style = MiraType.Label,
                color = if (active) MiraColors.Ivory else BarIdle,
                maxLines = 1,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 0.sp,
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
    bottomInset: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
) {
    Column(modifier = Modifier.fillMaxWidth().background(MiraColors.Obsidian)) {
        // the content column ends at this view's top, so the air above the pill belongs here:
        // 16dp, the same measure as the side margins
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(50))
                .background(MiraColors.Graphite)
                .border(1.dp, BarHairline, RoundedCornerShape(50))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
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
        Spacer(Modifier.height(12.dp))
        // the system navigation area stays screen colour, so the pill keeps its margin
        Spacer(Modifier.height(bottomInset.coerceAtLeast(0.dp)))
    }
}
