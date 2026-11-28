package com.news360.app.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.news360.app.core.formatTime
import com.news360.app.core.shareArticle
import com.news360.app.data.catalog.CategoryCatalog
import com.news360.app.data.catalog.Countries
import com.news360.app.data.catalog.Languages
import com.news360.app.data.local.ArticleItem
import com.news360.app.domain.id
import com.news360.app.ui.components.EmptyState
import com.news360.app.ui.components.SourceLogo
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenArticle: (String) -> Unit,
    onSearch: () -> Unit,
    vm: HomeViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NEWS360", fontFamily = FontFamily.Serif, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp) },
                actions = {
                    IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, "Refresh news") }
                    IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Search") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            FilterRow(ui.chips, ui.filter, vm::setFilter)
            if (ui.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
            when {
                !ui.loaded -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                ui.items.isEmpty() -> {
                    if (ui.refreshing) {
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(12.dp))
                                Text("Fetching the latest news…")
                            }
                        }
                    } else {
                        EmptyState(
                            Icons.Filled.Public, "No stories to show",
                            "Pull the latest news with the refresh button, check your connection, or review Sources and filters in Settings.",
                            action = { Button(onClick = vm::refresh) { Text("Refresh now") } },
                        )
                    }
                }
                else -> Reader(ui, vm, onOpenArticle)
            }
        }
    }
}

@Composable
private fun FilterRow(chips: List<FilterChipModel>, selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips, key = { it.id }) { c ->
            FilterChip(selected = c.id == selected, onClick = { onSelect(c.id) }, label = { Text(c.label) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Reader(ui: HomeUi, vm: HomeViewModel, onOpen: (String) -> Unit) {
    val items = ui.items
    val latest by rememberUpdatedState(items)
    val pagerState = rememberPagerState(pageCount = { items.size })
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var restoring by remember { mutableStateOf(true) }

    // Keep the reader on the same story when the list changes (new articles arrive, bookmarks, etc.).
    LaunchedEffect(items) {
        val id = vm.currentId
        if (id != null) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0 && idx != pagerState.currentPage) pagerState.scrollToPage(idx)
        }
        restoring = false
    }
    // Filter change -> start from the first card.
    LaunchedEffect(ui.filter) {
        if (vm.currentId == null && pagerState.currentPage != 0) pagerState.scrollToPage(0)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { p ->
            if (!restoring) latest.getOrNull(p)?.let { vm.onPageSettled(it.id) }
            vm.prefetch(((p - 1)..(p + 2)).mapNotNull { latest.getOrNull(it)?.id })
        }
    }

    // Swipe sensitivity: higher sensitivity = smaller drag needed to change page.
    val threshold = 0.7f - 0.5f * ui.prefs.swipeSensitivity
    val current = items.getOrNull(pagerState.currentPage)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tablet = maxWidth >= 840.dp
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                ProgressHeader(pagerState, items.size, ui.prefs.lastRefreshAt)
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    beyondViewportPageCount = 1,
                    pageSpacing = 8.dp,
                    key = { items.getOrNull(it)?.id ?: it },
                    flingBehavior = PagerDefaults.flingBehavior(state = pagerState, snapPositionalThreshold = threshold),
                ) { page ->
                    val item = items.getOrNull(page)
                    if (item != null) {
                        Box(
                            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp).graphicsLayer {
                                val off = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                                val s = 1f - 0.07f * off
                                scaleX = s
                                scaleY = s
                                alpha = 1f - 0.45f * off
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            NewsCard(
                                item = item,
                                lang = ui.prefs.defaultLanguage,
                                showImage = ui.prefs.showImages,
                                onOpen = { onOpen(item.id) },
                                onBookmark = { vm.toggleBookmark(item) },
                                onShare = { shareArticle(ctx, item) },
                                // Centred within a readable maximum width on tablets / landscape.
                                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().fillMaxHeight(),
                            )
                        }
                    }
                }
            }
            if (tablet) {
                SidePanel(
                    item = current, vm = vm, lang = ui.prefs.defaultLanguage,
                    canPrev = pagerState.currentPage > 0, canNext = pagerState.currentPage < items.size - 1,
                    onPrev = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                    onNext = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    onOpen = onOpen,
                    modifier = Modifier.width(320.dp).fillMaxHeight().padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ProgressHeader(state: PagerState, total: Int, lastRefresh: Long) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else (state.currentPage + 1f) / total },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
        )
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${state.currentPage + 1} / $total", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (lastRefresh > 0) "Updated ${formatTime(lastRefresh)}" else "Not refreshed yet",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Tablet-only panel: extra source/category context, other publishers' coverage, and prev/next controls. */
@Composable
private fun SidePanel(
    item: ArticleItem?,
    vm: HomeViewModel,
    lang: String,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier,
) {
    val related by remember(item?.article?.eventId) { vm.related(item?.article?.eventId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onPrev, enabled = canPrev, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                Spacer(Modifier.width(4.dp)); Text("Prev")
            }
            OutlinedButton(onClick = onNext, enabled = canNext, modifier = Modifier.weight(1f)) {
                Text("Next"); Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        }
        if (item != null) {
            val s = item.source
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceLogo(s, 36.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(s?.name ?: "", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${Countries.nameOf(item.article.country)} · ${Languages.nameOf(item.article.language)} · ${s?.groupName ?: ""}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                "Category: ${CategoryCatalog.nameOf(item.article.category)}",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            Text("Also reported by", style = MaterialTheme.typography.titleMedium)
            val others = related.filter { it.id != item.id }
            if (others.isEmpty()) {
                Text("No other publisher has covered this yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                others.take(8).forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(r.id) }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SourceLogo(r.source, 24.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(r.source?.name ?: "", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(r.article.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
