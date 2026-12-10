/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream3.CloudStreamApp
import com.mira.app.R

/**
 * Who the data on the screens comes from.
 *
 * TMDB's API terms ask for three things that are all satisfied here and nowhere else in the app:
 * their logo, their notice in the wording their FAQ gives, and both of them less prominent than
 * the name that describes the app. So the mark is the approved short logo at [LOGO_HEIGHT_DP]dp,
 * below this page's own title and smaller than every heading on the screen, and the notice sits
 * under it as written, untranslated, because it is a term of use and not a sentence of ours.
 *
 * The row that opens this page is on Settings itself rather than behind another screen: their
 * terms ask for an About or Credits section, and a person should reach it in one tap.
 */
private val LOGO_HEIGHT_DP = 16.dp

@Composable
fun MiraCreditsPage(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MiraScale.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(MiraScale.s3)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onBack)
                .padding(vertical = MiraScale.s4),
        ) {
            MiraText(text = stringResource(R.string.credits_back), style = MiraType.Label)
        }

        MiraText(text = stringResource(R.string.credits_title), style = MiraType.Section)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MiraScale.s3),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s2)
        ) {
            MiraText(
                text = stringResource(R.string.credits_tmdb_heading),
                style = MiraType.Label
            )
            Image(
                painter = painterResource(R.drawable.tmdb_blue_short),
                contentDescription = null,
                modifier = Modifier.height(LOGO_HEIGHT_DP)
            )
            MiraText(
                text = stringResource(R.string.credits_tmdb_notice),
                style = MiraType.Meta,
                color = MiraToken.textSecondary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MiraScale.s3),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s2)
        ) {
            MiraText(
                text = stringResource(R.string.credits_app_heading),
                style = MiraType.Label
            )
            MiraText(
                text = stringResource(R.string.credits_cloudstream),
                style = MiraType.Meta,
                color = MiraToken.textSecondary
            )
            MiraText(
                text = "github.com/mo12st/mira",
                style = MiraType.Meta,
                modifier = Modifier.clickable {
                    CloudStreamApp.openBrowser("https://github.com/mo12st/mira")
                }
            )
        }
    }
}
