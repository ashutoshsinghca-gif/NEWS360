package com.news360.app.data.repo

import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.SavedDao
import com.news360.app.data.local.SavedEntity
import com.news360.app.data.prefs.PreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Singleton
class SavedRepository @Inject constructor(
    private val savedDao: SavedDao,
    private val downloads: DownloadRepository,
    private val prefs: PreferencesRepository,
) {
    /** Bookmarks the article and (by default) downloads it for offline reading. */
    suspend fun toggle(item: ArticleItem) {
        val id = item.article.id
        if (item.saved != null) {
            savedDao.delete(id)
        } else {
            savedDao.insert(SavedEntity(id, System.currentTimeMillis()))
            if (prefs.current().autoDownloadBookmarks) downloads.enqueue(listOf(id))
        }
    }

    suspend fun remove(id: String) = savedDao.delete(id)
    suspend fun removeAll() = savedDao.deleteAll()
}

/** Runs refreshes on an app-wide scope so they survive navigation, and exposes UI state. */
@Singleton
class RefreshController @Inject constructor(
    private val repo: NewsRepository,
    private val prefs: PreferencesRepository,
    private val scope: CoroutineScope,
) {
    data class State(val running: Boolean = false, val message: String? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun refresh(manual: Boolean) {
        if (_state.value.running) return
        _state.value = State(running = true)
        scope.launch {
            val report = try {
                repo.refreshAll(manual)
            } catch (e: Exception) {
                RefreshReport(skippedReason = "Refresh failed: ${e.message ?: "unknown error"}")
            }
            _state.value = State(running = false, message = if (manual) report.message() else null)
        }
    }

    /** Called when the app opens: refresh unless we refreshed in the last 5 minutes. */
    fun refreshIfStale() {
        scope.launch {
            val last = prefs.current().lastRefreshAt
            if (System.currentTimeMillis() - last > 5 * 60_000L) refresh(manual = false)
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }
}

/** Housekeeping run after each background refresh. */
@Singleton
class Maintenance @Inject constructor(
    private val news: NewsRepository,
    private val downloads: DownloadRepository,
    private val prefs: PreferencesRepository,
) {
    suspend fun run() {
        news.prune()
        downloads.cleanupOld(prefs.current().autoDeleteDays)
    }
}
