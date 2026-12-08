package com.lagradost.cloudstream3.ui.result

import android.widget.Toast
import androidx.fragment.app.Fragment
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainActivity
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.Resource
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe

/**
 * When the chosen source cannot load a title, look for the same title on the other
 * installed sources and open the first one that can serve it.
 *
 * Only an exact name match counts, so it can never substitute a different show, and
 * each title is tried once per failing source so a chain of failures cannot loop.
 */
object ResultFailover {
    private val attempts = mutableSetOf<String>()

    fun tryAnotherSource(fragment: Fragment, title: String, fromApi: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        if (!attempts.add(fromApi + "|" + cleanTitle.lowercase())) return

        ioSafe {
            val wanted = cleanTitle.lowercase()
            for (api in APIHolder.allProviders) {
                if (api.name == fromApi) continue

                val results = try {
                    api.search(cleanTitle)
                } catch (t: Throwable) {
                    logError(t)
                    null
                } ?: continue

                val match = results.firstOrNull {
                    it.name.trim().lowercase() == wanted && it.url.isNotBlank()
                } ?: continue

                val loaded = try {
                    api.load(match.url)
                } catch (t: Throwable) {
                    logError(t)
                    null
                }
                val response = (loaded as? Resource.Success<*>)?.value as? LoadResponse ?: continue
                if (response.comingSoon) continue

                val ctx = fragment.activity ?: return@ioSafe
                ctx.runOnUiThread {
                    Toast.makeText(
                        ctx,
                        ctx.getString(R.string.mira_failover_message, fromApi, api.name),
                        Toast.LENGTH_LONG
                    ).show()
                    (ctx as? MainActivity)?.loadPopup(match)
                }
                return@ioSafe
            }
        }
    }
}
