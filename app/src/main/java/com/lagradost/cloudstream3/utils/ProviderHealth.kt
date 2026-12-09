/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3 or any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.utils

import java.util.concurrent.ConcurrentHashMap

/** What one provider has done lately, in memory only. */
data class ProviderHealthSnapshot(
    val name: String,
    val calls: Int,
    val successes: Int,
    val failures: Int,
    val timeouts: Int,
    val lastError: String?,
    val lastDurationMs: Long,
    val lastSeenAt: Long,
) {
    /** A provider that has timed out or thrown at least once is not trustworthy for a budget. */
    val isDegraded: Boolean get() = timeouts > 0 || failures > 0
}

/**
 * Records how each provider behaves, so a slow or dead one is a fact instead of a guess.
 *
 * Nothing here changes what a provider returns; it only counts. The counters are what the health
 * list reads and what the logs quote when a screen is slow, and they are the only place that
 * knows which source was late.
 */
object ProviderHealth {
    private class Stats {
        var calls = 0
        var successes = 0
        var failures = 0
        var timeouts = 0
        var lastError: String? = null
        var lastDurationMs = 0L
        var lastSeenAt = 0L
    }

    private val stats = ConcurrentHashMap<String, Stats>()

    fun success(name: String, durationMs: Long) = record(name, durationMs) { s ->
        s.successes++
        s.lastError = null
    }

    fun failure(name: String, durationMs: Long, error: Throwable?) = record(name, durationMs) { s ->
        s.failures++
        s.lastError = error?.let { "${it.javaClass.simpleName}: ${it.message}" }
    }

    fun timeout(name: String, durationMs: Long) = record(name, durationMs) { s ->
        s.timeouts++
        s.lastError = "timeout after ${durationMs}ms"
    }

    private inline fun record(name: String, durationMs: Long, block: (Stats) -> Unit) {
        val s = stats.getOrPut(name) { Stats() }
        synchronized(s) {
            s.calls++
            s.lastDurationMs = durationMs
            s.lastSeenAt = System.currentTimeMillis()
            block(s)
        }
    }

    /** Worst first: timeouts and failures, then the slowest. */
    fun snapshot(): List<ProviderHealthSnapshot> = stats.map { (name, s) ->
        synchronized(s) {
            ProviderHealthSnapshot(
                name = name,
                calls = s.calls,
                successes = s.successes,
                failures = s.failures,
                timeouts = s.timeouts,
                lastError = s.lastError,
                lastDurationMs = s.lastDurationMs,
                lastSeenAt = s.lastSeenAt,
            )
        }
    }.sortedWith(
        compareByDescending<ProviderHealthSnapshot> { it.timeouts + it.failures }
            .thenByDescending { it.lastDurationMs }
            .thenBy { it.name }
    )

    /** One line for the log: how many providers answered, how many did not, and who was worst. */
    fun summaryLine(): String {
        val all = snapshot()
        if (all.isEmpty()) return "provider health: nothing recorded"
        val degraded = all.filter { it.isDegraded }
        val worst = all.firstOrNull()
        return "provider health: ${all.size} providers, ${degraded.size} degraded, " +
            "worst ${worst?.name} ${worst?.lastDurationMs}ms ${worst?.lastError ?: ""}".trim()
    }

    fun clear() = stats.clear()
}
