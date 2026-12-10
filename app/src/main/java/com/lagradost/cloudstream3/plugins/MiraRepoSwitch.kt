/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.plugins

import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey

/**
 * The one switch a repository has: on or off, the user's choice.
 *
 * Stock CloudStream has no per-repository switch. What it calls disabled is the provider author
 * marking a plugin down, which is not the user's choice and is not touched here.
 *
 * Off means the repository's sites are not loaded as providers. Nothing is deleted and nothing is
 * uninstalled: an installed plugin's file already sits under a folder named after its repository
 * (PluginManager.getPluginPath), so the switch only has to keep those files from being loaded, and
 * turning it back on restores the sites without a download.
 */
object MiraRepoSwitch {
    const val KEY = "MIRA_DISABLED_REPOS"

    fun disabled(): Set<String> = getKey<Array<String>>(KEY)?.toSet() ?: emptySet()

    fun isEnabled(repositoryUrl: String): Boolean = repositoryUrl !in disabled()

    fun set(repositoryUrl: String, enabled: Boolean) {
        val current = disabled().toMutableSet()
        if (enabled) current.remove(repositoryUrl) else current.add(repositoryUrl)
        setKey(KEY, current.toTypedArray())
    }

    /** True when this installed plugin file belongs to a repository the user turned off. */
    fun hidesInstalledPlugin(filePath: String): Boolean {
        if (filePath.isEmpty()) return false
        return disabled().any { url ->
            val folder = PluginManager.getPluginSanitizedFileName(url)
            filePath.contains("/$folder/")
        }
    }
}
