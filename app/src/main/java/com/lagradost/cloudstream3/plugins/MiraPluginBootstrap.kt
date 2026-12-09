/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.plugins

import android.app.Activity
import android.util.Log
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData

/**
 * The extensions a fresh install arrives with.
 *
 * The first run adds the MegaRepo and then installs the plugins that declare one of the languages
 * MIRA speaks, so the app can search on the very first launch instead of showing an empty box.
 * Everything else stays one tap away in Settings, and the whole thing is best effort: a plugin that
 * fails to download is skipped, the run continues, and the next launch tries the rest.
 */
object MiraPluginBootstrap {
    private const val TAG = "MiraBootstrap"

    /** The languages MIRA installs without being asked: the two it speaks, plus English. */
    private val DEFAULT_LANGUAGES = setOf("ar", "arz", "en")

    /** @return how many plugins were installed by this call. */
    suspend fun installDefaults(activity: Activity, repository: RepositoryData): Int {
        val plugins = runCatching {
            RepositoryManager.getRepoPlugins(repository)
        }.getOrNull() ?: return 0

        val wanted = plugins.filter { wrapper ->
            val language = wrapper.plugin.language?.lowercase()?.trim()
            language.isNullOrEmpty() || language in DEFAULT_LANGUAGES
        }

        var installed = 0
        wanted.forEach { wrapper ->
            val plugin = wrapper.plugin
            val ok = runCatching {
                PluginManager.downloadPlugin(
                    activity = activity,
                    pluginUrl = plugin.url,
                    pluginHash = plugin.fileHash,
                    internalName = plugin.internalName,
                    repositoryUrl = repository.url,
                    loadPlugin = true,
                )
            }.getOrDefault(false)
            if (ok) installed++
            Log.i(TAG, "${plugin.internalName}: $ok ($installed/${wanted.size})")
        }
        Log.i(TAG, "installed $installed of ${wanted.size} default plugins")
        return installed
    }
}
