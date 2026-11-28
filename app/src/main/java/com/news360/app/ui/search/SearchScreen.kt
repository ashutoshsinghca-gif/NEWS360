package com.news360.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.news360.app.core.shareArticle
import com.news360.app.data.catalog.CategoryCatalog
import com.news360.app.data.catalog.Countries
import com.news360.app.data.catalog.Languages
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.SourceDao
import com.news360.app.data.local.SourceEntity
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.repo.SavedRepository
import com.news360.app.domain.id
import com.news360.app.ui.components.ArticleListCard
import com.news360.app.ui.components.EmptyState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchFilters(
    val sourceId: String? = null,
    val country: String? = null,
    val category: String? = null,
    val language: String? = null,
    val from: Long? = null,
    val to: Long? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    articleDao: ArticleDao,
    sourceDao: SourceDao,
    prefsRepo: PreferencesRepository,
    private val saved: SavedRepository,
) : ViewModel() {
    val query = MutableStateFlow("")
    val filters = MutableStateFlow(SearchFilters())

    val results: StateFlow<List<ArticleItem>> = combine(query.debounce(250), filters) { q, f -> q.trim() to f }
        .flatMapLatest { (q, f) ->
            articleDao.search(q, f.sourceId, f.country, f.category, f.language, f.from ?: 0L, f.to ?: Long.MAX_VALUE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sources: StateFlow<List<SourceEntity>> =
        sourceDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val prefs: StateFlow<UserPreference> =
        prefsRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreference())

    fun update(block: (SearchFilters) -> SearchFilters) {
        filters.value = block(filters.value)
    }

    fun toggleBookmark(item: ArticleItem) {
        viewModelScope.launch { saved.toggle(item) }
    }
}

@Composable
fun SearchScreen(onBack: () -> Unit, onOpenArticle: (String) -> Unit, vm: SearchViewModel = hiltViewModel()) {
    val q by vm.query.collectAsStateWithLifecycle()
    val f by vm.filters.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    var showDates by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        q, { vm.query.value = it }, singleLine = true,
                        placeholder = { Text("Search headlines, keywords, publishers") },
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        trailingIcon = {
                            if (q.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Filled.Close, "Clear") }
                        },
                    )
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 720.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuChip("Publisher", f.sourceId?.let { id -> sources.firstOrNull { it.id == id }?.name }, sources.map { it.id to it.name }) { v ->
                            vm.update { it.copy(sourceId = v) }
                        }
                        MenuChip("Country", f.country?.let { Countries.nameOf(it) }, Countries.all) { v -> vm.update { it.copy(country = v) } }
                        MenuChip("Category", f.category?.let { CategoryCatalog.nameOf(it) }, CategoryCatalog.all.map { it.id to it.name }) { v ->
                            vm.update { it.copy(category = v) }
                        }
                        MenuChip("Language", f.language?.let { Languages.nameOf(it) }, Languages.supported.map { it.code to it.name }) { v ->
                            vm.update { it.copy(language = v) }
                        }
                        AssistChip(
                            onClick = { showDates = true },
                            label = { Text(if (f.from != null) fmt(f.from) + " – " + fmt(f.to ?: f.from) else "Date range") },
                        )
                        if (f.sourceId != null || f.country != null || f.category != null || f.language != null || f.from != null) {
                            TextButton(onClick = { vm.filters.value = SearchFilters() }) { Text("Clear filters") }
                        }
                    }
                }
                if (results.isEmpty()) {
                    item {
                        Column(Modifier.height(320.dp)) {
                            EmptyState(
                                Icons.Filled.Search, "No matching stories",
                                if (q.isBlank() && f == SearchFilters()) "Type a keyword or pick filters. Search covers stories stored on this device."
                                else "Try different words or clear a filter.",
                            )
                        }
                    }
                } else {
                    item { Text("${results.size} stories", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(results, key = { it.id }) { a ->
                    ArticleListCard(
                        a, prefs.defaultLanguage, prefs.showImages,
                        onClick = { onOpenArticle(a.id) }, onBookmark = { vm.toggleBookmark(a) }, onShare = { shareArticle(ctx, a) },
                    )
                }
            }
        }
    }

    if (showDates) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDates = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = state.selectedStartDateMillis
                    val end = state.selectedEndDateMillis
                    vm.update { it.copy(from = start, to = if (end != null) end + 86_399_999L else start?.plus(86_399_999L)) }
                    showDates = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.update { it.copy(from = null, to = null) }
                    showDates = false
                }) { Text("Clear") }
            },
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(520.dp))
        }
    }
}

private fun fmt(ms: Long?): String = if (ms == null) "" else SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ms))

@Composable
private fun MenuChip(label: String, selectedLabel: String?, options: List<Pair<String, String>>, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(onClick = { open = true }, label = { Text(selectedLabel ?: label) })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Any") }, onClick = { onPick(null); open = false })
            options.forEach { (v, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onPick(v); open = false })
            }
        }
    }
}
