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
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.ui.mira.MiraRadius
import com.lagradost.cloudstream3.ui.mira.MiraScale
import com.lagradost.cloudstream3.ui.mira.MiraShape
import com.lagradost.cloudstream3.ui.mira.MiraToken

/**
 * The one way a MIRA player sheet is put on screen.
 *
 * A plain [Dialog] with a transparent window, anchored to the bottom, rather than a Material sheet:
 * the identity files own the colour, the radius and the type, and a Material sheet would arrive with
 * its own. Only the plumbing lives here, so each sheet keeps its own body and the window behaviour
 * cannot drift between them.
 *
 * [content] receives the way to close the sheet, because a sheet that opens something else has to
 * close itself first.
 */
internal fun showMiraSheet(
    context: Context,
    onDismiss: () -> Unit = {},
    content: @Composable (close: () -> Unit) -> Unit,
): Dialog {
    val dialog = Dialog(context)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

    val view = ComposeView(context).apply {
        setContent {
            content { dialog.dismiss() }
        }
    }
    dialog.setContentView(view)

    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setDimAmount(0.6f)
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setGravity(Gravity.BOTTOM)
    }
    dialog.setOnDismissListener { onDismiss() }
    dialog.show()
    return dialog
}

/**
 * The sheet's body: the drag handle, the rounded top and the surface every MIRA sheet shares, so the
 * track chooser and the speed chooser cannot drift into two different-looking sheets.
 */
@Composable
internal fun MiraSheetChrome(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = MiraRadius.Sheet, topEnd = MiraRadius.Sheet))
            .background(MiraToken.bgSurface)
            .navigationBarsPadding()
            .padding(bottom = MiraScale.s4)
    ) {
        Spacer(Modifier.height(MiraScale.s3))
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(MiraShape.Pill)
                .background(MiraToken.borderStrong)
        )
        Spacer(Modifier.height(MiraScale.s4))
        content()
    }
}
