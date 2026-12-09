/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira.player

import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.utils.DataStoreHelper
import kotlinx.serialization.Serializable

/**
 * What the viewer chose for one title, so the next episode opens the way the last one was left.
 *
 * The record is keyed on the title, not the episode, because that is the unit he asked to be
 * remembered. Track ids are kept beside the language on purpose: two mirrors of the same title can
 * carry the same languages under different ids, so the id is a hint and the language is the fact.
 *
 * Nothing here reads or writes a player. It is a record and a store, and the code that applies it
 * lives with the player so this file can be reviewed on its own.
 */
@Serializable
data class MiraPlaybackChoice(
    val audioLanguage: String? = null,
    val audioId: String? = null,
    val audioFormatIndex: Int? = null,
    val subtitleLanguage: String? = null,
    val subtitleId: String? = null,
    val subtitleOffsetMs: Long = 0L,
    val qualityHeight: Int? = null,
    val qualityId: String? = null,
) {
    /** True when nothing has been chosen, so there is nothing worth writing to disk. */
    val isEmpty: Boolean
        get() = audioLanguage == null && audioId == null &&
                subtitleLanguage == null && subtitleId == null &&
                qualityHeight == null && qualityId == null &&
                subtitleOffsetMs == 0L
}

/**
 * The store. It sits beside the app's other per-account keys, so switching account does not carry
 * one account's choices into another's.
 *
 * Every call swallows its own failure: a preference that cannot be read is a missing preference,
 * never a crash in the middle of playback.
 */
object MiraPlaybackChoices {
    private const val FOLDER = "mira_playback_choice"

    fun keyFor(titleId: Int): String = "${DataStoreHelper.currentAccount}/$FOLDER/$titleId"

    fun get(titleId: Int?): MiraPlaybackChoice? {
        val id = titleId ?: return null
        return try {
            getKey<MiraPlaybackChoice>(keyFor(id))
        } catch (_: Exception) {
            null
        }
    }

    fun set(titleId: Int?, choice: MiraPlaybackChoice) {
        val id = titleId ?: return
        if (choice.isEmpty) return
        try {
            setKey(keyFor(id), choice)
        } catch (_: Exception) {
        }
    }

    fun clear(titleId: Int?) {
        val id = titleId ?: return
        try {
            removeKey(keyFor(id))
        } catch (_: Exception) {
        }
    }
}
