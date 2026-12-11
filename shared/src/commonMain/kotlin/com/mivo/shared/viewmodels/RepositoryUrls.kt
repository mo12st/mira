package com.mivo.shared.viewmodels

/**
 * The same repository can arrive under several spellings: the plain https url, the
 * cloudstreamrepo:// one, and the same again with or without a trailing slash. All of them
 * resolve to the same repo.json, so they are the same repository.
 *
 * Comparing raw strings let a second copy in, and the app then showed two rows with one name
 * where the user could not tell which switch belonged to which row. Comparing the address after
 * the scheme is what makes them the same thing. A refresh rewrites the stored url into whatever
 * the repository itself reports, which is how two entries can end up carrying one url and one
 * switch between them.
 */
fun normalizeRepositoryUrl(url: String): String =
    url.trim()
        .removePrefix("cloudstreamrepo://")
        .removePrefix("https://")
        .removePrefix("http://")
        .removeSuffix("/")
