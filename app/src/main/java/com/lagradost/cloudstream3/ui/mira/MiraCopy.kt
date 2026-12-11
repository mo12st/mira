package com.lagradost.cloudstream3.ui.mira

/**
 * The page's genre tags, in the language the page is read in. A tag the table does not know is
 * dropped instead of printed in English: an Arabic page does not mix its words, and a genre the
 * app cannot say is a line it does not draw.
 */
object MiraGenres {
    private val table = mapOf(
        "action" to "أكشن",
        "action & adventure" to "أكشن ومغامرة",
        "adventure" to "مغامرة",
        "animation" to "أنيميشن",
        "anime" to "أنيمي",
        "biography" to "سيرة",
        "comedy" to "كوميدي",
        "crime" to "جريمة",
        "documentary" to "وثائقي",
        "drama" to "دراما",
        "family" to "عائلي",
        "fantasy" to "فانتازيا",
        "game show" to "برنامج مسابقات",
        "history" to "تاريخي",
        "horror" to "رعب",
        "kids" to "أطفال",
        "mecha" to "ميكا",
        "medical" to "طبي",
        "music" to "موسيقى",
        "musical" to "غنائي",
        "mystery" to "غموض",
        "news" to "أخبار",
        "political" to "سياسي",
        "psychological" to "نفسي",
        "reality" to "واقعي",
        "romance" to "رومانسي",
        "school" to "مدرسي",
        "sci-fi" to "خيال علمي",
        "sci-fi & fantasy" to "خيال علمي وفانتازيا",
        "science fiction" to "خيال علمي",
        "short" to "قصير",
        "sitcom" to "كوميديا موقف",
        "slice of life" to "من الحياة",
        "soap" to "دراما مستمرة",
        "sport" to "رياضي",
        "supernatural" to "خارق للطبيعة",
        "talk" to "حواري",
        "thriller" to "إثارة",
        "tv movie" to "فيلم تلفزيوني",
        "war" to "حرب",
        "war & politics" to "حرب وسياسة",
        "western" to "غربي",
    )

    /** The Arabic word for a tag, or null when this app has no word for it. */
    fun arabic(tag: String): String? {
        val trimmed = tag.trim().trimEnd('.', ',', '،')
        if (trimmed.isEmpty()) return null
        table[trimmed.lowercase()]?.let { return it }
        // A tag an Arabic provider already sent in Arabic is the right language as it stands.
        if (trimmed.any { it in '\u0600'..'\u06FF' }) return trimmed
        return null
    }

    fun arabicAll(tags: List<String>): List<String> =
        tags.mapNotNull { arabic(it) }.distinct()
}

private val awardsWording = Regex(
    "(award|wins?|winner|won|nominat|festival|oscar|bafta|emmy|golden globe|جائزة|جوائز|ترشيح|ترشيحات)",
    RegexOption.IGNORE_CASE
)

/**
 * The page's plot, with the provider's bracketed bookkeeping taken out. A leading bracketed run is
 * an award tally, not a sentence, and a bracketed segment that talks about awards anywhere in the
 * text is the same junk. When nothing is left the plot is absent: the raw string never comes back.
 */
fun String?.asCleanPlot(): String? {
    var text = this
        ?.replace(Regex("<[^>]+>"), " ")
        ?.replace('\u00a0', ' ')
        ?.trim()
        ?: return null
    if (text.isEmpty()) return null
    text = text.replace(Regex("^[\\[(][^\\])]*[\\])]\\s*"), "")
    text = text.replace(Regex("\\[[^\\]]*\\]")) { m ->
        if (awardsWording.containsMatchIn(m.value)) " " else m.value
    }
    text = text.replace(Regex("\\([^)]*\\)")) { m ->
        if (awardsWording.containsMatchIn(m.value)) " " else m.value
    }
    text = text.replace(Regex("\\s+"), " ").trim()
    return text.ifEmpty { null }
}

/**
 * Two lines, split at the space nearest the middle, so the second line is never a stub. A wrapped
 * title that leaves one word alone under a long first line reads as a mistake, and on a page the
 * title is the first thing read. The details hero and the home hero both set their break here, so
 * a title breaks in the same place on both screens.
 */
internal fun balancedTwoLines(text: String): String {
    val t = text.trim()
    if (t.length < 16) return t
    val spaces = t.indices.filter { t[it] == ' ' }
    if (spaces.isEmpty()) return t
    val half = t.length / 2
    val cut = spaces.minByOrNull { kotlin.math.abs(it - half) } ?: return t
    val first = t.substring(0, cut).trim()
    val second = t.substring(cut + 1).trim()
    if (first.isEmpty() || second.isEmpty()) return t
    return first + "\n" + second
}
