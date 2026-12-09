/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira.player

import android.app.Dialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mira.app.R
import com.lagradost.cloudstream3.ui.mira.MiraRadius
import com.lagradost.cloudstream3.ui.mira.MiraScale
import com.lagradost.cloudstream3.ui.mira.MiraText
import com.lagradost.cloudstream3.ui.mira.MiraToken
import com.lagradost.cloudstream3.ui.mira.MiraTypeTokens
import java.util.Locale
import kotlin.math.abs

/**
 * Playback speed, in a MIRA sheet instead of the stock Material dialog.
 *
 * The list is the same set the stock dialog offers; what changes is that it is drawn from the token
 * files, that the current speed is marked, and that a tap closes the sheet, because a speed is a
 * single choice and there is nothing else to do here.
 */
object MiraSpeedSheet {
    private val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

    fun show(
        context: Context,
        currentSpeed: Float,
        onSpeedSelected: (Float) -> Unit,
        onDismiss: () -> Unit = {},
    ): Dialog = showMiraSheet(context, onDismiss) { close ->
        MiraSpeedSheetContent(
            currentSpeed = currentSpeed,
            onSpeedSelected = onSpeedSelected,
            close = close
        )
    }

    @Composable
    private fun MiraSpeedSheetContent(
        currentSpeed: Float,
        onSpeedSelected: (Float) -> Unit,
        close: () -> Unit,
    ) {
        val context = LocalContext.current

        MiraSheetChrome {
            MiraText(
                text = context.getString(R.string.mira_speed_title),
                style = MiraTypeTokens.Section,
                modifier = Modifier.padding(horizontal = MiraScale.s5)
            )
            Spacer(Modifier.height(MiraScale.s3))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .padding(horizontal = MiraScale.s3)
            ) {
                items(SPEEDS) { speed ->
                    val selected = abs(speed - currentSpeed) < 0.001f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp)
                            .clip(RoundedCornerShape(MiraRadius.Input))
                            .background(if (selected) MiraToken.bgSurface2 else Color.Transparent)
                            .clickable {
                                onSpeedSelected(speed)
                                close()
                            }
                            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s3),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiraText(
                            text = formatSpeed(speed),
                            style = MiraTypeTokens.List,
                            color = MiraToken.textPrimary
                        )
                        Spacer(Modifier.weight(1f))
                        if (selected) {
                            MiraText(
                                text = "✓",
                                style = MiraTypeTokens.List,
                                color = MiraToken.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatSpeed(speed: Float): String {
    val number = if (abs(speed - speed.toInt().toFloat()) < 0.001f) {
        String.format(Locale.US, "%d", speed.toInt())
    } else {
        String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    }
    return "$number×"
}
