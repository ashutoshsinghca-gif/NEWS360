package com.news360.app.domain

import com.news360.app.data.local.ArticleItem

private const val HOUR = 3_600_000L

val ArticleItem.id: String get() = article.id

/** Breaking = flagged by the publisher's wording (recent) or reported by 4+ publishers within the last hours. */
fun ArticleItem.isBreaking(now: Long = System.currentTimeMillis()): Boolean {
    val a = article
    val e = event
    return (a.breakingHint && now - a.publishedAt < 6 * HOUR) ||
        (e != null && e.sourceCount >= 4 && now - e.lastUpdatedAt < 2 * HOUR && now - a.publishedAt < 3 * HOUR)
}

val ArticleItem.publisherCount: Int get() = event?.sourceCount ?: 1

/** Headline in the user's language if a translation exists (original stays available on the detail screen). */
fun ArticleItem.displayTitle(lang: String): String {
    val s = summary
    return if (s != null && s.translatedLang == lang && !s.translatedTitle.isNullOrBlank()) s.translatedTitle else article.title
}

fun ArticleItem.displayShort(lang: String): String? {
    val s = summary ?: return null
    return if (s.translatedLang == lang && !s.translatedShort.isNullOrBlank()) s.translatedShort else s.shortText
}

fun ArticleItem.isTranslated(lang: String): Boolean {
    val s = summary ?: return false
    return s.translatedLang == lang && !s.translatedTitle.isNullOrBlank()
}
