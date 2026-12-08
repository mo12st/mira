/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.res.ResourcesCompat
import com.mira.app.R

/**
 * The XML side of the same rule MiraText applies in Compose: the typeface follows the script of
 * the text, not the language of the interface. Arabic is set in Cairo, Latin headings in
 * Bricolage and Latin body text in Manrope, so a screen with Arabic labels and Latin titles stays
 * correct without every call site deciding.
 */
class MiraTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle,
) : AppCompatTextView(context, attrs, defStyleAttr) {

    /** Headings take the display face; body text takes the text face. */
    private val wantsDisplay: Boolean = attrs?.let { set ->
        val style = set.getAttributeIntValue(
            "http://schemas.android.com/apk/res/android",
            "textStyle",
            0
        )
        style and android.graphics.Typeface.BOLD != 0
    } ?: false

    override fun setText(text: CharSequence?, type: BufferType?) {
        super.setText(text, type)
        applyScriptTypeface()
    }

    private fun applyScriptTypeface() {
        val content = text?.toString().orEmpty()
        val arabic = content.any { it in '\u0600'..'\u06FF' }
        val font = when {
            arabic -> R.font.cairo_variable
            wantsDisplay -> R.font.bricolage_variable
            else -> R.font.manrope_variable
        }
        val face = ResourcesCompat.getFont(context, font) ?: return
        typeface = if (wantsDisplay) {
            android.graphics.Typeface.create(face, android.graphics.Typeface.BOLD)
        } else {
            face
        }
    }
}
