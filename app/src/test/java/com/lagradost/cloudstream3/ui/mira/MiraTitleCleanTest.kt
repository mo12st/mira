package com.lagradost.cloudstream3.ui.mira

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The provider writes a listing name as a file name. These are the shapes seen in the wild, and the
 * one that shipped as a hero title was the first of them.
 */
class MiraTitleCleanTest {

    private fun clean(raw: String) = MiraTitleClean.clean(raw)

    @Test
    fun anEpisodeOfASeriesIsTheSeries() {
        assertEquals(
            "Magic Knight Rayearth" to 2026,
            clean("Magic Knight Rayearth (2026) - الحلقة 10 TV")
        )
    }

    @Test
    fun aBracketedYearMovesOutOfTheName() {
        assertEquals("Avatar: Fire and Ash" to 2025, clean("Avatar: Fire and Ash (2025)"))
    }

    @Test
    fun anArabicEpisodeMarkerGoes() {
        assertEquals("مسلسل" to null, clean("مسلسل الحلقة 5"))
    }

    @Test
    fun anEpisodeCodeGoes() {
        assertEquals("Breaking Bad" to null, clean("Breaking Bad S01E01 1080p"))
        assertEquals("The Bear" to null, clean("The Bear - EP3"))
    }

    @Test
    fun aYearBehindATagStillBecomesTheYear() {
        assertEquals("Dune" to 2021, clean("Dune | 2021 | HD"))
    }

    @Test
    fun aNumberThatIsPartOfTheNameStays() {
        assertEquals("Blade Runner 2049" to null, clean("Blade Runner 2049"))
        assertEquals("Ocean's 11" to null, clean("Ocean's 11"))
    }

    @Test
    fun aNameWithNoMarkersIsUntouched() {
        assertEquals("Спіраль" to 2026, clean("Спіраль (2026)"))
        assertEquals("The Studio" to null, clean("The Studio"))
    }
}
