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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.mivo.app.R
import com.mivo.shared.viewmodels.Repository
import com.lagradost.cloudstream3.plugins.MiraRepoSwitch
import com.lagradost.cloudstream3.plugins.PluginManager

/**
 * Extensions, as one list of repositories with one switch each.
 *
 * The count on a row is what is installed from that repository. A row that is off reads as the
 * user's own decision, not as a fault: no red, no warning, and the row says that turning it back
 * on needs no download. The note at the bottom is the plainest text on the screen on purpose.
 */
@Composable
fun MiraExtensions(
    repositories: List<Repository>,
    onAdd: () -> Unit,
) {
    var generation by remember { mutableIntStateOf(0) }
    val installed = remember(generation) { PluginManager.getPluginsOnline().toList() }
    // The switch belongs to the row, not to the url. Storage is keyed by url because that is what
    // the plugin filter needs, but a control that two rows can share is a control that lies about
    // which row it belongs to, so each row keeps its own state here.
    val switches = remember {
        mutableStateMapOf<String, Boolean>().apply {
            repositories.forEach { put(it.uuid.toString(), MiraRepoSwitch.isEnabled(it.info.url)) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraToken.bgCanvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MiraScale.ScreenMargin, vertical = MiraScale.s4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MiraText(text = stringResource(R.string.extensions), style = MiraType.Section)
            MiraText(
                text = stringResource(R.string.add_repository),
                style = MiraType.Label,
                modifier = Modifier
                    .clickable(onClick = onAdd)
                    .padding(horizontal = MiraScale.s3, vertical = MiraScale.s2),
            )
        }

        // The warning sits under the header rather than at the end of the list: a note at the
        // bottom of six repositories is a note nobody reads.
        MiraText(
            text = stringResource(R.string.mira_extensions_note),
            style = MiraType.Meta,
            color = MiraToken.textSecondary,
            modifier = Modifier.padding(
                start = MiraScale.ScreenMargin,
                end = MiraScale.ScreenMargin,
                bottom = MiraScale.s4,
            ),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = MiraScale.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(MiraScale.s1),
        ) {
            items(repositories, key = { it.uuid.toString() }) { repository ->
                RepositoryRow(
                    repository = repository,
                    // Read here, in the parent, so the row is recomposed when the switch changes.
                    // Read inside the row it would keep the value it was first composed with:
                    // the switch's own state is not a snapshot value Compose can observe.
                    on = switches[repository.uuid.toString()]
                        ?: MiraRepoSwitch.isEnabled(repository.info.url),
                    installed = installed.count { plugin ->
                        plugin.filePath.contains(
                            "/" + PluginManager.getPluginSanitizedFileName(repository.info.url) + "/"
                        )
                    },
                    onChange = { on ->
                        switches[repository.uuid.toString()] = on
                        generation++
                    },
                )
            }
        }
    }
}

/**
 * How many extensions are installed from this repository, in Arabic agreement.
 *
 * Android's plurals cannot be trusted here: the device resolves to arz, which is not a CLDR
 * locale, so the quantity rule that comes back is the generic one and four extensions read as
 * "٤ إضافة" instead of "٤ إضافات". The rule is written out instead: zero, one, two, three to ten,
 * and eleven up each take their own form, and the noun agrees with the number.
 */
@Composable
private fun installedText(count: Int): String = when {
    count == 0 -> stringResource(R.string.mira_ext_installed_zero)
    count == 1 -> stringResource(R.string.mira_ext_installed_one)
    count == 2 -> stringResource(R.string.mira_ext_installed_two)
    count in 3..10 -> stringResource(R.string.mira_ext_installed_few, count)
    else -> stringResource(R.string.mira_ext_installed_many, count)
}

@Composable
private fun RepositoryRow(
    repository: Repository,
    installed: Int,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiraToken.bgSurface)
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MiraScale.s3),
    ) {
        Column(modifier = Modifier.fillMaxWidth(0.78f)) {
            MiraText(text = repository.info.name, style = MiraType.Label)
            MiraText(
                text = installedText(installed),
                style = MiraType.Meta,
                color = MiraToken.textTertiary,
            )
            if (!on) {
                MiraText(
                    text = stringResource(R.string.mira_extensions_off_hint),
                    style = MiraType.Meta,
                    color = MiraToken.textSecondary,
                )
            }
        }
        Switch(
            checked = on,
            onCheckedChange = { checked ->
                MiraRepoSwitch.set(repository.info.url, checked)
                onChange(checked)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MiraColors.Obsidian,
                checkedTrackColor = MiraToken.interactivePrimary,
                uncheckedThumbColor = MiraColors.Ivory,
                uncheckedTrackColor = MiraColors.Line,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
