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

        /** Packages the app itself is built from; a frame outside these came from a source. */
        private val appPackages = listOf(
            "java.", "javax.", "android.", "androidx.", "kotlin.", "kotlinx.",
            "com.lagradost.cloudstream3", "dalvik.", "sun.", "libcore."
        )

        /**
         * True when the code asking for the app's activity came from a source.
         *
         * Sources are loaded from their own dex by a child class loader, so their classes are the
         * ones the app's loader cannot see. The cheap pass is string prefixes on the stack, which
         * is what almost every call costs; the class-loader test only runs when a frame is already
         * known not to be the app's own.
         */
        fun callerIsPlugin(): Boolean {
            val frames = Thread.currentThread().stackTrace
            val foreign = frames.filter { f -> appPackages.none { f.className.startsWith(it) } }
            if (foreign.isEmpty()) return false
            val appLoader = PluginHostContext::class.java.classLoader
            return foreign.any { f ->
                try {
                    Class.forName(f.className, false, appLoader)
                    false
                } catch (t: Throwable) {
                    true
                }
            }
        }
    }
}
