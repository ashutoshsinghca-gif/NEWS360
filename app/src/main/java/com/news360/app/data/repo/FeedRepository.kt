package com.news360.app.data.repo

import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.domain.isBreaking
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

const val FILTER_ALL = "all"
const val FILTER_BREAKING = "breaking"

/** Builds the personalised, de-duplicated feed shown on Home (one card per story, with publisher count). */
@Singleton
class FeedRepository @Inject constructor(
    private val articleDao: ArticleDao,
    private val categoryDao: CategoryDao,
    private val prefs: PreferencesRepository,
) {
    /** [quickFilter] is [FILTER_ALL], [FILTER_BREAKING] or a category id. */
    fun observeFeed(quickFilter: Flow<String>): Flow<List<ArticleItem>> =
        combine(articleDao.observeLatest(800), prefs.flow, categoryDao.observeAll(), quickFilter) { items, p, cats, q ->
            val enabled = cats.filter { it.enabled }.map { it.id }.toSet()
            build(items, p, enabled, q)
        }.flowOn(Dispatchers.Default)

    private fun build(items: List<ArticleItem>, p: UserPreference, enabledCats: Set<String>, q: String): List<ArticleItem> {
        val now = System.currentTimeMillis()
        val excluded = p.excludedTopics.map { it.lowercase() }.filter { it.isNotBlank() }
        val filtered = items.filter { i ->
            val a = i.article
            i.source?.enabled != false &&
                (p.preferredCountries.isEmpty() || a.country in p.preferredCountries) &&
                (p.preferredSources.isEmpty() || a.sourceId in p.preferredSources) &&
                (p.preferredLanguages.isEmpty() || a.language in p.preferredLanguages) &&
                when (q) {
                    FILTER_ALL -> enabledCats.isEmpty() || a.category in enabledCats
                    FILTER_BREAKING -> i.isBreaking(now)
                    else -> a.category == q
                } &&
                (excluded.isEmpty() || excluded.none { t ->
                    a.title.contains(t, ignoreCase = true) || a.snippet.contains(t, ignoreCase = true)
                })
        }
        // One representative card per event: prefer one that has an image, then the newest.
        val rep = HashMap<String, ArticleItem>()
        for (i in filtered) {
            val e = i.article.eventId ?: continue
            val cur = rep[e]
            if (cur == null || (cur.article.imageUrl == null && i.article.imageUrl != null)) rep[e] = i
        }
        val unique = filtered.filter { i ->
            val e = i.article.eventId
            e == null || rep[e]?.article?.id == i.article.id
        }
        return when (p.sort) {
            "coverage" -> unique.sortedWith(
                compareByDescending<ArticleItem> { it.event?.sourceCount ?: 1 }.thenByDescending { it.article.publishedAt }
            )
            "breaking" -> unique.sortedWith(
                compareByDescending<ArticleItem> { it.isBreaking(now) }.thenByDescending { it.article.publishedAt }
            )
            else -> unique.sortedByDescending { it.article.publishedAt }
        }
    }
}
