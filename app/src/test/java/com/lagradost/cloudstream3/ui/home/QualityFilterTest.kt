/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.home

import com.lagradost.cloudstream3.TvType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityFilterTest {
    private val poster = "https://example.com/poster.jpg"

    @Test
    fun lowRatingIsHidden() {
        assertTrue(QualityFilter.isWeak(TvType.TvSeries, poster, TitleRating(rating = 5.9)))
        assertFalse(QualityFilter.isWeak(TvType.TvSeries, poster, TitleRating(rating = 6.0)))
    }

    @Test
    fun fewVotesIsHiddenOnlyWhenRatingIsKnown() {
        assertTrue(QualityFilter.isWeak(TvType.TvSeries, poster, TitleRating(rating = 7.0, votes = 199)))
        assertFalse(QualityFilter.isWeak(TvType.TvSeries, poster, TitleRating(rating = 7.0, votes = 200)))
        assertFalse(QualityFilter.isWeak(TvType.TvSeries, poster, TitleRating(votes = 10)))
    }

    @Test
    fun shortFilmIsHiddenButShortSeriesIsNot() {
        assertTrue(QualityFilter.isWeak(TvType.Movie, poster, TitleRating(runtimeMinutes = 59)))
        assertTrue(QualityFilter.isWeak(TvType.AnimeMovie, poster, TitleRating(runtimeMinutes = 30)))
        assertFalse(QualityFilter.isWeak(TvType.Movie, poster, TitleRating(runtimeMinutes = 60)))
        assertFalse(QualityFilter.isWeak(TvType.TvSeries, poster, TitleRating(runtimeMinutes = 20)))
        assertFalse(QualityFilter.isWeak(TvType.Movie, poster, TitleRating()))
    }

    @Test
    fun missingPosterIsHidden() {
        assertTrue(QualityFilter.isWeak(TvType.Movie, null, TitleRating()))
        assertTrue(QualityFilter.isWeak(TvType.Movie, "  ", TitleRating()))
        assertFalse(QualityFilter.isWeak(TvType.Movie, poster, TitleRating()))
    }

    @Test
    fun missingPlotIsHiddenOnlyWhenKnownToBeMissing() {
        assertTrue(QualityFilter.isWeak(TvType.Movie, poster, TitleRating(hasPlot = false)))
        assertFalse(QualityFilter.isWeak(TvType.Movie, poster, TitleRating(hasPlot = null)))
    }

    @Test
    fun unknownValuesHideNothing() {
        assertFalse(QualityFilter.isWeak(null, poster, TitleRating()))
    }
}
