package com.news360.app.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.news360.app.core.formatTime
import com.news360.app.data.catalog.Countries
import com.news360.app.data.local.ArticleItem
import com.news360.app.domain.displayTitle
import com.news360.app.domain.isBreaking
import com.news360.app.domain.isTranslated
import com.news360.app.domain.publisherCount
import com.news360.app.ui.components.ArticleImage
import com.news360.app.ui.components.BreakingBadge
import com.news360.app.ui.components.CategoryTag
import com.news360.app.ui.components.CoverageBadge
import com.news360.app.ui.components.SourceLogo
import com.news360.app.ui.components.SummaryLabel
import com.news360.app.ui.components.summaryText

/**
 * The full-screen swipe card. Portrait: image on top, text below. Landscape: image left, text right.
 * Text scrolls if a small screen / large font cannot fit it, so nothing is ever clipped.
 */
@Composable
fun NewsCard(
    item: ArticleItem,
    lang: String,
    showImage: Boolean,
    onOpen: () -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Card(
        onClick = onOpen,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                if (showImage) CardImage(item, Modifier.weight(0.42f).fillMaxHeight())
                CardBody(item, lang, onOpen, onBookmark, onShare, Modifier.weight(if (showImage) 0.58f else 1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                if (showImage) CardImage(item, Modifier.fillMaxWidth().weight(0.4f))
                CardBody(item, lang, onOpen, onBookmark, onShare, Modifier.fillMaxWidth().weight(if (showImage) 0.6f else 1f))
            }
        }
    }
}

@Composable
private fun CardImage(item: ArticleItem, modifier: Modifier) {
    Box(modifier) {
        ArticleImage(item, Modifier.fillMaxSize())
        if (item.isBreaking()) BreakingBadge(Modifier.align(Alignment.TopStart).padding(12.dp))
        CoverageBadge(item.publisherCount, Modifier.align(Alignment.TopEnd).padding(12.dp))
    }
}

@Composable
private fun CardBody(
    item: ArticleItem,
    lang: String,
    onOpen: () -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier,
) {
    val a = item.article
    Column(modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryTag(a.category)
            Spacer(Modifier.width(8.dp))
            Text(
                "${Countries.nameOf(a.country)} · ${formatTime(a.publishedAt)}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (item.download != null) {
                Icon(Icons.Filled.DownloadDone, "Available offline", Modifier.size(18.dp).padding(end = 2.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(end = 8.dp)) {
            Text(item.displayTitle(lang), style = MaterialTheme.typography.headlineSmall)
            if (item.isTranslated(lang)) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Translate, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.width(4.dp))
                    Text("Translated · original: ${a.title}", fontSize = 11.sp, maxLines = 2, color = MaterialTheme.colorScheme.outline)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(summaryText(item, lang), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            SummaryLabel(item.summary)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                SourceLogo(item.source, 26.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    item.source?.name ?: "", fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onBookmark) {
                Icon(
                    if (item.saved != null) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Bookmark",
                    tint = if (item.saved != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onShare) { Icon(Icons.Filled.Share, "Share", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            TextButton(onClick = onOpen) {
                Text("Read more")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp))
            }
        }
    }
}
