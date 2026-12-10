/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text of the GNU General Public License.
 */
package com.lagradost.cloudstream3.plugins

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import java.lang.reflect.Field

/**
 * A plugin does not put its own page over MIRA.
 *
 * Plugins are not separate apps: they are loaded into MIRA's own process, so a vendor's donation
 * page is a window added to MIRA's activity, and the app looked like it was showing it. Refusing
 * plugin files by their text caught two vendors and would always be one vendor behind.
 *
 * The first attempt at this wrapped the activity's window service and crashed the app: Android's
 * own PhoneWindow casts that service to WindowManagerImpl, and a wrapper is not that class. So
 * nothing is substituted here. The app instead watches the windows that exist, and a window whose
 * view comes from a plugin's class loader is removed and the plugin is named in the log.
 *
 * The limit, stated rather than hidden: a plugin that draws inside MIRA's own content area instead
 * of adding a window of its own is not caught here. The plugin text list stays as the first line
 * for the vendors already measured.
 */
object PluginWindowGuard {
    private const val TAG = "MiraWindowGuard"
    private const val EVERY_MS = 700L
    private const val FOR_MS = 90_000L

    private val handler = Handler(Looper.getMainLooper())
    private var activity: Activity? = null
    private var stoppedAt = 0L

    fun start(host: Activity) {
        activity = host
        stoppedAt = System.currentTimeMillis() + FOR_MS
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed(check, EVERY_MS)
    }

    fun stop() {
        activity = null
        handler.removeCallbacksAndMessages(null)
    }

    private val check = object : Runnable {
        override fun run() {
            val host = activity
            if (host == null || host.isFinishing) return
            sweep(host)
            if (System.currentTimeMillis() < stoppedAt) {
                handler.postDelayed(this, EVERY_MS)
            }
        }
    }

    /** Every window the process holds, so a window that is not MIRA's own can be found. */
    @Suppress("PrivateAPI")
    private fun windows(): List<View> = runCatching {
        val cls = Class.forName("android.view.WindowManagerGlobal")
        val instance = cls.getMethod("getInstance").invoke(null)
        val field: Field = cls.getDeclaredField("mViews").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (field.get(instance) as? List<View>).orEmpty()
    }.getOrDefault(emptyList())

    private fun sweep(host: Activity) {
        for (view in windows()) {
            if (!fromPlugin(view, host)) continue
            val who = PluginManager.pluginNameFor(view.javaClass.classLoader)
                ?: view.javaClass.name
            Log.i(TAG, "removing a window from $who: a plugin does not put its page over MIRA")
            runCatching {
                host.windowManager.removeViewImmediate(view)
            }.onFailure {
                Log.i(TAG, "could not remove the window from $who: ${it.javaClass.simpleName}")
            }
        }
    }

    /** A plugin's classes come from its own loader, never the app's and never the framework's. */
    private fun fromPlugin(view: View, host: Activity): Boolean {
        val loader = view.javaClass.classLoader ?: return false
        if (loader === host.javaClass.classLoader) return false
        if (loader === View::class.java.classLoader) return false
        if (loader === ClassLoader.getSystemClassLoader()) return false
        return true
    }
}
