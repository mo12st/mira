/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 * It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
 * See the LICENSE file for the full text.
 */
package com.lagradost.cloudstream3.ui.mira

/**
 * A provider writes its listing name as a file name, not as a title: "Magic Knight Rayearth (2026)
 * - الحلقة 10 TV" is an episode of a series, and none of that belongs on a card. This turns that
 * into the name of the thing being offered, and hands back the year separately so it can sit on the
 * meta line instead of inside the name.
 *
 * It only removes what it can identify. A name it does not recognise comes back as it went in, with
 * its whitespace tidied, because a wrongly trimmed title is worse than a long one.
 */
object MiraTitleClean {

    /** A bracketed year, anywhere: it is metadata, never part of the name. */
    private val bracketedYear = Regex("""\(\s*((?:19|20)\d{2})\s*\)""")

    /**
     * A year behind a separator at the end of the name ("Dune | 2021"). A bare number at the end is
     * not taken: "Blade Runner 2049" is a title, not a release year.
     */
    private val separatorYear = Regex("""\s*[-|–—]\s*((?:19|20)\d{2})\s*$""")

    /**
     * An episode marker at the end, in either language: "الحلقة 10", "حلقة 10", "EP10", "E10",
     * "Episode 10", and the same behind a separator. A bare number is only a marker when a
     * separator stands in front of it ("- 10", "| 10"), so "Blade Runner 2049" keeps its number.
     */
    private val episodeMarker = Regex(
        """(?i)\s*(?:[-|–—:]\s*)?(?:(?:الحلقة|حلقة|episode|ep|e)\s*\.?\s*\d+(?:\s*[-–—]\s*\d+)?|s\d{1,2}\s*e\d{1,3}|[-|–—]\s*\d{1,3})\s*$"""
    )

    /** Release tags a listing carries after the episode number. */
    private val releaseTag = Regex(
        """(?i)\s*(?:[-|–—]\s*)?(?:tv|hd|sd|web[- ]?dl|webrip|bluray|brrip|hdtv|1080p|720p|480p|4k)\s*$"""
    )

    /** Separators left dangling at either end once the rest is gone. */
    private val danglingSeparator = Regex("""^\s*[-|–—:]+\s*|\s*[-|–—:]+\s*$""")

    /** Repeated separators and runs of spaces left behind by the removals. */
    private val doubleSeparator = Regex("""\s*([-|–—])\s*(?:[-|–—]\s*)+""")
    private val spacedSeparator = Regex("""\s*([-|–—])\s*""")
    private val extraSpace = Regex("""\s{2,}""")

    /**
     * @return the display name and the release year the raw name carried, if any.
     */
    fun clean(raw: String): Pair<String, Int?> {
        var name = raw.trim()
        var year: Int? = null

        bracketedYear.find(name)?.let { match ->
            year = match.groupValues[1].toIntOrNull()
            name = name.removeRange(match.range)
        }
        if (year == null) {
            separatorYear.find(name)?.let { match ->
                year = match.groupValues[1].toIntOrNull()
                name = name.removeRange(match.range)
            }
        }

        // The tag comes off before the episode marker, because it sits after it ("… الحلقة 10 TV"),
        // and the pair repeats: a listing can carry a tag, an episode and another tag.
        repeat(2) {
            name = releaseTag.replace(name, "")
            name = episodeMarker.replace(name, "")
        }
        name = releaseTag.replace(name, "")
        // "Dune | 2021 | HD" only shows its year once the tag behind it is gone.
        if (year == null) {
            separatorYear.find(name)?.let { match ->
                year = match.groupValues[1].toIntOrNull()
                name = name.removeRange(match.range)
            }
        }

        name = doubleSeparator.replace(name, " $1 ")
        name = spacedSeparator.replace(name, " $1 ")
        name = danglingSeparator.replace(name, "")
        name = extraSpace.replace(name, " ").trim()

        // A name that was nothing but its markers keeps the raw text: something must be shown, and
        // an empty card is worse than an untidy one.
        if (name.isEmpty()) return raw.trim() to year
        return name to year
    }
}
