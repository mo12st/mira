/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text of the GNU General Public License.
 */
package com.lagradost.cloudstream3.plugins

import android.util.Log
import android.view.WindowManager
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.Collections

/**
 * Measurement, not a boundary.
 *
 * A source that wants the screen has to get there through something the app owns: the app's
 * current activity (a global any plugin can read) or a window manager to attach a dialog to. This
 * records both, with the plugin that reached for them and when relative to its own load, so the
 * question "how many of the installed sources post UI, and when" gets a counted answer instead of
 * a guess from the one that was caught doing it.
 *
 * It is only in the audit build. The activity getter is on a hot path, so the common case (app code
 * reading it) costs one stack trace and returns without recording.
 */
object PluginUiAudit {
    private const val TAG = "MiraUiAudit"
    private val appLoader = PluginUiAudit::class.java.classLoader
    private val started = System.currentTimeMillis()
    private val seen = Collections.synchronizedSet(HashSet<String>())
    private val pluginNames = Collections.synchronizedMap(HashMap<String, String>())
    private val touched = Collections.synchronizedMap(HashMap<String, Int>())

    @Volatile
    private var lastLoadEnd = 0L

    @Volatile
    private var loadCount = 0

    /** Which source a plugin class belongs to, from the manifest the loader already read. */
    fun register(pluginClassName: String?, internalName: String) {
        if (pluginClassName.isNullOrBlank()) return
        pluginNames[pluginClassName] = internalName
    }

    fun onLoadStart(internalName: String) {
        Log.i(TAG, "load-start $internalName at=${System.currentTimeMillis() - started}ms")
    }

    fun onLoadEnd(internalName: String) {
        lastLoadEnd = System.currentTimeMillis()
        loadCount++
        Log.i(TAG, "load-end $internalName at=${System.currentTimeMillis() - started}ms")
    }

    /**
     * True when the class cannot be seen by the app's own class loader, which is what a plugin's
     * class looks like: plugins are loaded from their own dex by a child loader.
     */
    private fun isPluginClass(className: String): Boolean {
        if (className.startsWith("java.") || className.startsWith("javax.") ||
            className.startsWith("android.") || className.startsWith("androidx.") ||
            className.startsWith("kotlin.") || className.startsWith("kotlinx.") ||
            className.startsWith("com.lagradost.cloudstream3")
        ) return false
        return try {
            Class.forName(className, false, appLoader)
            false
        } catch (t: Throwable) {
            true
        }
    }

    private fun phase(): String {
        if (PluginHostContext.loadingSource) return "during-load"
        val since = System.currentTimeMillis() - lastLoadEnd
        return if (lastLoadEnd > 0 && since < 20_000) "after-load+${since}ms" else "later+${since}ms"
    }

    private fun sourceOf(className: String): String {
        pluginNames[className]?.let { return it }
        val pkg = className.substringBeforeLast('.', className)
        pluginNames.entries.firstOrNull { pkg.startsWith(it.key.substringBeforeLast('.', it.key)) }
            ?.let { return it.value }
        return pkg
    }

    private fun record(kind: String, frame: StackTraceElement) {
        val source = sourceOf(frame.className)
        val where = "${frame.className.substringAfterLast('.')}.${frame.methodName}:${frame.lineNumber}"
        if (!seen.add("$kind|$source|$where")) return
        touched[source] = (touched[source] ?: 0) + 1
        Log.i(
            TAG,
            "$kind source=$source where=$where phase=${phase()} " +
                "at=${System.currentTimeMillis() - started}ms loads=$loadCount"
        )
    }

    private val known = listOf(
        "java.", "javax.", "android.", "androidx.", "kotlin.", "kotlinx.",
        "com.lagradost.cloudstream3", "dalvik.", "sun.", "libcore."
    )

    private fun looksForeign(className: String) = known.none { className.startsWith(it) }

    /**
     * Called from the app's activity global.
     *
     * The first version only looked at the immediate caller, and it recorded nothing for a run in
     * which a source demonstrably posted over the app: a source that goes through one app-side
     * helper is missed by that. So the whole stack is scanned for a class the app's loader cannot
     * see, and the frames around it are kept, which is what names the path.
     */
    fun onActivityRead() {
        val frames = Thread.currentThread().stackTrace
        // Cheap pass first: app code is the common case and costs only string prefixes.
        if (frames.none { looksForeign(it.className) }) return
        val foreign = frames.filter { looksForeign(it.className) && isPluginClass(it.className) }
        if (foreign.isEmpty()) return
        val top = foreign.first()
        val source = sourceOf(top.className)
        val trail = frames.take(8).joinToString(" <- ") {
            "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
        }
        if (!seen.add("activity-read|$source|$trail")) return
        touched[source] = (touched[source] ?: 0) + 1
        Log.i(
            TAG,
            "activity-read source=$source where=${top.className}.${top.methodName}:${top.lineNumber} " +
                "phase=${phase()} at=${System.currentTimeMillis() - started}ms trail=$trail"
        )
    }

    /** Called for a window manager the app hands out; only the attach calls are interesting. */
    fun wrapWindowManager(real: WindowManager): WindowManager {
        val handler = InvocationHandler { _, method, args ->
            if (method.name == "addView" || method.name == "updateViewLayout") {
                val caller = Thread.currentThread().stackTrace.firstOrNull {
                    isPluginClass(it.className)
                }
                if (caller != null) record("window-${method.name}", caller)
            }
            try {
                method.invoke(real, *(args ?: emptyArray()))
            } catch (e: InvocationTargetException) {
                throw e.targetException
            }
        }
        return try {
            Proxy.newProxyInstance(
                appLoader,
                arrayOf(WindowManager::class.java),
                handler
            ) as WindowManager
        } catch (t: Throwable) {
            Log.w(TAG, "could not wrap the window manager: $t")
            real
        }
    }

    /** One line per source that reached for the screen, so the count is readable in the log. */
    fun summary(stage: String) {
        val count = touched.size
        Log.i(TAG, "SUMMARY stage=$stage sources-that-posted-ui=$count loads=$loadCount")
        touched.entries.sortedByDescending { it.value }.forEach { (source, hits) ->
            Log.i(TAG, "SUMMARY source=$source hits=$hits")
        }
    }
}
