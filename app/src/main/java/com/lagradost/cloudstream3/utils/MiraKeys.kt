/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey

/**
 * The keys the app needs and does not own.
 *
 * There is one place a key can come from: what the person typed on this device and saved, kept in
 * the app's own storage, never in git. A build used to compile a default in from the release
 * workflow's secret, which published that person's key in every APK of a public repository, so the
 * default is gone and the device is the only path.
 *
 * With no key, [source] answers None and the search screen offers the Keys page once instead of
 * returning nothing without saying why.
 */
object MiraKeys {
    /** Where the key in use came from, so the settings screen can say it honestly. */
    enum class Source { User, None }

    private const val TMDB_STORE_KEY = "mira_key_tmdb"
    private const val TMDB_OFFERED_KEY = "mira_key_tmdb_offered"

    private fun stored(): String =
        (getKey<String>(TMDB_STORE_KEY) ?: "").trim()

    /** The TMDB key in use, or empty when there is none. */
    fun tmdb(): String = stored()

    fun tmdbSource(): Source = if (stored().isNotEmpty()) Source.User else Source.None

    @Volatile
    private var keysPageRequested = false

    /** Asks the settings screen to open on the Keys page, for the offer's "Open Keys". */
    fun requestKeysPage() {
        keysPageRequested = true
    }

    /** Read once by the settings screen, so the request does not survive the visit. */
    fun consumeKeysPageRequest(): Boolean {
        val asked = keysPageRequested
        keysPageRequested = false
        return asked
    }

    /** True until the search screen has offered the Keys page once. One offer, not a nag. */
    fun tmdbOfferPending(): Boolean = !(getKey<Boolean>(TMDB_OFFERED_KEY) ?: false)

    fun markTmdbOffered() = setKey(TMDB_OFFERED_KEY, true)

    /** Saves the key typed on this device. An empty value clears it. */
    fun setTmdb(value: String?) {
        val clean = value?.trim().orEmpty()
        if (clean.isEmpty()) {
            removeKey(TMDB_STORE_KEY)
        } else {
            setKey(TMDB_STORE_KEY, clean)
        }
    }
}
