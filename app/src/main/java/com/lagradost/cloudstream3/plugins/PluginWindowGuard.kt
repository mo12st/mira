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
import android.view.WindowManager
import java.lang.reflect.Proxy

/**
 * A plugin does not put its own page over MIRA.
 *
 * Plugins are not separate apps: they are loaded into MIRA's own process, so a vendor's donation
 * page is not somebody else's window, it is a window added to MIRA's activity, and the app looked
 * like it was showing it. Refusing the plugin files by their text caught two vendors and would
 * always be one vendor behind.
 *
 * So the activity hands out a guarded window service instead of the real one. Every window a
 * dialog, a popup or a WebView tries to add is inspected first: if the view that carries it comes
 * from a plugin's class loader, it is not added, and the log names the plugin that tried. MIRA's
 * own windows and the framework's own dialogs come from the app's class loader and pass through
 * untouched.
 *
 * The limit, stated rather than hidden: a plugin that draws inside MIRA's own content area instead
 * of adding a window of its own is not caught here. The plugin text list stays as the first line
 * for the vendors already measured.
 */
object PluginWindowGuard {
    private const val TAG = "MiraWindowGuard"

    fun wrap(activity: Activity, real: WindowManager): WindowManager {
        val loader = WindowManager::class.java.classLoader
        return Proxy.newProxyInstance(loader, arrayOf(WindowManager::class.java)) { _, method, args ->
            val safeArgs = args ?: emptyArray()
            if (method.name == "addView" && safeArgs.isNotEmpty()) {
                val view = safeArgs[0] as? View
                if (view != null && fromPlugin(view, activity)) {
                    val who = PluginManager.pluginNameFor(view.javaClass.classLoader)
                        ?: view.javaClass.name
                    Log.i(TAG, "refused a window from $who: a plugin does not put its page over MIRA")
                    return@newProxyInstance null
                }
            }
            method.invoke(real, *safeArgs)
        } as WindowManager
    }

    /** A plugin's classes come from its own loader, never the app's and never the framework's. */
    private fun fromPlugin(view: View, activity: Activity): Boolean {
        val loader = view.javaClass.classLoader ?: return false
        if (loader === activity.javaClass.classLoader) return false
        if (loader === WindowManager::class.java.classLoader) return false
        if (loader === ClassLoader.getSystemClassLoader()) return false
        return true
    }
}
