/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 */
package com.lagradost.cloudstream3.ui.search

/**
 * Which sources a merged search card came from. The screen fills this while it merges the
 * per-source lists; the card reads it back so a title that several sources have names them all.
 */
object MiraSearchSources {
    private val sources = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    fun clear() = sources.clear()

    fun remember(url: String?, names: List<String>) {
        if (url.isNullOrBlank()) return
        if (names.size > 1) sources[url] = names.toList() else sources.remove(url)
    }

    fun of(url: String?): List<String> {
        if (url.isNullOrBlank()) return emptyList()
        return sources[url] ?: emptyList()
    }
}
