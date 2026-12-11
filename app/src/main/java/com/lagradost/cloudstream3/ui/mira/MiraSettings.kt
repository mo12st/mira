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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mivo.app.R

/** One destination behind a settings group. */
data class MiraSettingGroup(
    val title: String,
    val description: String,
    val glyph: Int,
    val onClick: () -> Unit,
)

/**
 * The settings screen from the identity: one page of groups, the appearance group open so the
 * common choices are one tap away, everything else one level down. Colours, type and spacing come
 * from [MiraColors], [MiraType] and [MiraSpace]; nothing here invents its own.
 */
@Composable
fun MiraSettings(
    layoutIndex: Int,
    posterStep: Int,
    hideWeakTitles: Boolean,
    languageTag: String,
    contentFilterOn: Boolean,
    contentFilterWords: List<String>,
    onLayout: (Int) -> Unit,
    onPosterStep: (Int) -> Unit,
    onHideWeakTitles: (Boolean) -> Unit,
    onLanguage: (String) -> Unit,
    onContentFilter: (Boolean) -> Unit,
    onAddFilterWord: (String) -> Unit,
    onRemoveFilterWord: (String) -> Unit,
    groups: List<MiraSettingGroup>,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiraColors.Obsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MiraScale.s4),
        verticalArrangement = Arrangement.spacedBy(MiraSpace.CardGap),
    ) {
        Spacer(Modifier.height(18.dp))
        MiraText(
            text = stringResource(R.string.settings_title),
            style = MiraType.Screen,
            color = MiraColors.Ivory,
        )
        Spacer(Modifier.height(2.dp))
        MiraText(
            text = stringResource(R.string.settings_subtitle),
            style = MiraType.Body,
            color = MiraColors.Muted,
        )
        Spacer(Modifier.height(6.dp))

        AppearanceCard(
            layoutIndex = layoutIndex,
            posterStep = posterStep,
            hideWeakTitles = hideWeakTitles,
            onLayout = onLayout,
            onPosterStep = onPosterStep,
            onHideWeakTitles = onHideWeakTitles,
        )

        LanguageCard(languageTag = languageTag, onLanguage = onLanguage)

        ContentFilterCard(
            enabled = contentFilterOn,
            words = contentFilterWords,
            onEnabled = onContentFilter,
            onAddWord = onAddFilterWord,
            onRemoveWord = onRemoveFilterWord,
        )

        groups.forEach { group -> GroupCard(group) }
        Spacer(Modifier.height(MiraSpace.Bottom))
    }
}

@Composable
private fun AppearanceCard(
    layoutIndex: Int,
    posterStep: Int,
    hideWeakTitles: Boolean,
    onLayout: (Int) -> Unit,
    onPosterStep: (Int) -> Unit,
    onHideWeakTitles: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiraColors.Graphite, MiraShape.Card)
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s1),
    ) {
        SettingRow(
            title = stringResource(R.string.settings_layout_title),
            description = stringResource(R.string.settings_layout_desc),
        ) {
            Segmented(
                options = listOf(
                    stringResource(R.string.settings_layout_phone),
                    stringResource(R.string.settings_layout_auto),
                    stringResource(R.string.settings_layout_tv),
                ),
                selected = layoutIndex,
                onSelect = onLayout,
            )
        }
        Divider()
        SettingRow(
            title = stringResource(R.string.settings_poster_title),
            description = stringResource(R.string.settings_poster_desc),
        ) {
            Segmented(
                options = listOf(
                    stringResource(R.string.settings_poster_small),
                    stringResource(R.string.settings_poster_medium),
                    stringResource(R.string.settings_poster_large),
                ),
                selected = posterStep,
                onSelect = onPosterStep,
            )
        }
        Divider()
        SettingRow(
            title = stringResource(R.string.settings_weak_title),
            description = stringResource(R.string.settings_weak_desc),
        ) {
            Switch(
                checked = hideWeakTitles,
                onCheckedChange = onHideWeakTitles,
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
}

/** The two complete languages the app speaks. Egyptian Arabic is the default. */
@Composable
private fun LanguageCard(languageTag: String, onLanguage: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiraColors.Graphite, MiraShape.Card)
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s1),
    ) {
        SettingRow(
            title = stringResource(R.string.settings_language_title),
            description = stringResource(R.string.settings_language_desc),
        ) {
            Segmented(
                options = listOf(
                    stringResource(R.string.settings_language_arabic),
                    stringResource(R.string.settings_language_english),
                ),
                selected = if (languageTag.startsWith("ar")) 0 else 1,
                onSelect = { index -> onLanguage(if (index == 0) "arz" else "en") },
            )
        }
    }
}

