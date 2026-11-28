package com.news360.app.ui.article

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.repo.DownloadRepository
import com.news360.app.data.repo.FILTER_ALL
import com.news360.app.data.repo.FeedRepository
import com.news360.app.data.repo.SavedRepository
import com.news360.app.data.repo.SummaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Neighbours(val prev: String? = null, val next: String? = null)

@HiltViewModel
class ArticleViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val articleDao: ArticleDao,
    feed: FeedRepository,
    private val summaries: SummaryRepository,
    private val saved: SavedRepository,
    private val downloads: DownloadRepository,
    prefsRepo: PreferencesRepository,
) : ViewModel() {

    val id: String = savedState.get<String>("id")!!

    val item: StateFlow<ArticleItem?> =
        articleDao.observe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val related: StateFlow<List<ArticleItem>> = item.map { it?.article?.eventId }.distinctUntilChanged()
        .flatMapLatest { e -> if (e == null) flowOf(emptyList()) else articleDao.observeByEvent(e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Previous / next story in the same order as the Home feed. */
    val neighbours: StateFlow<Neighbours> = feed.observeFeed(flowOf(FILTER_ALL)).map { list ->
        val i = list.indexOfFirst { it.article.id == id }
        if (i < 0) Neighbours() else Neighbours(list.getOrNull(i - 1)?.article?.id, list.getOrNull(i + 1)?.article?.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Neighbours())

    val prefs: StateFlow<UserPreference> =
        prefsRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreference())

    private val _busy = MutableStateFlow(true)
    val busy: StateFlow<Boolean> = _busy

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    init {
        viewModelScope.launch {
            summaries.ensure(id)
            _busy.value = false
        }
    }

    fun regenerate() {
        viewModelScope.launch {
            _busy.value = true
            summaries.ensure(id, force = true)
            _busy.value = false
        }
    }

    fun translate(targetLang: String) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = summaries.translate(id, targetLang) ?: "Translated"
            _busy.value = false
        }
    }

    fun toggleBookmark() {
        item.value?.let { viewModelScope.launch { saved.toggle(it) } }
    }

    fun toggleDownload() {
        val it = item.value ?: return
        viewModelScope.launch {
            if (it.download != null) {
                downloads.delete(id)
                _message.value = "Removed from downloads"
            } else {
                downloads.download(listOf(id))
                _message.value = "Saved for offline reading"
            }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
