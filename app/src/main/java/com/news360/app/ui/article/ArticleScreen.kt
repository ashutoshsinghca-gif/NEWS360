package com.news360.app.ui.article

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.news360.app.core.formatDateTime
import com.news360.app.core.formatTime
import com.news360.app.core.openUrl
import com.news360.app.core.shareArticle
import com.news360.app.data.catalog.Countries
import com.news360.app.data.catalog.Languages
import com.news360.app.data.local.ArticleItem
import com.news360.app.domain.id
import com.news360.app.domain.isBreaking
import com.news360.app.ui.components.ArticleImage
import com.news360.app.ui.components.BreakingBadge
import com.news360.app.ui.components.CategoryTag
import com.news360.app.ui.components.SourceLogo
import com.news360.app.ui.components.SummaryLabel

@Composable
fun ArticleScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    vm: ArticleViewModel = hiltViewModel(),
) {
    val item by vm.item.collectAsStateWithLifecycle()
    val related by vm.related.collectAsStateWithLifecycle()
    val nb by vm.neighbours.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.source?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    val it = item
                    if (it != null) {
                        IconButton(onClick = vm::toggleBookmark) {
                            Icon(if (it.saved != null) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Bookmark")
                        }
                        IconButton(onClick = vm::toggleDownload) {
                            Icon(if (it.download != null) Icons.Filled.DownloadDone else Icons.Filled.Download, "Save for offline")
                        }
                        IconButton(onClick = { shareArticle(ctx, it) }) { Icon(Icons.Filled.Share, "Share") }
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                TextButton(onClick = { nb.prev?.let(onNavigate) }, enabled = nb.prev != null, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Spacer(Modifier.width(6.dp)); Text("Previous")
                }
                TextButton(onClick = { nb.next?.let(onNavigate) }, enabled = nb.next != null, modifier = Modifier.weight(1f)) {
                    Text("Next"); Spacer(Modifier.width(6.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        val a = item
        if (a == null) {
            Box(Modifier.padding(pad).fillMaxSize(), Alignment.Center) { Text("Article not available") }
            return@Scaffold
        }
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 760.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ArticleBody(a, related, prefs.defaultLanguage, prefs.showImages, busy, vm, onNavigate)
            }
        }
    }
}

@Composable
private fun ArticleBody(
    item: ArticleItem,
    related: List<ArticleItem>,
    defaultLang: String,
    showImages: Boolean,
    busy: Boolean,
    vm: ArticleViewModel,
    onNavigate: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val a = item.article
    val s = item.summary

    if (item.isBreaking()) BreakingBadge()
    Text(a.title, style = MaterialTheme.typography.headlineMedium)

    Row(verticalAlignment = Alignment.CenterVertically) {
        SourceLogo(item.source, 32.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.source?.name ?: "", fontWeight = FontWeight.SemiBold)
            Text(
                "Published ${formatDateTime(a.publishedAt)} · ${Countries.nameOf(a.country)} · ${Languages.nameOf(a.language)}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CategoryTag(a.category)
    }

    if (showImages) {
        ArticleImage(item, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)))
    }

    HorizontalDivider()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Summary", style = MaterialTheme.typography.titleLarge)
            SummaryLabel(s)
        }
        IconButton(onClick = vm::regenerate, enabled = !busy) { Icon(Icons.Filled.Refresh, "Regenerate summary") }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

    val longText = s?.longText.orEmpty().ifBlank { s?.shortText.orEmpty() }
    if (s != null) {
        Text(
            longText.ifBlank { "The publisher provided only a headline for this story. Open the original article for details." },
            style = MaterialTheme.typography.bodyLarge,
        )
        if (!s.limitation.isNullOrBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Warning, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(s.limitation, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
        if (!s.isAi) {
            Text(
                "Configure an AI endpoint in Settings → AI summaries to get ~150-word summaries with context.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.outline,
            )
        }

        // Translation (keeps the original headline and publisher attribution above untouched).
        val target = if (a.language != defaultLang) defaultLang else if (defaultLang == "en") "hi" else "en"
        if (s.translatedLang != null && !s.translatedTitle.isNullOrBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Translation (${Languages.nameOf(s.translatedLang)}) — AI-translated", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    Text(s.translatedTitle, fontWeight = FontWeight.SemiBold)
                    Text(s.translatedShort.orEmpty())
                }
            }
        }
        OutlinedButton(onClick = { vm.translate(target) }, enabled = !busy) {
            Icon(Icons.Filled.Translate, null); Spacer(Modifier.width(8.dp)); Text("Translate to ${Languages.nameOf(target).substringBefore(" (")}")
        }

        val facts = s.keyFacts.split('\n').filter { it.isNotBlank() }
        Section("Important facts & figures") {
            if (facts.isEmpty()) Muted("No specific figures were stated in the material the publisher supplied.")
            else facts.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
        }
        Section("Background & context") {
            val bg = s.background
            if (bg.isNullOrBlank()) Muted("No background was provided in the publisher's excerpt. NEWS360 does not add outside information it cannot verify.")
            else Text(bg, style = MaterialTheme.typography.bodyMedium)
        }
    }

    // Related coverage + chronology from the same event cluster.
    val others = related.filter { it.id != item.id && it.article.sourceId != a.sourceId }
    Section("Related coverage from other publishers") {
        if (others.isEmpty()) Muted("No other publisher in your sources has covered this story yet.")
        others.take(10).forEach { RelatedRow(it, onNavigate) }
    }
    if (related.size > 1) {
        Section("How the story developed") {
            related.sortedBy { it.article.publishedAt }.forEach { r ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onNavigate(r.id) }.padding(vertical = 6.dp)) {
                    Text(formatTime(r.article.publishedAt), Modifier.width(84.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(r.source?.name ?: "", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(r.article.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    Button(onClick = { openUrl(ctx, a.url) }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, null); Spacer(Modifier.width(8.dp))
        Text("Read the full article at ${item.source?.name ?: "the publisher"}")
    }
    Text(
        "Headlines, excerpts and images belong to their publishers. NEWS360 shows short summaries and links to the original article.",
        fontSize = 11.sp, color = MaterialTheme.colorScheme.outline,
    )
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        Text(title, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RelatedRow(r: ArticleItem, onNavigate: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onNavigate(r.id) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceLogo(r.source, 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(r.source?.name ?: "", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(r.article.title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(formatTime(r.article.publishedAt), fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
    }
}
