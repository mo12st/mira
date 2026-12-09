/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira.player

import android.content.Context
import androidx.preference.PreferenceManager

/**
 * The one switch that decides whether the MIRA player surface is drawn at all.
 *
 * Default off. The stock controls keep working until a build has proved the new layer on a device,
 * and turning this back off is the whole rollback: no file has to be reverted for the player to
 * behave exactly as it did before.
 */
object MiraPlayerFlags {
    const val PLAYER_SURFACE_KEY = "mira_player_surface"

    fun isPlayerSurfaceEnabled(context: Context?): Boolean {
        val ctx = context ?: return false
        return try {
            PreferenceManager.getDefaultSharedPreferences(ctx)
                .getBoolean(PLAYER_SURFACE_KEY, false)
        } catch (_: Exception) {
            false
        }
    }
}
