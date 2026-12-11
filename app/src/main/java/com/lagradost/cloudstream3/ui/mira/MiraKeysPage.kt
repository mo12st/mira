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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mivo.app.R
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.utils.MiraKeys

/**
 * The keys the app needs, in one place. Each key is one row: what it is, where the value in use
 * came from, a field to paste a new one, and a way to replace or clear it. Nothing here is sent
 * anywhere but the service the key belongs to, and nothing is written into the app's source.
 */
@Composable
fun MiraKeysPage(onBack: () -> Unit) {
    var generation by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    val source = remember(generation) { MiraKeys.tmdbSource() }
    val stateText = when (source) {
        MiraKeys.Source.User -> stringResource(R.string.keys_state_user)
        MiraKeys.Source.None -> stringResource(R.string.keys_state_none)
    }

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
            MiraText(text = stringResource(R.string.keys_back), style = MiraType.Label)
        }

        MiraText(text = stringResource(R.string.keys_title), style = MiraType.Section)
        MiraText(
            text = stringResource(R.string.keys_intro),
            style = MiraType.Meta,
            color = MiraToken.textSecondary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = MiraScale.s3),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s2)
        ) {
            MiraText(text = stringResource(R.string.keys_tmdb_label), style = MiraType.Label)
            MiraText(
                text = stateText,
                style = MiraType.Meta,
                color = MiraToken.textSecondary
            )
            MiraText(
                text = stringResource(R.string.keys_tmdb_help),
                style = MiraType.Meta,
                color = MiraToken.textSecondary
            )
            // Where the key comes from, in their words and on their page: no instructions of ours
            // in between, and nothing here asks for one unbidden.
            MiraText(
                text = stringResource(R.string.keys_tmdb_get),
                style = MiraType.Meta,
                modifier = Modifier.clickable {
                    CloudStreamApp.openBrowser("https://www.themoviedb.org/settings/api")
                }
            )

            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                textStyle = MiraType.Body.copy(color = MiraToken.textPrimary),
                cursorBrush = SolidColor(MiraToken.textPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MiraToken.bgSurface)
                    .padding(MiraScale.s3),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text(
                            text = stringResource(R.string.keys_tmdb_placeholder),
                            style = MiraType.Body.copy(color = MiraToken.textSecondary)
                        )
                    }
                    inner()
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MiraScale.s3)
            ) {
                MiraText(
                    text = stringResource(
                        if (source == MiraKeys.Source.User) R.string.keys_replace
                        else R.string.keys_save
                    ),
                    style = MiraType.Label,
                    modifier = Modifier
                        .background(MiraToken.bgSurface)
                        .clickable(enabled = draft.isNotBlank()) {
                            MiraKeys.setTmdb(draft)
                            draft = ""
                            generation++
                        }
                        .padding(horizontal = MiraScale.s4, vertical = MiraScale.s3)
                )
                if (source == MiraKeys.Source.User) {
                    MiraText(
                        text = stringResource(R.string.keys_clear),
                        style = MiraType.Label,
                        modifier = Modifier
                            .clickable {
                                MiraKeys.setTmdb(null)
                                draft = ""
                                generation++
                            }
                            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s3)
                    )
                }
            }
        }
    }
}