/**
 * The content filter: one switch for both halves, and the words that catch what a source
 * mislabels. The list only shows while the filter is on, because a word list with no filter
 * behind it would do nothing.
 */
@Composable
private fun ContentFilterCard(
    enabled: Boolean,
    words: List<String>,
    onEnabled: (Boolean) -> Unit,
    onAddWord: (String) -> Unit,
    onRemoveWord: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiraColors.Graphite, MiraShape.Card)
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s1),
    ) {
        SettingRow(
            title = stringResource(R.string.settings_filter_title),
            description = stringResource(R.string.settings_filter_desc),
        ) {
            Switch(
                checked = enabled,
                onCheckedChange = onEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MiraColors.Obsidian,
                    checkedTrackColor = MiraToken.interactivePrimary,
                    uncheckedThumbColor = MiraColors.Ivory,
                    uncheckedTrackColor = MiraColors.Line,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
        if (enabled) {
            Divider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = MiraScale.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = MiraType.RowTitle,
                        cursorBrush = SolidColor(MiraColors.Red),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (draft.isBlank()) {
                        MiraText(
                            text = stringResource(R.string.settings_filter_hint),
                            style = MiraType.Body,
                            color = MiraColors.Muted,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                MiraPillButton(
                    text = stringResource(R.string.settings_filter_add),
                    onClick = {
                        onAddWord(draft)
                        draft = ""
                    },
                )
            }
            if (words.isEmpty()) {
                MiraText(
                    text = stringResource(R.string.settings_filter_empty),
                    style = MiraType.Label,
                    color = MiraColors.Muted,
                    modifier = Modifier.padding(bottom = MiraScale.s3),
                )
            } else {
                words.forEach { word ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = MiraScale.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiraText(
                            text = word,
                            style = MiraType.Body,
                            color = MiraColors.Ivory,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_baseline_close_24),
                            contentDescription = stringResource(R.string.settings_filter_remove),
                            tint = MiraColors.Muted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onRemoveWord(word) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(group: MiraSettingGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiraColors.Graphite, MiraShape.Card)
            .clickable { group.onClick() }
            .padding(horizontal = MiraScale.s4, vertical = MiraScale.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(group.glyph),
            contentDescription = null,
            tint = MiraColors.Ivory,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            MiraText(group.title, style = MiraType.CardTitle, color = MiraColors.Ivory)
            Spacer(Modifier.height(3.dp))
            MiraText(
                group.description,
                style = MiraType.Label,
                color = MiraColors.Muted,
                letterSpacing = 1.68.sp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            painter = painterResource(R.drawable.ic_set_chevron),
            contentDescription = null,
            tint = MiraColors.Muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SettingRow(
    title: String,
    description: String,
    control: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MiraScale.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            MiraText(title, style = MiraType.CardTitle, color = MiraColors.Ivory)
            Spacer(Modifier.height(2.dp))
            MiraText(
                description,
                style = MiraType.Label,
                color = MiraColors.Muted,
                letterSpacing = 1.68.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        control()
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MiraColors.Line),
    )
}

@Composable
private fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .background(MiraColors.Obsidian, MiraShape.Pill)
            .padding(MiraScale.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .background(
                        if (isSelected) MiraColors.Ivory else Color.Transparent,
                        MiraShape.Pill,
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = MiraScale.s3, vertical = 5.dp),
            ) {
                MiraText(
                    text = label,
                    style = MiraType.Button,
                    color = if (isSelected) MiraColors.Obsidian else MiraColors.Muted,
                )
            }
        }
    }
}
