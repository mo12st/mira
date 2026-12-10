/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text of the GNU General Public License.
 */
package com.lagradost.cloudstream3.plugins

import android.app.Activity
import android.util.Log
import android.view.View
import java.util.ArrayList

/**
 * Name the plugin that puts a window over MIRA.
 *
 * Plugins are not separate apps: they load into MIRA's own process, so a vendor's page is a window
 * added to MIRA's activity and the app looks like it is showing it. Refusing plugin files by their
 * text caught the vendors measured so far and will always be one vendor behind.
 *
 * The first attempt wrapped the activity's window service and crashed the app: Android casts that
 * service to WindowManagerImpl and a wrapper is not that class. The second attempt swept every
 * window on a timer from the main thread and the app stopped answering input. So this build does
 * neither. It hooks the list the framework appends every added window to, so the check runs once
 * per added window, on the thread that added it, and nothing is removed: the only thing this build
 * does is write the class and the plugin into the log, so the next build can be built on a name
 * that was seen rather than a name that was guessed.
 *
 * The limit, stated rather than hidden: a plugin that draws inside MIRA's own content area instead
 * of adding a window of its own never reaches this hook.
 */
object PluginWindowGuard {
    private const val TAG = "MiraWindowGuard"

    private var hostLoader: ClassLoader? = null
    private var hooked = false

    fun start(host: Activity) {
        hostLoader = host.javaClass.classLoader
        if (hooked) return
        hooked = runCatching { hookWindowList() }.getOrElse { error ->
            Log.i(TAG, "window adds are not watched: ${error.javaClass.simpleName}")
            false
        }
        Log.i(TAG, "watching window adds: $hooked")
    }

    fun stop() {
        hostLoader = null
    }

    /** The framework keeps every added window in this one list, and appends to it as they arrive. */
    @Suppress("PrivateAPI")
    private fun hookWindowList(): Boolean {
        val cls = Class.forName("android.view.WindowManagerGlobal")
        val instance = cls.getMethod("getInstance").invoke(null)
        val field = cls.getDeclaredField("mViews").apply { isAccessible = true }
        val current = field.get(instance) as? ArrayList<View> ?: return false
        if (current is WatchedViews) return true
        val watched = WatchedViews(current.size + 8)
        watched.addAll(current)
        field.set(instance, watched)
        return true
    }

    private class WatchedViews(capacity: Int) : ArrayList<View>(capacity) {
        override fun add(element: View): Boolean {
            note(element)
            return super.add(element)
        }

        override fun add(index: Int, element: View) {
            note(element)
            super.add(index, element)
        }
    }

    /** One line per window that came from a plugin, with the class and the plugin that made it. */
    private fun note(view: View) {
        val loader = view.javaClass.classLoader ?: return
        val host = hostLoader
        if (host != null && loader === host) return
        if (loader === View::class.java.classLoader) return
        if (loader === ClassLoader.getSystemClassLoader()) return
        val who = PluginManager.pluginNameFor(loader) ?: "an unnamed loader"
        Log.i(TAG, "a window was added by $who: ${view.javaClass.name}")
    }
}
