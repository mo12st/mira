/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.BuildConfig
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey

/**
 * The keys the app needs and does not own.
 *
 * Two places a key can come from, in this order:
 *  1. what the person typed on this device and saved, kept in the app's own storage, never in git;
 *  2. a build-time default from the release workflow's secret, compiled into the APK so the app
 *     works out of the box for whoever installs it.
 *
 * A key is never hardcoded in the source. If neither place has one, [source] answers None and the
 * caller keeps whatever behaviour it had before a key existed.
 */
object MiraKeys {
    /** Where the key in use came from, so the settings screen can say it honestly. */
    enum class Source { User, Build, None }

    private const val TMDB_STORE_KEY = "mira_key_tmdb"

    private fun stored(): String =
        (getKey<String>(TMDB_STORE_KEY) ?: "").trim()

    /** The TMDB key in use, or empty when there is none. */
    fun tmdb(): String {
        val own = stored()
        if (own.isNotEmpty()) return own
        return BuildConfig.TMDB_API_KEY.trim()
    }

    fun tmdbSource(): Source = when {
        stored().isNotEmpty() -> Source.User
        BuildConfig.TMDB_API_KEY.isNotBlank() -> Source.Build
        else -> Source.None
    }

    /** Saves the key typed on this device. An empty value clears it and falls back to the build. */
    fun setTmdb(value: String?) {
        val clean = value?.trim().orEmpty()
        if (clean.isEmpty()) {
            removeKey(TMDB_STORE_KEY)
        } else {
            setKey(TMDB_STORE_KEY, clean)
        }
    }
}
