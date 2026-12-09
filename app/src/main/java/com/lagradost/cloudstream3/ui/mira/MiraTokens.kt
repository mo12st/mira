/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The UI concept's semantic tokens. A screen reads a name from here and never writes a colour,
 * a size or a radius of its own, so one change moves every screen.
 */
object MiraToken {
    // backgrounds
    val bgCanvas = Color(0xFF101012)
    val bgSunken = Color(0xFF0B0B0D)
    val bgSurface = Color(0xFF202024)
    val bgSurface2 = Color(0xFF2A2A30)
    val bgAccent = Color(0xFF761D2C)

    // text
    val textPrimary = Color(0xFFF2EEEE)
    val textSecondary = Color(0xFFA3A0A1)
    val textTertiary = Color(0xFF8C8A8D)
    val textOnIvory = Color(0xFF101012)

    // borders
    val borderSubtle = Color(0xFF2A2A2F)
    val borderStrong = Color(0xFF44444B)
    val borderFocus = Color(0xFFF2EEEE)

    // interactive
    val interactivePrimary = Color(0xFFF2EEEE)
    val interactivePrimaryPressed = Color(0xFFD9D4D4)

    // signal and states: red is signal, not decoration
    val signal = Color(0xFFF04452)
    val stateSuccess = Color(0xFF6FB58A)
    val stateWarning = Color(0xFFD9A441)
    val stateError = Color(0xFFF04452)
}

/** s1 to s9. Screen margin is s4, section gap s6, card padding s4. */
object MiraScale {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 24.dp
    val s6 = 32.dp
    val s7 = 48.dp
    val s8 = 64.dp
    val s9 = 96.dp

    val ScreenMargin = s4
    val SectionGap = s6
    val CardPadding = s4
}

/** Radius by role. Posters stay almost square on purpose. */
object MiraRadius {
    val Poster = 6.dp
    val Media = 10.dp
    val Surface = 14.dp
    val Input = 12.dp
    val Sheet = 24.dp
}

/**
 * Motion: five durations and two curves, no bounce.
 *
 * Which tier a job may use, so the numbers cannot drift from the intent:
 *
 * - [Press] answers a tap. Never longer than this: a response that lags the finger reads as a
 *   dropped tap, which is the exact complaint this app is fixing.
 * - [State] is a control changing state it already shows: toggle, chip, tab underline.
 * - [Enter] is content arriving into a screen that is already up: rows, sections, images.
 * - [Page] is a whole screen or sheet arriving, where the transition carries context.
 * - [Hero] belongs to the splash and the intro only, where the duration is the point.
 *
 * A tap never waits on [Enter], [Page] or [Hero]. If a response to a tap needs more than [Press],
 * the work behind it is wrong, not the duration.
 */
object MiraMotion {
    const val Press = 120
    const val State = 200
    const val Enter = 320
    const val Page = 420
    const val Hero = 640

    val EnterEase = CubicBezierEasing(0.2f, 0.7f, 0.1f, 1f)
    val StandardEase = CubicBezierEasing(0.3f, 0f, 0f, 1f)
}

/**
 * The concept's type scale. The older MiraType tiers stay in place until each screen is rebuilt,
 * so nothing moves under a screen that has not been looked at again.
 */
object MiraTypeTokens {
    /** Bricolage 800, 56/58, -2 percent. Hero titles only. */
    val Display = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 56.sp,
        lineHeight = 58.sp,
        letterSpacing = (-1.12).sp,
        color = MiraToken.textPrimary
    )

    /** Bricolage 800, 36/40 on pages. */
    val Heading = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        color = MiraToken.textPrimary
    )

    /** Bricolage 800, 20/26 in sections. */
    val Section = TextStyle(
        fontFamily = MiraFonts.Display,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = MiraToken.textPrimary
    )

    /** Manrope 400, 17/28 for reading. */
    val Body = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 28.sp,
        color = MiraToken.textPrimary
    )

    /** Manrope 400, 16/24 for lists and buttons. */
    val List = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        color = MiraToken.textPrimary
    )

    /** Manrope 600, 13/18. Never below 12. */
    val Caption = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = MiraToken.textSecondary
    )

    /** Manrope 600, 12/16, the tab label. */
    val Tab = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = MiraToken.textSecondary
    )

    /** Manrope 700, 12, uppercase, 12 percent tracking. Labels only. */
    val Label = TextStyle(
        fontFamily = MiraFonts.Text,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.44.sp,
        color = MiraToken.textSecondary
    )
}
