/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.home

import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import kotlinx.coroutines.CancellationException

/** What a rating source knows about one title. Null means unknown. */
data class TitleRating(
    /** Score from 0 to 10. */
    val rating: Double? = null,
    val votes: Int? = null,
    val runtimeMinutes: Int? = null,
    val hasPlot: Boolean? = null,
)

/** Looks up rating facts for a title by its id (the item url). */
interface RatingSource {
    suspend fun ratingFor(titleId: String): TitleRating
}

/** Default source: every value is unknown, so the rating rules hide nothing. */
object UnknownRatingSource : RatingSource {
    override suspend fun ratingFor(titleId: String): TitleRating = TitleRating()
}

/** Hides weak titles from home lists. A value that is unknown never hides a title. */
object QualityFilter {
    const val MIN_RATING = 6.0
    const val MIN_VOTES = 200
    const val MIN_FILM_MINUTES = 60

    /** True when the title should be hidden. */
    fun isWeak(type: TvType?, posterUrl: String?, rating: TitleRating): Boolean {
        val score = rating.rating
        if (score != null && score < MIN_RATING) return true
        val votes = rating.votes
        if (score != null && votes != null && votes < MIN_VOTES) return true
        val minutes = rating.runtimeMinutes
        val isFilm = type == TvType.Movie || type == TvType.AnimeMovie
        if (isFilm && minutes != null && minutes < MIN_FILM_MINUTES) return true
        if (posterUrl.isNullOrBlank()) return true
        if (rating.hasPlot == false) return true
        return false
    }

    suspend fun filterItems(
        items: List<SearchResponse>,
        source: RatingSource,
    ): List<SearchResponse> = items.filter { item ->
        !isWeak(item.type, item.posterUrl, ratingOrUnknown(source, item.url))
    }

    suspend fun filterSections(
        sections: List<HomeSection>,
        source: RatingSource,
    ): List<HomeSection> = sections.map { section ->
        HomeSection(
            name = section.name,
            items = filterItems(section.items, source),
            hasNext = section.hasNext,
            source = section.source,
        )
    }

    /** A failing rating source must not break the home screen, so its errors count as unknown. */
    private suspend fun ratingOrUnknown(source: RatingSource, titleId: String): TitleRating =
        try {
            source.ratingFor(titleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TitleRating()
        }
}
