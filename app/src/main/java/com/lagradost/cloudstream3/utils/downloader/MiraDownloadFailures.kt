/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.utils.downloader

import android.content.Context

/**
 * Remembers which titles had an episode fail to arrive, so the Downloads screen can put a
 * failure flag on the row instead of showing a title as if it came down whole.
 *
 * The downloader drops a failed instance from its live list, so the fact has to be written down
 * somewhere that survives the screen closing. It is cleared when the title is deleted or when a
 * new download for it starts.
 */
object MiraDownloadFailures {
    private const val PREFS = "mira_download_failures"
    private const val KEY = "failed_parent_ids"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun failedParents(context: Context): Set<Int> {
        val stored = prefs(context).getStringSet(KEY, emptySet()) ?: emptySet()
        return stored.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun record(context: Context, parentId: Int) {
        val set = (prefs(context).getStringSet(KEY, emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toMutableSet()
        if (set.add(parentId)) {
            prefs(context).edit()
                .putStringSet(KEY, set.map { it.toString() }.toSet())
                .apply()
        }
    }

    fun clear(context: Context, parentId: Int) {
        val set = (prefs(context).getStringSet(KEY, emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toMutableSet()
        if (set.remove(parentId)) {
            prefs(context).edit()
                .putStringSet(KEY, set.map { it.toString() }.toSet())
                .apply()
        }
    }
}
