package com.news360.app.core

import java.security.MessageDigest

/** Pure-Kotlin text helpers (no Android dependencies, so they are unit-testable). */

fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

private val WHITESPACE = Regex("\\s+")

fun wordCount(s: String): Int = if (s.isBlank()) 0 else s.trim().split(WHITESPACE).size

/** Truncates to at most [max] words, appending an ellipsis when something was cut. */
fun limitWords(text: String, max: Int): String {
    val words = text.trim().split(WHITESPACE).filter { it.isNotEmpty() }
    if (words.size <= max) return words.joinToString(" ")
    return words.take(max).joinToString(" ").trimEnd(',', ';', ':', '-') + "…"
}

object ExtractiveSummarizer {
    private val sentenceSplit = Regex("(?<=[.!?।])\\s+")
    private val digit = Regex("\\d")

    fun sentences(text: String): List<String> =
        text.trim().split(sentenceSplit).map { it.trim() }.filter { it.isNotEmpty() }

    /** First whole sentences of the publisher's own excerpt, up to [maxWords]. Not AI. */
    fun summarize(text: String, maxWords: Int): String {
        if (text.isBlank()) return ""
        val sb = StringBuilder()
        var words = 0
        for (s in sentences(text)) {
            val w = wordCount(s)
            if (words + w > maxWords) {
                if (words == 0) sb.append(limitWords(s, maxWords))
                break
            }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(s)
            words += w
        }
        return sb.toString().trim()
    }

    /** Sentences from the excerpt that contain figures. */
    fun facts(text: String, max: Int = 4): List<String> =
        sentences(text).filter { digit.containsMatchIn(it) }.map { limitWords(it, 35) }.take(max)
}

/** Title tokenisation and similarity used to group coverage of the same event. */
object Grouping {
    private val splitter = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val stop = setOf(
        "the", "and", "for", "with", "from", "that", "this", "has", "have", "are", "was", "were",
        "will", "its", "into", "after", "over", "amid", "says", "say", "said", "new", "more", "than",
        "his", "her", "their", "about", "out", "not", "but", "who", "what", "why", "how", "can",
        "live", "updates", "update", "news", "india", "indian", "you", "all", "may", "your", "one",
        "के", "में", "का", "की", "को", "से", "पर", "और", "ने", "है", "हैं", "भी", "एक", "यह", "कि", "लाइव",
    )

    fun tokens(title: String): List<String> =
        title.lowercase().split(splitter)
            .filter { it.length >= 3 || (it.length >= 2 && it.any { c -> c.code > 127 }) }
            .filter { it !in stop }
            .map { if (it.length > 4 && it.endsWith("s") && it.all { c -> c.code < 128 }) it.dropLast(1) else it }
            .distinct()

    fun isSameStory(shared: Int, jaccard: Double): Boolean =
        (shared >= 3 && jaccard >= 0.4) || (shared >= 2 && jaccard >= 0.66)
}

object Breaking {
    private val re = Regex("(?i)(\\bbreaking\\b|\\bjust in\\b|news alert|ब्रेकिंग)")
    fun hint(title: String): Boolean = re.containsMatchIn(title)
}
