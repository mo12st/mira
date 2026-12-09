/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.util.Log

/**
 * What a source is handed when it loads, instead of an Activity.
 *
 * A plugin used to be loaded with whatever activity happened to exist, which gave it MIRA's task:
 * it could post its own dialog over the app or start another screen, and one did exactly that on
 * the first run that installed 205 of them. The identity says nothing a source brings may take the
 * screen, so the boundary is here: the host is the application, which can read resources and
 * preferences like before, and it cannot open a screen or attach a window to anything.
 *
 * A dialog built on this context fails on its own, because a window needs an activity. Anything a
 * plugin legitimately needs an activity for (its own settings, opened by the person from the
 * source's row) still gets one, from the app, at that moment.
 */
class PluginHostContext(context: Context) : ContextWrapper(context.applicationContext) {
    private fun refuse(intent: Intent?) {
        Log.i(TAG, "a source tried to open a screen: ${intent?.component?.className ?: intent?.action}")
    }

    override fun startActivity(intent: Intent) = refuse(intent)

    override fun startActivity(intent: Intent, options: Bundle?) = refuse(intent)

    override fun startActivities(intents: Array<out Intent>) = intents.forEach { refuse(it) }

    override fun startActivities(intents: Array<out Intent>, options: Bundle?) =
        intents.forEach { refuse(it) }

    companion object {
        private const val TAG = "MiraPluginHost"

        /**
         * True while a source's own load() is running. The app's current activity is a global that
         * plugin code can read directly, so the context being inert is not the whole boundary:
         * during a load there is no activity to hand out either.
         */
        @Volatile
        var loadingSource: Boolean = false

        /**
         * A source that posts asynchronously is not covered by [loadingSource]: it hands the work
         * to a coroutine and comes back a few milliseconds after load() returned. The activity
         * stays out of reach for a short window after every load instead, which is the window a
         * promo lands in.
         */
        @Volatile
        private var activitySuppressedUntil: Long = 0L

        fun suppressActivityBriefly() {
            activitySuppressedUntil = System.currentTimeMillis() + SUPPRESS_MS
        }

        fun activityIsSuppressed(): Boolean =
            loadingSource || System.currentTimeMillis() < activitySuppressedUntil

        private const val SUPPRESS_MS = 4_000L
    }
}
