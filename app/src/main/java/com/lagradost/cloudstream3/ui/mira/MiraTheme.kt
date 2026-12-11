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
import com.mivo.app.R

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
 * A title is a name, and a name has a letter or a digit in it. Some providers return entries whose
 * name is empty, whitespace, or only bidi control marks: a frame at 01:52 held a title node with
 * nothing but an isolate pair in it. That is not a title, and it is not something a list or a page
 * should present, so every place that shows a name asks this first.
 */
private val urlLikeTitle = Regex("^\\s*(https?://|www\\.)", RegexOption.IGNORE_CASE)

/**
 * A name has letters in it. A bare URL is the provider's address, not a name: on a hero it reads as
 * junk exactly as an empty title does, so it is treated the same way.
 */
private val fileOrEpisodeName = Regex(
    "(?i)(" +
        "\\bS\\d{1,2}\\s*E\\d{1,3}\\b" + "|" +          // S01E01
        "\\.(mkv|mp4|avi|webm|m3u8|ts|srt)\\b" + "|" +         // a file extension
        "\\b(2160p|1080p|720p|480p|WEB[- ]?DL|WEBRip|BluRay|x264|x265|HEVC)\\b" + // a release tag
        ")"
)

/**
 * A name is also not a file name. One provider hands home an entry called "Breaking Bad S01E01",
 * which is an episode marker sitting where a title belongs, and the same shape turns up with a
 * video extension or a resolution tag. Those read as junk on a shelf exactly as a bare URL does.
 * The pattern stays narrow on purpose: a real title that happens to contain a number is still a
 * title, and a provider's own words are never rewritten.
 */
fun String.hasVisibleTitle(): Boolean =
    any { it.isLetterOrDigit() } &&
        !urlLikeTitle.containsMatchIn(this) &&
        !fileOrEpisodeName.containsMatchIn(this)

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
 * One type scale for every screen.
 *
 * Page 11 of the identity gives 72 / 48 / 32 / 24 / 16 / 12, but its own screens on pages 15 to 18
 * draw a page header at about 24 to 27sp on a 360dp phone, so the screens win where the two
 * disagree. The big tiers stay for the places the document uses them: the splash wordmark, About,
 * empty states and hero blocks. The floor is kept exactly as written: 12sp minimum anywhere, and
 * 14 percent tracking on labels.
 */
object MiraType {
    // hero tiers, as the table on page 11 states them
    val HeroTitle = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 72.sp,
        lineHeight = 78.sp,
        color = MiraColors.Ivory
    )
    val HeroSection = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 48.sp,
        lineHeight = 54.sp,
        color = MiraColors.Ivory
    )
    val HeroSub = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        color = MiraColors.Ivory
    )
    val HeroSmall = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = MiraColors.Ivory
    )

    // Page header. Measured off the Library screen on page 20: the header's glyph band is 48px
    // on a 476px-wide phone at 150dpi, and the body line pitch on the same screen is 39px for a
    // 17sp body, which puts the header at 35 to 36sp. The token's Heading is 36/40, so the page
    // header reads the token instead of a size of its own.
    val Screen = MiraTypeTokens.Heading
    val Wordmark = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        letterSpacing = 0.4.sp,
        color = MiraColors.Ivory
    )
    /** Adopted: same role, now read from the single scale in MiraTokens. */
    val Section = MiraTypeTokens.Section
    val CardTitle = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 25.sp,
        color = MiraColors.Ivory
    )
    /** Adopted: same role, now read from the single scale in MiraTokens. */
    val RowTitle = MiraTypeTokens.List
    val PosterTitle = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 19.sp,
        color = MiraColors.Ivory
    )
    /** Adopted: same role, now read from the single scale in MiraTokens. */
    val Body = MiraTypeTokens.Body
    /** Button labels keep their own weight: a list title in a button reads as body text. */
    val Button = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        color = MiraToken.textPrimary
    )
    /** 12sp is the floor the identity sets for any text, labels included. */
    val Meta = TextStyle(
        fontFamily = MiraFonts.Text,
        fontSize = 12.sp,
        color = MiraToken.textSecondary
    )
    /** Adopted: labels are capitals with tracking, 12sp, the identity's floor. */
    val Label = MiraTypeTokens.Label
    val Eyebrow = Label
}

/** Spacing measured off the sheet: 24dp screen margins, 14dp between cards. */
object MiraSpace {
    /** One margin for the whole app: the value lives in MiraScale. */
    val Screen = MiraScale.ScreenMargin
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
