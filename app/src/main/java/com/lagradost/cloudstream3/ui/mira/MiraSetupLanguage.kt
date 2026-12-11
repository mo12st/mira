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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mivo.app.R
import com.lagradost.cloudstream3.plugins.MiraPluginBootstrap

/**
 * First-run language step: one searchable list, Arabic at the top and already chosen, and a real
 * choice the moment a row is tapped. The flags stay because they are the fastest way to find a
 * language you read, but the name leads and the row is a full-width target.
 */
/** The first run's provider line: where the background install is, or nothing at all. */
@Composable
fun MiraBootstrapLine() {
    val progress by MiraPluginBootstrap.progress.collectAsState()
    val line = progress ?: return
    MiraText(
        text = stringResource(
            R.string.mira_bootstrap_progress,
            line.installed,
            (line.usedBytes / (1024L * 1024L)).toInt(),
        ),
        style = MiraType.Meta,
        color = MiraColors.Ivory,
        modifier = Modifier.padding(bottom = MiraScale.s2),
    )
}

@Composable
fun MiraSetupLanguage(
    languages: List<Pair<String, String>>,
    selectedTag: String?,
    onSelect: (String) -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    // The language filter is the first text field on the screen, so Android gave it focus and
    // raised the keyboard over the Next button before the user asked for either. The screen takes
    // focus itself instead, and the field only opens the keyboard when it is tapped.
    val rootFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        runCatching { rootFocus.requestFocus() }
        keyboard?.hide()
    }
    val filtered = remember(query, languages) {
        if (query.isBlank()) languages
        else languages.filter { it.first.contains(query, ignoreCase = true) || it.second == query }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
            .focusRequester(rootFocus)
            .focusable()
            .padding(horizontal = MiraScale.s5),
    ) {
        Spacer(Modifier.height(24.dp))
        MiraText(
            text = stringResource(R.string.setup_language_title),
            style = MiraType.Screen,
            color = MiraColors.Ivory,
        )
        Spacer(Modifier.height(4.dp))
        MiraText(
            text = stringResource(R.string.setup_language_subtitle),
            style = MiraType.Body,
            color = MiraColors.Muted,
        )
        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MiraColors.Graphite, MiraShape.Pill)
                .padding(horizontal = MiraScale.s4, vertical = MiraScale.s4),
        ) {
            if (query.isEmpty()) {
                MiraText(
                    text = stringResource(R.string.setup_language_search),
                    style = MiraType.Body,
                    color = MiraColors.Muted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MiraType.Body.merge(TextStyle(color = MiraColors.Ivory)),
                cursorBrush = SolidColor(MiraColors.Red),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(filtered) { (name, tag) ->
                LanguageRow(
                    name = name,
                    selected = tag == selectedTag,
                    onClick = { onSelect(tag) },
                )
            }
        }

        // The providers a first run installs land in the background. The line says where that run
        // is and nothing else: no dialog, no button to press, and the setup goes on under it.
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
                    .clickable {
                        keyboard?.hide()
                        onNext()
                    }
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
                    .clickable { onSkip() }
                    .padding(horizontal = MiraScale.s5, vertical = MiraScale.s4),
                contentAlignment = Alignment.Center,
            ) {
                MiraText(
                    text = stringResource(R.string.setup_skip),
                    style = MiraType.Button,
                    color = MiraColors.Ivory,
                )
            }
        }
    }
}

@Composable
private fun LanguageRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = MiraScale.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiraText(
            text = name,
            style = MiraType.RowTitle,
            color = MiraColors.Ivory,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_set_check),
                contentDescription = null,
                tint = MiraColors.Ivory,
                modifier = Modifier.padding(start = MiraScale.s2),
            )
        }
    }
}
