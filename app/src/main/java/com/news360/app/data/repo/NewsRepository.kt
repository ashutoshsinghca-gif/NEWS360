package com.news360.app.data.repo

import com.news360.app.core.Breaking
import com.news360.app.core.Grouping
import com.news360.app.core.firstImage
import com.news360.app.core.limitWords
import com.news360.app.core.sha256
import com.news360.app.core.stripHtml
import com.news360.app.core.userMessage
import com.news360.app.data.catalog.CategoryCatalog
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleEntity
import com.news360.app.data.local.EventDao
import com.news360.app.data.local.EventEntity
import com.news360.app.data.local.RefreshDao
import com.news360.app.data.local.RefreshHistoryEntity
import com.news360.app.data.local.SourceDao
import com.news360.app.data.local.SourceEntity
import com.news360.app.data.prefs.Keys
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.remote.FeedApi
import com.news360.app.data.remote.FeedFormatException
import com.news360.app.data.remote.ParsedItem
import com.news360.app.data.remote.RssParser
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class RefreshReport(
    val sourcesTried: Int = 0,
    val succeeded: Int = 0,
    val newArticles: Int = 0,
    val skippedReason: String? = null,
) {
    fun message(): String = when {
        skippedReason != null -> skippedReason
        sourcesTried == 0 -> "No sources with a feed are enabled"
        succeeded == 0 -> "Could not refresh any source (check connection / Sources screen)"
        succeeded < sourcesTried -> "$newArticles new stories · ${sourcesTried - succeeded} of $sourcesTried sources failed"
        else -> if (newArticles == 0) "You're up to date" else "$newArticles new stories"
    }
}

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

