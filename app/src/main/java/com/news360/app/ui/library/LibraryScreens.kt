package com.news360.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.news360.app.core.formatBytes
import com.news360.app.core.shareArticle
import com.news360.app.domain.id
import com.news360.app.ui.components.ArticleListCard
import com.news360.app.ui.components.EmptyState
import com.news360.app.ui.components.NewsTopBar

@Composable
fun SavedScreen(onOpenArticle: (String) -> Unit, onSearch: () -> Unit, vm: SavedViewModel = hiltViewModel()) {
    val list by vm.items.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            NewsTopBar("Saved", onSearch) {
                if (list.isNotEmpty()) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.DeleteSweep, "Remove all bookmarks") }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        if (list.isEmpty()) {
            EmptyState(
                Icons.Filled.BookmarkBorder, "No saved articles",
                "Tap the bookmark on any story to keep it here. Bookmarked stories are also downloaded for offline reading.",
                Modifier.padding(pad),
            )
        } else {
            LazyColumn(
                Modifier.padding(pad).fillMaxSize(),
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(list, key = { it.id }) { a ->
                    ArticleListCard(
                        a, prefs.defaultLanguage, prefs.showImages,
                        onClick = { onOpenArticle(a.id) }, onBookmark = { vm.toggle(a) }, onShare = { shareArticle(ctx, a) },
                    )
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Remove all bookmarks?") },
            text = { Text("Downloaded copies are kept until you delete them in Downloads.") },
            confirmButton = { TextButton(onClick = { vm.removeAll(); confirm = false }) { Text("Remove all") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun DownloadsScreen(onOpenArticle: (String) -> Unit, onSearch: () -> Unit, vm: DownloadsViewModel = hiltViewModel()) {
    val downloaded by vm.downloaded.collectAsStateWithLifecycle()
    val available by vm.available.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val selDl by vm.selectedDownloaded.collectAsStateWithLifecycle()
    val selAv by vm.selectedAvailable.collectAsStateWithLifecycle()
    val pickCats by vm.pickedCategories.collectAsStateWithLifecycle()
    val pickSrc by vm.pickedSources.collectAsStateWithLifecycle()
    val selecting by vm.selectionMode.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmAll by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { NewsTopBar("Downloads", onSearch) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Storage, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Offline storage", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("${stats.articles} articles · ${formatBytes(stats.downloadBytes)} downloaded · database ${formatBytes(stats.databaseBytes)}")
                        if (progress.active) {
                            LinearProgressIndicator(progress = { if (progress.total == 0) 0f else progress.done / progress.total.toFloat() }, modifier = Modifier.fillMaxWidth())
                            Text("Downloading ${progress.done} / ${progress.total}…", fontSize = 12.sp)
                        } else if (progress.message != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(progress.message.orEmpty(), Modifier.weight(1f), fontSize = 13.sp)
                                TextButton(onClick = vm::clearMessage) { Text("OK") }
                            }
                        }
                        Text("Auto-delete downloads older than", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Never", 7 to "7 days", 15 to "15 days", 30 to "30 days").forEach { (d, label) ->
                                FilterChip(selected = prefs.autoDeleteDays == d, onClick = { vm.setAutoDelete(d) }, label = { Text(label) })
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Downloaded (${downloaded.size})") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Get news") })
                }
            }
            if (tab == 0) {
                if (downloaded.isEmpty()) {
                    item {
                        Text(
                            "Nothing downloaded yet. Open \"Get news\" to download by category, publication, or pick individual stories — or bookmark a story.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { vm.setSelectionMode(!selecting) }) { Text(if (selecting) "Cancel" else "Select") }
                            if (selecting) {
                                IconButton(onClick = vm::selectAllDownloaded) { Icon(Icons.Filled.SelectAll, "Select all") }
                                Button(onClick = vm::deleteSelected, enabled = selDl.isNotEmpty()) {
                                    Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(4.dp)); Text("Delete (${selDl.size})")
                                }
                            } else {
                                OutlinedButton(onClick = { confirmAll = true }) { Text("Delete all") }
                            }
                        }
                    }
                    items(downloaded, key = { it.id }) { a ->
                        ArticleListCard(
                            a, prefs.defaultLanguage, prefs.showImages,
                            onClick = { if (selecting) vm.toggleDownloaded(a.id) else onOpenArticle(a.id) },
                            onBookmark = { vm.toggleBookmark(a) }, onShare = { shareArticle(ctx, a) },
                            selected = if (selecting) a.id in selDl else null,
                            onLongClick = { if (!selecting) { vm.setSelectionMode(true); vm.toggleDownloaded(a.id) } },
                        )
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Download by category", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            cats.forEach { c -> FilterChip(selected = c.id in pickCats, onClick = { vm.toggleCategory(c.id) }, label = { Text(c.name) }) }
                        }
                        Button(onClick = vm::downloadCategories, enabled = pickCats.isNotEmpty() && !progress.active) {
                            Icon(Icons.Filled.Download, null); Spacer(Modifier.width(6.dp)); Text("Download latest in selected categories")
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Download by publication", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            sources.forEach { s -> FilterChip(selected = s.id in pickSrc, onClick = { vm.toggleSource(s.id) }, label = { Text(s.name) }) }
                        }
                        Button(onClick = vm::downloadSources, enabled = pickSrc.isNotEmpty() && !progress.active) {
                            Icon(Icons.Filled.Download, null); Spacer(Modifier.width(6.dp)); Text("Download latest from selected publications")
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Or pick individual stories", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = vm::downloadSelected, enabled = selAv.isNotEmpty() && !progress.active) {
                            Icon(Icons.Filled.Download, null); Spacer(Modifier.width(6.dp)); Text("Download selected (${selAv.size})")
                        }
                    }
                }
                items(available, key = { it.id }) { a ->
                    ArticleListCard(
                        a, prefs.defaultLanguage, prefs.showImages,
                        onClick = { vm.toggleAvailable(a.id) },
                        onBookmark = { vm.toggleBookmark(a) }, onShare = { shareArticle(ctx, a) },
                        selected = a.id in selAv,
                    )
                }
            }
        }
    }
    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Delete all downloads?") },
            text = { Text("Offline copies and images will be removed. Bookmarks stay, but those stories will need internet again.") },
            confirmButton = { TextButton(onClick = { vm.deleteAll(); confirmAll = false }) { Text("Delete all") } },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Cancel") } },
        )
    }
}
