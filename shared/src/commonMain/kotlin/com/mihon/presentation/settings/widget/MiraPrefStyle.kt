package com.mihon.presentation.settings.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Page 23 of the MIRA concept: the settings detail rows. Kept in the shared module rather than in
 * the app so the one renderer every detail screen uses draws them, instead of five screens each
 * doing their own thing.
 */
internal object MiraPrefTokens {
    val Ivory = Color(0xFFF2EEEE)
    val Obsidian = Color(0xFF101012)
    val Secondary = Color(0xFFA3A0A1)
    val Tertiary = Color(0xFF8C8A8D)
    val Hairline = Color(0x1FF2EEEE)
    val SwitchOnTrack = Ivory
    val SwitchOnKnob = Obsidian
    val SwitchOffTrack = Color(0xFF2A2A30)
    val SwitchOffKnob = Tertiary

    val TitleSize = 16.sp
    val SubtitleSize = 13.sp
    val GroupSize = 12.sp
    val RowPaddingV = 14.dp
    val RowPaddingH = 16.dp
}

/** On is an ivory track with a dark knob, off is graphite with a muted one. Never a stock switch. */
@Composable
internal fun MiraSwitch(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(if (checked) MiraPrefTokens.SwitchOnTrack else MiraPrefTokens.SwitchOffTrack),
        contentAlignment = if (checked) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) MiraPrefTokens.SwitchOnKnob else MiraPrefTokens.SwitchOffKnob)
        )
    }
}

/** The quiet chevron that ends a row which opens something. Mirrors with the reading direction. */
@Composable
internal fun MiraChevron() {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier = Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        val near = if (rtl) w * 0.64f else w * 0.36f
        val mid = Offset(w * 0.5f, h * 0.5f)
        drawLine(
            color = MiraPrefTokens.Secondary,
            start = Offset(near, h * 0.22f),
            end = mid,
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = MiraPrefTokens.Secondary,
            start = mid,
            end = Offset(near, h * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
