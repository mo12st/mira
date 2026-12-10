package com.mira.shared.viewmodels

/**
 * The same repository can arrive under two spellings: the plain https url and the
 * cloudstreamrepo:// one, which both resolve to the same repo.json. Comparing the raw strings
 * lets a second copy in, and two rows with one name and two switches is worse than no switch:
 * the user cannot tell which one he turned off.
 */
fun normalizeRepositoryUrl(url: String): String =
    url.trim().removePrefix("cloudstreamrepo://")
