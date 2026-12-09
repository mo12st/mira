/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.plugins

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What a fresh install arrives with.
 *
 * The first run adds the Mega repository, installs the one extension in it that adds the rest of
 * the repositories, and then installs the providers a first search needs, so the app can search
 * on the very first launch instead of showing an empty box.
 *
 * It is all best effort and none of it blocks the screen: a provider that fails is skipped, the
 * run continues, and the next launch tries it again. The only trace is [progress], a line the
 * setup screens can show without taking a tap.
 */
object MiraPluginBootstrap {
    private const val TAG = "MiraBootstrap"

    private const val PREFS = "mira_first_run"
    private const val STARTER_DONE = "starter_providers_done"

    /** The languages MIRA installs from its own repository without being asked. */
    private val DEFAULT_LANGUAGES = setOf("ar", "arz", "en")

    /**
     * The providers a first run installs, so the first search has something to search.
     *
     * Installing every provider the 40 repositories offer is 745 extensions and 160 MB, which is
     * not a first run, it is a download. These twelve are general film and series providers, the
     * Arabic ones first because that is the audience, and the whole set is about 1.5 MB. The rest
     * stays one press away: install all, on the repository screen.
     */
    private val STARTER_PROVIDERS = listOf(
        "EgyBest",
        "Faselhd",
        "MyCimaProvider",
        "Shahid4u",
        "Wecima",
        "Cimalight",
        "StarDima",
        "cinemana",
        "Anime4up",
        "SuperStream",
        "CineStream",
        "JustPlay",
    )

    /** How long to wait for the repositories the Mega extension adds before giving up on them. */
    private const val REPOSITORY_WAIT_MS = 25_000L

    /** One provider's place in the run, for the line on the setup screens. */
    data class Progress(val done: Int, val total: Int)

    private val _progress = MutableStateFlow<Progress?>(null)

    /** Null when nothing is installing, which is what hides the line. */
    val progress: StateFlow<Progress?> = _progress.asStateFlow()

    /**
     * The extensions the Mega repository itself publishes: one small extension that adds the
     * other forty repositories when it loads.
     *
     * @return how many plugins were installed by this call.
     */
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

    /**
     * The twelve providers, installed in the background once the repositories exist.
     *
     * A provider that is already on the device from an earlier run is not downloaded again, so a
     * launch after a partial run finishes only what is missing.
     *
     * @return how many providers were installed by this call.
     */
    suspend fun installStarterProviders(activity: Activity): Int {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val alreadyDone = prefs.starterDone()
        val missing = STARTER_PROVIDERS.filterNot { it in alreadyDone }
        if (missing.isEmpty()) return 0

        val repositories = waitForRepositories()
        val wanted = LinkedHashMap<String, Pair<RepositoryData, PluginWrapper>>()
        repositories.forEach { repository ->
            runCatching { RepositoryManager.getRepoPlugins(repository) }.getOrNull()
                ?.forEach { wrapper ->
                    val name = wrapper.plugin.internalName
                    if (name in missing && name !in wanted) wanted[name] = repository to wrapper
                }
        }
        if (wanted.isEmpty()) {
            Log.i(TAG, "none of the ${missing.size} starter providers are in the repositories yet")
            return 0
        }

        var installed = 0
        val total = wanted.size
        _progress.value = Progress(0, total)
        wanted.forEach { (name, pair) ->
            val (repository, wrapper) = pair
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
            if (ok) {
                installed++
                prefs.edit().putStringSet(
                    STARTER_DONE,
                    prefs.starterDone() + name
                ).apply()
            }
            _progress.value = Progress(installed, total)
            Log.i(TAG, "$name: $ok ($installed/$total)")
        }
        _progress.value = null
        Log.i(TAG, "installed $installed of $total starter providers")
        return installed
    }

    private fun SharedPreferences.starterDone(): Set<String> =
        getStringSet(STARTER_DONE, emptySet()) ?: emptySet()

    /**
     * The repositories appear only after the Mega extension has been loaded and has fetched its
     * list, so this waits for the set to grow past the one repository the app seeded itself.
     */
    private suspend fun waitForRepositories(): List<RepositoryData> {
        val deadline = System.currentTimeMillis() + REPOSITORY_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            val repositories = RepositoryManager.getRepositories().toList()
            if (repositories.size > 1) return repositories
            delay(500)
        }
        return RepositoryManager.getRepositories().toList()
    }
}
