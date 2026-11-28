package com.news360.app.data.repo

import android.content.Context
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.DownloadDao
import com.news360.app.data.local.DownloadEntity
import com.news360.app.data.local.NewsDatabase
import com.news360.app.data.prefs.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class DownloadProgress(val active: Boolean = false, val total: Int = 0, val done: Int = 0, val message: String? = null)

data class StorageStats(val articles: Int, val downloadBytes: Long, val databaseBytes: Long)

/**
 * Offline copies live in the Room DB (metadata, excerpt, summary) and app-private storage (images).
 * Only the publisher's short excerpt is kept — never the full article — and images are skipped for
 * sources whose [com.news360.app.data.local.SourceEntity.cacheImages] flag is off.
 */
@Singleton
class DownloadRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val articleDao: ArticleDao,
    private val downloadDao: DownloadDao,
    private val summaries: SummaryRepository,
    private val okHttp: OkHttpClient,
    private val prefs: PreferencesRepository,
    private val net: NetworkChecker,
    private val scope: CoroutineScope,
) {
    private val _progress = MutableStateFlow(DownloadProgress())
    val progress: StateFlow<DownloadProgress> = _progress.asStateFlow()

    private val dir: File get() = File(ctx.filesDir, "offline").also { it.mkdirs() }

    val stats: Flow<StorageStats> = combine(downloadDao.observeCount(), downloadDao.observeTotalBytes()) { n, bytes ->
        StorageStats(n, bytes, ctx.getDatabasePath(NewsDatabase.NAME).length())
    }

    /** Fire-and-forget download that survives screen changes. */
    fun enqueue(ids: List<String>) {
        scope.launch { download(ids) }
    }

    suspend fun downloadForCategories(categories: Set<String>, limit: Int = 150) {
        if (categories.isEmpty()) return
        download(articleDao.idsForCategories(categories.toList(), limit))
    }

    suspend fun downloadForSources(sources: Set<String>, limit: Int = 100) {
        if (sources.isEmpty()) return
        download(articleDao.idsForSources(sources.toList(), limit))
    }

    suspend fun download(ids: List<String>): Unit = withContext(Dispatchers.IO) {
        val wanted = ids.distinct().filter { downloadDao.get(it) == null }
        if (wanted.isEmpty()) {
            _progress.value = DownloadProgress(message = "Nothing new to download")
            return@withContext
        }
        val p = prefs.current()
        val state = net.state()
        val imagesAllowed = !(state == NetState.METERED && p.mobileDataMode == "lite")
        _progress.value = DownloadProgress(active = true, total = wanted.size)
        var failures = 0
        for (id in wanted) {
            try {
                saveOne(id, wantImage = imagesAllowed && state != NetState.NONE, useAi = wanted.size <= 5 && state != NetState.NONE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures++
            }
            _progress.update { it.copy(done = it.done + 1) }
        }
        _progress.value = DownloadProgress(
            message = if (failures == 0) "Downloaded ${wanted.size} articles" else "Downloaded ${wanted.size - failures}, $failures failed",
        )
    }

    private suspend fun saveOne(id: String, wantImage: Boolean, useAi: Boolean) {
        val item = articleDao.get(id) ?: return
        summaries.ensure(id, useAi = useAi)
        val refreshed = articleDao.get(id) ?: return
        var size = (refreshed.article.title.length + refreshed.article.snippet.length) * 2L
        refreshed.summary?.let { size += (it.shortText.length + it.longText.length + it.keyFacts.length) * 2L }
        var imagePath: String? = null
        val url = item.article.imageUrl
        if (wantImage && url != null && item.source?.cacheImages != false) {
            val file = File(dir, "$id.img")
            val bytes = fetchImage(url)
            if (bytes != null) {
                file.writeBytes(bytes)
                imagePath = file.absolutePath
                size += bytes.size
            }
        }
        downloadDao.insert(DownloadEntity(id, System.currentTimeMillis(), imagePath, size))
    }

    private fun fetchImage(url: String): ByteArray? = try {
        okHttp.newCall(Request.Builder().url(url).build()).execute().use { r ->
            val body = r.body
            if (!r.isSuccessful || body == null || body.contentLength() > MAX_IMAGE) null
            else body.bytes().takeIf { it.size <= MAX_IMAGE }
        }
    } catch (e: Exception) {
        null
    }

    suspend fun delete(id: String): Unit = withContext(Dispatchers.IO) {
        downloadDao.get(id)?.imagePath?.let { File(it).delete() }
        downloadDao.delete(id)
    }

    suspend fun delete(ids: Collection<String>): Unit {
        for (id in ids) delete(id)
    }

    suspend fun deleteAll(): Unit = withContext(Dispatchers.IO) {
        dir.listFiles()?.forEach { it.delete() }
        downloadDao.deleteAll()
    }

    /** Auto-delete rule from Settings (7 / 15 / 30 days). Bookmarked articles are kept. */
    suspend fun cleanupOld(days: Int) {
        if (days <= 0) return
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        downloadDao.olderThan(cutoff).forEach { delete(it.articleId) }
    }

    fun clearMessage() {
        _progress.update { if (it.active) it else DownloadProgress() }
    }

    private companion object {
        const val MAX_IMAGE = 4_000_000L
    }
}