@Singleton
class NewsRepository @Inject constructor(
    private val feedApi: FeedApi,
    private val sourceDao: SourceDao,
    private val articleDao: ArticleDao,
    private val eventDao: EventDao,
    private val refreshDao: RefreshDao,
    private val prefs: PreferencesRepository,
    private val net: NetworkChecker,
    private val notifier: Notifier,
) {
    private val lock = Mutex()

    private class SourceResult(val fresh: List<ArticleEntity>, val ok: Boolean)

    suspend fun refreshAll(manual: Boolean): RefreshReport {
        if (!lock.tryLock()) return RefreshReport(skippedReason = "A refresh is already running")
        try {
            val p = prefs.current()
            when (net.state()) {
                NetState.NONE -> return RefreshReport(skippedReason = "No internet connection")
                NetState.METERED -> if (p.wifiOnly) {
                    return RefreshReport(skippedReason = "Wi-Fi only mode is on — refresh skipped on mobile data")
                }
                NetState.UNMETERED -> Unit
            }
            val sources = sourceDao.enabledWithFeeds()
            val gate = Semaphore(6)
            val results = coroutineScope {
                sources.map { s -> async(Dispatchers.IO) { gate.withPermit { refreshSource(s) } } }.awaitAll()
            }
            val fresh = results.flatMap { it.fresh }
            groupNew(fresh)
            val ok = results.count { it.ok }
            if (ok > 0) prefs.edit { it[Keys.LAST_REFRESH] = System.currentTimeMillis() }
            if (p.breakingMode == "notify") notifier.notifyBreaking(fresh.filter { it.breakingHint })
            return RefreshReport(sources.size, ok, fresh.size)
        } finally {
            lock.unlock()
        }
    }

    /** Used by the "Test connection" button on the Sources screen. Returns a human-readable result. */
    suspend fun refreshOne(sourceId: String): String {
        val s = sourceDao.get(sourceId) ?: return "Unknown source"
        if (s.feedUrl.isBlank()) return "No feed URL set"
        val r = withContext(Dispatchers.IO) { refreshSource(s) }
        groupNew(r.fresh)
        val updated = sourceDao.get(sourceId)
        return if (r.ok) "Connected — ${r.fresh.size} new stories" else "Failed: ${updated?.lastError ?: "unknown error"}"
    }

    private suspend fun refreshSource(s: SourceEntity): SourceResult {
        val start = System.currentTimeMillis()
        return try {
            require(s.feedUrl.startsWith("https://")) { "HTTPS feed URL required" }
            val parsed = fetchWithRetry(s.feedUrl)
            val now = System.currentTimeMillis()
            val entities = parsed.asSequence()
                .map { toEntity(it, s, now) }
                .filter { it.publishedAt >= now - 10 * DAY }
                .take(60)
                .toList()
            val rows = articleDao.insertAll(entities)
            val fresh = entities.filterIndexed { i, _ -> rows.getOrNull(i) != -1L }
            sourceDao.markSuccess(s.id, now)
            refreshDao.insert(
                RefreshHistoryEntity(
                    sourceId = s.id, startedAt = start, durationMs = now - start,
                    success = true, fetched = entities.size, inserted = fresh.size, error = null,
                )
            )
            SourceResult(fresh, true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val now = System.currentTimeMillis()
            val msg = e.userMessage()
            sourceDao.markFailure(s.id, now, msg)
            refreshDao.insert(
                RefreshHistoryEntity(
                    sourceId = s.id, startedAt = start, durationMs = now - start,
                    success = false, fetched = 0, inserted = 0, error = msg,
                )
            )
            SourceResult(emptyList(), false)
        }
    }

    /** Up to 3 attempts with exponential back-off for network errors / 5xx / 429. Parse errors are not retried. */
    private suspend fun fetchWithRetry(url: String): List<ParsedItem> {
        var last: Exception? = null
        for (attempt in 0 until 3) {
            try {
                val resp = feedApi.get(url)
                if (resp.isSuccessful) {
                    val body = resp.body() ?: throw IOException("Empty response")
                    return body.use { RssParser.parse(it.byteStream()) }
                }
                val code = resp.code()
                val msg = when (code) {
                    404, 410 -> "Feed URL no longer exists (HTTP $code)"
                    401, 403 -> "Access denied by publisher (HTTP $code)"
                    else -> "HTTP $code"
                }
                if (code in 400..499 && code != 429) throw FeedFormatException(msg)
                last = IOException(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FeedFormatException) {
                throw e
            } catch (e: IOException) {
                last = e
            }
            if (attempt < 2) delay(1000L shl attempt)
        }
        throw last ?: IOException("Network error")
    }

    private fun toEntity(item: ParsedItem, s: SourceEntity, now: Long): ArticleEntity {
        val title = stripHtml(item.title)
        val raw = item.description ?: item.content
        val excerpt = (if (raw != null) stripHtml(raw) else "").let { text ->
            // Store only a short excerpt, never the whole article body.
            if (text.equals(title, ignoreCase = true)) "" else text.take(1500)
        }
        val image = item.imageUrl ?: firstImage(item.description) ?: firstImage(item.content)
        val published = minOf(item.publishedAt ?: now, now)
        return ArticleEntity(
            id = sha256(item.link.substringBefore('#')),
            sourceId = s.id,
            title = limitWords(title, 60),
            url = item.link,
            imageUrl = image?.replaceFirst("http://", "https://"),
            snippet = excerpt,
            publishedAt = published,
            fetchedAt = now,
            language = s.language,
            country = s.country,
            category = CategoryCatalog.classify(title, excerpt, s.defaultCategory),
            eventId = null,
            breakingHint = Breaking.hint(title),
            tokens = Grouping.tokens(title).joinToString(" "),
        )
    }

    /** Assigns each new article to an existing event (same story from another publisher) or starts a new one. */
    private suspend fun groupNew(fresh: List<ArticleEntity>) {
        if (fresh.isEmpty()) return
        val now = System.currentTimeMillis()
        val events = eventDao.since(now - 48 * HOUR)
        val sizes = HashMap<String, Int>()
        val index = HashMap<String, MutableList<String>>()
        fun register(id: String, tokens: List<String>) {
            sizes[id] = tokens.size
            for (t in tokens) index.getOrPut(t) { mutableListOf() }.add(id)
        }
        for (e in events) register(e.id, e.tokens.split(' ').filter { it.isNotEmpty() })

        val touched = HashSet<String>()
        for (a in fresh.sortedBy { it.publishedAt }) {
            val toks = a.tokens.split(' ').filter { it.isNotEmpty() }
            var bestId: String? = null
            var best = 0.0
            if (toks.size >= 2) {
                val shared = HashMap<String, Int>()
                for (t in toks) index[t]?.forEach { id -> shared.merge(id, 1, Int::plus) }
                for ((id, n) in shared) {
                    val union = toks.size + (sizes[id] ?: 0) - n
                    val jac = if (union > 0) n.toDouble() / union else 0.0
                    if (Grouping.isSameStory(n, jac) && jac > best) {
                        best = jac
                        bestId = id
                    }
                }
            }
            val eventId = bestId ?: "ev_" + a.id.take(20)
            if (bestId == null) {
                eventDao.insert(
                    EventEntity(
                        id = eventId, title = a.title, firstSeenAt = a.publishedAt, lastUpdatedAt = a.publishedAt,
                        articleCount = 1, sourceCount = 1, tokens = a.tokens,
                    )
                )
                register(eventId, toks)
            }
            articleDao.setEvent(a.id, eventId)
            touched += eventId
        }
        touched.forEach { eventDao.recalc(it) }
    }

    /** Housekeeping after each background refresh. */
    suspend fun prune() {
        articleDao.deleteStale(System.currentTimeMillis() - 14 * DAY)
        articleDao.deleteOrphanSummaries()
        articleDao.deleteOrphanEvents()
        refreshDao.prune(System.currentTimeMillis() - 30 * DAY)
    }
}
