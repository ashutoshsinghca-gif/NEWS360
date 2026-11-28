package com.news360.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.news360.app.core.formatTime
import com.news360.app.data.catalog.CategoryCatalog
import com.news360.app.data.catalog.Countries
import com.news360.app.data.local.ArticleItem
import com.news360.app.data.local.SourceEntity
import com.news360.app.data.local.SummaryEntity
import com.news360.app.domain.displayShort
import com.news360.app.domain.displayTitle
import com.news360.app.domain.isBreaking
import com.news360.app.domain.publisherCount
import java.io.File

/** Publisher logo (site favicon) with a letter fallback, so it also works offline / when the icon fails. */
@Composable
fun SourceLogo(source: SourceEntity?, size: Dp = 24.dp) {
    val name = source?.name ?: "?"
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase(),
            fontSize = (size.value * 0.5f).sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (source != null && source.homepage.isNotBlank()) {
            AsyncImage(
                model = "https://www.google.com/s2/favicons?sz=64&domain=${source.homepage}",
                contentDescription = null,
                modifier = Modifier.matchParentSizeCompat().background(MaterialTheme.colorScheme.surface),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxSize())

/** Article photo: prefers the offline copy, degrades to a neutral placeholder on any failure. */
@Composable
fun ArticleImage(item: ArticleItem, modifier: Modifier = Modifier, showImage: Boolean = true) {
    val ctx = LocalContext.current
    val model: Any? = item.download?.imagePath?.let { File(it) } ?: item.article.imageUrl
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (showImage && model != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(ctx).data(model).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
                    is AsyncImagePainter.State.Error -> ImagePlaceholder()
                    else -> Unit
                }
            }
        } else {
            ImagePlaceholder()
        }
    }
}

@Composable
private fun ImagePlaceholder() {
    Icon(
        Icons.Filled.Image, contentDescription = null,
        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), modifier = Modifier.size(40.dp),
    )
}

@Composable
fun BreakingBadge(modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Bolt, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(2.dp))
            Text("BREAKING", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CoverageBadge(count: Int, modifier: Modifier = Modifier) {
    if (count < 2) return
    Surface(modifier, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Layers, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(4.dp))
            Text("$count publishers", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun CategoryTag(categoryId: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
        Text(
            CategoryCatalog.nameOf(categoryId),
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
        )
    }
}

/** Clear labelling of whether a summary came from an AI model or is just the publisher's excerpt. */
@Composable
fun SummaryLabel(summary: SummaryEntity?) {
    val (icon, text) = when {
        summary == null -> Icons.Filled.AutoAwesome to "Preparing summary…"
        summary.isAi -> Icons.Filled.AutoAwesome to "AI-generated summary${summary.model?.let { " · $it" } ?: ""}"
        else -> Icons.Filled.AutoAwesome to "Publisher excerpt · not AI-generated"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun summaryText(item: ArticleItem, lang: String): String {
    val s = item.summary ?: return "Preparing summary…"
    val t = item.displayShort(lang).orEmpty()
    return t.ifBlank { "The publisher provided only a headline for this story. Open the original article for details." }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

/**
 * Compact card used by Search, Discover, Saved and Downloads: same elements as the swipe card
 * (image, category, source, time, summary, bookmark/share), laid out for lists.
 * When [selected] is non-null the card shows a selection checkbox.
 */
@Composable
fun ArticleListCard(
    item: ArticleItem,
    lang: String,
    showImage: Boolean,
    onClick: () -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val a = item.article
    val now = System.currentTimeMillis()
    Card(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            if (selected != null) {
                Checkbox(checked = selected, onCheckedChange = { onClick() })
            }
            if (showImage) {
                Box(Modifier.size(96.dp).clip(RoundedCornerShape(14.dp))) {
                    ArticleImage(item, Modifier.fillMaxSize())
                    if (item.isBreaking(now)) BreakingBadge(Modifier.align(Alignment.TopStart).padding(4.dp))
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryTag(a.category)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${Countries.nameOf(a.country)} · ${formatTime(a.publishedAt, now)}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    item.displayTitle(lang), style = MaterialTheme.typography.titleMedium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                val body = item.displayShort(lang).orEmpty()
                if (body.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        body, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceLogo(item.source, 20.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        item.source?.name ?: "", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (item.publisherCount > 1) {
                        Text("${item.publisherCount} pubs", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    if (item.download != null) {
                        Icon(Icons.Filled.DownloadDone, "Downloaded", Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onBookmark, modifier = Modifier.size(36.dp)) {
                        Icon(
                            if (item.saved != null) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            "Bookmark", tint = if (item.saved != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Share, "Share", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
