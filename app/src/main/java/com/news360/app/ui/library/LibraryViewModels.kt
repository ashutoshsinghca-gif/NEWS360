package com.news360.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.local.CategoryEntity
import com.news360.app.data.local.SourceDao
import com.news360.app.data.local.SourceEntity
import com.news360.app.data.prefs.Keys
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.repo.DownloadProgress
import com.news360.app.data.repo.DownloadRepository
import com.news360.app.data.repo.FILTER_ALL
import com.news360.app.data.repo.FeedRepository
import com.news360.app.data.repo.SavedRepository
import com.news360.app.data.repo.StorageStats
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SavedViewModel @Inject constructor(
    articleDao: ArticleDao,
    prefsRepo: PreferencesRepository,
    private val saved: SavedRepository,
) : ViewModel() {
    val items: StateFlow<List<ArticleItem>> =
        articleDao.observeSaved().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val prefs: StateFlow<UserPreference> =
        prefsRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreference())

    fun toggle(item: ArticleItem) {
        viewModelScope.launch { saved.toggle(item) }
    }

    fun removeAll() {
        viewModelScope.launch { saved.removeAll() }
    }
}

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    articleDao: ArticleDao,
    categoryDao: CategoryDao,
    sourceDao: SourceDao,
    feed: FeedRepository,
    private val prefsStore: PreferencesRepository,
    private val downloads: DownloadRepository,
    private val saved: SavedRepository,
) : ViewModel() {

    val downloaded: StateFlow<List<ArticleItem>> =
        articleDao.observeDownloaded().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Latest stories not yet downloaded, for "download selected news". */
    val available: StateFlow<List<ArticleItem>> =
        feed.observeFeed(flowOf(FILTER_ALL)).map { l -> l.filter { it.download == null }.take(100) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> =
        categoryDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sources: StateFlow<List<SourceEntity>> =
        sourceDao.observeAll().map { l -> l.filter { it.enabled && it.feedUrl.isNotBlank() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<StorageStats> = downloads.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StorageStats(0, 0, 0))
    val progress: StateFlow<DownloadProgress> = downloads.progress
    val prefs: StateFlow<UserPreference> =
        prefsStore.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreference())

    val selectedDownloaded = MutableStateFlow<Set<String>>(emptySet())
    val selectedAvailable = MutableStateFlow<Set<String>>(emptySet())
    val pickedCategories = MutableStateFlow<Set<String>>(emptySet())
    val pickedSources = MutableStateFlow<Set<String>>(emptySet())
    val selectionMode = MutableStateFlow(false)

    private fun Set<String>.toggle(id: String) = if (id in this) this - id else this + id

    fun toggleDownloaded(id: String) = selectedDownloaded.update { it.toggle(id) }
    fun toggleAvailable(id: String) = selectedAvailable.update { it.toggle(id) }
    fun toggleCategory(id: String) = pickedCategories.update { it.toggle(id) }
    fun toggleSource(id: String) = pickedSources.update { it.toggle(id) }

    fun setSelectionMode(on: Boolean) {
        selectionMode.value = on
        if (!on) selectedDownloaded.value = emptySet()
    }

    fun selectAllDownloaded() {
        selectedDownloaded.value = downloaded.value.map { it.article.id }.toSet()
    }

    fun deleteSelected() {
        val ids = selectedDownloaded.value
        viewModelScope.launch {
            downloads.delete(ids)
            setSelectionMode(false)
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            downloads.deleteAll()
            setSelectionMode(false)
        }
    }

    fun downloadSelected() {
        val ids = selectedAvailable.value.toList()
        selectedAvailable.value = emptySet()
        downloads.enqueue(ids)
    }

    fun downloadCategories() {
        val c = pickedCategories.value
        viewModelScope.launch { downloads.downloadForCategories(c) }
    }

    fun downloadSources() {
        val s = pickedSources.value
        viewModelScope.launch { downloads.downloadForSources(s) }
    }

    fun toggleBookmark(item: ArticleItem) {
        viewModelScope.launch { saved.toggle(item) }
    }

    fun setAutoDelete(days: Int) {
        viewModelScope.launch {
            prefsStore.edit { it[Keys.AUTO_DELETE] = days }
            downloads.cleanupOld(days)
        }
    }

    fun clearMessage() = downloads.clearMessage()
}
