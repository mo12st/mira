/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.mivo.app.R

/**
 * The identity's faces, applied to every screen in the app and not only the ones MIRA draws.
 *
 * One family, in this order: Manrope carries Latin names, numbers and letters, Cairo carries
 * Arabic. A string that mixes the two is drawn by whichever face has the glyph, so a provider name
 * inside an Arabic row stays in Latin and the Arabic around it stays Cairo, without a per-string
 * check at every call site.
 *
 * Sizes stay the stock Material scale on purpose: this pass changes the faces, not the layout, so
 * a screen that fits today still fits.
 */
object MiraAppType {
    private val GlobalText = FontFamily(
        Font(R.font.manrope_variable, weight = FontWeight.Normal),
        Font(R.font.manrope_variable, weight = FontWeight.Medium),
        Font(R.font.manrope_variable, weight = FontWeight.SemiBold),
        Font(R.font.manrope_variable, weight = FontWeight.Bold),
        Font(R.font.cairo_variable, weight = FontWeight.Normal),
        Font(R.font.cairo_variable, weight = FontWeight.Medium),
        Font(R.font.cairo_variable, weight = FontWeight.SemiBold),
        Font(R.font.cairo_variable, weight = FontWeight.Bold),
        Font(R.font.cairo_variable, weight = FontWeight.ExtraBold),
    )

    @Composable
    fun typography(): Typography {
        val base = Typography()
        return Typography(
            displayLarge = base.displayLarge.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            displayMedium = base.displayMedium.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            displaySmall = base.displaySmall.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            headlineLarge = base.headlineLarge.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            headlineMedium = base.headlineMedium.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            headlineSmall = base.headlineSmall.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            titleLarge = base.titleLarge.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            titleMedium = base.titleMedium.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            titleSmall = base.titleSmall.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            bodyLarge = base.bodyLarge.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            bodyMedium = base.bodyMedium.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            bodySmall = base.bodySmall.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            labelLarge = base.labelLarge.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            labelMedium = base.labelMedium.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
            labelSmall = base.labelSmall.copy(fontFamily = GlobalText, lineHeight = 1.35.em),
        )
    }
}
