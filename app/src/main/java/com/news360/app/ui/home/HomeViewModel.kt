package com.news360.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.prefs.Keys
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.repo.FILTER_ALL
import com.news360.app.data.repo.FILTER_BREAKING
import com.news360.app.data.repo.FeedRepository
import com.news360.app.data.repo.RefreshController
import com.news360.app.data.repo.SavedRepository
import com.news360.app.data.repo.SummaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FilterChipModel(val id: String, val label: String)

data class HomeUi(
    val items: List<ArticleItem> = emptyList(),
    val chips: List<FilterChipModel> = emptyList(),
    val filter: String = FILTER_ALL,
    val refreshing: Boolean = false,
    val message: String? = null,
    val prefs: UserPreference = UserPreference(),
    val loaded: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    feed: FeedRepository,
    categories: CategoryDao,
    private val prefs: PreferencesRepository,
    private val saved: SavedRepository,
    private val summaries: SummaryRepository,
    private val refresher: RefreshController,
    private val articleDao: ArticleDao,
) : ViewModel() {

    private val filter = MutableStateFlow<String?>(null)

    /** Article the reader was last on; used to restore the position after restarts / list updates. */
    var currentId: String? = null
        private set

    init {
        viewModelScope.launch {
            val p = prefs.current()
            currentId = p.lastViewedArticleId
            filter.value = p.lastFilter ?: FILTER_ALL
        }
        refresher.refreshIfStale()
    }

    val ui: StateFlow<HomeUi> = combine(
        feed.observeFeed(filter.filterNotNull()),
        categories.observeAll(),
        prefs.flow,
        filter,
        refresher.state,
    ) { items, cats, p, f, r ->
        val chips = listOf(FilterChipModel(FILTER_ALL, "All"), FilterChipModel(FILTER_BREAKING, "Breaking")) +
            cats.filter { it.enabled }.map { FilterChipModel(it.id, it.name) }
        HomeUi(items, chips, f ?: FILTER_ALL, r.running, r.message, p, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUi())

    fun setFilter(id: String) {
        currentId = null
        filter.value = id
        viewModelScope.launch { prefs.edit { it[Keys.LAST_FILTER] = id } }
    }

    fun onPageSettled(articleId: String) {
        if (currentId == articleId) return
        currentId = articleId
        viewModelScope.launch { prefs.edit { it[Keys.LAST_ARTICLE] = articleId } }
    }

    private var prefetchJob: Job? = null

    /** Generates summaries for the cards around the current one (cancelled when the user keeps swiping). */
    fun prefetch(ids: List<String>) {
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch { ids.forEach { summaries.ensure(it) } }
    }

    fun related(eventId: String?): Flow<List<ArticleItem>> =
        if (eventId == null) emptyFlow() else articleDao.observeByEvent(eventId)

    fun toggleBookmark(item: ArticleItem) {
        viewModelScope.launch { saved.toggle(item) }
    }

    fun refresh() = refresher.refresh(manual = true)
    fun consumeMessage() = refresher.consumeMessage()
}
