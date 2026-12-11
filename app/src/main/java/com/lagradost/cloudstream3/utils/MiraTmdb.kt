package com.lagradost.cloudstream3.utils

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.mira.hasArabicScript
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An Arabic synopsis from the metadata source, when the person has given the app a TMDB key. The
 * app never translates a provider's copy and never writes a replacement: either the metadata source
 * has Arabic for this title, or the page carries no synopsis at all.
 */
object MiraTmdb {
    private const val SEARCH = "https://api.themoviedb.org/3/search/multi"

    @Serializable
    data class SearchResult(
        @JsonProperty("results") @SerialName("results") val results: List<Item>? = null,
    )

    @Serializable
    data class Item(
        @JsonProperty("id") @SerialName("id") val id: Int? = null,
        @JsonProperty("media_type") @SerialName("media_type") val mediaType: String? = null,
        @JsonProperty("overview") @SerialName("overview") val overview: String? = null,
        @JsonProperty("title") @SerialName("title") val title: String? = null,
        @JsonProperty("name") @SerialName("name") val name: String? = null,
        @JsonProperty("original_title") @SerialName("original_title") val originalTitle: String? = null,
        @JsonProperty("original_name") @SerialName("original_name") val originalName: String? = null,
    )

    /**
     * The Arabic overview for [title], or null when there is no key, the title is not on the
     * metadata source, or it has no Arabic overview there. The multi search answers in the language
     * asked for, so a title without Arabic comes back empty rather than in English.
     */
    suspend fun arabicOverview(title: String, isSeries: Boolean): String? {
        if (title.isBlank()) return null
        val key = MiraKeys.tmdb()
        if (key.isBlank()) return null
        return try {
            val response = app.get(
                SEARCH,
                params = mapOf(
                    "api_key" to key,
                    "query" to title,
                    "language" to "ar-SA",
                    "include_adult" to "false",
                ),
                cacheTime = 60 * 24,
            )
            val wanted = if (isSeries) "tv" else "movie"
            response.parsed<SearchResult>().results
                ?.firstOrNull { it.mediaType == wanted && !it.overview.isNullOrBlank() }
                ?.overview
                ?.takeIf { it.isNotBlank() && it.hasArabicScript() }
        } catch (e: Exception) {
            logError(e)
            null
        }
    }
}
