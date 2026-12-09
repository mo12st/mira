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
     * The order the cap is spent in: the Arabic general and streaming providers first, then the
     * English general ones, then everything else by size so the budget buys the most extensions
     * rather than one fat one. Names here are the curated head of each group; the rest of the
     * group follows by size.
     */
    private val PREFERRED_ARABIC = listOf(
        "EgyBest", "Faselhd", "MyCimaProvider", "Shahid4u", "Wecima", "Cimalight",
        "StarDima", "cinemana", "Anime4up",
    )

    private val PREFERRED_ENGLISH = listOf("SuperStream", "CineStream", "JustPlay")

    private fun rankOf(plugin: SitePlugin): Int {
        val language = plugin.language?.lowercase()?.trim()
        val name = plugin.internalName
        return when {
            name in PREFERRED_ARABIC -> 0
            language == "ar" || language == "arz" -> 1
            name in PREFERRED_ENGLISH -> 2
            language == "en" -> 3
            else -> 4
        }
    }

    /** How long to wait for the repositories the Mega extension adds before giving up on them. */
    private const val REPOSITORY_WAIT_MS = 25_000L

    /** Where the run is, for the line on the setup screens: extensions in, bytes of the cap used. */
    data class Progress(val installed: Int, val usedBytes: Long)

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
     * The providers, installed in the background once the repositories exist, until the cap is
     * full.
     *
     * Nothing here blocks the screen: the setup completes, the app stays usable, and the only
     * trace is [progress]. An extension that is already on the device is never downloaded again
     * and never counted twice, a failure is skipped and retried on the next launch, and the run
     * stops cleanly at [MiraPluginBudget.MAX_BYTES] instead of overrunning it.
     *
     * @return how many extensions were installed by this call.
     */
    suspend fun installProviders(activity: Activity): Int {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val usedAlready = MiraPluginBudget.installedBytes(activity)
        if (usedAlready >= MiraPluginBudget.MAX_BYTES) {
            Log.i(TAG, "the cap is already full: $usedAlready bytes installed")
            return 0
        }

        val repositories = waitForRepositories()
        val candidates = ArrayList<Pair<RepositoryData, SitePlugin>>()
        repositories.forEach { repository ->
            runCatching { RepositoryManager.getRepoPlugins(repository) }.getOrNull()
                ?.forEach { wrapper ->
                    val plugin = wrapper.plugin
                    // status 0 is the repository saying the extension is down
                    if (plugin.status == 0) return@forEach
                    if (MiraPluginBudget.isInstalled(activity, plugin.internalName, repository.url)) {
                        return@forEach
                    }
                    if (plugin.internalName in prefs.starterDone()) return@forEach
                    candidates.add(repository to plugin)
                }
        }
        if (candidates.isEmpty()) {
            Log.i(TAG, "no provider is waiting to be installed")
            return 0
        }

        val ordered = candidates.sortedWith(
            compareBy(
                { rankOf(it.second) },
                { it.second.fileSize ?: Long.MAX_VALUE },
            )
        )

        var used = usedAlready
        var installed = 0
        var skipped = 0
        _progress.value = Progress(installed, used)
        for ((repository, plugin) in ordered) {
            val size = plugin.fileSize ?: 0L
            if (size > 0 && used + size > MiraPluginBudget.MAX_BYTES) {
                // Does not fit. Keep going: what is left in the list is smaller, and the cap is
                // meant to buy the most extensions it can.
                skipped++
                continue
            }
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
                // Read the total off the device instead of adding up what was attempted, so a
                // retry or a half-written file can never be counted twice.
                used = MiraPluginBudget.installedBytes(activity)
                prefs.edit().putStringSet(STARTER_DONE, prefs.starterDone() + plugin.internalName)
                    .apply()
            }
            _progress.value = Progress(installed, used)
            Log.i(TAG, "${plugin.internalName}: $ok ($installed in, $used bytes)")
        }
        _progress.value = null
        Log.i(
            TAG,
            "installed $installed of ${ordered.size} providers, $used bytes of " +
                "${MiraPluginBudget.MAX_BYTES}, $skipped did not fit"
        )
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
