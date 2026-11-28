package com.news360.app.ui.discover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.news360.app.core.shareArticle
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.local.CategoryEntity
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.repo.FeedRepository
import com.news360.app.data.repo.SavedRepository
import com.news360.app.domain.displayTitle
import com.news360.app.domain.id
import com.news360.app.domain.publisherCount
import com.news360.app.ui.components.ArticleImage
import com.news360.app.ui.components.ArticleListCard
import com.news360.app.ui.components.CoverageBadge
import com.news360.app.ui.components.NewsTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    articleDao: ArticleDao,
    categoryDao: CategoryDao,
    feed: FeedRepository,
    prefsRepo: PreferencesRepository,
    private val saved: SavedRepository,
) : ViewModel() {
    val trending: StateFlow<List<ArticleItem>> =
        articleDao.observeTrending(System.currentTimeMillis() - 24 * 3_600_000L)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> =
        categoryDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selected = MutableStateFlow<String?>(null)

    val items: StateFlow<List<ArticleItem>> = selected
        .flatMapLatest { c -> if (c == null) flowOf(emptyList()) else feed.observeFeed(flowOf(c)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val prefs: StateFlow<UserPreference> =
        prefsRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreference())

    fun select(id: String) {
        selected.value = if (selected.value == id) null else id
    }

    fun toggleBookmark(item: ArticleItem) {
        viewModelScope.launch { saved.toggle(item) }
    }
}

@Composable
fun DiscoverScreen(onOpenArticle: (String) -> Unit, onSearch: () -> Unit, vm: DiscoverViewModel = hiltViewModel()) {
    val trending by vm.trending.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val catItems by vm.items.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    Scaffold(
        topBar = { NewsTopBar("Discover", onSearch) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text("Trending now", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Stories covered by several publishers in the last 24 hours",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                if (trending.isEmpty()) {
                    Text("Nothing is trending yet — refresh the news first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(trending, key = { it.id }) { t ->
                            Card(
                                onClick = { onOpenArticle(t.id) },
                                modifier = Modifier.width(280.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                androidx.compose.foundation.layout.Box {
                                    ArticleImage(t, Modifier.fillMaxWidth().height(140.dp), prefs.showImages)
                                    CoverageBadge(t.publisherCount, Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(8.dp))
                                }
                                Text(
                                    t.displayTitle(prefs.defaultLanguage), Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            item { Text("Browse categories", style = MaterialTheme.typography.titleLarge) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    cats.forEach { c ->
                        FilterChip(selected = c.id == selected, onClick = { vm.select(c.id) }, label = { Text(c.name) })
                    }
                }
            }
            if (selected != null) {
                if (catItems.isEmpty()) item { Text("No stories in this category yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(catItems, key = { it.id }) { a ->
                    ArticleListCard(
                        item = a, lang = prefs.defaultLanguage, showImage = prefs.showImages,
                        onClick = { onOpenArticle(a.id) }, onBookmark = { vm.toggleBookmark(a) }, onShare = { shareArticle(ctx, a) },
                    )
                }
            }
        }
    }
}
