/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mira.app.R

/**
 * The sheet's palette, sampled from the source PDF's own pixels:
 * Obsidian 0xFF101012 screen, Graphite 0xFF202024 cards and bars,
 * Dark Crimson 0xFF761D2C depth behind artwork, Vivid Red 0xFFF04452 actions,
 * Ivory 0xFFF2EEEE text.
 *
 * Red is an action colour. It is never used as decoration.
 */
object MiraColors {
    val Obsidian = Color(0xFF101012)
    val Graphite = Color(0xFF202024)
    val Crimson = Color(0xFF761D2C)
    val Red = Color(0xFFF04452)
    val Ivory = Color(0xFFF2EEEE)
    val Muted = Color(0xFFF2EEEE).copy(alpha = 0.66f)
    val Line = Color(0xFFF2EEEE).copy(alpha = 0.12f)
}

/**
 * Bricolage for display and Manrope for anything read. Arabic has its own pair from page 9 of the
 * identity: Cairo 800 for display, Tajawal 400/500/700 for everything read. Neither Bricolage nor
 * Manrope carries Arabic glyphs, so Arabic text must never be set in them.
 */
object MiraFonts {
    val Display = FontFamily(Font(R.font.bricolage_variable, FontWeight.ExtraBold))
    val Text = FontFamily(Font(R.font.manrope_variable))

    val DisplayArabic = FontFamily(Font(R.font.cairo_variable, FontWeight.ExtraBold))
    val TextArabic = FontFamily(
        Font(R.font.tajawal_regular, FontWeight.Normal),
        Font(R.font.tajawal_medium, FontWeight.Medium),
        Font(R.font.tajawal_bold, FontWeight.Bold),
    )
}

private val ArabicRanges = listOf(
    0x0600..0x06FF, 0x0750..0x077F, 0x08A0..0x08FF, 0xFB50..0xFDFF, 0xFE70..0xFEFF,
)

fun String.hasArabicScript(): Boolean = any { char -> ArabicRanges.any { char.code in it } }

/**
 * Page 10 of the identity: the Latin faces are for Latin names, numbers and letters only, and
 * Arabic text is Cairo or Tajawal. Every text call goes through this, so a mixed screen stays right.
 */
fun TextStyle.forScript(text: String): TextStyle {
    if (!text.hasArabicScript()) return this
    val display = fontFamily == MiraFonts.Display
    return copy(fontFamily = if (display) MiraFonts.DisplayArabic else MiraFonts.TextArabic)
}

/**
 * One type scale for every screen. Sizes follow the sheet's own proportions:
 * a 34sp screen title, a 28sp wordmark, 22sp sections, 17sp rows, 13sp meta.
 */
object MiraType {
    val Screen = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        color = MiraColors.Ivory
    )
    val Wordmark = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        letterSpacing = 0.4.sp,
        color = MiraColors.Ivory
    )
    val Section = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        color = MiraColors.Ivory
    )
    val CardTitle = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 25.sp,
        color = MiraColors.Ivory
    )
    val RowTitle = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        color = MiraColors.Ivory
    )
    val PosterTitle = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 17.sp,
        color = MiraColors.Ivory
    )
    val Body = TextStyle(
        fontFamily = MiraFonts.Text,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = MiraColors.Muted
    )
    val Meta = TextStyle(
        fontFamily = MiraFonts.Text,
        fontSize = 13.sp,
        color = MiraColors.Muted
    )
    val Eyebrow = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 1.2.sp,
        color = MiraColors.Muted
    )
}

/** Spacing measured off the sheet: 24dp screen margins, 14dp between cards. */
object MiraSpace {
    val Screen = 24.dp
    val RailGap = 14.dp
    val Block = 28.dp
    val CardGap = 10.dp
    val Bottom = 120.dp
}

object MiraShape {
    val Card = RoundedCornerShape(14.dp)
    val Poster = RoundedCornerShape(10.dp)
    val Pill = RoundedCornerShape(50)
}
